#!/usr/bin/env python3
"""Late USER_V2 name-wrap adjustment uses the exact normal-rest list anchor."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
p = (root / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
def method(signature):
    start = p.index(signature)
    end = p.index("{", start) + 1
    depth = 1
    while depth:
        depth += (p[end] == "{") - (p[end] == "}")
        end += 1
    return p[start:end]

profile = method("private void updateProfileData(boolean reload)")
assert "nameTextView.setText(newString);" in profile
assert "profileStatusText = newString2;" in profile
# The ordinary portrait padding is independent of the normal header height;
# the existing measure route reapplies savedScrollOffset when invalidated.
assert "paddingTop = listView.getMeasuredWidth() + getPhotoActionsExtraHeight();" in p
assert "else if (invalidateScroll || currentPaddingTop != paddingTop)" in p
assert "layoutManager.scrollToPositionWithOffset(savedScrollPosition, savedScrollOffset - paddingTop);" in p
i = p.index("else if (invalidateScroll || currentPaddingTop != paddingTop)")
j = p.index("{", i) + 1
depth = 1
while depth:
    depth += (p[j] == "{") - (p[j] == "}")
    j += 1
measure_anchor = p[i+5:j]  # start at actual if branch
i=p.index("finishProfileV2MediaEntryIfPinned();",j)
j=p.index("\n            }",i)
layout_tail=p[i:j]

methods = method("private int getHeaderExtraHeight()")
capture = ""
reconcile = ""
dispatch = ""
if "captureProfileV2NameRestHeader" in p:
    methods += method("private boolean canReanchorProfileV2NameRest(")
    methods += method("private int captureProfileV2NameRestHeader(")
    methods += method("private void reconcileProfileV2NameRest(")
    start = profile.index("final RecyclerListView nameRestList = listView;")
    end = profile.index("nameTextView.setYumigramBadgeUser(user.id);", start)
    capture = profile[start:end].rsplit("{", 1)[0]
    start = profile.index("reconcileProfileV2NameRest(nameRestList")
    end = profile.index(";", start) + 1
    reconcile = profile[start:end]
    assert profile.index("nameTextView.setText(newString);") < start < profile.index("updateOnlineText(true);")
    dispatch = method("public boolean dispatchTouchEvent(MotionEvent ev)")
    assert "profileV2NameRestTouchActive = true;" in dispatch
    assert "profileV2NameRestTouchActive = false;" in dispatch
    assert "finally" in dispatch

harness = '''
class NameRestCheck {
    static class View {
        static final int VISIBLE=0;
        int top=200;
        boolean attached=true;
        Object parent;
        int getTop(){return top;}
        Object getParent(){return parent;}
        boolean isAttachedToWindow(){return attached;}
        void requestLayout(){}
    }
    static class MotionEvent {
        static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_CANCEL=3;
        int action;
        MotionEvent(int action){this.action=action;}
        static MotionEvent obtain(MotionEvent ev){return new MotionEvent(ev.action);}
        void setAction(int a){action=a;}
        void recycle(){}
        float getX(){return 0;}
        float getY(){return 0;}
        int getActionMasked(){return action;}
    }
    static class Frame extends View {
        boolean handles=true;
        public boolean dispatchTouchEvent(MotionEvent ev){return handles;}
    }
    static class Pinch {
        boolean overlay;
        boolean isInOverlayMode(){return overlay;}
        boolean onTouchEvent(MotionEvent ev){return true;}
    }
    static class SharedMedia {
        boolean fast,pinch;
        boolean isInFastScroll(){return fast;}
        boolean isPinnedToTop(){return fast;}
        boolean dispatchFastScrollEvent(MotionEvent ev){return true;}
        boolean checkPinchToZoom(MotionEvent ev){return pinch;}
    }
    static class TelegramProfileGiftsView {
        boolean spins, spinning;
        boolean isSpinning(){return spinning;}
        boolean onSpinTouchEvent(MotionEvent ev,float x,float y){if (!spins)return false;spinning=ev.action!=MotionEvent.ACTION_UP&&ev.action!=MotionEvent.ACTION_CANCEL;return true;}
    }
    TelegramProfileGiftsView giftsView;
    float[] giftsOffset = {0,0};
    void getGiftsViewOffset(float[] out){}
    Pinch pinchToZoomHelper=new Pinch();
    SharedMedia sharedMediaLayout=new SharedMedia();
    class RootView extends Frame {
        DISPATCH
    }
    static class RecyclerView {static final int SCROLL_STATE_IDLE=0;}
    static class RecyclerListView extends View {
        static final int SCROLL_STATE_IDLE=0;
        boolean attached=true, computing=false, inLayout=false, scrollingByUser=false,pendingAdapterUpdates=false;
        int state=0, visibility=VISIBLE, position=0;
        int getScrollState(){return state;}
        int getVisibility(){return visibility;}
        boolean isComputingLayout(){return computing;}
        boolean isInLayout(){return inLayout;}
        boolean hasPendingAdapterUpdates(){return pendingAdapterUpdates;}
        boolean isAttachedToWindow(){return attached;}
        int getChildAdapterPosition(View view){return position;}
        int getPaddingTop(){return 500;}
    }
    static class LayoutManager {
        View row=new View();
        int offset=999, calls=0;
        View findViewByPosition(int position){return row;}
        void scrollToPositionWithOffset(int position,int offset){this.offset=offset;calls++;}
    }
    static class Config { long owner=1; long getClientUserId(){return owner;} }
    Config config=new Config();
    Config getUserConfig(){return config;}
    RecyclerListView listView=new RecyclerListView();
    LayoutManager layoutManager=new LayoutManager();
    View fragmentView=new View();
    boolean v2=true, paused, fullyVisible=true, fragmentOpened=true, firstLayout,
            profileV2NameRestTouchActive, searchMode, isPulledDown, openingAvatar,
            mediaHeaderVisible, openAnimationInProgress, transitionAnimationInProress,
            savedScrollToSharedMedia, invalidateScroll,allowPullingDown;
    Object searchViewTransition;
    static class Animator {boolean running;boolean isRunning(){return running;}}
    Animator expandAnimator;
    int savedScrollPosition=-1,savedScrollOffset, currentAccount, nameExtra, baseHeader=200;
    long dialog=100;
    float extraHeight=200, currentExpandAnimatorValue;
    boolean isProfileV2User(){return v2;}
    boolean isPaused(){return paused;}
    long getDialogId(){return dialog;}
    int getProfileV2NameExtraHeight(){return nameExtra;}
    int getHeaderOnlyExtraHeight(){return baseHeader-100+nameExtra;}
    int getActionsExtraHeight(){return 100;}
    METHODS
    boolean measureAnchor(int currentPaddingTop,int paddingTop){
        boolean changed=false,layout=false;
        View view=layoutManager.row;
        int pos=0,top=view!=null?view.getTop():0;
        MEASURE
        return layout;
    }
    void finishProfileV2MediaEntryIfPinned(){}
    void checkListViewScroll(){}
    void completeLayout(){LAYOUTTAIL}
    void updateName(int extra, Runnable intervening) {
        CAPTURE
        nameExtra=extra;
        if (intervening!=null) intervening.run();
        RECONCILE
    }
    static int checks;
    static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    static NameRestCheck setup(int nameExtra,int top) {
        NameRestCheck f=new NameRestCheck();
        f.nameExtra=nameExtra;
        f.extraHeight=top;
        f.layoutManager.row.top=top;
        f.layoutManager.row.parent=f.listView;
        return f;
    }
    static void reject(NameRestCheck f,String label,Runnable intervening) {
        float top=f.extraHeight;
        f.updateName(34,intervening);
        check(f.layoutManager.calls==0 && f.extraHeight==top,label);
    }
    public static void main(String[] args) {
        NameRestCheck f=setup(0,200);f.updateName(34,null);
        check(f.layoutManager.calls==1 && f.savedScrollPosition==0 &&
                f.savedScrollOffset==234 && f.layoutManager.offset==234-500 &&
                f.extraHeight==234 && f.invalidateScroll,"one-to-two lines preserves normal rest");
        check(f.measureAnchor(500,500)&&f.layoutManager.offset+500==234,
                "actual portrait measure consumes anchor even without padding change");
        f.completeLayout();
        check(f.savedScrollPosition==-1&&!f.invalidateScroll,"layout consumes pending anchor once");
        f=setup(34,234);f.updateName(0,null);
        check(f.layoutManager.calls==1 && f.savedScrollOffset==200 && f.extraHeight==200,
                "two-to-one lines preserves normal rest");
        check(f.measureAnchor(500,540)&&f.layoutManager.offset+540==200,
                "actual measure reapplies exact row using changed padding");
        f.completeLayout();
        check(f.savedScrollPosition==-1&&!f.invalidateScroll,"updated measure consumes once");
        f=setup(0,200);f.updateName(0,null);check(f.layoutManager.calls==0&&!f.invalidateScroll,"unchanged");
        f=setup(0,199);reject(f,"one pixel scrolled remains unchanged",null);
        check(!f.measureAnchor(500,500)&&f.layoutManager.calls==0,"real non-rest measure doesn't force scroll");
        reject(setup(0,201),"one pixel overpulled remains unchanged",null);
        reject(setup(0,0),"content scroll unchanged",null);
        f=setup(0,200);f.layoutManager.row.top=199;reject(f,"stale logical row top",null);
        f=setup(0,200);f.listView.position=1;reject(f,"rebound row cannot anchor",null);
        f=setup(0,200);f.layoutManager.row=null;reject(f,"missing row",null);
        f=setup(0,200);f.layoutManager.row.attached=false;reject(f,"detached stale holder",null);
        f=setup(0,200);f.layoutManager.row.parent=new View();reject(f,"wrong parent holder",null);
        f=setup(0,200);f.listView.pendingAdapterUpdates=true;reject(f,"pending adapter updates",null);
        f=setup(0,200);f.listView.state=1;reject(f,"dragging",null);
        f=setup(0,200);f.listView.scrollingByUser=true;reject(f,"settling",null);
        f=setup(0,200);f.profileV2NameRestTouchActive=true;reject(f,"active down before drag",null);
        f=setup(0,200);f.listView.computing=true;reject(f,"computing layout",null);
        f=setup(0,200);f.listView.inLayout=true;reject(f,"in layout",null);
        f=setup(0,200);f.listView.attached=false;reject(f,"detached",null);
        f=setup(0,200);f.listView.visibility=8;reject(f,"hidden list",null);
        f=setup(0,200);f.savedScrollToSharedMedia=true;reject(f,"media pin",null);
        f=setup(0,200);f.savedScrollPosition=0;reject(f,"existing row anchor",null);
        f=setup(0,200);f.invalidateScroll=true;reject(f,"existing invalidation",null);
        f=setup(0,200);f.searchMode=true;reject(f,"search",null);
        f=setup(0,200);f.searchViewTransition=new Object();reject(f,"search transition",null);
        f=setup(0,200);f.isPulledDown=true;reject(f,"expanded photo",null);
        f=setup(0,200);f.openingAvatar=true;reject(f,"opening photo",null);
        f=setup(0,200);f.currentExpandAnimatorValue=.5f;reject(f,"photo transition",null);
        f=setup(0,200);f.expandAnimator=new Animator();f.expandAnimator.running=true;reject(f,"active photo animator",null);
        f=setup(0,200);f.mediaHeaderVisible=true;reject(f,"media header",null);
        f=setup(0,200);f.openAnimationInProgress=true;reject(f,"opening fragment",null);
        f=setup(0,200);f.transitionAnimationInProress=true;reject(f,"closing fragment",null);
        f=setup(0,200);f.firstLayout=true;reject(f,"first layout",null);
        f=setup(0,200);f.fullyVisible=false;reject(f,"covered fragment",null);
        f=setup(0,200);f.paused=true;reject(f,"paused fragment",null);
        f=setup(0,200);f.v2=false;reject(f,"legacy",null);
        final NameRestCheck a=setup(0,200);reject(a,"changed account",()->a.currentAccount++);
        final NameRestCheck b=setup(0,200);reject(b,"changed owner",()->b.config.owner++);
        final NameRestCheck c=setup(0,200);reject(c,"changed dialog",()->c.dialog++);
        final NameRestCheck d=setup(0,200);reject(d,"changed list",()->d.listView=new RecyclerListView());
        final NameRestCheck e=setup(0,200);reject(e,"unrelated header delta",()->e.baseHeader+=40);
        final NameRestCheck g=setup(0,200);reject(g,"new touch before reconcile",()->g.profileV2NameRestTouchActive=true);
        NameRestCheck t=setup(0,200);RootView view=t.new RootView();
        t.fragmentView=view;
        check(view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN))&&t.profileV2NameRestTouchActive,
                "handled DOWN locks metadata anchor");
        reject(t,"metadata while child gesture active",null);
        check(view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_UP))&&!t.profileV2NameRestTouchActive,
                "UP unlock");
        view.handles=false;
        check(!view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN))&&!t.profileV2NameRestTouchActive,
                "unhandled DOWN never leaves lock");
        t.pinchToZoomHelper.overlay=true;
        check(view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN))&&t.profileV2NameRestTouchActive,
                "overlay DOWN locks");
        check(view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_CANCEL))&&!t.profileV2NameRestTouchActive,
                "overlay early return CANCEL unlock");
        t.pinchToZoomHelper.overlay=false;
        t.giftsView=new TelegramProfileGiftsView();
        t.giftsView.spins=true;
        check(view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN))&&t.profileV2NameRestTouchActive,
                "native orbit DOWN locks metadata anchor");
        check(view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_CANCEL))&&!t.profileV2NameRestTouchActive,
                "native orbit CANCEL unlocks metadata anchor");
        t.giftsView=null;
        t.fragmentView=new View();
        view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN));
        check(!t.profileV2NameRestTouchActive,"stale root cannot lock");
        System.out.println(checks+" actual late-name normal-rest route cases passed");
    }
}
'''.replace("METHODS",methods).replace("CAPTURE",capture).replace("RECONCILE",reconcile).replace("DISPATCH",dispatch).replace("MEASURE",measure_anchor).replace("LAYOUTTAIL",layout_tail)
with tempfile.TemporaryDirectory() as out:
    f = Path(out) / "NameRestCheck.java"
    f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,str(f)],check=True)
    subprocess.run(["java","-cp",out,"NameRestCheck"],check=True)
