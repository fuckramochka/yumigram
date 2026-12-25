#!/usr/bin/env python3
"""Exact native RecyclerViewItemRangeSelector + vendored RecyclerView touch dispatch.
Fake rows, MotionEvent, UI queue only; no Android/media/user data.
"""
from pathlib import Path
import subprocess
import tempfile
import sys
root=Path(sys.argv[1]).resolve()
rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerViewItemRangeSelector.java")
source=root if root.is_file() else root/rel
s=source.read_text()
new=["if (dragSelectActive && (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL)) {","case MotionEvent.ACTION_UP:\n            case MotionEvent.ACTION_CANCEL: {","private void onDragSelectionStop() {\n        if (!dragSelectActive) {\n            return;\n        }"]
old=["if (result && e.getAction() == MotionEvent.ACTION_UP) {","case MotionEvent.ACTION_UP: {","private void onDragSelectionStop() {"]
legacy=s
for a,b in zip(new,old):
    assert legacy.count(a)==1
    legacy=legacy.replace(a,b)
if len(sys.argv)>2: assert legacy==Path(sys.argv[2]).read_text()
rvroot=Path(sys.argv[3]) if len(sys.argv)>3 else root
rv=(rvroot/"TMessagesProj/src/main/java/androidx/recyclerview/widget/RecyclerView.java").read_text()
def block(t,a):
    i=t.index(a);end=t.index('{',i)+1;d=1
    while d:d+=(t[end]=='{')-(t[end]=='}');end+=1
    return t[i:end]
dispatch=block(rv,"private boolean dispatchToOnItemTouchListeners(MotionEvent e)")
find=block(rv,"private boolean findInterceptingOnItemTouchListener(MotionEvent e)")
# Both extracted complete methods, no approximation of active/cancel dispatch.
assert "mInterceptingOnItemTouchListener.onTouchEvent(this, e);" in dispatch
assert "if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP)" in dispatch
assert "listener.onInterceptTouchEvent(this, e) && action != MotionEvent.ACTION_CANCEL" in find
java='''
import androidx.recyclerview.widget.RecyclerView;
import android.view.*;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.*;
import java.util.*;
class RangeFixture {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class Delegate implements RecyclerViewItemRangeSelector.RecyclerViewItemRangeSelectorDelegate,LegacyRangeSelector.RecyclerViewItemRangeSelectorDelegate{
   int start,stop,selects,selectedIndex;boolean currentlySelected;
   public int getItemCount(){return 10;}
   public void setSelected(View v,int i,boolean selected){selects++;selectedIndex=i;currentlySelected=selected;}
   public boolean isSelected(int i){return currentlySelected;}
   public boolean isIndexSelectable(int i){return i>=1&&i<=3;}
   public void onStartStopSelection(boolean s){if(s)start++;else stop++;}
 }
 static class Subject {
   Delegate d=new Delegate();RecyclerView rv=new RecyclerView();
   RecyclerViewItemRangeSelector c;LegacyRangeSelector l;boolean legacy;
   Subject(boolean historical){legacy=historical;if(legacy){l=new LegacyRangeSelector(d);rv.addOnItemTouchListener(l);}else{c=new RecyclerViewItemRangeSelector(d);rv.addOnItemTouchListener(c);}}
   boolean activate(){return legacy?l.setIsActive(rv.child,true,1,true):c.setIsActive(rv.child,true,1,true);}
   boolean intercept(int a,int y){return legacy?l.onInterceptTouchEvent(rv,new MotionEvent(a,0,y)):c.onInterceptTouchEvent(rv,new MotionEvent(a,0,y));}
   void touch(int a,int y){if(legacy)l.onTouchEvent(rv,new MotionEvent(a,0,y));else c.onTouchEvent(rv,new MotionEvent(a,0,y));}
   boolean dispatch(int a,int y){return rv.dispatch(new MotionEvent(a,0,y));}
 }
 static void cancellation(boolean old,int y,boolean empty,boolean activeListener){
   AndroidUtilities.reset();
   Subject s=new Subject(old);ok(s.activate(),"long press enters selection");
   if(activeListener){
      ok(s.dispatch(MotionEvent.ACTION_MOVE,y),"actual vendor first move claims listener");
      s.rv.child.position=2;
      ok(s.dispatch(MotionEvent.ACTION_MOVE,y),"actual vendor second move enters hotspot");
      ok(AndroidUtilities.pending()==1,"edge scroll posted");
      AndroidUtilities.runOne();ok(AndroidUtilities.pending()==1&&s.rv.scrollCalls==1,"edge scroll reschedules at unchanged cadence");
   }
   if(empty)s.rv.adapter=null;
   int selects=s.d.selects;
   boolean routed=s.dispatch(MotionEvent.ACTION_CANCEL,y);
   ok(routed==activeListener,"actual RecyclerView releases active listener only");
   ok(!s.rv.active(),"listener ownership retired");
   ok(s.d.selects==selects,"cancel selects nothing");
   if(old){
      ok(s.d.stop==0,"stock misses cancellation");
      ok(!s.activate(),"stock blocks next selection");
      if(activeListener){ok(AndroidUtilities.pending()==1,"stock edge scroll still queued");AndroidUtilities.runOne();ok(s.rv.scrollCalls==2&&AndroidUtilities.pending()==1,"stock scrolling continues after cancel");}
      AndroidUtilities.reset();
      return;
   }
   ok(s.d.stop==1&&s.d.start==1,"exact once delegate stop");
   ok(AndroidUtilities.pending()==0,"cancel clears edge queue even empty adapter");
   int scrolled=s.rv.scrollCalls;
   AndroidUtilities.runOne();ok(s.rv.scrollCalls==scrolled,"no post-cancel scroll");
   s.dispatch(MotionEvent.ACTION_CANCEL,y);s.touch(MotionEvent.ACTION_CANCEL,y);s.touch(MotionEvent.ACTION_UP,y);
   ok(s.d.stop==1&&s.d.selects==selects,"repeated terminal callbacks idempotent");
   s.rv.adapter=new RecyclerView.Adapter(10);
   ok(s.activate(),"next long press allowed");ok(s.d.start==2,"next gesture starts normally");
   s.dispatch(MotionEvent.ACTION_MOVE,y);s.dispatch(MotionEvent.ACTION_UP,y);
   ok(s.d.stop==2&&AndroidUtilities.pending()==0,"next native up stops normally");
 }
 static String normal(boolean old,int y){
   AndroidUtilities.reset();Subject s=new Subject(old);
   ok(s.activate(),"native activation");ok(s.dispatch(MotionEvent.ACTION_MOVE,y),"native interception");
   s.rv.child.position=2;s.dispatch(MotionEvent.ACTION_MOVE,y);
   int count=s.d.selects;s.dispatch(MotionEvent.ACTION_MOVE,y);
   ok(s.d.selects==count,"native repeated row not toggled twice");
   s.rv.child.position=3;s.dispatch(MotionEvent.ACTION_MOVE,y);
   ok(s.d.selects==count+1,"native next row toggles");
   if(AndroidUtilities.pending()>0)AndroidUtilities.runOne();
   s.dispatch(MotionEvent.ACTION_UP,y);ok(s.d.stop==1&&AndroidUtilities.pending()==0,"native release");
   return s.d.start+":"+s.d.stop+":"+s.d.selects+":"+s.d.selectedIndex+":"+s.d.currentlySelected+":"+s.rv.scrollCalls+":"+s.rv.scrollY;
 }
 static void terminalEmpty(boolean old,boolean nullAdapter){
   AndroidUtilities.reset();Subject s=new Subject(old);ok(s.activate(),"activate before adapter empties");
   s.rv.adapter=nullAdapter?null:new RecyclerView.Adapter(0);
   ok(!s.intercept(MotionEvent.ACTION_UP,50),"nonempty guard preserves intercept return");
   ok(s.d.stop==(old?0:1),"terminal up even after empty adapter");
   ok(s.activate()!=old,"empty-list terminal reactivation regression");
 }
 public static void main(String[] args){
   for(boolean old:new boolean[]{false,true})for(int y:new int[]{0,199})for(boolean empty:new boolean[]{false,true})for(boolean active:new boolean[]{false,true})cancellation(old,y,empty,active);
   for(int y:new int[]{0,100,199})ok(normal(false,y).equals(normal(true,y)),"native normal move/up selection + scroll trace parity");
   for(boolean old:new boolean[]{false,true})for(boolean n:new boolean[]{false,true})terminalEmpty(old,n);
   System.out.println("PASS "+checks+" exact native cancellation/dispatch, edge queue, repeated terminal, empty adapter and native selection trace checks");
 }
}
'''
# Actual whole selector bodies compiled twice with only distinct class names.
legacy=legacy.replace("RecyclerViewItemRangeSelector implements","LegacyRangeSelector implements",1).replace("public RecyclerViewItemRangeSelector(","public LegacyRangeSelector(",1)
stubs={
    'android/view/MotionEvent.java':'''package android.view;public class MotionEvent { public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3; int action;float x,y;public MotionEvent(int a,float x,float y){action=a;this.x=x;this.y=y;}public int getAction(){return action;}public float getX(){return x;}public float getY(){return y;} }''',
    'android/view/View.java':'''package android.view;public class View { public int position=1; }''',
    'org/telegram/messenger/AndroidUtilities.java':'''package org.telegram.messenger;import java.util.*;public class AndroidUtilities {static final ArrayDeque<Runnable> queue=new ArrayDeque<>();public static int dp(int x){return x;}public static void runOnUIThread(Runnable r){queue.addLast(r);}public static void runOnUIThread(Runnable r,long delay){runOnUIThread(r);}public static void cancelRunOnUIThread(Runnable r){queue.removeIf(a->a==r);}public static int pending(){return queue.size();}public static void reset(){queue.clear();}public static void runOne(){if(!queue.isEmpty())queue.removeFirst().run();}}''',
    'androidx/recyclerview/widget/RecyclerView.java':'''package androidx.recyclerview.widget;import android.view.*;import java.util.*;public class RecyclerView {
    public static final int NO_POSITION=-1;public static class Adapter{int n;public Adapter(int n){this.n=n;}public int getItemCount(){return n;}}public Adapter adapter=new Adapter(10);public View child=new View();public int scrollCalls,scrollY;
    public Adapter getAdapter(){return adapter;}public int getMeasuredHeight(){return 200;}public View findChildViewUnder(float x,float y){return child;}public int getChildAdapterPosition(View v){return v.position;}public void scrollBy(int x,int y){scrollY+=y;scrollCalls++;}
    public interface OnItemTouchListener{boolean onInterceptTouchEvent(RecyclerView rv,MotionEvent e);void onTouchEvent(RecyclerView rv,MotionEvent e);void onRequestDisallowInterceptTouchEvent(boolean d);}
    final ArrayList<OnItemTouchListener> mOnItemTouchListeners=new ArrayList<>();OnItemTouchListener mInterceptingOnItemTouchListener;
    public void addOnItemTouchListener(OnItemTouchListener l){mOnItemTouchListeners.add(l);}public boolean active(){return mInterceptingOnItemTouchListener!=null;}public boolean dispatch(MotionEvent e){return dispatchToOnItemTouchListeners(e);}
    '''+dispatch+find+'}',
    'org/telegram/ui/Components/RecyclerViewItemRangeSelector.java':s,
    'org/telegram/ui/Components/LegacyRangeSelector.java':legacy,
    'RangeFixture.java':java
}
with tempfile.TemporaryDirectory() as td:
    d=Path(td)
    for k,v in stubs.items():
        f=d/k;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(v)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',td,*[str(d/k) for k in stubs]],check=True)
    subprocess.run(['java','-cp',td,'RangeFixture'],check=True)
