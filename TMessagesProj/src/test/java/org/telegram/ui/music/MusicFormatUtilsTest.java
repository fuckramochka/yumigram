package org.telegram.ui.music;

import org.junit.Test;
import static org.junit.Assert.*;

public class MusicFormatUtilsTest {
    @Test public void formatsClockZeroAllocAndHours() {
        StringBuilder sb = new StringBuilder();
        MusicFormatUtils.formatClock(0, sb);
        assertEquals("0:00", sb.toString());

        MusicFormatUtils.formatClock(125, sb);
        assertEquals("2:05", sb.toString());

        MusicFormatUtils.formatClock(3665, sb);
        assertEquals("1:01:05", sb.toString());

        MusicFormatUtils.formatRemaining(65, sb);
        assertEquals("\u22121:05", sb.toString());
    }

    @Test public void formatsAudioQualityBadges() {
        assertEquals("MP3 · 320 kbps", MusicFormatUtils.formatAudioBadge("audio/mpeg", "song.mp3", 8_000_000L, 200.0));
        assertEquals("FLAC · 960 kbps", MusicFormatUtils.formatAudioBadge("audio/flac", "track.flac", 24_000_000L, 200.0));
        assertEquals("OPUS", MusicFormatUtils.formatAudioBadge("audio/opus", "clip.opus", 0L, 0.0));
        assertEquals("", MusicFormatUtils.formatAudioBadge("", "", 0L, 0.0));
    }

    @Test public void formatsTotalDurationSummary() {
        assertEquals("14 хв", MusicFormatUtils.formatTotalDuration(14 * 60, "год", "хв"));
        assertEquals("1 год 18 хв", MusicFormatUtils.formatTotalDuration(78 * 60, "год", "хв"));
        assertEquals("2 год", MusicFormatUtils.formatTotalDuration(120 * 60, "год", "хв"));
    }
}
