package org.telegram.messenger;

/** Selects the next index for automatic continuation, never a manual wrap. */
final class MusicPrefetchPlan {
    private MusicPrefetchPlan() {}

    static int nextIndex(int size, int current, boolean ascending, int repeat, boolean forceLoop) {
        if (size < 2 || current < 0 || current >= size) return -1;
        if (repeat == 2 && !forceLoop) return -1; // Repeat one does not fetch a different song.
        int next = current + (ascending ? 1 : -1);
        if (next >= 0 && next < size) return next;
        if (repeat == 0 && !forceLoop) return -1;
        return next < 0 ? size - 1 : 0;
    }
}
