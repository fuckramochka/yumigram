#!/usr/bin/env python3
"""Extract actual V2 deferred rating-width scheduler; old view and layout guards."""
from pathlib import Path
import subprocess,tempfile
root=Path(__file__).resolve().parents[2]
p=(root/"TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
i=p.index("private void scheduleProfileV2RatingLayout("); a=p.index("{",i);j=a+1;depth=1
while depth:
    depth+=(p[j]=="{")-(p[j]=="}");j+=1
method=p[i:j]
start=p.index("        transitionAnimationInProress = false;",p.index("public void onTransitionAnimationEnd("))
end=p.index("\n    }",start)
transition_tail=p[start:end]
start=p.index("        ratingView.setDelegate(visibility -> {")
end=p.index("\n        });",start)
delegate=p[p.index("{",start)+1:end]
start=p.index("private void backwardAnimationLayout()")
end=p.index("private void updateWriteButtonLayout(",start)
backward=p[start:end]
assert "onlineTextView.setTranslationX(onlineX + customPhotoOffset);" in backward
assert "onlineTextView.setTranslationY(onlineY);" in backward
assert "lastOnlineTextViewX =" not in backward and "lastOnlineTextViewY =" not in backward
assert "final StarRatingView ratingOwner = ratingView;" in p
assert "final boolean ratingOwnerV2 = isProfileV2User();" in p
assert "scheduleProfileV2RatingLayout(ratingOwner);" in p
assert p.count("profileV2RatingLayoutOwner = null;")>=4
harness=r'''
import java.util.*;
class RatingLayoutCheck {
    static int checks;
    static class StarRatingView {
        boolean attached=true;
        ArrayDeque<Runnable> pending = new ArrayDeque<>();
        boolean isAttachedToWindow(){return attached;}
        void postOnAnimation(Runnable r){pending.add(r);}
        void frame(){int n=pending.size();while(n-->0)pending.remove().run();}
    }
    static class RecyclerListView {boolean computing;boolean isComputingLayout(){return computing;}}
    boolean v2=true,openAnimationInProgress,transitionAnimationInProress,isFragmentOpened=true;
    static class StatusText {
        float x,y;
        void setTranslationX(float x){this.x=x;}
        void setTranslationY(float y){this.y=y;}
    }
    StatusText onlineTextView=new StatusText();
    float lastOnlineTextViewX=80,lastOnlineTextRatingPadding=4,lastOnlineTextViewY=180;
    float getOnlineTextViewTranslationXWithOffsets(float x,float padding){return x+padding;}
    float getOnlineTextViewTranslationYWithOffsets(float y){return y;}
    void deliverRatingVisibility(StarRatingView ratingOwner){deliverRatingVisibility(ratingOwner,v2);}
    void deliverRatingVisibility(StarRatingView ratingOwner, boolean ratingOwnerV2){DELEGATE}
    StarRatingView ratingView=new StarRatingView(),profileV2RatingLayoutOwner;
    Object fragmentView=new Object(),actionBar=new Object(),avatarContainer=new Object();
    RecyclerListView listView=new RecyclerListView();
    int profileV2RatingLeadPixels=0,layouts,lead;
    boolean isProfileV2User(){return v2;}
    float getProfileV2RatingLead(){return lead;}
    void needLayout(boolean unused){layouts++;profileV2RatingLeadPixels=lead;}
    void scheduleProfileV2PhotoFitCollapse(){}
    void refreshProfileV2CallActions(){}
    void checkPhotoDescriptionAlpha(){}
    void finishTransition(boolean isOpen){TRANSITION_TAIL}
    METHOD
    static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    public static void main(String[] args) {
        RatingLayoutCheck f=new RatingLayoutCheck();StarRatingView owner=f.ratingView;
        f.scheduleProfileV2RatingLayout(owner);check(owner.pending.isEmpty(),"unchanged width");
        f.lead=3;f.scheduleProfileV2RatingLayout(owner);f.lead=6;f.scheduleProfileV2RatingLayout(owner);
        check(owner.pending.size()==1 && f.layouts==0,"coalesced and deferred");
        owner.frame();check(f.layouts==1 && f.profileV2RatingLeadPixels==6,"latest width");
        f.lead=7;f.listView.computing=true;f.scheduleProfileV2RatingLayout(owner);owner.frame();
        check(f.layouts==1 && owner.pending.size()==1,"layout computing retries next frame");
        f.listView.computing=false;owner.frame();check(f.layouts==2 && f.profileV2RatingLeadPixels==7,"safe next frame");
        f.lead=8;f.openAnimationInProgress=true;f.scheduleProfileV2RatingLayout(owner);owner.frame();
        check(f.layouts==2&&owner.pending.isEmpty(),"opening transition owns layout");
        f.openAnimationInProgress=false;f.transitionAnimationInProress=true;f.scheduleProfileV2RatingLayout(owner);owner.frame();
        check(f.layouts==2,"back transition owns layout");
        f.transitionAnimationInProress=false;f.scheduleProfileV2RatingLayout(owner);
        f.ratingView=new StarRatingView();owner.frame();
        check(f.layouts==2 && f.profileV2RatingLayoutOwner==null,"stale rebuilt owner ignored");
        owner=f.ratingView;f.scheduleProfileV2RatingLayout(owner);owner.attached=false;owner.frame();
        check(f.layouts==2,"detached owner ignored");
        owner.attached=true;f.scheduleProfileV2RatingLayout(owner);f.fragmentView=null;owner.frame();
        check(f.layouts==2,"destroyed view ignored");
        f.fragmentView=new Object();f.v2=false;f.scheduleProfileV2RatingLayout(owner);check(owner.pending.isEmpty(),"legacy inert");
        f.v2=true;f.scheduleProfileV2RatingLayout(owner);owner.frame();
        check(f.layouts==3 && f.profileV2RatingLeadPixels==8,"current owner after rebuild");
        f.lead=9;f.openAnimationInProgress=true;f.transitionAnimationInProress=true;
        f.scheduleProfileV2RatingLayout(owner);owner.frame();
        check(f.layouts==3&&owner.pending.isEmpty(),"opening drops final during transition");
        f.openAnimationInProgress=false;f.finishTransition(true);owner.frame();
        check(f.layouts==4&&f.profileV2RatingLeadPixels==9,"forward end repairs without scroll");
        f.lead=12;f.transitionAnimationInProress=true;f.scheduleProfileV2RatingLayout(owner);owner.frame();
        f.finishTransition(true);owner.frame();
        check(f.layouts==5&&f.profileV2RatingLeadPixels==12,"backward reveal repairs without scroll");
        f.finishTransition(true);check(owner.pending.isEmpty(),"unchanged width remains idle");
        f.lead=15;f.finishTransition(false);check(owner.pending.isEmpty(),"closing never schedules");
        owner.attached=false;f.finishTransition(true);check(owner.pending.isEmpty(),"detached opening owner not scheduled");
        owner.attached=true;f.finishTransition(true);f.finishTransition(true);
        check(owner.pending.size()==1,"repeated opening events coalesce");
        owner.frame();check(f.layouts==6&&f.profileV2RatingLeadPixels==15,"latest width repairs once");
        // Simulate actual raw backward-layout writes followed by the posted
        // StarRatingView delegate. The cached rest X/Y are intentionally stale.
        f.isFragmentOpened=false;f.openAnimationInProgress=true;f.transitionAnimationInProress=true;
        f.onlineTextView.setTranslationX(23);f.onlineTextView.setTranslationY(42);
        f.deliverRatingVisibility(owner);
        check(f.onlineTextView.x==23&&f.onlineTextView.y==42,"closing keeps current animator coordinates");
        f.isFragmentOpened=true;f.deliverRatingVisibility(owner);
        check(f.onlineTextView.x==84&&f.onlineTextView.y==180,"forward animation preserves existing translation");
        f.openAnimationInProgress=false;f.transitionAnimationInProress=false;
        f.onlineTextView.setTranslationX(23);f.onlineTextView.setTranslationY(42);
        f.deliverRatingVisibility(owner);
        check(f.onlineTextView.x==84&&f.onlineTextView.y==180,"ordinary visibility animation translates");
        f.onlineTextView.setTranslationX(23);f.onlineTextView.setTranslationY(42);
        f.deliverRatingVisibility(new StarRatingView());
        check(f.onlineTextView.x==23&&f.onlineTextView.y==42,"stale owner cannot translate");
        f.fragmentView=null;f.deliverRatingVisibility(owner);
        check(f.onlineTextView.x==23&&f.onlineTextView.y==42,"destroyed fragment cannot translate");
        f.fragmentView=new Object();f.v2=false;f.isFragmentOpened=false;f.openAnimationInProgress=true;
        f.deliverRatingVisibility(owner);
        check(f.onlineTextView.x==84&&f.onlineTextView.y==180,"legacy closing translation unchanged");
        f.onlineTextView.setTranslationX(23);f.onlineTextView.setTranslationY(42);
        f.deliverRatingVisibility(new StarRatingView(),true);
        check(f.onlineTextView.x==23&&f.onlineTextView.y==42,"old V2 delegate cannot translate newly rebuilt legacy screen");
        f.deliverRatingVisibility(new StarRatingView(),false);
        check(f.onlineTextView.x==84&&f.onlineTextView.y==180,"legacy-to-legacy behavior unchanged");
        f.onlineTextView.setTranslationX(23);f.onlineTextView.setTranslationY(42);
        f.fragmentView=null;f.deliverRatingVisibility(owner,true);
        check(f.onlineTextView.x==23&&f.onlineTextView.y==42,"retired V2 delegate cannot translate destroyed legacy view");
        f.fragmentView=new Object();f.v2=true;f.openAnimationInProgress=false;
        f.deliverRatingVisibility(new StarRatingView(),false);
        check(f.onlineTextView.x==23&&f.onlineTextView.y==42,"old legacy delegate cannot translate V2 screen");
        f.deliverRatingVisibility(owner,true);
        check(f.onlineTextView.x==84&&f.onlineTextView.y==180,"matching current V2 owner translates");
        System.out.println(checks+" actual deferred rating-layout lifecycle cases passed");
    }
}
'''.replace("METHOD",method).replace("TRANSITION_TAIL",transition_tail).replace("DELEGATE",delegate)
with tempfile.TemporaryDirectory() as out:
    java=Path(out)/"RatingLayoutCheck.java";java.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,str(java)],check=True)
    subprocess.run(["java","-cp",out,"RatingLayoutCheck"],check=True)
