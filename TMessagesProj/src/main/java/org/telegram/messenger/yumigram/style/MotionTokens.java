package org.telegram.messenger.yumigram.style;

/** Motion tokens; also exposed to clients that animate style transitions. */
public final class MotionTokens {

    public final boolean spring;
    /** Percentage of the standard Telegram animation duration. */
    public final int durationPercent;
    public final float pressScale;

    public MotionTokens(boolean spring, int durationPercent, float pressScale) {
        this.spring = spring;
        this.durationPercent = durationPercent;
        this.pressScale = pressScale;
    }

    public long duration(long base) {
        return Math.max(1L, base * durationPercent / 100L);
    }

    public static MotionTokens telegram() {
        return new MotionTokens(false, 100, 0.97f);
    }

    public static MotionTokens reduced() {
        return new MotionTokens(false, 1, 1f);
    }

    /** Short, restrained motion for switching Yumi spaces and expanding modules. */
    public static MotionTokens yumi() {
        return new MotionTokens(true, 105, 0.96f);
    }

    /** MD3 emphasized motion. */
    public static MotionTokens md3() {
        return new MotionTokens(true, 120, 0.96f);
    }

    /** iOS-like springy motion. */
    public static MotionTokens glass() {
        return new MotionTokens(true, 110, 0.95f);
    }
}
