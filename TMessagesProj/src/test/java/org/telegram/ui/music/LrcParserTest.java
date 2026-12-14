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
}
