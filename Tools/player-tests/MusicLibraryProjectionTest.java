package org.telegram.ui.music;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

public final class MusicLibraryProjectionTest {
    private record Track(int identity, String title, String author, String album, boolean downloaded) {}
    private static int checks;

    private static void check(boolean result, String description) {
        if (!result) throw new AssertionError(description);
        ++checks;
    }

    private static MusicLibraryProjection.Corpus corpus(List<Track> tracks, int category) {
        var metadata = new ArrayList<MusicLibraryProjection.Metadata>(tracks.size());
        for (int i = 0; i < tracks.size(); i++) {
            Track track = tracks.get(i);
            metadata.add(new MusicLibraryProjection.Metadata(i, track.title, track.author,
                    category == MusicLibraryFilter.ALBUMS ? track.album : ""));
        }
        return new MusicLibraryProjection.Corpus(category, metadata);
    }

    private static boolean[] downloaded(List<Track> tracks) {
        var result = new boolean[tracks.size()];
        for (int i = 0; i < result.length; i++) result[i] = tracks.get(i).downloaded;
        return result;
    }

    private static void oracle(List<Track> tracks, int category, String group, String query) {
        var expected = MusicLibraryFilter.project(
                MusicLibraryFilter.snapshot(tracks, category, Track::title, Track::author, Track::album),
                category, group, query, Track::downloaded);
        var req = new MusicLibraryProjection.Request(2, 7, 11, 19, corpus(tracks, category),
                group, query, downloaded(tracks));
        var result = MusicLibraryProjection.synchronous(req);
        var actual = result.rows();
        check(result.request() == req && result.failure() == null, "request echo");
        check(expected.size() == actual.size(), "row count");
        for (int i = 0; i < expected.size(); i++) {
            MusicLibraryFilter.Row<Track> a = expected.get(i);
            MusicLibraryFilter.Row<MusicLibraryProjection.Metadata> b = actual.get(i);
            check((a.song == null) == (b.song == null), "row kind");
            if (a.song != null) {
                check(a.song == tracks.get(b.song.sourceIndex()), "exact wrapper identity and stable order");
                check(a.title.equals(b.title) && a.author.equals(b.author), "display metadata");
                check(a.downloaded == b.downloaded, "downloaded captured state");
            } else {
                check(a.groupName.equals(b.groupName) && a.groupCount == b.groupCount, "group identity and count");
            }
        }
    }

    private static final class Queue implements Executor {
        final ArrayDeque<Runnable> queue = new ArrayDeque<>();
        @Override public void execute(Runnable r) { queue.addLast(r); }
        void one() { queue.removeFirst().run(); }
        void drain() { while (!queue.isEmpty()) one(); }
    }

    public static void main(String[] args) {
        var tracks = new ArrayList<Track>();
        String[] terms = {null, "", "A", "a", "É", "e\u0301", "I", "İ", "ı", "ß", "雪", "☃", "😀", "\ud800", "𐐀", "a\0b", "  a  "};
        var random = new Random(0xd04);
        for (int i = 0; i < 500; i++) tracks.add(new Track(i % 23, terms[random.nextInt(terms.length)],
                terms[random.nextInt(terms.length)], terms[random.nextInt(terms.length)], random.nextBoolean()));
        tracks.add(tracks.get(0));
        tracks.add(tracks.get(0));
        for (int category = 0; category <= 5; category++) {
            for (String query : new String[]{"", "  ", " A ", "é", "E\u0301", "İ", "i", "\ud800", "😀", "雪", "ß", "a\0b"}) {
                oracle(tracks, category, null, query);
                if (category == 4 || category == 5) for (String group : terms) oracle(tracks, category, group, query);
            }
            oracle(List.of(), category, null, "");
        }

        // Defensive input copies (editing caller collection or download flags cannot change a submitted projection).
        var mutable = new ArrayList<MusicLibraryProjection.Metadata>();
        mutable.add(new MusicLibraryProjection.Metadata(0, "Song", "Author", "Album"));
        var corpus = new MusicLibraryProjection.Corpus(MusicLibraryFilter.DOWNLOADS, mutable);
        mutable.clear();
        boolean[] flags = {true};
        var req = new MusicLibraryProjection.Request(2, 7, 11, 19, corpus, null, "", flags);
        flags[0] = false;
        check(MusicLibraryProjection.synchronous(req).rows().size() == 1, "immutable input");
        check(!req.useRust, "legacy request defaults off");
        var nativeReq = new MusicLibraryProjection.Request(2, 7, 11, 19, corpus, null, "", new boolean[]{true}, true);
        check(nativeReq.useRust, "explicit candidate flag captured by owner");
        check(MusicLibraryProjection.synchronous(nativeReq).rows().size() == 1, "candidate rejection uses Java synchronous fallback");

        Queue worker = new Queue(), ui = new Queue();
        var gate = new MusicLibraryProjection.Gate();
        var applied = new ArrayList<Long>();
        var rejected = new ArrayList<Long>();
        var projection = new MusicLibraryProjection.Worker(worker, ui, result -> {
            var r = result.request();
            (gate.accepts(r.load, r.revision) && r.account == 2 && r.user == 7 ? applied : rejected).add(r.revision);
        });
        gate.start();
        gate.beginLoad(11);
        var many = corpus(tracks, MusicLibraryFilter.ALL);
        boolean[] downloads = downloaded(tracks);
        long first = gate.next();
        check(projection.submit(new MusicLibraryProjection.Request(2, 7, 11, first, many, null, "a", downloads)), "submit");
        check(worker.queue.size() == 1 && ui.queue.isEmpty() && applied.isEmpty(), "no UI/worker processing inline");
        worker.one(); // result is queued on UI, deliberately held
        check(ui.queue.size() == 1 && applied.isEmpty(), "worker only publishes result");
        long last = 0;
        for (int i = 0; i < 1000; i++) {
            gate.invalidate();
            last = gate.next();
            check(projection.submit(new MusicLibraryProjection.Request(2, 7, 11, last, many, null, "q" + i, downloads)), "latest pending request");
        }
        check(worker.queue.size() == 1, "1,000 requests have only one scheduled drain");
        worker.drain();
        check(ui.queue.size() == 1 && applied.isEmpty(), "coalesced to one UI drain with latest result");
        ui.drain();
        check(applied.equals(List.of(last)) && rejected.isEmpty(), "latest query wins without delivering stale completed result");

        long debounce = gate.next();
        projection.submit(new MusicLibraryProjection.Request(2, 7, 11, debounce, many, null, "a", downloads));
        worker.drain();
        gate.invalidate(); // text changed, but the 110 ms debounce has not fired yet
        ui.drain();
        check(rejected.contains(debounce), "stale completion rejected during debounce");

        long replaced = gate.next();
        projection.submit(new MusicLibraryProjection.Request(2, 7, 11, replaced, many, null, "", downloads));
        worker.drain();
        gate.beginLoad(12);
        ui.drain();
        check(rejected.contains(replaced), "new list invalidates old load");
        long wrongOwner = gate.next();
        projection.submit(new MusicLibraryProjection.Request(2, 9, 12, wrongOwner, many, null, "", downloads));
        worker.drain(); ui.drain();
        check(rejected.contains(wrongOwner), "account reuse rejects old user");

        long stopped = gate.next();
        projection.submit(new MusicLibraryProjection.Request(2, 7, 12, stopped, many, null, "", downloads));
        worker.drain();
        gate.stop();
        projection.close();
        ui.drain();
        check(!applied.contains(stopped) && !rejected.contains(stopped), "close suppresses queued callback");
        check(!projection.submit(new MusicLibraryProjection.Request(2, 7, 12, gate.next(), many, null, "", downloads)),
                "closed worker rejects new input");
        gate.start();
        gate.beginLoad(13);
        check(!gate.accepts(12, stopped), "reopen cannot apply old load");

        Queue closedBeforeRun = new Queue();
        var retired = new MusicLibraryProjection.Worker(closedBeforeRun, ui, r -> {
            throw new AssertionError("retired worker must not deliver");
        });
        retired.submit(req);
        retired.close();
        closedBeforeRun.drain();
        check(ui.queue.isEmpty(), "close releases pending values before execution");

        var unavailable = new MusicLibraryProjection.Worker(run -> { throw new RejectedExecutionException(); },
                ui, r -> { throw new AssertionError("rejected run must not deliver"); });
        check(!unavailable.submit(req) && ui.queue.isEmpty(), "executor rejection signals caller fallback");
        check(MusicLibraryProjection.synchronous(req).rows().size() == 1, "immutable synchronous fallback matches oracle");

        System.out.printf(Locale.ROOT, "PASS %,d Java worker projection/oracle/lifecycle assertions (synthetic queues, no Android rendering)%n", checks);
    }
}
