package org.telegram.ui.music;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

public final class ArtworkBlurParity {
    private static final int PIXELS = 4096;
    private static volatile int sink;
    private static final AtomicLong checks = new AtomicLong();

    static int[] fixture(int pattern, long seed) {
        var r = new Random(seed);
        var p = new int[PIXELS];
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int i = y * 64 + x;
                p[i] = switch (pattern) {
                    case 0 -> 0x12aaffcc;
                    case 1 -> 0x00ffffff;
                    case 2 -> 0x00000000;
                    case 3 -> (x + y) % 2 == 0 ? 0xffff0000 : 0x0000ffff;
                    case 4 -> x == 0 || y == 0 || x == 63 || y == 63 ? 0xff000000 : 0xffffffff;
                    case 5 -> i == (int)(seed % PIXELS) ? 0xffffffff : 0xff000000;
                    case 6 -> ((x*4) << 24) | ((y*4) << 16) | (((x+y)*2) << 8) | (x*4);
                    case 7 -> (x >= 32 ? 0xffffaa00 : 0xff0044aa) + (seed == 0 ? 0 : (r.nextInt(8) - 4));
                    default -> r.nextInt();
                };
            }
        }
        return p;
    }

    static void assertParity(int[] source) {
        int[] expected = source.clone(), actual = source.clone();
        ArtworkBlurLegacy.blur(expected, 64, 64, 6);
        ArtworkBlur.apply(actual, 64, 64, 6, true);
        for (int i = 0; i < PIXELS; i++) {
            if (actual[i] != expected[i]) throw new AssertionError("pixel " + i + ": expected " +
                    Integer.toHexString(expected[i]) + " != " + Integer.toHexString(actual[i]));
        }
        checks.addAndGet(PIXELS);
    }

    static void parity() throws Exception {
        var direct = fixture(8, 17);
        var expectedDirect = direct.clone();
        ArtworkBlurLegacy.blur(expectedDirect, 64, 64, 6);
        if (!ArtworkBlur.nativeBlur(direct, 64, 64, 6) || !Arrays.equals(direct, expectedDirect)) {
            throw new AssertionError("actual native candidate not available or output mismatch");
        }
        for (int pattern = 0; pattern < 9; pattern++) {
            for (int i = 0; i < 256; i++) assertParity(fixture(pattern, i * 113L));
        }
        // Real concurrent invocations, independent Java array snapshots.
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            var jobs = new java.util.ArrayList<Future<?>>();
            for (int t = 0; t < 4; t++) {
                final int worker = t;
                jobs.add(pool.submit(() -> {
                    for (int i = 0; i < 128; i++) assertParity(fixture(8, worker*10000L + i));
                }));
            }
            for (var job : jobs) job.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        int[] wrong = fixture(8, 99), original = wrong.clone();
        if (ArtworkBlur.nativeBlur(wrong, 32, 128, 6) || ArtworkBlur.nativeBlur(wrong, 64, 64, 5) ||
                ArtworkBlur.nativeBlur(new int[4095], 64, 64, 6) || ArtworkBlur.nativeBlur(null, 64, 64, 6) ||
                !Arrays.equals(wrong, original)) throw new AssertionError("unsupported invocation touched output");
        System.out.printf(Locale.ROOT, "PASS %,d bit-exact pixel checks, including real four-worker concurrent JNI and unsupported-shape fallback%n", checks.get());
    }

    static void fallback(boolean expectSymbol) {
        // Missing JNI entry, old bundle and incompatible ABI all run the exact
        // Java owner fallback. Shape mismatch remains a valid Java blur.
        int[] p = fixture(8, 111), original = p.clone();
        if (ArtworkBlur.tryNative(p, 64, 64, 6) || !Arrays.equals(p, original)) {
            throw new AssertionError("unsupported native backend wrote input");
        }
        if (expectSymbol && ArtworkBlur.nativeBlur(p, 64, 64, 6)) {
            throw new AssertionError("incompatible or absent capability ran");
        }
        for (int[] shape : new int[][]{{64,64,6}, {32,128,6}, {64,64,5}, {1,1,6}, {2,3,0}}) {
            for (boolean enabled : new boolean[]{false,true}) {
                Random random = new Random(shape[0]);
                var source = new int[shape[0]*shape[1]];
                for (int i = 0; i < source.length; i++) source[i] = random.nextInt();
                var reference = source.clone();
                ArtworkBlurLegacy.blur(reference, shape[0], shape[1], shape[2]);
                ArtworkBlur.apply(source, shape[0], shape[1], shape[2], enabled);
                if (!Arrays.equals(source, reference)) throw new AssertionError("fallback parity");
                checks.addAndGet(source.length);
            }
        }
        System.out.printf(Locale.ROOT, "PASS %,d missing/incompatible/default/shape fallback pixels%n", checks.get());
    }

    static void defaultGate() {
        // Compatible ABI with a deliberately aborting native kernel: a normal
        // build and a non-eligible shape must never call it.
        for (int[] shape : new int[][]{{64,64,6}, {32,128,6}, {64,64,5}}) {
            var actual = new int[shape[0]*shape[1]];
            Arrays.fill(actual, 0x12765432);
            var expected = actual.clone();
            ArtworkBlurLegacy.blur(expected, shape[0], shape[1], shape[2]);
            boolean eligible = shape[0] == 64 && shape[1] == 64 && shape[2] == 6;
            ArtworkBlur.apply(actual, shape[0], shape[1], shape[2], !eligible);
            if (!Arrays.equals(actual, expected)) throw new AssertionError("default or shape gate");
            checks.addAndGet(actual.length);
        }
        System.out.printf(Locale.ROOT, "PASS %,d default-off/unsupported shape pixels with abort-on-native trap%n", checks.get());
    }

    static void timing() {
        if (!ArtworkBlur.tryNative(fixture(0, 0), 64, 64, 6)) throw new AssertionError("timing requires present native capability");
        // Fixed seed order, same 128 deterministic mixed pixel fixtures. Clone
        // outside the measured region to represent Bitmap.getPixels' common input.
        int[][] corpus = new int[128][];
        for (int i = 0; i < corpus.length; i++) corpus[i] = fixture(i % 9, i * 31L);
        Random r = new Random(0x61627384);
        int samples = 601, warmups = 1800;
        long[][] elapsed = new long[2][samples];
        for (int i = -warmups; i < samples; i++) {
            int[] source = corpus[Math.floorMod(i, corpus.length)];
            int first = r.nextBoolean() ? 0 : 1;
            for (int j = 0; j < 2; j++) {
                int backend = first ^ j;
                int[] pixels = source.clone();
                long start = System.nanoTime();
                if (backend == 0) ArtworkBlurLegacy.blur(pixels, 64, 64, 6);
                else ArtworkBlur.apply(pixels, 64, 64, 6, true);
                long time = System.nanoTime() - start;
                sink ^= pixels[Math.floorMod(i, PIXELS)];
                if (i >= 0) elapsed[backend][i] = time;
            }
        }
        String[] modes = {"java_exact", "rust_with_jni"};
        for (int backend = 0; backend < 2; backend++) {
            Arrays.sort(elapsed[backend]);
            System.out.printf(Locale.ROOT, "%s n=%d median_us=%.3f p95_us=%.3f p99_us=%.3f%n",
                    modes[backend], samples, elapsed[backend][samples/2]/1000.,
                    elapsed[backend][samples*95/100]/1000., elapsed[backend][samples*99/100]/1000.);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) { fallback(false); return; }
        System.load(args[0]);
        if (args.length == 1) parity();
        else if (args[1].equals("fallback")) fallback(true);
        else if (args[1].equals("default")) defaultGate();
        else timing();
    }
}
