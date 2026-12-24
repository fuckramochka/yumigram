#!/usr/bin/env python3
"""Actual V2 parent gift-state route and gift setters; synthetic animation only."""
from pathlib import Path
import subprocess, sys, tempfile

root=Path(__file__).resolve().parents[2]
ui=Path(sys.argv[1]) if len(sys.argv)>1 else root/"TMessagesProj/src/main/java/org/telegram/ui"
p=(ui/"ProfileActivity.java").read_text()
g=(ui/"Stars/ProfileGiftsView.java").read_text()

def block(src,start):
    i=src.index("{",start)+1
    depth=1
    while depth:
        depth+=(src[i]=="{")-(src[i]=="}")
        i+=1
    return src[start:i]

def method(src,sig):
    i=src.find(sig)
    return block(src,i) if i>=0 else ""

back=method(p,"private void backwardAnimationLayout()")
zero=block(back,back.index("if (backwardDiff <= 0)"))
route=block(back,back.index("if (giftsView != null)"))
normal=block(p,p.index("if (giftsView != null) {\n                    if (isProfileV2User()) {\n                        giftsView.setProfileScroll(getProfileV2Scroll());"))
methods="\n".join(method(g,s) for s in (
    "public void setExpandProgress(", "public void setCollapseProgress(",
    "public void setProfileV2BackwardProgress(", "public void setProfileV2CollapseProgress("))
prep=method(g,"private void prepareGiftFrames()")
start=prep.index("float photoScatter =")
end=prep.index("float openingFade =",start)
scatter=prep[start:end]

harness=r'''
class GiftBackwardCheck {
    static class Utilities {static float clamp01(float f){return Math.max(0f,Math.min(1f,f));}}
    static class AndroidUtilities {static float lerp(float a,float b,float f){return a+(b-a)*f;}}
    static class ProfileGiftsView {
        boolean isOpening,expandIsRising;
        float expandProgress,collapseProgress,previousExpandProgress;
        int notices,cancels,invalidations;
        void notifyMusicGrooveChanged(){notices++;}
        // Gesture behavior itself is independently checked by the lifecycle fixture.
        void cancelProfileGiftGestureIfHidden(){cancels++;}
        void invalidate(){invalidations++;}
        void setProfileScroll(float value){}
        METHODS
        float scattering(){SCATTER return photoScatter;}
    }
    ProfileGiftsView giftsView=new ProfileGiftsView();
    float[] backwardInitialValues=new float[14];
    boolean v2=true,openAnimationInProgress;
    float pullUpProgress,diff;
    boolean isProfileV2User(){return v2;}
    float getProfileV2Scroll(){return 0f;}
    void capture(float expand,float collapse) {
        giftsView.setExpandProgress(expand);
        giftsView.setCollapseProgress(.3f+.7f*collapse,false);
        backwardInitialValues[4]=giftsView.expandProgress;
        backwardInitialValues[5]=giftsView.collapseProgress;
    }
    void closeFrame(float backwardDiff){
        ZERO
        float backwardDiffHalf=(backwardDiff-.5f)/.5f;
        ROUTE
    }
    void normalFrame(float progress,boolean opening){
        openAnimationInProgress=opening;
        pullUpProgress=1f-progress;
        diff=progress;
        NORMAL
    }
    static int count;
    static void check(boolean v,String label){count++;if(!v)throw new AssertionError(label);}
    static void near(float a,float b,String label){check(Math.abs(a-b)<.00002f,label+": "+a+" != "+b);}
    public static void main(String[] args){
        GiftBackwardCheck f=new GiftBackwardCheck();
        f.capture(.3f,.8f);
        f.closeFrame(.875f);
        near(f.giftsView.expandProgress,.225f,"partially collapsed photo");
        check(!f.giftsView.expandIsRising,"backward close must use falling-photo scatter, not stale rising");
        near(f.giftsView.previousExpandProgress,.225f,"direction bookkeeping");
        float q=Utilities.clamp01((.225f-.05f)/.55f);
        near(f.giftsView.scattering(),q*q*(3f-2f*q),"actual returning-photo scatter curve");
        near(f.giftsView.collapseProgress,f.backwardInitialValues[5]*.875f,"already-normalized collapse");
        f.closeFrame(.25f);
        near(f.giftsView.expandProgress,0f,"negative half-progress clamped");
        f.closeFrame(.75f);
        near(f.giftsView.expandProgress,.15f,"canceled reverse resumes captured progress");
        check(f.giftsView.expandIsRising,"reverse changes scatter direction");
        f.closeFrame(1f);
        near(f.giftsView.expandProgress,.3f,"reverse endpoint");
        near(f.giftsView.collapseProgress,f.backwardInitialValues[5],"reverse collapse endpoint");
        int n=f.giftsView.invalidations;
        f.closeFrame(1f);
        check(f.giftsView.invalidations==n,"identical backward values do not redraw");
        f.closeFrame(0f);
        near(f.giftsView.expandProgress,0f,"terminal expansion");
        near(f.giftsView.collapseProgress,0f,"terminal collapse");
        check(f.giftsView.isOpening&&f.giftsView.cancels>0,"terminal state invokes gesture gate");
        f.normalFrame(1f,false);
        near(f.giftsView.collapseProgress,1f,"resume normal header");
        check(!f.giftsView.isOpening,"resume normal suction mode");
        // Opening-mode change must wake frames even when normalized collapse is unchanged.
        f.normalFrame(.8f,true);
        n=f.giftsView.invalidations;
        int before=f.giftsView.notices;
        f.normalFrame(.8f,false);
        check(!f.giftsView.isOpening&&f.giftsView.invalidations==n+1&&f.giftsView.notices==before+1,"mode-only redraw on return");
        n=f.giftsView.invalidations;
        f.normalFrame(.8f,false);
        check(f.giftsView.invalidations==n,"unchanged normal V2 frame");
        // Legacy parent preserves its previous raw path (no gift behavior changes).
        f=new GiftBackwardCheck();f.v2=false;f.capture(.3f,.8f);
        f.closeFrame(.25f);
        near(f.giftsView.expandProgress,-.15f,"legacy raw half fraction preserved");
        near(f.giftsView.collapseProgress,f.backwardInitialValues[5]*.25f,"legacy collapse preserved");
        n=f.giftsView.invalidations;f.closeFrame(0);
        check(f.giftsView.invalidations==n,"legacy terminal bypass preserved");
        // Sweep partial-photo states, closing and reversing without extrapolation.
        for(int e=0;e<=10;e++)for(int c=0;c<=10;c++){
            f=new GiftBackwardCheck();f.capture(e/10f,c/10f);
            for(int direction=0;direction<=1;direction++)for(int k=0;k<=20;k++){
                float progress=(direction==0?20-k:k)/20f;
                float previous=f.giftsView.expandProgress;
                f.closeFrame(progress);
                float expected=f.backwardInitialValues[4]*Utilities.clamp01((progress-.5f)/.5f);
                near(f.giftsView.expandProgress,expected,"sweep finite clamped expand");
                near(f.giftsView.collapseProgress,f.backwardInitialValues[5]*progress,"sweep raw collapse");
                if(previous!=f.giftsView.expandProgress)check(f.giftsView.expandIsRising==(f.giftsView.expandProgress>previous),"sweep direction");
            }
        }
        System.out.println("PASS: "+count+" source-extracted gift backward progress and caller cases");
    }
}
'''.replace("METHODS",methods).replace("SCATTER",scatter).replace("ZERO",zero).replace("ROUTE",route).replace("NORMAL",normal)
with tempfile.TemporaryDirectory() as out:
    target=Path(out)/"GiftBackwardCheck.java"
    target.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,str(target)],check=True)
    subprocess.run(["java","-cp",out,"GiftBackwardCheck"],check=True)
