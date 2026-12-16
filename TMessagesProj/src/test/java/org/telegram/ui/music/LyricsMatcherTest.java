package org.telegram.ui.music;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class LyricsMatcherTest {
    @Test public void prefersSyncedMatchOverPlain() {
        LyricsMatcher.Candidate plain = new LyricsMatcher.Candidate(0, "Afterglow", "Luna Vale", 224.0, false, true, false);
        LyricsMatcher.Candidate synced = new LyricsMatcher.Candidate(1, "Afterglow", "Luna Vale", 224.5, true, true, false);
        int best = LyricsMatcher.pickBestIndex(Arrays.asList(plain, synced), "Afterglow (Official Video)", "Luna Vale", 224.0);
        assertEquals(1, best);
    }

    @Test public void rejectsFarDurationOrUnrelatedTitle() {
        LyricsMatcher.Candidate wrongDur = new LyricsMatcher.Candidate(0, "Afterglow", "Luna Vale", 340.0, true, true, false);
        LyricsMatcher.Candidate wrongTitle = new LyricsMatcher.Candidate(1, "Completely Different", "Luna Vale", 224.0, true, true, false);
        assertEquals(-1, LyricsMatcher.pickBestIndex(Arrays.asList(wrongDur, wrongTitle), "Afterglow", "Luna Vale", 224.0));
    }

    @Test public void handlesEmptyCandidateList() {
        assertEquals(-1, LyricsMatcher.pickBestIndex(Collections.emptyList(), "Track", "Artist", 180.0));
    }
}
