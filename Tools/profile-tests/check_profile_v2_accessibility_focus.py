#!/usr/bin/env python3
"""Run actual V2 virtual-node focus, clear, findFocus and hover provider methods.

Contract reference: AndroidX customview 1.2.0, ExploreByTouchHelper.java
(official Google Maven sources): updateHoveredVirtualView, requestAccessibilityFocus,
clearAccessibilityFocus, createNodeForChild and findFocus. Host event fixture; no
claim about TalkBack or Android UI execution.
"""
from pathlib import Path
import subprocess
import tempfile
import sys
root=Path(__file__).resolve().parents[2]
s=(root/"TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileActionsView.java").read_text()
if len(sys.argv)>1:s=Path(sys.argv[1]).read_text()

def extract(sig,source=s):
    start=source.index(sig);end=source.index("{",start)+1;depth=1
    while depth:
        depth+=(source[end]=="{")-(source[end]=="}");end+=1
    return source[start:end]

for sig in ("public void updatePosition(","protected void onDraw(","private void applyVisibleActions("):
    assert "pruneProfileV2Accessibility();" in extract(sig)
for sig in ("protected void onDetachedFromWindow()","protected void onVisibilityChanged(","protected void onWindowVisibilityChanged("):
    assert "clearProfileV2Accessibility();" in extract(sig)

methods="\n".join(extract(sig) for sig in (
 "private boolean isProfileV2TouchExplorationEnabled(",
 "private void sendProfileV2AccessibilityEvent(",
 "private boolean clearProfileV2AccessibilityFocus(",
 "private boolean requestProfileV2AccessibilityFocus(",
 "private void setProfileV2HoveredAction(",
 "private void clearProfileV2Accessibility(",
 "private void pruneProfileV2Accessibility(",
 "protected boolean dispatchHoverEvent(",
 "public AccessibilityNodeProvider getAccessibilityNodeProvider()",
))
# The same production provider and callbacks, lightweight model for Android events.
# Button class names remain real strings in the SDK compile check, here stubbed.
methods=methods.replace("android.widget.Button.class.getName()", "Button.class.getName()")
harness=r"""
import java.util.*;
@interface Nullable{}
class Button{}
class Bundle{}
class RectF{
 float left,top,right,bottom;
 void set(float a,float b,float c,float d){left=a;top=b;right=c;bottom=d;}
 boolean contains(float x,float y){return x>=left&&x<right&&y>=top&&y<bottom;}
}
class Rect{Rect(int a,int b,int c,int d){} void offset(int a,int b){}}
class MotionEvent{
 static final int ACTION_HOVER_ENTER=9,ACTION_HOVER_MOVE=7,ACTION_HOVER_EXIT=10;
 int kind;float x,y;
 MotionEvent(int kind,float x,float y){this.kind=kind;this.x=x;this.y=y;}
 int getActionMasked(){return kind;} float getX(){return x;}float getY(){return y;}
}
class AccessibilityManager {
 boolean enabled=true,explore=true;
 boolean isEnabled(){return enabled;}boolean isTouchExplorationEnabled(){return explore;}
}
class Context{
 static final String ACCESSIBILITY_SERVICE="accessibility";
 AccessibilityManager mgr=new AccessibilityManager();
 Object getSystemService(String key){return mgr;}
 String getPackageName(){return "fixture";}
}
class AccessibilityEvent{
 static final int TYPE_VIEW_ACCESSIBILITY_FOCUSED=0x8000,TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED=0x10000,
 TYPE_VIEW_HOVER_ENTER=128,TYPE_VIEW_HOVER_EXIT=256;
 int type,id;ArrayList<CharSequence> text=new ArrayList<>();
 static AccessibilityEvent obtain(int type){AccessibilityEvent e=new AccessibilityEvent();e.type=type;return e;}
 void setClassName(CharSequence x){}void setPackageName(CharSequence x){}void setEnabled(boolean x){}
 void setSource(View v,int id){this.id=id;} List<CharSequence> getText(){return text;}
}
class Parent{
 ArrayList<String> events=new ArrayList<>();
 boolean requestSendAccessibilityEvent(View view,AccessibilityEvent event){
   events.add(event.type+":"+event.id);return true;
 }
}
class AccessibilityNodeInfo{
 static final int ACTION_CLICK=16,ACTION_ACCESSIBILITY_FOCUS=64,ACTION_CLEAR_ACCESSIBILITY_FOCUS=128,FOCUS_ACCESSIBILITY=2;
 int id;boolean focused;Set<Integer> actions=new HashSet<>();
 static AccessibilityNodeInfo obtain(){return new AccessibilityNodeInfo();} static AccessibilityNodeInfo obtain(View v){return obtain();}
 void setSource(View v,int id){this.id=id;}void setParent(View v){}void setPackageName(CharSequence x){}
 void setClassName(CharSequence x){}void setEnabled(boolean x){}void setClickable(boolean x){}void setFocusable(boolean x){}
 void setVisibleToUser(boolean x){}void setText(CharSequence x){}void setAccessibilityFocused(boolean x){focused=x;}
 void setBoundsInParent(Rect r){}void setBoundsInScreen(Rect r){}void addAction(int x){actions.add(x);}void addChild(View v,int id){}
}
class AccessibilityNodeProvider{
 static final int HOST_VIEW_ID=-1;
 public AccessibilityNodeInfo createAccessibilityNodeInfo(int id){return null;}
 public boolean performAction(int id,int action,Bundle b){return false;}
 public AccessibilityNodeInfo findFocus(int focus){return null;}
}
class View{
 Context context=new Context();Parent parent=new Parent();
 protected boolean dispatchHoverEvent(MotionEvent e){return false;}
 public AccessibilityNodeProvider getAccessibilityNodeProvider(){return null;}
 void invalidate(){}Parent getParent(){return parent;} Context getContext(){return context;}
 void getLocationOnScreen(int[] x){}void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i){}
 boolean performAccessibilityAction(int action,Bundle args){return false;}
}
class ProfileActionsView extends View{
 static final int NO_VIRTUAL_ACTION=Integer.MIN_VALUE;
 private int profileV2FocusedAction=NO_VIRTUAL_ACTION;
 private int profileV2HoveredAction=NO_VIRTUAL_ACTION;
 private AccessibilityNodeProvider accessibilityNodeProvider;
 boolean v2=true,visible=true;
 class Action{
   int key;boolean visible=true;RectF rect=new RectF();CharSequence accessibilityText;
   Action(int key,float x){this.key=key;rect.set(x,0,x+40,60);accessibilityText="action"+key;}
 }
 List<Action> actions=new ArrayList<>();
 Action find(int key){for(Action a:actions)if(a.key==key)return a;return null;}
 final RectF inputBounds=new RectF();
 boolean actionInputBounds(Action a,RectF b){
   if(a==null||!visible||!a.visible)return false;
   b.set(a.rect.left,a.rect.top,a.rect.right,a.rect.bottom);return true;
 }
 boolean isProfileV2(){return v2;}
 interface OnActionClickListener{void onClick(int id,float x,float y);}
 OnActionClickListener onActionClickListener;
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
""" + methods + r"""
 static void event(ProfileActionsView c,int i,int type,int key){
   check(c.parent.events.get(i).equals(type+":"+key),"event order/payload "+c.parent.events);
 }
 public static void main(String[] args){
   ProfileActionsView c=new ProfileActionsView();c.actions.add(c.new Action(0,0));c.actions.add(c.new Action(18,50));
   AccessibilityNodeProvider p=c.getAccessibilityNodeProvider();
   int focus=AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,clear=AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS;
   int focused=AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED,cleared=AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED;
   int enter=AccessibilityEvent.TYPE_VIEW_HOVER_ENTER,exit=AccessibilityEvent.TYPE_VIEW_HOVER_EXIT;
   check(p.createAccessibilityNodeInfo(0).actions.contains(focus),"unfocused advertises focus");
   check(!p.createAccessibilityNodeInfo(0).actions.contains(clear),"unfocused not clear");
   check(p.performAction(0,focus,null),"focus first");
   check(p.createAccessibilityNodeInfo(0).focused && p.createAccessibilityNodeInfo(0).actions.contains(clear),"focused state/clear");
   check(!p.createAccessibilityNodeInfo(0).actions.contains(focus),"focused not focus again");
   check(p.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY).id==0,"find current focus");
   check(!p.performAction(0,focus,null),"repeat no duplicate event");
   check(p.performAction(18,focus,null),"focus transfer");
   event(c,0,focused,0);event(c,1,cleared,0);event(c,2,focused,18);
   check(p.performAction(18,clear,null),"clear current");
   event(c,3,cleared,18);
   check(p.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)==null&&!p.performAction(18,clear,null),"clear findFocus/repeat");
   check(!p.performAction(777,focus,null),"invalid focus rejected");
   check(c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_ENTER,10,10)),"hover first");
   check(c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_MOVE,60,10)),"hover second");
   event(c,4,enter,0);event(c,5,enter,18);event(c,6,exit,0);
   check(!c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_MOVE,45,10)),"gap no target");
   event(c,7,exit,18);
   check(!c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_EXIT,45,10)),"already exited");
   check(c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_ENTER,10,10)),"hover reenter");
   check(p.performAction(0,focus,null),"focus reenter");
   c.visible=false;c.pruneProfileV2Accessibility();
   event(c,8,enter,0);event(c,9,focused,0);event(c,10,cleared,0);event(c,11,exit,0);
   check(p.createAccessibilityNodeInfo(0)==null&&p.findFocus(2)==null&&!p.performAction(0,focus,null),"hidden no node/focus");
   c.visible=true;c.context.mgr.explore=false;
   check(!p.performAction(0,focus,null)&&!c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_ENTER,10,10)),"without exploration no focus/hover");
   c.context.mgr.explore=true;
   final int[] clicked={-1};
   c.onActionClickListener=(id,x,y)->clicked[0]=id;
   check(p.performAction(18,AccessibilityNodeInfo.ACTION_CLICK,null)&&clicked[0]==18,"same click route");
   check(p.performAction(18,focus,null),"restored focus");
   c.actions.remove(1);c.pruneProfileV2Accessibility();
   check(p.findFocus(2)==null,"removed action loses focus");
   c.clearProfileV2Accessibility();
   c.v2=false;
   int oldCount=c.parent.events.size();
   check(p.performAction(0,focus,null),"legacy focus semantics");
   check(!p.createAccessibilityNodeInfo(0).focused&&p.createAccessibilityNodeInfo(0).actions.contains(focus),"legacy node unchanged");
   check(!p.performAction(0,clear,null)&&p.findFocus(2)==null,"legacy no added clear/focus state");
   check(c.parent.events.size()==oldCount+1,"legacy old event retained");
   check(!c.dispatchHoverEvent(new MotionEvent(MotionEvent.ACTION_HOVER_ENTER,10,10)),"legacy hover untouched");
   System.out.println("PASS: actual V2 provider focus/CLEAR/findFocus, transfer event order, virtual hover, hidden/removed guards, click preservation, reduced service state, legacy");
 }
}
"""
with tempfile.TemporaryDirectory() as temp:
    f=Path(temp)/"ProfileActionsView.java";f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",temp,str(f)],check=True)
    subprocess.run(["java","-cp",temp,"ProfileActionsView"],check=True)
