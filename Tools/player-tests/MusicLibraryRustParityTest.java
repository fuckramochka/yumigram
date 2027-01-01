package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

/**
 * Actual Java snapshot/projection vs linked Rust JNI candidate on synthetic
 * records. Run first without a library to verify old-prebuilt fallback, then
 * with an absolute host JNI library path. No Android performance claim.
 */
public final class MusicLibraryRustParityTest {
    private static final String FLAG = "yumigram.rust.music_projection.qa";
    private static int checks, cases, rows;
    record Track(int id, String title, String author, String album, boolean local) {}

    private static void check(boolean result, String context) {
        if (!result) throw new AssertionError(context);
        checks++;
    }

    private static void equivalent(List<MusicLibraryFilter.Row<Track>> expected,
            List<MusicLibraryFilter.Row<Track>> actual, String context) {
        check(actual != null, "candidate not selected/returned: " + context);
        check(expected.size() == actual.size(), "size: " + context);
        for (int i = 0; i < expected.size(); i++) {
            var a = expected.get(i);
            var b = actual.get(i);
            check(a.song == b.song && Objects.equals(a.title, b.title)
                    && Objects.equals(a.author, b.author) && a.downloaded == b.downloaded
                    && Objects.equals(a.groupName, b.groupName) && a.groupCount == b.groupCount,
                    "row identity, count, metadata or order: " + context + " index " + i);
            rows++;
        }
    }

    private static void compare(List<MusicLibraryFilter.Entry<Track>> entries,
            int category, String group, String query) {
        var expectedReads = new ArrayList<Track>();
        var actualReads = new ArrayList<Track>();
        var expected = MusicLibraryFilter.projectLegacy(entries, category, group, query,
                value -> { expectedReads.add(value); return value.local; });
        var actual = MusicLibraryFilter.projectCandidate(entries, category, group, query,
                value -> { actualReads.add(value); return value.local; });
        equivalent(expected, actual, "category=" + category + " group=" + group + " query=" + query);
        check(expectedReads.size() == actualReads.size(), "same number of Java readiness reads");
        for (int i = 0; i < expectedReads.size(); i++) {
            check(expectedReads.get(i) == actualReads.get(i), "same readiness read identity/order");
        }
        cases++;
    }

    private static List<MusicLibraryFilter.Entry<Track>> snapshot(List<Track> tracks, int category) {
        return MusicLibraryFilter.snapshot(tracks, category, Track::title, Track::author, Track::album, true);
    }

    public static void main(String[] args) {
        Locale previousLocale = Locale.getDefault();
        String previousFlag = System.getProperty(FLAG);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            var fixture = new ArrayList<Track>();
            fixture.add(new Track(1, null, null, null, false));
            fixture.add(new Track(2, "", "", "", true));
            fixture.add(new Track(3, "ΟΣ", "İ", "A", true));
            fixture.add(new Track(3, "Σ ΣΟΣ", "ı", "a", true));
            fixture.add(new Track(4, "Ä İ I", "I", "A", false));
            fixture.add(new Track(5, "A\u0308", "i", "a", true));
            fixture.add(new Track(6, "\uD83D\uDE42", "Ω", "\uD800", true));
            fixture.add(new Track(7, "\uD83D", "ω", "\uDC00", false));
            fixture.add(new Track(8, "\u0000 x\u001f", "å", "  ", true));
            fixture.add(new Track(9, "\u00a0x\u00a0", "Å", "\u00a0", false));
            fixture.add(new Track(10, "𝒜𐐀", "𐐀", "Ｓ", true));
            fixture.add(new Track(11, "𝒜𐐨", "𐐨", "ß", true));
            fixture.add(fixture.get(3)); // duplicate object remains another row
            var noNative = snapshot(fixture, MusicLibraryFilter.ALL);

            // Default, malformed and absent native symbol cannot suppress
            // user functionality. Valid flag with old binary must also fall back.
            var legacy = MusicLibraryFilter.projectLegacy(noNative, MusicLibraryFilter.ALL, null, "x", Track::local);
            System.clearProperty(FLAG);
            equivalent(legacy, MusicLibraryFilter.project(noNative, MusicLibraryFilter.ALL, null, "x", Track::local), "missing flag");
            System.setProperty(FLAG, "TRUE");
            equivalent(legacy, MusicLibraryFilter.project(noNative, MusicLibraryFilter.ALL, null, "x", Track::local), "unknown flag");
            System.setProperty(FLAG, "true");
            check(MusicLibraryFilter.projectCandidate(noNative, MusicLibraryFilter.ALL, null, "x", Track::local) == null,
                    "no imported JNI library yet");
            equivalent(legacy, MusicLibraryFilter.project(noNative, MusicLibraryFilter.ALL, null, "x", Track::local), "missing old JNI symbol");
            if (args.length == 0) {
                System.out.println("PASS " + checks + " Java legacy/default/unavailable fallback assertions");
                return;
            }
            System.load(args[0]);
            if (args.length > 1 && "--absent".equals(args[1])) {
                check(MusicLibraryFilter.projectCandidate(noNative, MusicLibraryFilter.ALL, null, "x", Track::local) == null,
                        "linked JNI without v1 Rust capability must refuse");
                equivalent(legacy, MusicLibraryFilter.project(noNative, MusicLibraryFilter.ALL, null, "x", Track::local),
                        "old prebuilt compatibility");
                System.out.println("PASS " + checks + " Java default/unavailable/old-prebuilt fallback assertions");
                return;
            }

            String[] words = { "", "a", " A ", "\u001fA\u001f", "A\u0308", "ä", "Σ", "ς", "σ", "ΟΣ",
                    "I", "İ", "ı", "i\u0307", "Ω", "å", "𐐨", "\uD83D", "\uDE42", "\uD83D\uDE42",
                    "\uDC00", "x", "\u00a0x\u00a0", "\u0000 x", "no-match" };
            for (int category : new int[] {0, 1, 2, 3, 4, 5, 6}) {
                for (String query : words) {
                    for (String group : new String[] {null, "", "a", "A", "İ", "ı", "Ω", "\uD800", "unknown"}) {
                        compare(snapshot(fixture, category), category, group, query);
                    }
                }
                compare(snapshot(List.of(), category), category, null, "");
                compare(new LinkedList<>(snapshot(fixture, category)), category, null, "a");
            }

            Random r = new Random(0x59554d49L);
            for (int loop = 0; loop < 500; loop++) {
                int n = r.nextInt(140);
                ArrayList<Track> random = new ArrayList<>();
                for (int j = 0; j < n; j++) {
                    if (j > 0 && r.nextInt(5) == 0) {
                        random.add(random.get(r.nextInt(j)));
                        continue;
                    }
                    random.add(new Track(r.nextInt(11),
                            r.nextInt(8) == 0 ? null : words[r.nextInt(words.length)] + words[r.nextInt(words.length)],
                            r.nextInt(8) == 0 ? null : words[r.nextInt(words.length)],
                            r.nextInt(8) == 0 ? null : words[r.nextInt(words.length)],
                            r.nextBoolean()));
                }
                int category = r.nextInt(7);
                String group = r.nextBoolean() ? null : words[r.nextInt(words.length)];
                var entries = snapshot(random, category);
                compare(entries, category, group, words[r.nextInt(words.length)]);
                compare(entries, category, null, "");
                if (category == MusicLibraryFilter.ALBUMS || category == MusicLibraryFilter.ARTISTS) {
                    if (!entries.isEmpty()) {
                        var entry = entries.get(r.nextInt(entries.size()));
                        compare(entries, category, category == MusicLibraryFilter.ALBUMS ? entry.album() : entry.author(), "");
                    }
                }
            }

            // R2 boundary: exact UTF-16 cutoff at 16 units, all repeated
            // prefixes and supplementary surrogate pairs. Long queries must
            // retain exact semantics and linear-search fallback.
            for (int len : new int[]{1, 2, 3, 15, 16, 17, 18, 31, 32, 256, 4096}) {
                String q = "a".repeat(len - 1) + "b";
                var edge = List.of(
                        new Track(1, "a".repeat(len + 10), "one", "x", true),
                        new Track(2, "a".repeat(len + 10) + "b", "one", "x", false),
                        new Track(3, "z" + q + "z", "two", "y", true),
                        new Track(4, "\uD83D\uDE42" + q, "two", "x", true));
                for (int cat : new int[]{MusicLibraryFilter.ALL, MusicLibraryFilter.DOWNLOADS,
                        MusicLibraryFilter.ARTISTS, MusicLibraryFilter.ALBUMS}) {
                    var indexed = snapshot(edge, cat);
                    compare(indexed, cat, null, q);
                    if (cat == MusicLibraryFilter.ARTISTS) compare(indexed, cat, "two", q);
                    if (cat == MusicLibraryFilter.ALBUMS) compare(indexed, cat, "x", q);
                    compare(indexed, cat, null, "a".repeat(len));
                }
            }

            // Repeated queries use one immutable snapshot; dynamic readiness
            // remains a current Java read, and a new source owner has its own data.
            var cached = snapshot(fixture, MusicLibraryFilter.ARTISTS);
            try {
                cached.set(0, cached.get(0));
                throw new AssertionError("native snapshot must be immutable");
            } catch (UnsupportedOperationException expected) {
                checks++;
            }
            for (String query : words) {
                compare(cached, MusicLibraryFilter.ARTISTS, null, query);
                compare(cached, MusicLibraryFilter.ALBUMS, null, query); // different category must re-pack
                compare(cached, MusicLibraryFilter.ALL, null, query);
            }
            var firstOwner = snapshot(List.of(new Track(1, "old owner", "", "", false)), MusicLibraryFilter.ALL);
            var nextOwner = snapshot(List.of(new Track(1, "new owner", "", "", true)), MusicLibraryFilter.ALL);
            compare(firstOwner, MusicLibraryFilter.ALL, null, "new");
            compare(nextOwner, MusicLibraryFilter.ALL, null, "old");
            compare(nextOwner, MusicLibraryFilter.ALL, null, "new");
            check(!MusicLibraryFilter.projectCandidate(nextOwner, MusicLibraryFilter.ALL, null, "", ignored -> false).get(0).downloaded,
                    "cached snapshot cannot retain downloaded state");
            check(MusicLibraryFilter.projectCandidate(nextOwner, MusicLibraryFilter.ALL, null, "", ignored -> true).get(0).downloaded,
                    "same cached snapshot reflects current downloaded state");

            // Force actual wrapper invocation and ordinary feature entry both.
            equivalent(legacy, MusicLibraryFilter.project(noNative, MusicLibraryFilter.ALL, null, "x", Track::local), "enabled actual JNI");
            equivalent(legacy, MusicLibraryFilter.project(noNative, MusicLibraryFilter.ALL, null, "x", Track::local, true), "explicit worker enabled");
            equivalent(legacy, MusicLibraryFilter.project(noNative, MusicLibraryFilter.ALL, null, "x", Track::local, false), "explicit worker disabled");
            check(MusicLibraryFilter.projectCandidate(noNative, MusicLibraryFilter.ALL, null, "x", Track::local) != null,
                    "native candidate loaded");
            check(MusicLibraryFilter.projectCandidate(noNative, MusicLibraryFilter.ALL, null, "x".repeat(16385), Track::local) == null,
                    "oversize query rejected");
            var oversized = List.of(new MusicLibraryFilter.Entry<>(fixture.get(0), "", "", "", "x".repeat(4 * 1024 * 1024 + 1)));
            check(MusicLibraryFilter.projectCandidate(oversized, MusicLibraryFilter.ALL, null, "", Track::local) == null,
                    "oversize corpus rejected");
            check(MusicLibraryFilter.projectCandidate(java.util.Collections.nCopies(100001, noNative.get(0)),
                    MusicLibraryFilter.ALL, null, "", Track::local) == null, "oversize rows rejected");

            System.out.println("PASS " + checks + " actual Java/JNI/Rust parity assertions; " + cases
                    + " scenarios, " + rows + " ordered rows; exact identities and Java readiness call order");
        } finally {
            Locale.setDefault(previousLocale);
            if (previousFlag == null) System.clearProperty(FLAG);
            else System.setProperty(FLAG, previousFlag);
        }
    }
}
