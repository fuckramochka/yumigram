#!/usr/bin/env python3
"""Replay actual Studio guard methods with synthetic native parent/child events; no Android runtime."""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src=root/'TMessagesProj/src/main/java/org/telegram/ui'
s=(src/'YumiorStudioLayout.java').read_text()
activity=(src/'YumiInterfaceSettingsActivity.java').read_text()
sheet=(src/'ActionBar/BottomSheet.java').read_text()
assert 'new YumiorStudioLayout(context, root, pageScroll, AndroidUtilities.dp(48))' in activity
assert 'private boolean canDismissWithSwipe = true;' in sheet
assert 'if (canDismissWithSwipe() || canSwipeToBack(event)) {' in sheet
assert 'dy > 0 && dy / 3.0f > Math.abs(dx) && Math.abs(dy) >= touchSlop' in sheet
assert 'protectedGestureParent = getParent();' in s
assert 'protectedGestureParent.requestDisallowInterceptTouchEvent(true);' in s
assert 'super.requestDisallowInterceptTouchEvent(disallowIntercept);' in s
assert 'if (!disallowIntercept && protectedGestureParent != null)' in s
assert 'handled = super.dispatchTouchEvent(event);' in s
assert 'return outerScroll && super.onInterceptTouchEvent(event);' in s
assert 'return outerScroll && super.onTouchEvent(event);' in s

def block(needle):
    start=s.index(needle);pos=s.index('{',start);depth=1;end=pos+1
    while depth:
        depth+=(s[end]=='{')-(s[end]=='}');end+=1
    return s[start:end]
methods='\n'.join(block(n) for n in ('private static boolean containsPoint(', 'private boolean shouldProtectVerticalGesture(',
    'private void releaseSheetGesture(', '@Override public boolean dispatchTouchEvent(',
    '@Override public void requestDisallowInterceptTouchEvent(', '@Override protected void onDetachedFromWindow('))
with tempfile.TemporaryDirectory() as path:
    tmp=Path(path); harness=tmp/'Test.java'
    harness.write_text('''public class Test {
 static final class MotionEvent {
  static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_UP=6;
  final int action,count;final float x,y;
  MotionEvent(int a,float x,float y,int count){action=a;this.x=x;this.y=y;this.count=count;}
  int getActionMasked(){return action;} float getX(){return x;} float getY(){return y;}int getPointerCount(){return count;}
 }
 interface ViewParent {void requestDisallowInterceptTouchEvent(boolean value);}
 static final class Parent implements ViewParent {
  boolean blocked;int trueCalls,falseCalls;
  public void requestDisallowInterceptTouchEvent(boolean value){blocked=value;if(value)trueCalls++;else falseCalls++;}
 }
 static class FakeView {
  static final int VISIBLE=0,GONE=8;int visibility=VISIBLE,x,y,w=320,h=600,sx,sy;boolean canUp=true;
  int getVisibility(){return visibility;}int getLeft(){return x;}int getTop(){return y;}
  int getWidth(){return w;}int getHeight(){return h;}int getScrollX(){return sx;}int getScrollY(){return sy;}
  boolean canScrollVertically(int direction){check(direction==-1);return canUp;}
 }
 static class FakeScroll extends FakeView {
  Parent parent=new Parent();boolean consumes=true,localBlocked,fail;int received,detached;MotionEvent last;
  ViewParent getParent(){return parent;}
  public boolean dispatchTouchEvent(MotionEvent event){received++;last=event;if(fail)throw new IllegalStateException();return consumes;}
  public void requestDisallowInterceptTouchEvent(boolean disallowIntercept){localBlocked=disallowIntercept;parent.requestDisallowInterceptTouchEvent(disallowIntercept);}
  protected void onDetachedFromWindow(){detached++;}
 }
 static final class Studio extends FakeScroll {
  final FakeView content=new FakeView(),page=new FakeView();boolean outerScroll;
  private ViewParent protectedGestureParent;
'''+methods+'''
 }
 static int checks;
 static void check(boolean v){checks++;if(!v)throw new AssertionError("gesture check "+checks);}
 static MotionEvent e(int action,float x,float y){return new MotionEvent(action,x,y,1);}
 static void normal(Studio s){s.outerScroll=false;s.page.sy=20;s.sx=0;s.sy=0;s.content.x=10;s.content.y=5;s.page.x=10;s.page.y=100;s.page.w=200;s.page.h=250;}
 public static void main(String[] args){
  Studio s=new Studio();s.outerScroll=true;s.sy=30;
  MotionEvent down=e(0,100,100);
  check(s.dispatchTouchEvent(down));check(s.parent.blocked&&!s.localBlocked&&s.received==1&&s.last==down);
  s.requestDisallowInterceptTouchEvent(true);check(s.parent.blocked&&s.localBlocked);
  s.requestDisallowInterceptTouchEvent(false);check(s.parent.blocked&&!s.localBlocked);
  // Child can release before the active scroller reaches zero. Local flag
  // remains native, but the parent cannot steal the same stream's next move.
  s.sy=0;MotionEvent move=e(2,100,150);check(s.dispatchTouchEvent(move));
  check(s.parent.blocked&&s.last==move&&s.protectedGestureParent==s.parent);
  s.dispatchTouchEvent(new MotionEvent(6,100,150,2));check(s.parent.blocked);
  s.dispatchTouchEvent(e(2,160,150));check(s.parent.blocked); // horizontal event preserved
  s.dispatchTouchEvent(e(1,160,150));check(!s.parent.blocked&&s.protectedGestureParent==null);
  check(s.dispatchTouchEvent(down));check(!s.parent.blocked); // new top-down: native dismiss
  s.dispatchTouchEvent(e(3,100,100));check(!s.parent.blocked);
  // The inactive inner page must not protect outer at zero.
  s.page.sy=500;s.dispatchTouchEvent(down);check(!s.parent.blocked);s.dispatchTouchEvent(e(1,100,100));
  s.sy=10;s.canUp=false;s.dispatchTouchEvent(down);check(!s.parent.blocked);s.dispatchTouchEvent(e(3,100,100));s.canUp=true;
  normal(s);
  // Only the actual visible body (x20..220, y105..355) protects normal page.
  for(float[] outside:new float[][]{{50,104},{50,355},{19,120},{220,120},{-1,120},{100,600},{Float.NaN,120}}){
    s.dispatchTouchEvent(e(0,outside[0],outside[1]));check(!s.parent.blocked);s.dispatchTouchEvent(e(1,outside[0],outside[1]));
  }
  s.dispatchTouchEvent(e(0,20,105));check(s.parent.blocked&&!s.localBlocked);s.dispatchTouchEvent(e(1,20,105));check(!s.parent.blocked);
  s.dispatchTouchEvent(e(0,219,354));check(s.parent.blocked);s.dispatchTouchEvent(e(3,219,354));check(!s.parent.blocked);
  s.page.visibility=8;s.dispatchTouchEvent(e(0,100,120));check(!s.parent.blocked);s.dispatchTouchEvent(e(1,100,120));s.page.visibility=0;
  s.page.canUp=false;s.dispatchTouchEvent(e(0,100,120));check(!s.parent.blocked);s.dispatchTouchEvent(e(1,100,120));s.page.canUp=true;
  s.dispatchTouchEvent(new MotionEvent(0,100,120,2));check(!s.parent.blocked);s.dispatchTouchEvent(e(3,100,120));
  s.content.sx=4;s.content.sy=3;s.dispatchTouchEvent(e(0,16,102));check(s.parent.blocked);s.dispatchTouchEvent(e(1,16,102));check(!s.parent.blocked);
  // No handled DOWN, exceptional delegation, detachment, and a replaced
  // parent never leave a lock on the previous native ancestor.
  s.consumes=false;check(!s.dispatchTouchEvent(e(0,100,120)));check(!s.parent.blocked&&s.protectedGestureParent==null);s.consumes=true;
  s.fail=true;try{s.dispatchTouchEvent(e(0,100,120));throw new AssertionError();}catch(IllegalStateException expected){}
  check(!s.parent.blocked&&s.protectedGestureParent==null);s.fail=false;
  s.dispatchTouchEvent(e(0,100,120));check(s.parent.blocked);s.onDetachedFromWindow();check(!s.parent.blocked&&s.detached==1);
  Parent previous=s.parent;s.dispatchTouchEvent(e(0,100,120));check(previous.blocked);
  s.parent=new Parent();s.dispatchTouchEvent(e(0,100,120));check(!previous.blocked&&s.parent.blocked);
  s.dispatchTouchEvent(e(3,100,120));check(!s.parent.blocked);
  System.out.println("PASS "+checks+" protected Studio gesture stream assertions (actual extracted routing)");
 }
}''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(tmp),str(harness)],check=True)
    subprocess.run(['java','-cp',str(tmp),'Test'],check=True)
