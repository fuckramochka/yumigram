package org.telegram.ui.music;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.List;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Explicit ARM64 device/JNI gate; does not change the default app backend. */
public class LrcRustInstrumentedTest {
    @Test
    public void selectedBackendUsesActualNativeCapabilityOrLegacy() throws Exception {
        String mode = InstrumentationRegistry.getArguments().getString("yumiRustLrc");
        assumeTrue("Select yumiRustLrc=present or absent", "present".equals(mode) || "absent".equals(mode));
        boolean present = "present".equals(mode);

        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ClassLoader loader = context.getClassLoader();
        Class<?> nativeLoader = loader.loadClass("org.telegram.messenger.NativeLoader");
        nativeLoader.getMethod("initNativeLibs", Context.class).invoke(null, context);
        Class<?> parser = loader.loadClass("org.telegram.ui.music.LrcParser");
        Method parse = parser.getMethod("parse", String.class);
        Method optInParse = parser.getMethod("parse", String.class, boolean.class);
        Method legacy = parser.getDeclaredMethod("parseLegacy", String.class);
        Method nativeParse = parser.getDeclaredMethod("nativeParseLrc", byte[].class);
        legacy.setAccessible(true);
        nativeParse.setAccessible(true);

        String[] corpus = {
                "", "[offset:+500]\n[00:00.1][00:01.1]<00:00.1> 🌙 <00:00.2>e\u0301",
                "[01:00][00:00][02:00]<00:00>one <00:00:7>two",
                "[00:10]line\n[00:10]translation",
                "[9999:59.999]<9999:59.9>🎵 [offset:-99999999]",
                "[99:99]broken\n[ar:Artist]", repeat("[00:01]", 5001) + "over cap",
                "[00:01]" + repeat("<00:01>🧪 ", 2000), "[00:01]x\ud800",
                repeat("x", 256 * 1024 + 1)
        };
        // Probe a known-valid batch directly so present-mode cannot pass by
        // merely retrying Java after a missing or mismatched native symbol.
        byte[] wire = null;
        try {
            wire = (byte[])nativeParse.invoke(null, (Object)"[00:01]ready".getBytes(StandardCharsets.UTF_8));
        } catch (InvocationTargetException ex) {
            if (!(ex.getCause() instanceof UnsatisfiedLinkError) || present) throw ex;
        }
        if (present) {
            assertNotNull("present mode must have native wire result", wire);
            assertTrue(wire.length >= 8);
            assertEquals('L', wire[0]);
            assertEquals('R', wire[1]);
            assertEquals('C', wire[2]);
            assertTrue("LRC1 or LRC2 wire version", wire[3] == '1' || wire[3] == '2');
            String expectedWire = InstrumentationRegistry.getArguments().getString("yumiRustLrcWire");
            if (expectedWire != null) {
                assertTrue("Expected wire must be 1 or 2", expectedWire.equals("1") || expectedWire.equals("2"));
                assertEquals(expectedWire.charAt(0), wire[3]);
            }
            assertNull(nativeParse.invoke(null, (Object)new byte[] {(byte)0xff}));
            assertNull(nativeParse.invoke(null, (Object)new byte[256 * 1024 + 1]));
        } else {
            assertNull("old/prebuilt mode must not select Rust", wire);
        }

        for (String input : corpus) {
            equal((List<?>)legacy.invoke(null, input), (List<?>)optInParse.invoke(null, input, true));
        }
        equal((List<?>)legacy.invoke(null, "[00:01]legacy restored"),
                (List<?>)parse.invoke(null, "[00:01]legacy restored"));
    }

    private static String repeat(String s, int times) {
        StringBuilder out = new StringBuilder(s.length() * times);
        for (int i = 0; i < times; i++) out.append(s);
        return out.toString();
    }

    private static void equal(List<?> a, List<?> b) throws Exception {
        assertEquals(a.size(), b.size());
        IdentityHashMap<Object, Object> groups = new IdentityHashMap<>();
        IdentityHashMap<Object, Object> reverse = new IdentityHashMap<>();
        for (int i = 0; i < a.size(); i++) {
            Object l = a.get(i), r = b.get(i);
            Class<?> lineType = l.getClass();
            assertEquals(lineType.getField("ms").get(l), lineType.getField("ms").get(r));
            assertEquals(lineType.getField("text").get(l), lineType.getField("text").get(r));
            List<?> lw = (List<?>)lineType.getField("words").get(l);
            List<?> rw = (List<?>)lineType.getField("words").get(r);
            assertEquals(lw == null, rw == null);
            if (lw == null) continue;
            assertEquals(lw.size(), rw.size());
            assertTrue(!groups.containsKey(lw) || groups.get(lw) == rw);
            assertTrue(!reverse.containsKey(rw) || reverse.get(rw) == lw);
            groups.put(lw, rw);
            reverse.put(rw, lw);
            Method wordTime = lineType.getMethod("wordTimeMs", int.class);
            for (int j = 0; j < lw.size(); j++) {
                Object x = lw.get(j), y = rw.get(j);
                Class<?> wordType = x.getClass();
                for (String field : new String[] {"ms", "text", "startIndex", "endIndex"}) {
                    assertEquals(wordType.getField(field).get(x), wordType.getField(field).get(y));
                }
                assertEquals(wordTime.invoke(l, j), wordTime.invoke(r, j));
            }
        }
    }
}
