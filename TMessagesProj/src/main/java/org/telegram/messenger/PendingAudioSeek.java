package org.telegram.messenger;

/** Stores a fractional seek until the local decoder exposes a real duration. */
final class PendingAudioSeek {
    private float progress = Float.NaN;

    boolean hasRequest() {
        return !Float.isNaN(progress);
    }

    boolean set(float value) {
        if (!Float.isFinite(value)) return false;
        progress = Math.max(0f, Math.min(1f, value));
        return true;
    }

    void clear() {
        progress = Float.NaN;
    }

    /** IDLE/BUFFERING near-tail is only a heuristic; a deferred seek wins that race. */
    boolean shouldFinish(boolean decoderEnded, boolean nearEndFallback, float lastProgress) {
        return decoderEnded || (nearEndFallback && lastProgress >= .999f && !hasRequest());
    }

    long takePosition(long durationMs) {
        if (durationMs <= 0 || !hasRequest()) return -1;
        long targetMs = Math.round(durationMs * (double) progress);
        clear();
        return targetMs;
    }
}
