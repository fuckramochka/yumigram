// Diagnostic host-only timing; not paired Android performance acceptance.
// Build next to MusicLibraryFilter and pass actual host JNI fixture path.
// JVM GC/JIT and other cloud workloads are not controlled.
package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

final class MusicRustHostTiming {
    record Track(String title, String author, String album, boolean cached) {}
    private static volatile long sink;

    public static void main(String[] args) {
        System.load(args[0]);
        Random r = new Random(2711);
        String[] names = {"Java", "JNI Rust uncached", "JNI Rust snapshot cache"};
        for (int n : new int[]{1000, 10000, 50000}) {
            var tracks = new ArrayList<Track>();
            for (int i = 0; i < n; i++) {
                tracks.add(new Track("Song " + i + " Ω", "Artist " + (i % 127),
                        "Album " + (i % 341), i % 3 != 0));
            }
            var legacy = MusicLibraryFilter.snapshot(tracks, MusicLibraryFilter.ARTISTS,
                    Track::title, Track::author, Track::album);
            var cached = MusicLibraryFilter.snapshot(tracks, MusicLibraryFilter.ARTISTS,
                    Track::title, Track::author, Track::album, true);
            final int samples = 111;
            long[][] elapsed = new long[3][samples];
            int[] order = {0, 1, 2};
            for (int i = -30; i < samples; i++) {
                String query = i % 3 == 0 ? "artist" : i % 3 == 1 ? "song 99" : "no match";
                for (int j = order.length - 1; j > 0; j--) {
                    int k = r.nextInt(j + 1), temp = order[k];
                    order[k] = order[j];
                    order[j] = temp;
                }
                for (int backend : order) {
                    long start = System.nanoTime();
                    var rows = switch (backend) {
                        case 0 -> MusicLibraryFilter.projectLegacy(legacy,
                                MusicLibraryFilter.ARTISTS, null, query, Track::cached);
                        case 1 -> MusicLibraryFilter.projectCandidate(legacy,
                                MusicLibraryFilter.ARTISTS, null, query, Track::cached);
                        default -> MusicLibraryFilter.projectCandidate(cached,
                                MusicLibraryFilter.ARTISTS, null, query, Track::cached);
                    };
                    long duration = System.nanoTime() - start;
                    if (rows == null) throw new AssertionError("JNI not selected");
                    sink += rows.size();
                    if (i >= 0) elapsed[backend][i] = duration;
                }
            }
            System.out.printf(Locale.ROOT, "%d tracks, host-only, full bridge mixed queries:%n", n);
            for (int backend = 0; backend < elapsed.length; backend++) {
                Arrays.sort(elapsed[backend]);
                System.out.printf(Locale.ROOT, "  %s median %.3fms p95 %.3fms%n", names[backend],
                        elapsed[backend][samples / 2] / 1e6, elapsed[backend][samples * 95 / 100] / 1e6);
            }
        }
    }
}
