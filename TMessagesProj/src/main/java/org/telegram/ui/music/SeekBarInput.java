package org.telegram.ui.music;

/** Keeps pointer ownership independent of a MotionEvent's changing pointer indices. */
final class SeekBarInput {
    static final int NO_POINTER = -1;
    private int pointer = NO_POINTER;

    void begin(int id) { pointer = id; }
    int pointer() { return pointer; }
    boolean isOwner(int id) { return pointer != NO_POINTER && pointer == id; }
    void cancel() { pointer = NO_POINTER; }

    static float target(float value) {
        return Float.isNaN(value) || Float.isInfinite(value) ? Float.NaN : Math.max(0f, Math.min(1f, value));
    }

    static float step(float position, boolean forward) {
        return target(position + (forward ? 0.05f : -0.05f));
    }
}
