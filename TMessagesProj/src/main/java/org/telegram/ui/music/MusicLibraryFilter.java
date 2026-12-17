package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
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
        return rows;
    }

    static <T> ArrayList<Row<T>> project(List<Entry<T>> entries, int category, String group,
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
