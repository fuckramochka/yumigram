package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.List;

/** A drag/swipe may edit only the queue and row it originally selected. */
final class QueueGestureSnapshot<T> {
    private final List<T> queue;
    private final T active;
    private final T selected;

    QueueGestureSnapshot(List<T> queue, T active, T selected) {
        this.queue = new ArrayList<>(queue);
        this.active = active;
        this.selected = selected;
    }

    boolean targets(T row) {
        return row == selected;
    }

    boolean matches(T liveActive, List<T> live) {
        if (active == null || liveActive != active || live.size() != queue.size()) return false;
        for (int i = 0; i < live.size(); i++) {
            if (live.get(i) != queue.get(i)) return false;
        }
        return true;
    }

    static boolean sameTrack(int aAccount, long aDialog, int aMessage, int bAccount, long bDialog, int bMessage) {
        return aAccount == bAccount && aDialog == bDialog && aMessage == bMessage;
    }
}
