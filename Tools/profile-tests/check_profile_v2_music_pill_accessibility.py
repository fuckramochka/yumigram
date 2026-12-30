#!/usr/bin/env python3
"""Real music/balance accessibility methods, host model of Android View/ViewGroup contracts."""
from pathlib import Path
import tempfile, subprocess,sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
music=(ui/"Components/ProfileMusicView.java").read_text()
profile=(ui/"ProfileActivity.java").read_text()
assert "avatarContainer2.addView(musicView, LayoutHelper.createFrame(-1, -1));" in profile
assert "avatarContainer2.addView(balanceView, LayoutHelper.createFrame(-1, -1));" in profile
assert "dp(37)" in music and "dp(profileV2 ? 24 : 17)" in music
def method(s,sig):
    a=s.index(sig); b=s.index("{",a)+1; d=1
    while d:
        d+=(s[b]=="{")-(s[b]=="}");b+=1
    return s[a:b]
methods="\n".join(method(music,s) for s in (
 "private boolean hasVisibleProfileV2Pill()", "private Rect profileV2PillBoundsOnScreen()",
 "public void onInitializeAccessibilityNodeInfo(", "protected boolean dispatchHoverEvent(",
 "protected void onDetachedFromWindow()", "public boolean performAccessibilityAction(") if s in music)
if methods:
    assert "if (profileV2) rect.setEmpty();" in music
# Android View.java (android-16.0.0_r1): default bounds are drawing rect
# and clipped screen/window rect; click dispatch uses isClickable, not pill rect.
# ViewGroup.java dispatchHoverEvent visits topmost first and retains even
# unhandled targets in its hover list, synthesizing enter/move/exit as needed.
harness=r"""
import java.util.*;
class Rect {
 int left,top,right,bottom;
 Rect(){} Rect(int l,int t,int r,int b){set(l,t,r,b);}Rect(Rect r){set(r);}
 void set(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
 void set(Rect v){set(v.left,v.top,v.right,v.bottom);}
 void setEmpty(){set(0,0,0,0);}
 boolean intersect(Rect r){
  int l=Math.max(left,r.left),t=Math.max(top,r.top),rr=Math.min(right,r.right),b=Math.min(bottom,r.bottom);
  if(l>=rr||t>=b)return false;set(l,t,rr,b);return true;
 }
 void offset(int x,int y){left+=x;right+=x;top+=y;bottom+=y;}
 boolean same(int l,int t,int r,int b){return left==l&&top==t&&right==r&&bottom==b;}
 public String toString(){return left+","+top+","+right+","+bottom;}
}
class RectF {
 float left,top,right,bottom;
 RectF(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
 RectF(RectF r){this(r.left,r.top,r.right,r.bottom);}
 void setEmpty(){left=top=right=bottom=0;}
 boolean isEmpty(){return left>=right||top>=bottom;}
 boolean contains(float x,float y){return left<=x&&x<right&&top<=y&&y<bottom;}
 void offset(float x,float y){left+=x;right+=x;top+=y;bottom+=y;}
 void roundOut(Rect r){r.set((int)Math.floor(left),(int)Math.floor(top),(int)Math.ceil(right),(int)Math.ceil(bottom));}
}
class Matrix {
 float sx=1,sy=1,tx,ty;
 Matrix(){} Matrix(float sx,float sy,float tx,float ty){this.sx=sx;this.sy=sy;this.tx=tx;this.ty=ty;}
 void postConcat(Matrix m){tx=m.sx*tx+m.tx;ty=m.sy*ty+m.ty;sx*=m.sx;sy*=m.sy;}
 void mapPoints(float[] v){v[0]=v[0]*sx+tx;v[1]=v[1]*sy+ty;}
 void mapRect(RectF r){
  float a=r.left*sx+tx,b=r.right*sx+tx,c=r.top*sy+ty,d=r.bottom*sy+ty;
  r.left=Math.min(a,b);r.right=Math.max(a,b);r.top=Math.min(c,d);r.bottom=Math.max(c,d);
 }
}
class Build {static class VERSION {static int SDK_INT=36;}}
class Bundle {}
class MotionEvent {
 static final int ACTION_HOVER_ENTER=9,ACTION_HOVER_MOVE=7,ACTION_HOVER_EXIT=10;
 int action;float x,y;
 MotionEvent(int a,float x,float y){action=a;this.x=x;this.y=y;}
 int getActionMasked(){return action;}float getX(){return x;}float getY(){return y;}
 static MotionEvent obtain(MotionEvent e){return new MotionEvent(e.action,e.x,e.y);}
 void setAction(int a){action=a;}void recycle(){}
}
class AccessibilityNodeInfo {
 static final int ACTION_CLICK=16,ACTION_LONG_CLICK=32,ACTION_FOCUS=1,ACTION_ACCESSIBILITY_FOCUS=64,ACTION_CLEAR_ACCESSIBILITY_FOCUS=128;
 static class AccessibilityAction{
  static final AccessibilityAction ACTION_CLICK=new AccessibilityAction(16),ACTION_LONG_CLICK=new AccessibilityAction(32),
    ACTION_FOCUS=new AccessibilityAction(1),ACTION_ACCESSIBILITY_FOCUS=new AccessibilityAction(64);
  int id;AccessibilityAction(int id){this.id=id;}
 }
 Set<Integer> actions=new HashSet<>(Arrays.asList(16,32,1,64,128));
 boolean visible=true,clickable=true,longClickable=true,focusable=true;
 Rect screen=new Rect(),parent=new Rect(),window=new Rect();
 void getBoundsInScreen(Rect r){r.set(screen);}void setBoundsInScreen(Rect r){screen.set(r);}
 void setBoundsInParent(Rect r){parent.set(r);}void setBoundsInWindow(Rect r){window.set(r);}
 boolean isVisibleToUser(){return visible;}void setVisibleToUser(boolean b){visible=b;}
 void setClickable(boolean b){clickable=b;}void setLongClickable(boolean b){longClickable=b;}
 void setFocusable(boolean b){focusable=b;}void removeAction(AccessibilityAction a){actions.remove(a.id);}
 void recycle(){}
}
interface ViewParent{}
class View implements ViewParent{
 static final int VISIBLE=0;
 ViewParent parent;
 Matrix matrix=new Matrix();
 Rect clipped=new Rect(100,200,420,237);
 int screenX=100,screenY=200,windowOffsetX=30,windowOffsetY=40,windowVisibility;
 float alpha=1;boolean attached=true,shown=true,enabled=true,visible=true;
 int clicks,longClicks,focusClicks,clears,hoverEnters,hoverExits;
 boolean nativeHovered;
 ViewParent getParent(){return parent;}Matrix getMatrix(){return matrix;}
 void getLocationOnScreen(int[] v){v[0]=screenX;v[1]=screenY;}
 void getLocationInWindow(int[] v){v[0]=screenX-windowOffsetX;v[1]=screenY-windowOffsetY;}
 float getAlpha(){return alpha;}boolean isAttachedToWindow(){return attached;}
 boolean isShown(){return shown;}int getWindowVisibility(){return windowVisibility;}boolean isEnabled(){return enabled;}
 public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n){
  n.parent.set(0,0,320,37);n.screen.set(clipped);n.window.set(clipped);n.window.offset(-windowOffsetX,-windowOffsetY);
  n.visible=visible; if(!enabled){n.actions.remove(16);n.actions.remove(32);}
 }
 AccessibilityNodeInfo createAccessibilityNodeInfo(){AccessibilityNodeInfo n=new AccessibilityNodeInfo();onInitializeAccessibilityNodeInfo(n);return n;}
 public boolean performAccessibilityAction(int a,Bundle b){
  if(a==16){clicks++;return true;}if(a==32){longClicks++;return true;}
  if(a==1||a==64){focusClicks++;return true;}if(a==128){clears++;return true;}return false;
 }
 protected boolean dispatchHoverEvent(MotionEvent e){
  int a=e.action;
  if(a==MotionEvent.ACTION_HOVER_EXIT){if(nativeHovered){hoverExits++;nativeHovered=false;}return true;}
  if(a==MotionEvent.ACTION_HOVER_ENTER||a==MotionEvent.ACTION_HOVER_MOVE){
   if(!nativeHovered){hoverEnters++;nativeHovered=true;}return true;
  }
  return false;
 }
 protected void onDetachedFromWindow(){nativeHovered=false;}
}
class Pill extends View {
 boolean profileV2=true,profileV2PillHovered;
 float currentHeight=21;
 RectF rect=new RectF(35,6,145,30);
 void retireProfileV2PillGesture(){}
 METHODS
}
class Router {
 // Android ViewGroup: top first, remembers unhandled children, synthesizes
 // enter on new MOVE and move/exit to abandoned children.
 List<Pill> hovered=new ArrayList<>();
 final Pill[] children;
 Router(Pill top,Pill bottom){children=new Pill[]{top,bottom};}
 void dispatch(int action,float x,float y){
  List<Pill> remaining=new ArrayList<>(hovered);hovered.clear();
  if(action!=MotionEvent.ACTION_HOVER_EXIT){
   for(Pill c:children){
    boolean old=remaining.remove(c);hovered.add(c);
    boolean handled=false;
    if(action==MotionEvent.ACTION_HOVER_ENTER&&!old)handled=c.dispatchHoverEvent(new MotionEvent(action,x,y));
    if(action==MotionEvent.ACTION_HOVER_MOVE){
     if(!old)handled=c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_ENTER,x,y));
     handled|=c.dispatchHoverEvent(new MotionEvent(action,x,y));
    }
    if(handled)break;
   }
  }
  for(Pill c:remaining){
   if(action==MotionEvent.ACTION_HOVER_MOVE)c.dispatchHoverEvent(new MotionEvent(action,x,y));
   c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_EXIT,x,y));
  }
 }
}
class PillAccessibilityCheck {
 static int checks;
 static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
 static void bounds(AccessibilityNodeInfo n,int l,int t,int r,int b,String label){
  check(n.screen.same(l,t,r,b),label+" got "+n.screen);
 }
 static void hidden(Pill p,String why){
  AccessibilityNodeInfo n=p.createAccessibilityNodeInfo();
  check(!n.visible&&!n.clickable&&!n.longClickable&&!n.focusable,why+" no visible actions");
  check(n.screen.same(0,0,0,0)&&n.parent.same(0,0,0,0),why+" empty rect");
  check(!p.performAccessibilityAction(16,null)&&!p.performAccessibilityAction(32,null),why+" no clicks");
  check(!p.performAccessibilityAction(64,null),why+" no accessibility focus");
  check(p.performAccessibilityAction(128,null),why+" permits clear focus");
 }
 public static void main(String[] args){
  Pill music=new Pill(),balance=new Pill();balance.rect=new RectF(153,6,285,30);
  AccessibilityNodeInfo a=music.createAccessibilityNodeInfo(),b=balance.createAccessibilityNodeInfo();
  bounds(a,135,206,245,230,"music node drawn capsule, not full-width host");
  bounds(b,253,206,385,230,"balance node drawn capsule, not full-width host");
  check(a.screen.right<b.screen.left,"siblings separate");
  check(a.parent.same(35,6,145,30)&&a.window.same(105,166,215,190),"local and window bounds");
  check(music.performAccessibilityAction(16,null)&&music.clicks==1,"native click exactly once");
  check(balance.performAccessibilityAction(32,null)&&balance.longClicks==1,"native long click exactly once");
  music.clipped.set(155,200,210,225);bounds(music.createAccessibilityNodeInfo(),155,206,210,225,"framework parent clipping");
  music.clipped.set(260,200,420,237);hidden(music,"pill fully clipped while host visible");
  music.clipped.set(100,200,420,237);music.rect=new RectF(35,6,35,30);hidden(music,"zero width");
  music.rect=new RectF(35,6,145,30);music.currentHeight=0;hidden(music,"collapsed");
  music.currentHeight=21;music.alpha=0;hidden(music,"transparent");
  music.alpha=1;music.visible=false;hidden(music,"ancestor invisible");music.visible=true;
  music.shown=false;hidden(music,"hidden");music.shown=true;
  music.attached=false;hidden(music,"detached");music.attached=true;
  music.windowVisibility=8;hidden(music,"window hidden");music.windowVisibility=0;
  music.enabled=false;
  check(!music.performAccessibilityAction(16,null)&&!music.performAccessibilityAction(32,null),"disabled direct actions");
  check(music.performAccessibilityAction(64,null),"visible disabled capsule remains focusable for announcement");
  music.enabled=true;
  View parent=new View();parent.matrix=new Matrix(.5f,2f,29,30);music.parent=parent;
  music.matrix=new Matrix(2f,.5f,13,14);
  music.screenX=40;music.screenY=70;music.clipped.set(0,0,400,400);
  bounds(music.createAccessibilityNodeInfo(),75,76,185,100,"ancestor scale + screen anchor");
  music.matrix=new Matrix(.5f,1,13,14);
  bounds(music.createAccessibilityNodeInfo(),48,82,77,130,"non-unit combined matrix");
  music.parent=null;music.matrix=new Matrix();music.screenX=100;music.screenY=200;
  music.clipped.set(100,200,420,237);
  Build.VERSION.SDK_INT=24;bounds(music.createAccessibilityNodeInfo(),135,206,245,230,"pre-34 screen bounds");
  Build.VERSION.SDK_INT=36;
  // Parent layout is identical in RTL: use measured rects, not mirroring guessed bounds.
  music.rect=new RectF(175,6,285,30);balance.rect=new RectF(35,6,167,30);
  bounds(music.createAccessibilityNodeInfo(),275,206,385,230,"actual mirrored capsule");
  bounds(balance.createAccessibilityNodeInfo(),135,206,267,230,"actual companion rectangle");
  music.rect=new RectF(35,6,145,30);balance.rect=new RectF(153,6,285,30);
  Router router=new Router(balance,music);
  router.dispatch(9,70,15);
  check(music.hoverEnters==1&&balance.hoverEnters==0,"top full-width companion declines music hover");
  router.dispatch(7,70,15);check(music.hoverEnters==1,"no duplicate native enter");
  router.dispatch(7,200,15);check(music.hoverExits==1&&balance.hoverEnters==1,"music exit, balance native enter");
  router.dispatch(7,149,15);check(balance.hoverExits==1&&music.hoverEnters==1,"gap exits no target");
  router.dispatch(7,70,15);check(music.hoverEnters==2&&balance.hoverEnters==1,"music reenter from gap");
  router.dispatch(10,70,15);check(music.hoverExits==2&&balance.hoverExits==1,"single native exit");
  music.rect=new RectF(35,6,35,30);router.dispatch(9,70,15);
  check(music.hoverEnters==2&&balance.hoverEnters==1,"zero-width capsule no hover");
  router.dispatch(10,70,15);
  music.rect=new RectF(35,6,145,30);
  music.onDetachedFromWindow();hidden(music,"same host reattach awaits fresh draw");
  music.profileV2=false;
  bounds(music.createAccessibilityNodeInfo(),100,200,420,237,"legacy node unchanged");
  check(music.performAccessibilityAction(16,null),"legacy native click unchanged");
  check(music.dispatchHoverEvent(new MotionEvent(9,315,15)),"legacy native hover unchanged");
  System.out.println("PASS: "+checks+" actual V2 capsule bounds, clipping, native actions, two-host hover and legacy checks");
 }
}
""".replace("METHODS",methods)
with tempfile.TemporaryDirectory() as t:
    f=Path(t)/"PillAccessibilityCheck.java";f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",t,str(f)],check=True)
    subprocess.run(["java","-cp",t,"PillAccessibilityCheck"],check=True)

# Direct native touch branch source, including visibility and ownership teardown.
touch_methods = '\n'.join(method(music,sig) for sig in (
 'private boolean hasVisibleProfileV2Pill()', 'private boolean isProfileScrubCurrent()', 'private void cancelProfileScrub()', 'private boolean commitProfileScrub()',
 'public boolean dispatchTouchEvent(MotionEvent event)', 'protected void onDetachedFromWindow()', 'private boolean isProfileV2PillTouchVisible()', 'private void retireProfileV2PillGesture()',
 'public void setAlpha(float alpha)', 'public void setVisibility(int visibility)', 'public void updatePosition(float y, float newHeight)', 'public void setProfileV2(boolean enabled)') if sig in music)
touch_methods += '\n' + method(music,'private final Runnable longPressRunnable = () -> {') + ';'
touch_fixture = r'''class PillHarness {
 static final class MotionEvent {static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5,ACTION_POINTER_UP=6;int action;float x,y;MotionEvent(int a,float x,float y){action=a;this.x=x;this.y=y;}int getActionMasked(){return action;}float getX(){return x;}float getY(){return y;}}
 static final class RectF {float l,t,r,b;RectF(float l,float t,float r,float b){this.l=l;this.t=t;this.r=r;this.b=b;}boolean contains(float x,float y){return l<=x&&x<r&&t<=y&&y<b;}boolean isEmpty(){return l>=r||t>=b;}float width(){return r-l;}void setEmpty(){l=t=r=b=0;}}
 static final class Utilities {static float clamp01(float f){return Math.max(0,Math.min(1,f));}}
 static final class SystemClock {static long uptimeMillis(){return 1L;}}
 static final class MessageObject {}
 static final class MediaController {
   static MediaController singleton=new MediaController();static MediaController getInstance(){return singleton;}MessageObject current;int generation=1,seeks;float fraction;boolean downloading;
   MessageObject getPlayingMessageObject(){return current;}int getPlaybackGeneration(){return generation;}
   boolean isPlayingMessage(MessageObject o){return o==current;}boolean isDownloadingCurrentMessage(){return downloading;}
   boolean seekToProgress(MessageObject msg,float f){if(msg!=current)return false;seeks++;fraction=f;return true;}
 }
 static final class Parent {boolean locked;int releases;void requestDisallowInterceptTouchEvent(boolean d){locked=d;if(!d)releases++;}}
 static class View {static final int VISIBLE=0;float alpha=1;boolean attached=true,shown=true,enabled=true,clickable=true,longClickable=true;int windowVisibility,clicks,longClicks;Parent parent=new Parent();Runnable pending;
   float getAlpha(){return alpha;}boolean isAttachedToWindow(){return attached;}boolean isShown(){return shown;}int getWindowVisibility(){return windowVisibility;}boolean isEnabled(){return enabled;}boolean isClickable(){return clickable;}
   void setAlpha(float a){alpha=a;} int visibility; void setVisibility(int v){visibility=v;shown=v==VISIBLE;} int getVisibility(){return visibility;} void setTranslationY(float y){}
   Parent getParent(){return parent;}void postDelayed(Runnable r,long d){pending=r;}void removeCallbacks(Runnable r){if(pending==r)pending=null;}
   boolean performClick(){clicks++;return true;} boolean performLongClick(){if(!longClickable)return false;longClicks++;return true;}
   void runPending(){Runnable r=pending;pending=null;if(r!=null)r.run();}void invalidate(){}protected void onDetachedFromWindow(){attached=false;}
 }
 static class ButtonBounce {boolean pressed;void setPressed(boolean v){pressed=v;}boolean isPressed(){return pressed;}}
 static class Pill extends View {
   boolean profileV2=true,profileV2PillHovered,touchCaptured,scrubStarted,gestureMoved,longPressTriggered;float currentHeight=21,touchDownX,touchDownY,scrubStart,scrubFraction=-1,playbackProgress,playbackProgressAnchor;long playbackProgressAnchorTime;
   MessageObject touchPlaybackMessage,profilePlaybackMessage;int touchPlaybackGeneration,touchSlop=8;
   RectF rect=new RectF(0,0,100,30);ButtonBounce bounce=new ButtonBounce();float getProfilePlaybackProgress(){return playbackProgress;}
   Pill trailingView; Object radialGradient,profileV2PlaybackDocument;boolean hasMusicDocument;CharSequence authorText,titleText;
   int dp(float value){return (int)value;}void updateMusicText(){}void setText(CharSequence a,CharSequence b){}
   METHODS
   boolean event(int a,float x,float y){return dispatchTouchEvent(new MotionEvent(a,x,y));}boolean down(){return event(0,10,12);}boolean up(){return event(1,10,12);}
 }
 static int checks,failures;
 static void check(boolean b,String msg){checks++;if(!b){failures++;System.out.println("FAIL:"+msg);}}
 public static void main(String[] args){
   Pill a=new Pill();check(a.down()&&a.up()&&a.clicks==1&&a.pending==null,"visible native click once");check(!a.touchCaptured&&!a.bounce.pressed,"native release cleared");
   Pill b=new Pill();b.rect=new RectF(120,0,200,30);check(!b.down()&&b.clicks==0,"companion declines outside its capsule");check(b.event(0,140,10)&&b.event(1,140,10)&&b.clicks==1,"visible wallet-like companion click once");
   for(int k=0;k<5;k++){
    Pill x=new Pill(); switch(k){case 0:x.alpha=0;break;case 1:x.enabled=false;break;case 2:x.clickable=false;break;case 3:x.shown=false;break;case 4:x.windowVisibility=8;break;}
    check(!x.down()&&!x.up()&&x.clicks==0&&x.pending==null,"ineligible DOWN must not consume "+k);
   }
   for(int k=0;k<5;k++){
    Pill x=new Pill();check(x.down(),"valid start "+k);
    switch(k){case 0:x.alpha=0;break;case 1:x.enabled=false;break;case 2:x.clickable=false;break;case 3:x.shown=false;break;case 4:x.windowVisibility=8;break;}
    check(x.up()&&x.clicks==0&&!x.touchCaptured&&x.pending==null&&!x.bounce.pressed,"midgesture ineligible UP retires "+k);
   }
   Pill top=new Pill(),bottom=new Pill();top.alpha=0;
   Pill chosen=top.down()?top:bottom.down()?bottom:null;
   check(chosen==bottom&&chosen.up()&&bottom.clicks==1&&top.clicks==0,"transparent stale top sibling cannot swallow lower visible click");
   Pill c=new Pill();c.down();c.alpha=0;c.runPending();check(c.longClicks==0&&!c.touchCaptured&&c.touchPlaybackMessage==null&&!c.bounce.pressed,"hidden long press retires capture");
   Pill fade=new Pill();fade.down();fade.setAlpha(0);fade.setAlpha(1);check(!fade.up()&&fade.clicks==0&&!fade.bounce.pressed&&fade.pending==null,"hide then show cannot finish old tap");
   check(fade.down()&&fade.up()&&fade.clicks==1,"fresh tap after fade remains native");
   Pill height=new Pill();height.down();height.updatePosition(0,0);height.updatePosition(0,21);check(!height.up()&&height.clicks==0&&height.pending==null,"zero height then restore cannot finish old tap");
   Pill gone=new Pill();gone.down();gone.setVisibility(8);gone.setVisibility(0);check(!gone.up()&&gone.clicks==0&&gone.pending==null,"gone then visible cannot finish old tap");
   Pill mode=new Pill();mode.down();mode.setProfileV2(false);check(!mode.up()&&mode.clicks==0&&mode.pending==null,"leaving V2 retires old tap");
   check(mode.down()&&mode.up()&&mode.clicks==1,"fresh legacy gesture after mode flip remains native");
   Pill d=new Pill();d.down();d.onDetachedFromWindow();check(d.pending==null&&!d.touchCaptured&&!d.bounce.pressed,"detach retires pending and press");
   d.attached=true;d.rect=new RectF(0,0,100,30);d.runPending();check(d.longClicks==0,"old callback not fired after reattach");
   check(d.down()&&d.up()&&d.clicks==1,"reattached fresh click still works");
   Pill e=new Pill();e.down();e.runPending();e.up();check(e.longClicks==1&&e.clicks==0,"visible longpress once, no tap");
   Pill f=new Pill();f.down();f.event(3,10,12);check(f.clicks==0&&f.pending==null&&!f.touchCaptured,"native cancel unchanged");
   Pill g=new Pill();g.profileV2=false;g.alpha=0;check(g.down()&&g.up()&&g.clicks==1,"legacy direct touch unchanged");
   Pill scrub=new Pill();MediaController.singleton=new MediaController();MediaController.singleton.current=scrub.profilePlaybackMessage=new MessageObject();scrub.down();scrub.event(2,65,12);
   check(scrub.scrubStarted&&scrub.parent.locked,"visible existing scrub starts");
   scrub.event(1,65,12);check(MediaController.singleton.seeks==1&&!scrub.parent.locked&&scrub.clicks==0,"visible scrub commits once and releases");
   Pill detached=new Pill();MediaController.singleton=new MediaController();MediaController.singleton.current=detached.profilePlaybackMessage=new MessageObject();detached.down();detached.event(2,65,12);
   detached.onDetachedFromWindow();check(!detached.parent.locked&&!detached.scrubStarted&&detached.touchPlaybackMessage==null&&detached.scrubFraction<0&&MediaController.singleton.seeks==0,"detached scrub releases without seek");
   Pill invisible=new Pill();MediaController.singleton=new MediaController();MediaController.singleton.current=invisible.profilePlaybackMessage=new MessageObject();invisible.down();invisible.event(2,65,12);
   invisible.alpha=0;invisible.event(1,65,12);check(MediaController.singleton.seeks==0&&!invisible.parent.locked&&!invisible.scrubStarted,"invisible scrub retires without stale seek");
   Pill hiddenScrub=new Pill();MediaController.singleton=new MediaController();MediaController.singleton.current=hiddenScrub.profilePlaybackMessage=new MessageObject();hiddenScrub.down();hiddenScrub.event(2,65,12);
   hiddenScrub.setAlpha(0);hiddenScrub.setAlpha(1);check(!hiddenScrub.parent.locked&&!hiddenScrub.scrubStarted&&hiddenScrub.touchPlaybackMessage==null&&!hiddenScrub.up()&&MediaController.singleton.seeks==0,"transient hidden scrub retires immediately without seek");
   Pill leader=new Pill(),trailer=new Pill();leader.trailingView=trailer;leader.down();trailer.down();leader.setAlpha(0);
   check(!leader.touchCaptured&&!trailer.touchCaptured&&leader.pending==null&&trailer.pending==null,"propagated sibling retirement");
   leader.setAlpha(1);check(!leader.up()&&!trailer.up()&&leader.clicks==0&&trailer.clicks==0,"no stale companion activation");
   check(trailer.down()&&trailer.up()&&trailer.clicks==1,"fresh companion click");
   Pill idle=new Pill();idle.parent.locked=true;idle.setAlpha(0);idle.updatePosition(10,0);idle.setVisibility(8);idle.setProfileV2(false);
   check(idle.parent.locked&&idle.parent.releases==0,"idle setter doesn't release foreign parent lock");
   Pill partial=new Pill();partial.down();partial.setAlpha(.3f);partial.updatePosition(10,12);
   check(partial.up()&&partial.clicks==1,"partially visible animation does not retire click");
   Pill edge=new Pill();edge.event(0,2,12);edge.event(2,-2,12);edge.runPending();check(edge.longClicks==0&&!edge.bounce.pressed,"sub-slop move outside pill cannot activate longpress");edge.event(1,-2,12);
   check(edge.clicks==0&&edge.longClicks==0,"outside release no action");
   Pill multi=new Pill();multi.down();multi.event(5,10,12);multi.runPending();multi.event(6,10,12);multi.up();check(multi.clicks==0&&multi.longClicks==0&&!multi.touchCaptured&&multi.pending==null&&!multi.bounce.pressed,"second pointer cancels pending gesture instead of an unintended click or longpress");
   check(multi.down()&&multi.up()&&multi.clicks==1,"fresh tap after multi-touch");
   Pill multiScrub=new Pill();MediaController.singleton=new MediaController();MediaController.singleton.current=multiScrub.profilePlaybackMessage=new MessageObject();multiScrub.down();multiScrub.event(2,65,12);
   check(multiScrub.scrubStarted&&multiScrub.parent.locked,"single-pointer scrub acquires parent");
   multiScrub.event(5,65,12);check(!multiScrub.parent.locked&&!multiScrub.scrubStarted&&multiScrub.touchPlaybackMessage==null&&multiScrub.scrubFraction<0&&!multiScrub.touchCaptured,"second pointer immediately releases scrub ownership");
   multiScrub.event(6,65,12);multiScrub.event(2,90,12);multiScrub.event(1,90,12);check(MediaController.singleton.seeks==0&&multiScrub.clicks==0,"pointer switch does not commit stale seek");
   Pill unexpectedPointerUp=new Pill();unexpectedPointerUp.down();unexpectedPointerUp.event(6,10,12);unexpectedPointerUp.up();check(unexpectedPointerUp.clicks==0&&unexpectedPointerUp.longClicks==0,"unexpected pointer-up also cancels capture");
   Pill oldMulti=new Pill();oldMulti.profileV2=false;oldMulti.down();oldMulti.event(5,10,12);oldMulti.event(6,10,12);oldMulti.up();check(oldMulti.clicks==1,"legacy multi event unchanged");
   if(failures>0)throw new AssertionError(failures+" failures");
   System.out.println("PASS "+checks+" actual V2 direct touch and retirement checks");
 }
}'''.replace('METHODS',touch_methods)
with tempfile.TemporaryDirectory() as t:
    f=Path(t)/'PillHarness.java'; f.write_text(touch_fixture)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
    subprocess.run(['java','-cp',t,'PillHarness'],check=True)
