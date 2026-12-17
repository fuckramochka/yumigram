package org.telegram.messenger.yumigram.player;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class FavoriteWriteQueueTest {
    private static final class DelayedDisk {
        final FavoriteWriteQueue queue = new FavoriteWriteQueue();
        final ArrayDeque<Runnable> io = new ArrayDeque<>();
        final Set<FavoriteWriteQueue.Key> files = new HashSet<>();
        long activeSlotOwner = 10;
        int writes;

        void submit(FavoriteWriteQueue.Key key, boolean desired) {
            queue.enqueue(io::add, key, desired, () -> key.owner() == activeSlotOwner, () -> {
                writes++;
                if (desired) files.add(key);
                else files.remove(key);
                return true;
            }, result -> {});
        }

        void drain() {
            while (!io.isEmpty()) io.removeFirst().run();
        }
    }

    @Test
    public void delayedAddThenRemoveDoesNotResurrectTheTrack() {
        DelayedDisk disk = new DelayedDisk();
        var track = new FavoriteWriteQueue.Key(10, 100);
        var other = new FavoriteWriteQueue.Key(10, 101);
        disk.submit(track, true);
        disk.submit(other, true);
        disk.submit(track, false);
        assertEquals(Boolean.FALSE, disk.queue.pending(track));

        disk.io.removeFirst().run();
        assertFalse(disk.files.contains(track));
        assertEquals(Boolean.FALSE, disk.queue.pending(track));
        disk.drain();

        assertEquals(Set.of(other), disk.files);
        assertEquals(2, disk.writes);
        assertNull(disk.queue.pending(track));
    }

    @Test
    public void delayedRemoveThenAddPreservesTheTrackOnDisk() {
        DelayedDisk disk = new DelayedDisk();
        var track = new FavoriteWriteQueue.Key(10, 100);
        disk.files.add(track);
        disk.submit(track, false);
        disk.submit(track, true);

        disk.io.removeFirst().run();
        assertTrue(disk.files.contains(track));
        assertEquals(Boolean.TRUE, disk.queue.pending(track));
        disk.drain();

        assertTrue(disk.files.contains(track));
        assertEquals(1, disk.writes);
    }

    @Test
    public void aWriteInFlightDoesNotClearTheNewerIntent() {
        DelayedDisk disk = new DelayedDisk();
        var track = new FavoriteWriteQueue.Key(10, 100);
        disk.queue.enqueue(disk.io::add, track, true, () -> true, () -> {
            // The newer tap happens after this job has started writing.
            disk.submit(track, false);
            disk.files.add(track);
            return true;
        }, result -> {});

        disk.io.removeFirst().run();
        assertEquals(Boolean.FALSE, disk.queue.pending(track));
        disk.drain();
        assertFalse(disk.files.contains(track));
        assertNull(disk.queue.pending(track));
    }

    @Test
    public void anAccountSlotChangeDoesNotAffectEitherOwnersOtherTracks() {
        DelayedDisk disk = new DelayedDisk();
        var oldTrack = new FavoriteWriteQueue.Key(10, 100);
        var sameDocumentForNewOwner = new FavoriteWriteQueue.Key(11, 100);
        var retained = new FavoriteWriteQueue.Key(10, 200);
        disk.files.add(retained);
        disk.submit(oldTrack, true);
        disk.activeSlotOwner = 11;
        disk.submit(sameDocumentForNewOwner, true);

        disk.drain();

        assertEquals(Set.of(retained, sameDocumentForNewOwner), disk.files);
        assertEquals(1, disk.writes);
        assertNull(disk.queue.pending(oldTrack));
    }
}
