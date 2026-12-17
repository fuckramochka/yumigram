package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.List;

/** The short-lived undo belongs to the visible queue from which the row was removed. */
final class PendingQueueRemoval<T> {
    private final List<T> afterRemoval;
    private final int position;
    private final T track;

    PendingQueueRemoval(List<T> afterRemoval, int position, T track) {
        this.afterRemoval = new ArrayList<>(afterRemoval);
        this.position = position;
        this.track = track;
    }

    boolean matches(List<T> queue) {
        if (queue == null || afterRemoval.size() != queue.size()) return false;
        // The player owns these wrappers. Matching message numbers alone is unsafe
        // across chats, accounts and rebuilt playback sessions.
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i) != afterRemoval.get(i)) return false;
        }
        return true;
    }

    int restore(List<T> visible, List<T> live) {
        if (!matches(live) || !matches(visible) || position < 0 || position > visible.size()) return -1;
        visible.add(position, track);
        return position;
    }
}
