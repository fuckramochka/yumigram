package org.telegram.ui.music;

import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/** Diagnostic host-only Java vs JNI batch timing. No Android performance claim. */
public final class LrcRustHostBenchmark {
    private static volatile int sink;
    private static String cue(char open, long ms) {
        return String.format(Locale.ROOT, "%c%02d:%02d.%03d%c", open,
                ms / 60000, ms / 1000 % 60, ms % 1000, open == '[' ? ']' : '>');
    }
    static String fixture(int lines) {
        String[] words = {"відлуння", "e\u0301", "🌙", "宇宙", "👩‍🎤", "ночи"};
        StringBuilder source = new StringBuilder("[offset:-30]\n");
        for (int i = 0; i < lines; i++) {
            long at = i * 1000L;
            source.append(cue('[', at));
            for (int j = 0; j < 5; j++) {
                source.append(cue('<', at + j * 180)).append(words[(i + j) % words.length]).append(' ');
            }
            source.append('\n');
        }
        return source.toString();
    }
    private static long sample(String input, boolean rust, int expected) {
        long start = System.nanoTime();
        ArrayList<LrcParser.Line> lines = LrcParser.parse(input, rust);
        long elapsed = System.nanoTime() - start;
        if (lines.size() != expected) throw new AssertionError("fixture rows changed");
        var tail = lines.get(lines.size() - 1);
        sink ^= (int)(tail.ms + tail.wordTimeMs(0) + tail.text.length());
        return elapsed;
    }
    private static double quantile(long[] times, double p) {
        long[] sorted = times.clone();
        Arrays.sort(sorted);
        return sorted[(int)Math.ceil(p * sorted.length) - 1] / 1e6;
    }
    private static void run(Method nativeParse, int count, int warmup, int samples) throws Exception {
        String input = fixture(count);
        byte[] utf8 = input.getBytes(StandardCharsets.UTF_8);
        byte[] nativeWire = (byte[])nativeParse.invoke(null, (Object)utf8);
        ArrayList<LrcParser.Line> decoded = LrcParser.decodeRustWire(nativeWire);
        if (decoded == null || decoded.size() != count || nativeWire == null)
            throw new AssertionError("native batch unavailable");
        for (int i = 0; i < warmup; i++) {
            sample(input, (i & 1) == 0, count);
            sample(input, (i & 1) != 0, count);
        }
        long[] java = new long[samples], rust = new long[samples];
        for (int i = 0; i < samples; i++) {
            // Counterbalance order of each pair; measure actual selector entry
            // including UTF-16 validation, UTF-8 encode, JNI and wire decoding.
            if ((i & 1) == 0) {
                java[i] = sample(input, false, count);
                rust[i] = sample(input, true, count);
            } else {
                rust[i] = sample(input, true, count);
                java[i] = sample(input, false, count);
            }
        }
        double j50 = quantile(java, .50), j95 = quantile(java, .95),
                r50 = quantile(rust, .50), r95 = quantile(rust, .95);
        System.out.printf(Locale.ROOT,
                "host=%d rows %d input bytes %d wire bytes; %d warmup pairs + %d measured pairs, Java median/p95 %.3f/%.3f ms, JNI median/p95 %.3f/%.3f ms, ratio %.2fx%n",
                count, utf8.length, nativeWire.length, warmup, samples, j50, j95, r50, r95, r50 / j50);
    }
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("absolute host JNI library path required");
        System.load(args[0]);
        Method nativeParse = LrcParser.class.getDeclaredMethod("nativeParseLrc", byte[].class);
        nativeParse.setAccessible(true);
        run(nativeParse, 100, 100, 120);
        run(nativeParse, 1000, 60, 80);
        System.out.println("Diagnostic host JVM only (no Android frame/battery/latency evidence). sink=" + sink);
    }
}
