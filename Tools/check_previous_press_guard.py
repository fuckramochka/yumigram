#!/usr/bin/env python3
"""Actual stock previous-button deferred callback, with synthetic playback/handler only."""
from pathlib import Path
import os
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'TMessagesProj/src/main/java/org/telegram/ui/Components/AudioPlayerAlert.java'
source = Path(sys.argv[1]).read_text() if len(sys.argv) > 1 else SOURCE.read_text()
start = source.index('private final Runnable pressedRunnable', source.index('buttons[1] = prevButton'))
end = source.index('private final Runnable backSeek', start)
actual = source[start:end].strip()
# Assert only previous press callback change. An optional pristine file supplies exact whole-file proof.
old_assignment = 'rewindingProgress = MediaController.getInstance().getPlayingMessageObject().audioProgress;'
new_assignment = 'rewindingProgress = messageObject.audioProgress;'
guard = '''                    MessageObject messageObject = MediaController.getInstance().getPlayingMessageObject();
                    if (messageObject == null) {
                        return;
                    }
'''
if len(sys.argv) > 2:
    inverse = source[:start] + source[start:end].replace(guard, '').replace(new_assignment, old_assignment) + source[end:]
    assert inverse == Path(sys.argv[2]).read_text(), 'unrelated source edits'

java = '''import java.util.ArrayList;
public class PreviousPressGuardTest {
  static class MessageObject { final float audioProgress; MessageObject(float p) {audioProgress=p;} }
  static class MediaController {
    static final MediaController instance = new MediaController();
    MessageObject current;
    int reads;
    int getPlaybackGeneration(){return 1;}
    boolean clearOnRead;
    static MediaController getInstance(){return instance;}
    MessageObject getPlayingMessageObject(){reads++; MessageObject result=current; if(clearOnRead)current=null;return result;}
  }
  static class AndroidUtilities {
    static final ArrayList<Runnable> pending=new ArrayList<>();
    static final ArrayList<Long> delays=new ArrayList<>();
    static void runOnUIThread(Runnable r,long delay){pending.add(r);delays.add(delay);}
    static void runOnUIThread(Runnable r){runOnUIThread(r,0);}
    static void clear(){pending.clear();delays.clear();}
  }
  MessageObject rewindTrack; int rewindGeneration; boolean pausedByPreviousRewind;
  boolean canContinuePreviousRewind(){return pressedCount>0 && MediaController.instance.current==rewindTrack;}
  void finishPreviousRewind(boolean restore){pressedCount=0;rewindTrack=null;rewindingState=0;rewindingProgress=-1;AndroidUtilities.clear();}
  boolean isDismissed(){return false;}
  boolean isAttachedToWindow(){return true;}
  int pressedCount, rewindingState;
  float rewindingProgress = -1;
  long lastTime;
  final Runnable backSeek = () -> {throw new AssertionError("unexpected actual media action");};
  ''' + actual + '''
  static int count;
  static void ok(boolean yes,String reason){count++;if(!yes)throw new AssertionError(reason);}
  static void clear(){AndroidUtilities.clear();MediaController.instance.current=null;MediaController.instance.reads=0;MediaController.instance.clearOnRead=false;}
  static void checkFirst(PreviousPressGuardTest p,float expected){
    ok(p.pressedCount==1,"count first press");
    ok(p.rewindingState==-1,"native rewind state");
    ok(Float.floatToRawIntBits(p.rewindingProgress)==Float.floatToRawIntBits(expected),"current message progress");
    ok(p.lastTime>0,"native clock initialized");
    ok(AndroidUtilities.pending.size()==2,"native callback count");
    ok(AndroidUtilities.pending.get(0)==p.pressedRunnable && AndroidUtilities.delays.get(0)==2000L,"native escalation delay");
    ok(AndroidUtilities.pending.get(1)==p.backSeek && AndroidUtilities.delays.get(1)==0L,"native immediate seek scheduled");
  }
  public static void main(String[] args){
    // Establish successful baseline before failure, then the real delayed-stop case.
    for(float progress:new float[]{0f,.125f,.6f,1f}){
      clear(); PreviousPressGuardTest p=new PreviousPressGuardTest();
      MediaController.instance.current=new MessageObject(progress);p.pressedRunnable.run();checkFirst(p,progress);
      ok(MediaController.instance.reads==1,"single snapshot");
      AndroidUtilities.clear();p.pressedRunnable.run();ok(p.pressedCount==2,"native second escalation");
      ok(p.rewindingState==-1 && p.rewindingProgress==progress,"second escalation does not change progress");
      ok(AndroidUtilities.pending.size()==1 && AndroidUtilities.pending.get(0)==p.pressedRunnable && AndroidUtilities.delays.get(0)==2000L,"second escalation delay");
      AndroidUtilities.clear();p.pressedRunnable.run();ok(p.pressedCount==3 && AndroidUtilities.pending.isEmpty(),"third escalation stops scheduling");
    }
    clear(); PreviousPressGuardTest p=new PreviousPressGuardTest();
    MediaController.instance.current=new MessageObject(.4f); // track existed on ACTION_DOWN
    AndroidUtilities.runOnUIThread(p.pressedRunnable,300);
    MediaController.instance.current=null; // playback stopped before callback delivery
    Runnable callback=AndroidUtilities.pending.get(0);AndroidUtilities.clear();callback.run();
    ok(p.pressedCount==0 && p.rewindingState==0 && p.rewindingProgress==-1 && p.lastTime==0,"null callback leaves untouched state");
    ok(AndroidUtilities.pending.isEmpty() && MediaController.instance.reads==1,"no work queued for absent player");
    // A later real press can act on a newly current track; progress must be from that track.
    clear();MediaController.instance.current=new MessageObject(.75f);p.pressedRunnable.run();checkFirst(p,.75f);
    clear();p.pressedRunnable.run();ok(p.pressedCount==0 && p.rewindingState==0 && p.rewindingProgress==-1,"absent active owner cancels old rewind bookkeeping");
    ok(AndroidUtilities.pending.isEmpty(),"no late escalation while stopped");
    clear();p=new PreviousPressGuardTest();MediaController.instance.current=new MessageObject(.33f);
    MediaController.instance.clearOnRead=true;p.pressedRunnable.run();checkFirst(p,.33f);ok(MediaController.instance.reads==1,"captured object used even if accessor subsequently changes");
    System.out.println("PASS "+count+" actual previous-button callback assertions; no media used");
  }
}
'''
with tempfile.TemporaryDirectory(prefix='prev-press-') as d:
    p=Path(d)/'PreviousPressGuardTest.java'
    p.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'),str(p)],check=True)
    subprocess.run(['java','-cp',d,'PreviousPressGuardTest'],check=True)
