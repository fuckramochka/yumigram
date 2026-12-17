package org.telegram.ui.music;

public final class LyricsRowHighlightTest {
    private static void expect(int expected, LrcParser.Line line, int row, int active, int end) {
        int actual = LyricsRowHighlight.dimFrom(line, row, active, end);
        if (actual != expected) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        var lines = LrcParser.parse("[00:01][00:09]<00:02>🎶 <00:03>back");
        var repeat = lines.get(1);
        int midway = LrcParser.activeWordEndIndex(repeat, 10001);
        expect(3, repeat, 1, 1, midway);
        expect(3, repeat, 1, 1, midway); // Reattach, with no new decoder progress.
        expect(-1, repeat, 1, 0, midway); // Cached previous row, now inactive.
        expect(-1, repeat, 1, -1, midway); // Seek earlier than the first line.
        expect(0, repeat, 1, 1, LrcParser.activeWordEndIndex(repeat, 9500)); // Seek before first word.
        expect(-1, repeat, 1, 1, LrcParser.activeWordEndIndex(repeat, 11001)); // Final word: no trailing span.
        expect(-1, new LrcParser.Line(-1, "plain"), 1, 1, midway); // Timed to plain data replacement.
        expect(-1, new LrcParser.Line(1000, "line time only"), 0, 0, -1);
        System.out.println("LyricsRowHighlight: 8 replay/rebind assertions passed");
    }
}
