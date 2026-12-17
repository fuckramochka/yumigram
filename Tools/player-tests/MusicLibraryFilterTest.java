package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class MusicLibraryFilterTest {
    record Track(int id, String title, String author, String album, boolean local) {}

    private static int checks;

    private static void check(boolean result, String description) {
        if (!result) throw new AssertionError(description);
        checks++;
    }

    private static List<MusicLibraryFilter.Entry<Track>> snapshot(List<Track> tracks, int tab) {
        return MusicLibraryFilter.snapshot(tracks, tab, Track::title, Track::author, Track::album);
    }

    public static void main(String[] args) {
        int all = MusicLibraryFilter.ALL, albums = MusicLibraryFilter.ALBUMS;
        int downloaded = MusicLibraryFilter.DOWNLOADS;
        Track dawn = new Track(1, "Dawn", "Snow", "April", true);
        Track rain = new Track(2, "Rain", "Snow", "December", false);
        List<Track> items = List.of(rain, dawn);

        // Albums -> named playlist must not retain a grouped view or a selected tabs pill.
        int playlistTab = MusicLibraryFilter.categoryFor(albums, "list/Two tracks");
        check(playlistTab == all, "named playlist has track view");
        check(MusicLibraryFilter.selectedTab(playlistTab, "list/Two tracks") == -1, "no stale Albums pill");
        check(MusicLibraryFilter.selectedTab(albums, null) == albums, "ordinary tab remains selected");
        var playlist = MusicLibraryFilter.project(snapshot(items, playlistTab), playlistTab, null, "", Track::local);
        check(playlist.get(0).song == rain && playlist.get(1).song == dawn, "playlist preserves source order");
        var groups = MusicLibraryFilter.project(snapshot(items, albums), albums, null, "", Track::local);
        check(groups.get(0).groupName.equals("April") && groups.get(1).groupName.equals("December"), "album groups sorted");
        var byAlbum = MusicLibraryFilter.project(snapshot(items, albums), albums, "December", " SNOW ", Track::local);
        check(byAlbum.size() == 1 && byAlbum.get(0).song == rain, "group and latest query combine");
        var offline = MusicLibraryFilter.project(snapshot(items, downloaded), downloaded, null, "", Track::local);
        check(offline.size() == 1 && offline.get(0).song == dawn, "downloads reject uncached song");

        // Warm synchronous completion during onStart, rapid tab selection, and
        // release of an old load after dismissal and a later re-show.
        MusicLibraryFilter.Loads loads = new MusicLibraryFilter.Loads();
        loads.start();
        long warm = loads.next();
        check(loads.accepts(warm), "synchronous warm callback accepted in onStart");
        long favorites = loads.next(), albumsRequest = loads.next();
        check(!loads.accepts(favorites), "old tab callback cannot overwrite new tab");
        String latestInput = "D";
        latestInput = latestInput + "AWN";
        check(loads.accepts(albumsRequest), "current tab result accepted");
        var latest = MusicLibraryFilter.project(snapshot(items, albums), albums, null, latestInput, Track::local);
        check(latest.size() == 1 && latest.get(0).groupName.equals("April"), "delivery uses latest query");
        loads.stop();
        check(!loads.accepts(albumsRequest), "closed dialog rejects delivery");
        loads.start();
        long reopened = loads.next();
        check(!loads.accepts(albumsRequest) && loads.accepts(reopened), "reopen rejects older session");

        Track newWrapper = new Track(1, "Dawn edited", "Snow", "April", true);
        var oldRow = MusicLibraryFilter.project(snapshot(List.of(dawn), all), all, null, "", Track::local).get(0);
        var editedRow = MusicLibraryFilter.project(snapshot(List.of(newWrapper), all), all, null, "", Track::local).get(0);
        check(!oldRow.sameContents(editedRow), "same-id replacement must rebind");
        var notDownloaded = MusicLibraryFilter.project(snapshot(List.of(dawn), all), all, null, "", t -> false).get(0);
        check(!oldRow.sameContents(notDownloaded), "downloaded indicator change must rebind");
        var same = MusicLibraryFilter.project(snapshot(List.of(dawn), all), all, null, "", Track::local).get(0);
        check(oldRow.sameContents(same), "same displayed row avoids redundant rebind");

        ArrayList<Track> hundred = new ArrayList<>();
        for (int i = 0; i < 100; i++)
            hundred.add(new Track(i,"Song " + i, "Artist " + (i % 11), "Album " + (99 - i), i % 2 == 0));
        int[] reads = new int[3];
        var catalog = MusicLibraryFilter.snapshot(hundred, albums,
                t -> { reads[0]++; return t.title; },
                t -> { reads[1]++; return t.author; },
                t -> { reads[2]++; return t.album; });
        check(Arrays.equals(reads, new int[] {100,100,100}), "linear metadata reads, including sort");
        int[] playScans = {0};
        var allTracks = snapshot(hundred, all);
        var plain = MusicLibraryFilter.project(allTracks, all, null, "", t -> { playScans[0]++; return t.local; });
        check(plain.size() == 100 && playScans[0] == 100, "one row visit per input in a full projection");
        int iterations = 1400;
        long[] timings = new long[iterations];
        int shown = 0;
        for (int i = 0; i < iterations + 400; i++) {
            String q = switch (i % 4) { case 0 -> "  song 1 "; case 1 -> "ARTIST"; case 2 -> "album 9"; default -> ""; };
            long start = System.nanoTime();
            shown += MusicLibraryFilter.project(catalog, albums, null, q, Track::local).size();
            if (i >= 400) timings[i - 400] = System.nanoTime() - start;
        }
        check(shown > 0 && Arrays.equals(reads, new int[] {100,100,100}), "typing/search never re-reads metadata");
        Arrays.sort(timings);
        System.out.printf(java.util.Locale.ROOT,
                "Music library: %d assertions; 100 tracks; 100 title/artist/album reads once, 0 on search; "
                + "projection p50=%.3f ms, p95=%.3f ms (host only; excludes Android DiffUtil and rendering)%n",
                checks, timings[iterations / 2] / 1e6, timings[iterations * 95 / 100] / 1e6);
    }
}
