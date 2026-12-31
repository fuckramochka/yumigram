#!/usr/bin/env python3
"""Exact owner guards, observer/gesture/bitmap lifecycle and native route.

Synthetic objects only. Update and touch normal continuation are truncated
after their actual early guard to isolate owner retirement (the normal code
is separately run by gift_identity and gift_gesture_lifecycle fixtures).
No native app, user data, actual media or actual sheet opens.
"""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os, subprocess, sys, tempfile
root=Path(__file__).resolve().parents[2]
path=root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
p=normalize_tl_fixture_names(Path(sys.argv[1]).read_text()) if len(sys.argv)>1 else normalize_tl_fixture_names(path.read_text())
mode=sys.argv[2] if len(sys.argv)>2 else 'all'
def method(sig):
 a=p.find(sig)
 if a<0:return ''
 b=p.index('{',a)+1;depth=1
 while depth:
  depth+=(p[b]=='{')-(p[b]=='}');b+=1
 return p[a:b]
sigs=[
 'private boolean isProfileGiftOwnerCurrent()', 'private boolean ensureProfileGiftOwnerCurrent()',
 'private void retireProfileGiftOwner()', 'private boolean supportsProfileGiftOrbits()',
 'private void registerProfileGiftObservers()', 'private void unregisterProfileGiftObservers()',
 'protected void onAttachedToWindow()', 'protected void onDetachedFromWindow()',
 'public void didReceivedNotification(', 'private boolean isLiveOrbitGift(',
 'private void clearGifts()', 'private void releaseProfileGiftDrawables(', 'private boolean cancelProfileGiftGesture()',
 'private void recycleSpinVelocityTracker()', 'private boolean isProfileGiftGestureEligible()',
 'public Gift getGiftUnder(', 'public void onGiftClick(', 'public void drawBackLayer(',
 'protected void dispatchDraw(', 'public void setMusicGrooveListener(',
 'private float getVisibleMusicGroove()', 'private void notifyMusicGrooveChanged()',
 'public void setMusicPlaying(', 'public void setMusicPulse(float bass, float beat, float energy)', 'public void setMusicPulse(float bass, float beat)', 'public void setMusicNight('
]
methods='\n'.join(method(x) for x in sigs)
update=method('public void update()')
assert 'getProfileGiftsList(dialogId)' in update
update=update.split('final int previousMaxCount')[0]+'cacheUpdates++;\n}'
touch=method('public boolean onTouchEvent(')
touch=touch.split('if (action == MotionEvent.ACTION_POINTER_UP')[0]+'normalTouches++; return true;\n}'
if mode!='baseline':
 assert 'this.profileGiftOwnerId = UserConfig.getInstance(currentAccount).getClientUserId();' in p
 assert 'ensureProfileGiftOwnerCurrent()' in update and 'getProfileGiftsList(dialogId)' not in update
 assert 'retireProfileGiftOwner();' in touch
source=r'''
import java.util.*;
@interface NonNull{}
class OwnerCheck {
 static int checks,shown,shownAccount;static long shownPeer;
 static class UserConfig {
  static int selectedAccount;static UserConfig[] slots={new UserConfig(10),new UserConfig(20)};
  long owner;UserConfig(long id){owner=id;}long getClientUserId(){return owner;}
  static UserConfig getInstance(int a){return slots[a];}
 }
 static class NotificationCenter {
  static final int starUserGiftsLoaded=1,appDidLogout=2;
  final HashSet<Integer> events=new HashSet<>();int adds,removes;
  static NotificationCenter[] slots={new NotificationCenter(),new NotificationCenter()};
  static NotificationCenter getInstance(int a){return slots[a];}
  void addWeakObserver(Object o,int id){if(events.add(id))adds++;}
  void removeObserver(Object o,int id){if(events.remove(id))removes++;}
 }
 static class TLRPC {static class Chat{}}
 static class ChatObject{static boolean isChannelAndNotMegaGroup(TLRPC.Chat c){return c!=null;}}
 static class Config{final Val enableGiftsInProfile=new Val();}
 static class Val{boolean get(){return true;}}
 static class MessagesController {final Config config=new Config();static MessagesController getInstance(int a){return new MessagesController();}TLRPC.Chat getChat(long i){return new TLRPC.Chat();}}
 static class Utilities {static float clamp01(float f){return Math.max(0f,Math.min(1f,f));}}
 static class Canvas{}
 static class MotionEvent {static final int ACTION_CANCEL=3,INVALID_POINTER_ID=-1;int getActionMasked(){return ACTION_CANCEL;}}
 static class VelocityTracker {int recycled;void recycle(){recycled++;}}
 static class AccelerateDecelerateInterpolator{}
 static class ValueAnimator{
  interface Listener {void update(ValueAnimator a);}
  float value;int cancels,starts;Listener l;
  static ValueAnimator ofFloat(float a,float b){ValueAnimator v=new ValueAnimator();v.value=b;return v;}
  void setDuration(long x){}void setInterpolator(Object x){}void addUpdateListener(Listener l){this.l=l;}
  void start(){starts++;}void cancel(){cancels++;if(l!=null)l.update(this);}
  Object getAnimatedValue(){return Float.valueOf(value);}void deliver(float x){value=x;if(l!=null)l.update(this);}
 }
 static class View {
  boolean attached;int invalidates;
  protected void onAttachedToWindow(){attached=true;}protected void onDetachedFromWindow(){attached=false;}
  void invalidate(){invalidates++;}boolean isAttachedToWindow(){return attached;}
  int getWidth(){return 320;}int getHeight(){return 320;}
 }
 static class RectF{
  float centerX(){return 100;}float centerY(){return 100;}float width(){return 40;}float height(){return 40;}
  boolean isEmpty(){return false;}
 }
 static class Drawable {int attach,detach;void onAttachedToWindow(){attach++;}void onDetachedToWindow(){detach++;}void disposeDetachedProfileGiftModel(){}}
 static class Bounce{boolean pressed;void setPressed(boolean b){pressed=b;}}
 static class Gift{
  boolean leaving,dragging,returning,starGiftDrawableAttached,frameFront=true,frameValid=true,frameDrawn=true;
  float presence=1,frameAlpha=1,frameDepth=1;
  int frameFrontDrawOrder;
  final String slug="synthetic";Object uniqueGift=new Object();
  final Drawable starGiftDrawable=new Drawable();final Bounce bounce=new Bounce();final RectF bounds=new RectF();
  void releaseGlassDrawable(){} // exact lifecycle in dedicated fixture
 }
 static class StarsController{
  static class GiftsList{final int currentAccount;final long dialogId;GiftsList(int a,long d){currentAccount=a;dialogId=d;}}
 }
 static class StarGiftSheet{
  final int a;final long d;StarGiftSheet(Object c,int a,long d,Object r){this.a=a;this.d=d;}
  StarGiftSheet set(String s,Object g,StarsController.GiftsList l){return this;}
  void show(){shown++;shownAccount=a;shownPeer=d;}
 }
 interface MusicGrooveListener{void onMusicGrooveChanged(float groove);}
 static class ProfileGiftsView extends View{
  final int currentAccount=1;final long dialogId=81;final long profileGiftOwnerId=UserConfig.getInstance(currentAccount).getClientUserId();
  boolean profileGiftOwnerRetired,profileGiftObserversRegistered,profileGiftOrbitsEnabled=true,active=true,framesPrepared;
  boolean gestureOwned,gestureDragged,spinning,spinGesture,musicPlaying;
  float spinVelocity,expandProgress,profileScroll,actionBarProgress,headerAlpha=1,collapseProgress=1,expandY=200;
  float musicClub,musicNight,musicBeat,musicBass,musicEnergy,reportedMusicGroove=-1;
  int activePointerId=MotionEvent.INVALID_POINTER_ID,maxCount=2;
  int cacheUpdates,normalTouches,back,front,overlay,prepares,releases,canceledDrag;
  VelocityTracker spinVelocityTracker;ValueAnimator musicClubAnimator;MusicGrooveListener musicGrooveListener;
  final ArrayList<Gift> gifts=new ArrayList<>(),oldGifts=new ArrayList<>(); final HashSet<Long> giftIds=new HashSet<>();
  Gift pressedGift;StarsController.GiftsList list=new StarsController.GiftsList(1,81);Object resourcesProvider;
  boolean isProfileV2StyleEnabled(){return true;}boolean isReducedMotionEnabled(){return false;}
  int dp(float x){return Math.round(x);}Object getContext(){return this;}
  void continueGiftReturn(Gift g){}void cancelGiftDrag(Gift g){g.dragging=false;canceledDrag++;}
  void disallowParentIntercept(boolean b){if(!b)releases++;}
  void prepareGiftFrames(){prepares++;framesPrepared=true;}
  int shaderReleases;
  void releaseProfileGiftDropShader(){shaderReleases++;} // exact resource state tested in dedicated fixture
  void beginProfileV2SplitLayerFrame(Canvas canvas){} // dedicated actual cache-replay fixture
  void drawGiftLayer(Canvas c,boolean f){if(f)front++;else back++;}
  void drawProfileGiftLightOverlay(Canvas c){overlay++;}
  METHODS
 }
 static void req(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 static ProfileGiftsView fresh(){
  UserConfig.slots[1].owner=20;UserConfig.selectedAccount=0;
  NotificationCenter.slots[1]=new NotificationCenter();shown=0;
  return new ProfileGiftsView();
 }
 static Gift fill(ProfileGiftsView p){Gift g=new Gift();p.gifts.add(g);p.oldGifts.add(g);p.giftIds.add(9L);g.starGiftDrawableAttached=true;
  p.pressedGift=g;p.gestureOwned=true;p.gestureDragged=true;g.dragging=true;g.bounce.pressed=true;p.activePointerId=7;
  p.spinVelocityTracker=new VelocityTracker();p.framesPrepared=true;return g;}
 static void retired(ProfileGiftsView p,Gift g,String why){
  req(p.profileGiftOwnerRetired&&!p.active&&p.gifts.isEmpty()&&p.oldGifts.isEmpty()&&p.giftIds.isEmpty()&&p.list==null,why+" retired view/cache");
  req(p.pressedGift==null&&!p.gestureOwned&&!p.gestureDragged&&p.activePointerId==-1&&p.spinVelocityTracker==null&&p.releases==1,why+" owned gesture released once");
  req(!g.starGiftDrawableAttached&&g.starGiftDrawable.detach==1&&!p.framesPrepared,why+" drawable and prepared layers cleared");
  req(!p.profileGiftObserversRegistered&&NotificationCenter.slots[1].events.isEmpty(),why+" observers removed");
  req(p.musicGrooveListener==null&&p.musicClubAnimator==null&&!p.musicPlaying,why+" visual listener/animator retired");
 }
 public static void main(String[] a){
  if(a[0].equals("baseline")){
   ProfileGiftsView p=fresh();UserConfig.slots[1].owner=999;
   req(!p.supportsProfileGiftOrbits(),"retained flying gift view still accepts a different owner of its slot");return;
  }
  for(int route=0;route<10;route++){
   ProfileGiftsView p=fresh();p.onAttachedToWindow();Gift g=fill(p);
   int before=p.cacheUpdates;int[] callbacks={0};p.setMusicGrooveListener(x->callbacks[0]++);
   p.setMusicPlaying(true);ValueAnimator old=p.musicClubAnimator;int cb0=callbacks[0];
   req(NotificationCenter.slots[1].adds==2&&p.profileGiftObserversRegistered,"matching viewing account registers both observers");
   if(route==0){UserConfig.slots[1].owner=0;p.didReceivedNotification(NotificationCenter.appDidLogout,1);}
   else{
    UserConfig.slots[1].owner=999;
    switch(route){
     case 1:p.update();break;
     case 2:p.drawBackLayer(new Canvas());break;
     case 3:p.dispatchDraw(new Canvas());break;
     case 4:req(p.onTouchEvent(new MotionEvent()),"retired owned terminal remains consumed");break;
     case 5:p.onGiftClick(g);break;
     case 6:p.notifyMusicGrooveChanged();break;
     case 7:old.deliver(.8f);break;
     case 8:p.onDetachedFromWindow();p.onAttachedToWindow();break;
     case 9:p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,1,81L);break;
    }
   }
   retired(p,g,"route "+route);
   req(p.shaderReleases==(route==8?2:1),"owner retirement drops shader, including invalid-owner detach");
   req(shown==0&&p.cacheUpdates==before&&p.back==0&&p.front==0&&p.overlay==0,"no retired native route/cache/draw");
   req(callbacks[0]==cb0&&old.cancels==1,"no stale groove callback, cancel animator once");
   req(p.getGiftUnder(100,100)==null,"retired hit absent");
   UserConfig.slots[1].owner=20; // once retired, restoring numeric owner cannot resurrect view
   p.update();p.drawBackLayer(new Canvas());p.dispatchDraw(new Canvas());p.setMusicPlaying(true);old.deliver(.9f);
   p.setMusicGrooveListener(x->callbacks[0]++);p.onGiftClick(g);
   req(!p.supportsProfileGiftOrbits()&&p.cacheUpdates==before&&shown==0&&callbacks[0]==cb0
       &&old.cancels==1&&g.starGiftDrawable.detach==1&&NotificationCenter.slots[1].removes==2
       &&p.shaderReleases==(route==8?2:1),"idempotent permanent retirement");
  }
  ProfileGiftsView p=fresh();p.onAttachedToWindow();Gift g=fill(p);
  req(p.profileGiftOwnerId==20&&UserConfig.selectedAccount==0&&p.supportsProfileGiftOrbits(),"valid viewing slot despite selected mismatch");
  req(p.getGiftUnder(100,100)==g,"valid same-owner hit");
  p.onGiftClick(g);req(shown==1&&shownAccount==1&&shownPeer==81,"valid explicit account native route");
  int before=p.cacheUpdates;p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,0,81L);
  p.didReceivedNotification(NotificationCenter.appDidLogout,0);req(p.cacheUpdates==before&&!p.profileGiftOwnerRetired,"foreign slot ignored");
  p.didReceivedNotification(NotificationCenter.starUserGiftsLoaded,1,81L);req(p.cacheUpdates==before+1,"same owner event passes actual guard");
  p.drawBackLayer(new Canvas());p.dispatchDraw(new Canvas());req(p.back==1&&p.front==1&&p.overlay==1,"prepared layers valid");
  p.onDetachedFromWindow();req(!p.profileGiftOwnerRetired&&p.gifts.contains(g)&&g.starGiftDrawable.detach==1,"valid detach retains model");
  req(p.shaderReleases==1,"valid detach retires shader but retains model");
  p.onAttachedToWindow();req(p.profileGiftObserversRegistered&&g.starGiftDrawable.attach==1,"valid reattach registers current owner");
  UserConfig.slots[1].owner=0;ProfileGiftsView zero=new ProfileGiftsView();zero.onAttachedToWindow();
  req(zero.profileGiftOwnerRetired&&zero.cacheUpdates==0&&!zero.profileGiftObserversRegistered,"no authenticated owner cannot preload");
  System.out.println("PASS: "+checks+" owner-scope/retirement assertions over ten entry routes (synthetic)");
 }
}
'''.replace('METHODS',methods+'\n'+update+'\n'+touch)
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'OwnerCheck.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'OwnerCheck',mode],check=True)
