#!/usr/bin/env python3
"""Compile exact fast-scroll date progression/geometry source against fake clock.
No actual Android view, device, or FPS measurement. Real source arithmetic only.
"""
from pathlib import Path
import os
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
P = Path("TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java")
candidate = (ROOT / P).read_text()
width = 'float width = replaceLayoutProgress * letterLayout.getWidth() + fromWidth * (1f - replaceLayoutProgress);'
assert candidate.count(width) == 1

def block(s, start):
    i = s.index(start)
    end = s.index('{', i) + 1
    braces = 1
    while braces:
        braces += (s[end] == '{') - (s[end] == '}')
        end += 1
    return s[i:end]

# Exact former source block (before O2); optional frozen baseline below verifies it.
before = '''if (replaceLayoutProgress != 1f) {
                        replaceLayoutProgress += 16f / 150f;
                        if (replaceLayoutProgress > 1f) {
                            replaceLayoutProgress = 1f;
                        } else {
                            invalidate();
                        }
                    }'''
after = block(candidate, 'if (replaceLayoutProgress != 1f) {\n                        replaceLayoutProgress = Math.min')
assert candidate.index(after) < candidate.index(width)
reset_before='replaceLayoutProgress = 0f;'
reset_after='replaceLayoutProgress = 0f;\n                                    replaceLayoutStartTime = SystemClock.elapsedRealtime();'
assert candidate.count(reset_after) == 1

# Reverse only the approved source edits. Everything including date and letter gestures,
# bubble/date fades, visibility, paint/layout/canvas operations and O1-adjacent code remains identical.
marker='''                    // Use elapsed time, not the number of draws (refresh rate or glass captures).
                    // Sample before the background width and text so the terminal frame agrees.
                    '''
back=candidate.replace(marker+after+'\n','').replace(reset_after, reset_before).replace('        private long replaceLayoutStartTime;\n','')
text_layout='                    if (replaceLayoutProgress != 1f) {\n                        canvas.save();'
assert back.count(text_layout)==1
back=back.replace(text_layout, '                    '+before+'\n\n'+text_layout)
old=back
assert old.count(width) == old.count(reset_before) == 1
assert old.index(width) < old.index(before)
if len(sys.argv)>1:
    assert old==Path(sys.argv[1]).read_text(), "inverse differs from exact frozen original"

java='''public class FastScrollDateTest {
    static class SystemClock {
        static long time;
        static long elapsedRealtime(){return time;}
    }
    static class Layout {
        int width;
        Layout(int w){width=w;}
        int getWidth(){return width;}
    }
    static class Model {
        float replaceLayoutProgress=1f;
        long replaceLayoutStartTime;
        Layout letterLayout = new Layout(100);
        float fromWidth=100f;
        boolean invalidated;
        int invalidations;
        void invalidate(){invalidated=true;invalidations++;}
        void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    }
    static class Old extends Model {
        void replace(int w){
            fromWidth=letterLayout.getWidth();
            letterLayout=new Layout(w);
            '''+reset_before+'''
        }
        float draw(long time){
            SystemClock.time=time;invalidated=false;
            '''+width+'\n'+before+'''
            return width;
        }
    }
    static class Candidate extends Model {
        void replace(long t,int w){
            SystemClock.time=t;
            fromWidth=letterLayout.getWidth();
            letterLayout=new Layout(w);
            '''+reset_after+'''
        }
        float draw(long t){
            SystemClock.time=t;invalidated=false;
            '''+after+'\n'+width+'''
            return width;
        }
    }
    static int checks;
    static void ok(boolean good,String why){checks++; if(!good)throw new AssertionError(why);}
    static void near(float a,float b,String why){ok(Math.abs(a-b)<0.0002f,why+" "+a+" != "+b);}
    public static void main(String[] args){
        for(int rate:new int[]{60,90,120}){
            Old old=new Old();old.replace(200);
            float drawn=0;int oldFrames=0;
            do {drawn=old.draw(5000+Math.round(oldFrames*1000.0/rate));oldFrames++;} while(old.invalidated);
            near(drawn,196,"baseline stale terminal width");
            ok(oldFrames==10,"baseline frames");
            Candidate c=new Candidate();
            c.replace(5000,200);
            long elapsed=-1;int frames=0;
            do {
                elapsed=Math.round(frames*1000.0/rate);
                drawn=c.draw(5000+elapsed);
                near(c.replaceLayoutProgress,Math.min(1f,elapsed/150f),"same elapsed progress "+rate);
                near(drawn,100f+100f*Math.min(1f,elapsed/150f),"width matches text progress");
                ok(c.invalidated==(elapsed<150),"invalidations only while active");
                frames++;
            } while(c.invalidated);
            ok(elapsed>=150 && elapsed<=150+1000/rate+1,"native 150ms duration plus one display frame");
            near(drawn,200,"terminal width");
            ok(!c.invalidated,"no extra draw on completed frame");
            int prev=c.invalidations;
            near(c.draw(9000),200,"settled subsequent draw");
            ok(prev==c.invalidations,"settled draw schedules nothing");
            System.out.printf("%d Hz old finishes %.0fms; candidate first terminal frame %dms, width %.1f, frames %d%n",rate,(oldFrames-1)*1000.0/rate,elapsed,drawn,frames);
        }
        Candidate c=new Candidate();
        near(c.draw(800),100,"initial idle width");
        ok(!c.invalidated,"initial idle no wake");
        c.replace(1000,200);
        near(c.draw(1000),100,"same-time initial frame");
        near(c.draw(1000),100,"duplicate uptime initial frame no advance");
        float w=c.draw(1047);
        for(int i=0;i<20;i++)near(c.draw(1047),w,"duplicate uptime must not accelerate");
        near(w,100+100*47/150f,"continuous midpoint");
        near(c.draw(1150),200,"exact terminal");
        ok(!c.invalidated,"terminal no wake");
        c.replace(2000,80);
        near(c.draw(2040),200+(80-200)*40/150f,"decreasing interpolation");
        c.replace(2040,250);
        near(c.draw(2040),80,"rapid replacement starts from previous logical layout width, as stock");
        near(c.draw(2065),80+(250-80)*25/150f,"rapid replacement new clock");
        near(c.draw(2200),250,"rapid replacement terminal");
        ok(!c.invalidated,"rapid replacement settled");
        c.replace(3000,120);
        // No invocation while the date is hidden. The first visible draw catches up.
        near(c.draw(9000),120,"hidden-to-visible completes stale transition");
        ok(!c.invalidated,"hidden elapsed completion schedules nothing");
        c.replace(10000,140);
        near(c.draw(10000),120,"next replacement clean start");
        near(c.draw(10150),140,"next replacement terminal");
        ok(!c.invalidated,"next replacement settles");
        System.out.println("PASS "+checks+" checks, exact source progress/width and unchanged remaining source");
    }
}
'''
with tempfile.TemporaryDirectory(prefix="fastscroll-date-") as directory:
    directory=Path(directory)
    f=directory/"FastScrollDateTest.java"
    f.write_text(java)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",str(directory),str(f)],check=True)
    subprocess.run(["java","-cp",str(directory),"FastScrollDateTest"],check=True)
