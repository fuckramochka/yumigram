package org.telegram.ui.music;

/** Closed-form critically damped spring. Retargeting keeps position and velocity continuous. */
final class LyricsSpring {
    private final double frequency;
    private final double positionTolerance;
    private final double velocityTolerance;
    private double value;
    private double velocity;
    private double target;

    LyricsSpring(double frequency, double positionTolerance, double velocityTolerance) {
        this.frequency = frequency;
        this.positionTolerance = positionTolerance;
        this.velocityTolerance = velocityTolerance;
    }

    void reset(double value) {
        this.value = target = value;
        velocity = 0;
    }

    void retarget(double target) {
        this.target = target;
    }

    /** Reconcile a measured/quantized position without throwing away the in-flight velocity. */
    void rebase(double value) {
        this.value = value;
    }

    void finish() {
        reset(target);
    }

    double value() {
        return value;
    }

    double velocity() {
        return velocity;
    }

    boolean moving() {
        return Math.abs(value - target) > positionTolerance || Math.abs(velocity) > velocityTolerance;
    }

    /** Adapted to real frame time, not a fixed step; snap after a long UI stall. */
    void advance(double seconds) {
        if (seconds <= 0) return;
        if (seconds > .15 || !Double.isFinite(seconds)) {
            finish();
            return;
        }
        double error = value - target;
        double b = velocity + frequency * error;
        double decay = Math.exp(-frequency * seconds);
        value = target + (error + b * seconds) * decay;
        velocity = (velocity - frequency * b * seconds) * decay;
        if (!moving()) finish();
    }
}
