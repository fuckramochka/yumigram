package org.telegram.ui.music;

import org.junit.Test;
import org.telegram.messenger.MusicQueueOrder;
import java.util.*;
import static org.junit.Assert.*;

public class MusicQueueOrderTest {
    @Test public void bothPlaybackDirectionsRoundTrip() {
        List<Integer> songs = Arrays.asList(1, 2, 3);
        for (boolean forward : new boolean[]{true, false}) {
            List<Integer> queue = MusicQueueOrder.copy(songs, forward);
            assertEquals(forward ? songs : Arrays.asList(3, 2, 1), queue);
            assertEquals(songs, MusicQueueOrder.copy(queue, forward));
        }
    }

    @Test public void movesDuplicateBeforeCurrentWithoutLosingPosition() {
        List<String> queue = new ArrayList<>(Arrays.asList("old", "playing", "end"));
        assertTrue(MusicQueueOrder.insertNext(queue, "playing", "OLD", String::toLowerCase));
        assertEquals(Arrays.asList("playing", "OLD", "end"), queue);
    }

    @Test public void doesNotReplacePlayingOrEditStaleQueue() {
        List<String> queue = new ArrayList<>(Arrays.asList("one", "two"));
        assertFalse(MusicQueueOrder.insertNext(queue, "one", "ONE", String::toLowerCase));
        assertFalse(MusicQueueOrder.insertNext(queue, "missing", "two", String::toLowerCase));
        assertEquals(Arrays.asList("one", "two"), queue);
    }
}
