package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LrcParser {
    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,4}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern WORD_TIME = Pattern.compile("<(\\d{1,4}):([0-5]\\d)(?:[.:](\\d{1,3}))?>");
    private static final Pattern OFFSET = Pattern.compile("(?i)\\[offset:([+-]?\\d{1,8})\\]");
    private static final Pattern FILE_EXT = Pattern.compile("(?i)\\.(mp3|flac|m4a|ogg|opus|wav|aac|wma|alac)$");
    private static final Pattern NOISE_BRACKETS = Pattern.compile("(?i)\\s*[\\(\\[](official\\s*(music\\s*)?video|official\\s*audio|lyric\\s*video|lyrics|audio|hd|hq|4k|320\\s*kbps|flac|remaster(ed)?(\\s*\\d{4})?|explicit|clean|visualizer|mv|prod\\.?[^\\)\\]]*)[\\)\\]]");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s{2,}");

    public static final class Word {
        public final long ms;
        private final long unclampedMs;
        public final String text;
        public final int startIndex;
        public final int endIndex;

        public Word(long ms, String text, int startIndex, int endIndex) {
            this.unclampedMs = ms;
            this.ms = Math.max(0, ms);
            this.text = text;
            this.startIndex = startIndex;
            this.endIndex = endIndex;
        }
    }

    public static final class Line {
        public final long ms;
        public final String text;
        public final ArrayList<Word> words;
        private final long repeatOffsetMs;

        Line(long ms, String text) {
            this(ms, text, null, 0);
        }

        Line(long ms, String text, ArrayList<Word> words, long repeatOffsetMs) {
            this.ms = ms;
            this.text = text;
            this.words = words;
            this.repeatOffsetMs = repeatOffsetMs;
        }

        /** Karaoke timestamps in repeated verses refer to the first line cue. */
        public long wordTimeMs(int index) {
            return Math.max(0, words.get(index).unclampedMs + repeatOffsetMs);
        }
    }

    public static ArrayList<Line> parse(String input) {
        ArrayList<Line> result = new ArrayList<>();
        if (input == null) return result;
        Matcher offset = OFFSET.matcher(input);
        long shift = offset.find() ? Long.parseLong(offset.group(1)) : 0;

        for (String row : input.split("\\r\\n|[\\r\\n]")) {
            Matcher time = TIME.matcher(row);
            String rawContent = time.replaceAll("").trim();
            if (rawContent.isEmpty()) continue;

            ArrayList<Word> parsedWords = null;
            String cleanText = rawContent;
            Matcher wm = WORD_TIME.matcher(rawContent);
            if (wm.find()) {
                wm.reset();
                parsedWords = new ArrayList<>();
                StringBuilder sb = new StringBuilder(rawContent.length());
                int lastEnd = 0;
                long pendingWordMs = -1;
                while (wm.find()) {
                    if (wm.start() > lastEnd) {
                        String seg = rawContent.substring(lastEnd, wm.start());
                        int sIdx = sb.length();
                        sb.append(seg);
                        if (pendingWordMs >= 0 && !seg.trim().isEmpty()) {
                            parsedWords.add(new Word(pendingWordMs - shift, seg, sIdx, sb.length()));
                        }
                    }
                    pendingWordMs = parseTimeMs(wm.group(1), wm.group(2), wm.group(3));
                    lastEnd = wm.end();
                }
                if (lastEnd < rawContent.length()) {
                    String tail = rawContent.substring(lastEnd);
                    int sIdx = sb.length();
                    sb.append(tail);
                    if (pendingWordMs >= 0 && !tail.trim().isEmpty()) {
                        parsedWords.add(new Word(pendingWordMs - shift, tail, sIdx, sb.length()));
                    }
                }
                cleanText = sb.toString().trim();
                if (cleanText.isEmpty()) continue;
                // Re-align word indices if leading whitespace was trimmed
                int leading = sb.indexOf(cleanText);
                if (leading > 0 || cleanText.length() != sb.length()) {
                    ArrayList<Word> shifted = new ArrayList<>(parsedWords.size());
                    for (Word w : parsedWords) {
                        int s = Math.max(0, w.startIndex - leading);
                        int e = Math.min(cleanText.length(), w.endIndex - leading);
                        if (e > s) shifted.add(new Word(w.unclampedMs, cleanText.substring(s, e), s, e));
                    }
                    parsedWords = shifted;
                }
                if (parsedWords.isEmpty()) parsedWords = null;
            }

            time.reset();
            long firstCueMs = -1;
            while (time.find()) {
                long ms = parseTimeMs(time.group(1), time.group(2), time.group(3));
                if (result.size() >= 5000) return new ArrayList<>();
                if (firstCueMs < 0) firstCueMs = ms;
                result.add(new Line(Math.max(0, ms - shift), cleanText, parsedWords, ms - firstCueMs));
            }
        }
        // Collections.sort is TimSort (stable), preserving original order for identical timestamps.
        Collections.sort(result, (a, b) -> Long.compare(a.ms, b.ms));
        return result;
    }

    private static long parseTimeMs(String minStr, String secStr, String fracStr) {
        long ms = Long.parseLong(minStr) * 60000L + Long.parseLong(secStr) * 1000L;
        if (fracStr != null) {
            ms += Integer.parseInt((fracStr + "00").substring(0, 3));
        }
        return ms;
    }

    public static int active(ArrayList<Line> lines, long ms) {
        int low = 0, high = lines.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (lines.get(mid).ms <= ms) low = mid + 1;
            else high = mid;
        }
        return low - 1;
    }

    public static int activeWordEndIndex(Line line, long ms) {
        if (line == null || line.words == null || line.words.isEmpty()) return -1;
        List<Word> words = line.words;
        int end = 0;
        for (int i = 0; i < words.size(); i++) {
            Word w = words.get(i);
            if (line.wordTimeMs(i) <= ms) {
                end = w.endIndex;
            } else {
                break;
            }
        }
        return end;
    }

    /** Strips common Telegram audio filename/tag noise for higher LRCLIB hit rates. */
    public static String cleanTrackQuery(String raw) {
        if (raw == null) return "";
        String cleaned = FILE_EXT.matcher(raw.trim()).replaceAll("");
        cleaned = NOISE_BRACKETS.matcher(cleaned).replaceAll(" ");
        cleaned = cleaned.replace('_', ' ');
        cleaned = MULTI_SPACE.matcher(cleaned).replaceAll(" ").trim();
        return cleaned;
    }
}
