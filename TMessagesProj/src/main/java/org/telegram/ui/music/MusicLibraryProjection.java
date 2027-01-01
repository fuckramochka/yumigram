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
            if (downloaded.length != corpus.entries().size()) throw new IllegalArgumentException("downloaded size");
            this.downloaded = downloaded.clone();
        }

        boolean downloaded(Metadata value) { return downloaded[value.sourceIndex()]; }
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

    /** Single queued drain, one executing request and at most one latest pending request.
     * The supplied delivery callback must not strongly retain Android objects.
     */
    static final class Worker {
        private final Executor worker, ui;
        private final Consumer<Result> deliver;
        private Request pending;
        private boolean running, closed;
        // Worker-only cache, immutable values. Each new Corpus rebuilds the index once.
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

        synchronized void close() {
            closed = true;
            pending = null;
        }

        private synchronized Request take() {
            if (closed || pending == null) {
                running = false;
                return null;
            }
            Request request = pending;
            pending = null;
            return request;
        }

        private synchronized boolean isClosed() { return closed; }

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
                final Result completed = result;
                if (!isClosed()) ui.execute(() -> {
                    if (!isClosed()) deliver.accept(completed);
                });
            }
        }
    }
}
