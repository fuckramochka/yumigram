package org.telegram.ui.music;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class PendingQueueRemovalTest {
    final Object a = new Object(), b = new Object(), c = new Object(), x = new Object();

    @Test public void regularUndoRestoresExactPositionWithoutChangingLiveSnapshot() {
        List<Object> live = Arrays.asList(a, c);
        List<Object> visible = new ArrayList<>(live);
        PendingQueueRemoval<Object> undo = new PendingQueueRemoval<>(visible, 1, b);
        assertEquals(1, undo.restore(visible, live));
        assertEquals(Arrays.asList(a, b, c), visible);
        assertEquals(Arrays.asList(a, c), live);
        assertEquals(-1, undo.restore(visible, live));
    }

    @Test public void newQueueWithSamePlayingTrackIsLeftAloneEvenBeforeUiRefresh() {
        List<Object> visible = new ArrayList<>(Arrays.asList(a, c));
        PendingQueueRemoval<Object> undo = new PendingQueueRemoval<>(visible, 1, b);
        List<Object> nextQueue = Arrays.asList(a, x);
        assertEquals(-1, undo.restore(visible, nextQueue));
        assertEquals(-1, undo.restore(new ArrayList<>(nextQueue), nextQueue));
        assertEquals(Arrays.asList(a, c), visible);
        assertEquals(Arrays.asList(a, x), nextQueue);
    }

    @Test public void reorderingOrEqualLookingReplacementsInvalidateOldUndo() {
        Object id = new String("same message");
        List<Object> after = Arrays.asList(a, id);
        PendingQueueRemoval<Object> undo = new PendingQueueRemoval<>(after, 0, b);
        assertFalse(undo.matches(Arrays.asList(id, a)));
        assertFalse(undo.matches(Arrays.asList(a, new String("same message"))));
        assertTrue(undo.matches(new ArrayList<>(after)));
    }
}
