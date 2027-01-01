package org.telegram.ui.Stories.recorder;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.Arrays;
import java.util.Random;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Real packaged JNI acceptance, synthetic samples only; does not start ASR or a codec. */
public class CaptionPcmRustInstrumentedTest {
    @Test public void exactPcmAndPending() throws Exception {
        String mode=InstrumentationRegistry.getArguments().getString("yumiRustCaptionPcm");
        assumeTrue("Select yumiRustCaptionPcm=present or absent", "present".equals(mode)||"absent".equals(mode));
        boolean present="present".equals(mode);
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ClassLoader loader=context.getClassLoader();
        loader.loadClass("org.telegram.messenger.NativeLoader").getMethod("initNativeLibs",Context.class).invoke(null,context);
        Class<?> cls=loader.loadClass("org.telegram.ui.Stories.recorder.CaptionPcmNative");
        Method available=cls.getDeclaredMethod("nativeAvailable");available.setAccessible(true);
        assertEquals(present,available.invoke(null));
        var ctor=cls.getDeclaredConstructor();ctor.setAccessible(true);
        Method convert=cls.getDeclaredMethod("tryConvert",ShortBuffer.class,int.class,int.class,double.class,
                float[].class,int.class,int.class,float[].class,int.class);convert.setAccessible(true);
        Method take=cls.getDeclaredMethod("takePending");take.setAccessible(true);
        Method position=cls.getDeclaredMethod("position");position.setAccessible(true);
        Random rnd=new Random(0x63c334ac);
        for(int rate:new int[]{8000,16000,44100,48000,192000})
            for(int ch:new int[]{1,2,6})for(int frames:new int[]{128,1024,4096})
                for(boolean swap:new boolean[]{false,true})for(double initial:new double[]{0,.375,3.25}) {
                    ByteOrder opposite=ByteOrder.nativeOrder()==ByteOrder.BIG_ENDIAN?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN;
                    ShortBuffer samples=ByteBuffer.allocateDirect(frames*ch*2).order(swap?opposite:ByteOrder.nativeOrder()).asShortBuffer();
                    for(int i=0;i<samples.capacity();i++)samples.put(i,(short)rnd.nextInt());
                    float[] out=new float[47],pending=new float[16384];
                    Arrays.fill(out,Float.intBitsToFloat(0x3f123456));Arrays.fill(pending,Float.intBitsToFloat(0x3f654321));
                    float[] expected=out.clone(),expectedPending=pending.clone();
                    int off=9,room=23,pendingLen=7,n=0;
                    double pos=initial, step=rate/16000.0;
                    while(pos<frames){
                        int i0=(int)pos,i1=Math.min(frames,Math.max(i0+1,(int)(pos+step)));
                        int sum=0;
                        for(int i=i0;i<i1;i++)for(int c=0;c<ch;c++)sum+=samples.get(i*ch+c);
                        float sample=sum/(float)((i1-i0)*ch)/32768f;
                        if(n<room)expected[off+n]=sample;else expectedPending[pendingLen+n-room]=sample;
                        n++;pos+=step;
                    }
                    pos-=frames;
                    Object instance=ctor.newInstance();
                    int actual=(int)convert.invoke(instance,samples,rate,ch,initial,out,off,room,pending,pendingLen);
                    if(present&&frames>=512){
                        assertEquals(n,actual);
                        assertSame(pending,take.invoke(instance));assertNull(take.invoke(instance));
                        assertEquals(Double.doubleToRawLongBits(pos),Double.doubleToRawLongBits((double)position.invoke(instance)));
                        bits(expected,out);bits(expectedPending,pending);
                    }else{
                        assertEquals(-1,actual);assertNull(take.invoke(instance));
                        for(float a:out)assertEquals(0x3f123456,Float.floatToRawIntBits(a));
                        for(float a:pending)assertEquals(0x3f654321,Float.floatToRawIntBits(a));
                    }
                }
    }
    private static void bits(float[] expected,float[] actual){
        assertEquals(expected.length,actual.length);
        for(int i=0;i<actual.length;i++)assertEquals(Float.floatToRawIntBits(expected[i]),Float.floatToRawIntBits(actual[i]));
    }
}
