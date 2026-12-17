package org.telegram.ui.music;

import java.util.List;
import java.util.Locale;

/** Pure Java scorer for selecting the best lyrics candidate from LRCLIB search results. */
public final class LyricsMatcher {
    private LyricsMatcher() {}

    public static final class Candidate {
        public final String trackName;
        public final String artistName;
        public final double durationSec;
        public final boolean hasSynced;
        public final boolean hasPlain;
        public final boolean instrumental;
        public final int index;

        public Candidate(int index, String trackName, String artistName, double durationSec,
                         boolean hasSynced, boolean hasPlain, boolean instrumental) {
            this.index = index;
            this.trackName = trackName == null ? "" : trackName;
            this.artistName = artistName == null ? "" : artistName;
            this.durationSec = durationSec;
            this.hasSynced = hasSynced;
            this.hasPlain = hasPlain;
            this.instrumental = instrumental;
        }
    }

    public static int pickBestIndex(List<Candidate> candidates, String wantedTitle, String wantedArtist, double wantedDurationSec) {
        if (candidates == null || candidates.isEmpty()) return -1;
        String normTitle = normalize(LrcParser.cleanTrackQuery(wantedTitle));
        if (normTitle.isEmpty()) return -1;
        String normArtist = normalize(LrcParser.cleanTrackQuery(wantedArtist));

        int bestIdx = -1;
        double bestScore = 0.0;

        for (Candidate c : candidates) {
            if (!c.hasSynced && !c.hasPlain && !c.instrumental) continue;

            double durationDiff = wantedDurationSec > 0 && c.durationSec > 0
                    ? Math.abs(c.durationSec - wantedDurationSec) : 0;
            if (wantedDurationSec > 0 && c.durationSec > 0 && durationDiff > 12.0) {
                continue;
            }

            String ct = normalize(LrcParser.cleanTrackQuery(c.trackName));
            if (ct.isEmpty()) continue;
            String ca = normalize(LrcParser.cleanTrackQuery(c.artistName));

            double score = 0.0;
            if (ct.equals(normTitle)) score += 50.0;
            else if (ct.contains(normTitle) || normTitle.contains(ct)) score += 30.0;
            else continue;
            if (!normArtist.isEmpty() && !ca.isEmpty()) {
                if (ca.equals(normArtist)) score += 40.0;
                else if (ca.contains(normArtist) || normArtist.contains(ca)) score += 22.0;
            }
            if (wantedDurationSec > 0 && c.durationSec > 0) {
                score += Math.max(0.0, 20.0 - durationDiff * 2.5);
            }
            if (c.hasSynced) score += 28.0;
            else if (c.hasPlain) score += 8.0;

            if (score > bestScore) {
                bestScore = score;
                bestIdx = c.index;
            }
        }
        return bestScore >= 35.0 ? bestIdx : -1;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}\\s]", " ").replaceAll("\\s+", " ").trim();
    }
}
