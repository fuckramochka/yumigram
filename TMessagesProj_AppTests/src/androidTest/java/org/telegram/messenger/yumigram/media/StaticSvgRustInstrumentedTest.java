package org.telegram.messenger.yumigram.media;

import android.content.Context;
import android.graphics.Bitmap;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.xml.sax.SAXException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Explicit Android capability and existing StaticSvgCanvas acceptance gate. */
public class StaticSvgRustInstrumentedTest {
    @Test public void nativePathAndExistingRenderer() throws Exception {
        String mode=InstrumentationRegistry.getArguments().getString("yumiRustSvg");
        assumeTrue("Select yumiRustSvg=present or absent", "present".equals(mode) || "absent".equals(mode));
        boolean present="present".equals(mode);
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ClassLoader loader=context.getClassLoader();
        Class<?> nativeLoader=loader.loadClass("org.telegram.messenger.NativeLoader");
        nativeLoader.getMethod("initNativeLibs",Context.class).invoke(null,context);
        Class<?> path=loader.loadClass("org.telegram.messenger.yumigram.media.StaticSvgPath");
        Class<?> bridge=loader.loadClass("org.telegram.messenger.yumigram.media.StaticSvgPathNative");
        Method probe=bridge.getDeclaredMethod("tryRead",String.class);probe.setAccessible(true);
        Method legacy=path.getDeclaredMethod("readLegacy",String.class);legacy.setAccessible(true);
        Method selected=path.getDeclaredMethod("read",String.class,boolean.class);selected.setAccessible(true);
        if(present) assertNotNull("present must produce actual native result",probe.invoke(null,"M0 0L1 2"));
        else assertNull("old/incompatible archive fallback",probe.invoke(null,"M0 0L1 2"));
        String qa=InstrumentationRegistry.getArguments().getString("yumiRustSvgQa");
        if(qa!=null) {
            assertTrue("QA argument must be true/false",qa.equals("true")||qa.equals("false"));
            assertEquals(Boolean.parseBoolean(qa),loader.loadClass("org.telegram.messenger.BuildConfig")
                    .getField("YUMI_CORE_QA_EXPERIMENT").getBoolean(null));
        }
        String[] valid={"M0 0 L1 2", "M-0.00000 +0 L.12345,4096.00001 Z M1 2 H-3",
            "M2 2 H18 V18 H2 Z M6 6 Q10 2 14 6 C16 8 16 12 14 14 L6 14 Z",
            "M0 0 L1 2\u0000\f\r\t", "M0 0"+repeat(" C0 0 0 0 0 0",127)};
        for(String s:valid) {
            Object expected=legacy.invoke(null,s), actual=selected.invoke(null,s,true);
            assertEquals(expected,actual);
            if(present) assertEquals(expected,probe.invoke(null,s)); else assertNull(probe.invoke(null,s));
        }
        String[] invalid={"M0 0 Z","M,0 0 L1 2","M0 0 L1-2","M0 0 L.1.2 3","M0 0 l1 2",
            "M0 0 Q4097 2 3 4","M0 0 ZL1 2","M0\f0 L1 2","M0 0 L1 2\ud800",
            "M0 0"+repeat(" C0 0 0 0 0 0",128)};
        for(String s:invalid) {
            assertNull(probe.invoke(null,s));
            try{selected.invoke(null,s,true);fail("invalid SVG path accepted");}
            catch(InvocationTargetException ex){assertTrue(ex.getCause() instanceof SAXException);}
        }
        // Exercise the actual existing SAX/DOM/Android Path owner with a
        // deterministic synthetic shape. No media file or external resource.
        Class<?> canvas=loader.loadClass("org.telegram.messenger.yumigram.media.StaticSvgCanvas");
        Method render=canvas.getMethod("render",byte[].class,int.class,int.class);
        Bitmap bitmap=(Bitmap)render.invoke(null,svg("M2 2 H18 V18 H2 Z M6 6 Q10 2 14 6 C16 8 16 12 14 14 L6 14 Z"),40,40);
        assertNotNull(bitmap);assertEquals(0xffff5500,bitmap.getPixel(8,8));assertEquals(0,bitmap.getPixel(1,1));bitmap.recycle();
        for(String s:invalid) assertNull(render.invoke(null,svg(s),40,40));
        // Direct path allows a Float-rounded cap, but the unchanged SAX gate
        // independently rejects the original double numeric value >4096.
        assertNull(render.invoke(null,svg("M0 0 L4096.00001 2"),40,40));
        byte[] evil="<!DOCTYPE svg [<!ENTITY x SYSTEM 'file:///nonexistent'>]><svg xmlns='http://www.w3.org/2000/svg'><path d='&x;'/></svg>".getBytes(StandardCharsets.UTF_8);
        assertNull(render.invoke(null,evil,40,40));
    }
    private static String repeat(String s,int n){StringBuilder b=new StringBuilder(s.length()*n);for(int i=0;i<n;i++)b.append(s);return b.toString();}
    private static byte[] svg(String path){return ("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 20 20\"><path d=\""+path+"\" fill=\"#f50\"/></svg>").getBytes(StandardCharsets.UTF_8);}
}
