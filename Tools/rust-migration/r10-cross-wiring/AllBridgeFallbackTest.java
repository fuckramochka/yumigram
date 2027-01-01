import java.lang.reflect.*;
import java.nio.*;
import java.util.*;

/** Exact declarations generated from pinned Java sources. Tests C ABI capability
 * rejection before any writes, not complete Android-owner behavior. */
public class AllBridgeFallbackTest {
    static int checks;
    static void check(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    static ShortBuffer direct(){
        ShortBuffer b=ByteBuffer.allocateDirect(8192).order(ByteOrder.nativeOrder()).asShortBuffer();
        for(int i=0;i<b.capacity();i++)b.put(i,(short)(i*131));return b;
    }
    static Object copy(Object a){
        if(a instanceof int[] x)return x.clone();
        if(a instanceof long[] x)return x.clone();
        if(a instanceof float[] x)return x.clone();
        if(a instanceof double[] x)return x.clone();
        if(a instanceof byte[] x)return x.clone();
        if(a instanceof char[] x)return x.clone();
        if(a instanceof boolean[] x)return x.clone();
        if(a instanceof ShortBuffer x){short[] s=new short[x.capacity()];for(int i=0;i<s.length;i++)s[i]=x.get(i);return s;}
        return a;
    }
    static boolean same(Object a,Object copy){
        if(a instanceof ShortBuffer x){short[] s=(short[])copy;for(int i=0;i<s.length;i++)if(s[i]!=x.get(i))return false;return true;}
        return Objects.deepEquals(a,copy);
    }
    static void call(String name,String method,Object expect,Object...args)throws Exception{
        Class<?> cls=Class.forName(name);
        Method found=null;
        for(Method m:cls.getDeclaredMethods())if(m.getName().equals(method))found=m;
        check(found!=null);found.setAccessible(true);
        Object[] saved=new Object[args.length];
        for(int i=0;i<args.length;i++)saved[i]=copy(args[i]);
        check(Objects.equals(found.invoke(null,args),expect));
        for(int i=0;i<args.length;i++)check(same(args[i],saved[i]));
    }
    static int[] ints(int n){int[] a=new int[n];Arrays.fill(a,73);return a;}
    static float[] floats(int n){float[] a=new float[n];Arrays.fill(a,73.125f);return a;}
    static final String M="org.telegram.messenger.",U="org.telegram.ui.";
    public static void main(String[] args)throws Exception{
        System.load(args[0]);
        call(U+"music.LrcParser","nativeParseLrc",null,new byte[]{91,48,93});
        call(U+"music.MusicLibraryFilter","projectNative",null,new char[]{'x'},new int[]{0,1},new int[]{0},new boolean[]{false},new char[]{'x'},0,-1);
        call(U+"music.ArtworkBlur","nativeBlur",false,ints(4096),64,64,6);
        call(M+"EmojiRustBridge","parseNative",null,"synthetic",new char[]{'x'},true,9);
        call(M+"video.PcmConversionNative","nativeAvailable",false);
        call(M+"video.PcmConversionNative","nativeConvert",-1,direct(),0,4096,false,48000,2,direct(),4096,16000,1);
        call(U+"Components.yumior.YumiorOrbitPhysics","batchNative",false,floats(48),floats(48),floats(48),floats(11),floats(98),1);
        call(M+"TextStyleRustBridge","projectNative",null,new int[]{0,10,1,-1});
        call("org.telegram.utils.roundvideo.RoundVideoInsetKernel","nativeProject",false,floats(1024),floats(1024),floats(1536),1f,1f,1f,floats(1024));
        call(M+"yumigram.media.StaticSvgPathNative","nativeRead",null,"M 0 0 L 1 1");
        call(M+"DialogSortRustBridge","projectNative",null,new long[]{1,2,3,4},false);
        call(M+"audioinfo.mp3.Id3Unsynchronization","nativeCompact",-1,new byte[]{-1,0,1,-1,0});
        call(U+"Components.Paint.Views.StickerMaskBoundary","nativeScan",false,ints(4),2,2,ints(8));
        call(U+"VoiceLive.VoiceDustTripletSort","nativeSort",false,floats(12),4);
        if(args.length>1&&args[1].equals("caption")){
            call(U+"Stories.recorder.CaptionPcmNative","nativeAvailable",false);
            call(U+"Stories.recorder.CaptionPcmNative","nativeConvert",-1,direct(),4096,false,48000,2,0d,floats(2048),0,2048,floats(2048),0,new double[]{3.25},2048);
        }
        System.out.println("PASS actual linked JNI capability fallback "+checks+" checks; all mutable arguments unchanged");
    }
}
