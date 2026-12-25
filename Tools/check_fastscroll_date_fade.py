#!/usr/bin/env python3
"""Extract FastScroll's actual date visibility, timer and fade code.
The host uses synthetic clocks, draws and handler only; not Android rendering/FPS.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

REL = Path('TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java')
arg = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[1]
candidate = (arg if arg.is_file() else arg / REL).read_text()
def block(s, anchor, start=0):
    i = s.index(anchor, start)
    e = s.index('{', i) + 1
    depth = 1
    while depth:
        depth += (s[e] == '{') - (s[e] == '}')
        e += 1
    return s[i:e]

# Exact inverse edits permit independent comparison to the immutable O4/O3 blob.
start = candidate.index('public class FastScroll extends View')
show = block(candidate,'public void showFloatingDate()',start)
setter = block(candidate,'private void setFloatingDateVisible(boolean visible)',start)
update = block(candidate,'private void updateFloatingDateProgress()',start)
hide = block(candidate,'Runnable hideFloatingDateRunnable = new Runnable()',start)+';'
fields='        private float floatingDateTransitionStartProgress;\n        private long floatingDateTransitionStartTime;\n'
assert candidate.count(fields)==1
old_fade='''
            if (floatingDateVisible && floatingDateProgress != 1f) {
                floatingDateProgress += dt / 120.0f;
                if (floatingDateProgress > 1.0f) {
                    floatingDateProgress = 1.0f;
                }
                invalidate();
            } else if (!floatingDateVisible && floatingDateProgress != 0) {
                floatingDateProgress -= dt / 120.0f;
                if (floatingDateProgress < 0.0f) {
                    floatingDateProgress = 0.0f;
                }
                invalidate();
            }'''
old_show=show.replace('            setFloatingDateVisible(true);','''            if (!floatingDateVisible) {
                floatingDateVisible = true;
                invalidate();
            }''')
old_hide=hide.replace('                    setFloatingDateVisible(false);','''                    floatingDateVisible = false;
                    invalidate();''')
draw_start='''        protected void onDraw(Canvas canvas) {
            if (type == DATE_TYPE) {
                updateFloatingDateProgress();
            }
            int topPadding = usePadding'''
old_draw_start='''        protected void onDraw(Canvas canvas) {
            int topPadding = usePadding'''
assert candidate.count(draw_start)==1
assert candidate.index('updateFloatingDateProgress();',start)<candidate.index('float s = 0.7f + 0.3f * floatingDateProgress;',start)
assert candidate.count('replaceLayoutStartTime = SystemClock.elapsedRealtime();')==1
assert candidate.count('floatingDateVisible = visible;')==1
assert candidate.count('floatingDateVisible = true;')==0 and candidate.count('floatingDateVisible = false;')==0
tail_start=candidate.index('            long newTime = System.currentTimeMillis();',start)
tail_end=candidate.index('\n        }\n\n        @Override\n        public void layout',tail_start)
bubble=candidate[tail_start:tail_end]
expected_bubble=bubble+'\n'+old_fade
baseline=candidate.replace(fields,'').replace(show,old_show).replace(hide,old_hide).replace(draw_start,old_draw_start)
baseline=baseline.replace('        '+setter+'\n\n        '+update+'\n\n','')
baseline=baseline.replace(bubble,expected_bubble)
if len(sys.argv)>2:
    provided=Path(sys.argv[2]).resolve()
    assert baseline==(provided if provided.is_file() else provided/REL).read_text(),'non-fade source changed'
assert 'lastUpdateTime = newTime;' in bubble
assert 'replaceLayoutProgress' not in setter+update

java=r'''
import java.util.*;
class DateFadeCheck {
 static class SystemClock {static long t;static long elapsedRealtime(){return t;}}
 static class System {static long wall;static long currentTimeMillis(){return wall;}}
 static class AndroidUtilities {
  static final IdentityHashMap<Runnable,Long> queued=new IdentityHashMap<>();
  static void cancelRunOnUIThread(Runnable r){queued.remove(r);}
  static void runOnUIThread(Runnable r,int delay){queued.put(r,SystemClock.t+delay);}
  static void fire(Runnable r){queued.remove(r);r.run();}
 }
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void near(float a,float b,String why){ok(Math.abs(a-b)<.00002f,why+" "+a+" != "+b);}
 static void time(long monotonic,long wall){SystemClock.t=monotonic;System.wall=wall;}
 static void time(long t){time(t,t);}
 static class Model {
  static final int DATE_TYPE=1,LETTER_TYPE=0;
  int type=DATE_TYPE;
  boolean pressed,isMoving,floatingDateVisible,invalidated;
  float floatingDateProgress,bubbleProgress;
  Object letterLayout=new Object();
  long lastUpdateTime=1000L;
  void invalidate(){invalidated=true;}
 }
 static class Legacy extends Model {
  LEGACY_HIDE
  LEGACY_SHOW
  float draw(long t) {
   time(t);invalidated=false;
   float rendered=floatingDateProgress;
   LEGACY_TAIL
   return rendered;
  }
 }
 static class Candidate extends Model {
  CANDIDATE_FIELDS
  CANDIDATE_HIDE
  CANDIDATE_SHOW
  SETTER
  UPDATE
  float draw(long t){return draw(t,t);}
  float draw(long t,long wall){
   time(t,wall);invalidated=false;
   if(type==DATE_TYPE){updateFloatingDateProgress();}
   float rendered=floatingDateProgress;
   BUBBLE_TAIL
   return rendered;
  }
  long due(){return AndroidUtilities.queued.getOrDefault(hideFloatingDateRunnable,-1L);}
  void hide(){AndroidUtilities.fire(hideFloatingDateRunnable);}
 }
 static void finishAtRate(int hz,boolean show){
   AndroidUtilities.queued.clear();
   Legacy a=new Legacy();time(2000);a.floatingDateVisible=!show;a.floatingDateProgress=show?0f:1f;
   if(show)a.showFloatingDate();else AndroidUtilities.fire(a.hideFloatingDateRunnable);
   int oldFrames=0;float shown;
   do {shown=a.draw(2000+Math.round(oldFrames*1000.0/hz));oldFrames++;} while(a.invalidated&&oldFrames<25);
   near(shown,show?1f:0f,"legacy endpoint");
   ok(oldFrames==9&&a.lastUpdateTime==1000,"legacy bubble clock remains stale");
   Candidate c=new Candidate();time(2000);c.floatingDateVisible=!show;c.floatingDateProgress=show?0f:1f;
   if(show)c.showFloatingDate();else c.hide();
   int frames=0;long elapsed;
   float progress;
   do {
      elapsed=Math.round(frames*1000.0/hz);
      progress=c.draw(2000+elapsed);
      float expected=Math.min(1f,elapsed/120f);
      near(progress,show?expected:1f-expected,"date geometry samples elapsed clock");
      ok(c.invalidated==(elapsed<120),"wake only pending transition");
      frames++;
   } while(c.invalidated&&frames<30);
   ok(elapsed>=120&&elapsed<120+1000.0/hz+1,"terminal within first display frame after native duration");
   near(progress,show?1f:0f,"candidate terminal");
   ok(!c.invalidated,"terminal frame needs no redraw");
   near(c.draw(5000),show?1f:0f,"stable state");ok(!c.invalidated,"settled frame schedules nothing");
   java.lang.System.out.printf("%dHz %s old %.1fms candidate %dms (%d frames)%n",hz,show?"show":"hide",(oldFrames-1)*1000.0/hz,elapsed,frames);
 }
 public static void main(String[] args){
  for(int hz:new int[]{60,90,120}){finishAtRate(hz,true);finishAtRate(hz,false);}
  AndroidUtilities.queued.clear();
  Candidate c=new Candidate();time(10000);c.type=c.LETTER_TYPE;c.showFloatingDate();
  ok(!c.floatingDateVisible&&c.due()==-1&&!c.invalidated,"letter type never opens date chip");
  c.type=c.DATE_TYPE;c.showFloatingDate();
  ok(c.due()==12000&&c.floatingDateVisible,"original 2s show timer and target");
  long started=c.floatingDateTransitionStartTime;
  near(c.draw(10000),0,"initial same-time draw");
  near(c.draw(10037),37f/120,"initial running progress");
  for(int i=0;i<20;i++)near(c.draw(10037),37f/120,"duplicate timestamp");
  near(c.draw(10050,1),50f/120,"wall-clock rollback does not affect date");
  time(10055);c.showFloatingDate();
  ok(c.due()==12055&&c.floatingDateTransitionStartTime==started,"refresh hide deadline without restarting fade");
  near(c.draw(10120),1,"show settles exactly at120ms");ok(!c.invalidated,"terminal stable");
  time(12055);c.pressed=true;c.hide();
  ok(c.floatingDateVisible&&c.due()==16055,"pressed hide reschedules original 4s");
  time(16055);c.pressed=false;c.hide();
  ok(!c.floatingDateVisible&&c.due()==-1,"hide target set by timer");
  near(c.draw(16055),1,"hide reversal from visible");
  near(c.draw(16091),.7f,"hide midpoint");
  time(16091);c.showFloatingDate();
  near(c.draw(16091),.7f,"rapid reversal preserves displayed progress");
  near(c.draw(16109),.85f,"reversal rate");
  near(c.draw(16127),1,"remaining distance only");ok(!c.invalidated,"reversal settles");
  time(17000);c.hide();
  near(c.draw(17048),.6f,"partial hide");
  time(17048);c.showFloatingDate();
  near(c.draw(17060),.7f,"show from partial");
  time(17060);c.hide();
  near(c.draw(17060),.7f,"second reversal continuity");
  near(c.draw(19000),0,"hidden fade catches up");ok(!c.invalidated,"hidden terminal no wake");
  time(22000);c.showFloatingDate();
  near(c.draw(26000),1,"hidden show catches up");ok(!c.invalidated,"hidden complete no wake");
  // Existing per-frame letter/bubble stepping must not change or be reset by date logic.
  Legacy legacy=new Legacy();Candidate newer=new Candidate();
  for(int i=0;i<70;i++){
    long t=50000+i*13;
    legacy.type=newer.type=i<30?1:0;
    legacy.isMoving=newer.isMoving=i%19<9;
    legacy.draw(t);newer.draw(t);
    near(newer.bubbleProgress,legacy.bubbleProgress,"bubble stepping unchanged");
    ok(newer.lastUpdateTime==legacy.lastUpdateTime,"bubble clock unchanged");
  }
  java.lang.System.out.println("PASS "+checks+" exact date timing, visibility/timer, terminal geometry and native bubble checks");
 }
}
'''
for marker,value in [('LEGACY_HIDE',old_hide),('LEGACY_SHOW',old_show),('LEGACY_TAIL',expected_bubble),('CANDIDATE_FIELDS',fields),('CANDIDATE_HIDE',hide),('CANDIDATE_SHOW',show),('SETTER',setter),('UPDATE',update),('BUBBLE_TAIL',bubble)]:
    java=java.replace(marker,value)
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'DateFadeCheck.java'
    f.write_text(java)
    subprocess.run(['java',str(f)],check=True)
