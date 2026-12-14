package org.telegram.messenger.yumigram.update;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.concurrent.*;
import java.net.SocketException;
import java.net.UnknownHostException;

/** One job per immutable GitHub asset. Each range has a single writer and a resumable file. */
final class YumiDownloadEngine {
    interface Sink { void accept(InputStream body) throws IOException; }
    interface Transport {
        void get(long start, long end, long size, boolean range, Sink sink) throws IOException;
        void cancel();
    }
    interface Listener {
        void progress(long bytes, long total);
        default void rangeFallback() {}
    }
    static final class NoRanges extends IOException {}
    static final int BLOCK = 4 * 1024 * 1024;
    private final File directory;
    private final Transport transport;
    private final long size;
    private final String digest;
    private final Listener listener;
    private volatile boolean stopped;
    private long received, reportedAt;

    YumiDownloadEngine(File directory, Transport transport, long size, String digest, Listener listener) {
        this.directory = directory;
        this.transport = transport;
        this.size = size;
        this.digest = digest;
        this.listener = listener;
    }

    void stop() {
        stopped = true;
        transport.cancel();
    }

    private void check() throws InterruptedIOException {
        if (stopped) throw new InterruptedIOException("Stopped");
    }

    void discard() {
        File[] parts = directory.listFiles();
        if (parts != null) for (File part : parts) part.delete();
        directory.delete();
    }

    private File part(long offset) { return new File(directory, Long.toString(offset)); }

    private synchronized void progress(long delta) {
        received += delta;
        long now = System.nanoTime();
        if (received == size || reportedAt == 0 || now - reportedAt >= 200_000_000L) {
            listener.progress(received, size);
            reportedAt = now;
        }
    }

    private synchronized void resetProgress() {
        received = 0;
        listener.progress(0, size);
        reportedAt = System.nanoTime();
    }

    private void fetch(long offset, boolean range) throws IOException {
        File file = part(offset);
        long length = range ? Math.min(size - offset, BLOCK) : size;
        for (int attempt = 0; ; attempt++) {
            check();
            // Range requests can continue a valid partial block. A plain GET
            // has no reliable resume point, so each retry starts a fresh file
            // and resets the visible byte count as well.
            if (!range) {
                if (attempt > 0 && !file.delete() && file.exists())
                    throw new IOException("Cannot restart APK download");
                resetProgress();
            }
            long done = range ? file.length() : 0;
            if (done == length) return;
            try {
                transport.get(offset + done, offset + length - 1, size, range, input -> {
                    check();
                    try (FileOutputStream out = new FileOutputStream(file, range)) {
                        byte[] buffer = new byte[65536];
                        long left = length - done;
                        while (left > 0) {
                            check();
                            int n = input.read(buffer, 0, (int)Math.min(left, buffer.length));
                            if (n < 0) throw new EOFException("Incomplete APK range");
                            out.write(buffer, 0, n);
                            progress(n);
                            left -= n;
                        }
                    }
                });
                return;
            } catch (IOException error) {
                check();
                if (error instanceof NoRanges || !isRetryable(error) || Thread.currentThread().isInterrupted()) throw error;
                long delayMs = Math.min(60_000L, 500L << Math.min(attempt, 7));
                for (long tick = 0; tick < delayMs / 100; tick++) {
                    check();
                    try { Thread.sleep(100); } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new InterruptedIOException();
                    }
                }
            }
        }
    }

    private static boolean isRetryable(IOException error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketException || cause instanceof UnknownHostException
                    || cause instanceof EOFException || cause instanceof InterruptedIOException
                    || cause instanceof ApkTransport.TransientHttpException) return true;
        }
        return false;
    }

    private void ranges() throws IOException {
        // A prior single-stream transfer has no trustworthy range boundary.
        // Discard it before range accounting so its prefix cannot be mistaken
        // for a complete first block after process death or a pause/resume.
        File singleStreamMarker = new File(directory, "single-stream");
        if (singleStreamMarker.exists()) {
            discard();
            if (!directory.mkdirs() && !directory.isDirectory()) {
                throw new IOException("Cannot restart range download");
            }
        }
        ArrayList<Long> pending = new ArrayList<>();
        for (long start = 0; start < size; start += BLOCK) {
            File file = part(start);
            long length = Math.min(BLOCK, size - start);
            if (file.length() > length && !file.delete()) throw new IOException("Invalid partial APK");
            received += file.length();
            if (file.length() < length) pending.add(start);
        }
        progress(0);
        ExecutorService workers = Executors.newFixedThreadPool(4);
        try {
            int width = 1;
            double best = 0;
            boolean probing = true;
            for (int pos = 0; pos < pending.size();) {
                check();
                int count = Math.min(width, pending.size() - pos);
                long before = received, time = System.nanoTime();
                ArrayList<Callable<Void>> batch = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    long offset = pending.get(pos++);
                    batch.add(() -> { fetch(offset, true); return null; });
                }
                // Wait for all writers before fallback, cleanup or verification.
                NoRanges rangeUnsupported = null;
                IOException batchFailure = null;
                for (Future<Void> job : workers.invokeAll(batch)) {
                    try {
                        job.get();
                    } catch (ExecutionException error) {
                        Throwable cause = error.getCause();
                        if (cause instanceof NoRanges) {
                            rangeUnsupported = (NoRanges) cause;
                        } else if (batchFailure == null) {
                            batchFailure = cause instanceof IOException
                                    ? (IOException) cause : new IOException(cause);
                        }
                    }
                }
                // A concurrent transient error must not hide a definitive
                // server response that Range requests are unsupported.
                if (rangeUnsupported != null) throw rangeUnsupported;
                if (batchFailure != null) throw batchFailure;
                double rate = (received - before) / (double)Math.max(1, System.nanoTime() - time);
                if (count != width || received - before < BLOCK * width / 2) continue;
                if (probing && rate > best * 1.1) {
                    best = rate;
                    if (width == 4) probing = false;
                    else width *= 2;
                } else if (probing || (width > 1 && rate < best * .75)) {
                    width = Math.max(1, width / 2);
                    probing = false;
                }
            }
        } catch (ExecutionException e) {
            if (e.getCause() instanceof NoRanges) throw (NoRanges)e.getCause();
            if (e.getCause() instanceof IOException) throw (IOException)e.getCause();
            throw new IOException(e.getCause());
        } catch (InterruptedException e) {
            stop();
            Thread.currentThread().interrupt();
            throw new InterruptedIOException();
        } finally {
            // A cancelled Future does not guarantee its worker has closed the
            // part file yet. Wait for every range writer before reporting pause
            // or allowing a resumed job to reopen those same files.
            workers.shutdownNow();
            boolean interrupted = Thread.interrupted();
            try {
                if (!workers.awaitTermination(35, TimeUnit.SECONDS)) {
                    throw new IOException("APK range workers did not stop");
                }
            } catch (InterruptedException e) {
                interrupted = true;
                throw new InterruptedIOException("Interrupted while stopping APK range workers");
            } finally {
                if (interrupted) Thread.currentThread().interrupt();
            }
        }
    }

    void download(File target, Runnable verifying) throws IOException {
        check();
        if (size <= 0 || size > 2147483648L || digest == null || !digest.matches("[a-fA-F0-9]{64}"))
            throw new IOException("Missing or invalid GitHub asset size or SHA-256");
        if (!directory.mkdirs() && !directory.isDirectory()) throw new IOException("Cannot create download folder");
        boolean single = false;
        try {
            ranges();
        } catch (NoRanges ignored) {
            check();
            listener.rangeFallback();
            discard();
            // Range probes may already have written partial blocks before the
            // server rejected ranges. fetch(0, false) resets the reported total
            // before the single-stream fallback begins.
            if (!directory.mkdirs() && !directory.isDirectory()) throw new IOException("Cannot restart download");
            File marker = new File(directory, "single-stream");
            if (!marker.createNewFile()) throw new IOException("Cannot mark non-resumable download");
            single = true;
            fetch(0, false);
        }
        check();
        verifying.run();
        MessageDigest sha;
        try { sha = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        byte[] buffer = new byte[131072];
        try (FileOutputStream out = new FileOutputStream(target)) {
            for (long start = 0; start < size; start += single ? size : BLOCK) {
                try (FileInputStream in = new FileInputStream(part(start))) {
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        check();
                        sha.update(buffer, 0, n);
                        out.write(buffer, 0, n);
                    }
                }
            }
        }
        check();
        String actual = String.format(java.util.Locale.ROOT, "%064x", new java.math.BigInteger(1, sha.digest()));
        if (target.length() != size || !digest.equalsIgnoreCase(actual)) {
            discard();
            target.delete();
            throw new IOException("APK size or SHA-256 mismatch");
        }
        discard();
    }
}
