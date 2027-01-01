package org.telegram.ui.music;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import com.sun.management.ThreadMXBean;

public final class LrcRustWireAllocationProbe {
    private static final ThreadMXBean BEAN = (ThreadMXBean)ManagementFactory.getThreadMXBean();
    private static final long THREAD_ID = Thread.currentThread().getId();
    private static volatile int sink;
    private static String input;
    private static int expected;

    public static void load(String path) {
        if (!BEAN.isThreadAllocatedMemorySupported()) throw new AssertionError("host allocation counter unavailable");
        BEAN.setThreadAllocatedMemoryEnabled(true);
        System.load(path);
    }

    public static long[] prepare(int rows, int wireVersion) throws Exception {
        expected = rows;
        input = LrcRustHostBenchmark.fixture(rows);
        Method nativeParse = LrcParser.class.getDeclaredMethod("nativeParseLrc", byte[].class);
        nativeParse.setAccessible(true);
        byte[] utf8 = input.getBytes(StandardCharsets.UTF_8);
        byte[] raw = (byte[])nativeParse.invoke(null, (Object)utf8);
        if (raw == null || raw[3] != wireVersion + '0') throw new AssertionError("wrong native wire");
        var parsed = LrcParser.decodeRustWire(raw);
        if (parsed == null || parsed.size() != rows) throw new AssertionError("native wire was not accepted");
        int words = 0;
        long expectedSavings = 0;
        for (var row : parsed) {
            if (row.words == null) continue;
            for (var word : row.words) {
                words++;
                expectedSavings += 4 + word.text.getBytes(StandardCharsets.UTF_8).length;
            }
        }
        return new long[]{utf8.length, raw.length, words, expectedSavings};
    }

    public static long[] sample() {
        long before = BEAN.getThreadAllocatedBytes(THREAD_ID);
        long start = System.nanoTime();
        ArrayList<LrcParser.Line> lines = LrcParser.parse(input, true);
        long elapsed = System.nanoTime() - start;
        long allocated = BEAN.getThreadAllocatedBytes(THREAD_ID) - before;
        if (lines.size() != expected) throw new AssertionError("cue count changed");
        var tail = lines.get(lines.size() - 1);
        sink ^= (int)(tail.ms + tail.wordTimeMs(0) + tail.text.length());
        return new long[]{elapsed, allocated};
    }
}
