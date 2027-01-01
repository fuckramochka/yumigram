package org.telegram.messenger.audioinfo.mp3;
import java.io.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;
import java.util.*;
import java.util.zip.DeflaterOutputStream;

public final class Id3UnsyncRustTest {
    private static final Random RNG=new Random(0xe316042b);
    private static long checks, rawCases, bytes, ownerCases;
    private static boolean PRESENT, NO_JNI, REJECT;
    private static final java.lang.reflect.Method NATIVE=method();
    private static java.lang.reflect.Method method(){try{var m=Id3Unsynchronization.class.getDeclaredMethod("nativeCompact",byte[].class);m.setAccessible(true);return m;}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    private static int nativeCompact(byte[] b){try{return (int)NATIVE.invoke(null,(Object)b);}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    private static volatile int sink;
    private static final ThreadMXBean BEAN=(ThreadMXBean)ManagementFactory.getThreadMXBean();
    private static final long TID=Thread.currentThread().getId();
    private static void check(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
    private static void compare(byte[] input) {
        rawCases++;byte[] old=input.clone(),now=input.clone();int a=Id3Unsynchronization.legacy(old);
        if(!NO_JNI){
            int b=nativeCompact(now);
            if(PRESENT){check(a==b,"native length mismatch");check(Arrays.equals(old,now),"native tail/prefix differs");}
            else{check(b==-1||(REJECT&&input.length==0&&b==0),"unavailable/reject returned length");check(Arrays.equals(input,now),"failed native mutated original array");}
        }
        now=input.clone();int c=Id3Unsynchronization.compact(now,true);
        check(a==c,"selected length mismatch");check(Arrays.equals(old,now),"selected tail/prefix differs");bytes+=old.length;
    }
    private static void exhaustive(byte[] arr,int i){if(i==arr.length){compare(arr);return;}for(byte b:new byte[]{0,1,-1}){arr[i]=b;exhaustive(arr,i+1);}}
    private static byte[] data(int n,int mode){byte[] b=new byte[n];RNG.nextBytes(b);if(mode==0){for(int i=0;i<n;i++)if(b[i]==-1)b[i]=1;}else if(mode==1){for(int i=0;i+1<n;i+=257){b[i]=-1;b[i+1]=0;}}else if(mode==2){for(int i=0;i<n;i++)b[i]=(byte)((i&1)==0?255:0);}return b;}
    private static byte[] unsync(byte[] data){ByteArrayOutputStream out=new ByteArrayOutputStream();for(byte b:data){out.write(b);if(b==-1)out.write(0);}return out.toByteArray();}
    private static void syncsafe(ByteArrayOutputStream out,int value){out.write((value>>21)&127);out.write((value>>14)&127);out.write((value>>7)&127);out.write(value&127);}
    private static byte[] tag(int version,int flags,byte[] body,int trailer) throws IOException {ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(new byte[]{'I','D','3',(byte)version,0,(byte)flags});syncsafe(out,body.length);out.write(body);out.write(new byte[trailer]);return out.toByteArray();}
    private static byte[] frame(int flags,byte[] body,int logicalSize) throws IOException {ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(new byte[]{'P','R','I','V'});syncsafe(out,body.length+((flags&1)!=0?4:0)+((flags&4)!=0?1:0));out.write(0);out.write(flags);if((flags&4)!=0)out.write(7);if((flags&1)!=0)syncsafe(out,logicalSize);out.write(body);return out.toByteArray();}
    private record Result(byte[] data,long pos,long remaining,int sourceRemaining,String err){}
    private static Result tagRead(byte[] fixture,boolean fast){ByteArrayInputStream stream=new ByteArrayInputStream(fixture);try{
        if(fast){var h=new ID3v2TagHeader(stream);var t=h.tagBody(stream);byte[] d=t.getData().readFully((int)t.getRemainingLength());return new Result(d,t.getPosition(),t.getRemainingLength(),stream.available(),null);}
        else{var h=new org.telegram.messenger.audioinfo.legacy.mp3.ID3v2TagHeader(stream);var t=h.tagBody(stream);byte[] d=t.getData().readFully((int)t.getRemainingLength());return new Result(d,t.getPosition(),t.getRemainingLength(),stream.available(),null);}
    }catch(Exception ex){return new Result(null,0,0,stream.available(),ex.getClass().getSimpleName()+":"+ex.getMessage());}}
    private static Result frameRead(byte[] fixture,boolean fast){ByteArrayInputStream stream=new ByteArrayInputStream(fixture);try{
        if(fast){var h=new ID3v2TagHeader(stream);var t=h.tagBody(stream);var fh=new ID3v2FrameHeader(t);var f=t.frameBody(fh);byte[] d=f.getData().readFully((int)f.getRemainingLength());return new Result(d,f.getPosition(),t.getRemainingLength(),stream.available(),null);}
        else{var h=new org.telegram.messenger.audioinfo.legacy.mp3.ID3v2TagHeader(stream);var t=h.tagBody(stream);var fh=new org.telegram.messenger.audioinfo.legacy.mp3.ID3v2FrameHeader(t);var f=t.frameBody(fh);byte[] d=f.getData().readFully((int)f.getRemainingLength());return new Result(d,f.getPosition(),t.getRemainingLength(),stream.available(),null);}
    }catch(Exception ex){return new Result(null,0,0,stream.available(),ex.getClass().getSimpleName()+":"+ex.getMessage());}}
    private static void owner(byte[] fixture,boolean frame){ownerCases++;Result a=frame?frameRead(fixture,false):tagRead(fixture,false),b=frame?frameRead(fixture,true):tagRead(fixture,true);check(Arrays.equals(a.data,b.data)&&a.pos==b.pos&&a.remaining==b.remaining&&a.sourceRemaining==b.sourceRemaining&&Objects.equals(a.err,b.err),"owner parity "+a+" "+b);}
    private static void correctness(boolean full) throws Exception {
        for(int n=0;n<=(full?10:6);n++)exhaustive(new byte[n],0);
        for(int x=0;x<256;x+=(full?1:17))for(int y=0;y<256;y+=(full?1:17)){byte[] b=new byte[18];b[7]=(byte)x;b[8]=(byte)y;b[15]=(byte)x;b[16]=(byte)y;compare(b);}
        for(int i=0;i<(full?10000:512);i++)compare(data(RNG.nextInt(4097),i%4));
        for(int n:full?new int[]{4095,4096,4097,65536,262144,1048576,4194304,8388608}:new int[]{4095,4096,4097,65536})for(int mode=0;mode<4;mode++)compare(data(n,mode));
        if(!NO_JNI){byte[] over=data(8*1024*1024+1,1),snapshot=over.clone();check(nativeCompact(over)==-1,"native max cap");check(Arrays.equals(over,snapshot),"cap rejection mutated caller array");check(nativeCompact(null)==-1,"native null cap");}
        try{Id3Unsynchronization.compact(null,true);throw new AssertionError("null accepted");}catch(NullPointerException good){checks++;}
        for(int n:full?new int[]{0,1,7,8,9,31,1024,4095,4096,4097,65536,262144,1048576,4194304}:new int[]{0,1,8,4095,4096,4097,65536})for(int mode=0;mode<4;mode++){
            byte[] raw=data(n,mode), encoded=unsync(raw);
            for(int version:new int[]{2,3}) {owner(tag(version,0x80,encoded,8),false);owner(tag(version,0,raw,8),false);}
            owner(tag(4,0,frame(2,encoded,raw.length),8),true);owner(tag(4,0,frame(0,raw,raw.length),8),true);
        }
        // Compression, encryption rejection and truncated frames use exact
        // original stream/flag policy. No custom codec/decompressor moved.
        for(int n:new int[]{1,31,1024,262144}){
            byte[] d=data(n,3);ByteArrayOutputStream packed=new ByteArrayOutputStream();try(DeflaterOutputStream z=new DeflaterOutputStream(packed)){z.write(d);}byte[] comp=unsync(packed.toByteArray());
            owner(tag(4,0,frame(0x0b,comp,d.length),8),true);owner(tag(4,0,frame(6,unsync(d),d.length),8),true);
            byte[] fullTag=tag(3,0x80,unsync(d),0);owner(Arrays.copyOf(fullTag,fullTag.length-1),false);
            byte[] ff=tag(4,0,frame(2,unsync(d),d.length),0);owner(Arrays.copyOf(ff,ff.length-1),true);
        }
        System.out.printf("PASS ID3 raw %d cases %d exact prefix/tail bytes, %d real tag/frame owner cases, %d assertions%n",rawCases,bytes,ownerCases,checks);
    }
    private static long[] sampleRaw(byte[] payload,boolean fast){byte[] data=payload.clone();long m=BEAN.getThreadAllocatedBytes(TID),t=System.nanoTime();int n=Id3Unsynchronization.compact(data,fast);long elapsed=System.nanoTime()-t,allocated=BEAN.getThreadAllocatedBytes(TID)-m;if(n<0)throw new AssertionError("bench fallback");sink^=n;return new long[]{elapsed,allocated};}
    private static long[] sampleOwner(byte[] payload,boolean fast,boolean frame){long m=BEAN.getThreadAllocatedBytes(TID),t=System.nanoTime();Result r=frame?frameRead(payload,fast):tagRead(payload,fast);long elapsed=System.nanoTime()-t,allocated=BEAN.getThreadAllocatedBytes(TID)-m;if(r.err!=null)throw new AssertionError(r.err);sink^=r.data.length;return new long[]{elapsed,allocated};}
    private static long q(long[] a,double p){a=a.clone();Arrays.sort(a);return a[(int)Math.ceil(p*a.length)-1];}
    private static void bench(String label,byte[] payload,int kind,int warm,int count){long[] a=new long[count],b=a.clone(),ma=a.clone(),mb=a.clone();for(int i=-warm;i<count;i++){long[] x,y;if((i&1)==0){x=kind==0?sampleRaw(payload,false):sampleOwner(payload,false,kind==2);y=kind==0?sampleRaw(payload,true):sampleOwner(payload,true,kind==2);}else{y=kind==0?sampleRaw(payload,true):sampleOwner(payload,true,kind==2);x=kind==0?sampleRaw(payload,false):sampleOwner(payload,false,kind==2);}if(i>=0){a[i]=x[0];ma[i]=x[1];b[i]=y[0];mb[i]=y[1];}}System.out.printf(Locale.ROOT,"%s Java %.2f/%.2f us Rust %.2f/%.2f us alloc %d→%d B%n",label,q(a,.5)/1e3,q(a,.95)/1e3,q(b,.5)/1e3,q(b,.95)/1e3,q(ma,.5),q(mb,.5));}
    public static void main(String[] args) throws Exception{if(args.length!=3)throw new IllegalArgumentException("native.so present|old-v1|absent|mismatch|reject|no-jni full|quick|bench");PRESENT=args[1].equals("present");NO_JNI=args[1].equals("no-jni");REJECT=args[1].equals("reject");if(!NO_JNI){System.load(args[0]);byte[] probe={-1,0,2};int n=nativeCompact(probe);check((n==2)==PRESENT,"actual native capability");if(!PRESENT)check(Arrays.equals(probe,new byte[]{-1,0,2}),"probe fallback mutation");}if(!args[2].equals("bench"))correctness(args[2].equals("full"));else{check(PRESENT,"bench requires native");BEAN.setThreadAllocatedMemoryEnabled(true);for(int n:new int[]{256,4096,65536,262144,1048576,4194304}){for(int mode:new int[]{0,1,2,3})bench("raw "+n+" mode="+mode,data(n,mode),0,n>=1048576?30:100,n>=1048576?60:200);if(n>=4096){byte[] enc=unsync(data(n,3));bench("tag "+n,tag(3,0x80,enc,8),1,n>=1048576?20:100,n>=1048576?50:200);bench("frame "+n,tag(4,0,frame(2,enc,n),8),2,n>=1048576?20:100,n>=1048576?50:200);}}}}
}
