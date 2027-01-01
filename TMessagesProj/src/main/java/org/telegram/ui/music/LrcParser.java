package org.telegram.ui.music;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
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

    private static final int MAX_RUST_LRC_INPUT_BYTES = 256 * 1024;
    private static final int MAX_RUST_LRC_OUTPUT_BYTES = 4 * 1024 * 1024;
    private static final int MAX_LRC_LINES = 5000;
    private static final int LRC1_WIRE_MAGIC = 0x3143524c;
    private static final int LRC2_WIRE_MAGIC = 0x3243524c;
    private static final long MAX_TIMESTAMP_MS = 599_999_999L;
    private static final long MAX_OFFSET_MS = 99_999_999L;

    private static native byte[] nativeParseLrc(byte[] utf8);

    interface NativeLrc {
        byte[] parse(byte[] utf8);
    }

    public static ArrayList<Line> parse(String input) {
        return parse(input, false);
    }

    /**
     * Explicit per-invocation candidate selection, never persisted or global.
     * Android owners pass their opt-in QA build flag; default callers retain
     * Java. Full on-device parity and performance gates are still required
     * before changing shipping defaults.
     */
    public static ArrayList<Line> parse(String input, boolean useRust) {
        if (!useRust) return parseLegacy(input);
        return parseWithBackend(input, LrcParser::nativeParseLrc);
    }

    /** Package-private injectable pure backend boundary; no JNI in host tests. */
    static ArrayList<Line> parseWithBackend(String input, NativeLrc backend) {
        byte[] utf8 = eligibleUtf8(input);
        if (utf8 != null) {
            try {
                byte[] candidate = backend.parse(utf8);
                ArrayList<Line> lines = decodeRustWire(candidate);
                if (lines != null) return lines;
            } catch (UnsatisfiedLinkError unavailable) {
                // Older Android prebuilt: the complete Java route remains.
            }
        }
        return parseLegacy(input);
    }

    private static byte[] eligibleUtf8(String input) {
        if (input == null || input.length() > MAX_RUST_LRC_INPUT_BYTES) return null;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isHighSurrogate(c)) {
                if (++i == input.length() || !Character.isLowSurrogate(input.charAt(i))) return null;
            } else if (Character.isLowSurrogate(c)) {
                return null;
            }
        }
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        return bytes.length <= MAX_RUST_LRC_INPUT_BYTES ? bytes : null;
    }

    private static String readWireText(ByteBuffer buf, CharsetDecoder decoder) throws CharacterCodingException {
        int length = buf.getInt();
        if (length < 0 || length > MAX_RUST_LRC_INPUT_BYTES || length > buf.remaining()) {
            throw new IllegalArgumentException("invalid LRC text length");
        }
        ByteBuffer text = buf.slice();
        text.limit(length);
        buf.position(buf.position() + length);
        return decoder.decode(text).toString();
    }

    private static boolean scalarBoundary(String text, int index) {
        // Strict UTF-8 decoding already guarantees well-formed UTF-16. A
        // boundary on a low surrogate would split a supplementary character.
        return index == 0 || index == text.length() || !Character.isLowSurrogate(text.charAt(index));
    }

    private static boolean hasNonTrim(String text, int start, int end) {
        for (int i = start; i < end; i++) {
            if (text.charAt(i) > 0x20) return true;
        }
        return false;
    }

    /**
     * Accept LRC1 on old native archives and LRC2's compact UTF-16 ranges.
     * Reject any malformed or oversized native response atomically. Line cue
     * groups retain the same mutable shared ArrayList<Word> as Java's parser,
     * including aliasing when cue timestamps sort into different positions.
     */
    static ArrayList<Line> decodeRustWire(byte[] bytes) {
        if (bytes == null || bytes.length < 8 || bytes.length > MAX_RUST_LRC_OUTPUT_BYTES) return null;
        try {
            ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            int magic = buf.getInt();
            if (magic != LRC1_WIRE_MAGIC && magic != LRC2_WIRE_MAGIC) return null;
            boolean compact = magic == LRC2_WIRE_MAGIC;
            int groups = buf.getInt();
            if (groups < 0 || groups > MAX_LRC_LINES) return null;
            ArrayList<Line> lines = new ArrayList<>(groups);
            CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            for (int row = 0; row < groups; row++) {
                String text = readWireText(buf, decoder);
                if (text.isEmpty() || !text.equals(text.trim())) return null;
                int wordCount = buf.getInt();
                if (wordCount < -1 || wordCount == 0 || wordCount > text.length()
                        || wordCount > buf.remaining() / (compact ? 16 : 20)) return null;
                ArrayList<Word> words = null;
                if (wordCount > 0) {
                    words = new ArrayList<>(wordCount);
                    int previousEnd = 0;
                    for (int w = 0; w < wordCount; w++) {
                        long time = buf.getLong();
                        int start = buf.getInt();
                        int end = buf.getInt();
                        if (time < -MAX_OFFSET_MS || time > MAX_TIMESTAMP_MS + MAX_OFFSET_MS
                                || start < previousEnd || end <= start || end > text.length()
                                || !scalarBoundary(text, start) || !scalarBoundary(text, end)
                                || !hasNonTrim(text, start, end)) return null;
                        String wordText;
                        if (compact) {
                            // Native already built the clean row; no second UTF-8
                            // segment or decoder/CharBuffer is needed per word.
                            wordText = text.substring(start, end);
                        } else {
                            wordText = readWireText(buf, decoder);
                            if (wordText.length() != end - start
                                    || !text.regionMatches(start, wordText, 0, end - start)) return null;
                        }
                        words.add(new Word(time, wordText, start, end));
                        previousEnd = end;
                    }
                }
                int cueCount = buf.getInt();
                if (cueCount < 1 || cueCount > MAX_LRC_LINES - lines.size()
                        || cueCount > buf.remaining() / 16) return null;
                for (int c = 0; c < cueCount; c++) {
                    long ms = buf.getLong();
                    long repeat = buf.getLong();
                    if (ms < 0 || ms > MAX_TIMESTAMP_MS + MAX_OFFSET_MS
                            || repeat < -MAX_TIMESTAMP_MS || repeat > MAX_TIMESTAMP_MS
                            || (c == 0 && repeat != 0)) return null;
                    lines.add(new Line(ms, text, words, repeat));
                }
            }
            if (buf.hasRemaining()) return null;
            Collections.sort(lines, (a, b) -> Long.compare(a.ms, b.ms));
            return lines;
        } catch (IllegalArgumentException | java.nio.BufferUnderflowException | CharacterCodingException badWire) {
            return null;
        }
    }

    static ArrayList<Line> parseLegacy(String input) {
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
