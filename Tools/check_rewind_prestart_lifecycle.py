#!/usr/bin/env python3
"""Exact previous/next pre-start and owned previous active lifetime; fake player only."""
from pathlib import Path
import os, subprocess, tempfile, sys
root=Path(__file__).resolve().parents[1]
s=Path(sys.argv[1]).read_text() if len(sys.argv)>1 else (root/'TMessagesProj/src/main/java/org/telegram/ui/Components/AudioPlayerAlert.java').read_text()
b=Path(sys.argv[2]).read_text() if len(sys.argv)>2 else (root/'TMessagesProj/src/main/java/org/telegram/ui/ActionBar/BottomSheet.java').read_text()
def block(source, marker, start=0):
    i=source.index(marker,start); end=source.index('{',i)+1; depth=1
    while depth:
        depth+=(source[end]=='{')-(source[end]=='}');end+=1
    return source[i:end]
prev=block(s,'new RLottieImageView(context)',s.index('buttons[1] = prevButton')).split('{',1)[1][:-1]
next=block(s,'new RLottieImageView(context)',s.index('buttons[3] = nextButton')).split('{',1)[1][:-1]
dismiss=block(s,'public void dismiss()')
m=Path(sys.argv[3]).read_text() if len(sys.argv)>3 else (root/'TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java').read_text()
generation=block(m,'public int getPlaybackGeneration()')
base=block(b,'public void dismiss()')
assert 'dismissed = true;' in base and 'currentSheetAnimation.setDuration(duration = 250);' in base
# BottomSheet immediate actual prefix, deliberately no detach until animation complete.
prefix=base[:base.index('        if (simpleMenuOverlay')]+ '}'
getter=block(b,'public boolean isDismissed()')
java='''import java.util.*;
public class AudioPlayerAlert extends FakeBottomSheet {
  static AudioPlayerAlert instance; Runnable cancelPreviousRewind; int currentAccount=0; int rewindingState,rewindingForwardPressedCount; float rewindingProgress=-1; long lastRewindingTime,lastUpdateRewindingPlayerTime; float touchSlop=8;
  static class System {static long time;static long currentTimeMillis(){return time;}}
  static class MotionEvent {static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3; final int action;MotionEvent(int a){action=a;}int getAction(){return action;}float getRawX(){return 0;}float getRawY(){return 0;}}
  static class Background {void setHotspot(float x,float y){}}
  static class Button {boolean pressed;boolean attached=true;int clicks;boolean isAttachedToWindow(){return attached;} boolean onTouchEvent(MotionEvent e){return true;} Background getBackground(){return null;} void setPressed(boolean b){pressed=b;}boolean isPressed(){return pressed;}void performClick(){clicks++;}protected void onDetachedFromWindow(){attached=false;}}
  static class SeekBar {boolean isDragging(){return false;}} SeekBar seekBarView=new SeekBar();
  static class MessageObject {final int id;float audioProgress=.5f;MessageObject(int i){id=i;}boolean isMusic(){return true;}}
  static class MediaController {static final MediaController instance=new MediaController(); MessageObject current; int playerNum=1; boolean userPaused; Runnable afterSeek; ArrayList<String> actions=new ArrayList<>(); static MediaController getInstance(){return instance;} MessageObject getPlayingMessageObject(){return current;}'''+generation+'''long getDuration(){return 200000;}boolean isMessagePaused(){return userPaused;}void seekToProgress(MessageObject m,float p){actions.add("seek:"+m.id);if(afterSeek!=null){Runnable hook=afterSeek;afterSeek=null;hook.run();}}void pauseByRewind(){actions.add("pause:"+current.id);}void resumeByRewind(){if(!userPaused)actions.add("resume:"+current.id);}void setPlaybackSpeed(boolean music,float speed){actions.add("speed:"+current.id+":"+speed);}}
  static class C {static final long TIME_UNSET=-1;}
  static class AndroidUtilities {record Job(Runnable r,long when){}static ArrayList<Job> jobs=new ArrayList<>();static void runOnUIThread(Runnable r,long d){jobs.add(new Job(r,System.time+d));}static void runOnUIThread(Runnable r){runOnUIThread(r,0);}static void cancelRunOnUIThread(Runnable r){jobs.removeIf(j->j.r==r);}static void clearJobsForTest(){jobs.clear();}static void runUntil(long t){while(true){Job hit=jobs.stream().filter(j->j.when<=t).min(Comparator.comparingLong(Job::when)).orElse(null);if(hit==null)break;jobs.remove(hit);System.time=hit.when;hit.r.run();}System.time=t;}}
  static class NotificationCenter {static int messagePlayingDidReset,messagePlayingPlayStateChanged,messagePlayingDidStart,messagePlayingProgressDidChanged,fileLoaded,fileLoadProgressChanged,musicDidLoad,moreMusicDidLoad,musicIdsLoaded,messagePlayingSpeedChanged;static NotificationCenter getInstance(int x){return new NotificationCenter();}static NotificationCenter getGlobalInstance(){return new NotificationCenter();}void removeObserver(Object o,int id){}}
  static class DownloadController {static DownloadController getInstance(int x){return new DownloadController();}void removeLoadingFileObserver(Object o){}}
  void updateProgress(MessageObject m){} void startForwardRewindingSeek(){}
  Runnable forwardSeek=()->{};
  Button prev=new Button(){'''+prev+'''}, next=new Button(){'''+next+'''};
  '''+dismiss+'''
  static int checks;
  static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
  static AudioPlayerAlert fresh(){
    System.time=1000;AndroidUtilities.jobs.clear();MediaController.instance.actions.clear();MediaController.instance.current=new MessageObject(1);MediaController.instance.playerNum=1;MediaController.instance.userPaused=false;MediaController.instance.afterSeek=null;
    AudioPlayerAlert p=new AudioPlayerAlert();instance=p;return p;
  }
  static void scenario(boolean previous, boolean detached){
    AudioPlayerAlert old=fresh(); Button button=previous?old.prev:old.next;
    button.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN));
    ok(AndroidUtilities.jobs.size()==1,"one actual native down callback");
    AndroidUtilities.runUntil(1200);
    if(detached) button.attached=false; else {old.dismiss();ok(old.dismissed&&instance==null,"actual dismiss sets immediate flag, clears instance");}
    MediaController.instance.current=new MessageObject(2);
    AndroidUtilities.runUntil(1300);
    ok(MediaController.instance.actions.isEmpty(),"no stale operation on replacement track, previous="+previous+" detached="+detached);
    ok(AndroidUtilities.jobs.isEmpty(),"no stale reschedule");
    ok(old.rewindingState==0 && old.rewindingForwardPressedCount==0 && old.rewindingProgress==-1,"no rewind started");
  }
  static void normal(boolean previous){
    AudioPlayerAlert p=fresh();Button b=previous?p.prev:p.next;
    b.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN));AndroidUtilities.runUntil(1150);b.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP));AndroidUtilities.runUntil(1300);
    ok(b.clicks==1 && AndroidUtilities.jobs.isEmpty() && MediaController.instance.actions.isEmpty(),"native short tap untouched");
    p=fresh();b=previous?p.prev:p.next;
    b.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN));AndroidUtilities.runUntil(1300);
    ok(p.rewindingState==(previous?-1:1),"normal attached long press starts");
    ok(MediaController.instance.actions.contains(previous?"seek:1":"speed:1:4.0"),"native initial seek or speed");
    AndroidUtilities.runUntil(3300);
    ok(previous?p.rewindingState==-1:MediaController.instance.actions.contains("speed:1:7.0"),"native attached escalation unchanged");
    b.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP));
    ok(p.rewindingState==0 && p.rewindingForwardPressedCount==0 && p.rewindingProgress==-1,"native active release untouched");
    if(!previous)ok(MediaController.instance.actions.contains("speed:1:1.0"),"native forward reset unchanged");
    AndroidUtilities.clearJobsForTest();
  }
  static AudioPlayerAlert beginPrevious(float start){
    AudioPlayerAlert p=fresh();MediaController.instance.current.audioProgress=start;
    p.prev.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN));AndroidUtilities.runUntil(1300);
    ok(p.rewindingState==-1,"owned previous active");return p;
  }
  static void activeStale(int mode,boolean cancel){
    AudioPlayerAlert old=beginPrevious(.5f);MediaController mc=MediaController.instance;
    AndroidUtilities.runUntil(1400);mc.actions.clear();
    switch(mode){
        case 0: mc.current=new MessageObject(2);mc.playerNum++;break;
        case 1: mc.current=new MessageObject(1);break; // same logical id, different exact object
        case 2: mc.playerNum++;break; // exact same object, different decoder generation
        case 3: old.dismiss();break;
        case 4: old.prev.onDetachedFromWindow();break;
        case 5: mc.current=null;break;
        case 6: instance=new AudioPlayerAlert();break; // another native sheet owns same current decoder
    }
    Runnable unrelated=()->{};AndroidUtilities.runOnUIThread(unrelated,10000);
    if(cancel)old.prev.onTouchEvent(new MotionEvent(MotionEvent.ACTION_CANCEL));
    AndroidUtilities.runUntil(3300);
    ok(mc.actions.isEmpty(),"stale previous callback/final seek never touches current player, mode="+mode+" cancel="+cancel);
    ok(AndroidUtilities.jobs.size()==1 && AndroidUtilities.jobs.get(0).r==unrelated,"only own previous jobs retired");
    ok(old.rewindingState==0 && old.rewindingProgress==-1,"old previous bookkeeping retired");
    int clicks=old.prev.clicks;old.prev.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP));
    ok(mc.actions.isEmpty() && old.prev.clicks==clicks,"stale terminal touch does not play or tap");
  }
  static void zeroBoundary(boolean pauseByUser, boolean replaceOwner, boolean newSheet, boolean detach){
    AudioPlayerAlert old=beginPrevious(0f);MediaController mc=MediaController.instance;
    ok(mc.actions.contains("pause:1"),"actual old gesture paused at zero");
    mc.actions.clear();mc.userPaused=pauseByUser;
    if(replaceOwner){mc.playerNum++;}
    if(newSheet)instance=new AudioPlayerAlert();
    if(detach)old.prev.onDetachedFromWindow();else old.dismiss();
    AndroidUtilities.runUntil(3300);
    boolean restore=!pauseByUser && !replaceOwner && !newSheet;
    ok(mc.actions.equals(restore?List.of("resume:1"):List.of()),"only exact old owned zero pause resumes (user/decoder/sheet guard)");
    ok(AndroidUtilities.jobs.isEmpty() && old.rewindingState==0 && old.rewindingProgress==-1,"zero-boundary old jobs retired");
  }
  static void normalRelease(boolean cancel,float start){
    AudioPlayerAlert p=beginPrevious(start);MediaController mc=MediaController.instance;
    mc.actions.clear();p.prev.onTouchEvent(new MotionEvent(cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP));
    ok(mc.actions.contains("seek:1") && mc.actions.contains("resume:1"),"live original final seek/resume preserved");
    ok(Collections.frequency(mc.actions,"resume:1")==1,"no double restore on ordinary release");
    ok(AndroidUtilities.jobs.isEmpty() && p.rewindingState==0 && p.rewindingProgress==-1,"no trailing old wake after final seek");
  }
  static void replacementInsideSeek(){
    AudioPlayerAlert p=fresh();MediaController mc=MediaController.instance;mc.current.audioProgress=0;
    mc.afterSeek=()->{mc.current=new MessageObject(2);mc.playerNum++;};
    p.prev.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN));AndroidUtilities.runUntil(1300);
    ok(mc.actions.equals(List.of("seek:1")),"replacement during seek cannot pause new decoder");
    ok(AndroidUtilities.jobs.isEmpty() && p.rewindingState==0,"reentrant change retires only previous jobs");
  }
  public static void main(String[] args){
    for(boolean previous:new boolean[]{true,false}){normal(previous);scenario(previous,false);scenario(previous,true);}
    for(int mode=0;mode<7;mode++)for(boolean cancel:new boolean[]{true,false})activeStale(mode,cancel);
    for(boolean pause:new boolean[]{false,true})for(boolean replace:new boolean[]{false,true})for(boolean sheet:new boolean[]{false,true})for(boolean detach:new boolean[]{false,true})zeroBoundary(pause,replace,sheet,detach);
    for(boolean cancel:new boolean[]{true,false})for(float start:new float[]{0f,.5f})normalRelease(cancel,start);
    replacementInsideSeek();
    AudioPlayerAlert paused=beginPrevious(0f);MediaController.instance.userPaused=true;MediaController.instance.actions.clear();
    paused.prev.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP));
    ok(!MediaController.instance.actions.contains("resume:1"),"ordinary user-paused release does not resume");
    java.lang.System.out.println("PASS "+checks+" actual delayed pre-start and owned previous-active lifecycle assertions");
  }
}
class FakeBottomSheet {boolean dismissed; Delegate delegate;interface Delegate{boolean canDismiss();} '''+prefix+getter+'''}
'''
with tempfile.TemporaryDirectory(prefix='rewind-dismiss-') as d:
    p=Path(d)/'AudioPlayerAlert.java';p.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'),str(p)],check=True)
    subprocess.run(['java','-cp',d,'AudioPlayerAlert'],check=True)
