package org.telegram.ui.music;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.function.Function;
import java.util.function.Predicate;

/** Pure, dialog-scoped projection: metadata is captured once, not on every search or comparison. */
final class MusicLibraryFilter {
    static final int ALL = 0;
    static final int DOWNLOADS = 3;
    static final int ARTISTS = 4;
    static final int ALBUMS = 5;

    private MusicLibraryFilter() {}

    static int categoryFor(int category, String list) {
        return isPlaylist(list) ? ALL : category;
    }

    static int selectedTab(int category, String list) {
        return isPlaylist(list) ? -1 : category;
    }

    private static boolean isPlaylist(String list) {
        return list != null && list.startsWith("list/");
    }

    /** Main-thread only. A recycled/dismissed dialog rejects old deliveries too. */
    static final class Loads {
        private long version;
        private boolean started;

        void start() { started = true; }
        void stop() { started = false; ++version; }
        long next() { return ++version; }
        boolean accepts(long token) { return started && token == version; }
    }

    record Entry<T>(T song, String title, String author, String album, String searchIndex) {}

    static final class Row<T> {
        final T song;
        final String groupName;
        final int groupCount;
        final String title, author;
        final boolean downloaded;

        Row(Entry<T> entry, boolean downloaded) {
            this.song = entry.song();
            this.title = entry.title();
            this.author = entry.author();
            this.downloaded = downloaded;
            this.groupName = null;
            this.groupCount = 0;
        }

        Row(String groupName, int groupCount) {
            this.song = null;
            this.title = null;
            this.author = null;
            this.downloaded = false;
            this.groupName = groupName;
            this.groupCount = groupCount;
        }

        boolean sameContents(Row<T> other) {
            // A new wrapper with the same IDs can carry different artwork or duration.
            return song == other.song && downloaded == other.downloaded && groupCount == other.groupCount
                    && Objects.equals(title, other.title) && Objects.equals(author, other.author)
                    && Objects.equals(groupName, other.groupName);
        }
    }

    static <T> List<Entry<T>> snapshot(List<T> songs, int category,
            Function<T, String> titles, Function<T, String> authors, Function<T, String> albums) {
        return snapshot(songs, category, titles, authors, albums, false);
    }

    static <T> List<Entry<T>> snapshot(List<T> songs, int category,
            Function<T, String> titles, Function<T, String> authors, Function<T, String> albums,
            boolean retainNativeCorpus) {
        ArrayList<Entry<T>> rows = new ArrayList<>(songs.size());
        for (T song : songs) {
            String title = Objects.toString(titles.apply(song), "");
            String author = Objects.toString(authors.apply(song), "");
            String album = category == ALBUMS ? Objects.toString(albums.apply(song), "") : "";
            String terms = title + " " + author + (category == ALBUMS ? " " + album : "");
            rows.add(new Entry<>(song, title, author, album, terms.toLowerCase(Locale.ROOT)));
        }
        if (category == ARTISTS) rows.sort(Comparator.comparing(Entry::author, String.CASE_INSENSITIVE_ORDER));
        if (category == ALBUMS) rows.sort(Comparator.comparing(Entry::album, String.CASE_INSENSITIVE_ORDER));
        return retainNativeCorpus ? new Snapshot<>(rows, category) : rows;
    }

    /** Owned exclusively by this immutable snapshot. No process cache, native
     * handle, account key, or live callback survives the list's lifecycle. */
    private static final class Snapshot<T> extends AbstractList<Entry<T>> implements RandomAccess {
        private final List<Entry<T>> rows;
        private final int category;
        private PackedCorpus packed;
        private boolean attempted;

        Snapshot(ArrayList<Entry<T>> rows, int category) {
            this.rows = rows;
            this.category = category;
        }

        @Override public int size() { return rows.size(); }
        @Override public Entry<T> get(int index) { return rows.get(index); }

        // The first explicitly enabled native query packs the corpus. Legacy
        // never calls this, so the default does not duplicate its text data.
        synchronized PackedCorpus nativeCorpus(int requestedCategory) {
            if (category != requestedCategory) return pack(this, requestedCategory);
            if (!attempted) {
                packed = pack(this, category);
                attempted = true;
            }
            return packed;
        }
    }

    private record PackedCorpus(char[] text, int[] offsets, int[] groupIds,
            boolean[] flags, HashMap<String, Integer> keys) {}

    // Legacy is the default until the linked Android ABI, owner lifecycle and
    // bridge-inclusive on-device measurements satisfy the migration gates.
    // The VM property is an explicit QA opt-in, not an account preference.
    private static final String NATIVE_QA_PROPERTY = "yumigram.rust.music_projection.qa";
    private static final int MAX_NATIVE_ROWS = 100_000;
    private static final int MAX_NATIVE_TEXT_UNITS = 4 * 1024 * 1024;
    private static final int MAX_NATIVE_QUERY_UNITS = 16 * 1024;

    private static native int[] projectNative(char[] text, int[] offsets, int[] groups,
            boolean[] downloaded, char[] query, int category, int selectedGroup);

    static <T> ArrayList<Row<T>> project(List<Entry<T>> entries, int category, String group,
            String rawQuery, Predicate<T> downloaded) {
        return project(entries, category, group, rawQuery, downloaded,
                "true".equals(System.getProperty(NATIVE_QA_PROPERTY)));
    }

    // Pure worker entry point. Android passes the default-off build flag
    // explicitly instead of altering a VM-wide property.
    static <T> ArrayList<Row<T>> project(List<Entry<T>> entries, int category, String group,
            String rawQuery, Predicate<T> downloaded, boolean enableRust) {
        if (enableRust) {
            ArrayList<Row<T>> candidate = projectCandidate(entries, category, group, rawQuery, downloaded);
            if (candidate != null) return candidate;
        }
        return projectLegacy(entries, category, group, rawQuery, downloaded);
    }

    /**
     * Candidate projection over the exact immutable Java snapshot. String
     * folding, UTF-16 code units, category ordering and group equality remain
     * Java-owned. Returned row positions refer only to this invocation's list.
     * Download readiness is a Java predicate, called exactly where legacy calls
     * it; the native pure kernel gets all-true flags and does no live reads.
     *
     * A missing old-library export or a normally rejected/malformed output is
     * recoverable before evaluating any predicate. Fatal native faults are not.
     */
    static <T> ArrayList<Row<T>> projectCandidate(List<Entry<T>> entries, int category, String group,
            String rawQuery, Predicate<T> downloaded) {
        final int size = entries.size();
        if (size > MAX_NATIVE_ROWS) return null;
        String query = rawQuery.trim().toLowerCase(Locale.ROOT);
        if (query.length() > MAX_NATIVE_QUERY_UNITS) return null;

        final boolean grouped = category == ARTISTS || category == ALBUMS;
        final boolean aggregate = grouped && group == null;
        PackedCorpus corpus = entries instanceof Snapshot<?> snapshot
                ? snapshot.nativeCorpus(category) : pack(entries, category);
        if (corpus == null) return null;
        int[] groupIds = corpus.groupIds();
        int selectedGroup = -1;
        if (grouped && group != null) {
            Integer id = corpus.keys().get(group);
            if (id == null) return new ArrayList<>();
            selectedGroup = id;
        }
        int i;
        final int[] result;
        try {
            result = projectNative(corpus.text(), corpus.offsets(), groupIds,
                    corpus.flags(), query.toCharArray(), category, selectedGroup);
        } catch (UnsatisfiedLinkError unavailable) {
            return null;
        }
        if (result == null || (result.length & 1) != 0 || result.length > 2 * size) return null;

        // Validate the whole shape before a live predicate or publication.
        int previous = -1, counted = 0;
        HashSet<Integer> seenGroups = aggregate ? new HashSet<>() : null;
        for (i = 0; i < result.length; i += 2) {
            int row = result[i], count = result[i + 1];
            if (row <= previous || row >= size) return null;
            if (aggregate) {
                if (count <= 0 || count > size - counted || !seenGroups.add(groupIds[row])) return null;
                counted += count;
            } else if (count != 0 || (grouped && groupIds[row] != selectedGroup)) {
                return null;
            }
            previous = row;
        }

        // Snapshot lists are normally array-backed; keep traversal linear for
        // another List implementation as well.
        ArrayList<Row<T>> next = new ArrayList<>(result.length / 2);
        if (entries instanceof RandomAccess) {
            for (i = 0; i < result.length; i += 2) {
                appendCandidateRow(next, entries.get(result[i]), category, aggregate,
                        result[i + 1], downloaded);
            }
        } else {
            i = 0;
            int row = 0;
            for (Entry<T> entry : entries) {
                if (i == result.length) break;
                if (row++ != result[i]) continue;
                appendCandidateRow(next, entry, category, aggregate, result[i + 1], downloaded);
                i += 2;
            }
        }
        return next;
    }

    private static <T> void appendCandidateRow(ArrayList<Row<T>> next, Entry<T> entry,
            int category, boolean aggregate, int count, Predicate<T> downloaded) {
        if (aggregate) {
            next.add(new Row<>(category == ARTISTS ? entry.author() : entry.album(), count));
        } else {
            boolean isDownloaded = downloaded.test(entry.song());
            if (category != DOWNLOADS || isDownloaded) next.add(new Row<>(entry, isDownloaded));
        }
    }

    private static PackedCorpus pack(List<? extends Entry<?>> entries, int category) {
        int size = entries.size();
        if (size > MAX_NATIVE_ROWS) return null;
        boolean grouped = category == ARTISTS || category == ALBUMS;
        int[] offsets = new int[size + 1];
        int[] groupIds = new int[size];
        HashMap<String, Integer> keys = grouped ? new HashMap<>() : null;
        int i = 0, units = 0;
        for (Entry<?> entry : entries) {
            String terms = entry.searchIndex();
            if (terms == null || terms.length() > MAX_NATIVE_TEXT_UNITS - units) return null;
            offsets[++i] = units += terms.length();
            if (grouped) {
                String key = category == ARTISTS ? entry.author() : entry.album();
                Integer id = keys.get(key);
                if (id == null) {
                    id = keys.size();
                    keys.put(key, id);
                }
                groupIds[i - 1] = id;
            }
        }
        char[] text = new char[units];
        i = 0;
        for (Entry<?> entry : entries) {
            String terms = entry.searchIndex();
            terms.getChars(0, terms.length(), text, offsets[i++]);
        }
        boolean[] flags = new boolean[size];
        Arrays.fill(flags, true);
        return new PackedCorpus(text, offsets, groupIds, flags, keys);
    }

    static <T> ArrayList<Row<T>> projectLegacy(List<Entry<T>> entries, int category, String group,
            String rawQuery, Predicate<T> downloaded) {
        String query = rawQuery.trim().toLowerCase(Locale.ROOT);
        ArrayList<Row<T>> next = new ArrayList<>();
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
        for (Entry<T> entry : entries) {
            if (!query.isEmpty() && !entry.searchIndex().contains(query)) continue;
            if (category == ARTISTS || category == ALBUMS) {
                String key = category == ARTISTS ? entry.author() : entry.album();
                if (group == null) {
                    counts.merge(key, 1, Integer::sum);
                    continue;
                }
                if (!group.equals(key)) continue;
            }
            boolean isDownloaded = downloaded.test(entry.song());
            if (category == DOWNLOADS && !isDownloaded) continue;
            next.add(new Row<>(entry, isDownloaded));
        }
        counts.forEach((key, count) -> next.add(new Row<>(key, count)));
        return next;
    }
}
