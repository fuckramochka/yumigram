package org.telegram.ui.music;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class LrcParserPropertyTest {
    private static final int MAX_BYTES = 256 * 1024;
    private static final String[] WORDS = {"🎶", "відлуння", "e\u0301", "宇宙", "👩‍🎤", "ночь"};
    private static final String[] NEWLINES = {"\n", "\r\n", "\r"};

    private record Cue(long time, String text, long[] wordTimes, int[] wordEnds) {}

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static String tag(char open, long ms, int fraction) {
        long f = ms % 1000;
        return String.format(Locale.ROOT, "%c%02d:%02d%s%s%c", open, ms / 60000, ms / 1000 % 60,
                fraction == 2 ? ":" : ".", String.format(Locale.ROOT, "%03d", f).substring(0, fraction),
                open == '[' ? ']' : '>');
    }

    private static int corpus(long seed) {
        Random random = new Random(seed);
        StringBuilder source = new StringBuilder("[ar:Unknown]\r\n\r[00:10]\n[00:11]<00:11>\r");
        List<Cue> expected = new ArrayList<>();
        long shift = random.nextInt(70_000) - 25_000;
        for (int row = 0; row < 72; row++) {
            long first = random.nextInt(1300) * 100L;
            long[] lineTimes = switch (row % 4) {
                case 0 -> new long[]{first, first / 2 / 100 * 100, first + 45000};
                case 1 -> new long[]{first, first};
                default -> new long[]{first};
            };
            for (long time : lineTimes) source.append(tag('[', time, 1 + row % 3));

            int count = 1 + random.nextInt(7);
            long[] absoluteWords = new long[count];
            int[] wordEnds = new int[count];
            long wordMs = first;
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < count; i++) {
                wordMs += random.nextInt(8) * 100L;
                String word = WORDS[random.nextInt(WORDS.length)] + (i == count - 1 ? "" : " ");
                source.append(tag('<', wordMs, 1 + i % 3)).append(i == 0 ? "  " : "").append(word);
                absoluteWords[i] = wordMs;
                wordEnds[i] = text.append(word).length();
            }
            source.append("  ").append(NEWLINES[row % NEWLINES.length]);
            for (long time : lineTimes) {
                long[] normalized = absoluteWords.clone();
                for (int i = 0; i < count; i++) normalized[i] = Math.max(0, normalized[i] - shift + time - first);
                expected.add(new Cue(Math.max(0, time - shift), text.toString(), normalized, wordEnds));
            }
        }
        source.append("[offset:").append(shift >= 0 ? "+" : "").append(shift).append("]\r\n");
        expected.sort(Comparator.comparingLong(Cue::time));
        var actual = LrcParser.parse(source.toString());
        require(actual.size() == expected.size(), "cue count seed=" + seed);
        for (int n = 0; n < actual.size(); n++) {
            var line = actual.get(n);
            var cue = expected.get(n);
            require(line.ms == cue.time && line.text.equals(cue.text), "stable cue/time/text seed=" + seed + " index=" + n);
            require(line.words.size() == cue.wordTimes.length, "word count");
            int previousEnd = 0;
            for (int w = 0; w < line.words.size(); w++) {
                var word = line.words.get(w);
                require(word.startIndex == previousEnd && word.endIndex == cue.wordEnds[w]
                        && word.endIndex <= line.text.length(), "monotone UTF-16 range");
                require(word.text.equals(line.text.substring(word.startIndex, word.endIndex)), "segment text");
                require(!Character.isLowSurrogate(line.text.charAt(word.startIndex))
                        && !Character.isHighSurrogate(line.text.charAt(word.endIndex - 1)), "surrogate boundary");
                require(line.wordTimeMs(w) == cue.wordTimes[w], "logical word offset");
                for (long at = cue.wordTimes[w] - 1; at <= cue.wordTimes[w] + 1; at++) {
                    int expectedEnd = 0;
                    for (int j = 0; j < cue.wordTimes.length; j++) {
                        if (cue.wordTimes[j] <= at) expectedEnd = cue.wordEnds[j];
                    }
                    require(LrcParser.activeWordEndIndex(line, at) == expectedEnd, "karaoke lookup at boundary");
                }
                previousEnd = word.endIndex;
            }
            for (long position = line.ms - 1; position <= line.ms + 1; position++) {
                int expectedActive = -1;
                for (int j = 0; j < expected.size(); j++) if (expected.get(j).time <= position) expectedActive = j;
                require(LrcParser.active(actual, position) == expectedActive, "line lookup at boundary");
            }
        }
        return actual.size();
    }

    private static void padded(String prefix, int bytes, int expectedCount, int expectedWords, String shape) {
        int current = prefix.getBytes(StandardCharsets.UTF_8).length;
        require(current < bytes, "fixture too large");
        String source = prefix + "x".repeat(bytes - current);
        require(source.getBytes(StandardCharsets.UTF_8).length == bytes, "exact byte count");
        long start = System.nanoTime();
        var result = LrcParser.parse(source);
        double elapsed = (System.nanoTime() - start) / 1_000_000.0;
        require(result.size() == expectedCount, shape + " cue cap");
        if (expectedWords > 0) require(result.get(0).words.size() == expectedWords, "dense word count");
        System.out.printf(Locale.ROOT, "LrcParser stress %s: %,d bytes, %,d cues, %.1f ms (informational)%n",
                shape, bytes, result.size(), elapsed);
    }

    public static void main(String[] args) {
        int cues = 0;
        for (long seed : new long[]{0, 1, 17, 101, 2026, 0x5eed, Long.MIN_VALUE, Long.MAX_VALUE}) cues += corpus(seed);
        require(LrcParser.parse("[ti:Instrumental]\r[00:00]\r\n[00:01]<00:01>").isEmpty(), "no phantom timed row");
        require(LrcParser.activeWordEndIndex(new LrcParser.Line(0, "line only"), 1000) == -1, "no karaoke");
        padded("[00:00]x\r\n".repeat(5000), MAX_BYTES, 5000, 0, "physical rows at cap");
        padded("[00:00]x\r\n".repeat(5001), MAX_BYTES, 0, 0, "physical rows over cap");
        padded("[00:00]".repeat(5001), MAX_BYTES, 0, 0, "repeat cues over cap");
        padded("[00:00]" + "<00:00>🎶 ".repeat(21000) + "<00:01>", MAX_BYTES, 1, 21001, "one dense karaoke row");
        System.out.println("LrcParser properties: 8 fixed seeds, " + cues + " timed occurrences passed");
    }
}
