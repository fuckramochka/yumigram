package org.telegram.ui.music;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.RejectedExecutionException;

public final class MusicLibraryProjectionBackpressureTest {
    private static int assertions;
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        assertions++;
    }

    private static final class Queue implements Executor {
        final ArrayDeque<Runnable> queue = new ArrayDeque<>();
        int rejections;
        @Override public void execute(Runnable task) {
            if (rejections > 0) {
                rejections--;
                throw new RejectedExecutionException();
            }
            queue.addLast(task);
        }
        void drain() { while (!queue.isEmpty()) queue.removeFirst().run(); }
    }

    private static MusicLibraryProjection.Corpus corpus(int category, int count) {
        ArrayList<MusicLibraryProjection.Metadata> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            rows.add(new MusicLibraryProjection.Metadata(i, "title" + i, "artist" + (i % 11), "album" + (i % 13)));
        }
        return new MusicLibraryProjection.Corpus(category, rows);
    }

    private static MusicLibraryProjection.Request req(MusicLibraryProjection.Corpus corpus, long revision,
            String group, boolean[] flags, boolean rust) {
        return new MusicLibraryProjection.Request(1, 2, 3, revision, corpus, group, "", flags, rust);
    }

    private static Object privateField(Object object, String name) throws ReflectiveOperationException {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) System.load(args[0]);
        var tracks = corpus(MusicLibraryFilter.ALL, 500);
        boolean[] flags = new boolean[tracks.entries().size()];
        Queue worker = new Queue(), ui = new Queue();
        ArrayList<Long> delivered = new ArrayList<>();
        var projection = new MusicLibraryProjection.Worker(worker, ui, result -> {
            check(result.rows().size() == flags.length, "all track rows preserved");
            delivered.add(result.request().revision);
        });

        // R1 accumulates one callback with 500 rows for every completed request,
        // even if UI cannot drain them. R2 holds one ready result and one UI task.
        int completions = 128;
        for (int i = 0; i < completions; i++) {
            check(projection.submit(req(tracks, i, null, flags, false)), "accepted request " + i);
            worker.drain();
        }
        check(ui.queue.size() == 1,
                "completed-result UI queue has " + ui.queue.size() + " callbacks, expected 1");
        check(delivered.isEmpty(), "worker cannot apply rows inline");
        ui.drain();
        check(delivered.equals(List.of(127L)), "completed newest result only");

        projection.submit(req(tracks, 128, null, flags, false));
        worker.drain();
        projection.submit(req(tracks, 129, null, flags, false));
        ui.drain(); // queued result retired, but the newer worker run has not executed yet
        check(delivered.equals(List.of(127L)), "new request retires ready result before worker completion");
        worker.drain();
        ui.drain();
        check(delivered.equals(List.of(127L, 129L)), "new delivery rescheduled after empty UI drain");

        projection.submit(req(tracks, 130, null, flags, false));
        worker.drain();
        projection.submit(req(tracks, 131, null, flags, false)); // queued, not running
        projection.close(); // shutdownNow may remove this queued drain
        check(privateField(projection, "pending") == null && privateField(projection, "ready") == null,
                "close drops all queued request and result values");
        check(privateField(projection, "index") == null && privateField(projection, "indexedCorpus") == null,
                "close frees idle cached index even if a drain is scheduled");
        worker.queue.clear(); // executor's shutdownNow discarded the queued drain
        ui.drain();
        check(delivered.equals(List.of(127L, 129L)), "close rejects queued UI result");

        Queue retryWorker = new Queue(), retryUi = new Queue();
        retryUi.rejections = 1;
        var retry = new MusicLibraryProjection.Worker(retryWorker, retryUi, result -> delivered.add(result.request().revision));
        check(retry.submit(req(tracks, 132, null, flags, false)), "accepted first retry request");
        retryWorker.drain();
        check(retryUi.queue.isEmpty() && privateField(retry, "ready") == null, "rejected UI delivery releases ready payload");
        check(retry.submit(req(tracks, 133, null, flags, false)), "worker remains available after rejected UI dispatch");
        retryWorker.drain();
        retryUi.drain();
        check(delivered.equals(List.of(127L, 129L, 133L)), "later request recovers after transient rejection");

        Queue retireWorker = new Queue(), retireUi = new Queue();
        var retiredReady = new ArrayList<Long>();
        var retire = new MusicLibraryProjection.Worker(retireWorker, retireUi,
                result -> retiredReady.add(result.request().revision));
        retire.submit(req(tracks, 134, null, flags, false));
        retireWorker.drain();
        Object oldCache = privateField(retire, "index");
        check(oldCache != null && privateField(retire, "ready") != null, "indexed and ready before invalidation");
        retire.invalidate(false); // text changed but debounce has not yet submitted
        check(privateField(retire, "ready") == null && privateField(retire, "pending") == null,
                "immediate debounce invalidation releases completed result");
        check(privateField(retire, "index") == oldCache, "text change retains immutable index");
        retireUi.drain();
        check(retiredReady.isEmpty(), "obsolete result is never delivered during debounce");
        retire.submit(req(tracks, 135, null, flags, false));
        retire.invalidate(false); // queued worker has not taken pending request
        retireWorker.drain();
        check(retireUi.queue.isEmpty(), "queued obsolete request does no projection");
        retire.submit(req(tracks, 136, null, flags, false));
        retireWorker.drain();
        check(privateField(retire, "index") == oldCache, "next valid search reuses index");
        retire.invalidate(true); // switch tab/account corpus while next load is still pending
        check(privateField(retire, "index") == null && privateField(retire, "indexedCorpus") == null,
                "load retirement frees old corpus/index before new load arrives");
        retireUi.drain();
        check(retiredReady.isEmpty(), "old list result suppressed during load");
        retire.submit(req(tracks, 137, null, flags, false));
        retireWorker.drain();
        retireUi.drain();
        check(retiredReady.equals(List.of(137L)), "valid request rebuilds and delivers after invalidation");
        check(privateField(retire, "index") != oldCache, "retired corpus is rebuilt");

        // Drive the exact monitor transitions of a picked-up request whose
        // computation has not yet published. No sleep/time-sensitive thread race.
        var takeMethod = MusicLibraryProjection.Worker.class.getDeclaredMethod("take");
        var publishMethod = MusicLibraryProjection.Worker.class.getDeclaredMethod("publish", MusicLibraryProjection.Result.class);
        takeMethod.setAccessible(true);
        publishMethod.setAccessible(true);
        retire.submit(req(tracks, 138, null, flags, false));
        var active = (MusicLibraryProjection.Request) takeMethod.invoke(retire);
        Object activeCache = privateField(retire, "index");
        retire.invalidate(true);
        check(privateField(retire, "index") == activeCache, "cache still in use not cleared during active projection");
        retire.submit(req(tracks, 139, null, flags, false));
        publishMethod.invoke(retire, MusicLibraryProjection.synchronous(active));
        check(privateField(retire, "index") == null && privateField(retire, "ready") == null,
                "retired active projection clears its cache without publishing");
        retireWorker.drain(); retireUi.drain();
        check(retiredReady.equals(List.of(137L, 139L)), "new pending corpus survives old active retirement");
        retire.close();

        // Repeat with a real JVM single-thread executor and deterministic
        // Future barriers, without sleeps and with UI dispatch held by this thread.
        ExecutorService real = Executors.newSingleThreadExecutor();
        ConcurrentLinkedQueue<Runnable> realUi = new ConcurrentLinkedQueue<>();
        Thread owner = Thread.currentThread();
        ArrayList<Long> realDelivered = new ArrayList<>();
        var realProjection = new MusicLibraryProjection.Worker(real, command -> {
            if (Thread.currentThread() == owner) throw new AssertionError("projection dispatch must come from worker");
            realUi.add(command);
        }, result -> {
            check(Thread.currentThread() == owner, "delivery on UI owner");
            realDelivered.add(result.request().revision);
        });
        try {
            for (int i = 0; i < 64; i++) {
                check(realProjection.submit(req(tracks, i, null, flags, false)), "real worker submission");
                real.submit(() -> {}).get(10, TimeUnit.SECONDS);
            }
            check(realUi.size() == 1, "real JVM worker publishes only one UI drain");
            realUi.remove().run();
            check(realDelivered.equals(List.of(63L)), "real JVM worker delivers newest result");
        } finally {
            realProjection.close();
            real.shutdownNow();
            check(real.awaitTermination(10, TimeUnit.SECONDS), "real worker terminates");
        }

        // Exact grouped Java and candidate projection never call the download
        // predicate for top-level group rows. Null flags cannot be used for songs.
        for (int category : new int[]{MusicLibraryFilter.ARTISTS, MusicLibraryFilter.ALBUMS}) {
            var grouped = corpus(category, 500);
            var withFlags = MusicLibraryProjection.synchronous(req(grouped, 200, null, flags, false));
            if (args.length > 0 && !(args.length > 1 && args[1].equals("--absent"))) {
                var indexed = MusicLibraryFilter.snapshot(grouped.entries(), grouped.category(),
                        MusicLibraryProjection.Metadata::title, MusicLibraryProjection.Metadata::author,
                        MusicLibraryProjection.Metadata::album, true);
                check(MusicLibraryFilter.projectCandidate(indexed, category, null, "",
                        metadata -> { throw new AssertionError("group aggregate called download predicate"); }) != null,
                        "actual native group candidate available");
            }
            for (boolean rust : new boolean[]{false, true}) {
                var noFlags = req(grouped, 201, null, null, rust);
                check(privateField(noFlags, "downloaded") == null, "group headers allocate no copied download flags");
                var result = MusicLibraryProjection.synchronous(noFlags);
                check(withFlags.rows().size() == result.rows().size(), "group count parity without flags");
                for (int i = 0; i < result.rows().size(); i++) {
                    check(result.rows().get(i).sameContents(withFlags.rows().get(i)), "same aggregate contents");
                }
                Queue groupWorker = new Queue(), groupUi = new Queue();
                var groupedProjection = new MusicLibraryProjection.Worker(groupWorker, groupUi, ready -> {
                    check(ready.failure() == null, "worker treats aggregate without flags");
                    check(ready.rows().size() == withFlags.rows().size(), "worker aggregate count parity");
                    for (int i = 0; i < ready.rows().size(); i++) {
                        check(ready.rows().get(i).sameContents(withFlags.rows().get(i)), "worker exact aggregate contents");
                    }
                });
                groupedProjection.submit(noFlags);
                groupWorker.drain();
                groupUi.drain();
            }
            try {
                req(grouped, 202, "artist1", null, false);
                throw new AssertionError("child tracks require fresh captured flags");
            } catch (IllegalArgumentException expected) {
                assertions++;
            }
        }
        try {
            req(tracks, 203, null, null, false);
            throw new AssertionError("regular tracks require fresh captured flags");
        } catch (IllegalArgumentException expected) {
            assertions++;
        }
        System.out.println("PASS " + assertions + " worker backpressure/retirement/aggregate assertions; "
                + completions + " completed 500-row requests held one UI callback (host queues only)");
    }
}
