package org.telegram.messenger.audioinfo.mp3;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Actual Android JNI and unchanged ID3 tag/frame owner acceptance; synthetic bytes. */
public class Id3UnsyncRustInstrumentedTest {
    @Test public void directNativeAndActualTagFrameOwners() throws Exception {
        String mode=InstrumentationRegistry.getArguments().getString("yumiRustId3");
        assumeTrue("Select yumiRustId3=present or absent", "present".equals(mode)||"absent".equals(mode));
        boolean present="present".equals(mode);
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ClassLoader loader=context.getClassLoader();
        loader.loadClass("org.telegram.messenger.NativeLoader").getMethod("initNativeLibs",Context.class).invoke(null,context);
        Class<?> helper=loader.loadClass("org.telegram.messenger.audioinfo.mp3.Id3Unsynchronization");
        Method nativeCompact=helper.getDeclaredMethod("nativeCompact",byte[].class);nativeCompact.setAccessible(true);
        Method legacy=helper.getDeclaredMethod("legacy",byte[].class);legacy.setAccessible(true);
        Method selected=helper.getDeclaredMethod("compact",byte[].class,boolean.class);selected.setAccessible(true);
        Class<?> tagHeader=loader.loadClass("org.telegram.messenger.audioinfo.mp3.ID3v2TagHeader");
        Class<?> tagBody=loader.loadClass("org.telegram.messenger.audioinfo.mp3.ID3v2TagBody");
        Class<?> frameHeader=loader.loadClass("org.telegram.messenger.audioinfo.mp3.ID3v2FrameHeader");
        Class<?> frameBody=loader.loadClass("org.telegram.messenger.audioinfo.mp3.ID3v2FrameBody");
        Class<?> dataInput=loader.loadClass("org.telegram.messenger.audioinfo.mp3.ID3v2DataInput");
        Random random=new Random(0x2b842c7f);
        for(int n:new int[]{0,1,7,8,9,4095,4096,4097,65536,262144,1048576}) {
            byte[] encoded=new byte[n];random.nextBytes(encoded);
            for(int i=7;i+1<n;i+=31){encoded[i]=(byte)0xff;encoded[i+1]=0;}
            byte[] expected=encoded.clone(),actual=encoded.clone(),direct=encoded.clone();
            int length=(int)legacy.invoke(null,(Object)expected);
            int result=(int)nativeCompact.invoke(null,(Object)direct);
            if(present){assertEquals(length,result);assertArrayEquals(expected,direct);}
            else {assertEquals(-1,result);assertArrayEquals(encoded,direct);}
            assertEquals(length,selected.invoke(null,actual,true));assertArrayEquals(expected,actual);
            // Version 2/3 tag-level and version 4 frame-level compaction:
            // independently verify actual owner bytes, bounds and trailer.
            for(int version:new int[]{2,3,4}) {
                byte[] body=encoded;
                if(version==4) {
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    out.write(new byte[]{'P','R','I','V'});syncsafe(out,encoded.length);
                    out.write(0);out.write(2);out.write(encoded);body=out.toByteArray();
                }
                ByteArrayOutputStream tag=new ByteArrayOutputStream();
                tag.write(new byte[]{'I','D','3',(byte)version,0,(byte)(version==4?0:0x80)});
                syncsafe(tag,body.length);tag.write(body);tag.write(55);
                ByteArrayInputStream stream=new ByteArrayInputStream(tag.toByteArray());
                Object header=tagHeader.getConstructor(InputStream.class).newInstance(stream);
                Object t=tagHeader.getMethod("tagBody",InputStream.class).invoke(header,stream);
                Object owner=t;Class<?> ownerClass=tagBody;
                if(version==4) {
                    var ctor=frameHeader.getDeclaredConstructor(tagBody);ctor.setAccessible(true);
                    Object fh=ctor.newInstance(t);
                    owner=tagBody.getMethod("frameBody",frameHeader).invoke(t,fh);ownerClass=frameBody;
                }
                assertEquals((long)length,ownerClass.getMethod("getRemainingLength").invoke(owner));
                Object data=ownerClass.getMethod("getData").invoke(owner);
                byte[] read=(byte[])dataInput.getMethod("readFully",int.class).invoke(data,length);
                assertArrayEquals(Arrays.copyOf(expected,length),read);
                assertEquals(0L,ownerClass.getMethod("getRemainingLength").invoke(owner));
                assertEquals(55,stream.read());assertEquals(-1,stream.read());
            }
        }
    }
    private static void syncsafe(ByteArrayOutputStream out,int n){out.write((n>>21)&127);out.write((n>>14)&127);out.write((n>>7)&127);out.write(n&127);}
}
