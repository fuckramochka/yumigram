package org.telegram.ui.music;

import org.junit.Test;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class LrcParserTest {
    @Test public void sortsRepeatedTimestampsAndFractions() {
        ArrayList<LrcParser.Line> lines = LrcParser.parse("[01:04.123][00:03.4]repeat\r\n[00:25.07]middle");
        assertEquals(3, lines.size());
        assertEquals(3400, lines.get(0).ms);
        assertEquals(25070, lines.get(1).ms);
        assertEquals(64123, lines.get(2).ms);
        assertEquals("repeat", lines.get(2).text);
    }

    @Test public void seeksInBothDirections() {
        ArrayList<LrcParser.Line> lines = LrcParser.parse("[00:05]one\n[00:10]two\n[00:15]three");
        assertEquals(-1, LrcParser.active(lines, 4999));
        assertEquals(1, LrcParser.active(lines, 10000));
        assertEquals(2, LrcParser.active(lines, 30000));
        assertEquals(0, LrcParser.active(lines, 5000));
    }

    @Test public void ignoresMetadataAndMalformedInput() {
        assertTrue(LrcParser.parse("[ar:Artist]\n[99:99]x\nplain text\n[01:00]").isEmpty());
        assertTrue(LrcParser.parse(null).isEmpty());
    }

    @Test public void globalOffsetAppliesEvenAtEnd() {
        assertEquals(0, LrcParser.parse("[00:00.1]a\n[offset:+200]").get(0).ms);
        assertEquals(300, LrcParser.parse("[offset:-200]\n[00:00.1]a").get(0).ms);
    }

    @Test public void parsesEnhancedWordLevelLrcAndStripsTags() {
        ArrayList<LrcParser.Line> lines = LrcParser.parse("[00:10.00]<00:10.00>Hello <00:10.50>beautiful <00:11.20>world");
        assertEquals(1, lines.size());
        LrcParser.Line line = lines.get(0);
        assertEquals("Hello beautiful world", line.text);
        assertNotNull(line.words);
        assertEquals(3, line.words.size());
        assertEquals(10000, line.words.get(0).ms);
        assertEquals(10500, line.words.get(1).ms);
        assertEquals(11200, line.words.get(2).ms);
        assertEquals(0, LrcParser.activeWordEndIndex(line, 9500));
        assertTrue(LrcParser.activeWordEndIndex(line, 10200) >= 5);
        assertEquals(line.text.length(), LrcParser.activeWordEndIndex(line, 12000));
    }

    @Test public void preservesOrderOnIdenticalTimestamps() {
        ArrayList<LrcParser.Line> lines = LrcParser.parse("[00:12.00]Original line\n[00:12.00]Translated line");
        assertEquals(2, lines.size());
        assertEquals("Original line", lines.get(0).text);
        assertEquals("Translated line", lines.get(1).text);
    }

    @Test public void cleansTrackQueryNoise() {
        assertEquals("Afterglow", LrcParser.cleanTrackQuery("Afterglow (Official Music Video).mp3"));
        assertEquals("Blue Hour", LrcParser.cleanTrackQuery("Blue_Hour [320 kbps] (Remastered 2021).flac"));
        assertEquals("", LrcParser.cleanTrackQuery(null));
    }
}
