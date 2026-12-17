package org.telegram.ui;

/** Prevents optimistic mini-player input for an old track reaching a replacement track. */
final class MiniPlayerTrackAction<T> {
    private T bound;
    private T drag;

    boolean bind(T track) {
        if (bound == track) return false;
        bound = track;
        cancelDrag();
        return true;
    }

    T boundTrack() {
        return bound;
    }

    boolean canAct(T playing) {
        return bound != null && bound == playing;
    }

    boolean startDrag(T playing) {
        drag = canAct(playing) ? playing : null;
        return drag != null;
    }

    boolean canPreview(T playing) {
        return canAct(playing) && drag == playing;
    }

    T finishDrag(T playing) {
        T accepted = canPreview(playing) ? drag : null;
        cancelDrag();
        return accepted;
    }

    void cancelDrag() {
        drag = null;
    }
}
