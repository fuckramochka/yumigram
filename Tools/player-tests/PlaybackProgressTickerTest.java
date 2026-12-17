package org.telegram.messenger;

import java.util.ArrayDeque;

public final class PlaybackProgressTickerTest {
    private record Job(Runnable callback, long delay) {}
    private static final class Queue implements PlaybackProgressTicker.Scheduler {
        final ArrayDeque<Job> enqueued = new ArrayDeque<>();
        @Override public void post(Runnable callback, long delay) { enqueued.add(new Job(callback, delay)); }
        @Override public void cancel(Runnable callback) { enqueued.removeIf(job -> job.callback() == callback); }
        void run() { enqueued.remove().callback().run(); }
    }

    public static void main(String[] args) {
        Queue queue = new Queue();
        PlaybackProgressTicker ticker = new PlaybackProgressTicker(queue, 17);
        int[] a = {0}, b = {0};
        ticker.start(() -> a[0]++);
        check(queue.enqueued.size() == 1 && queue.enqueued.peek().delay() == 0, "first sample queued once");
        queue.run();
        check(a[0] == 1 && queue.enqueued.size() == 1 && queue.enqueued.peek().delay() == 17, "only next sample waits");
        Runnable stale = queue.enqueued.peek().callback();
        ticker.start(() -> b[0]++);
        check(queue.enqueued.size() == 1, "switch cancels old callback from queue");
        stale.run();
        check(a[0] == 1 && b[0] == 0 && queue.enqueued.size() == 1, "late callback cannot mutate the replacement");
        queue.run();
        check(b[0] == 1 && queue.enqueued.size() == 1, "new track progresses independently");
        ticker.stop();
        check(queue.enqueued.isEmpty(), "pause removes pending progress update");

        ticker.start(() -> ticker.start(() -> b[0]++));
        queue.run();
        check(queue.enqueued.size() == 1 && queue.enqueued.peek().delay() == 0, "reentrant replacement does not requeue old sample");
        queue.run();
        check(b[0] == 2, "replacement updates playback");
        ticker.start(ticker::stop);
        queue.run();
        check(queue.enqueued.isEmpty(), "pause during a synchronous notification cannot rearm");
        System.out.println("PlaybackProgressTickerTest: 9 checks passed");
    }
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
