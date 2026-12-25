#!/usr/bin/env python3
"""Exact ProfileMusicView scrub scope/action methods; no media/device/account/network."""
from pathlib import Path
import subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src=(root/'TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileMusicView.java').read_text()
def method(marker):
    i=src.index(marker); j=src.index('{',i)+1; d=1
    while d:
        d+=(src[j]=='{')-(src[j]=='}'); j+=1
    return src[i:j]
methods='\n'.join(method(m) for m in ('private boolean isProfileScrubCurrent(', 'private void cancelProfileScrub(', 'private boolean commitProfileScrub('))
dispatch=method('public boolean dispatchTouchEvent(')
assert 'touchPlaybackMessage = touchCaptured && profileV2 ? profilePlaybackMessage : null' in dispatch
assert 'touchPlaybackGeneration = touchPlaybackMessage != null ? MediaController.getInstance().getPlaybackGeneration()' in dispatch
assert 'if (scrubStarted && !isProfileScrubCurrent()) cancelProfileScrub()' in dispatch
assert 'if (action == MotionEvent.ACTION_UP) commitProfileScrub()' in dispatch
assert 'cancelProfileScrub();' in method('public void setProfilePlayback(')
harness=r'''
class ProfileScrubOwnerCheck {
 static int checks;
 static class MessageObject {}
 static class MediaController {
  static final MediaController m=new MediaController();static MediaController getInstance(){return m;}
  MessageObject now,seeked;int generation=7,seeks;boolean active=true,downloading,fail;
  MessageObject getPlayingMessageObject(){return now;}int getPlaybackGeneration(){return generation;}
  boolean isPlayingMessage(MessageObject item){return active&&now==item;}
  boolean isDownloadingCurrentMessage(){return downloading;}
  boolean seekToProgress(MessageObject item,float p){seeks++;seeked=item;return !fail;}
 }
 static class SystemClock {static long uptimeMillis(){return 88L;}}
 static class Parent {int releases;void requestDisallowInterceptTouchEvent(boolean value){if(!value)releases++;}}
 boolean profileV2=true,scrubStarted,gestureMoved;
 MessageObject touchPlaybackMessage,profilePlaybackMessage;
 int touchPlaybackGeneration;float scrubFraction,playbackProgress=.1f,playbackProgressAnchor=.1f;
 long playbackProgressAnchorTime;Parent parent=new Parent();
 Parent getParent(){return parent;}float getProfilePlaybackProgress(){return .2f;}
 METHODS
 void begin(MessageObject item){profilePlaybackMessage=item;touchPlaybackMessage=item;touchPlaybackGeneration=MediaController.m.generation;scrubFraction=.7f;scrubStarted=true;gestureMoved=true;}
 static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
 public static void main(String[] args){
  var t=new ProfileScrubOwnerCheck();var a=new MessageObject();var b=new MessageObject();var m=MediaController.m;
  m.now=a;t.begin(a);check(t.commitProfileScrub()&&m.seeked==a&&t.playbackProgress==.7f,"valid seek current exact track");
  t.begin(a);m.now=b;t.profilePlaybackMessage=b;check(!t.commitProfileScrub()&&m.seeks==1,"switched track not seeked");
  t.cancelProfileScrub();check(t.touchPlaybackMessage==null&&!t.scrubStarted&&t.scrubFraction==-1f&&t.gestureMoved&&t.parent.releases==1,"cancel retires scrub and not tap");
  m.now=a;t.begin(a);m.generation++;check(!t.commitProfileScrub(),"same object restarted generation refused");
  t.begin(a);m.downloading=true;check(!t.commitProfileScrub(),"pending download not seekable");
  m.downloading=false;t.begin(a);m.active=false;check(!t.commitProfileScrub(),"inactive track not seekable");
  m.active=true;t.begin(a);m.fail=true;t.playbackProgress=.1f;check(!t.commitProfileScrub()&&t.playbackProgress==.1f,"failed native seek does not advance local UI");
  System.out.println("PASS: "+checks+" exact profile scrub ownership/action assertions");
 }
}
'''.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as t:
    path=Path(t)/'ProfileScrubOwnerCheck.java';path.write_text(harness)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(path)],check=True)
    subprocess.run(['java','-cp',t,'ProfileScrubOwnerCheck'],check=True)
