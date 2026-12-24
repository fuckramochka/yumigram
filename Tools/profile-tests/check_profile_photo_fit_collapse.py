#!/usr/bin/env python3
"""Exercise actual fit-collapse dispatcher with deterministic view and layout fakes."""
from pathlib import Path
import subprocess
import tempfile
import sys

ROOT = Path(__file__).resolve().parents[2] if len(sys.argv) == 1 else Path(sys.argv[1])
UI = ROOT / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
src = UI.read_text() if len(sys.argv) == 1 else Path(sys.argv[2]).read_text()
FIT = ROOT / "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/ProfileV2PhotoFit.java"

def extract(signature):
    start = src.rindex(signature) if signature.startswith("public void onTransitionAnimationEnd") else src.index(signature)
    end = src.index("{", start) + 1
    depth = 1
    while depth:
        depth += (src[end] == "{") - (src[end] == "}")
        end += 1
    return src[start:end]

methods = "\n".join(extract(sig) for sig in (
    "private boolean shouldCollapseProfileV2PhotoForFit()",
    "private void scheduleProfileV2PhotoFitCollapse()",
    "private boolean canFitProfileV2ExpandedPhoto()",
))
assert "scheduleProfileV2PhotoFitCollapse();" in extract("protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec)") or "scheduleProfileV2PhotoFitCollapse();\n                boolean changed" in src
assert "scheduleProfileV2PhotoFitCollapse();" in extract("public void onTransitionAnimationEnd(boolean isOpen, boolean backward)")
assert "profileV2PhotoFitCollapsePending = null;" in extract("private void disposeAvatarExpandAnimator()")
assert "profileV2PhotoFitCollapsePending == listView" in extract("private void settleHeader(View firstRow, float velocityY)")
fixture = """
import java.util.*;
import org.telegram.messenger.yumigram.style.ProfileV2PhotoFit;
class FitCollapseCheck {
    static int checks;
    static void check(boolean value,String msg){checks++;if(!value)throw new AssertionError(msg);}
    static class View {
        int width=402,height=565,top=429;
        int getTop(){return top;}
        int getMeasuredWidth(){return width;}
        int getMeasuredHeight(){return height;}
    }
    static class RecyclerListView extends View {
        boolean attached=true;
        int stops,paddingTop=509;
        List<Runnable> posts=new ArrayList<>();
        boolean isAttachedToWindow(){return attached;}
        void post(Runnable r){posts.add(r);}
        int getPaddingTop(){return paddingTop;}
        void stopScroll(){stops++;}
        void run(){var messages=new ArrayList<>(posts);posts.clear();for(Runnable r:messages)r.run();}
    }
    static class LayoutManager {
        View first=new View();
        int moves,lastOffset;
        View findViewByPosition(int p){return first;}
        void scrollToPositionWithOffset(int row,int offset){check(row==0,"only first row");moves++;lastOffset=offset;}
    }
    static class AndroidUtilities {
        static boolean reader;
        static boolean isAccessibilityScreenReaderEnabled(){return reader;}
    }
    RecyclerListView listView=new RecyclerListView(),profileV2PhotoFitCollapsePending;
    View fragmentView=new View();
    LayoutManager layoutManager=new LayoutManager();
    int avatarExpandViewGeneration=1,extraHeight=429,layouts,fixes,unlock;
    boolean v2=true,fragmentOpened=true,openAnimationInProgress,transitionAnimationInProress,
        openingAvatar=true,allowPullingDown=true,isPulledDown=true,hasMusic,hasBalance;
    int dp(int v){return v;}
    int getHeaderExtraHeight(){return 280;}
    boolean isProfileV2User(){return v2;}
    void releaseAvatarExpansionScrollLock(){unlock++;}
    void needLayout(boolean a){
        check(isPulledDown,"existing lifecycle still sees transition");
        check(!openingAvatar&&!allowPullingDown,"disable reentry before collapse");
        layouts++;isPulledDown=false;
    }
    void fixLayout(){fixes++;}
    METHODS
    public static void main(String[] args){
        FitCollapseCheck c=new FitCollapseCheck();
        c.scheduleProfileV2PhotoFitCollapse();
        check(c.listView.posts.isEmpty(),"565 exactly fits 402+163");
        c.fragmentView.height=564;
        c.scheduleProfileV2PhotoFitCollapse();c.scheduleProfileV2PhotoFitCollapse();
        check(c.listView.posts.size()==1,"dedupe");
        c.listView.run();
        check(c.layoutManager.moves==1&&c.layoutManager.lastOffset==280-509,"collapsed target uses header and padding");
        check(c.extraHeight==280&&c.layouts==1&&c.unlock==1&&c.fixes==1&&c.listView.stops==1,"collapse and layout once");
        check(c.profileV2PhotoFitCollapsePending==null&&!c.isPulledDown,"state cleared");
        c.scheduleProfileV2PhotoFitCollapse();
        check(c.listView.posts.isEmpty(),"no repeated collapse");
        c=new FitCollapseCheck();c.fragmentView.height=540;c.scheduleProfileV2PhotoFitCollapse();
        c.fragmentView.height=600;c.listView.run();
        check(c.layouts==0&&c.profileV2PhotoFitCollapsePending==null,"recovered fit before callback");
        c=new FitCollapseCheck();c.fragmentView.height=540;c.openAnimationInProgress=true;
        c.scheduleProfileV2PhotoFitCollapse();check(c.listView.posts.isEmpty(),"do not interrupt opening");
        c.openAnimationInProgress=false;c.transitionAnimationInProress=true;
        c.scheduleProfileV2PhotoFitCollapse();check(c.listView.posts.isEmpty(),"do not interrupt fragment transition");
        c.transitionAnimationInProress=false;c.scheduleProfileV2PhotoFitCollapse();c.listView.run();
        check(c.layouts==1,"after transition collapse");
        c=new FitCollapseCheck();c.fragmentView.height=540;c.layoutManager.first.top=-16;
        c.scheduleProfileV2PhotoFitCollapse();c.listView.run();
        check(c.layoutManager.moves==0&&c.extraHeight==0,"already scrolled; preserve position");
        c=new FitCollapseCheck();c.fragmentView.height=540;c.layoutManager.first=null;
        c.scheduleProfileV2PhotoFitCollapse();c.listView.run();
        check(c.layoutManager.moves==0&&c.extraHeight==0,"row absent; preserve position");
        c=new FitCollapseCheck();c.fragmentView.height=540;c.scheduleProfileV2PhotoFitCollapse();
        RecyclerListView old=c.listView;c.listView=new RecyclerListView();c.avatarExpandViewGeneration++;
        c.scheduleProfileV2PhotoFitCollapse();old.run();
        check(c.layouts==0&&c.profileV2PhotoFitCollapsePending==c.listView,"old owner cannot clear newer pending callback");
        c.listView.run();check(c.layouts==1,"new owner collapses");
        c=new FitCollapseCheck();c.fragmentView.height=540;c.scheduleProfileV2PhotoFitCollapse();c.listView.attached=false;
        c.listView.run();check(c.layouts==0,"detached view does not collapse");
        c=new FitCollapseCheck();c.fragmentView.height=540;c.v2=false;c.scheduleProfileV2PhotoFitCollapse();
        check(c.listView.posts.isEmpty(),"legacy unchanged");
        c=new FitCollapseCheck();c.fragmentView.height=600;AndroidUtilities.reader=true;
        c.scheduleProfileV2PhotoFitCollapse();c.listView.run();
        check(c.layouts==1,"reader gate maintained on remeasure");
        AndroidUtilities.reader=false;
        PILL_CASES
        System.out.println("Profile photo fit collapse: "+checks+" assertions passed");
    }
}
""".replace("METHODS",methods).replace("PILL_CASES", """
        c=new FitCollapseCheck(); c.fragmentView.height=565;c.hasMusic=true;
        c.scheduleProfileV2PhotoFitCollapse();c.listView.run();
        check(c.layouts==1,"late music on short pane collapses");
        c=new FitCollapseCheck(); c.fragmentView.height=605;c.hasBalance=true;
        c.scheduleProfileV2PhotoFitCollapse();
        check(c.listView.posts.isEmpty(),"with 40dp pill, 605 exactly fits");
""" if "dp(hasMusic || hasBalance ? 40 : 0)" in methods else "")
with tempfile.TemporaryDirectory() as directory:
    path=Path(directory)
    test=path/"FitCollapseCheck.java"
    test.write_text(fixture)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",directory,str(test),str(FIT)],check=True)
    subprocess.run(["java","-cp",directory,"FitCollapseCheck"],check=True)
