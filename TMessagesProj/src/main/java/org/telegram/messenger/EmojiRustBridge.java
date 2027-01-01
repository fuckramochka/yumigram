package org.telegram.messenger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

/**
 * QA-only, bounded pure emoji range selector. Android spans/drawables and
 * the existing parseEmojis owner remain authoritative. No native cache or
 * retained text. Unsupported inputs and invalid responses fall back atomically.
 */
final class EmojiRustBridge {
    private static final int MAGIC = 0x454d4a31; // EMJ1
    static final int NATIVE_MIN = 1024;
    static final int NATIVE_MAX = 16384;
    static final int TABLE_MAX = 512;

    private EmojiRustBridge() {}

    interface NativeParser {
        int[] parse(String text, char[] membership, boolean hasCounter, int initial);
    }

    private static native int[] parseNative(String text, char[] membership,
                                             boolean hasCounter, int initial);

    static ArrayList<Emoji.EmojiSpanRange> tryParse(String text, int[] emojiOnly) {
        return tryParse(text, emojiOnly, EmojiRustBridge::parseNative);
    }

    static ArrayList<Emoji.EmojiSpanRange> tryParse(String text, int[] emojiOnly, NativeParser backend) {
        if (!BuildConfig.YUMI_CORE_QA_EXPERIMENT || text == null || text.isEmpty() ||
                emojiOnly != null && emojiOnly.length == 0) {
            return null;
        }

        // Conservative Java fast path handles plain text without JNI. If a
        // unit could trigger any Java emoji or variation-selector branch, the
        // existing parser or long-input native QA route handles the whole String.
        boolean ordinary = false;
        boolean possible = false;
        int n = text.length();
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if (possibleEmojiOrSelector(c)) {
                possible = true;
                break;
            }
            if (c != ' ' && c != '\n' && c != '\t') {
                ordinary = true;
            }
        }
        if (!possible) {
            ArrayList<Emoji.EmojiSpanRange> empty = new ArrayList<>();
            if (ordinary && emojiOnly != null) {
                emojiOnly[0] = 0;
            }
            return empty;
        }

        // Common short Strings and very large inputs stay on legacy. This
        // long-input threshold is experimental, not a physical-device result.
        if (n < NATIVE_MIN || n > NATIVE_MAX || backend == null) {
            return null;
        }

        // Avoid the known costly dense-emoji JNI case. Only a performance
        // selection heuristic: all accepted Strings use the same exact parser.
        int sampled = Math.min(n, 128);
        int candidates = 0;
        for (int k = 0; k < sampled; k++) {
            if (possibleEmojiOrSelector(text.charAt((int) ((long) k * n / sampled)))) {
                candidates++;
            }
        }
        if (candidates > sampled / 4) {
            return null;
        }

        try {
            // EmojiData.dataCharsMap is publicly mutable. Take an invocation-
            // owned membership snapshot rather than silently freezing a native
            // table. If the map changes detectably during the call, fall back.
            Map<Character, Boolean> table = EmojiData.dataCharsMap;
            int size = table.size();
            if (size < 0 || size > TABLE_MAX) {
                return null;
            }
            char[] membership = new char[size];
            int k = 0;
            boolean hadNull = false;
            for (Character key : table.keySet()) {
                if (key == null) {
                    hadNull = true;
                } else {
                    if (k >= size) return null;
                    membership[k++] = key;
                }
            }
            if (k + (hadNull ? 1 : 0) != size || table.size() != size) {
                return null;
            }
            if (k != membership.length) {
                membership = Arrays.copyOf(membership, k);
            }
            int initial = emojiOnly == null ? 0 : emojiOnly[0];
            int[] wire = backend.parse(text, membership, emojiOnly != null, initial);
            if (table.size() != size || table.containsKey(null) != hadNull) {
                return null;
            }
            for (char key : membership) {
                if (!table.containsKey(key)) {
                    return null;
                }
            }
            return decode(text, emojiOnly, wire);
        } catch (RuntimeException | LinkageError e) {
            // A missing old native archive, malformed/custom backend or
            // concurrent map modification does not change the Java result.
            return null;
        }
    }

    private static boolean possibleEmojiOrSelector(char c) {
        return c == 0x00a9 || c == 0x00ae || c >= 0x203c && c <= 0x3299 ||
                c >= 0xd83c && c <= 0xd83e || c >= 0xfe00 && c <= 0xfe0f;
    }

    /** No output/counter mutation until the entire wire validates. */
    static ArrayList<Emoji.EmojiSpanRange> decode(String text, int[] emojiOnly, int[] wire) {
        if (text == null || wire == null || emojiOnly != null && emojiOnly.length == 0) return null;
        int n = text.length();
        int counterFlag = emojiOnly == null ? 0 : 1;
        if (n > NATIVE_MAX || wire.length < 4 || wire.length > 4 + 5 * n ||
                wire[0] != MAGIC || wire[1] != counterFlag ||
                counterFlag == 0 && wire[2] != 0 || wire[3] < 0 || wire[3] > n) {
            return null;
        }
        // The Java counter can reset to zero or wrap by at most one increment
        // per input code unit. Reject impossible native counter transitions.
        if (counterFlag != 0 && wire[2] != 0 &&
                (((long) wire[2] - emojiOnly[0]) & 0xffffffffL) > n) {
            return null;
        }
        int p = 4;
        int priorEnd = 0;
        ArrayList<Emoji.EmojiSpanRange> ranges = new ArrayList<>(wire[3]);
        for (int i = 0; i < wire[3]; i++) {
            if (p > wire.length - 3) return null;
            int start = wire[p++];
            int end = wire[p++];
            int len = wire[p++];
            if (start < priorEnd || end <= start || end > n || len < 0 ||
                    len > n || len > wire.length - p) {
                return null;
            }
            char[] code = new char[len];
            for (int c = 0; c < len; c++) {
                int unit = wire[p++];
                if (unit < 0 || unit > 0xffff) return null;
                code[c] = (char) unit;
            }
            ranges.add(new Emoji.EmojiSpanRange(start, end, new String(code)));
            priorEnd = end;
        }
        if (p != wire.length) return null;
        if (emojiOnly != null) emojiOnly[0] = wire[2];
        return ranges;
    }
}
