package org.telegram.messenger.yumigram.update;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

public final class DeltaPatchTest {
    private static final int HEADER = 96;
    private static final int BUFFER = 64 * 1024;
    private static int assertions;

    public static void main(String[] args) throws Exception {
        if (args.length == 4 && args[0].equals("--apply")) {
            try (InputStream patch = Files.newInputStream(new File(args[2]).toPath())) {
                YumiDeltaPatch.Result result = YumiDeltaPatch.apply(new File(args[1]), patch,
                        new File(args[3]), () -> false);
                System.out.println(result.stagedFile.getCanonicalPath());
            }
            return;
        }
        if (args.length == 2 && args[0].equals("--fixture")) {
            Path dir = new File(args[1]).toPath();
            byte[] base = "abcdef".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            byte[] newBytes = "XYZ".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            byte[] target = "abcXYZdef".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            Files.write(dir.resolve("base.bin"), base, StandardOpenOption.CREATE_NEW);
            Files.write(dir.resolve("target.bin"), target, StandardOpenOption.CREATE_NEW);
            Files.write(dir.resolve("java.yumpatch"), patch(base, target,
                    copy(0, 3), add(newBytes), copy(3, 3)), StandardOpenOption.CREATE_NEW);
            return;
        }
        Path root = Files.createTempDirectory("yumi-delta-test-");
        try {
            run(root);
        } finally {
            try (Stream<Path> paths = Files.walk(root)) {
                Path[] all = paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
                for (Path path : all) {
                    Files.deleteIfExists(path);
                }
            }
        }
        System.out.println("YUMPAT01 reconstruction: " + assertions + " assertions passed");
    }

    private static void run(Path root) throws Exception {
        Path basePath = root.resolve("installed.apk");
        Path stagePath = Files.createDirectory(root.resolve("private"));
        File staging = stagePath.toFile();
        File base = basePath.toFile();
        byte[] baseBytes = bytes(5 * BUFFER + 37, 10);
        Files.write(basePath, baseBytes);
        byte[] literal = bytes(2 * BUFFER + 17, 20);
        byte[] expected = join(
                Arrays.copyOfRange(baseBytes, 100, 100 + BUFFER + 6),
                literal,
                Arrays.copyOfRange(baseBytes, 0, 16),
                Arrays.copyOfRange(baseBytes, baseBytes.length - 1, baseBytes.length));
        byte[] patch = patch(baseBytes, expected,
                copy(100, BUFFER + 6), add(literal), copy(0, 16), copy(baseBytes.length - 1, 1));

        CloseAwareInput shortReads = new CloseAwareInput(patch, 7);
        YumiDeltaPatch.Result first = YumiDeltaPatch.apply(base, shortReads, staging, () -> false);
        check(!shortReads.closed, "patch stream belongs to caller");
        check(first.baseSize == baseBytes.length, "base metadata");
        check(first.targetSize == expected.length, "target metadata");
        check(first.baseSha256.equals(hex(hash(baseBytes))), "base digest in result");
        check(first.targetSha256.equals(hex(hash(expected))), "target digest in result");
        check(first.stagedFile.getCanonicalFile().getParentFile().equals(staging.getCanonicalFile()),
                "app-owned output directory");
        check(first.stagedFile.getName().endsWith(".staging"), "not published as APK");
        check(Arrays.equals(Files.readAllBytes(first.stagedFile.toPath()), expected), "multi-buffer exact output");
        try {
            YumiDeltaPatch.Result second = apply(base, patch, staging);
            check(!first.stagedFile.equals(second.stagedFile), "each attempt has a unique output");
            check(Arrays.equals(Files.readAllBytes(second.stagedFile.toPath()), expected), "second exact output");
            check(second.stagedFile.delete(), "remove second staged file");
        } finally {
            check(first.stagedFile.delete(), "remove first staged file");
        }
        check(shortReads.read() == -1, "exactly consumed caller stream");

        // All-ADD still verifies the exact installed base before any output.
        byte[] allLiteral = bytes(BUFFER + 1, 33);
        checkOutput(base, patch(baseBytes, allLiteral, add(allLiteral)), staging, allLiteral);
        check(Arrays.equals(Files.readAllBytes(basePath), baseBytes), "base unchanged");

        // Header parser accepts only exact magic/version/sizes/digests/opcount.
        reject(base, flip(patch, 0), staging, "wrong magic");
        rejectTyped(base, flip(patch, 0), staging, YumiDeltaPatch.UnsupportedFormatException.class);
        rejectTyped(base, putInt(patch, 8, 2), staging, YumiDeltaPatch.UnsupportedFormatException.class);
        rejectTyped(base, flip(patch, 28), staging, YumiDeltaPatch.BaseMismatchException.class);
        rejectTyped(base, putLong(patch, 12, baseBytes.length - 1L), staging, YumiDeltaPatch.BaseMismatchException.class);
        reject(base, putInt(patch, 8, 2), staging, "unknown version");
        reject(base, putLong(patch, 12, 0), staging, "zero base size");
        reject(base, putLong(patch, 12, -1), staging, "unsigned base overflow");
        reject(base, putLong(patch, 12, YumiDeltaPatch.MAX_APK_BYTES + 1), staging, "base cap");
        reject(base, putLong(patch, 12, baseBytes.length - 1L), staging, "wrong base length");
        reject(base, putLong(patch, 20, 0), staging, "zero target size");
        reject(base, putLong(patch, 20, Long.MIN_VALUE), staging, "unsigned target overflow");
        reject(base, putLong(patch, 20, YumiDeltaPatch.MAX_APK_BYTES + 1), staging, "target cap");
        reject(base, flip(patch, 28), staging, "wrong base digest");
        reject(base, flip(patch, 60), staging, "wrong target digest");
        reject(base, putInt(patch, 92, 0), staging, "zero operation count");
        reject(base, putInt(patch, 92, -1), staging, "unsigned operation count overflow");
        reject(base, putInt(patch, 92, YumiDeltaPatch.MAX_OPERATIONS + 1), staging, "operation count cap");
        reject(base, putInt(putLong(patch, 20, 1), 92, 2), staging, "more operations than output bytes");
        reject(base, putInt(patch, 92, 3), staging, "too few declared operations");
        reject(base, putInt(patch, 92, 5), staging, "too many declared operations");

        // Operation bounds and exact exhaustion.
        reject(base, setByte(patch, HEADER, 2), staging, "unknown opcode");
        reject(base, putLong(patch, HEADER + 1, -1), staging, "negative COPY offset");
        reject(base, putLong(patch, HEADER + 1, Long.MAX_VALUE), staging, "overflow COPY offset");
        reject(base, putLong(patch, HEADER + 1, baseBytes.length), staging, "COPY past last byte");
        reject(base, putInt(patch, HEADER + 9, 0), staging, "zero COPY length");
        reject(base, putInt(patch, HEADER + 9, Integer.MIN_VALUE), staging, "unsigned COPY length overflow");
        reject(base, putInt(patch, HEADER + 9, YumiDeltaPatch.MAX_OP_BYTES + 1), staging, "COPY operation cap");
        int addHeader = HEADER + 13;
        reject(base, putInt(patch, addHeader + 1, 0), staging, "zero ADD length");
        reject(base, putInt(patch, addHeader + 1, -1), staging, "unsigned ADD length overflow");
        reject(base, putInt(patch, addHeader + 1, YumiDeltaPatch.MAX_OP_BYTES + 1), staging, "ADD operation cap");
        reject(base, putLong(patch, 20, expected.length - 1L), staging, "target overrun");
        reject(base, putLong(patch, 20, expected.length + 1L), staging, "target underfill");
        reject(base, join(patch, new byte[]{0}), staging, "trailing bytes");
        reject(base, flip(patch, addHeader + 5 + 123), staging, "mutated literal SHA mismatch");

        // Exact endpoint COPY length is accepted; one byte beyond the endpoint is not.
        byte[] end = Arrays.copyOfRange(baseBytes, baseBytes.length - 50, baseBytes.length);
        byte[] endPatch = patch(baseBytes, end, copy(baseBytes.length - 50, 50));
        checkOutput(base, endPatch, staging, end);
        reject(base, putLong(endPatch, HEADER + 1, baseBytes.length - 49L), staging, "COPY endpoint +1");

        // Every possible truncation of a short valid patch is rejected.
        byte[] shortTarget = join(Arrays.copyOfRange(baseBytes, 1, 6), new byte[]{3, 9, 7});
        byte[] shortPatch = patch(baseBytes, shortTarget, copy(1, 5), add(new byte[]{3, 9, 7}));
        checkOutput(base, shortPatch, staging, shortTarget);
        for (int i = 0; i < shortPatch.length; i++) {
            reject(base, Arrays.copyOf(shortPatch, i), staging, "truncated at " + i);
        }

        // Exactly the largest operation is still streaming (no per-op allocation in parser).
        byte[] maxOp = bytes(YumiDeltaPatch.MAX_OP_BYTES, 44);
        checkOutput(base, patch(baseBytes, maxOp, add(maxOp)), staging, maxOp);
        Path maxBasePath = root.resolve("max-base.apk");
        Files.write(maxBasePath, maxOp);
        checkOutput(maxBasePath.toFile(), patch(maxOp, maxOp, copy(0, maxOp.length)), staging, maxOp);

        // The same-length wrong base cannot accidentally reconstruct even on ADD-only patches.
        Path wrongBase = root.resolve("wrong-base.apk");
        Files.write(wrongBase, flip(baseBytes, 22));
        reject(wrongBase.toFile(), patch(baseBytes, allLiteral, add(allLiteral)), staging, "same-length wrong base");
        check(Arrays.equals(Files.readAllBytes(wrongBase), flip(baseBytes, 22)), "wrong base unchanged");

        // A patch read failure after actual output began must not leave a partial staging file.
        try (InputStream fault = new FailingInput(patch, addHeader + BUFFER + 20)) {
            expectIo(() -> YumiDeltaPatch.apply(base, fault, staging, () -> false), "in-flight I/O error");
        }
        check(empty(staging), "I/O error removed partial staging file");

        // Cancellation before header, during the base hash, and after output starts.
        expectCancelled(() -> YumiDeltaPatch.apply(base, new ByteArrayInputStream(patch), staging, () -> true));
        AtomicInteger beforeOutput = new AtomicInteger();
        expectCancelled(() -> YumiDeltaPatch.apply(base, new ByteArrayInputStream(patch), staging,
                () -> beforeOutput.incrementAndGet() > 5));
        check(empty(staging), "early cancellation leaves no stage");
        AtomicBoolean observedPartial = new AtomicBoolean();
        expectCancelled(() -> YumiDeltaPatch.apply(base, new ByteArrayInputStream(patch), staging, () -> {
            if (hasAtLeast(staging, BUFFER)) {
                observedPartial.set(true);
                return true;
            }
            return false;
        }));
        check(observedPartial.get() && empty(staging), "cancelled after output started, no partial stage");
        Thread.currentThread().interrupt();
        try {
            expectCancelled(() -> apply(base, patch, staging));
            check(Thread.currentThread().isInterrupted(), "cancellation preserves interrupted flag");
        } finally {
            Thread.interrupted();
        }
        check(empty(staging), "thread interruption leaves no staging file");

        // Unexpected caller exception must still remove an in-progress temp file.
        try {
            YumiDeltaPatch.apply(base, new ByteArrayInputStream(patch), staging, () -> {
                if (hasAtLeast(staging, BUFFER)) {
                    throw new IllegalStateException("synthetic cancellation callback error");
                }
                return false;
            });
            throw new AssertionError("callback exception not propagated");
        } catch (IllegalStateException expectedFailure) {
            check(empty(staging), "callback exception removed staging");
        }

        // Mutation outside all copied bytes still changes the required base digest.
        byte[] partial = Arrays.copyOfRange(baseBytes, 0, 2 * BUFFER);
        byte[] partialPatch = patch(baseBytes, partial, copy(0, partial.length));
        AtomicBoolean changed = new AtomicBoolean();
        expectIo(() -> YumiDeltaPatch.apply(base, new ByteArrayInputStream(partialPatch), staging, () -> {
            if (hasAtLeast(staging, BUFFER) && changed.compareAndSet(false, true)) {
                try (RandomAccessFile mutation = new RandomAccessFile(base, "rw")) {
                    mutation.seek(baseBytes.length - 1L);
                    mutation.write(baseBytes[baseBytes.length - 1] ^ 0x55);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
            return false;
        }), "concurrent source mutation");
        check(changed.get() && empty(staging), "second base digest catches mutation");
        Files.write(basePath, baseBytes);

        // Simultaneous valid reconstructions cannot overwrite each other or an unrelated file.
        Path keep = staging.toPath().resolve("keep.txt");
        Files.write(keep, new byte[]{10});
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<YumiDeltaPatch.Result> a = pool.submit(() -> apply(base, patch, staging));
            Future<YumiDeltaPatch.Result> b = pool.submit(() -> apply(base, patch, staging));
            YumiDeltaPatch.Result one = a.get();
            YumiDeltaPatch.Result two = b.get();
            check(!one.stagedFile.equals(two.stagedFile), "concurrent stage names differ");
            check(Arrays.equals(Files.readAllBytes(one.stagedFile.toPath()), expected), "first concurrent output");
            check(Arrays.equals(Files.readAllBytes(two.stagedFile.toPath()), expected), "second concurrent output");
            check(one.stagedFile.delete() && two.stagedFile.delete(), "remove concurrent stages");
        } finally {
            pool.shutdownNow();
        }
        check(Arrays.equals(Files.readAllBytes(keep), new byte[]{10}), "unrelated file preserved");
        expectIo(() -> YumiDeltaPatch.apply(base, new ByteArrayInputStream(patch), keep.toFile(), () -> false),
                "output must be directory");
        check(Arrays.equals(Files.readAllBytes(keep), new byte[]{10}), "invalid destination not touched");
        Files.delete(keep);

        // Random corruption must either reject or yield precisely the original target bytes.
        Random random = new Random(42);
        for (int i = 0; i < 100; i++) {
            byte[] corrupted = shortPatch.clone();
            corrupted[random.nextInt(corrupted.length)] ^= (byte) (1 << random.nextInt(8));
            try {
                YumiDeltaPatch.Result accepted = apply(base, corrupted, staging);
                try {
                    check(Arrays.equals(Files.readAllBytes(accepted.stagedFile.toPath()), shortTarget),
                            "accepted mutation retains exact target");
                } finally {
                    check(accepted.stagedFile.delete(), "clean accepted fuzz output");
                }
            } catch (IOException expectedRejection) {
                check(empty(staging), "fuzz rejection has no partial output");
            }
        }

        check(Arrays.equals(Files.readAllBytes(basePath), baseBytes), "all tests leave installed base unchanged");
        check(empty(staging), "all attempts cleaned");
    }

    private static void rejectTyped(File base, byte[] patch, File staging, Class<? extends IOException> kind) throws Exception {
        try {
            apply(base, patch, staging);
            throw new AssertionError("Expected " + kind.getSimpleName());
        } catch (IOException e) {
            check(kind.isInstance(e), "distinct actionable failure: " + kind.getSimpleName());
            check(empty(staging), "typed failure does not publish output");
        }
    }

    private interface IoTask {
        void run() throws Exception;
    }

    private static void expectIo(IoTask task, String label) throws Exception {
        try {
            task.run();
            throw new AssertionError("accepted " + label);
        } catch (IOException expected) {
            assertions++;
        }
    }

    private static void expectCancelled(IoTask task) throws Exception {
        try {
            task.run();
            throw new AssertionError("accepted cancelled operation");
        } catch (InterruptedIOException expected) {
            assertions++;
        }
    }

    private static void reject(File base, byte[] patch, File staging, String label) throws Exception {
        expectIo(() -> apply(base, patch, staging), label);
        check(empty(staging), "failed attempt cleanup: " + label);
    }

    private static YumiDeltaPatch.Result apply(File base, byte[] patch, File staging) throws IOException {
        return YumiDeltaPatch.apply(base, new ByteArrayInputStream(patch), staging, () -> false);
    }

    private static void checkOutput(File base, byte[] patch, File staging, byte[] expected) throws IOException {
        YumiDeltaPatch.Result result = apply(base, patch, staging);
        try {
            check(Arrays.equals(Files.readAllBytes(result.stagedFile.toPath()), expected), "exact successful target");
        } finally {
            check(result.stagedFile.delete(), "success cleanup");
        }
        check(empty(staging), "no unexpected output");
    }

    private static boolean empty(File directory) {
        File[] files = directory.listFiles();
        return files != null && files.length == 0;
    }

    private static boolean hasAtLeast(File directory, long size) {
        File[] files = directory.listFiles();
        if (files == null) return false;
        for (File file : files) {
            if (file.getName().endsWith(".staging") && file.length() >= size) return true;
        }
        return false;
    }

    private static byte[] patch(byte[] base, byte[] target, byte[]... ops) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeBytes("YUMPAT01");
        out.writeInt(1);
        out.writeLong(base.length);
        out.writeLong(target.length);
        out.write(hash(base));
        out.write(hash(target));
        out.writeInt(ops.length);
        check(bytes.size() == HEADER, "fixed header size");
        for (byte[] op : ops) out.write(op);
        out.flush();
        return bytes.toByteArray();
    }

    private static byte[] copy(long offset, int length) {
        return ByteBuffer.allocate(13).order(ByteOrder.BIG_ENDIAN)
                .put((byte) 0).putLong(offset).putInt(length).array();
    }

    private static byte[] add(byte[] literal) {
        return ByteBuffer.allocate(5 + literal.length).order(ByteOrder.BIG_ENDIAN)
                .put((byte) 1).putInt(literal.length).put(literal).array();
    }

    private static byte[] bytes(int length, long seed) {
        byte[] result = new byte[length];
        new Random(seed).nextBytes(result);
        return result;
    }

    private static byte[] join(byte[]... parts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.write(part);
        return out.toByteArray();
    }

    private static byte[] hash(byte[] bytes) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(bytes);
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder();
        for (byte value : bytes) result.append(String.format("%02x", value & 0xff));
        return result.toString();
    }

    private static byte[] putLong(byte[] bytes, int offset, long value) {
        byte[] result = bytes.clone();
        ByteBuffer.wrap(result).order(ByteOrder.BIG_ENDIAN).putLong(offset, value);
        return result;
    }

    private static byte[] putInt(byte[] bytes, int offset, int value) {
        byte[] result = bytes.clone();
        ByteBuffer.wrap(result).order(ByteOrder.BIG_ENDIAN).putInt(offset, value);
        return result;
    }

    private static byte[] setByte(byte[] bytes, int offset, int value) {
        byte[] result = bytes.clone();
        result[offset] = (byte) value;
        return result;
    }

    private static byte[] flip(byte[] bytes, int offset) {
        return setByte(bytes, offset, bytes[offset] ^ 1);
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        assertions++;
    }

    private static final class CloseAwareInput extends FilterInputStream {
        final int maxRead;
        boolean closed;

        CloseAwareInput(byte[] bytes, int maxRead) {
            super(new ByteArrayInputStream(bytes));
            this.maxRead = maxRead;
        }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            return super.read(bytes, offset, Math.min(length, maxRead));
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static final class FailingInput extends InputStream {
        final byte[] bytes;
        final int failAt;
        int position;

        FailingInput(byte[] bytes, int failAt) {
            this.bytes = bytes;
            this.failAt = failAt;
        }

        @Override
        public int read() throws IOException {
            if (position >= failAt) throw new IOException("synthetic stream failure");
            if (position >= bytes.length) return -1;
            return bytes[position++] & 0xff;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (position >= failAt) throw new IOException("synthetic stream failure");
            if (position >= bytes.length) return -1;
            int count = Math.min(length, Math.min(failAt - position, bytes.length - position));
            System.arraycopy(bytes, position, buffer, offset, count);
            position += count;
            return count;
        }
    }
}
