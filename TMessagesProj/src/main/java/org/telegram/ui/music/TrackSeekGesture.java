package org.telegram.ui.music;

/** A transport gesture must never outlive the exact track instance it started on. */
final class TrackSeekGesture<T> {
    private T target;

    void begin(T displayed, T playing) {
        target = isCurrent(displayed, displayed, playing) ? displayed : null;
    }

    T preview(T displayed, T playing) {
        return isCurrent(target, displayed, playing) ? target : null;
    }

    T finish(T displayed, T playing) {
        T result = preview(displayed, playing);
        cancel();
        return result;
    }

    void cancel() {
        target = null;
    }

    static <T> boolean isCurrent(T target, T displayed, T playing) {
        return target != null && target == displayed && target == playing;
    }
}
