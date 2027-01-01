package org.telegram.ui.music;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.Executor;

/**
 * Host allocation/retention diagnostic against the actual projection classes.
 * Compile unchanged against R1 and R2 snapshots. Not Android memory evidence.
 */
public final class MusicProjectionRetentionProbe {
    private static volatile Object sink;
    private static final int ROWS = 10_000;
    private static final int COMPLETIONS = 96;

    private static final class Queue implements Executor {
        final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        public void execute(Runnable task) { tasks.addLast(task); }
        void drain() { while (!tasks.isEmpty()) tasks.removeFirst().run(); }
    }

    private static MusicLibraryProjection.Corpus corpus(int category) {
        var entries = new ArrayList<MusicLibraryProjection.Metadata>(ROWS);
        for (int i = 0; i < ROWS; i++) entries.add(new MusicLibraryProjection.Metadata(
                i, "Track " + i, "Artist " + (i % 127), "Album " + (i % 341)));
        return new MusicLibraryProjection.Corpus(category, entries);
    }

    private static MusicLibraryProjection.Request request(MusicLibraryProjection.Corpus corpus,
            int revision, boolean[] flags) {
        return new MusicLibraryProjection.Request(1, 2, 3, revision, corpus,
                null, "", flags, false);
    }

    private static long heapAfterGc() {
        for (int i = 0; i < 3; i++) System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    @SuppressWarnings("deprecation") // Thread.getId also works on JDK 17.
    private static long groupRequestBytes(MusicLibraryProjection.Corpus corpus, boolean[] flags) {
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        if (!bean.isThreadAllocatedMemorySupported()) throw new AssertionError("allocation counter unavailable");
        bean.setThreadAllocatedMemoryEnabled(true);
        for (int i = 0; i < 5_000; i++) sink = request(corpus, i, flags);
        long id = Thread.currentThread().getId();
        long before = bean.getThreadAllocatedBytes(id);
        int samples = 10_000;
        for (int i = 0; i < samples; i++) sink = request(corpus, i, flags);
        long after = bean.getThreadAllocatedBytes(id);
        if (after <= before) throw new AssertionError("allocation counter did not advance");
        sink = null;
        return (after - before) / samples;
    }

    public static void main(String[] args) {
        boolean[] flags = new boolean[ROWS];
        var grouped = corpus(MusicLibraryFilter.ARTISTS);
        long bytes = groupRequestBytes(grouped, flags);

        // Prepare the index first. Retained heap delta measures the held UI
        // delivery backlog, not the first-use corpus/index/JIT allocation.
        var tracks = corpus(MusicLibraryFilter.ALL);
        var workerQueue = new Queue();
        var uiQueue = new Queue();
        long[] delivered = {-1, 0};
        var worker = new MusicLibraryProjection.Worker(workerQueue, uiQueue, result -> {
            if (result.failure() != null || result.rows().size() != ROWS) throw new AssertionError("row count or failure");
            delivered[0] = result.request().revision;
            delivered[1]++;
        });
        for (int i = 0; i < 12; i++) {
            worker.submit(request(tracks, -100+i, flags));
            workerQueue.drain(); uiQueue.drain();
        }
        delivered[0] = -1; delivered[1] = 0;
        long before = heapAfterGc();
        for (int i = 0; i < COMPLETIONS; i++) {
            worker.submit(request(tracks, i, flags));
            workerQueue.drain();
        }
        int callbacks = uiQueue.tasks.size();
        long held = heapAfterGc();
        uiQueue.drain();
        if (delivered[0] != COMPLETIONS - 1 || delivered[1] != callbacks) throw new AssertionError("wrong delivery accounting");
        long drained = heapAfterGc();
        worker.close();

        System.out.printf(Locale.ROOT,
                "group_request_bytes=%d blocked_ui_callbacks=%d completed_requests=%d rows_per_result=%d "
                + "blocked_heap_delta_bytes=%d released_after_drain_bytes=%d final_revision=%d%n",
                bytes, callbacks, COMPLETIONS, ROWS, held-before, held-drained, delivered[0]);
    }
}
