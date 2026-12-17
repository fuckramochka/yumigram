package org.telegram.ui.music;

/** The same karaoke paint state applies to bound, cached and currently attached rows. */
final class LyricsRowHighlight {
    private LyricsRowHighlight() {}

    static int dimFrom(LrcParser.Line line, int row, int active, int wordEnd) {
        return row == active && line.ms >= 0 && wordEnd >= 0 && wordEnd < line.text.length() ? wordEnd : -1;
    }
}
