package org.telegram.messenger;

/** Self-schedules a single UI progress sample; no timer thread can queue up stale samples. */
final class PlaybackProgressTicker {
    interface Scheduler {
        void post(Runnable task, long delayMs);
        void cancel(Runnable task);
    }

    private final Scheduler scheduler;
    private final long intervalMs;
    private Runnable active;

    PlaybackProgressTicker(Scheduler scheduler, long intervalMs) {
        this.scheduler = scheduler;
        this.intervalMs = intervalMs;
    }

    synchronized void start(Runnable sample) {
        stop();
        active = new Runnable() {
            @Override public void run() {
                synchronized (PlaybackProgressTicker.this) {
                    if (active != this) return;
                }
                try {
                    sample.run();
                } finally {
                    synchronized (PlaybackProgressTicker.this) {
                        // A notification delivered by sample can pause or replace
                        // playback synchronously. Do not reschedule the old source.
                        if (active == this) scheduler.post(this, intervalMs);
                    }
                }
            }
        };
        scheduler.post(active, 0);
    }

    synchronized void stop() {
        if (active == null) return;
        Runnable old = active;
        active = null;
        scheduler.cancel(old);
    }
}
