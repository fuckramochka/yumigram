#!/usr/bin/env python3
"""Execute exact gift touch/setters with synthetic MotionEvent/parent stubs; no real gifts or network."""
import subprocess, sys, tempfile
from pathlib import Path
root=Path(__file__).resolve().parents[2]
path=Path(sys.argv[1]) if len(sys.argv)>1 else root/'TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java'
p=path.read_text()
def method(sig):
 a=p.find(sig)
 if a<0:return ''
 b=p.index('{',a)+1
 depth=1
 while depth:
  depth+=(p[b]=='{')-(p[b]=='}');b+=1
 return p[a:b]
sigs=['public void setActive(', 'public void setExpandProgress(', 'public void setCollapseProgress(',
 'public void setProfileScroll(', 'public void setProfileGiftOrbitsEnabled(', 'public void setHeaderAlpha(',
 'public void setActionBarActionMode(', 'protected void onDetachedFromWindow()', 'private void releaseProfileGiftDrawables(',
 'private boolean isProfileGiftGestureEligible()', 'private void cancelProfileGiftGestureIfHidden()',
 'private boolean cancelProfileGiftGesture()', 'public boolean onTouchEvent(', 'private boolean hasRenderedLiveOrbitGift()',
 'private void disallowParentIntercept(', 'private void recycleSpinVelocityTracker(', 'private float softenDragAxis(',
 'public void setProfileV2PillHitTest(']
methods='\n'.join(method(s) for s in sigs)
source=r'''
import java.util.*;
class GiftGestureCheck {
 static int dp(float d){return Math.round(d);}
 static class Utilities {static float clamp01(float f){return Math.max(0f,Math.min(1f,f));}}
 static class Parent { boolean locked; int releases; void requestDisallowInterceptTouchEvent(boolean v){locked=v;if(!v)releases++;}}
 static class View {
  Parent parent=new Parent(); int invalidates;
  Parent getParent(){return parent;} int getWidth(){return 320;} int getHeight(){return 300;}
  void invalidate(){invalidates++;} protected void onDetachedFromWindow(){} public boolean onTouchEvent(MotionEvent event){return false;}
 }
 static class MotionEvent {
  static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5,ACTION_POINTER_UP=6,INVALID_POINTER_ID=-1;
  final int action,index; final int[] ids; final float[] xs,ys; final long t;
  MotionEvent(int action,int index,long t,int[] ids,float[] xs,float[] ys){this.action=action;this.index=index;this.t=t;this.ids=ids;this.xs=xs;this.ys=ys;}
  int getActionMasked(){return action;} int getActionIndex(){return index;}
  int getPointerId(int i){return ids[i];}
  int findPointerIndex(int id){for(int i=0;i<ids.length;i++)if(ids[i]==id)return i;return -1;}
  float getX(){return getX(0);} float getY(){return getY(0);}
  float getRawX(){return getX()+10f;} float getRawY(){return getY()+20f;}
  float getX(int i){return xs[i];} float getY(int i){return ys[i];} long getEventTime(){return t;}
 }
 static class VelocityTracker {
  static int recycled; static VelocityTracker obtain(){return new VelocityTracker();}
  void addMovement(MotionEvent e){} void computeCurrentVelocity(int n){}
  float getXVelocity(int id){return 100f;}float getXVelocity(){return 100f;}
  void recycle(){recycled++;}
 }
 static class Bounce{boolean pressed;void setPressed(boolean f){pressed=f;}}
 static class Box{float centerX(){return 100;} float centerY(){return 100;}}
 static class Drawable{void onDetachedToWindow(){}void disposeDetachedProfileGiftModel(){}}
 static class Gift{
  boolean dragging,returning,starGiftDrawableAttached,leaving,frameValid=true,frameDrawn=true,frameBodyVisible=true; float frameAlpha=1f; float dragOffsetX,dragOffsetY,dragX,dragY,velocityX,velocityY,stretchX,stretchY;
  final Box bounds=new Box(); final Bounce bounce=new Bounce(); Drawable starGiftDrawable;
  void releaseGlassDrawable(){} // engine registration tested independently
 }
 static class NotificationCenter {
  static final int starUserGiftsLoaded=1; static NotificationCenter getInstance(int a){return new NotificationCenter();}
  void removeObserver(Object o,int id){}
 }
 interface ProfileV2PillHitTest {boolean hit(float x,float y);}
 static class ProfileGiftsView extends View {
  ProfileV2PillHitTest profileV2PillHitTest;
  boolean active=true, profileGiftOrbitsEnabled=true, isOpening,expandIsRising,gestureOwned,gestureDragged,spinning,spinGesture;
  float expandProgress,collapseProgress=1f,previousExpandProgress,profileScroll,actionBarProgress,headerAlpha=1,spinAreaBottom=200,spinVelocity,spinOffset;
  int activePointerId=MotionEvent.INVALID_POINTER_ID,currentAccount=0,touchSlop=8,clicks,canceled,continued,released;
  float downX,downY,lastX,lastY; long lastTouchTime;
  VelocityTracker spinVelocityTracker;
  final Gift gift=new Gift();final ArrayList<Gift> gifts=new ArrayList<>(List.of(gift));Gift pressedGift;
  boolean supportsProfileGiftOrbits(){return profileGiftOrbitsEnabled;}
  // Current owner in this input-only harness; retirement tested separately.
  boolean isProfileGiftOwnerCurrent(){return true;}
  boolean ensureProfileGiftOwnerCurrent(){return true;}
  int shaderReleases;
  void releaseProfileGiftDropShader(){shaderReleases++;} // resource ownership tested independently
  void retireProfileGiftOwner(){}
  void unregisterProfileGiftObservers(){}
  void notifyMusicGrooveChanged(){}
  Gift getGiftUnder(float x,float y){return x==100&&y==100?gift:null;}
  void cancelGiftDrag(Gift g){canceled++;g.dragging=false;}
  void continueGiftReturn(Gift g){continued++;}
  void alignGiftToFrontOrbit(Gift g){} void beginGiftReturn(Gift g){released++;g.returning=true;}
  void onGiftClick(Gift g){clicks++;}
  METHODS
 }
 static MotionEvent e(int type,int id,float x,float y,long t){return new MotionEvent(type,0,t,new int[]{id},new float[]{x},new float[]{y});}
 static MotionEvent multi(int type,int index){return new MotionEvent(type,index,30,new int[]{7,9},new float[]{100,130},new float[]{100,140});}
 static void check(boolean b,String reason){if(!b)throw new AssertionError(reason);}
 static void down(ProfileGiftsView v,boolean hit){check(v.onTouchEvent(e(0,7,hit?100:10,100,0)),"down");}
 static void move(ProfileGiftsView v,boolean hit){check(v.onTouchEvent(e(2,7,hit?140:55,100,20)),"move");}
 static void clear(ProfileGiftsView v,String why){check(!v.parent.locked&&!v.gestureOwned&&!v.gestureDragged&&!v.spinning&&!v.spinGesture&&v.pressedGift==null&&v.spinVelocityTracker==null&&v.activePointerId==-1&&!v.gift.bounce.pressed,why);}
 static void visibleGate(ProfileGiftsView v,int which){switch(which){
  case 0:v.setActive(false);break;
  case 1:v.setHeaderAlpha(0);break;
  case 2:v.setExpandProgress(.03f);break;
  case 3:v.setCollapseProgress(.2f,false);break;
  case 4:v.setProfileScroll(20);break;
  case 5:v.setProfileGiftOrbitsEnabled(false);break;
  case 6:v.setActionBarActionMode(1);break;
  case 7:v.onDetachedFromWindow();break;
  case 8:v.expandProgress=.03f;v.onTouchEvent(e(3,7,100,100,40));break;
  default:v.expandProgress=.03f;v.onTouchEvent(e(1,7,100,100,40));break;
 }}
 public static void main(String[] a){
  if(a.length>0){
   ProfileGiftsView v=new ProfileGiftsView();down(v,true);move(v,true);v.expandProgress=.03f;v.onTouchEvent(e(3,7,140,100,40));clear(v,"hidden CANCEL leaves parent interception and pressedGift");return;
  }
  int count=0;
  for(boolean hit:new boolean[]{false,true})for(boolean dragged:new boolean[]{false,true})for(int gate=0;gate<10;gate++){
   ProfileGiftsView v=new ProfileGiftsView();down(v,hit);if(dragged)move(v,hit);visibleGate(v,gate);
   clear(v,"gate "+gate+" hit="+hit+" dragged="+dragged);
   check(v.shaderReleases==(gate==7?1:0),"detach alone retires shader in gesture-only fixture");
   check(v.clicks==0,"hidden must not click");check(v.spinVelocity==0,"hidden must not continue spin");
   if(hit&&dragged)check(v.canceled==1,"drag canceled exactly once");
   count++;
  }
  for(boolean hit:new boolean[]{false,true})for(boolean dragged:new boolean[]{false,true}){
   ProfileGiftsView v=new ProfileGiftsView();down(v,hit);if(dragged)move(v,hit);
   check(v.onTouchEvent(multi(6,1)),"non-active pointer up remains consumed");
   check(v.activePointerId==7&&(hit?v.pressedGift==v.gift:v.spinGesture),"non-active pointer must not end owner");
   check(v.onTouchEvent(e(1,7,100,100,50)),"normal owner UP");
   clear(v,"normal up clears");
   check(v.clicks==(hit&&!dragged?1:0),"normal explicit click only");
   if(hit&&dragged)check(v.released==1,"drag releases normally");
   count++;
   v=new ProfileGiftsView();down(v,hit);if(dragged)move(v,hit);
   check(v.onTouchEvent(multi(6,0)),"owner pointer UP");
   clear(v,"owner pointer up clears");check(v.clicks==0,"owner pointer up never becomes click");count++;
   v=new ProfileGiftsView();down(v,hit);
   check(v.onTouchEvent(e(2,9,120,100,20)),"missing active move");
   clear(v,"missing active pointer cancels");check(v.clicks==0,"no click");count++;
  }
  ProfileGiftsView v=new ProfileGiftsView();down(v,true);v.onTouchEvent(e(3,7,100,100,20));clear(v,"visible cancel");count++;
  v=new ProfileGiftsView();v.setProfileGiftOrbitsEnabled(false);check(!v.onTouchEvent(e(0,7,100,100,0)),"inactive pass-through");clear(v,"idle false");count++;
  v=new ProfileGiftsView();down(v,false);check(!v.onTouchEvent(e(2,7,10,180,20)),"vertical list swipe remains passed through");check(!v.parent.locked&&!v.spinGesture,"vertical unlock");count++;
  for(int i=0;i<6;i++) {
   v=new ProfileGiftsView();
   switch(i) {
    case 0:v.gift.leaving=true;break;
    case 1:v.gift.frameValid=false;break;
    case 2:v.gift.frameDrawn=false;break;
    case 3:v.gift.frameAlpha=.01f;break;
    case 4:v.gift.frameBodyVisible=false;break;
    default:v.gifts.clear();break;
   }
   check(!v.onTouchEvent(e(0,7,10,100,0)),"header gesture with no rendered live gift must pass through");
   check(!v.spinGesture&&v.spinVelocityTracker==null&&!v.parent.locked,"no hidden spin owner");
   count++;
  }
  // V2 rest: the whole music/balance island is above the action buttons,
  // within the blank orbit-spin catchment. The topmost gift overlay must
  // decline a blank DOWN on each actual visible capsule, not swallow its tap.
  v=new ProfileGiftsView();v.spinAreaBottom=248;
  v.profileV2PillHitTest=(x,y)-> y>=208+20 && y<232+20 && ((x>=50+10&&x<150+10)||(x>=158+10&&x<250+10));
  for(float x:new float[]{50f,100f,149f,158f,200f,249f})for(float y:new float[]{208f,220f,231f}) {
   check(!v.onTouchEvent(e(0,7,x,y,0)),"visible capsule blank DOWN reaches native child");
   clear(v,"declining music/balance capsule keeps no spin owner");count++;
  }
  check(v.onTouchEvent(e(0,7,154,220,0)),"gap between capsules remains spin eligible");
  v.onTouchEvent(e(3,7,154,220,5));clear(v,"gap cancel");count++;
  check(v.onTouchEvent(e(0,7,260,220,0)),"side blank region remains spin eligible");
  v.onTouchEvent(e(3,7,260,220,5));clear(v,"side cancel");count++;
  v.profileV2PillHitTest=(x,y)->true;
  check(v.onTouchEvent(e(0,7,100,100,0)),"visibly hit gift keeps priority over pill callback");
  check(v.onTouchEvent(e(1,7,100,100,50)),"gift up");
  check(v.clicks==1,"real gift click preserved");clear(v,"gift clear");count++;
  v.profileV2PillHitTest=null;
  check(v.onTouchEvent(e(0,7,100,220,0)),"legacy/no V2 callback unchanged");
  v.onTouchEvent(e(3,7,100,220,5));clear(v,"legacy clear");count++;
  System.out.println("PASS: "+count+" actual source gift gesture lifecycle cases (synthetic MotionEvent/parent, traversal, pointer ownership, click/drag)");
 }
}
'''.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'GiftGestureCheck.java'
 f.write_text(source)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'GiftGestureCheck']+(['baseline'] if 'baseline' in sys.argv[2:] else []),check=True)
