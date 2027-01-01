package org.telegram.ui.music;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Uses actual LrcParser and the Rust parser via an executable framed oracle.
 * Does not simulate JNI linkage, Android timing, or claim device performance. */
public final class LrcRustDifferentialTest {
    private static final int MAX_INPUT = 256 * 1024;
    private static final int MAX_OUTPUT = 4 * 1024 * 1024;
    private static int assertions, cases, occurrences, words, jniCases;
    private static java.lang.reflect.Method nativeMethod;
    private static boolean nativePresent;

    private static byte[] nativeWire(byte[] utf8) {
        try {
            return (byte[])nativeMethod.invoke(null, (Object)utf8);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("actual JNI invocation failed", ex);
        }
    }

    private static void require(boolean condition, String msg) {
        assertions++;
        if (!condition) throw new AssertionError(msg);
    }

    private static void exact(ArrayList<LrcParser.Line> java, ArrayList<LrcParser.Line> rust, String label) {
        require(rust != null && java.size() == rust.size(), label + ": size");
        var javaGroups = new java.util.IdentityHashMap<ArrayList<LrcParser.Word>, ArrayList<LrcParser.Word>>();
        var rustGroups = new java.util.IdentityHashMap<ArrayList<LrcParser.Word>, ArrayList<LrcParser.Word>>();
        for (int i = 0; i < java.size(); i++) {
            var a = java.get(i);
            var b = rust.get(i);
            occurrences++;
            require(a.ms == b.ms && a.text.equals(b.text), label + ": line " + i);
            require((a.words == null) == (b.words == null), label + ": null word list " + i);
            if (a.words != null) {
                require(a.words.size() == b.words.size(), label + ": word count " + i);
                // Both directions ensure repeated lists retain exactly the Java aliases,
                // not accidentally sharing independent rows with equal content.
                require(javaGroups.putIfAbsent(a.words, b.words) == null
                        || javaGroups.get(a.words) == b.words, label + ": Java group alias");
                require(rustGroups.putIfAbsent(b.words, a.words) == null
                        || rustGroups.get(b.words) == a.words, label + ": Rust group alias");
                for (int j = 0; j < a.words.size(); j++) {
                    words++;
                    var x = a.words.get(j);
                    var y = b.words.get(j);
                    require(x.ms == y.ms && x.startIndex == y.startIndex && x.endIndex == y.endIndex
                            && x.text.equals(y.text), label + ": word " + i + "/" + j);
                    require(a.wordTimeMs(j) == b.wordTimeMs(j), label + ": repeat timing " + i + "/" + j);
                    // For short rows, exercise every boundary; for very dense
                    // rows sample at most 32 to avoid quadratic Java lookup.
                    if (j < 16 || j >= a.words.size() - 16) {
                        for (long time = a.wordTimeMs(j) - 1; time <= a.wordTimeMs(j) + 1; time++) {
                            require(LrcParser.activeWordEndIndex(a, time) == LrcParser.activeWordEndIndex(b, time),
                                    label + ": active word");
                        }
                    }
                }
            }
            for (long time = a.ms - 1; time <= a.ms + 1; time++) {
                require(LrcParser.active(java, time) == LrcParser.active(rust, time), label + ": active line");
            }
        }
    }

    private static final class Oracle implements AutoCloseable {
        final Process process;
        final DataInputStream out;
        final DataOutputStream in;
        Oracle(String path) throws IOException {
            process = new ProcessBuilder(path).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            out = new DataInputStream(process.getInputStream());
            in = new DataOutputStream(process.getOutputStream());
        }
        byte[] wire(byte[] data) throws IOException {
            in.writeInt(data.length);
            in.write(data);
            in.flush();
            int len = out.readInt();
            if (len == -1) return null;
            require(len >= 0 && len <= MAX_OUTPUT, "bounded oracle output");
            byte[] result = out.readNBytes(len);
            require(result.length == len, "complete oracle output");
            return result;
        }
        @Override public void close() throws Exception {
            in.close();
            require(process.waitFor() == 0, "oracle exit clean");
            out.close();
        }
    }

    private static byte[] compare(Oracle oracle, String input, String label) throws IOException {
        cases++;
        var expected = LrcParser.parseLegacy(input);
        require(input != null, "paired corpus excludes null; fallback tested separately");
        byte[] wire = oracle.wire(input.getBytes(StandardCharsets.UTF_8));
        var decoded = LrcParser.decodeRustWire(wire);
        exact(expected, decoded, label);
        // Inject the same bytes through the production selector path, and make
        // the candidate invocation count explicit (no silent test fallback).
        int[] calls = {0};
        var result = LrcParser.parseWithBackend(input, bytes -> {
            calls[0]++;
            require(java.util.Arrays.equals(bytes, input.getBytes(StandardCharsets.UTF_8)), label + ": owned UTF-8 snapshot");
            return wire;
        });
        require(calls[0] == 1, label + ": single batch call");
        exact(expected, result, label + " selector");
        if (nativeMethod != null) {
            byte[] jni = nativeWire(input.getBytes(StandardCharsets.UTF_8));
            require(nativePresent ? java.util.Arrays.equals(wire, jni) : jni == null,
                    label + ": actual JNI response");
            jniCases++;
            exact(expected, LrcParser.parse(input, true), label + " actual opt-in entry");
        }
        return wire;
    }

    private static String padded(String prefix) {
        int bytes = prefix.getBytes(StandardCharsets.UTF_8).length;
        return prefix + "x".repeat(MAX_INPUT - bytes);
    }

    private static String randomCorpus(int seed) {
        Random random = new Random(0x7bcab02bL + seed);
        String[] tags = {"[00:00]", "[0:01.9]", "[01:02.01]", "[9999:59.999]", "[12:03:4]",
                "[99:60]", "[0:00.0000]", "[00000:12]", "[٠١:١٢]", "[00:00", "[00:01]",
                "[00:01.001]", "[01:09:001]", "[00:01.003]", "[1:02.3]", "[ar:Artist]",
                "[offset:987654321]", "[OFFSET:+000001]", "[Offset:-99999999]"};
        String[] wordTags = {"<00:00>", "<99:59.1>", "<00:12:34>", "<01:00.001>", "<0:12>", "<9999:59.999>",
                "<00:90>", "<01234:00>", "<00:00.0000>", "<00:00", "<٠١:٠٢>", "<01:02>", "<00:00:9>"};
        String[] segments = {"", " ", "   \t", "abc", "🌙", " 👩‍🎤  ", "e\u0301 ", " NBSP\u00a0 ", "Ａ", "宇宙",
                "відлуння", "\u0000\u001f", "\u001bfoo", "[maybe]", "\u0085", "א", "🇺🇦", "[]<>", " ✨ ",
                "\u2028", "\u2029", "  \u0001"};
        String[] breaks = {"\r\n", "\r", "\n"};
        StringBuilder out = new StringBuilder();
        if (seed % 3 == 0) out.append("[offset:").append(seed % 2 == 0 ? "+" : "-")
                .append(random.nextInt(99999999)).append("]\n");
        for (int i = 0; i < 40; i++) {
            if (random.nextBoolean()) out.append(segments[random.nextInt(segments.length)]);
            for (int c = 0; c < random.nextInt(4) + 1; c++) {
                out.append(tags[random.nextInt(tags.length)]);
                if (random.nextBoolean()) out.append(segments[random.nextInt(segments.length)]);
            }
            for (int w = 0; w < 1 + random.nextInt(8); w++) {
                if (random.nextBoolean()) out.append(wordTags[random.nextInt(wordTags.length)]);
                out.append(segments[random.nextInt(segments.length)]);
                if (random.nextInt(8) == 0) out.append(tags[random.nextInt(tags.length)]);
            }
            out.append(breaks[random.nextInt(breaks.length)]);
        }
        if (seed % 3 == 1) out.append("[OFFSET:-").append(random.nextInt(99999999)).append(']');
        return out.toString();
    }

    private static void rejectWire(byte[] wire, String label) {
        require(LrcParser.decodeRustWire(wire) == null, label);
        var legacy = LrcParser.parseLegacy("[00:01]fallback");
        exact(legacy, LrcParser.parseWithBackend("[00:01]fallback", bytes -> wire), label + " fallback");
    }

    private static byte[] malformedText() {
        // LRC1, one row, one UTF-8 byte (invalid continuation), then bogus payload.
        ByteBuffer buf = ByteBuffer.allocate(21).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(0x3143524c).putInt(1).putInt(1).put((byte)0x80).putInt(-1).putInt(1);
        return buf.array();
    }

    private static byte[] compactRanges(String text, int... ranges) {
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        ByteBuffer b = ByteBuffer.allocate(8 + 4 + utf8.length + 4
                + ranges.length / 2 * 16 + 4 + 16).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x3243524c).putInt(1).putInt(utf8.length).put(utf8).putInt(ranges.length / 2);
        for (int i = 0; i < ranges.length; i += 2) {
            b.putLong(250).putInt(ranges[i]).putInt(ranges[i + 1]);
        }
        b.putInt(1).putLong(1000).putLong(0);
        return b.array();
    }

    private static void checkCompactRanges() {
        var valid = LrcParser.decodeRustWire(compactRanges("😀 ab", 0, 2, 3, 5));
        require(valid != null && valid.size() == 1 && valid.get(0).words.size() == 2,
                "LRC2 valid scalar range");
        require(valid.get(0).words.get(0).text.equals("😀")
                && valid.get(0).words.get(1).text.equals("ab"), "LRC2 reconstructs word text");
        rejectWire(compactRanges("😀 ab", 1, 2), "LRC2 start splits surrogate");
        rejectWire(compactRanges("😀 ab", 0, 1), "LRC2 end splits surrogate");
        rejectWire(compactRanges("😀 ab", 2, 3), "LRC2 whitespace-only segment");
        rejectWire(compactRanges("😀 ab", -1, 2), "LRC2 negative start");
        rejectWire(compactRanges("😀 ab", 3, 6), "LRC2 over-bound end");
        rejectWire(compactRanges("😀 ab", 3, 3), "LRC2 empty range");
        rejectWire(compactRanges("😀 ab", 0, 5, 3, 5), "LRC2 overlapping ranges");
        byte[] bad = compactRanges("😀 ab", 0, 2, 3, 5);
        // Offset 12 is the start of row UTF-8 text.
        bad[12] = (byte)0xff;
        rejectWire(bad, "LRC2 invalid UTF-8 row");
        bad = compactRanges("😀 ab", 0, 2);
        // 8-byte header + 4-byte length + 7 UTF-8 bytes + 4-byte count.
        ByteBuffer.wrap(bad).order(ByteOrder.LITTLE_ENDIAN).putLong(23, Long.MIN_VALUE);
        rejectWire(bad, "LRC2 invalid time");
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1 && args.length != 3) throw new IllegalArgumentException(
                "usage: ... LrcRustDifferentialTest /path/to/oracle [/path/to/host-jni.so present|absent]");
        if (args.length == 3) {
            require(args[2].equals("present") || args[2].equals("absent"), "native mode");
            nativePresent = args[2].equals("present");
            System.load(args[1]);
            nativeMethod = LrcParser.class.getDeclaredMethod("nativeParseLrc", byte[].class);
            nativeMethod.setAccessible(true);
        }
        try (Oracle oracle = new Oracle(args[0])) {
            List<String> sourceCases = List.of(
                    "[01:04.123][00:03.4]repeat\r\n[00:25.07]middle",
                    "[00:05]one\n[00:10]two\n[00:15]three",
                    "[ar:Artist]\n[99:99]x\nplain text\n[01:00]",
                    "[00:00.1]a\n[offset:+200]",
                    "[offset:-200]\n[00:00.1]a",
                    "[00:10.00]<00:10.00>Hello <00:10.50>beautiful <00:11.20>world",
                    "[00:10][01:10]<00:10>Hear <00:10.8>me",
                    "[offset:+1000]\r[00:00.2][00:10.2]<00:00.2>One  <00:00.3>\r[00:12]Next",
                    "[00:12.00]Original line\n[00:12.00]Translated line",
                    "", " \r\n\t", "[00:01.2]<00:01.2>😀x <00:02.34>é",
                    "[00:01:1]<00:01:2> <00:01:3>  😀 <00:00:1>  \t",
                    "[00:00][00:00][00:00] <00:00> x <00:00> y\n[00:00] <00:00> x <00:00> y",
                    "[offset:999999999][OFFSET:-99999999]\r[9999:59.999]<9999:59.999>MAX",
                    "[offset:+99999999]\n[00:00][9999:59.999]<00:00>first <9999:59.999>end",
                    "[00:00]prefix <00:00>\t <00:01>abc <00:02>\u0000 trailing",
                    "before [00:00] after [00:00] tags\n[00:00]\u00a0"
            );
            for (int i = 0; i < sourceCases.size(); i++) compare(oracle, sourceCases.get(i), "source/" + i);
            for (int seed = 0; seed < 320; seed++) compare(oracle, randomCorpus(seed), "random/" + seed);
            compare(oracle, padded("[00:01]x\n".repeat(4999) + "[00:01]"), "5000 row cap");
            compare(oracle, padded("[00:01]x\n".repeat(5000) + "[00:01]"), "5001 rows reset");
            compare(oracle, padded("[00:01]".repeat(5001)), "5001 repeat cues reset");
            compare(oracle, padded("[00:00]" + "<00:00>🎵 ".repeat(20000)), "dense unicode karaoke");
            compare(oracle, padded("[00:00]".repeat(5000) + "<00:00>"), "5000 repeated word groups");
            compare(oracle, "[00:01]" + "é".repeat((MAX_INPUT - 7) / 2), "multibyte input bound");
            require(oracle.wire(new byte[] {(byte)0xc0, (byte)0x80}) == null, "Rust malformed UTF-8 rejected");
            require(oracle.wire(new byte[MAX_INPUT + 1]) == null, "Rust over-bound rejected");
            if (nativeMethod != null) {
                require(nativeWire(new byte[] {(byte)0xc0, (byte)0x80}) == null, "JNI invalid UTF-8 rejected");
                require(nativeWire(new byte[MAX_INPUT + 1]) == null, "JNI over-bound rejected");
            }
            byte[] wire = compare(oracle, "[00:01][00:02]<00:00>abc <00:01>🌙", "wire mutation base");
            rejectWire(null, "missing native");
            rejectWire(new byte[MAX_OUTPUT + 1], "oversized output");
            rejectWire(malformedText(), "invalid UTF-8 text");
            for (int length = 0; length < wire.length; length++)
                rejectWire(java.util.Arrays.copyOf(wire, length), "truncated " + length);
            rejectWire(java.util.Arrays.copyOf(wire, wire.length + 1), "trailing bytes");
            byte[] bad = wire.clone();
            bad[0] ^= 0xff;
            rejectWire(bad, "bad wire magic");
            bad = wire.clone();
            ByteBuffer.wrap(bad).order(ByteOrder.LITTLE_ENDIAN).putInt(4, Integer.MAX_VALUE);
            rejectWire(bad, "bad group count");
        }
        checkCompactRanges();
        int[] calls = {0};
        LrcParser.NativeLrc shouldNotRun = bytes -> { calls[0]++; throw new AssertionError("ineligible native called"); };
        for (String input : new String[] {null, "[00:01]x\ud800", "[00:01]\udc00", "x".repeat(MAX_INPUT + 1),
                "é".repeat(MAX_INPUT / 2 + 1)}) {
            exact(LrcParser.parseLegacy(input), LrcParser.parseWithBackend(input, shouldNotRun), "ineligible fallback");
        }
        require(calls[0] == 0, "ineligible never crossed JNI");
        exact(LrcParser.parseLegacy("[00:01]x"), LrcParser.parseWithBackend("[00:01]x",
                bytes -> {throw new UnsatisfiedLinkError("missing native");}), "missing JNI fallback");
        exact(LrcParser.parseLegacy("[00:01]x"), LrcParser.parse("[00:01]x", true), "actual opt-in Java entry fallback");
        require(LrcParser.parse("[00:01]x").size() == 1, "default Java restored");
        System.out.printf("PASS LRC Java/Rust differential: %d paired cases, %d compared occurrences, %d compared words, %d assertions; JNI cases=%d mode=%s%n",
                cases, occurrences, words, assertions, jniCases,
                nativeMethod == null ? "not linked" : nativePresent ? "actual host present" : "actual host absent");
    }
}
