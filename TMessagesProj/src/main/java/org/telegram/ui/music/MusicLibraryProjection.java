package org.telegram.ui.music;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/** Value-only music projections. Android objects remain with the dialog on the UI thread. */
final class MusicLibraryProjection {
    private MusicLibraryProjection() {}

    record Metadata(int sourceIndex, String title, String author, String album) {}

    record Corpus(int category, List<Metadata> entries) {
        Corpus {
            entries = List.copyOf(entries);
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).sourceIndex() != i) throw new IllegalArgumentException("source index");
            }
        }

        private List<MusicLibraryFilter.Entry<Metadata>> index(boolean useRust) {
            return MusicLibraryFilter.snapshot(entries, category, Metadata::title, Metadata::author, Metadata::album, useRust);
        }
    }

    /** Main-thread lifecycle/revision fence. Invalidate immediately on input, not after debounce. */
    static final class Gate {
        private long load;
        private long revision;
        private boolean started;

        void start() { started = true; ++revision; }
        void stop() { started = false; ++revision; }
        void beginLoad(long token) { load = token; ++revision; }
        long next() { return ++revision; }
        void invalidate() { ++revision; }
        boolean accepts(long token, long version) {
            return started && token == load && version == revision;
        }
    }

    /** Group headers contain counts only; neither Java nor native projection reads media state. */
    static boolean needsDownloads(Corpus corpus, String group) {
        return group != null || (corpus.category() != MusicLibraryFilter.ARTISTS
                && corpus.category() != MusicLibraryFilter.ALBUMS);
    }

    static final class Request {
        final int account;
        final long user, load, revision;
        final Corpus corpus;
        final String group, query;
        final boolean useRust;
        private final boolean[] downloaded;

        Request(int account, long user, long load, long revision, Corpus corpus,
                String group, String query, boolean[] downloaded) {
            this(account, user, load, revision, corpus, group, query, downloaded, false);
        }

        Request(int account, long user, long load, long revision, Corpus corpus,
                String group, String query, boolean[] downloaded, boolean useRust) {
            this.useRust = useRust;
            this.account = account;
            this.user = user;
            this.load = load;
            this.revision = revision;
            this.corpus = Objects.requireNonNull(corpus);
            this.group = group;
            this.query = Objects.requireNonNull(query);
            if (needsDownloads(corpus, group)) {
                if (downloaded == null || downloaded.length != corpus.entries().size()) {
                    throw new IllegalArgumentException("downloaded size");
                }
                this.downloaded = downloaded.clone();
            } else {
                // The grouped top-level result has no song rows. Do not copy an
                // unused bitmap; even a caller supplying flags cannot retain it.
                this.downloaded = null;
            }
        }

        boolean downloaded(Metadata value) {
            if (downloaded == null) throw new IllegalStateException("aggregate has no downloaded flags");
            return downloaded[value.sourceIndex()];
        }
    }

    record Result(Request request, List<MusicLibraryFilter.Row<Metadata>> rows, RuntimeException failure) {}

    private static Result project(Request req, List<MusicLibraryFilter.Entry<Metadata>> index) {
        return new Result(req, List.copyOf(MusicLibraryFilter.project(index, req.corpus.category(),
                req.group, req.query, req::downloaded, req.useRust)), null);
    }

    /** UI-thread fallback if the candidate worker is unavailable. Uses the same immutable request. */
    static Result synchronous(Request request) {
        return new Result(request, List.copyOf(MusicLibraryFilter.projectLegacy(request.corpus.index(false),
                request.corpus.category(), request.group, request.query, request::downloaded)), null);
    }

    /** Single queued worker drain, one executing request and at most one latest pending request.
     * Completed results use one replaceable slot and one queued UI drain; no per-result
     * Runnable retains a full obsolete result if the UI queue is busy.
     * The supplied delivery callback must not strongly retain Android objects.
     */
    static final class Worker {
        private final Executor worker, ui;
        private final Consumer<Result> deliver;
        private Request pending;
        private Result ready;
        private boolean running, processing, closed, deliveryScheduled, discardCache;
        private long epoch, activeEpoch;
        // Cache used by the worker only during processing. The UI may clear it
        // under the same monitor when no projection is using it.
        private Corpus indexedCorpus;
        private boolean indexedNative;
        private List<MusicLibraryFilter.Entry<Metadata>> index;

        Worker(Executor worker, Executor ui, Consumer<Result> deliver) {
            this.worker = worker;
            this.ui = ui;
            this.deliver = deliver;
        }

        synchronized boolean submit(Request request) {
            if (closed) return false;
            pending = request;
            ++epoch;
            // The caller has issued a newer revision; do not retain an older
            // result solely because its UI drain has not been dispatched yet.
            ready = null;
            if (!running) {
                running = true;
                try {
                    worker.execute(this::drain);
                } catch (RejectedExecutionException rejected) {
                    running = false;
                    pending = null;
                    return false;
                }
            }
            return true;
        }

        /** Drop obsolete work now, rather than retaining it until the next query/load. */
        synchronized void invalidate(boolean corpusChanged) {
            ++epoch;
            pending = null;
            ready = null;
            if (corpusChanged) {
                if (processing) discardCache = true;
                else clearIndex();
            }
        }

        synchronized void close() {
            closed = true;
            invalidate(true);
        }

        private void clearIndex() {
            discardCache = false;
            indexedCorpus = null;
            indexedNative = false;
            index = null;
        }

        private synchronized Request take() {
            if (closed || pending == null) {
                running = false;
                processing = false;
                if (closed) clearIndex();
                return null;
            }
            Request request = pending;
            pending = null;
            processing = true;
            activeEpoch = epoch;
            return request;
        }

        private void publish(Result completed) {
            synchronized (this) {
                processing = false;
                if (closed || discardCache) clearIndex();
                if (closed || activeEpoch != epoch || pending != null) return;
                ready = completed;
                if (deliveryScheduled) return;
                deliveryScheduled = true;
            }
            try {
                // This runnable captures the worker, never a particular result.
                ui.execute(this::deliverLatest);
            } catch (RejectedExecutionException rejected) {
                // A rejected UI executor cannot display this result. Release it
                // and leave future requests able to schedule another delivery.
                synchronized (this) {
                    ready = null;
                    deliveryScheduled = false;
                }
            }
        }

        private void deliverLatest() {
            Result completed;
            synchronized (this) {
                deliveryScheduled = false;
                if (closed) {
                    ready = null;
                    return;
                }
                completed = ready;
                ready = null;
            }
            // Owner/generation validation takes place on the UI thread. A
            // concurrently retired owner cannot publish an old result.
            if (completed != null) deliver.accept(completed);
        }

        private void drain() {
            for (Request request; (request = take()) != null; ) {
                Result result;
                try {
                    if (indexedCorpus != request.corpus || indexedNative != request.useRust) {
                        index = request.corpus.index(request.useRust);
                        indexedCorpus = request.corpus;
                        indexedNative = request.useRust;
                    }
                    result = project(request, index);
                } catch (RuntimeException failure) {
                    result = new Result(request, List.of(), failure);
                }
                publish(result);
            }
        }
    }
}
