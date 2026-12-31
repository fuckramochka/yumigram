#!/usr/bin/env python3
"""Actual V2 physical title room/center methods, profile and fallback bar."""
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[2]
src=root/"TMessagesProj/src/main/java"
geom=src/"org/telegram/messenger/yumigram/style/ProfileV2HeaderGeometry.java"
photo=src/"org/telegram/messenger/yumigram/style/ProfileV2PhotoTitleGeometry.java"
p=(src/"org/telegram/ui/ProfileActivity.java").read_text()
b=(src/"org/telegram/ui/ActionBar/SimpleActionBar.java").read_text()
def method(s,sig):
    i=s.index(sig)
    j=s.index("{",i)+1
    depth=1
    while depth:
        depth+=(s[j]=="{")-(s[j]=="}")
        j+=1
    return s[i:j]

# Actual routed parents: fallback is opt-in, no controls are re-laid out,
# the current and target pill are both reserved, and both title paths use room.
for sig in ("private float getProfileV2TitleRoomLeft()","private float getProfileV2TitleRoomRight(",
            "private float getProfileV2TitleRoomWidth()","private float getProfileV2DockTitleShift("):
    assert sig in p,sig
for sig in ("public float getProfileV2TitleRoomLeft()","public float getProfileV2TitleRoomRight(",
            "public void setProfileV2TitleDockCenter("):
    assert sig in b,sig
assert "simpleActionBar.setProfileV2TitleRoomEnabled(isProfileV2User());" in p
assert "nameX += dockShift;" in p and "onlineX += dockShift;" in p
assert "getProfileV2BackwardTitleRoomWidth()" in p
assert "widthFraction = Math.min(widthFraction, getProfileV2TitleFraction());" in p
assert "child == nameTextView || child == onlineTextView || child == ratingView" in p
assert "final int titleAvailable = profileV2TitleRoomEnabled ? Math.min(dp(180), available) : available;" in b
assert "applyProfileV2TitleShift();" in b
assert "canvas.clipRect(left, -getHeight(), right, getHeight() * 2f);" in b
assert "if (!profileV2TitleRoomEnabled || child != titleViews[0]" in b
assert "titleLayout.resetProfileV2TitleShift();" in b

bar_methods="\n".join(method(b,sig) for sig in (
    "public float getProfileV2TitleRoomLeft()",
    "public float getProfileV2TitleRoomRight(",
    "public void setProfileV2TitleDockCenter(",
    "public void setProfileV2TitleRoomEnabled("))
profile_methods="\n".join(method(p,sig) for sig in (
    "private float getProfileV2TitleRoomLeft()","private float getProfileV2TitleRoomRight(",
    "private float getProfileV2TitleRoomWidth()","private boolean usesProfileV2DockedTitleRoom(",
    "private float getProfileV2DockTitleShift("))
title_apply=method(b,"private void applyProfileV2TitleShift(SimpleTextView view)")
title_available=b[b.index("            final int available = profileV2TitleRoomEnabled"):b.index("            for (SimpleTextView view : titleViews)",b.index("            final int available = profileV2TitleRoomEnabled"))]
harness=r'''
import org.telegram.messenger.yumigram.style.ProfileV2HeaderGeometry;
class TitleRoomCheck {
    static class View {
        static final int GONE=8;
        int width=46,left=6,right=52,visibility=0;
        float x=6,translation;
        int getRight(){return right;} float getX(){return x;}
        int getWidth(){return width;} int getVisibility(){return visibility;}
        int getLeft(){return left;} void setTranslationX(float x){translation=x;}
    }
    static class FrameLayout {
        static class LayoutParams {int width=300;}
    }
    static class SimpleTextView extends View {
        float exact=120,scale=1;
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams();
        float getExactWidth(){return exact;}
        FrameLayout.LayoutParams getLayoutParams(){return lp;}
        float getScaleX(){return scale;}
        int getPaddingLeft(){return 4;}
        int getPaddingRight(){return 4;}
    }
    static class Menu extends View{
        float current=102,target=102;
        float getPillWidth(){return current;}
        float getTargetPillWidth(){return target;}
    }
    static class SimpleActionBar {
        static final int GONE=View.GONE;
        View backButton=new View();
        Menu menu=new Menu();
        boolean back=true,profileV2TitleRoomEnabled=true;
        float profileV2TitleDockCenter=Float.NaN;
        int width=320,titleMinSideInset,layoutRequests;
        final int[] sideChildrenInsets = {0,0};
        float currentPillLeft=212;
        float doneCurrent,doneTarget;
        SimpleTextView fallbackTitle=new SimpleTextView();
        int dp(float d){return Math.round(d);}
        boolean hasBackButton(){return back;}
        int getWidth(){return width;}
        float getMenuPillLeft(){return currentPillLeft;}
        float getDoneButtonSpace(boolean target){return target?doneTarget:doneCurrent;}
        SimpleTextView getTitleTextView(){return fallbackTitle;}
        void requestLayout(){layoutRequests++;}
        final TitleLayout titleLayout=new TitleLayout();
        BAR_METHODS
        class TitleLayout {
            int shifts,resets,leftInset=120,rightInset=120;
            int getWidth(){return width;}
            SimpleTextView view=new SimpleTextView();
            TITLE_APPLY
            void applyProfileV2TitleShift(){shifts++;applyProfileV2TitleShift(view);}
            void resetProfileV2TitleShift(){resets++;view.setTranslationX(0);}
            int[] measuredWidths(int width){
                TITLE_AVAILABLE
                return new int[]{available,titleAvailable};
            }
        }
    }
    SimpleActionBar simpleActionBar=new SimpleActionBar();
    SimpleTextView nameTextView=new SimpleTextView(),onlineTextView=new SimpleTextView();
    boolean v2=true,openAnimationInProgress,isPulledDown,searchMode;
    Object searchViewTransition;
    float currentExpandAnimatorValue,extraHeight,block=0;
    int profileV2NameLineCount=1,viewport=320;
    float ratingLead=0;
    int dp(float d){return Math.round(d);}
    float lerp(float a,float b,float t){return a+(b-a)*t;}
    boolean isProfileV2User(){return v2;}
    int getProfileV2HeaderBandWidth(){return viewport;}
    int getHeaderExtraHeight(){return 291;}
    float getProfileV2TitleFraction(){return block;}
    float getProfileV2RatingLead(){return ratingLead;}
    PROFILE_METHODS
    static int checks;
    static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    static void near(float x,float y,String label){check(Math.abs(x-y)<.01f,label+" expected="+y+" actual="+x);}
    public static void main(String[] args) {
        TitleRoomCheck f=new TitleRoomCheck();SimpleActionBar bar=f.simpleActionBar;
        near(bar.getProfileV2TitleRoomLeft(),64,"native back+gap");
        near(bar.getProfileV2TitleRoomRight(320),200,"native pill+gap");
        near(f.getProfileV2TitleRoomWidth(),136,"full physical room, not old 80");
        check(ProfileV2HeaderGeometry.needsNavigationTitle(120,1,80),"old centered-room forced one-line crossfade");
        check(!ProfileV2HeaderGeometry.needsNavigationTitle(120,1,f.getProfileV2TitleRoomWidth()),"new room fits one-line name");
        f.nameTextView.scale=ProfileV2HeaderGeometry.NAME_COLLAPSED_SCALE;
        f.onlineTextView.exact=90;f.onlineTextView.scale=11f/13.5f;
        float half=120*ProfileV2HeaderGeometry.NAME_COLLAPSED_SCALE/2;
        near(f.getProfileV2DockTitleShift(320),(200-half)-160,"dock group moves minimally");
        near(bar.profileV2TitleDockCenter,200-half,"fallback shares desired center");
        f.block=1;near(f.getProfileV2DockTitleShift(320),0,"normal rest stays centered");
        f.block=.5f;near(f.getProfileV2DockTitleShift(320),((200-half)-160)*.5f,"smooth title fraction shift");
        f.block=0;f.openAnimationInProgress=true;near(f.getProfileV2DockTitleShift(320),0,"opening morph untouched");
        f.openAnimationInProgress=false;f.isPulledDown=true;near(f.getProfileV2DockTitleShift(320),0,"photo untouched");
        f.isPulledDown=false;f.currentExpandAnimatorValue=.4f;near(f.getProfileV2DockTitleShift(320),0,"photo collapse untouched");
        f.currentExpandAnimatorValue=0;f.searchMode=true;near(f.getProfileV2DockTitleShift(320),0,"search unchanged");
        f.searchMode=false;f.searchViewTransition=new Object();near(f.getProfileV2DockTitleShift(320),0,"search transition unchanged");
        f.searchViewTransition=null;f.v2=false;near(f.getProfileV2DockTitleShift(320),0,"legacy unchanged");
        f.v2=true;f.nameTextView.exact=10000;f.onlineTextView.exact=10000;f.profileV2NameLineCount=2;
        bar.fallbackTitle.exact=5000;f.nameTextView.lp.width=140;f.onlineTextView.lp.width=168;
        near(f.getProfileV2DockTitleShift(320),132-160,"oversized name/status use entire safe room");
        int[] caps=bar.titleLayout.measuredWidths(320);
        check(caps[0]==136&&caps[1]==136,"fallback AT_MOST actual safe room");
        bar.titleLayout.view.width=136;bar.titleLayout.view.left=92;
        bar.titleLayout.applyProfileV2TitleShift();near(bar.titleLayout.view.translation,-28,"fallback shift inside actual room");
        bar.setProfileV2TitleRoomEnabled(false);
        near(bar.titleLayout.view.translation,0,"disabling resets prior shift");
        caps=bar.titleLayout.measuredWidths(320);check(caps[0]==80&&caps[1]==80,"legacy symmetric fallback intact");
        bar.setProfileV2TitleRoomEnabled(true);
        bar.menu.target=150;near(bar.getProfileV2TitleRoomRight(320),152,"growing pill target reserved");
        bar.menu.target=70;bar.menu.current=150;near(bar.getProfileV2TitleRoomRight(320),152,"shrinking pill current reserved");
        bar.menu.current=102;bar.menu.target=102;bar.doneCurrent=24;bar.doneTarget=38;
        near(bar.getProfileV2TitleRoomRight(320),162,"current+target done button reservation");
        for(int width:new int[]{240,320,360,402,706,874}){
            for(int density:new int[]{1,2,3,4}){
                for(int left:new int[]{18,64,100,150}){
                    for(int rightInset:new int[]{18,64,100,150}){
                        float w=width*density,l=left*density,r=w-rightInset*density;
                        float room=ProfileV2HeaderGeometry.titleRoomWidth(w,l,r);
                        for(int text:new int[]{0,12,80,136,180,400,10000}){
                            float painted=Math.min(room,text*density);
                            float center=ProfileV2HeaderGeometry.clampTitleCenter(w,l,r,w/2,painted);
                            float mirrored=ProfileV2HeaderGeometry.clampTitleCenter(w,w-r,w-l,w/2,painted);
                            near(center+mirrored,w,"RTL physical mirror");
                            if(r>l){
                                check(center-painted/2>=l-.01f&&center+painted/2<=r+.01f,"clamped group inside safe physical room");
                            } else check(room==0,"no room returns zero");
                        }
                    }
                }
            }
        }
        check(ProfileV2HeaderGeometry.titleRoomWidth(320,200,100)==0,"overlapping controls no text room");
        check(ProfileV2HeaderGeometry.titleRoomWidth(320,Float.NaN,200)==0,"non-finite room no unsafe expansion");
        System.out.println(checks+" actual profile/bar/title geometry and mirrored/narrow/large text cases passed");
    }
}
'''.replace("BAR_METHODS",bar_methods).replace("PROFILE_METHODS",profile_methods).replace("TITLE_APPLY",title_apply).replace("TITLE_AVAILABLE",title_available)
with tempfile.TemporaryDirectory() as out:
    f=Path(out)/"TitleRoomCheck.java"
    f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,str(f),str(geom),str(photo)],check=True)
    subprocess.run(["java","-cp",out,"TitleRoomCheck"],check=True)
