#!/usr/bin/env python3
"""Exact native high-speed reset callback and direct speed path; synthetic player/preferences only."""
from pathlib import Path
import tempfile, subprocess, os, sys
root=Path(__file__).resolve().parents[1]
s=Path(sys.argv[1]).read_text() if len(sys.argv)>1 else (root/'TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java').read_text()
def block(m):
 i=s.index(m);e=s.index('{',i)+1;depth=1
 while depth:depth+=(s[e]=='{')-(s[e]=='}');e+=1
 return s[i:e]
methods='\n'.join(block(m) for m in ['private boolean isSamePlayingMessage(', 'public void setPlaybackSpeed(boolean','public float getPlaybackSpeed(boolean','public float getFastPlaybackSpeed(boolean'])
code='''import java.util.*;
public class DelayedSpeedResumeTest {
 static class MessageObject { final int id; int currentAccount=1; long dialogId=11; long eventId; float audioProgress=.45f; MessageObject(int i){id=i;} int getId(){return id;} long getDialogId(){return dialogId;} }
 static class VideoPlayer { final int id; final List<String> actions; Runnable afterPause; VideoPlayer(int id,List<String> a){this.id=id;actions=a;} void pause(){actions.add("pause:"+id);if(afterPause!=null)afterPause.run();} void play(){actions.add("play:"+id);} void setPlaybackSpeed(float s){actions.add("speed:"+id+":"+s);} }
 static class AndroidUtilities {static List<Runnable> pending=new ArrayList<>(); static void runOnUIThread(Runnable r,long delay){if(delay!=50)throw new AssertionError();pending.add(r);} }
 static class Preferences { Map<String,Float> values=new HashMap<>(); Preferences edit(){return this;} Preferences putFloat(String key,float value){values.put(key,value);return this;} void apply(){} }
 static class MessagesController { static Preferences p=new Preferences();static Preferences getGlobalMainSettings(){return p;} }
 static class NotificationCenter { static int messagePlayingSpeedChanged; static NotificationCenter getGlobalInstance(){return new NotificationCenter();} void postNotificationName(int n){} }
 static class CastSync { static void setSpeed(float f){} }
 final ArrayList<String> actions=new ArrayList<>();
 float currentMusicPlaybackSpeed=7f,fastMusicPlaybackSpeed=7f,currentPlaybackSpeed=1f,fastPlaybackSpeed=1.8f;
 boolean isPaused,ignorePlayerUpdate; int playerNum=1; Runnable afterSeek;
 MessageObject playingMessageObject=new MessageObject(1); VideoPlayer audioPlayer=new VideoPlayer(1,actions), videoPlayer;
 boolean seekToProgress(MessageObject m,float p){actions.add("seek:"+m.id+":"+p);if(afterSeek!=null)afterSeek.run();return true;}
 '''+methods+'''
 static int checks;
 static void ok(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
 static DelayedSpeedResumeTest fresh(){AndroidUtilities.pending.clear();MessagesController.p.values.clear();return new DelayedSpeedResumeTest();}
 static Runnable schedule(DelayedSpeedResumeTest s){s.setPlaybackSpeed(true,1);ok(s.actions.equals(List.of("pause:1","speed:1:1.0")),"native valid pause and immediate direct speed");ok(AndroidUtilities.pending.size()==1,"native 50ms callback");ok(s.currentMusicPlaybackSpeed==1 && s.fastMusicPlaybackSpeed==7,"unchanged current and fast speed semantics");ok(MessagesController.p.values.get("musicPlaybackSpeed")==1 && MessagesController.p.values.get("fastMusicPlaybackSpeed")==7,"unchanged native settings writes");s.actions.clear();return AndroidUtilities.pending.remove(0);}
 static void changed(DelayedSpeedResumeTest s,int mode){switch(mode){case 0:s.playingMessageObject=new MessageObject(2);break;case 1:s.playingMessageObject=new MessageObject(1);break;case 2:s.audioPlayer=new VideoPlayer(2,s.actions);break;case 3:s.playerNum++;break;case 4:s.playingMessageObject=null;break;case 5:s.audioPlayer=null;break;case 6:s.isPaused=true;break;}}
 public static void main(String[] args){
  DelayedSpeedResumeTest s=fresh();schedule(s).run();ok(s.actions.equals(List.of("seek:1:0.45","play:1")),"normal matching native seek/resume order");
  for(int mode=0;mode<7;mode++){
    s=fresh();Runnable r=schedule(s);changed(s,mode);r.run();ok(s.actions.isEmpty(),"stale exact decoder/message/generation or paused callback must do nothing: "+mode);
    s=fresh();r=schedule(s);final DelayedSpeedResumeTest captured=s;final int change=mode;s.afterSeek=()->changed(captured,change);r.run();ok(s.actions.equals(List.of("seek:1:0.45")),"reentrant seek replacement or pause prevents resume: "+mode);
  }
  s=fresh();s.audioPlayer=null;s.videoPlayer=new VideoPlayer(3,s.actions);s.setPlaybackSpeed(true,1);
  ok(s.actions.equals(List.of("speed:3:1.0")) && AndroidUtilities.pending.isEmpty(),"video-only direct existing speed route, no audio workaround");
  ok(MessagesController.p.values.get("musicPlaybackSpeed")==1 && s.fastMusicPlaybackSpeed==7,"no global speed change");
  s=fresh();s.audioPlayer=null;s.setPlaybackSpeed(true,1);ok(s.actions.isEmpty() && AndroidUtilities.pending.isEmpty() && s.currentMusicPlaybackSpeed==1,"no decoder direct settings route");
  s=fresh();s.currentMusicPlaybackSpeed=1.5f;s.setPlaybackSpeed(true,1);ok(s.actions.equals(List.of("speed:1:1.0")) && AndroidUtilities.pending.isEmpty(),"ordinary speed untouched");
  s=fresh();s.setPlaybackSpeed(false,1.4f);ok(s.actions.equals(List.of("speed:1:1.4")) && AndroidUtilities.pending.isEmpty() && s.currentPlaybackSpeed==1.4f,"nonmusic speed unchanged");
  s=fresh();s.playingMessageObject=null;s.setPlaybackSpeed(true,1);ok(s.actions.equals(List.of("speed:1:1.0")) && AndroidUtilities.pending.isEmpty(),"no message ordinary direct speed unchanged");
  s=fresh();final DelayedSpeedResumeTest captured=s;s.audioPlayer.afterPause=()->{captured.playingMessageObject=null;captured.audioPlayer=new VideoPlayer(2,captured.actions);captured.playerNum++;};
  s.setPlaybackSpeed(true,1);ok(AndroidUtilities.pending.size()==1,"reentrant pause old target retained for guard");s.actions.clear();AndroidUtilities.pending.remove(0).run();ok(s.actions.isEmpty(),"reentrant pause replacement cannot affect new decoder");
  System.out.println("PASS "+checks+" actual native delayed resume/ordinary speed assertions");
 }
}
'''
with tempfile.TemporaryDirectory(prefix='speed-resume-') as d:
 p=Path(d)/'DelayedSpeedResumeTest.java';p.write_text(code);subprocess.run([os.environ.get('JAVAC','javac'),str(p)],check=True);subprocess.run(['java','-cp',d,'DelayedSpeedResumeTest'],check=True)
