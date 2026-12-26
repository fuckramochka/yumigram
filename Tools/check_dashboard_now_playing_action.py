#!/usr/bin/env python3
"""Source-extracted dashboard now-playing guards; synthetic controller/UI only."""
from pathlib import Path
import os
import subprocess
import tempfile

repo = Path(__file__).resolve().parents[1]
s = (repo / 'TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java').read_text()


def block(source, signature):
    start = source.index(signature)
    i = source.index('{', start) + 1
    depth = 1
    while depth:
        depth += (source[i] == '{') - (source[i] == '}')
        i += 1
    return source[start:i]


for route in (
    'if (isRenderedActionCurrent(v, actionGeneration)) owner.openStylePreview(style);',
    'if (isRenderedActionCurrent(v, actionGeneration)) owner.openThemeSettings();',
    'if (isRenderedActionCurrent(v, actionGeneration)) owner.openDashboardUpdate();',
    'bindNowPlayingAction(nowPlayingToggle, actionGeneration, true);',
    'bindNowPlayingAction(nowPlayingPanel, actionGeneration, false);',
):
    assert route in s, route
source = '\n'.join(block(s, signature) for signature in (
    'private static boolean isNowPlayingActivationKey(',
    'private void bindNowPlayingAction(',
    'private MessageObject currentRenderedNowPlaying(',
    'private void openNowPlaying()',
    'private void toggleNowPlaying()',
    'private boolean isCurrentDashboard()',
    'private boolean isRenderedActionCurrent(',
))
binder = block(s, 'private void bindNowPlaying()')
invalid = binder[binder.index('            if (nowPlayingBoundTrack != null)'):binder.index('            setNowPlayingCover(null);')]
valid = binder[binder.index('        boolean sameTrack ='):binder.index('        String title =')]
paused = binder[binder.index('        boolean paused ='):binder.index('        nowPlayingGlyph.setPause')]
assert '++nowPlayingActionGeneration' in invalid and '++nowPlayingActionGeneration' in paused
assert '++nowPlayingActionGeneration' in block(s, 'void refresh()')
java = r'''import java.util.*;
class DashboardNowPlayingTest {
 static class Context {}
 static class ViewConfiguration { static int getPressedStateDuration(){return 64;} }
 static class MotionEvent {
  static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_CANCEL=3;int action;
  MotionEvent(int a){action=a;}int getActionMasked(){return action;}
 }
 static class KeyEvent {
  static final int ACTION_DOWN=0,ACTION_UP=1,KEYCODE_DPAD_CENTER=23,KEYCODE_ENTER=66,KEYCODE_NUMPAD_ENTER=160,KEYCODE_SPACE=62;
  int action,repeat;boolean canceled,modified;
  KeyEvent(int action,int repeat){this.action=action;this.repeat=repeat;}
  int getAction(){return action;}int getRepeatCount(){return repeat;}boolean hasNoModifiers(){return !modified;}boolean isCanceled(){return canceled;}
 }
 interface Touch { boolean run(View v,MotionEvent e); }
 interface Key { boolean run(View v,int code,KeyEvent e); }
 interface Click { void run(View v); }
 static class View {
  boolean attached=true,shown=true;
  Touch touch;Key key;Click click;List<Runnable> queued=new ArrayList<>();
  boolean isAttachedToWindow(){return attached;}boolean isShown(){return shown;}
  void setOnTouchListener(Touch l){touch=l;}void setOnKeyListener(Key l){key=l;}void setOnClickListener(Click l){click=l;}
  boolean postDelayed(Runnable r,long delay){queued.add(r);return true;}
  void expire(){List<Runnable> copy=new ArrayList<>(queued);queued.clear();copy.forEach(Runnable::run);}
  void tap(){click.run(this);}
  void down(){ck(!touch.run(this,new MotionEvent(0)),"native owns down");}
  void up(){ck(!touch.run(this,new MotionEvent(1)),"native owns up");}
  void cancel(){ck(!touch.run(this,new MotionEvent(3)),"native owns cancel");}
  void keyDown(){ck(!key.run(this,66,new KeyEvent(0,0)),"native owns key down");}
  void keyRepeat(){ck(!key.run(this,66,new KeyEvent(0,1)),"native owns key repeat");}
  void keyUp(){ck(!key.run(this,66,new KeyEvent(1,0)),"native owns key up");}
 }
 static class MessageObject {
  int currentAccount;boolean music;
  MessageObject(int account,boolean music){currentAccount=account;this.music=music;}
  boolean isMusic(){return music;}
 }
 static class MediaController {
  static MediaController m=new MediaController();MessageObject track,last;boolean paused;int plays,pauses;
  static MediaController getInstance(){return m;}
  MessageObject getPlayingMessageObject(){return track;}boolean isMessagePaused(){return paused;}
  void playMessage(MessageObject t){last=t;plays++;paused=false;}
  void pauseMessage(MessageObject t){last=t;pauses++;paused=true;}
 }
 static class AudioPlayerAlert {
  static int opens;AudioPlayerAlert(Context c,Object p){}void show(){opens++;}
 }
 static class Owner {
  boolean current=true,resumed=true;int changes;int account;
  boolean isSettingsAccountCurrent(){return current;}
  boolean isDashboardPollingCurrent(Dashboard d){return current&&resumed;}
  void showSettingsAccountChanged(){changes++;}
  int getCurrentAccount(){return account;}
  Context getParentActivity(){return new Context();}
  Object getResourceProvider(){return null;}
 }
 static class Dashboard extends View {
  Owner owner=new Owner();View toggle=new View(),panel=new View();
  long renderedActions=1,nowPlayingActionGeneration;boolean nowPlayingBoundPaused;
  MessageObject nowPlayingBoundTrack,nowPlayingSeekTrack;
  Dashboard(){bindNowPlayingAction(toggle,renderedActions,true);bindNowPlayingAction(panel,renderedActions,false);}
  int binds;
  void bindNowPlaying(){
   binds++;
   MessageObject track=MediaController.getInstance().getPlayingMessageObject();
   if(track==null || track.currentAccount!=owner.getCurrentAccount() || !track.isMusic()){
      INVALID
      return;
   }
   VALID
   PAUSED
  }
  SOURCE
 }
 static int checks;static void ck(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
 static void unchanged(MediaController m,int play,int pause,String message){ck(m.plays==play&&m.pauses==pause,message);}
 public static void main(String[] args){
  MediaController m=MediaController.m;Dashboard d=new Dashboard();
  MessageObject a=new MessageObject(0,true),b=new MessageObject(0,true);
  m.track=a;m.paused=false;d.bindNowPlaying();d.toggle.tap();
  unchanged(m,0,1,"fresh pause acts exactly once");ck(m.last==a,"pause bound A");
  d.toggle.tap();unchanged(m,1,1,"fresh resume activates A");
  m.track=b;d.toggle.tap();unchanged(m,1,1,"controller B before poll must not pause B");
  ck(d.nowPlayingBoundTrack==b,"stale tap refreshed bound B");
  d.toggle.tap();unchanged(m,1,2,"fresh B pause accepted");
  m.paused=false;d.toggle.tap();unchanged(m,1,2,"live pause change before poll must reject opposite action");
  d.toggle.tap();unchanged(m,1,3,"fresh actual pause accepted");
  d.panel.tap();ck(AudioPlayerAlert.opens==1,"matching track opens existing native player");
  m.track=a;d.panel.tap();ck(AudioPlayerAlert.opens==1,"old panel must not open replacement player");
  d.panel.tap();ck(AudioPlayerAlert.opens==2,"fresh panel accepted");
  d.toggle.down();m.track=b;d.bindNowPlaying();m.track=a;d.bindNowPlaying();d.toggle.up();d.toggle.tap();
  unchanged(m,1,3,"held A-B-A press is retired");
  d.toggle.down();d.bindNowPlaying();d.toggle.up();d.toggle.tap();unchanged(m,2,3,"unchanged refresh retains native tap");
  d.toggle.keyDown();m.paused=true;d.bindNowPlaying();m.paused=false;d.bindNowPlaying();d.toggle.keyRepeat();d.toggle.keyUp();d.toggle.tap();
  unchanged(m,2,3,"held key must not revive play-pause-play");
  d.toggle.down();d.toggle.cancel();d.toggle.tap();unchanged(m,2,4,"cancelled touch does not block direct accessibility activation");
  d.toggle.down();d.toggle.up();d.toggle.expire();d.toggle.tap();unchanged(m,3,4,"expired press leaves direct activation available");
  d.toggle.down();d.toggle.up();d.toggle.down();d.toggle.expire();m.track=b;d.bindNowPlaying();d.toggle.up();d.toggle.tap();
  unchanged(m,3,4,"old expiry cannot clear newer press token");
  m.track=new MessageObject(1,true);d.toggle.tap();unchanged(m,3,4,"other account track rejected");
  m.track=new MessageObject(0,false);d.toggle.tap();unchanged(m,3,4,"nonmusic rejected");
  m.track=a;d.bindNowPlaying();d.owner.current=false;d.toggle.tap();unchanged(m,3,4,"old owner rejected");
  d.owner.current=true;d.owner.resumed=false;d.toggle.tap();unchanged(m,3,4,"paused page rejected");
  d.owner.resumed=true;d.toggle.attached=false;d.toggle.tap();unchanged(m,3,4,"detached target rejected");
  d.toggle.attached=true;d.toggle.shown=false;d.toggle.tap();unchanged(m,3,4,"hidden target rejected");
  d.toggle.shown=true;d.renderedActions++;d.toggle.tap();unchanged(m,3,4,"retired dashboard generation rejected");
  System.out.println("PASS "+checks+" actual dashboard action ownership and native dispatch checks");
 }
}
'''.replace('SOURCE', source).replace('INVALID', invalid).replace('VALID', valid).replace('PAUSED', paused)
with tempfile.TemporaryDirectory(prefix='yumior-dashboard-now-playing-') as d:
    file = Path(d) / 'DashboardNowPlayingTest.java'
    file.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'), '-d', d, str(file)], check=True)
    subprocess.run([os.environ.get('JAVA','java'), '-cp', d, 'DashboardNowPlayingTest'], check=True)
