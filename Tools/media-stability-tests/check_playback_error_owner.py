#!/usr/bin/env python3
from pathlib import Path
import subprocess, sys, tempfile
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
m=root/'TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java'
v=root/'TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java'
s=v.read_text(); mc=m.read_text()
def method(source,sign, start=0):
 i=source.index(sign,start); brace=source.index('{',i); n=1; j=brace+1
 while n:
  n+=(source[j]=='{')-(source[j]=='}');j+=1
 return source[i:j]
error=method(s,'public void onPlayerError(PlaybackException error)')
try: owner=method(s,'private boolean ownsFailedPlayback(')
except ValueError: owner=''
# Compile exact production methods against isolated player/looper boundaries. Calls are deterministic, not Android runtime.
H='''import java.util.*;
public class ErrorOwnerTest {
 static int assertions;
 static void check(boolean ok,String label){assertions++;if(!ok)throw new AssertionError(label);}
 static class PlaybackException extends RuntimeException {PlaybackException(Throwable e){super(e);}}
 static class MediaCodecDecoderException extends RuntimeException {MediaCodecDecoderException(String s){super(s);}}
 static class MediaCodecRenderer {static class DecoderInitializationException extends RuntimeException {}}
 static class SurfaceNotValidException extends RuntimeException {}
 static class ExoPlayer {int clear,set;void clearVideoTextureView(TextureView t){if(t==null)throw new AssertionError("null target");clear++;}void setVideoTextureView(TextureView t){if(t==null)throw new AssertionError("null target");set++;}}
 static class TextureView {Object parent;Object getParent(){return parent;}}
 static class ViewGroup {int removes,adds;int indexOfChild(TextureView t){return 0;}void removeView(TextureView t){removes++;}void addView(TextureView t,int i){adds++;}}
 static class AndroidUtilities {static ArrayDeque<Runnable> jobs=new ArrayDeque<>();static void runOnUIThread(Runnable r){jobs.add(r);}static void drain(){while(!jobs.isEmpty())jobs.remove().run();}}
 static class FileLog{static void e(Object o){}}
 static class Settings {Settings edit(){return this;}Settings putBoolean(String s,boolean b){return this;}void commit(){}}
 static class MessagesController {static Settings getGlobalMainSettings(){return new Settings();}}
 static class Quality {static ArrayList<Quality> filterByCodec(ArrayList<Quality> q){return q;}}
 static class Worker {ArrayDeque<Runnable> jobs=new ArrayDeque<>();void postRunnable(Runnable r){jobs.add(r);}void drain(){while(!jobs.isEmpty())jobs.remove().run();}}
 static class Delegate {int errors; void onError(ErrorOwnerTest p,Exception e){errors++;}}
 ExoPlayer player=new ExoPlayer(); volatile long playbackPreparationGeneration=1;boolean triedReinit,loopingMediaSource;Map<String,String> cachedSupportedCodec=new HashMap<>();ArrayList<Quality> videoQualities;Quality videoQualityToSelect;Object videoUri, audioUri;String videoType,audioType;
 TextureView textureView=new TextureView();Worker workerQueue;Delegate delegate=new Delegate();int prepares,plays;
 void preparePlayer(Object u,String t){prepares++;playbackPreparationGeneration++;}
 void preparePlayer(ArrayList<Quality> q,Quality select){prepares++;playbackPreparationGeneration++;}
 void preparePlayerLoop(Object v,String vt,Object a,String at){prepares++;playbackPreparationGeneration++;}
 void play(){plays++;}
 /*METHODS*/
 static PlaybackException surface(){return new PlaybackException(new SurfaceNotValidException());}
 static void mainTest(){
  ErrorOwnerTest t=new ErrorOwnerTest();ExoPlayer old=t.player;t.onPlayerError(surface());AndroidUtilities.drain();check(t.prepares==1&&t.plays==1&&old.clear==1,"first surface attempt");t.onPlayerError(surface());AndroidUtilities.drain();check(t.prepares==1&&t.plays==1&&t.delegate.errors==1,"second surface failure terminal");
  t=new ErrorOwnerTest();t.onPlayerError(surface());t.player=null;AndroidUtilities.drain();check(t.prepares==0&&t.delegate.errors==0,"released error retired");
  t=new ErrorOwnerTest();t.onPlayerError(surface());t.player=new ExoPlayer();AndroidUtilities.drain();check(t.prepares==0&&t.delegate.errors==0,"replaced decoder retired");
  t=new ErrorOwnerTest();t.onPlayerError(surface());t.playbackPreparationGeneration++;AndroidUtilities.drain();check(t.prepares==0&&t.delegate.errors==0,"new preparation retired");
  t=new ErrorOwnerTest();t.workerQueue=new Worker();t.onPlayerError(surface());AndroidUtilities.drain();t.player=null;t.workerQueue.drain();check(t.prepares==0&&t.delegate.errors==0,"queued retry released");
  t=new ErrorOwnerTest();t.workerQueue=new Worker();t.onPlayerError(surface());AndroidUtilities.drain();t.textureView=new TextureView();t.workerQueue.drain();AndroidUtilities.drain();check(t.prepares==0&&t.delegate.errors==1,"switched surface reports terminal");
  t=new ErrorOwnerTest();t.workerQueue=new Worker();t.onPlayerError(surface());AndroidUtilities.drain();t.workerQueue.drain();check(t.prepares==1&&t.plays==1,"valid worker retry");
  t=new ErrorOwnerTest();t.videoQualities=null;t.onPlayerError(new PlaybackException(new MediaCodecDecoderException("av01")));AndroidUtilities.drain();check(t.prepares==0&&t.delegate.errors==1,"AV1 no fallback terminal");
  t=new ErrorOwnerTest();t.videoQualities=new ArrayList<>();t.onPlayerError(new PlaybackException(new MediaCodecDecoderException("av1")));AndroidUtilities.drain();check(t.prepares==0&&t.delegate.errors==1,"AV1 empty fallback terminal");
  t=new ErrorOwnerTest();t.videoQualities=new ArrayList<>(List.of(new Quality()));t.onPlayerError(new PlaybackException(new MediaCodecDecoderException("av1")));AndroidUtilities.drain();check(t.prepares==1&&t.delegate.errors==0,"AV1 fallback");t.onPlayerError(new PlaybackException(new MediaCodecDecoderException("av1")));AndroidUtilities.drain();check(t.prepares==1&&t.delegate.errors==1,"AV1 retry bounded");
  t=new ErrorOwnerTest();t.textureView=null;t.onPlayerError(surface());AndroidUtilities.drain();check(t.prepares==0&&t.delegate.errors==1,"no texture terminal");
  t=new ErrorOwnerTest();t.delegate=null;t.onPlayerError(new PlaybackException(new IllegalStateException()));AndroidUtilities.drain();check(t.prepares==0,"null delegate safe");
  t=new ErrorOwnerTest();t.onPlayerError(new PlaybackException(new MediaCodecRenderer.DecoderInitializationException()));AndroidUtilities.drain();check(t.prepares==1,"decoder reinit preserved");
 }
 public static void main(String[]args){mainTest();System.out.println("Exact VideoPlayer error callback assertions: "+assertions+" PASS");}
}'''.replace('/*METHODS*/',owner+'\n'+error)
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'ErrorOwnerTest.java';f.write_text(H);subprocess.run(['javac',str(f)],check=True);subprocess.run(['java','-cp',tmp,'ErrorOwnerTest'],check=True)
# Production call-site guards, including both injected and ordinary video delegate paths.
assert mc.count('if (tag != playerNum || videoPlayer == null) return;')==4
assert mc.count('if (currentTextureViewContainer != null) currentTextureViewContainer.setTag(1);')==2
assert mc.count('tag == playerNum && videoPlayer == player && playingMessageObject == messageObject')==2
assert mc.count('tag == playerNum && audioPlayer == player && playingMessageObject == messageObject')==1
cleanup=method(mc,'public void cleanupPlayer(boolean notify, boolean stopService, boolean byVoiceEnd')
assert cleanup.index('++playerNum;')<cleanup.index('releasePlayer(true)') and cleanup.index('stopProgressTimer();')<cleanup.index('releasePlayer(true)')
playlist=method(mc,'private void playNextMessageWithoutOrder(boolean byStop)')
assert playlist.index('++playerNum;')<playlist.index('releasePlayer(true)')
print('MediaController ownership/retirement source contracts PASS')
# Exercise the actual three delegate error handlers and two first-frame handlers with synthetic ownership.
import re
errors=[];frames=[]
for pos in [m.start() for m in re.finditer(r'public void onError\(VideoPlayer player, Exception e\)',mc)]:
 block=method(mc,'public void onError(VideoPlayer player, Exception e)',pos)
 if 'playingMessageObject == messageObject' in block:errors.append(block)
for pos in [m.start() for m in re.finditer(r'public void onRenderedFirstFrame\(\)',mc)]:
 block=method(mc,'public void onRenderedFirstFrame()',pos)
 if 'hideRoundFrame' in block:frames.append(block)
assert len(errors)==3 and len(frames)==2
# Strip only the fully qualified event type in the synthetic harness (not control flow).
errors=[x.replace('org.telegram.messenger.yumigram.YumiDiagnostics.Event','YumiDiagnostics.Event') for x in errors]
H='''import java.util.*;
public class ControllerErrorTest {
 static int assertions;
 static void check(boolean ok,String label){assertions++;if(!ok)throw new AssertionError(label);}
 static class VideoPlayer{boolean muted;void setMute(boolean b){muted=b;}}
 static class MessageObject{boolean voice,round,music;boolean isVoice(){return voice;}boolean isRoundVideo(){return round;}boolean isMusic(){return music;}}
 static class AndroidUtilities{static ArrayDeque<Runnable> q=new ArrayDeque<>();static void runOnUIThread(Runnable r){q.add(r);}static void drain(){while(!q.isEmpty())q.remove().run();}}
 static class FileLog{static void e(Exception e){}}
 static class CastSync{static boolean isActive(){return true;}}
 static class YumiDiagnostics{enum Event{TRACK_PLAY_FAILED}}
 static class Layout{boolean ready;boolean isDrawingReady(){return ready;}void setDrawingReady(boolean b){ready=b;}}
 static class Container{int tag;void setTag(int i){tag=i;}}
 int playerNum=42; int tag=42; int cleanups,hidden,events; boolean isDrawingWasReady;
 MessageObject messageObject=new MessageObject(),playingMessageObject=messageObject;
 VideoPlayer videoPlayer=new VideoPlayer(),audioPlayer=new VideoPlayer();Layout currentAspectRatioFrameLayout=new Layout();Container currentTextureViewContainer=new Container();
 void cleanupPlayer(boolean a, boolean b, boolean c,boolean d){check(a&&b&&!c&&!d,"error cleanup does not advance");cleanups++;playerNum++;}
 void recordYumiPlayerEvent(YumiDiagnostics.Event e){events++;}
 void hideRoundFrame(){hidden++;}
 /*METHODS*/
 void invoke(int i,VideoPlayer p){if(i==0)error0(p,new Exception());else if(i==1)error1(p,new Exception());else error2(p,new Exception());}
 static void test(){
 for(int i=0;i<3;i++){
  ControllerErrorTest t=new ControllerErrorTest();t.messageObject.round=i<2;t.messageObject.voice=i==2;VideoPlayer p=i<2?t.videoPlayer:t.audioPlayer;t.invoke(i,p);AndroidUtilities.drain();check(t.cleanups==1,"active error "+i);
  t=new ControllerErrorTest();t.messageObject.round=i<2;t.messageObject.voice=i==2;p=i<2?t.videoPlayer:t.audioPlayer;t.invoke(i,p);t.playerNum++;AndroidUtilities.drain();check(t.cleanups==0,"generation retired "+i);
  t=new ControllerErrorTest();t.messageObject.round=i<2;t.messageObject.voice=i==2;p=new VideoPlayer();t.invoke(i,p);AndroidUtilities.drain();check(t.cleanups==0,"foreign decoder "+i);
  t=new ControllerErrorTest();t.messageObject.round=i<2;t.messageObject.voice=i==2;p=i<2?t.videoPlayer:t.audioPlayer;t.invoke(i,p);t.playingMessageObject=new MessageObject();AndroidUtilities.drain();check(t.cleanups==0,"foreign message "+i);
 }
 for(int i=0;i<2;i++){
  ControllerErrorTest t=new ControllerErrorTest();t.currentTextureViewContainer=null;if(i==0)t.frame0();else t.frame1();check(t.currentAspectRatioFrameLayout.ready&&t.hidden==1,"null container "+i);
  t=new ControllerErrorTest();t.playerNum++;if(i==0)t.frame0();else t.frame1();check(!t.currentAspectRatioFrameLayout.ready&&t.hidden==0,"retired frame "+i);
  t=new ControllerErrorTest();t.videoPlayer=null;if(i==0)t.frame0();else t.frame1();check(!t.currentAspectRatioFrameLayout.ready&&t.hidden==0,"released frame "+i);
 }
 ControllerErrorTest t=new ControllerErrorTest();t.messageObject.music=true;t.error2(t.audioPlayer,new Exception());AndroidUtilities.drain();check(t.events==1&&t.cleanups==0,"music diagnostic unchanged");
 }
 public static void main(String[]args){test();System.out.println("Actual MediaController delegate assertions: "+assertions+" PASS");}
}'''.replace('/*METHODS*/','\n'.join([x.replace('onError(',f'error{i}(',1) for i,x in enumerate(errors)]+[x.replace('onRenderedFirstFrame(',f'frame{i}(',1) for i,x in enumerate(frames)]))
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'ControllerErrorTest.java';f.write_text(H);subprocess.run(['javac',str(f)],check=True);subprocess.run(['java','-cp',tmp,'ControllerErrorTest'],check=True)
