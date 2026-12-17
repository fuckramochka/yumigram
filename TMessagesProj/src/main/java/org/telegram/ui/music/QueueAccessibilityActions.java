package org.telegram.ui.music;

import java.util.List;

/** An exposed node action belongs to the bound row and the actual queue it advertised. */
final class QueueAccessibilityActions<T> {
    static final int UP = 0, DOWN = 1, REMOVE = 2;
    // Private action namespace, distinct from Android/XML resources and badge actions.
    // Keep IDs for an unchanged node, but never reuse a retired ID for a recycled row.
    private static final int NAMESPACE = 0x4e000000;
    private static final int MASK = 0xff000000;
    private static final int LIMIT = NAMESPACE | 0x00fffffc;
    private static int nextId = NAMESPACE;
    private int firstId;
    private int position;
    private T row;
    private QueueGestureSnapshot<T> snapshot;

    record Edit(int from, int to, boolean remove) {}

    static boolean owns(int id) {
        return (id & MASK) == NAMESPACE;
    }

    void bind(T next) {
        if (row != next) {
            row = next;
            invalidate();
        }
    }

    void invalidate() {
        snapshot = null;
        firstId = 0;
    }

    private boolean validRow(int at, List<T> visible, T active, T liveActive) {
        if (row == null || active == null || active != liveActive || row == active
                || at < 0 || at >= visible.size() || visible.get(at) != row) return false;
        for (T track : visible) {
            if (track == active) return true;
        }
        return false;
    }

    private boolean matches(int at, List<T> visible, T active, List<T> live) {
        return snapshot != null && snapshot.targets(row) && at == position
                && snapshot.matches(active, visible) && snapshot.matches(active, live);
    }

    boolean expose(int at, List<T> visible, T active, T liveActive, List<T> live) {
        if (!validRow(at, visible, active, liveActive)) {
            invalidate();
            return false;
        }
        if (matches(at, visible, active, live)) return true;
        invalidate();
        QueueGestureSnapshot<T> candidate = new QueueGestureSnapshot<>(visible, active, row);
        if (!candidate.matches(liveActive, live) || nextId > LIMIT) return false;
        snapshot = candidate;
        position = at;
        firstId = nextId;
        nextId += 4;
        return true;
    }

    int id(int action, int size) {
        if (firstId == 0 || !allowed(action, position, size)) return 0;
        return firstId + action;
    }

    Edit resolve(int id, int at, List<T> visible, T active, T liveActive, List<T> live) {
        int action = id - firstId;
        if (firstId == 0 || !allowed(action, at, visible.size())
                || !validRow(at, visible, active, liveActive)
                || !matches(at, visible, active, live)) return null;
        return action == REMOVE ? new Edit(at, -1, true)
                : new Edit(at, action == UP ? at - 1 : at + 1, false);
    }

    private static boolean allowed(int action, int at, int size) {
        if (at < 0 || at >= size) return false;
        return switch (action) {
            case UP -> at > 0;
            case DOWN -> at + 1 < size;
            case REMOVE -> true;
            default -> false;
        };
    }
}
