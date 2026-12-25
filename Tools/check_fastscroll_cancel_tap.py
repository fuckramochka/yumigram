#!/usr/bin/env python3
"""Actual FastScroll touch + media/story calendar callbacks with synthetic events.
No real Android view, media, user data, or calendar opened.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
rel=Path('TMessagesProj/src/main/java/org/telegram/ui/Components')
s=(Path(sys.argv[2]) if len(sys.argv)>2 else root/rel/'RecyclerListView.java').read_text()
m=(root/rel/'SharedMediaLayout.java').read_text()
def block(t,a,start=0):
    i=t.index(a,start); e=t.index('{',i)+1; d=1
    while d:
        d+=(t[e]=='{')-(t[e]=='}');e+=1
    return t[i:e]
f=s.index('public class FastScroll extends View')
touch=block(s,'public boolean onTouchEvent(MotionEvent event)',f)
show=block(s,'public void showFloatingDate()',f)
setter=block(s,'private void setFloatingDateVisible(boolean visible)',f)
hide=block(s,'Runnable hideFloatingDateRunnable = new Runnable()',f)+';'
legacy_condition='if (pressed && !isMoving && System.currentTimeMillis() - startTime < 150) {'
candidate_condition='if (event.getAction() == MotionEvent.ACTION_UP && pressed && !isMoving && System.currentTimeMillis() - startTime < 150) {'
assert touch.count(candidate_condition)==s.count(candidate_condition)==1
if len(sys.argv)>3:
    assert s.replace(candidate_condition,legacy_condition)==Path(sys.argv[3]).read_text(),'outside the one approved gesture guard changed'
legacy=touch.replace(candidate_condition,legacy_condition).replace('onTouchEvent(MotionEvent event)','legacyTouch(MotionEvent event)',1)
photo=block(m,'public void onFastScrollSingleTap()')
story=block(m,'public void onFastScrollSingleTap()',m.index(photo)+len(photo))
java=r'''
import java.util.*;
class CancelTapCheck {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class System{static long now;static long currentTimeMillis(){return now;}}
 static class SystemClock{static long elapsedRealtime(){return System.now;}}
 static class AndroidUtilities {
   static final Map<Runnable,Long> queue=new IdentityHashMap<>();
   static int dp(int n){return n;}
   static void cancelRunOnUIThread(Runnable r){queue.remove(r);}
   static void runOnUIThread(Runnable r,int dt){queue.put(r,System.now+dt);}
 }
 static class MotionEvent{
   static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5,ACTION_POINTER_UP=6;
   int a;float x,y;MotionEvent(int a,float x,float y){this.a=a;this.x=x;this.y=y;}
   int getAction(){return a;}float getX(){return x;}float getY(){return y;}
 }
 static class Adapter{}
 static class FastScrollAdapter extends Adapter{
   int starts,finishes,taps,lastTab=-1;
   boolean flag;
   void onStartFastScroll(){starts++;}
   void onFinishFastScroll(RecyclerListView list){finishes++;}
   public void onFastScrollSingleTap(){}
   void showMediaCalendar(int tab,boolean flag){taps++;lastTab=tab;this.flag=flag;}
 }
 static class Photo extends FastScrollAdapter{PHOTO}
 static class Story extends FastScrollAdapter{
   static final int TAB_ARCHIVED_STORIES=9,TAB_STORIES=8;
   boolean isArchive;
   Story(boolean a){isArchive=a;}
   STORY
 }
 static class RecyclerListView{
   Adapter adapter;
   Adapter getAdapter(){return adapter;}
   class FastScroll{
     static final int DATE_TYPE=1;
     boolean isVisible=true,isRtl,pressed,isMoving,floatingDateVisible;
     float startY,lastY,startDy,progress,touchSlop=8;
     float floatingDateProgress,floatingDateTransitionStartProgress;
     long startTime,lastUpdateTime,floatingDateTransitionStartTime;
     int type=DATE_TYPE,invalidates,scrolls;
     int getMeasuredWidth(){return 240;}int getMeasuredHeight(){return 500;}
     void invalidate(){invalidates++;}
     void getCurrentLetter(boolean move){scrolls++;}
     HIDE
     SHOW
     SETTER
     TOUCH
     LEGACY
   }
 }
 static void scenario(FastScrollAdapter adapter,boolean legacy,int action,long duration,boolean rtl,boolean pointer,boolean move,boolean tiny,int expectedTap){
   AndroidUtilities.queue.clear();
   RecyclerListView r=new RecyclerListView();r.adapter=adapter;
   RecyclerListView.FastScroll f=r.new FastScroll();f.isRtl=rtl;
   int x=rtl?15:230;
   System.now=1000;
   MotionEvent down=new MotionEvent(MotionEvent.ACTION_DOWN,x,20);
   ok(legacy?f.legacyTouch(down):f.onTouchEvent(down),"native accepted down");
   ok(f.pressed&&!f.isMoving&&adapter.starts==1,"start and press state");
   ok(AndroidUtilities.queue.get(f.hideFloatingDateRunnable)==3000L,"original down date timer");
   if(pointer){
      System.now=1004;
      MotionEvent secondary=new MotionEvent(MotionEvent.ACTION_POINTER_DOWN|(1<<8),x,20);
      ok(legacy?f.legacyTouch(secondary):f.onTouchEvent(secondary),"native nonfinal pointer down");
      secondary=new MotionEvent(MotionEvent.ACTION_POINTER_UP|(1<<8),x,20);
      ok(legacy?f.legacyTouch(secondary):f.onTouchEvent(secondary),"native nonfinal pointer up");
      ok(adapter.taps==0&&f.pressed&&adapter.finishes==0,"pointer actions do not complete native stream");
   }
   if(move||tiny){
      System.now=1010;
      MotionEvent e=new MotionEvent(MotionEvent.ACTION_MOVE,x,move?42:24);
      ok(legacy?f.legacyTouch(e):f.onTouchEvent(e),"native move");
      ok(f.isMoving==move&&f.scrolls==(move?1:0),"native move threshold/scroll unchanged");
   }
   System.now=1000+duration;
   MotionEvent end=new MotionEvent(action,x,move?42:tiny?24:20);
   ok(legacy?f.legacyTouch(end):f.onTouchEvent(end),"terminal consumed");
   ok(adapter.taps==expectedTap,"calendar callback count expected "+expectedTap);
   if(expectedTap==1){
     int tab=adapter instanceof Photo?0:((Story)adapter).isArchive?9:8;
     ok(adapter.lastTab==tab&&adapter.flag,"actual native calendar target");
   }
   ok(!f.pressed&&!f.isMoving&&adapter.finishes==1&&f.lastUpdateTime==1000+duration,"terminal native cleanup/finish");
   ok(f.floatingDateVisible&&f.floatingDateTransitionStartTime==1000,"show date does not restart transition");
   ok(AndroidUtilities.queue.size()==1&&AndroidUtilities.queue.get(f.hideFloatingDateRunnable)==3000L+duration,"native 2s hide timer refreshed");
 }
 static FastScrollAdapter adapter(int n){return n==0?new Photo():new Story(n==2);}
 public static void main(String[] args){
   for(int i=0;i<3;i++) for(boolean rtl:new boolean[]{false,true}){
      scenario(adapter(i),true,MotionEvent.ACTION_CANCEL,50,rtl,false,false,false,1);
      scenario(adapter(i),false,MotionEvent.ACTION_CANCEL,50,rtl,false,false,false,0);
      scenario(adapter(i),false,MotionEvent.ACTION_CANCEL,50,rtl,true,false,false,0);
      scenario(adapter(i),false,MotionEvent.ACTION_CANCEL,50,rtl,false,true,false,0);
      scenario(adapter(i),false,MotionEvent.ACTION_CANCEL,50,rtl,false,false,true,0);
      scenario(adapter(i),false,MotionEvent.ACTION_CANCEL,150,rtl,false,false,false,0);
      scenario(adapter(i),false,MotionEvent.ACTION_UP,50,rtl,false,false,false,1);
      scenario(adapter(i),false,MotionEvent.ACTION_UP,149,rtl,true,false,false,1);
      scenario(adapter(i),false,MotionEvent.ACTION_UP,150,rtl,false,false,false,0);
      scenario(adapter(i),false,MotionEvent.ACTION_UP,50,rtl,false,true,false,0);
      scenario(adapter(i),false,MotionEvent.ACTION_UP,50,rtl,false,false,true,1);
      scenario(adapter(i),false,MotionEvent.ACTION_UP,500,rtl,false,false,false,0);
   }
   java.lang.System.out.println("PASS "+checks+" actual fast-scroll cancel/up, calendar target, movement/pointer/timeout and native timer/cleanup checks");
 }
}
'''
for key,val in [('PHOTO',photo),('STORY',story),('HIDE',hide),('SHOW',show),('SETTER',setter),('TOUCH',touch),('LEGACY',legacy)]:
    java=java.replace(key,val)
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'CancelTapCheck.java';f.write_text(java)
    subprocess.run(['java',str(f)],check=True)
