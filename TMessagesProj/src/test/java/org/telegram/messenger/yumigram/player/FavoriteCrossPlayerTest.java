package org.telegram.messenger.yumigram.player;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

public class FavoriteCrossPlayerTest {
    private static final class SharedLibrary {
        final FavoriteWriteQueue queue = new FavoriteWriteQueue();
        final ArrayDeque<Runnable> yumiIo = new ArrayDeque<>();
        final ArrayDeque<Runnable> nativeIo = new ArrayDeque<>();
        final Set<FavoriteWriteQueue.Key> metadata = new HashSet<>();
        final Map<Long, List<String>> prefs = new HashMap<>();
        final List<FavoriteWriteQueue.Result> outcomes = new ArrayList<>();
        long slotOwner = 10;
        boolean fail;

        void submit(boolean nativePlayer, long owner, long id, boolean want, String ref) {
            var key = new FavoriteWriteQueue.Key(owner, id);
            queue.enqueue((nativePlayer ? nativeIo : yumiIo)::add, key, want, () -> slotOwner == owner, () -> {
                if (fail) return false;
                if (want) metadata.add(key);
                else metadata.remove(key);
                prefs.put(owner, FavoriteReferences.withDesired(prefs.getOrDefault(owner, List.of()), id, want, ref));
                return true;
            }, outcomes::add);
        }

        boolean heart(long owner, long id) {
            var key = new FavoriteWriteQueue.Key(owner, id);
            Boolean pending = queue.pending(key);
            return pending != null ? pending : metadata.contains(key)
                    || FavoriteReferences.contains(prefs.getOrDefault(owner, List.of()), id);
        }
    }

    @Test
    public void nativeRemoveClearsAPersistedNewPlayerFavoriteAndLeavesOtherTracks() {
        SharedLibrary lib = new SharedLibrary();
        lib.submit(false, 10, 40, true, "101:1:40");
        lib.submit(false, 10, 41, true, "101:2:41");
        lib.yumiIo.removeFirst().run();
        lib.yumiIo.removeFirst().run();
        assertTrue(lib.heart(10, 40));
        assertTrue(FavoriteReferences.contains(lib.prefs.get(10L), 40));

        lib.submit(true, 10, 40, false, "103:6:40");
        assertFalse(lib.heart(10, 40)); // optimistic before physical I/O
        assertEquals(2, lib.outcomes.size()); // no success reported at submission
        lib.nativeIo.removeFirst().run();

        assertFalse(lib.heart(10, 40)); // reopening after pending state is gone
        assertTrue(lib.heart(10, 41));
        assertEquals(List.of("101:2:41"), lib.prefs.get(10L));
        assertEquals(FavoriteWriteQueue.Result.APPLIED, lib.outcomes.get(2));
    }

    @Test
    public void repeatedCrossPlayerAddsDoNotInvertOrDuplicateAFavorite() {
        SharedLibrary lib = new SharedLibrary();
        lib.submit(true, 10, 40, true, "101:1:40");
        lib.submit(false, 10, 40, true, "222:2:40");
        assertTrue(lib.heart(10, 40));
        lib.yumiIo.removeFirst().run();
        lib.nativeIo.removeFirst().run();

        assertEquals(List.of("222:2:40"), lib.prefs.get(10L));
        assertEquals(List.of(FavoriteWriteQueue.Result.APPLIED, FavoriteWriteQueue.Result.SUPERSEDED), lib.outcomes);
        assertTrue(lib.heart(10, 40));
    }

    @Test
    public void oldNativeIntentCannotAlterTheNewOwnersReferences() {
        SharedLibrary lib = new SharedLibrary();
        lib.prefs.put(10L, List.of("111:1:40", "444:1:43"));
        lib.submit(true, 10, 40, false, null);
        lib.slotOwner = 20;
        lib.submit(false, 20, 40, true, "222:2:40");
        lib.yumiIo.removeFirst().run();
        lib.nativeIo.removeFirst().run();

        assertEquals(List.of("111:1:40", "444:1:43"), lib.prefs.get(10L));
        assertEquals(List.of("222:2:40"), lib.prefs.get(20L));
        assertEquals(FavoriteWriteQueue.Result.FAILED, lib.outcomes.get(1));
    }

    @Test
    public void aFailedWriteDropsOptimisticStateAndDoesNotReportSuccess() {
        SharedLibrary lib = new SharedLibrary();
        lib.fail = true;
        lib.submit(true, 10, 40, true, "111:1:40");
        assertTrue(lib.heart(10, 40));
        assertTrue(lib.outcomes.isEmpty());
        lib.nativeIo.removeFirst().run();
        assertFalse(lib.heart(10, 40));
        assertEquals(List.of(FavoriteWriteQueue.Result.FAILED), lib.outcomes);
    }

    @Test
    public void deleteCleansLegacyAliasesButNotAnUnrelatedIdWithTheSameTrailingDigits() {
        List<String> before = List.of("111:1:40", "111:2:140", "222:2:40", "222:3:4");
        assertEquals(List.of("111:2:140", "222:3:4"), FavoriteReferences.withDesired(before, 40, false, null));
        assertEquals(List.of("111:1:40", "111:2:140", "222:3:4"),
                FavoriteReferences.withDesired(before, 40, true, "333:3:40"));
    }
    @Test
    public void nativeSubmissionReturnsWhileAnotherWriteOwnsTheDiskLock() throws Exception {
        FavoriteWriteQueue queue = new FavoriteWriteQueue();
        var worker = Executors.newSingleThreadExecutor();
        var caller = Executors.newSingleThreadExecutor();
        var firstWriting = new CountDownLatch(1);
        var unblockFirst = new CountDownLatch(1);
        var nativeFinished = new CountDownLatch(1);
        try {
            queue.enqueue(worker, new FavoriteWriteQueue.Key(10, 40), true, () -> true, () -> {
                firstWriting.countDown();
                try {
                    return unblockFirst.await(3, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }, result -> {});
            assertTrue(firstWriting.await(2, TimeUnit.SECONDS));

            caller.submit(() -> queue.enqueue(worker, new FavoriteWriteQueue.Key(10, 41), true,
                    () -> true, () -> true, result -> nativeFinished.countDown())).get(1, TimeUnit.SECONDS);
            assertEquals(1, nativeFinished.getCount());
            unblockFirst.countDown();
            assertTrue(nativeFinished.await(2, TimeUnit.SECONDS));
        } finally {
            unblockFirst.countDown();
            caller.shutdownNow();
            worker.shutdownNow();
        }
    }

}
