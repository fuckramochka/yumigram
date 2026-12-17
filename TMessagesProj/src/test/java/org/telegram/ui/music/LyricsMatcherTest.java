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

    @Test public void missingTitleCannotMatchAnySongEvenWithPerfectArtistAndDuration() {
        LyricsMatcher.Candidate malformed = new LyricsMatcher.Candidate(5, "(Official Audio)", "Сонце", 185, true, false, false);
        assertEquals(-1, LyricsMatcher.pickBestIndex(Collections.singletonList(malformed), "Літо", "Сонце", 185));
    }

    @Test public void anUnknownTitleIsNotEnoughToIdentifyATrackByArtistOrDuration() {
        LyricsMatcher.Candidate any = new LyricsMatcher.Candidate(3, "Other song", "Luna", 180, true, false, false);
        assertEquals(-1, LyricsMatcher.pickBestIndex(Collections.singletonList(any), "…", "Luna", 180));
    }

    @Test public void missingArtistDoesNotBeatALyricFromTheRequestedArtist() {
        LyricsMatcher.Candidate unknownArtist = new LyricsMatcher.Candidate(0, "Same title", null, 200, true, true, false);
        LyricsMatcher.Candidate realArtist = new LyricsMatcher.Candidate(1, "Same title", "Маяк", 200, false, true, false);
        assertEquals(1, LyricsMatcher.pickBestIndex(Arrays.asList(unknownArtist, realArtist), "Same title", "Маяк", 200));
        assertEquals(0, LyricsMatcher.pickBestIndex(Collections.singletonList(unknownArtist), "Same title", "", 200));
    }

    @Test public void handlesEmptyCandidateList() {
        assertEquals(-1, LyricsMatcher.pickBestIndex(Collections.emptyList(), "Track", "Artist", 180.0));
    }
}
