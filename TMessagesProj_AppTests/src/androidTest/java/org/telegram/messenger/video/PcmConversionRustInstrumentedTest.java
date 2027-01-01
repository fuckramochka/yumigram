package org.telegram.messenger.video;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.Random;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Actual ARM64 Android JNI capability, buffer semantics and converter parity.
 * Explicit test argument only; does not change default application settings. */
public class PcmConversionRustInstrumentedTest {
    @Test public void actualConverterAndCapability() throws Exception {
        String mode = InstrumentationRegistry.getArguments().getString("yumiRustPcm");
        assumeTrue("Select yumiRustPcm=present or absent", "present".equals(mode) || "absent".equals(mode));
        boolean present = "present".equals(mode);
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ClassLoader loader=context.getClassLoader();
        Class<?> nativeLoader=loader.loadClass("org.telegram.messenger.NativeLoader");
        nativeLoader.getMethod("initNativeLibs",Context.class).invoke(null,context);
        Class<?> converter=loader.loadClass("org.telegram.messenger.video.AudioBufferConverter");
        Constructor<?> selected=converter.getDeclaredConstructor(boolean.class);
        selected.setAccessible(true);
        Object java=selected.newInstance(false), rust=selected.newInstance(true);
        Method convert=converter.getMethod("convert",ShortBuffer.class,int.class,int.class,int.class,int.class);
        Class<?> bridge=loader.loadClass("org.telegram.messenger.video.PcmConversionNative");
        Method capability=bridge.getDeclaredMethod("nativeAvailable"); capability.setAccessible(true);
        assertEquals("actual native PCM symbol availability",present,capability.invoke(null));
        Constructor<?> bridgeCtor=bridge.getDeclaredConstructor(); bridgeCtor.setAccessible(true);
        Object nativeBridge=bridgeCtor.newInstance();
        Method probe=bridge.getDeclaredMethod("tryConvert",ShortBuffer.class,int.class,int.class,int.class,int.class);
        probe.setAccessible(true);
        Random random=new Random(0x5278427L);
        for(int ic:new int[]{1,2,6}) for(int oc:new int[]{1,2})
            for(int[] rates:new int[][]{{48000,48000},{44100,48000},{48000,44100},{48000,47999},{8000,96000},{96000,8000}})
            for(int frames:new int[]{1,17,1024,4096}) for(boolean swap:new boolean[]{false,true}) {
                short[] pcm=new short[frames*ic];
                for(int i=0;i<pcm.length;i++) pcm[i]=i%5==0?Short.MAX_VALUE:(short)random.nextInt();
                ShortBuffer a=input(pcm,swap),b=input(pcm,swap),d=input(pcm,swap);
                ShortBuffer direct=(ShortBuffer)probe.invoke(nativeBridge,d,rates[0],ic,rates[1],oc);
                if(present) assertNotNull("present mode must return actual native result",direct); else assertNull(direct);
                ShortBuffer expected=(ShortBuffer)convert.invoke(java,a,rates[0],ic,rates[1],oc);
                ShortBuffer actual=(ShortBuffer)convert.invoke(rust,b,rates[0],ic,rates[1],oc);
                compare(expected,actual);
                if(present) compare(expected,direct);
                assertEquals(a.position(),b.position()); assertEquals(a.limit(),b.limit());
                a.reset();b.reset();assertEquals(a.position(),b.position()); assertEquals(3,b.position());
                for(int i=0;i<pcm.length;i++) assertEquals(pcm[i],b.get(i+3));
            }
        // Non-direct, incomplete PCM frame: explicit legacy fallback remains
        // unmodified, including current truncation and source consumption.
        ShortBuffer partial=ShortBuffer.wrap(new short[]{1,2,3,4,5});
        assertNull(probe.invoke(nativeBridge,partial,48000,2,44100,1));
        assertEquals(0,partial.position());
        compare((ShortBuffer)convert.invoke(java,partial.duplicate(),48000,2,44100,1),
                (ShortBuffer)convert.invoke(rust,partial.duplicate(),48000,2,44100,1));
    }

    private static ShortBuffer input(short[] pcm,boolean swap) {
        ByteOrder nativeOrder=ByteOrder.nativeOrder();
        ByteOrder order=swap?(nativeOrder==ByteOrder.LITTLE_ENDIAN?ByteOrder.BIG_ENDIAN:ByteOrder.LITTLE_ENDIAN):nativeOrder;
        ShortBuffer buffer=ByteBuffer.allocateDirect((pcm.length+8)*2).order(order).asShortBuffer();
        buffer.position(3);buffer.put(pcm);buffer.limit(pcm.length+3);buffer.position(3);buffer.mark();return buffer;
    }

    private static void compare(ShortBuffer expected,ShortBuffer actual) {
        assertNotNull(actual); assertTrue(actual.isDirect()); assertFalse(actual.isReadOnly());
        assertEquals(expected.order(),actual.order()); assertEquals(expected.position(),actual.position());
        assertEquals(expected.limit(),actual.limit()); assertEquals(expected.capacity(),actual.capacity());
        // Also compare the untouched zero-initialized spare tail capacity.
        ShortBuffer a=expected.duplicate(),b=actual.duplicate();a.clear();b.clear();
        for(int i=0;i<a.capacity();i++) assertEquals(a.get(i),b.get(i));
    }
}
