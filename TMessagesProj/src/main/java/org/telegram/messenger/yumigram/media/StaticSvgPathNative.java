package org.telegram.messenger.yumigram.media;

import java.util.ArrayList;
import java.util.List;

/** Optional bounded command parser only. SAX/DOM and Android Path remain owned
 * by their original classes. Reject malformed native replies atomically. */
final class StaticSvgPathNative {
    private static final int MAX_INPUT = 4096;
    private static final int MAX_COMMANDS = 128;
    private static final int MAX_OUTPUT = MAX_COMMANDS * 7;
    private StaticSvgPathNative() {}
    private static native int[] nativeRead(String points);

    static List<StaticSvgPath.Command> tryRead(String points) {
        if (points == null || points.length() == 0 || points.length() > MAX_INPUT) return null;
        try {
            return decode(nativeRead(points));
        } catch (UnsatisfiedLinkError unavailable) {
            return null;
        }
    }

    static List<StaticSvgPath.Command> decode(int[] raw) {
        if (raw == null || raw.length == 0 || raw.length > MAX_OUTPUT) return null;
        List<StaticSvgPath.Command> commands = new ArrayList<>();
        int i = 0;
        boolean open = false, drawn = false;
        while (i < raw.length) {
            int v = raw[i++];
            if (commands.size() == MAX_COMMANDS || (v != 'M' && !open)) return null;
            int n = switch (v) {
                case 'M', 'L' -> 2;
                case 'H', 'V' -> 1;
                case 'C' -> 6;
                case 'Q' -> 4;
                case 'Z' -> 0;
                default -> -1;
            };
            if (n < 0 || n > raw.length - i) return null;
            Float[] a = new Float[n];
            for (int j = 0; j < n; j++) {
                float f = Float.intBitsToFloat(raw[i++]);
                if (!Float.isFinite(f) || Math.abs(f) > 4096) return null;
                a[j] = f;
            }
            char c = (char)v;
            open = c != 'Z';
            drawn |= c != 'M' && c != 'Z';
            commands.add(new StaticSvgPath.Command(c, List.of(a)));
        }
        return drawn ? List.copyOf(commands) : null;
    }
}
