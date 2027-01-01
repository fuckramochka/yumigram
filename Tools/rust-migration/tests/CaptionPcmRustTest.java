package org.telegram.ui.Stories.recorder;
import java.nio.*;
import java.util.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

public final class CaptionPcmRustTest {
    private static final Random RNG=new Random(0xf07a31b9L);
    private static long cases,attempted,samples,checks,seqReads;private static volatile int sink;
    private static final ThreadMXBean BEAN=(ThreadMXBean)ManagementFactory.getThreadMXBean();
    private static final long TID=Thread.currentThread().getId();
    private static boolean PRESENT,NO_JNI,REJECT;
    private static final java.lang.reflect.Method AVAILABLE=method("nativeAvailable");
    private static final java.lang.reflect.Method CONVERT=method("nativeConvert",ShortBuffer.class,int.class,boolean.class,int.class,int.class,double.class,float[].class,int.class,int.class,float[].class,int.class,double[].class,int.class);
    static java.lang.reflect.Method method(String name,Class<?>...types){try{var m=CaptionPcmNative.class.getDeclaredMethod(name,types);m.setAccessible(true);return m;}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    static boolean nativeAvailable(){try{return (boolean)AVAILABLE.invoke(null);}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    static int nativeCall(ShortBuffer input,int inputLen,boolean swap,int rate,int ch,double pos,float[] out,int off,int room,float[] pending,int pendingOff,double[] resultPos,int budget){
        try{return (int)CONVERT.invoke(null,input,inputLen,swap,rate,ch,pos,out,off,room,pending,pendingOff,resultPos,budget);}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    static class Candidate extends CaptionPcmOwnerCandidate { Candidate(){super(true);} }
    static void check(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
    static ShortBuffer buffer(int frames,int ch,int extra,boolean swap,boolean direct,boolean slice){
        int n=frames*ch+extra;
        ByteOrder order=swap?(ByteOrder.nativeOrder()==ByteOrder.BIG_ENDIAN?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN):ByteOrder.nativeOrder();
        ByteBuffer b=direct?ByteBuffer.allocateDirect((n+(slice?4:0))*2):ByteBuffer.allocate((n+(slice?4:0))*2);
        if(slice)b.position(4*2);
        ShortBuffer s=b.slice().order(order).asShortBuffer();
        for(int i=0;i<n;i++)s.put(i%7==0?Short.MIN_VALUE:i%11==0?Short.MAX_VALUE:(short)RNG.nextInt());
        s.flip();return s;
    }
    static boolean equal(float a,float b){return Float.floatToRawIntBits(a)==Float.floatToRawIntBits(b);}
    static void compareArrays(float[] a,float[] b,int len,String label){checks++;for(int i=0;i<len;i++){samples++;if(!equal(a[i],b[i]))throw new AssertionError(label+" at "+i+": "+a[i]+" != "+b[i]);}}
    static void compareState(CaptionPcmOwnerOracle a,Candidate b,String key){
        check(Double.doubleToRawLongBits(a.pos)==Double.doubleToRawLongBits(b.pos),"residual phase "+key+" "+a.pos+" "+b.pos);
        check(a.pendingLen==b.pendingLen&&a.pendingPos==b.pendingPos,"pending state "+key);
        compareArrays(a.pending,b.pending,a.pendingLen,"pending "+key);
    }
    static void one(int frames,int rate,int ch,int room,double pos,boolean swap,boolean direct,boolean slice,int pendingCapacity){
        cases++;ShortBuffer input=buffer(frames,ch,RNG.nextInt(ch),swap,direct,slice);
        CaptionPcmOwnerOracle a=new CaptionPcmOwnerOracle();Candidate b=new Candidate();a.pos=b.pos=pos;
        a.pending=new float[pendingCapacity];b.pending=new float[pendingCapacity];int prefix=RNG.nextInt(5),count=RNG.nextInt(5);
        float[] x=new float[prefix+count+room+7],y=x.clone();Arrays.fill(x,-123.5f);Arrays.fill(y,-123.5f);
        String key=frames+" / "+rate+" / "+ch+" room="+room+" pos="+pos+" swap="+swap;
        int n1=a.append(input.duplicate(),rate,ch,x,prefix,count+room,count),n2=b.append(input.duplicate(),rate,ch,y,prefix,count+room,count);
        if(b.nativeUsed)attempted++;if(!PRESENT)check(!b.nativeUsed,"unavailable candidate published");
        check(n1==n2,"written count "+key);compareArrays(x,y,x.length,"output "+key);compareState(a,b,key);
    }
    static void sequence(){
        int[] rates={8000,11025,16000,22050,44100,48000,96000,384000};
        CaptionPcmOwnerOracle a=new CaptionPcmOwnerOracle();Candidate b=new Candidate();
        for(int i=0;i<1000;i++){
            int len=1+RNG.nextInt(4096);float[] x=new float[len+6],y=x.clone();Arrays.fill(x,-23);Arrays.fill(y,-23);
            int n1=a.drain(x,3,len),n2=b.drain(y,3,len);check(n1==n2,"drained count");
            int blocks=RNG.nextInt(5);
            for(int j=0;j<blocks&&n1<len;j++){
                int rate=rates[RNG.nextInt(rates.length)],ch=1+RNG.nextInt(8),frames=1+RNG.nextInt(4096);
                ShortBuffer input=buffer(frames,ch,RNG.nextInt(ch),RNG.nextBoolean(),true,RNG.nextBoolean());
                n1=a.append(input.duplicate(),rate,ch,x,3,len,n1);n2=b.append(input.duplicate(),rate,ch,y,3,len,n2);
                if(b.nativeUsed)attempted++;if(!PRESENT)check(!b.nativeUsed,"unavailable candidate published");check(n1==n2,"seq produced");compareState(a,b,"sequential block");
            }
            compareArrays(x,y,x.length,"sequence read");compareState(a,b,"sequence read");seqReads++;
        }
    }
    static void reject(){
        if(NO_JNI)return;
        ShortBuffer in=buffer(1024,2,0,false,true,false);float[] out=new float[1024],pending=new float[1024];double[] pos={-999};Arrays.fill(out,99);Arrays.fill(pending,88);
        check(nativeCall(in,in.remaining(),false,48000,2,0,out,1,2000,pending,0,pos,1024)==-1,"out bound");
        check(nativeCall(in,in.remaining(),false,48000,2,0,out,0,1024,out,0,pos,1024)==-1,"same arrays");
        check(nativeCall(in,in.remaining(),false,48000,2,0,out,0,1024,pending,0,pos,1)==-1,"short output scratch");
        check(nativeCall(in,in.remaining()+1,false,48000,2,0,out,0,1024,pending,0,pos,1024)==-1,"input capacity");
        check(nativeCall(in,in.remaining(),false,48000,2,-1,out,0,1024,pending,0,pos,1024)==-1,"negative phase");
        ShortBuffer unaligned=ByteBuffer.allocateDirect(4097).position(1).slice().order(ByteOrder.nativeOrder()).asShortBuffer();
        check(nativeCall(unaligned,unaligned.remaining(),false,48000,2,0,out,0,1024,pending,0,pos,1024)==-1,"alignment");
        if(REJECT){for(int n:new int[]{1023,1024,1025})check(nativeCall(in,n,false,48000,2,0,out,0,1024,pending,0,pos,1024)==-1,"misbehaving scratch reject");}
        check(pos[0]==-999&&out[0]==99&&pending[0]==88,"reject before publication");for(float v:out)check(v==99,"out changed");for(float v:pending)check(v==88,"pending changed");
    }
    static void correctness(boolean full){int[] rates={8000,11025,16000,22050,24000,32000,44100,48000,96000,192000,384000};int[] sizes={0,1,2,7,31,128,1024,4096,16384};
        for(int rate:rates)for(int ch=1;ch<=8;ch++)for(int n:sizes){one(n,rate,ch,1+RNG.nextInt(Math.max(1,n*2+4)),RNG.nextDouble()*rate/16000.0,(cases&1)==0,true,(cases%3)==0,RNG.nextBoolean()?0:2048);}
        for(int i=0;i<(full?10000:1000);i++){int rate=8000+RNG.nextInt(376001),ch=1+RNG.nextInt(8),frames=RNG.nextInt(2049);one(frames,rate,ch,1+RNG.nextInt(4096),RNG.nextDouble()*rate/16000.0,RNG.nextBoolean(),RNG.nextInt(11)!=0,RNG.nextBoolean(),RNG.nextBoolean()?0:2048);}
        one(1024,44100,2,2048,-0.0,false,true,false,0);one(65536,48000,2,65536,0,false,true,false,0);one(32768,8000,2,65536,0,false,true,false,0);
        sequence();reject();
        if(PRESENT)check(attempted>0,"native route never entered");
        var defaultCandidate=new CaptionPcmOwnerCandidate();float[] out=new float[4096];
        defaultCandidate.append(buffer(1024,2,0,false,true,false),48000,2,out,0,out.length,0);
        check(defaultCandidate.nativeUsed==(PRESENT&&org.telegram.messenger.BuildConfig.YUMI_CORE_QA_EXPERIMENT),"default QA flag");
        System.out.printf("PASS actual source PCM-to-float %d cases %d native blocks %d compared float samples %d sequential reads %d assertions%n",cases,attempted,samples,seqReads,checks);
    }
    static long[] sample(CaptionPcmOwnerOracle s,ShortBuffer input,int rate,int ch,float[] out,int room,double phase){s.pos=phase;s.pendingLen=s.pendingPos=0;long m=BEAN.getThreadAllocatedBytes(TID),t=System.nanoTime();int n=s.append(input,rate,ch,out,0,room,0);long d=System.nanoTime()-t,mem=BEAN.getThreadAllocatedBytes(TID)-m;if(s instanceof Candidate b&&input.remaining()/ch>=512&&!b.nativeUsed)throw new AssertionError("benchmark fallback");sink^=n;return new long[]{d,mem};}
    static long q(long[] a,double p){a=a.clone();Arrays.sort(a);return a[(int)Math.ceil(p*a.length)-1];}
    static void bench(int frames,int rate,int ch,boolean swap,boolean partial,double phase){ShortBuffer input=buffer(frames,ch,0,swap,true,false);CaptionPcmOwnerOracle a=new CaptionPcmOwnerOracle();Candidate b=new Candidate();a.pending=new float[65536];b.pending=new float[65536];int room=partial?Math.max(1,(frames*16000/rate)/2):65536;float[] x=new float[65536],y=x.clone();int warm=200,count=500;long[] t1=new long[count],t2=t1.clone(),m1=t1.clone(),m2=t1.clone();for(int i=-warm;i<count;i++){long[] r,s;if((i&1)==0){r=sample(a,input,rate,ch,x,room,phase);s=sample(b,input,rate,ch,y,room,phase);}else{s=sample(b,input,rate,ch,y,room,phase);r=sample(a,input,rate,ch,x,room,phase);}if(i>=0){t1[i]=r[0];t2[i]=s[0];m1[i]=r[1];m2[i]=s[1];}}System.out.printf(Locale.ROOT,"frames=%d rate=%d ch=%d swap=%s partial=%s phase=%.3f Java %.3f/%.3f us Rust %.3f/%.3f us alloc %d→%dB%n",frames,rate,ch,swap,partial,phase,q(t1,.5)/1e3,q(t1,.95)/1e3,q(t2,.5)/1e3,q(t2,.95)/1e3,q(m1,.5),q(m2,.5));}
    public static void main(String[] args){if(args.length!=3)throw new IllegalArgumentException("native.so present|old-v1|absent|mismatch|reject|no-jni full|quick|bench");PRESENT=args[1].equals("present");NO_JNI=args[1].equals("no-jni");REJECT=args[1].equals("reject");if(!NO_JNI){System.load(args[0]);check(nativeAvailable()==(PRESENT||REJECT),"actual native capability");}if(!args[2].equals("bench"))correctness(args[2].equals("full"));else{check(PRESENT,"benchmark requires native");BEAN.setThreadAllocatedMemoryEnabled(true);for(int n:new int[]{128,512,1024,4096,16384}){bench(n,48000,2,false,false,0);bench(n,44100,1,false,false,.375);bench(n,48000,6,true,true,0);bench(n,16000,1,false,false,0);bench(n,16000,1,false,false,.375);bench(n,8000,2,false,true,.375);}}}
}
