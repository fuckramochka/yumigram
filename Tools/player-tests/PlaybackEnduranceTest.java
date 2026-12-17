package org.telegram.messenger;

import java.util.ArrayDeque;
import java.util.Random;

/** Deterministic simulation of long UI-ticker and deferred decoder-seek lifecycles. */
public final class PlaybackEnduranceTest {
    private static final class Loop implements PlaybackProgressTicker.Scheduler {
        final ArrayDeque<Runnable> pending = new ArrayDeque<>();
        final ArrayDeque<Runnable> cancelled = new ArrayDeque<>();
        @Override public void post(Runnable task, long delayMs) { pending.add(task); }
        @Override public void cancel(Runnable task) {
            pending.remove(task);
            if (cancelled.size() == 16) cancelled.removeFirst();
            cancelled.add(task);
        }
    }

    private final Loop loop = new Loop();
    private final PlaybackProgressTicker ticker = new PlaybackProgressTicker(loop, 17);
    private final PendingAudioSeek seek = new PendingAudioSeek();
    private int generation;
    private int samples;
    private boolean running;
    private boolean replaceFromSample;
    private float expectedSeek = Float.NaN;

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private void open() {
        int expected = ++generation;
        expectedSeek = Float.NaN;
        seek.clear();
        running = true;
        ticker.start(() -> {
            require(running && expected == generation, "retired account/track callback published");
            samples++;
            if (replaceFromSample) {
                replaceFromSample = false;
                open();
            }
        });
    }

    private void run(long seed) {
        Random rng = new Random(seed);
        for (int i = 0; i < 100000; i++) {
            switch (rng.nextInt(11)) {
                case 0 -> open();
                case 1 -> {
                    running = false;
                    ticker.stop();
                }
                case 2 -> {
                    Runnable callback = loop.pending.pollFirst();
                    if (callback != null) callback.run();
                }
                case 3 -> {
                    var callback = loop.cancelled.peek();
                    if (callback != null) {
                        int before = samples;
                        callback.run();
                        require(samples == before, "cancelled callback ran");
                    }
                }
                case 4 -> replaceFromSample = running;
                case 5 -> {
                    expectedSeek = 0f;
                    require(seek.set(0f), "zero seek rejected");
                }
                case 6 -> {
                    expectedSeek = rng.nextFloat();
                    require(seek.set(expectedSeek), "fractional seek rejected");
                }
                case 7 -> {
                    require(!seek.set(Float.NaN), "nonfinite seek accepted");
                    require(seek.takePosition(-9223372036854775807L) == -1, "unknown decoded duration consumed seek");
                }
                case 8 -> {
                    long actual = seek.takePosition(240001L);
                    long expected = Float.isNaN(expectedSeek) ? -1 : Math.round(240001d * expectedSeek);
                    require(expected == actual, "deferred seek position differs");
                    expectedSeek = Float.NaN;
                }
                case 9 -> {
                    require(seek.shouldFinish(true, false, .01f), "actual end lost");
                    require(seek.shouldFinish(false, true, .999f) == Float.isNaN(expectedSeek),
                            "transient near-end callback overrode pending seek");
                }
                case 10 -> {
                    int size = 2 + rng.nextInt(128), at = rng.nextInt(size);
                    require(MusicPrefetchPlan.nextIndex(size, at, rng.nextBoolean(), 2, false) == -1,
                            "repeat-one speculated on next song");
                }
            }
            require(loop.pending.size() == (running ? 1 : 0), "lost ticker or duplicate scheduling");
            require(seek.hasRequest() == !Float.isNaN(expectedSeek), "seek lifecycle diverged");
        }
        running = false;
        ticker.stop();
        require(loop.pending.isEmpty(), "ticker left alive at teardown");
        for (Runnable callback : loop.cancelled) callback.run();
    }

    public static void main(String[] args) {
        long start = System.nanoTime();
        int samples = 0;
        for (long seed : new long[]{0L, 4L, 37L, 2026L, 0x5eedL, Long.MIN_VALUE}) {
            var test = new PlaybackEnduranceTest();
            test.run(seed);
            samples += test.samples;
        }
        System.out.printf("Playback endurance: 600,000 transitions, %,d decoder samples (%.2fs host time)%n",
                samples, (System.nanoTime() - start) / 1_000_000_000.0);
    }
}
