package org.telegram.ui.music;

/** Allocation-free parser for the first two components of a stored music key.
 * Preserves String.split(":") (trailing empty segments discarded), and the
 * platform's Long/Integer.parseInt Unicode digit and overflow semantics.
 * The document component remains opaque and the controller still validates the
 * full expected key against the actual retrieved MessageObject.
 */
final class MusicReferenceParser {
    private MusicReferenceParser() {}

    /** On success writes dialog ID and message ID into caller's reusable pair. */
    static boolean parse(String ref, long[] pair) {
        final int first = ref.indexOf(':');
        final int second = first < 0 ? -1 : ref.indexOf(':', first + 1);
        if (first <= 0 || second <= first + 1) {
            return false;
        }
        int last = ref.length() - 1;
        while (last > second && ref.charAt(last) == ':') {
            last--;
        }
        if (last <= second) {
            // split(":") would have fewer than three non-trailing segments.
            return false;
        }
        return parseSigned(ref, 0, first, Long.MIN_VALUE, Long.MAX_VALUE, pair, 0)
                && parseSigned(ref, first + 1, second, Integer.MIN_VALUE, Integer.MAX_VALUE, pair, 1);
    }

    private static boolean parseSigned(String text, int from, int to, long min, long max,
                                       long[] out, int slot) {
        int i = from;
        if (i >= to) {
            return false;
        }
        final char sign = text.charAt(i);
        final boolean negative = sign == '-';
        if (negative || sign == '+') {
            i++;
        }
        if (i == to) {
            return false;
        }
        // Negative accumulation handles MIN_VALUE without overflowing.
        final long limit = negative ? min : -max;
        final long multMin = limit / 10;
        long result = 0;
        for (; i < to; i++) {
            final char ch = text.charAt(i);
            final int digit = ch >= '0' && ch <= '9' ? ch - '0' : Character.digit(ch, 10);
            if (digit < 0 || result < multMin) {
                return false;
            }
            result *= 10;
            if (result < limit + digit) {
                return false;
            }
            result -= digit;
        }
        out[slot] = negative ? result : -result;
        return true;
    }
}
