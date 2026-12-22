package org.telegram.ui.Cells;

/** Main-thread state for one currently bound, opted-in ordinary document row. */
final class OrdinaryDownloadRate {
    static final long MIN_MS = 750, STALE_MS = 2500;
    private int account;
    private String file;
    private long generation, anchorTime, anchorBytes, lastAdvance, lastObservation, bytes, total;
    private double rate;
    private boolean sampled;

    long bind(int account, String file) {
        this.account = account;
        this.file = file;
        sampled = false;
        rate = 0;
        return ++generation;
    }

    void end(int account, String file, long ticket) {
        if (matches(account, file, ticket)) bind(account, null);
    }

    private boolean matches(int account, String file, long ticket) {
        return this.account == account && this.file != null && this.file.equals(file) && generation == ticket;
    }

    void sample(int account, String file, long ticket, long now, long bytes, long total) {
        if (!matches(account, file, ticket) || now < 0 || bytes < 0) return;
        if (sampled && now < lastObservation) return;
        lastObservation = now;
        if (total > 0 && bytes >= total) { end(account, file, ticket); return; }
        this.total = total;
        if (!sampled || bytes < this.bytes || now - lastAdvance >= STALE_MS) {
            sampled = true;
            rate = 0;
            anchorTime = lastAdvance = now;
            anchorBytes = bytes;
        } else if (bytes > this.bytes) {
            lastAdvance = now;
            if (now - anchorTime >= MIN_MS) {
                double next = (bytes - anchorBytes) * 1000.0 / (now - anchorTime);
                rate = rate == 0 ? next : .65 * rate + .35 * next;
                anchorTime = now;
                anchorBytes = bytes;
            }
        }
        this.bytes = bytes;
    }

    double bytesPerSecond(long now) {
        return sampled && now >= lastAdvance && now - lastAdvance < STALE_MS ? rate : 0;
    }

    /** Returns zero when ETA should not be shown; never manufactures a one-second estimate. */
    long etaSeconds(long now) {
        double active = bytesPerSecond(now);
        if (active <= 0 || total <= bytes) return 0;
        double remaining = (total - bytes) / active;
        return remaining >= 1 && remaining < Long.MAX_VALUE ? (long) Math.ceil(remaining) : 0;
    }
}
