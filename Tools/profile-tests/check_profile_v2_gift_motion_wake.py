#!/usr/bin/env python3
"""Execute actual ProfileGiftsView presence, scatter/fade spring and idle wake code.

The harness uses synthetic animation state; no image decoder, Android renderer,
profile data, live account or network. The real production snippets are compiled
in a small Java harness and run with 0/60fps/30fps clock steps. Source wiring
requires the actual preparation method to postInvalidateDelayed when needed.
"""
from pathlib import Path
import os
import sys
import tempfile
import subprocess

root = Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
path = root / 'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
body = path.read_text()

def between(text, a, b):
    start = text.index(a)
    return text[start:text.index(b, start)]

def method(text, sig):
    start = text.index(sig)
    end = text.index('{', start) + 1
    nesting = 1
    while nesting:
        nesting += (text[end] == '{') - (text[end] == '}')
        end += 1
    return text[start:end]

prepare = method(body, "private void prepareGiftFrames()")
finished_decl = between(prepare, "        ArrayList<Gift> finishedLeavingGifts",
                       "        for (int i = 0; i < gifts.size(); ++i)")
assert "finishedLeavingGifts = null" in finished_decl
loop = prepare.index("final Gift gift = gifts.get(i);")
presence = prepare[loop:prepare.index("            float scale = 1f;", loop)]
presence = presence[presence.index("\n"):]
# Capture the exact spring, fade and alpha equations, including branch resets.
scatter = between(prepare, "            if (reduceMotion) {\n                gift.scatter = photoScatter;",
                  "            final float dragScaleTarget")
suction = between(prepare, "            float giftSuctionFade = ",
                  "            float musicTilt = ")
helper = method(body, "private static boolean needsGiftPhotoReturnFrame(") if "private static boolean needsGiftPhotoReturnFrame(" in body else ""
assert "giftAnimationTime += orbitDt;" in prepare
assert "if (animateVisibleGifts && active && supportsProfileGiftOrbits() && isAttachedToWindow())" in prepare
assert "postInvalidateDelayed(34);" in prepare
assert "finishedLeavingGifts.add(gift)" in presence
assert "if (finishedLeavingGifts == null)" in presence
assert "finishedLeavingGifts = new ArrayList<>()" in presence
harness = r"""
import java.util.ArrayList;
class Check {
    static class Utilities {
        static float clamp01(float f) {return Math.max(0f,Math.min(1f,f));}
    }
    static class Gift {
        float presence, presenceVelocity, scatter, scatterVelocity, photoVanish;
        boolean leaving, scatterInitialized, photoVanishInitialized;
    }
    static class Step {
        boolean wake, removed;
        float alpha;
        Step(boolean wake, boolean removed, float alpha) {
            this.wake=wake; this.removed=removed; this.alpha=alpha;
        }
    }
    HELPER
    static Step frame(Gift gift, float orbitDt, boolean reduceMotion, int orbitRingIndex,
                      float photoScatter, boolean expandIsRising, float openingFade, float closedAlpha,
                      float suction, float actionBarProgress) {
        boolean animateVisibleGifts = false;
        FINISHED_DECL
        PRESENCE
        SCATTER
        final float sucked=suction; // synthetic zero-delay gift; 1 is fully sucked.
        SUCTION
        return new Step(animateVisibleGifts, finishedLeavingGifts != null && finishedLeavingGifts.contains(gift), alpha);
    }
    static Gift hidden() {
        Gift g=new Gift();
        g.presence=1f; g.scatter=1f; g.photoVanish=1f;
        g.scatterInitialized=g.photoVanishInitialized=true;
        return g;
    }
    static int cases, failed;
    static void expect(boolean condition, String reason) {
        cases++;
        if (!condition) { failed++; System.err.println("FAIL: "+reason); }
    }
    public static void main(String[] args) {
        float[] timeSteps={0f,1f/60f,1f/30f};
        for(int ring=0;ring<3;ring++) for(float dt : timeSteps) {
            Gift g=hidden();
            Step a=frame(g,dt,false,ring,0f,false,0f,1f,0f,0f);
            expect(a.alpha > .01f || a.wake,
                "hidden-to-closed first frame must request next draw (ring="+ring+", dt="+dt+")");
            // Emulate the actual wake gate: absent external input, next frame only
            // occurs when preparation schedules it.
            int draws=0;
            while(a.wake && a.alpha<=.01f && draws<60) {
                a=frame(g,dt==0f?1f/30f:dt,false,ring,0f,false,0f,1f,0f,0f);
                draws++;
            }
            expect(a.alpha>.01f && draws<60,"gift must reappear without unrelated invalidation");
            // Reduced motion must not rely on a subsequent idle frame to settle.
            Gift fresh=new Gift();
            Step first=frame(fresh,dt,true,ring,0f,false,0f,1f,0f,0f);
            expect(fresh.presence==1f && fresh.presenceVelocity==0f && !first.removed && !first.wake,
                "reduced-motion fresh gift starts fully present at any dt");
            fresh.leaving=true; fresh.presence=.72f; fresh.presenceVelocity=.31f;
            Step last=frame(fresh,dt,true,ring,0f,false,0f,1f,0f,0f);
            expect(last.removed && fresh.presence==0f && fresh.presenceVelocity==0f && !last.wake,
                "reduced-motion removal is terminal immediately");
            Gift normal = new Gift();
            Step n=frame(normal,dt,false,ring,0f,false,0f,1f,0f,0f);
            expect(normal.presence < 1f && n.wake && !n.removed,
                "ordinary presence animation remains active");
            Gift switched=hidden(); switched.scatter=.9f; switched.photoVanish=1f;
            Step reduced=frame(switched,dt,true,ring,0f,false,0f,1f,0f,0f);
            expect(switched.scatter==0f && switched.photoVanish==0f && reduced.alpha==1f && !reduced.wake,
                "reduced-motion return is immediate and does not post decorative frame");
            // Hidden/open/suction/action mode must not wake indefinitely.
            Gift open=hidden();
            expect(!frame(open,dt,false,ring,1f,true,1f,1f,0f,0f).wake,"fully scattered opening idle");
            Gift noHeader=hidden();
            expect(!frame(noHeader,dt,false,ring,0f,false,0f,0f,0f,0f).wake,"closed header idle");
            Gift action=hidden();
            expect(!frame(action,dt,false,ring,0f,false,0f,1f,0f,1f).wake,"action mode idle");
            Gift sucked=hidden();
            expect(!frame(sucked,dt,false,ring,0f,false,0f,1f,1f,0f).wake,"fully sucked idle");
            Gift settled=hidden(); settled.scatter=.7f;
            expect(!frame(settled,dt,false,ring,.7f,false,0f,1f,0f,0f).wake,"settled invisible target idle");
        }
        if(failed>0) throw new AssertionError(failed+" failures of "+cases+" gift motion cases");
        System.out.println("PASS: "+cases+" actual extracted gift motion wake/presence cases");
    }
}
""".replace("HELPER",helper).replace("FINISHED_DECL",finished_decl).replace("PRESENCE",presence).replace("SCATTER",scatter).replace("SUCTION",suction)
with tempfile.TemporaryDirectory() as d:
    p=Path(d)/'Check.java'
    p.write_text(harness)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(p)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
