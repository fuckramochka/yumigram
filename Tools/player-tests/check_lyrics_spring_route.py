#!/usr/bin/env python3
"""Exercise actual extracted native scroll methods with measured variable-height fake rows (no device)."""
from pathlib import Path
import os
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "TMessagesProj/src/main/java/org/telegram/ui/music"
source = (UI / "SyncedLyricsView.java").read_text()
def extract(signature):
    start = source.index(signature)
    end = source.index("{", start)+1
    depth=1
    while depth:
        depth += (source[end]=="{")-(source[end]=="}")
        end+=1
    return source[start:end]

names = ("private int readingOffset(", "private int readingError(", "private boolean advanceFollow(",
         "private void followLine(", "private void stopFollowing(")
methods="\n".join(extract(n) for n in names)
# Native route constraints retained separately; the scroll test executes the source above.
assert "LinearSmoothScroller" not in source
assert "offsetBar" not in source
assert "advanceFollow(seconds)" in extract("private void runMotionFrame(")
assert "motionFrame = this::runMotionFrame" in source
assert "if (!framePosted && onScreen())" in extract("private void requestMotionFrame(")
assert "postOnAnimation(motionFrame)" in extract("private void requestMotionFrame(")
assert "removeCallbacks(motionFrame)" in extract("private void stopMotion(")
assert "if (!onScreen() || !motionEnabled())" in extract("private void runMotionFrame(")
assert "SharedConfig.animationsEnabled()" in extract("private boolean motionEnabled(")
assert "!UiStyleManager.isReducedMotionEnabled()" in extract("private boolean motionEnabled(")
assert "ValueAnimator.areAnimatorsEnabled()" in extract("private boolean motionEnabled(")
assert "stopFollowing()" in extract("public boolean dispatchTouchEvent(")
assert "MotionEvent.ACTION_UP" in extract("public boolean dispatchTouchEvent(")
assert "MotionEvent.ACTION_CANCEL" in extract("public boolean dispatchTouchEvent(")
assert "followLine(active)" in extract("public boolean dispatchTouchEvent(")
assert "action == MotionEvent.ACTION_DOWN && !handled" in extract("public boolean dispatchTouchEvent(")
assert "getScrollState() == RecyclerView.SCROLL_STATE_IDLE" in extract("public boolean dispatchTouchEvent(")
assert "final MessageObject boundSong = song;" in extract("public void onBindViewHolder(")
assert extract("public void onBindViewHolder(").count("song != boundSong || holder.getAdapterPosition() != i") == 2
assert extract("public void onBindViewHolder(").count("i >= lines.size() || lines.get(i) != line") == 2
assert "seekToProgressMs(boundSong, targetMs)" in extract("public void onBindViewHolder(")
assert "stopFollowing()" in extract("public void onScrollStateChanged(")
assert "resume = SystemClock.elapsedRealtime() + 4000" in extract("public void onScrollStateChanged(")
assert "cancelForVisibility()" in extract("protected void onDetachedFromWindow(")
assert "stopMotion()" in extract("private void cancelForVisibility(")
assert "stopMotion()" in extract("void display(")
assert "if (resume > SystemClock.elapsedRealtime()) return;" in extract("void update(")
assert "!changed && resume == 0 && !followPending" in extract("void update(")
assert "followLine(Math.max(0, index))" in extract("void update(")
assert 'text.setPivotY(0f)' in source and 'text.setLayoutParams(new RecyclerView.LayoutParams(-1, -2))' in source
assert "RenderEffect.createBlurEffect" not in extract("private void applyMotion(")
assert "if (index != holder.blurIndex)" in extract("private void applyMotion(")
assert "holder.alpha.retarget" in extract("private void applyRowStyle(")
assert "holder.alpha.reset" in extract("private void applyRowStyle(")
assert "layout.scrollToPositionWithOffset(0, 0)" in extract("void display(")
assert "(int) (h * 0.48f)" in extract("protected void onSizeChanged(")
assert "current == song" in extract("boolean hasTimedLyricsFor(")
assert "library.setLyricsOffset(MusicLibraryController.key(song), value)" in extract("private void setOffset(")
assert "library.lyricsOffset(MusicLibraryController.key(song))" in extract("void display(")
assert "Math.max(-10000, Math.min(10000" in extract("void shiftLyricsOffset(")
fixture = """
package org.telegram.ui.music;
class RouteFixture {
    static int checks;
    static void check(boolean b,String m){ checks++; if(!b) throw new AssertionError(m); }
    static class View { final int pos; View(int p){pos=p;} }
    static class RecyclerView {
        static final int NO_POSITION=-1,SCROLL_STATE_IDLE=0;
        int y, max=10000, height=820, padding=28, state, scrollCalls,computes;
        boolean computing;
        int getHeight(){return height;}
        int getPaddingTop(){return padding;}
        int getScrollState(){return state;}
        boolean isComputingLayout(){computes++;return computing;}
        void scrollBy(int x,int dy){scrollCalls++; y=Math.max(0,Math.min(max,y+dy));}
    }
    class Layout {
        // Deliberately irregular row heights, e.g. 1/3/2 wrapped lines.
        int[] tops={0,46,360,447,700,1130,1183,1536,1900,2525};
        boolean absent, absentAfterScroll;
        int snapCalls,lastSnap=-1;
        View findViewByPosition(int p){return absent || absentAfterScroll && recycler.scrollCalls > 0 ? null : new View(p);}
        int getDecoratedTop(View v){return tops[v.pos]-recycler.y+recycler.padding;}
        void scrollToPositionWithOffset(int p,int offset){
            snapCalls++;lastSnap=p;
            recycler.y=Math.max(0, Math.min(recycler.max, tops[p]-offset));
        }
    }
    RecyclerView recycler=new RecyclerView();
    Layout layout=new Layout();
    LyricsSpring scrollSpring = new LyricsSpring(14,.45,2);
    boolean manualMode,pointerDown,followPending,motion=true,shown=true;
    double scrollRemainder;
    int scrollTarget=RecyclerView.NO_POSITION;
    int requests;
    boolean motionEnabled(){return motion;}
    boolean onScreen(){return shown;}
    void requestMotionFrame(){requests++;}
    METHODS
    void untilSettled(double dt){
        int n=0;
        while(scrollTarget!=RecyclerView.NO_POSITION && n++<1000) advanceFollow(dt);
        check(n<1000,"must stop and release frame loop");
    }
    public static void main(String[] args){
        for(int hz:new int[]{30,60,90,120,144}){
            RouteFixture f=new RouteFixture();
            f.followLine(2);
            check(f.requests==1 && f.layout.snapCalls==0,"attached row uses spring");
            int target=f.layout.tops[2]-f.readingOffset();
            int old=f.recycler.y;
            for(int n=0;n<hz && f.scrollTarget!=RecyclerView.NO_POSITION;n++){
                f.advanceFollow(1.0/hz);
                check(f.recycler.y>=old && f.recycler.y<=target,"smooth monotone initial anchor");
                old=f.recycler.y;
            }
            check(f.recycler.y==target && f.scrollTarget==-1,"exact settle and stops");
            // Three rapid line transitions with overlapping motion; retarget reuses velocity and measured anchor,
            // even though wrapping changes each next row's pixel distance.
            f.followLine(3);f.advanceFollow(.016);
            double v=f.scrollSpring.velocity();
            int before=f.recycler.y;
            f.followLine(4);
            check(f.recycler.y==before && f.scrollSpring.velocity()==v,"no retarget jump or restart");
            f.advanceFollow(.032);
            v=f.scrollSpring.velocity();before=f.recycler.y;
            f.followLine(5);
            check(f.recycler.y==before && f.scrollSpring.velocity()==v,"second retarget keeps momentum");
            f.untilSettled(1.0/hz);
            check(f.recycler.y==f.layout.tops[5]-f.readingOffset(),"latest target reached");
            f.followLine(4);f.advanceFollow(.033);
            f.followLine(3);f.untilSettled(1.0/hz);
            check(f.recycler.y==f.layout.tops[3]-f.readingOffset(),"reverse seek settles");
        }
        RouteFixture f=new RouteFixture();
        f.followLine(0);f.untilSettled(.016);
        check(f.recycler.y==0 && f.scrollTarget==-1,"top impossible reading anchor ends without loop");
        f.recycler.max=420;f.followLine(5);f.untilSettled(.016);
        check(f.recycler.y==420 && f.scrollTarget==-1,"bottom clamping ends without loop");
        f=new RouteFixture(); f.followLine(3);int before=f.recycler.y;f.manualMode=true;
        check(!f.advanceFollow(.016)&&f.scrollTarget==-1&&f.recycler.y==before,"manual drag cancels follow");
        f.manualMode=false;f.pointerDown=true;f.followLine(4);
        check(f.scrollTarget==-1&&f.followPending,"touch blocks follow and preserves retry");
        f.pointerDown=false;f.followLine(4);f.recycler.state=2;
        check(!f.advanceFollow(.016)&&f.scrollTarget==-1&&f.followPending,"native fling owns scroll, retries after idle");
        f.followLine(6);
        check(f.scrollTarget==-1&&f.followPending&&f.layout.snapCalls==0,"non-idle never snaps");
        f.recycler.state=0;f.recycler.computing=true;f.followLine(6);
        check(f.scrollTarget==-1&&f.followPending&&f.layout.snapCalls==0,"computing layout never snaps");
        f.recycler.computing=false;f.followLine(5);f.recycler.computing=true;before=f.recycler.y;
        check(f.advanceFollow(.016)&&f.recycler.y==before,"layout computation deferred");
        f.recycler.computing=false;f.layout.absent=true;
        check(!f.advanceFollow(.016)&&f.layout.snapCalls==1&&f.layout.lastSnap==5,
              "offscreen active anchor direct position no repeated layout");
        f=new RouteFixture();f.followLine(5);f.layout.absentAfterScroll=true;
        check(!f.advanceFollow(.016)&&f.layout.snapCalls==1&&f.layout.lastSnap==5,
              "row recycled during scroll reanchors target once");
        f=new RouteFixture();f.motion=false;f.followLine(6);
        check(f.layout.lastSnap==6&&f.requests==0&&f.scrollTarget==-1,"reduced motion immediate");
        f=new RouteFixture();f.shown=false;f.followLine(8);
        check(f.layout.lastSnap==8&&f.requests==0,"hidden no animation");
        f=new RouteFixture();f.followLine(3);f.advanceFollow(.2);
        check(f.scrollTarget==-1&&f.recycler.y==f.layout.tops[3]-f.readingOffset(),"long UI stall snaps once");
        System.out.println("Lyrics native scroll route: "+checks+" measured wrapping, retarget, settle & lifecycle assertions passed (synthetic RecyclerView)");
    }
}
""".replace("METHODS", methods)
with tempfile.TemporaryDirectory() as temp:
    file=Path(temp)/"RouteFixture.java"
    file.write_text(fixture)
    java=str(Path(os.environ["JAVA_HOME"])/"bin/java") if os.environ.get("JAVA_HOME") else "java"
    subprocess.run([java,"-m","jdk.compiler/com.sun.tools.javac.Main","-source","17","-target","17",
                    "-d",temp,str(file),str(UI/"LyricsSpring.java")],check=True)
    subprocess.run([java,"-cp",temp,"org.telegram.ui.music.RouteFixture"],check=True)
print("Lyrics native motion, reduced-motion, event ownership, hidden, offset & wrapping source wiring passed")
