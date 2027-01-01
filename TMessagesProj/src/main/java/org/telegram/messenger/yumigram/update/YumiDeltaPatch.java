package org.telegram.messenger.yumigram.update;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

/**
 * Pure, streaming YUMPAT01 reconstruction. An untrusted patch describes only COPY/ADD bytes,
 * never executable commands, filenames, package metadata or an installation operation.
 *
 * <p>A successful result proves byte-for-byte digest equality to the header, not APK authenticity.
 * The caller must place staging in the app's own private directory, validate the reconstructed
 * package/signature/version/ABI and use the ordinary Android installer with user confirmation.</p>
 */
public final class YumiDeltaPatch {
    private static final byte[] MAGIC = {'Y', 'U', 'M', 'P', 'A', 'T', '0', '1'};
    private static final int VERSION = 1;
    private static final int HEADER_BYTES = 96;
    private static final int BUFFER_BYTES = 64 * 1024;
    private static final int COPY = 0;
    private static final int ADD = 1;

    public static final long MAX_APK_BYTES = 512L * 1024L * 1024L;
    public static final int MAX_OP_BYTES = 4 * 1024 * 1024;
    public static final int MAX_OPERATIONS = 1_000_000;

    private YumiDeltaPatch() {
    }

    static final class BaseMismatchException extends IOException {
        BaseMismatchException() { super("Delta base APK does not match"); }
    }

    static final class UnsupportedFormatException extends IOException {
        UnsupportedFormatException() { super("Unsupported delta patch format"); }
    }

    /** Digest-verified staging bytes, still requiring Android's ordinary APK checks. */
    public static final class Result {
        public final File stagedFile;
        public final long baseSize;
        public final String baseSha256;
        public final long targetSize;
        public final String targetSha256;

        private Result(File stagedFile, Header header) {
            this.stagedFile = stagedFile;
            this.baseSize = header.baseSize;
            this.baseSha256 = hex(header.baseHash);
            this.targetSize = header.targetSize;
            this.targetSha256 = hex(header.targetHash);
        }
    }

    private static final class Header {
        final long baseSize;
        final long targetSize;
        final byte[] baseHash;
        final byte[] targetHash;
        final int opCount;

        Header(long baseSize, long targetSize, byte[] baseHash, byte[] targetHash, int opCount) {
            this.baseSize = baseSize;
            this.targetSize = targetSize;
            this.baseHash = baseHash;
            this.targetHash = targetHash;
            this.opCount = opCount;
        }
    }

    /**
     * Reconstruct a single target file into a newly created app-private staging file.
     *
     * <p>The installed APK is opened read-only and is not renamed or modified. The patch stream
     * remains caller-owned. The output is synced and independently re-read for digest verification;
     * any failure or cancellation removes this attempt's staging file. Successful staging belongs
     * to the caller, which must delete it on any subsequent validation/installation failure.</p>
     */
    public static Result apply(File installedBase, InputStream patch, File privateStagingDirectory,
                               BooleanSupplier cancelled) throws IOException {
        if (installedBase == null || !installedBase.isFile() || patch == null
                || privateStagingDirectory == null || !privateStagingDirectory.isDirectory()
                || cancelled == null) {
            throw new IOException("Invalid delta patch input or staging directory");
        }
        checkCancelled(cancelled);
        File directory = privateStagingDirectory.getCanonicalFile();
        if (!directory.isDirectory()) {
            throw new IOException("Invalid delta staging directory");
        }
        // One bounded buffering layer; never read an entire APK or literal operation into memory.
        InputStream input = new BufferedInputStream(patch, BUFFER_BYTES);
        Header header = readHeader(input, cancelled);
        byte[] buffer = new byte[BUFFER_BYTES];
        File staging = null;
        try (RandomAccessFile base = new RandomAccessFile(installedBase, "r")) {
            if (!matches(base, header.baseSize, header.baseHash, buffer, cancelled)) {
                throw new BaseMismatchException();
            }
            checkCancelled(cancelled);
            // The name and directory come exclusively from the app, never the untrusted header.
            staging = File.createTempFile("yumi-delta-", ".staging", directory);
            try (FileOutputStream output = new FileOutputStream(staging)) {
                applyOperations(base, input, output, header, buffer, cancelled);
                checkCancelled(cancelled);
                output.getFD().sync();
            }
            checkCancelled(cancelled);
            // A second read of the same underlying base descriptor detects mutation during the
            // reconstruction. In the real importer this is the installed, read-only APK.
            if (!matches(base, header.baseSize, header.baseHash, buffer, cancelled)) {
                throw new IOException("Delta base APK changed during reconstruction");
            }
            // Validate the actual on-disk output, not just the sequence of intended writes.
            try (RandomAccessFile target = new RandomAccessFile(staging, "r")) {
                if (!matches(target, header.targetSize, header.targetHash, buffer, cancelled)) {
                    throw new IOException("Delta target APK does not match");
                }
            }
            checkCancelled(cancelled);
            return new Result(staging, header);
        } catch (IOException | RuntimeException | Error failure) {
            // A failed staging file is never returned to an installer. Keep its suffix
            // non-APK even if deletion itself fails, and preserve the primary error.
            if (staging != null) {
                try {
                    if (staging.exists() && !staging.delete()) {
                        failure.addSuppressed(new IOException("Could not remove failed delta staging file"));
                    }
                } catch (SecurityException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            throw failure;
        }
    }

    private static Header readHeader(InputStream input, BooleanSupplier cancelled) throws IOException {
        byte[] bytes = new byte[HEADER_BYTES];
        readExactly(input, bytes, bytes.length, cancelled);
        ByteBuffer header = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
        byte[] magic = new byte[MAGIC.length];
        header.get(magic);
        if (!Arrays.equals(magic, MAGIC) || header.getInt() != VERSION) {
            throw new UnsupportedFormatException();
        }
        // A negative Java long/int means an unsigned value above the signed range.
        long baseSize = header.getLong();
        long targetSize = header.getLong();
        byte[] baseHash = new byte[32];
        byte[] targetHash = new byte[32];
        header.get(baseHash);
        header.get(targetHash);
        int opCount = header.getInt();
        if (baseSize <= 0 || baseSize > MAX_APK_BYTES || targetSize <= 0
                || targetSize > MAX_APK_BYTES || opCount <= 0 || opCount > MAX_OPERATIONS
                || opCount > targetSize) {
            throw new IOException("Delta patch limits exceeded");
        }
        return new Header(baseSize, targetSize, baseHash, targetHash, opCount);
    }

    private static void applyOperations(RandomAccessFile base, InputStream input, FileOutputStream output,
                                        Header header, byte[] buffer, BooleanSupplier cancelled)
            throws IOException {
        byte[] operationBytes = new byte[12];
        ByteBuffer operation = ByteBuffer.wrap(operationBytes).order(ByteOrder.BIG_ENDIAN);
        long remainingTarget = header.targetSize;
        for (int n = 0; n < header.opCount; n++) {
            checkCancelled(cancelled);
            int opcode = input.read();
            if (opcode == -1) {
                throw new EOFException("Truncated delta operation");
            }
            operation.clear();
            long offset = 0;
            int length;
            if (opcode == COPY) {
                readExactly(input, operationBytes, 12, cancelled);
                offset = operation.getLong();
                length = operation.getInt();
            } else if (opcode == ADD) {
                readExactly(input, operationBytes, 4, cancelled);
                length = operation.getInt();
            } else {
                throw new IOException("Unknown delta operation");
            }
            if (length <= 0 || length > MAX_OP_BYTES || length > remainingTarget) {
                throw new IOException("Invalid delta operation length");
            }
            // All accepted sizes fit in small positive longs; subtract rather than
            // adding an untrusted offset/length, so the range check cannot overflow.
            if (opcode == COPY) {
                if (offset < 0 || offset > header.baseSize - length) {
                    throw new IOException("Delta COPY outside base APK");
                }
                base.seek(offset);
            }
            int remaining = length;
            while (remaining > 0) {
                checkCancelled(cancelled);
                int count = Math.min(remaining, buffer.length);
                if (opcode == COPY) {
                    readExactly(base, buffer, count, cancelled);
                } else {
                    readExactly(input, buffer, count, cancelled);
                }
                output.write(buffer, 0, count);
                remaining -= count;
            }
            remainingTarget -= length;
        }
        checkCancelled(cancelled);
        if (remainingTarget != 0) {
            throw new IOException("Delta target size does not match operations");
        }
        // Op count + output cap + per-op metadata cap bound the logical
        // input to HEADER_BYTES + targetSize + 13*opCount, plus this EOF
        // probe (the fixed-size buffer may read ahead by one buffer).
        if (input.read() != -1) {
            throw new IOException("Trailing bytes after delta patch");
        }
        checkCancelled(cancelled);
    }

    private static boolean matches(RandomAccessFile file, long expectedBytes, byte[] expectedHash,
                                   byte[] buffer, BooleanSupplier cancelled) throws IOException {
        checkCancelled(cancelled);
        if (file.length() != expectedBytes) {
            return false;
        }
        MessageDigest digest = sha256();
        file.seek(0);
        long remaining = expectedBytes;
        while (remaining > 0) {
            int count = (int) Math.min(remaining, buffer.length);
            readExactly(file, buffer, count, cancelled);
            digest.update(buffer, 0, count);
            remaining -= count;
        }
        checkCancelled(cancelled);
        return file.read() == -1 && file.length() == expectedBytes
                && MessageDigest.isEqual(expectedHash, digest.digest());
    }

    private static void readExactly(InputStream input, byte[] buffer, int length,
                                    BooleanSupplier cancelled) throws IOException {
        int offset = 0;
        while (offset < length) {
            checkCancelled(cancelled);
            int count = input.read(buffer, offset, length - offset);
            if (count <= 0) {
                throw new EOFException("Truncated delta patch");
            }
            offset += count;
        }
    }

    private static void readExactly(RandomAccessFile input, byte[] buffer, int length,
                                    BooleanSupplier cancelled) throws IOException {
        int offset = 0;
        while (offset < length) {
            checkCancelled(cancelled);
            int count = input.read(buffer, offset, length - offset);
            if (count <= 0) {
                throw new EOFException("Truncated delta APK");
            }
            offset += count;
        }
    }

    private static void checkCancelled(BooleanSupplier cancelled) throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted() || cancelled.getAsBoolean()) {
            throw new InterruptedIOException("Delta patch cancelled");
        }
    }

    private static MessageDigest sha256() throws IOException {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 unavailable", e);
        }
    }

    private static String hex(byte[] bytes) {
        final char[] digits = "0123456789abcdef".toCharArray();
        char[] result = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xff;
            result[i * 2] = digits[value >>> 4];
            result[i * 2 + 1] = digits[value & 0xf];
        }
        return new String(result);
    }
}
