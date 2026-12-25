#!/usr/bin/env python3
"""Exact native RecyclerViewItemRangeSelector edge auto-scroll cadence.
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
old="AndroidUtilities.runOnUIThread(this);"
new="AndroidUtilities.runOnUIThread(this, AUTO_SCROLL_DELAY);"
assert s.count(new)==2 and old not in s
legacy=s.replace(new,old)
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

 static void edge(boolean old,int y,boolean boundary){
   AndroidUtilities.reset();
   Subject s=new Subject(old);s.rv.boundary=boundary;
   ok(s.activate(),"activate");
   ok(s.dispatch(MotionEvent.ACTION_MOVE,y),"native intercept");
   ok(s.dispatch(MotionEvent.ACTION_MOVE,y),"native move schedules entry");
   ok(AndroidUtilities.pending()==1&&AndroidUtilities.nextAt()==0,"first edge task remains immediate");
   AndroidUtilities.runOne();
   int motion=(y<=80?-(80-y)/2:(y-120)/2);
   ok(s.rv.scrollCalls==1&&s.rv.lastDelta==motion,"native first scroll sign/velocity");
   if(old){
      for(int i=0;i<1000;i++){ok(AndroidUtilities.nextAt()==0,"historical recurring zero-delay");AndroidUtilities.runOne();}
      ok(s.rv.scrollCalls==1001&&AndroidUtilities.now==0,"historical same-timestamp busy chain reproduced (cap only)");
   }else{
      for(int i=1;i<=66;i++){
         ok(AndroidUtilities.nextAt()==15L*i,"existing 15ms cadence");
         AndroidUtilities.advanceTo(15L*i-1);ok(s.rv.scrollCalls==i,"no scroll before due time");
         AndroidUtilities.advanceTo(15L*i);ok(s.rv.scrollCalls==i+1&&s.rv.lastDelta==motion,"one due native delta");
      }
      AndroidUtilities.advanceTo(1000);
      ok(s.rv.scrollCalls==67&&AndroidUtilities.nextAt()==1005,"at most 67 scheduled scroll calls in synthetic first second");
      ok(s.rv.scrollY==(boundary?0:67*motion),"same sign and requested movement per tick; boundary may consume none");
   }
   int scrolled=s.rv.scrollCalls;
   s.dispatch(MotionEvent.ACTION_CANCEL,y);
   ok(AndroidUtilities.pending()==0&&s.d.stop==1,"cancel removes recurring delayed task");
   AndroidUtilities.advanceTo(5000);ok(s.rv.scrollCalls==scrolled,"no late scroll after cancellation");
   ok(s.activate(),"next gesture activates");
   s.dispatch(MotionEvent.ACTION_MOVE,y);s.dispatch(MotionEvent.ACTION_MOVE,y);
   ok(AndroidUtilities.nextAt()==5000,"next gesture first post still immediate");
   AndroidUtilities.runOne();
   s.dispatch(MotionEvent.ACTION_UP,y);ok(AndroidUtilities.pending()==0&&s.d.stop==2,"normal release cancels new cadence");
 }
 static void transition(boolean old){
   AndroidUtilities.reset();
   Subject s=new Subject(old);ok(s.activate(),"activate");
   s.dispatch(MotionEvent.ACTION_MOVE,0);s.dispatch(MotionEvent.ACTION_MOVE,0);AndroidUtilities.runOne();ok(s.rv.lastDelta==-40,"top scroll");
   s.dispatch(MotionEvent.ACTION_MOVE,100);ok(AndroidUtilities.pending()==0,"center removes edge schedule");
   s.dispatch(MotionEvent.ACTION_MOVE,199);ok(AndroidUtilities.nextAt()==AndroidUtilities.now,"opposite edge first post immediate");
   AndroidUtilities.runOne();ok(s.rv.lastDelta==39,"bottom scroll");
   s.dispatch(MotionEvent.ACTION_CANCEL,199);ok(AndroidUtilities.pending()==0&&s.d.stop==1,"opposite edge cancel");
 }
 public static void main(String[] args){
   for(boolean old:new boolean[]{true,false})for(int y:new int[]{0,80,120,199})for(boolean boundary:new boolean[]{false,true})edge(old,y,boundary);
   for(boolean old:new boolean[]{true,false})transition(old);
   System.out.println("PASS "+checks+" exact edge cadence, native signed steps, zero/boundary, transition, cancellation and next gesture assertions");
 }
}
'''
# Actual whole selector bodies compiled twice with only distinct class names.
legacy=legacy.replace("RecyclerViewItemRangeSelector implements","LegacyRangeSelector implements",1).replace("public RecyclerViewItemRangeSelector(","public LegacyRangeSelector(",1)
stubs={
    'android/view/MotionEvent.java':'''package android.view;public class MotionEvent { public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3; int action;float x,y;public MotionEvent(int a,float x,float y){action=a;this.x=x;this.y=y;}public int getAction(){return action;}public float getX(){return x;}public float getY(){return y;} }''',
    'android/view/View.java':'''package android.view;public class View { public int position=1; }''',
    'org/telegram/messenger/AndroidUtilities.java':'''package org.telegram.messenger;import java.util.*;public class AndroidUtilities {static class Job{Runnable r;long t;Job(Runnable r,long t){this.r=r;this.t=t;}}static final ArrayDeque<Job> queue=new ArrayDeque<>();public static long now;public static int dp(int x){return x;}public static void runOnUIThread(Runnable r){runOnUIThread(r,0);}public static void runOnUIThread(Runnable r,long d){queue.addLast(new Job(r,now+d));}public static void cancelRunOnUIThread(Runnable r){queue.removeIf(a->a.r==r);}public static int pending(){return queue.size();}public static long nextAt(){return queue.isEmpty()?Long.MAX_VALUE:queue.peekFirst().t;}public static void reset(){queue.clear();now=0;}public static void runOne(){if(!queue.isEmpty()){Job j=queue.removeFirst();now=Math.max(now,j.t);j.r.run();}}public static void advanceTo(long t){while(nextAt()<=t)runOne();now=t;}}''',
    'androidx/recyclerview/widget/RecyclerView.java':'''package androidx.recyclerview.widget;import android.view.*;import java.util.*;public class RecyclerView {
    public static final int NO_POSITION=-1;public static class Adapter{int n;public Adapter(int n){this.n=n;}public int getItemCount(){return n;}}public Adapter adapter=new Adapter(10);public View child=new View();public int scrollCalls,scrollY,lastDelta;public boolean boundary;
    public Adapter getAdapter(){return adapter;}public int getMeasuredHeight(){return 200;}public View findChildViewUnder(float x,float y){return child;}public int getChildAdapterPosition(View v){return v.position;}public void scrollBy(int x,int y){if(!boundary)scrollY+=y;lastDelta=y;scrollCalls++;}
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
