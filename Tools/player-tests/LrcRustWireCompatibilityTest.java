package org.telegram.ui.music;

import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;

/** Exact old/new parser binaries in separate JVMs; verify fallback/decoding. */
public final class LrcRustWireCompatibilityTest {
    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("native.so 1|2 accept|fallback");
        System.load(args[0]);
        String lyrics = "[offset:+100]\n[00:00.1][00:02.3]<00:00.1> 😀x <00:00.2>é";
        Method nativeParse = LrcParser.class.getDeclaredMethod("nativeParseLrc", byte[].class);
        nativeParse.setAccessible(true);
        byte[] nativeBytes = (byte[])nativeParse.invoke(null, (Object)lyrics.getBytes(StandardCharsets.UTF_8));
        if (nativeBytes == null || nativeBytes[0] != 'L' || nativeBytes[1] != 'R'
                || nativeBytes[2] != 'C' || nativeBytes[3] != args[1].charAt(0))
            throw new AssertionError("native wire version not proven");
        var decoded = LrcParser.decodeRustWire(nativeBytes);
        boolean accept = args[2].equals("accept");
        if ((decoded != null) != accept) throw new AssertionError("wire acceptance differs");
        var expected = LrcParser.parseLegacy(lyrics);
        var actual = LrcParser.parse(lyrics, true);
        if (expected.size() != actual.size() || actual.size() != 2)
            throw new AssertionError("cue count");
        for (int i = 0; i < expected.size(); i++) {
            var a = expected.get(i);
            var b = actual.get(i);
            if (b.ms != a.ms || !a.text.equals(b.text) || a.words.size() != b.words.size())
                throw new AssertionError("cue differs");
            for (int j = 0; j < a.words.size(); j++) {
                var x = a.words.get(j);
                var y = b.words.get(j);
                if (x.ms != y.ms || !x.text.equals(y.text) || x.startIndex != y.startIndex
                        || x.endIndex != y.endIndex || a.wordTimeMs(j) != b.wordTimeMs(j))
                    throw new AssertionError("word differs");
            }
        }
        if (actual.get(0).words != actual.get(1).words) throw new AssertionError("repeat identity lost");
        System.out.println("PASS actual LRC" + args[1] + " " + args[2] + " with exact cue/word/alias parity");
    }
}
