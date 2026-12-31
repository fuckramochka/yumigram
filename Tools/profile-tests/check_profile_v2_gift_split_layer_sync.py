#!/usr/bin/env python3
"""Exact gift invalidation/layer methods with an AOSP-derived display-list cache model.
No real Canvas, profile, account, or GPU is accessed.
"""
from pathlib import Path
import subprocess, tempfile, sys

root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
gift=Path(sys.argv[1]) if len(sys.argv)>1 else ui/"Stars/ProfileGiftsView.java"
profile=Path(sys.argv[2]) if len(sys.argv)>2 else ui/"ProfileActivity.java"
g=gift.read_text()
p=profile.read_text()

def method(src,sig):
    i=src.find(sig)
    if i<0:return ""
    end=src.index("{",i)+1
    depth=1
    while depth:
        depth+=(src[end]=="{")-(src[end]=="}")
        end+=1
    return src[i:end]

methods="\n".join(method(g,x) for x in (
    "public void setProfileV2SplitLayerParent(",
    "private boolean hasCurrentProfileV2SplitLayerParent()",
    "private void invalidateProfileV2SplitLayerParent()",
    "public void invalidate()",
    "public void invalidate(Rect dirty)",
    "public void invalidate(int l, int t, int r, int b)",
    "public void setAlpha(float alpha)",
    "private void beginProfileV2SplitLayerFrame(",
    "public void drawBackLayer(",
    "protected void dispatchDraw("))
has_scope="public void setProfileV2SplitLayerParent(" in g
if has_scope:
    assert "if (isProfileV2User() && allowGiftOrbits) {\n                giftsView.setProfileV2SplitLayerParent(avatarContainer2);\n            }" in p
    create=p.index("giftsView = new ProfileGiftsView(")
    gate_start=p.rindex("final boolean allowGiftOrbits =",0,create)
    gate_end=p.index("bindProfileMusicGroove();",create)
    # Fixture already owns its view. Extract the actual gate and custom
    # configuration without constructing an Android instance.
    gate=p[gate_start:p.index(";",gate_start)+1]+p[p.index("if (isProfileV2User() && allowGiftOrbits)",create):gate_end]
    gate=gate.replace("ProfileGiftLayer boundGifts","ProfileGiftsView boundGifts")
    assert gate_start<create<p.index("giftsView.setProfileV2SplitLayerParent(avatarContainer2);",create)<p.index("avatarContainer2.addView(giftsView,",create)
    assert "if (allowGiftOrbits) {" in p[gate_start:create]
    selector=Path(sys.argv[3]) if len(sys.argv)>3 else root/"TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/ProfileLayoutSelector.java"
    allow=method(selector.read_text(),"public static boolean allowGiftOrbits(")
    v2_predicate=method(p,"private boolean isProfileV2User()")
    assert allow and v2_predicate
    dispatch=p[p.index("avatarContainer2 = new FrameLayout(context)"):]
    assert dispatch.index("giftsView.drawBackLayer(canvas)")<dispatch.index("super.dispatchDraw(canvas);")
else:
    gate=""
    allow="public static boolean allowGiftOrbits(long userId, boolean isBot, Layout layout){return false;}"
    v2_predicate="private boolean isProfileV2User(){return false;}"
# Model reflects AOSP View.updateDisplayListIfDirty / ViewGroup.onDescendantInvalidated:
# child invalidate propagates ordinary damage, not parent PFLAG_INVALIDATED on HW.
# Parent dirty records dispatchDraw; if parent cache remains valid, only dirty
# children recreate display lists. This model runs the *actual extracted* methods.
source=r'''
import java.util.*;
import java.lang.annotation.*;
class GiftLayerSyncCheck {
 @interface NonNull{}
 static class Rect{}
 static class Canvas {
  final boolean hw; Canvas(boolean hw){this.hw=hw;} boolean isHardwareAccelerated(){return hw;}
 }
 static class View {
  Header parent;
  boolean hw=true,attached=true,dirty=true;
  float alpha=1f;
  int invalidates;
  View getParent(){return parent;}
  boolean isAttachedToWindow(){return attached;}
  boolean isHardwareAccelerated(){return hw;}
  float getAlpha(){return alpha;}
  // AOSP overloads independently call invalidateInternal rather than nesting.
  void invalidateInternal(){
   invalidates++;dirty=true;
   if(parent!=null&&attached)parent.damage(hw);
  }
  public void invalidate(){invalidateInternal();}
  public void invalidate(Rect r){invalidateInternal();}
  public void invalidate(int l,int t,int r,int b){invalidateInternal();}
  public void setAlpha(float a){
   if(alpha==a)return;
   alpha=a;
   // Hardware View.setAlpha updates a property, with ordinary parent damage.
   if(parent!=null&&attached)parent.damage(hw);
  }
 }
 static class Header extends View {
  ProfileGiftsView child;
  boolean descendantDirty=true,cached=false,frontCached=false,suppressFront=false;
  float titlesAlpha=1f;
  int backFrame=-1,frontFrame=-1,records,frontRecords;
  float backOpacity,liveFrontOpacity;
  Header(boolean hw){this.hw=hw;}
  void damage(boolean hardware){
   descendantDirty=true;
   if(!hardware)dirty=true;
  }
  boolean visible(){return child.alpha>0&&titlesAlpha>0&&child.attached;}
  void recordFront(){
   frontFrame=-1;frontCached=true;frontRecords++;
   child.dirty=false; // PFLAG_INVALIDATED consumed when drawChild starts
   child.dispatchDraw(new Canvas(hw));
  }
  void traverse(){
   if(dirty||!cached||!hw){
    dirty=false;cached=true;records++;backFrame=-1;backOpacity=0f;
    if(visible()){
     child.drawBackLayer(new Canvas(hw));
     // drawChild either creates child's fresh display list or replays old one.
     if(!suppressFront&&(child.dirty||!frontCached||!hw))recordFront();
    }
   }else if(descendantDirty){
    // actual ViewGroup.dispatchGetDisplayList visits visible child and can
    // refresh it even when cached parent's own manual drawing is not rebuilt.
    if(child.attached&&child.dirty)recordFront();
   }
   liveFrontOpacity=child.alpha*titlesAlpha;
   descendantDirty=false;
  }
 }
 static class ProfileGiftsView extends View {
  View profileV2SplitLayerParent;
  List<Integer> gifts=new ArrayList<>();
  boolean framesPrepared,validOwner=true,retired;
  int frame,steps;
  boolean ensureProfileGiftOwnerCurrent(){
   if(!validOwner&&!retired){
    retired=true;gifts.clear();framesPrepared=false;invalidate();
   }
   return validOwner;
  }
  // Existing simulation and retirement are verified independently; here they
  // are instrumented to identify whether two recorded layer halves share a frame.
  void prepareGiftFrames(){
   framesPrepared=false;
   if(!validOwner||gifts.isEmpty())return;
   frame=++steps;framesPrepared=true;
  }
  void drawGiftLayer(Canvas c,boolean front){
   if(front)parent.frontFrame=frame;
   else {parent.backFrame=frame;parent.backOpacity=alpha*parent.titlesAlpha;}
  }
  void drawProfileGiftLightOverlay(Canvas c){}
  void clear(){gifts.clear();invalidate();}
  boolean orbitsAllowed;
  interface PillHitTest { boolean hit(float x, float y); }
  PillHitTest pillHitTest;
  void setProfileV2PillHitTest(PillHitTest h){pillHitTest=h;}
  void setActionsView(Object actions){}
  void setProfileGiftOrbitsEnabled(boolean value){orbitsAllowed=value;}
  METHODS
  void optIn(Header p){OPT_IN}
 }
 static class ProfileLayoutSelector {
  enum Layout {LEGACY,USER_V2,VARIANT_CHAT}
  ALLOW
 }
 static class ProfileMusicView {
  boolean visible;
  boolean hitVisibleProfileV2Pill(float x,float y){return visible&&x>=10&&x<=30&&y>=10&&y<=30;}
 }
 static class ProfileBalanceView {
  boolean visible;
  boolean hitVisibleProfileV2Pill(float x,float y){return visible&&x>=40&&x<=60&&y>=10&&y<=30;}
 }
 static class GateProbe {
  long userId; boolean isBot;
  ProfileLayoutSelector.Layout layout;
  Header avatarContainer2=new Header(true);
  ProfileGiftsView giftsView=new ProfileGiftsView();
  Object actionsView;
  ProfileMusicView musicView=new ProfileMusicView();
  ProfileBalanceView balanceView=new ProfileBalanceView();
  ProfileLayoutSelector.Layout getProfileLayout(){return layout;}
  PREDICATE
  void configure(){GATE}
 }
 static int checks;
 static void req(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static Header fresh(boolean hw,boolean scoped){
  Header p=new Header(hw);
  ProfileGiftsView v=new ProfileGiftsView();
  p.child=v;v.parent=p;v.hw=hw;v.gifts.add(1);
  if(scoped)v.optIn(p);
  p.traverse();
  same(p,"initial recorded pair");
  return p;
 }
 static void same(Header p,String why){
  req(p.backFrame>0&&p.backFrame==p.frontFrame,why+": back="+p.backFrame+" front="+p.frontFrame);
  req(Math.abs(p.backOpacity-p.liveFrontOpacity)<.00001f,why+": alpha");
 }
 static void settle(Header p){
  int n=p.records;int inv=p.invalidates;
  p.traverse();p.traverse();
  req(p.records==n&&p.invalidates==inv,"no extra own parent record or explicit invalidation loop");
 }
 public static void main(String[] args){
  Header p=fresh(true,true);
  // Equivalent to ViewRootImpl's virtual no-arg invalidate delayed ticker.
  p.child.invalidate();p.traverse();same(p,"child-only delayed ticker cannot leave cached far half");
  settle(p);
  for(int i=0;i<50;i++){
   p.invalidate();p.traverse();same(p,"parent-only header record forces fresh front");
   settle(p);
   p.child.invalidate(new Rect());p.traverse();same(p,"drawable Rect invalidation");
   p.child.invalidate(0,0,50,50);p.traverse();same(p,"ImageReceiver int region invalidation");
   settle(p);
   float a=i%2==0?.25f:.75f;
   p.child.setAlpha(a);p.traverse();same(p,"property-only alpha also refreshes parent");
   int n=p.invalidates;p.child.setAlpha(a);req(p.invalidates==n,"unchanged alpha does not invalidate parent");
  }
  // Parent direct recording with front temporarily absent; the next parent
  // record must discard a prepared old back frame, not consume it on reappearance.
  p.suppressFront=true;p.invalidate();p.traverse();
  int old=p.backFrame;req(p.child.framesPrepared,"synthetic omitted front");
  p.suppressFront=false;p.invalidate();p.traverse();same(p,"return after omitted front");
  req(p.backFrame>old,"next parent recording prepares fresh, not stale half");
  for(int i=0;i<8;i++){
   p.child.setAlpha(0f);p.traverse();req(p.backFrame==-1,"hidden alpha no back");
   p.child.invalidate();p.traverse();
   p.child.setAlpha(1f);p.traverse();same(p,"alpha reappeared coherent");
   p.titlesAlpha=0f;p.invalidate();p.traverse();req(p.backFrame==-1,"hidden header no back");
   p.child.invalidate();p.traverse();
   p.titlesAlpha=1f;p.invalidate();p.traverse();same(p,"header reappeared coherent");
  }
  p.child.clear();p.traverse();req(p.backFrame==-1&&p.frontFrame==-1,"clear invalidates both cached halves");
  settle(p);
  p=fresh(true,true);
  p.child.validOwner=false;p.child.invalidate();p.traverse();
  req(p.backFrame==-1&&p.frontFrame==-1&&p.child.retired,"invalid owner cannot leave cached gifts");
  p.traverse();settle(p); // one final clear invalidation allowed
  p=fresh(true,true);Header oldParent=p;
  Header different=new Header(true);p.child.parent=different;different.child=p.child;
  int inv=oldParent.invalidates;p.child.invalidate();
  req(oldParent.invalidates==inv&&different.invalidates==0,"reparent cannot invalidate captured stale parent");
  p.child.parent=oldParent;p.child.attached=false;
  inv=oldParent.invalidates;p.child.invalidate();req(oldParent.invalidates==inv,"detached gift cannot invalidate old parent");
  p=fresh(false,true);
  int n=p.invalidates;
  p.child.invalidate();p.traverse();same(p,"software native parent invalidation draws both");
  req(p.invalidates==n,"software adds no explicit parent invalidation");
  p=fresh(true,false);
  n=p.invalidates;p.child.invalidate();req(p.invalidates==n,"legacy/no opted-in parent untouched");
  for(long user:new long[]{0L,42L})for(boolean bot:new boolean[]{false,true})
   for(ProfileLayoutSelector.Layout layout:ProfileLayoutSelector.Layout.values()){
    GateProbe probe=new GateProbe();probe.userId=user;probe.isBot=bot;probe.layout=layout;
    probe.configure();
    boolean expected=!bot&&(user==0L||layout==ProfileLayoutSelector.Layout.USER_V2);
    req(probe.giftsView.orbitsAllowed==expected,"existing orbit eligibility unchanged");
    boolean expectSync=expected&&layout==ProfileLayoutSelector.Layout.USER_V2;
    req((probe.giftsView.profileV2SplitLayerParent==probe.avatarContainer2)==expectSync,"only actual eligible V2 parent sync");
   }
  PILL_TESTS
  System.out.println("PASS: "+checks+" extracted split-layer invalidation, actual orbit gate / synthetic AOSP cache sequence assertions");
 }
}
'''.replace("METHODS",methods).replace("OPT_IN","setProfileV2SplitLayerParent(p);" if has_scope else "").replace("ALLOW",allow).replace("PREDICATE",v2_predicate).replace("GATE",gate)
# Callback is present only after the actual profile-music tap fix. Preserve
# the original baseline fixture as well as the new captured-view gate tests.
if "setProfileV2PillHitTest" in gate:
    pill_tests=r'''
    GateProbe probe=new GateProbe(); probe.userId=42; probe.layout=ProfileLayoutSelector.Layout.USER_V2;
    probe.configure();
    ProfileGiftsView.PillHitTest hit=probe.giftsView.pillHitTest;
    req(hit!=null,"V2 present music and balance binds pill exclusion");
    req(!hit.hit(20,20)&&!hit.hit(50,20),"hidden pills cannot claim decorative overlay coordinates");
    probe.musicView.visible=true;probe.balanceView.visible=true;
    req(hit.hit(20,20)&&hit.hit(50,20)&&!hit.hit(80,20),"visible capsule geometry delegated, blank not excluded");
    ProfileMusicView oldMusic=probe.musicView;
    probe.musicView=new ProfileMusicView();
    req(!hit.hit(20,20)&&!hit.hit(50,20),"retired music view invalidates captured callback");
    probe.musicView=oldMusic;
    ProfileBalanceView oldBalance=probe.balanceView;
    probe.balanceView=null;
    req(!hit.hit(20,20)&&!hit.hit(50,20),"retired balance view invalidates captured callback");
    probe.giftsView=new ProfileGiftsView();
    probe.configure();
    ProfileGiftsView.PillHitTest rebound=probe.giftsView.pillHitTest;
    req(rebound!=null&&rebound.hit(20,20)&&!rebound.hit(50,20),"same V2 route permits null balance and rebinds music");
    req(!hit.hit(20,20),"old captured gift layer cannot delegate after rebind");
    probe.balanceView=oldBalance;
    req(!rebound.hit(20,20),"new balance identity invalidates older callback");
    GateProbe legacy=new GateProbe();legacy.userId=42;legacy.layout=ProfileLayoutSelector.Layout.LEGACY;legacy.configure();
    req(legacy.giftsView.pillHitTest==null,"legacy route installs no pill exclusion");
    GateProbe absent=new GateProbe();absent.userId=42;absent.layout=ProfileLayoutSelector.Layout.USER_V2;absent.musicView=null;absent.configure();
    req(absent.giftsView.pillHitTest==null,"absent music view does not install callback");
'''
else:
    pill_tests=""
source=source.replace("PILL_TESTS",pill_tests)
with tempfile.TemporaryDirectory() as out:
    file=Path(out)/"GiftLayerSyncCheck.java"
    file.write_text(source)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,str(file)],check=True)
    subprocess.run(["java","-cp",out,"GiftLayerSyncCheck"],check=True)
