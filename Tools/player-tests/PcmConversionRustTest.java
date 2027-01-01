package org.telegram.messenger.video;
import java.nio.*;
import java.util.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

public final class PcmConversionRustTest {
    private static final AudioBufferConverterLegacy LEGACY = new AudioBufferConverterLegacy();
    private static final AudioBufferConverter JAVA = new AudioBufferConverter(false);
    private static final AudioBufferConverter RUST = new AudioBufferConverter(true);
    private static final PcmConversionNative PROBE = new PcmConversionNative();
    private static boolean PRESENT, NO_JNI;
    private static final java.lang.reflect.Method NATIVE_AVAILABLE = reflect("nativeAvailable");
    private static final java.lang.reflect.Method NATIVE_CONVERT = reflect("nativeConvert", ShortBuffer.class, int.class,
        int.class, boolean.class, int.class, int.class, ShortBuffer.class, int.class, int.class, int.class);
    private static java.lang.reflect.Method reflect(String name, Class<?>... types) {
        try { var m = PcmConversionNative.class.getDeclaredMethod(name, types); m.setAccessible(true); return m; }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static int nativeCall(ShortBuffer input, int pos, int len, boolean swap, int ir, int ic,
            ShortBuffer output, int cap, int or, int oc) {
        try { return (int) NATIVE_CONVERT.invoke(null,input,pos,len,swap,ir,ic,output,cap,or,oc); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static boolean nativeAvailable() {
        try { return (boolean) NATIVE_AVAILABLE.invoke(null); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static final Random RNG = new Random(0x28479651);
    private static long assertions, samples;
    private static volatile int sink;
    private static final ThreadMXBean THREAD = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final long THREAD_ID = Thread.currentThread().getId();
    private static void check(boolean ok, String msg) { assertions++; if (!ok) throw new AssertionError(msg); }
    private static ByteOrder order(boolean swap) { return swap ? (ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN) : ByteOrder.nativeOrder(); }
    private static short[] values(int n) { short[] v = new short[n]; short[] edge={Short.MIN_VALUE,Short.MIN_VALUE+1,-1,0,1,Short.MAX_VALUE-1,Short.MAX_VALUE}; for(int i=0;i<n;i++) v[i]=i%5==0?edge[(i/5)%edge.length]:(short)RNG.nextInt(); return v; }
    private static ShortBuffer direct(short[] v, boolean swap, int prefix, int tail, boolean readOnly, boolean slice) {
        ShortBuffer s = ByteBuffer.allocateDirect((v.length+prefix+tail+4)*2).order(order(swap)).asShortBuffer();
        if (slice) { s.position(3); s = s.slice(); }
        s.position(prefix); s.put(v); s.limit(prefix+v.length); s.position(prefix); s.mark();
        if(readOnly) { s=s.asReadOnlyBuffer(); s.mark(); }
        return s;
    }
    private static void compare(int frames,int ic,int oc,int ir,int or,boolean swap,boolean slice,boolean readOnly) {
        short[] v=values(frames*ic); int prefix=RNG.nextInt(8), tail=RNG.nextInt(8);
        ShortBuffer a=direct(v,swap,prefix,tail,readOnly,slice), b=direct(v,swap,prefix,tail,readOnly,slice);
        // Direct helper probe rules out a silent fallback; actual public convert
        // entry is separately compared against the exact renamed R2 oracle.
        ShortBuffer probe=PROBE.tryConvert(direct(v,swap,prefix,tail,readOnly,slice),ir,ic,or,oc);
        check((probe!=null)==PRESENT,"direct capability differed");
        ShortBuffer x=LEGACY.convert(a,ir,ic,or,oc), y=RUST.convert(b,ir,ic,or,oc);
        String key="frames="+frames+" channels "+ic+"->"+oc+" rates "+ir+"->"+or+" swap="+swap;
        check(y!=null,"missing conversion "+key);
        if(PRESENT) check(x.equals(probe) && x.capacity()==probe.capacity(),"direct native result "+key);
        check(a.position()==b.position() && a.limit()==b.limit() && a.capacity()==b.capacity(),"source position/limit "+key);
        a.reset(); b.reset(); check(a.position()==b.position() && a.position()==prefix,"mark "+key);
        check(x.position()==y.position()&&x.limit()==y.limit()&&x.capacity()==y.capacity(),"output layout "+key+" expected "+x+" actual "+y);
        check(y.isDirect() && y.order()==x.order() && !y.isReadOnly(),"output buffer contract "+key);
        int actual=x.remaining();
        ShortBuffer xx=x.duplicate(), yy=y.duplicate(); xx.clear(); yy.clear();
        for(int i=0;i<xx.capacity();i++){
            samples++; assertions++;
            if(xx.get(i)!=yy.get(i)) throw new AssertionError("PCM at "+i+" / written "+actual+" "+key);
        }
        for(int i=0;i<v.length;i++) {
            assertions++;
            if(a.get(prefix+i)!=b.get(prefix+i) || b.get(prefix+i)!=v[i]) throw new AssertionError("input changed "+key);
        }
    }
    private static void reject() {
        ShortBuffer heap=ShortBuffer.wrap(new short[32]);
        check(PROBE.tryConvert(heap,48000,2,44100,2)==null && heap.position()==0,"heap fallback");
        ShortBuffer odd=direct(values(31),false,0,0,false,false);
        check(PROBE.tryConvert(odd,48000,2,44100,2)==null && odd.position()==0,"partial frame fallback");
        ShortBuffer huge=direct(values(1<<20),false,0,0,false,false);
        check(PROBE.tryConvert(huge,1,1,384000,2)==null && huge.position()==0,"output cap fallback");
        ShortBuffer unaligned=ByteBuffer.allocateDirect(65).position(1).slice().order(ByteOrder.nativeOrder()).asShortBuffer();
        check(PROBE.tryConvert(unaligned,48000,2,44100,2)==null && unaligned.position()==0,"unaligned fallback");
        if(NO_JNI) return;
        ShortBuffer source=direct(values(32),false,0,0,false,false), out=direct(values(42),false,0,0,false,false);
        check(nativeCall(source,99,32,false,48000,2,out,42,48000,2)==-1,"JNI input bound");
        check(nativeCall(source,0,32,false,48000,2,out,43,48000,2)==-1,"JNI output bound");
        check(nativeCall(source,0,32,false,48000,2,source,32,48000,2)==-1,"wrong capacity fallback");
        // Same backing allocation, valid capacities and positions still overlap.
        ShortBuffer alias=ByteBuffer.allocateDirect(42*2).order(ByteOrder.nativeOrder()).asShortBuffer();
        check(nativeCall(alias,0,32,false,48000,2,alias,42,48000,2)==-1,"overlapping buffers reject");
        ShortBuffer readOnly=ByteBuffer.allocateDirect(42*2).order(ByteOrder.nativeOrder()).asShortBuffer().asReadOnlyBuffer();
        check(nativeCall(source,0,32,false,48000,2,readOnly,42,48000,2)==-1,"read-only output rejected");
    }
    private static long quantile(long[] a,double q){a=a.clone();Arrays.sort(a);return a[(int)Math.ceil(a.length*q)-1];}
    private static long[] sample(ShortBuffer input,int ir,int ic,int or,int oc,boolean candidate){
        input.position(0);
        long alloc=THREAD.getThreadAllocatedBytes(THREAD_ID), t=System.nanoTime();
        ShortBuffer result=(candidate?RUST:JAVA).convert(input,ir,ic,or,oc);
        long elapsed=System.nanoTime()-t, bytes=THREAD.getThreadAllocatedBytes(THREAD_ID)-alloc;
        if(result==null || input.hasRemaining())throw new AssertionError("not native or input not consumed");
        sink^=result.remaining()==0?0:result.get(result.limit()-1);return new long[]{elapsed,bytes};
    }
    private static void bench(int frames,int ic,int oc,int ir,int or,boolean swap,int warm,int pairs){
        short[] v=values(frames*ic);ShortBuffer a=direct(v,swap,0,0,false,false), b=direct(v,swap,0,0,false,false);
        for(int i=0;i<warm;i++){if(i%2==0){sample(a,ir,ic,or,oc,false);sample(b,ir,ic,or,oc,true);}else{sample(b,ir,ic,or,oc,true);sample(a,ir,ic,or,oc,false);}}
        long[] t1=new long[pairs],t2=new long[pairs], m1=new long[pairs],m2=new long[pairs];
        for(int i=0;i<pairs;i++){long[] x,y;if(i%2==0){x=sample(a,ir,ic,or,oc,false);y=sample(b,ir,ic,or,oc,true);}else{y=sample(b,ir,ic,or,oc,true);x=sample(a,ir,ic,or,oc,false);}t1[i]=x[0];m1[i]=x[1];t2[i]=y[0];m2[i]=y[1];}
        System.out.printf(Locale.ROOT,"frames=%d ch=%d:%d rate=%d:%d swap=%s legacy %.3f/%.3f us native %.3f/%.3f us Java thread bytes %d→%d direct buffer intermediate bytes saved=%d%n",frames,ic,oc,ir,or,swap,quantile(t1,.5)/1e3,quantile(t1,.95)/1e3,quantile(t2,.5)/1e3,quantile(t2,.95)/1e3,quantile(m1,.5),quantile(m2,.5),frames*oc*2);
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=3)throw new IllegalArgumentException("native.so present|old-v1|absent|mismatch default-on|default-off or benchmark");
        PRESENT=args[1].equals("present"); NO_JNI=args[1].equals("no-jni");
        if (!NO_JNI) {
            System.load(args[0]);
            check(nativeAvailable()==PRESENT,"native optional capability");
        }
        if (!args[2].equals("benchmark")) {
            // Check actual default constructor is bound to the exact QA compile flag.
            var field=AudioBufferConverter.class.getDeclaredField("mNativeConverter");field.setAccessible(true);
            AudioBufferConverter defaultConverter=new AudioBufferConverter();
            check((field.get(defaultConverter)!=null)==args[2].equals("default-on"),"default flag");
            short[] startup=values(128);
            check(LEGACY.convert(direct(startup,false,0,0,false,false),48000,2,44100,2).equals(
                    defaultConverter.convert(direct(startup,false,0,0,false,false),48000,2,44100,2)),"actual default entry");
            int[] channels={1,2,6}, rates={8000,16000,22050,44100,48000,96000}, sizes={1,2,7,31,128,1024,4096}; int cases=0;
            for(int ic:channels)for(int oc:new int[]{1,2})for(int ir:rates)for(int or:rates)for(int n:sizes){compare(n,ic,oc,ir,or,(cases&1)==0,(cases%3)==0,(cases%5)==0);cases++;}
            for(int i=0;i<1200;i++){int ir=1000+RNG.nextInt(95000),or=1000+RNG.nextInt(95000),n=1+RNG.nextInt(200);compare(n,channels[RNG.nextInt(3)],1+RNG.nextInt(2),ir,or,RNG.nextBoolean(),RNG.nextBoolean(),RNG.nextBoolean());cases++;}
            // Near-equal rate ratios at large frame counts exercise rounded
            // float tie behavior, complete input limits and output capacity.
            compare(65537,2,2,48000,47999,true,false,false);cases++;
            compare(65537,1,2,48000,48001,false,true,true);cases++;
            compare(131071,6,2,48000,44100,true,true,true);cases++;
            compare(262144,2,2,384000,383999,false,false,false);cases++;
            compare(524288,2,1,383999,384000,true,true,false);cases++;
            reject();
            // Ineligible heap or odd frame input still uses exact legacy behavior.
            for (int n : new int[]{0,1,2,31,32}) {
                short[] data=values(n);
                for(int[] format:new int[][]{{2,2},{2,1},{1,2},{6,2}}) {
                    ShortBuffer aa=ShortBuffer.wrap(data.clone()), bb=ShortBuffer.wrap(data.clone());
                    ShortBuffer x=LEGACY.convert(aa,48000,format[0],44100,format[1]);
                    ShortBuffer y=RUST.convert(bb,48000,format[0],44100,format[1]);
                    check(x.equals(y) && x.capacity()==y.capacity() && aa.position()==bb.position(),"ineligible fallback exact");
                }
            }
            System.out.printf("PASS actual production Java/JNI/Rust PCM mode=%s %d cases %d exact shorts %d assertions%n",args[1],cases,samples,assertions);
        }else{
            check(PRESENT,"benchmark needs actual native");
            THREAD.setThreadAllocatedMemoryEnabled(true);
            for(int n:new int[]{1,32,128,1024,4096,16384}) {
                bench(n,2,2,48000,48000,false,150,300);
                bench(n,2,2,48000,44100,false,150,300);
                bench(n,1,2,44100,48000,false,150,300);
                bench(n,6,1,48000,44100,true,150,300);
            }
            System.out.println("Host timings, not phone measurements; thread bytes exclude native direct storage.");
        }
    }
}
