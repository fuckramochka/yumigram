#!/usr/bin/env python3
"""Execute production timer refresh/stop/resume callbacks with a deterministic host queue."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root/"TMessagesProj/src/main/java/org/telegram/ui/YumiPlayerSettingsActivity.java").read_text()
def block(needle):
    start=source.index(needle)
    opening=source.index("{",start)
    depth=1
    for i in range(opening+1,len(source)):
        depth+=(source[i]=="{")-(source[i]=="}")
        if depth==0:return source[start:i+1]
    raise AssertionError(needle)

assert "syncSleepTimerTick();" in block("private void showSleepTimerOptions(")
assert "syncSleepTimerTick();" in block("private void showCustomSleepTimer(")
assert "stopSleepTimerTick();" in block("public void onFragmentDestroy(")
assert "YumiPlayerController.getSleepTimerRemainingMinutes()" in block("protected void fillItems(")
assert "timerHandler.postDelayed(timerTick, 15_000L)" in block("private void syncSleepTimerTick(")
assert source.count("timerHandler.postDelayed(")==1

with tempfile.TemporaryDirectory(prefix="yumior-timer-tick-") as temp:
    path=Path(temp)
    java=path/"Test.java"
    java.write_text("""
import java.util.*;
class Base {
 boolean paused=true, isFinished;
 boolean isPaused(){return paused;}
 public void onResume(){paused=false;}
 public void onPause(){paused=true;}
}
class Handler {
 long now, deadline; Runnable queued; boolean accept=true; int posts;
 boolean postDelayed(Runnable r,long delay){
   if(!accept)return false;
   if(queued!=null)throw new AssertionError("duplicate pending tick");
   queued=r;deadline=now+delay;posts++;return true;
 }
 void removeCallbacks(Runnable r){if(queued==r)queued=null;}
 void advance(long delta){
   long end=now+delta;
   while(queued!=null&&deadline<=end){
     now=deadline;Runnable work=queued;queued=null;work.run();
   }
   now=end;
 }
}
class YumiPlayerController {
 static boolean active;
 static Runnable refresh;
 static boolean isSleepTimerActive(){return active;}
 static void listen(Runnable r){refresh=r;}
 static void unlisten(Runnable r){if(refresh==r)refresh=null;}
}
public class Test extends Base {
 Object equalizerView;
 boolean pageOwner=true;
 boolean matchesPlayerPageOwner(){return pageOwner;}
 int updates; final Handler timerHandler=new Handler();
 void updateList(){updates++;}
 private boolean timerTickPending;
""" + block("private final Runnable refresh =") + ";\n" +
          block("private final Runnable timerTick =") + ";\n" +
          block("private void stopSleepTimerTick(") + "\n" +
          block("private void syncSleepTimerTick(") + "\n" +
          block("@Override public void onResume(") + "\n" +
          block("@Override public void onPause(") + """
 static int checked;
 static void check(boolean test,String message){if(!test)throw new AssertionError(message);checked++;}
 public static void main(String[] args) {
  Test t=new Test();
  t.onResume();check(t.timerHandler.queued==null,"inactive resume");
  YumiPlayerController.active=true;
  t.syncSleepTimerTick(); check(t.timerTickPending&&t.timerHandler.queued==t.timerTick,"start from inactive");
  long deadline=t.timerHandler.deadline;
  for(int i=0;i<50;i++){
   t.timerHandler.advance(100);t.refresh.run();t.syncSleepTimerTick();
   check(t.timerHandler.deadline==deadline&&t.timerHandler.posts==1,"events cannot delay first tick");
  }
  int before=t.updates;
  t.timerHandler.advance(10000);
  check(t.updates==before+1,"first one genuine tick");
  check(t.timerTickPending&&t.timerHandler.deadline==30000,"rearmed once");
  before=t.updates;t.timerHandler.advance(30000);
  check(t.updates==before+2,"periodic updates continue");
  YumiPlayerController.active=false;t.syncSleepTimerTick();
  check(t.timerHandler.queued==null&&!t.timerTickPending,"cancel clears");
  before=t.updates;t.timerHandler.advance(30000);
  check(t.updates==before,"no canceled tick");
  YumiPlayerController.active=true;t.refresh.run();
  check(t.timerTickPending,"controller notification alone re-arms");
  t.onPause();check(!t.timerTickPending&&t.timerHandler.queued==null,"pause clears");
  before=t.updates;t.timerTick.run();
  check(t.updates==before&&!t.timerTickPending,"stale queued callback cannot render paused page");
  t.onResume();check(t.timerTickPending,"resume active timer");
  YumiPlayerController.active=false;before=t.updates;
  t.timerHandler.advance(15000);check(t.updates==before+1&&!t.timerTickPending,"expiry gets final label");
  YumiPlayerController.active=true;t.timerHandler.accept=false;t.syncSleepTimerTick();
  check(!t.timerTickPending&&t.timerHandler.queued==null,"rejected post not pending");
  t.timerHandler.accept=true;t.syncSleepTimerTick();check(t.timerTickPending,"next event can retry");
  t.pageOwner=false;before=t.updates;t.timerHandler.advance(15000);
  check(t.updates==before&&!t.timerTickPending,"stale page owner never renews");
  t.refresh.run();check(t.updates==before,"retired controller refresh is a no-op");
  t.onPause();t.onResume();check(!t.timerTickPending&&YumiPlayerController.refresh==null,"retired resume never registers timer listener");
  t.pageOwner=true;t.onPause();t.onResume();check(t.timerTickPending,"original active owner can resume");
  t.isFinished=true;before=t.updates;t.timerHandler.advance(15000);
  check(t.updates==before&&!t.timerTickPending,"finished page never renews");
  System.out.println(checked+" production timer callback scenarios passed");
 }
}
""")
    subprocess.run(["javac","-d",str(path),str(java)],check=True)
    subprocess.run(["java","-cp",str(path),"Test"],check=True)
print("Actual preset/custom/cancel and fragment-destroy source routes passed")
