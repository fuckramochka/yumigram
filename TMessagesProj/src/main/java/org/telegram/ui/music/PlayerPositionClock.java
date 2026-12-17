package org.telegram.ui.music;

import java.util.function.LongSupplier;

/** Interpolates only while the decoder is actually advancing. */
final class PlayerPositionClock {
    static long durationMs(long decoderDurationMs, double metadataDurationSeconds) {
        if (decoderDurationMs > 0) return decoderDurationMs;
        if (!Double.isFinite(metadataDurationSeconds) || metadataDurationSeconds <= 0) return 0L;
        return Math.round(metadataDurationSeconds * 1000.0);
    }

    static long seekPositionMs(long durationMs, float fraction) {
        if (durationMs <= 0 || !Float.isFinite(fraction)) return 0L;
        return Math.round(durationMs * (double) Math.max(0f, Math.min(1f, fraction)));
    }

    private long positionMs;
    private long anchorUptimeMs;
    private boolean advancing;
    private float rate = 1f;

    void reset(long uptimeMs) {
        positionMs = 0;
        anchorUptimeMs = uptimeMs;
        advancing = false;
        rate = 1f;
    }

    /** An unavailable decoder position is not an observation of position zero. */
    long anchor(long actualPositionMs, long uptimeMs) {
        if (actualPositionMs >= 0) positionMs = actualPositionMs;
        anchorUptimeMs = uptimeMs;
        return positionMs;
    }

    long frame(long uptimeMs, boolean canAdvance, float playbackRate, LongSupplier actualPosition) {
        float nextRate = Float.isFinite(playbackRate) ? Math.max(.25f, playbackRate) : 1f;
        if (advancing != canAdvance || nextRate != rate) {
            anchor(actualPosition.getAsLong(), uptimeMs);
            advancing = canAdvance;
            rate = nextRate;
        }
        return advancing ? positionMs + Math.round(Math.max(0L, uptimeMs - anchorUptimeMs) * (double) rate)
                : positionMs;
    }
}
