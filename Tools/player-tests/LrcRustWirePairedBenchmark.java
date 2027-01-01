import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/** R1/R2 actual JNI in one JVM, different classloaders and native library paths. */
public final class LrcRustWirePairedBenchmark {
    private record Probe(URLClassLoader loader, Method prepareMethod, Method sampleMethod) {
        static Probe open(String classes, String library) throws Exception {
            URLClassLoader loader = new URLClassLoader(
                    new URL[]{Path.of(classes).toUri().toURL()}, ClassLoader.getPlatformClassLoader());
            Class<?> type = Class.forName("org.telegram.ui.music.LrcRustWireAllocationProbe", true, loader);
            // Each System.load call is inside its own class loader's class.
            type.getMethod("load", String.class).invoke(null, library);
            return new Probe(loader, type.getMethod("prepare", int.class, int.class), type.getMethod("sample"));
        }
        long[] prepare(int rows, int magic) throws Exception {
            return (long[])prepareMethod.invoke(null, rows, magic);
        }
        long[] sample() throws Exception {
            return (long[])sampleMethod.invoke(null);
        }
    }
    private static long quantile(long[] samples, double p) {
        long[] sorted = samples.clone();
        Arrays.sort(sorted);
        return sorted[(int)Math.ceil(p * sorted.length) - 1];
    }
    private static void run(Probe old, Probe now, int rows, int warmup, int pairs) throws Exception {
        long[] r1 = old.prepare(rows, 1), r2 = now.prepare(rows, 2);
        if (r1[0] != r2[0] || r1[2] != r2[2] || r1[3] != r2[3] || r1[1] - r2[1] != r1[3])
            throw new AssertionError("wire savings do not match removed duplicate segments");
        for (int i = 0; i < warmup; i++) {
            if ((i & 1) == 0) { old.sample(); now.sample(); }
            else { now.sample(); old.sample(); }
        }
        long[] t1 = new long[pairs], t2 = new long[pairs], m1 = new long[pairs], m2 = new long[pairs];
        for (int i = 0; i < pairs; i++) {
            long[] a, b;
            if ((i & 1) == 0) { a = old.sample(); b = now.sample(); }
            else { b = now.sample(); a = old.sample(); }
            t1[i] = a[0]; m1[i] = a[1]; t2[i] = b[0]; m2[i] = b[1];
        }
        System.out.printf(Locale.ROOT,
                "HOST R1/R2 %d rows, %d words, input %dB, wire %d→%dB, warm %d/pairs %d%n",
                rows, r1[2], r1[0], r1[1], r2[1], warmup, pairs);
        System.out.printf(Locale.ROOT, "R1 median/p95 %.3f/%.3f ms, thread bytes median/p95 %d/%d; "
                + "R2 median/p95 %.3f/%.3f ms, thread bytes median/p95 %d/%d%n",
                quantile(t1,.5)/1e6, quantile(t1,.95)/1e6, quantile(m1,.5), quantile(m1,.95),
                quantile(t2,.5)/1e6, quantile(t2,.95)/1e6, quantile(m2,.5), quantile(m2,.95));
    }
    public static void main(String[] args) throws Exception {
        if (args.length != 4) throw new IllegalArgumentException("R1 classes/native.so R2 classes/native.so");
        Probe old = Probe.open(args[0], args[1]), now = Probe.open(args[2], args[3]);
        try {
            run(old, now, 100, 150, 150);
            run(old, now, 1000, 100, 100);
        } finally {
            old.loader.close(); now.loader.close();
        }
        System.out.println("Per-thread Java allocation excludes native allocations; host only, not Android performance.");
    }
}
