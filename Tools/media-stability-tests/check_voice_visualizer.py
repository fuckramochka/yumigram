#!/usr/bin/env python3
"""Compile and exercise exact VideoPlayer PCM sink and playback lifecycle methods."""
from pathlib import Path
import subprocess, tempfile, os, re, sys
root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source_path = Path('TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java')
fft_source = root / 'TMessagesProj/src/main/java/org/telegram/messenger/FourierTransform.java'
baseline = (Path(sys.argv[2]) / source_path).read_text() if len(sys.argv)>2 else None
candidate = (root / source_path).read_text()
java_home = os.environ.get('JAVA_HOME')
javac = str(Path(java_home)/'bin/javac') if java_home else 'javac'
java = str(Path(java_home)/'bin/java') if java_home else 'java'

def block(src, sig):
    at = src.index(sig); start = src.index('{', at); pos = start+1; depth = 1
    while depth:
        depth += (src[pos] == '{') - (src[pos] == '}'); pos += 1
    return src[at:pos]
header = r'''
import java.nio.*;
import java.util.*;
import org.telegram.messenger.FourierTransform;
public class Harness {
 static final boolean BASELINE = /*BASELINE*/;
 static int checks = 0;
 static void check(boolean ok, String name) { checks++; if (!ok) throw new AssertionError(name); }
 static class C { static final int ENCODING_PCM_16BIT=2; }
 static class AudioProcessor { public static final ByteBuffer EMPTY_BUFFER=ByteBuffer.allocate(0); }
 static class TeeAudioProcessor { interface AudioBufferSink { void flush(int s,int c,int e);void handleBuffer(ByteBuffer b); } }
 static class Looper { static final Looper MAIN=new Looper();static boolean main; static Looper getMainLooper(){return MAIN;} static Looper myLooper(){return main?MAIN:null;} }
 static class Handler {
   static class Item { final Runnable r;final long delay;Item(Runnable r,long d){this.r=r;delay=d;} }
   ArrayList<Item> queue=new ArrayList<>();
   void postDelayed(Runnable r,long d){queue.add(new Item(r,d));}
   void post(Runnable r){postDelayed(r,0);}
   void removeCallbacksAndMessages(Object token){queue.clear();}
   void drain(){boolean prev=Looper.main;Looper.main=true; while(!queue.isEmpty()) {queue.sort(Comparator.comparingLong(x->x.delay));queue.remove(0).r.run();} Looper.main=prev;}
 }
 static class NotificationCenter {
  static final int playerDidStartPlaying=1;
  static NotificationCenter getGlobalInstance(){return new NotificationCenter();}
  void removeObserver(Object o,int i){}
 }
 static class PlayerStub {void setPlayWhenReady(boolean b){} void release(){}}
 static class Probe implements AudioVisualizerDelegate {
   boolean needs=true; int active=0, idle=0, offMain=0; float[] last;
   public boolean needUpdate(){ return needs; }
   public void onVisualizerUpdate(boolean playing, boolean animate,float[] values){
     if(!Looper.main)offMain++;
     if(playing){active++;last=values;} else idle++;
   }
 }
 static HashSet<Integer> activePlayers=new HashSet<>();
 int playerId; boolean shouldPauseOther=false; static int playerCounter=1;
 PlayerStub player=new PlayerStub(), audioPlayer=null;
 Handler audioUpdateHandler=new Handler();
 private boolean mixedPlayWhenReady=true;
 private AudioVisualizerDelegate audioVisualizerDelegate;
'''
tests = r'''
 static ByteBuffer pcm(int bytes, short value, int offset) {
   ByteBuffer b=offset==0?ByteBuffer.allocateDirect(bytes):ByteBuffer.allocate(bytes+offset);
   b.order(ByteOrder.nativeOrder()).position(offset);
   while(b.remaining()>1)b.putShort(value);
   if(b.hasRemaining()) b.put((byte)9);
   b.flip();b.position(offset);return b.asReadOnlyBuffer();
 }
 static Harness fresh(Probe p){Harness h=new Harness();h.setAudioVisualizerDelegate(p);return h;}
 static void runBaseline() {
   Probe p=new Probe();Harness h=fresh(p);VisualizerBufferSink sink=h.new VisualizerBufferSink();sink.flush(48000,1,2);
   sink.handleBuffer(pcm(512,(short)1,0));
   boolean thrown=false;try {sink.handleBuffer(pcm(8192,(short)2,0));}catch(BufferOverflowException e){thrown=true;}
   check(thrown,"baseline renderer BufferOverflow");
   h=fresh(p);sink=h.new VisualizerBufferSink();sink.flush(48000,1,2);
   sink.handleBuffer(pcm(1024,(short)8192,0));
   check(h.audioUpdateHandler.queue.size()==1,"baseline reads fft before 2048 bytes");
   h=fresh(p);sink=h.new VisualizerBufferSink();sink.flush(48000,1,2);
   sink.handleBuffer(pcm(8194,(short)1,0));
   check(p.offMain==1,"baseline oversized renderer invokes UI off main");
   h=fresh(p);sink=h.new VisualizerBufferSink();sink.flush(48000,1,2);
   sink.handleBuffer(pcm(2048,(short)100,0)); h.releasePlayer(true); h.audioUpdateHandler.drain();
   check(p.active==1,"baseline release leaves queued callback alive");
   System.out.println("T25 baseline: "+checks+" reproduced failures");
 }
 static void runCandidate() {
   Probe p=new Probe();Harness h=fresh(p);VisualizerBufferSink s=h.new VisualizerBufferSink();s.flush(48000,1,2);
   ByteBuffer b=pcm(512,(short)0x1234,31);int pos=b.position(),lim=b.limit();s.handleBuffer(b);
   check(b.position()==pos&&b.limit()==lim,"read-only offset input untouched");
   check(h.audioUpdateHandler.queue.isEmpty(),"512 bytes alone insufficient");
   b=pcm(8192,(short)0x1234,0);pos=b.position();s.handleBuffer(b);
   check(b.position()==pos,"8192-byte input untouched");
   check(h.audioUpdateHandler.queue.size()==1,"single bounded complete FFT window");
   for(float v:s.real) check(v==(short)0x1234/32768f,"all 1024 samples native endian and fully written");
   h.audioUpdateHandler.drain();check(p.active==1&&p.last.length==9&&p.offMain==0,"visualizer update remains nine values, main thread");
   for(float v:p.last)check(Float.isFinite(v)&&v>=0&&v<=1,"finite normalized amplitudes");
   h=fresh(p=new Probe());s=h.new VisualizerBufferSink();s.flush(48000,1,2);
   s.handleBuffer(pcm(1024,(short)300,0));check(h.audioUpdateHandler.queue.isEmpty(),"1024 bytes is only half a window");
   s.handleBuffer(pcm(1024,(short)100,0));check(h.audioUpdateHandler.queue.size()==1,"full split window ready");
   for(int i=0;i<1024;i++)check(s.real[i]==(i<512?300:100)/32768f,"split buffers produce actual contiguous PCM");
   h.audioUpdateHandler.drain();
   s.lastUpdateTime=0;
   s.handleBuffer(pcm(1000,(short)700,0));s.flush(44100,1,2);
   s.handleBuffer(pcm(1048,(short)900,0));check(h.audioUpdateHandler.queue.isEmpty(),"flush retires partial window");
   s.handleBuffer(pcm(1000,(short)900,0));check(h.audioUpdateHandler.queue.size()==1,"post-flush full window");
   for(float v:s.real)check(v==900/32768f,"flush cannot leak previous samples");
   s.flush(48000,1,4);h.audioUpdateHandler.drain();check(p.active==1,"flush retires pending frame");
   for(int i=0;i<20;i++)s.handleBuffer(pcm(9000,(short)100,0));
   check(h.audioUpdateHandler.queue.size()==1,"unsupported format posts bounded single idle");
   h.audioUpdateHandler.drain();check(p.idle==1&&p.offMain==0,"unsupported PCM is visual-only idle on main");
   h=fresh(p=new Probe());s=h.new VisualizerBufferSink();s.flush(48000,2,2);
   s.handleBuffer(AudioProcessor.EMPTY_BUFFER);s.handleBuffer(pcm(2048,(short)500,0));h.audioUpdateHandler.drain();
   check(p.idle==0&&p.active==1,"empty-buffer callback cannot retire newer frame");
   s.lastUpdateTime=0;s.handleBuffer(pcm(2048,(short)50,0));h.pause();h.audioUpdateHandler.drain();
   check(p.active==1&&p.idle==1&&p.offMain==0,"pause retires pending frame and clears waveform on main");
   h=fresh(p=new Probe());s=h.new VisualizerBufferSink();s.flush(48000,2,2);s.handleBuffer(pcm(2048,(short)500,0));
   Probe next=new Probe();h.setAudioVisualizerDelegate(next); h.audioUpdateHandler.drain();
   check(p.active==0&&next.active==0,"old callback never reaches replaced delegate");
   s.lastUpdateTime=0;s.handleBuffer(pcm(2048,(short)500,0));h.releasePlayer(true);h.audioUpdateHandler.drain();
   check(next.active==0,"release retires pending callback");
   s.handleBuffer(pcm(2048,(short)500,0));h.audioUpdateHandler.drain();
   check(next.active==0&&h.audioUpdateHandler.queue.isEmpty(),"post-release renderer cannot queue updates");
   h=fresh(p=new Probe());s=h.new VisualizerBufferSink();s.flush(48000,1,2);p.needs=false;s.handleBuffer(pcm(1200,(short)500,0));
   p.needs=true;s.handleBuffer(pcm(1000,(short)100,0));check(h.audioUpdateHandler.queue.isEmpty(),"hidden visualizer drops partial data");
   Random random=new Random(613);
   for(int i=0;i<1700;i++) {
     if(i%51==0)s.flush(48000,1,2);
     int n=random.nextInt(40000)+1;int off=random.nextInt(400);b=pcm(n,(short)1,off);pos=b.position();lim=b.limit();
     s.lastUpdateTime=0;s.handleBuffer(b);check(b.position()==pos&&b.limit()==lim,"random fragment input position/limit untouched");h.audioUpdateHandler.drain();
   }
   check(p.offMain==0,"all randomized updates on handler/main");
   check(p.active>1000,"visualization remains active through large and split PCM buffers");
   System.out.println("Candidate: "+checks+" PASS");
 }
 public static void main(String[] args){ if(BASELINE)runBaseline(); else runCandidate(); }
}
'''
# Candidate-only methods referenced by test fixture do not exist in baseline;
# tests refer only to shared fields. Extract production source without substitutions.
for src,isbase in ([(baseline,True)] if baseline else []) + [(candidate,False)]:
    methods=[block(src,'public interface AudioVisualizerDelegate'),block(src,'public void releasePlayer(boolean async)'),block(src,'public void pause()'),block(src,'public void setAudioVisualizerDelegate('),block(src,'private class VisualizerBufferSink')]
    head=header.replace('/*BASELINE*/',str(isbase).lower())
    if not isbase:
        head=head.replace('private AudioVisualizerDelegate audioVisualizerDelegate;', '''private volatile AudioVisualizerDelegate audioVisualizerDelegate;
private volatile boolean audioVisualizerReleased;
private long playbackPreparationGeneration;
private final java.util.concurrent.atomic.AtomicInteger audioVisualizerEpoch = new java.util.concurrent.atomic.AtomicInteger();
''')
        methods.append(block(src,'private void resetAudioVisualizer(boolean notify)'))
        if 'public interface AudioPcmListener' in src:
            head += '\nprivate volatile AudioPcmListener audioPcmListener;\n'
            methods.append(block(src,'public interface AudioPcmListener'))
    test_source = tests
    if not isbase and 'public interface AudioPcmListener' in src:
        test_source = test_source.replace('System.out.println("Candidate: "+checks+" PASS");', '''
        Harness ph = fresh(new Probe());
        final int[] received = {0, 0};
        ph.audioPcmListener = new AudioPcmListener() {
            public void onPcmFlush(int sampleRate, int channels, int encoding) {
                received[0]++; check(sampleRate == 48000 && channels == 1 && encoding == 2, "PCM format");
            }
            public void onPcm(ByteBuffer b) { received[1]++; b.position(b.limit()); }
        };
        VisualizerBufferSink ps = ph.new VisualizerBufferSink();
        ps.flush(48000, 1, 2);
        ByteBuffer pcm = pcm(2048, (short)500, 0);
        int position = pcm.position();
        ps.handleBuffer(pcm);
        check(received[0] == 1 && received[1] == 1, "PCM listener receives format and data");
        check(pcm.position() == position, "PCM listener cannot consume visualizer input");
        System.out.println("Candidate: "+checks+" PASS");''')
    with tempfile.TemporaryDirectory() as d:
        f=Path(d)/'Harness.java';f.write_text(head+'\n'.join(methods)+test_source)
        subprocess.run([javac,'--release','17','-d',d,str(f),str(fft_source)],check=True)
        subprocess.run([java,'-cp',d,'Harness'],check=True)
# Compile exact candidate methods against verified official API36 Handler/Looper
# signatures as an additional source probe, not an Android app/device build.
sdk = Path(os.environ.get("ANDROID_JAR","/tmp/yumi-android-36/android.jar"))
if sdk.is_file():
    apihead = header.replace('/*BASELINE*/','false')
    apihead = apihead.replace('import org.telegram.messenger.FourierTransform;', 'import org.telegram.messenger.FourierTransform;\nimport android.os.Looper;\nimport android.os.Handler;')
    apihead = apihead[:apihead.index(' static class Looper')] + apihead[apihead.index(' static class NotificationCenter'):]
    apihead = apihead[:apihead.index(' static class Probe')] + apihead[apihead.index(' static HashSet<Integer>'):]
    apihead = apihead.replace('Handler audioUpdateHandler=new Handler();','Handler audioUpdateHandler=new Handler(Looper.getMainLooper());')
    # Extract actual candidate fields instead of copying type signatures.
    field_start=candidate.index('private volatile AudioVisualizerDelegate audioVisualizerDelegate;')
    field_end=candidate.index('private void resetAudioVisualizer',field_start)
    apihead=apihead.replace('private AudioVisualizerDelegate audioVisualizerDelegate;', 'private long playbackPreparationGeneration;\n'+candidate[field_start:field_end])
    methods=[block(candidate,x) for x in ('public interface AudioVisualizerDelegate','public void releasePlayer(boolean async)','public void pause()','public void setAudioVisualizerDelegate(','private class VisualizerBufferSink','private void resetAudioVisualizer(boolean notify)')]
    if 'public interface AudioPcmListener' in candidate:
        apihead += '\nprivate volatile AudioPcmListener audioPcmListener;\n'
        methods.append(block(candidate,'public interface AudioPcmListener'))
    with tempfile.TemporaryDirectory() as d:
        f=Path(d)/'Harness.java';f.write_text(apihead+'\n'.join(methods)+'\n}')
        subprocess.run([javac,'--release','17','-classpath',str(sdk),'-d',d,str(f),str(fft_source)],check=True)
    print("Official API36 Handler and Looper scoped compile PASS")
