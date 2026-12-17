package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.List;

public final class QueueAccessibilityActionsTest {
    private static int count;

    record Song(int account, long dialog, int id) {}

    private static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        count++;
    }

    public static void main(String[] args) {
        var first = new Song(1, 10, 1);
        var active = new Song(1, 10, 2);
        var last = new Song(1, 10, 3);
        var displayed = new ArrayList<>(List.of(first, active, last));
        var live = new ArrayList<>(displayed);
        var firstNode = new QueueAccessibilityActions<Song>();
        firstNode.bind(first);
        check(firstNode.expose(0, displayed, active, active, live), "first editable row exposed");
        check(firstNode.id(QueueAccessibilityActions.UP, 3) == 0, "no upward move at first row");
        int down = firstNode.id(QueueAccessibilityActions.DOWN, 3);
        int remove = firstNode.id(QueueAccessibilityActions.REMOVE, 3);
        check(down != 0 && remove != 0 && down != remove, "valid distinct down/remove IDs");
        check(QueueAccessibilityActions.owns(down) && !QueueAccessibilityActions.owns(16), "ordinary click not intercepted");
        check(firstNode.expose(0, displayed, active, active, live)
                && firstNode.id(QueueAccessibilityActions.DOWN, 3) == down, "same row and queue keep the same IDs");

        var lastNode = new QueueAccessibilityActions<Song>();
        lastNode.bind(last);
        check(lastNode.expose(2, displayed, active, active, live), "last editable row exposed");
        check(lastNode.id(QueueAccessibilityActions.DOWN, 3) == 0, "no downward move at last row");
        check(lastNode.id(QueueAccessibilityActions.UP, 3) != 0, "last row can move up");
        check(lastNode.resolve(down, 2, displayed, active, active, live) == null, "foreign node ID cannot act");
        var downEdit = firstNode.resolve(down, 0, displayed, active, active, live);
        check(downEdit != null && !downEdit.remove() && downEdit.from() == 0 && downEdit.to() == 1,
                "move down by one while retaining active track");
        check(firstNode.resolve(remove, 1, displayed, active, active, live) == null, "same node at wrong adapter position rejects");
        check(firstNode.resolve(remove, 0, displayed, active, last, live) == null, "playback changed");
        check(firstNode.resolve(remove, 0, displayed, active, active, List.of(first, last, active)) == null,
                "same items in a different live order rejects");
        check(firstNode.resolve(remove, 0, displayed, active, active, List.of(new Song(1, 10, 1), active, last)) == null,
                "same logical message in a rebuilt wrapper rejects");
        check(firstNode.resolve(remove, 0, displayed, active, active, List.of(new Song(2, 10, 1), active, last)) == null,
                "same message/chat on a different account rejects");

        var removeEdit = firstNode.resolve(remove, 0, displayed, active, active, live);
        check(removeEdit != null && removeEdit.remove() && removeEdit.from() == 0, "removal resolves original row");
        var shortened = new ArrayList<>(displayed);
        Song removed = shortened.remove(removeEdit.from());
        var undo = new PendingQueueRemoval<>(shortened, removeEdit.from(), removed);
        check(undo.restore(new ArrayList<>(shortened), List.of(last, active)) == -1, "Undo refuses changed queue");
        check(undo.restore(shortened, List.of(active, last)) == 0 && shortened.equals(displayed), "ordinary Undo restores original order");

        firstNode.invalidate(); // UI commits and retires the ID before mutating a queue.
        check(firstNode.resolve(remove, 0, displayed, active, active, live) == null, "action cannot be replayed after commit");
        firstNode.bind(null);
        firstNode.bind(last);
        check(firstNode.expose(2, displayed, active, active, live), "recycled row gets a new node binding");
        check(firstNode.id(QueueAccessibilityActions.REMOVE, 3) != remove
                && firstNode.resolve(remove, 2, displayed, active, active, live) == null, "stale cached node cannot mutate recycled row");
        firstNode.bind(active);
        check(!firstNode.expose(1, displayed, active, active, live), "current track is protected");
        check(!firstNode.expose(1, displayed, null, null, live), "no active queue is not editable");
        firstNode.bind(last);
        check(!firstNode.expose(1, List.of(first, last), active, active, List.of(first, last)),
                "cannot edit a queue that does not include its active track");
        System.out.printf("Queue accessibility: %d binding, boundary, identity, stale delivery and Undo checks passed%n", count);
    }
}
