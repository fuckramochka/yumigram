#!/usr/bin/env python3
"""Exact AnimatedTextView queued direction, compared with direct drawable.
Synthetic layout and Animator.cancel→end only; no Android rendering or device timing.
"""
from pathlib import Path
import tempfile
import subprocess
import sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/ui/Components/AnimatedTextView.java').read_text()
def block(t,a,start=0):
    i=t.index(a,start);e=t.index('{',i)+1;d=1
    while d:
        d+=(t[e]=='{')-(t[e]=='}');e+=1
    return t[i:e]
old='AnimatedTextView.this.setText(toSetText, toSetMoveDown, true);'
new='AnimatedTextView.this.setText(toSetText, true, toSetMoveDown);'
assert s.count(new)==1 and old not in s
legacy=s.replace(new,old)
if len(sys.argv)>2: assert legacy==Path(sys.argv[2]).read_text(),'outside approved argument order changed'
sig='public void setText(CharSequence text, boolean animated, boolean moveDown)'
def extract(t):
 d=block(t,sig)
 v=block(t,sig,t.index(d)+len(d))
 at=t.index('public AnimatedTextView(Context context, boolean splitByWords, boolean preserveIndex, boolean startFromEnd, boolean enforceByLetter, boolean startEndDiff)')
 finish=block(t,'drawable.setOnAnimationFinishListener(() -> {',at)+');'
 return d,v,finish
d,v,finish=extract(s)
od,ov,ofinish=extract(legacy)
cancel=block(s,'public void cancelAnimation()')
assert d==od and v==ov and cancel==block(legacy,'public void cancelAnimation()')
d=d.replace(sig,'private void candidateSetText(CharSequence text, boolean animated, boolean moveDown)',1)
v=v.replace(sig,'private void candidateSetText(CharSequence text, boolean animated, boolean moveDown)',1)
od=od.replace(sig,'private void legacySetText(CharSequence text, boolean animated, boolean moveDown)',1)
ov=ov.replace(sig,'private void legacySetText(CharSequence text, boolean animated, boolean moveDown)',1)
java=r'''
import java.util.*;
class AnimatedTextPendingCheck {
 static int checks,layouts,starts,cancels,ends;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class TextUtils {static boolean equals(CharSequence a,CharSequence b){return Objects.equals(a,b);}}
 static class AndroidUtilities {static boolean isRTL(CharSequence a){return false;}}
 static class Rect {int width(){return 500;}}
 static class StaticLayout {int width;StaticLayout(CharSequence s){width=s.length();layouts++;}}
 static class Part {float width;Part(StaticLayout x,float w,int p){width=x.width;}}
 static class WordSequence implements CharSequence {
   CharSequence s;WordSequence(CharSequence s){this.s=s;}public int length(){return s.length();}public char charAt(int i){return s.charAt(i);}public CharSequence subSequence(int a,int b){return s.subSequence(a,b);}
 }
 interface RegionCallback {void run(CharSequence c,int a,int b);}
 static class Animator {}
 static class AnimatorListenerAdapter {public void onAnimationEnd(Animator a){}}
 interface UpdateListener {void run(ValueAnimator a);}
 static class ValueAnimator extends Animator{
   final List<AnimatorListenerAdapter> listeners=new ArrayList<>();
   final List<UpdateListener> updates=new ArrayList<>();
   boolean running;long delay,duration;Object interpolation;
   float value;
   static final List<ValueAnimator> all=new ArrayList<>();
   static ValueAnimator ofFloat(float a,float b){ValueAnimator v=new ValueAnimator();all.add(v);return v;}
   void addUpdateListener(UpdateListener l){updates.add(l);}
   void addListener(AnimatorListenerAdapter a){listeners.add(a);}
   void setStartDelay(long d){delay=d;}void setDuration(long d){duration=d;}void setInterpolator(Object i){interpolation=i;}
   Object getAnimatedValue(){return value;}
   void start(){running=true;starts++;}
   boolean isRunning(){return running;}
   void step(float f){value=f;for(var l:updates)l.run(this);}
   void cancel(){if(running){cancels++;end();}}
   void end(){if(!running)return;running=false;ends++;for(var l:listeners)l.onAnimationEnd(this);}
 }
 static class AnimatedTextDrawable {
   CharSequence currentText,oldText,toSetText;
   boolean toSetTextMoveDown,allowCancel,splitByWords,isRTL,moveDown;
   final Rect bounds=new Rect();int overrideFullWidth;
   Part[] currentParts,oldParts;float currentWidth,oldWidth,rawT,t;
   ValueAnimator animator;Runnable widthUpdatedListener,onAnimationFinishListener;
   long animateDelay=5,animateDuration=320;final Object LINEAR_INTERPOLATOR=new Object();
   boolean legacy;
   int invalidations,finishCalls,widthCalls;
   AnimatedTextDrawable(boolean old){legacy=old;widthUpdatedListener=()->widthCalls++;}
   void setOnAnimationFinishListener(Runnable listener){onAnimationFinishListener=()->{finishCalls++;listener.run();};}
   boolean isAnimating(){return animator!=null&&animator.isRunning();}
   CharSequence getText(){return currentText;}float getWidth(){return currentWidth;}
   void setBounds(int a,int b,int c,int d){}
   void resetCurrentHeight(){}void resetOldHeight(){}void includeCurrentPartHeight(Part p){}void includeOldPartHeight(Part p){}
   StaticLayout makeLayout(CharSequence s,int width){return new StaticLayout(s);}
   void diff(CharSequence from,CharSequence to,RegionCallback equal,RegionCallback n,RegionCallback o){n.run(to,0,to.length());o.run(from,0,from.length());}
   void clearCurrentParts(){currentParts=null;}void clearOldParts(){oldParts=null;}
   float interpolate(float x){return x;}
   void invalidateSelf(){invalidations++;}
   public void setText(CharSequence s,boolean a,boolean m){if(legacy)legacySetText(s,a,m);else candidateSetText(s,a,m);}
   CANCEL_D
   CAND_D
   OLD_D
 }
 static class AnimatedTextView {
   CharSequence toSetText;boolean toSetMoveDown,first=true;
   AnimatedTextDrawable drawable;int lastMaxWidth=500,requests;boolean legacy;
   AnimatedTextView(boolean old){legacy=old;drawable=new AnimatedTextDrawable(old);if(old){OLD_FINISH}else{NEW_FINISH}}
   int getPaddingLeft(){return 0;}int getPaddingTop(){return 0;}int getPaddingRight(){return 0;}int getPaddingBottom(){return 0;}int getMeasuredHeight(){return 20;}void requestLayout(){requests++;}
   public void setText(CharSequence s,boolean a,boolean m){if(legacy)legacySetText(s,a,m);else candidateSetText(s,a,m);}
   CAND_V
   OLD_V
 }
 static class Subject{
   final AnimatedTextDrawable d;
   final AnimatedTextView v;
   Subject(boolean view,boolean legacy){
      v=view?new AnimatedTextView(legacy):null;
      d=v!=null?v.drawable:new AnimatedTextDrawable(legacy);
      if(v==null)d.setOnAnimationFinishListener(()->{});
   }
   void set(CharSequence s,boolean a,boolean m){if(v!=null)v.setText(s,a,m);else d.setText(s,a,m);}
   void set(CharSequence s){set(s,true,true);}
   CharSequence pending(){return v==null?d.toSetText:v.toSetText;}
   boolean direction(){return v==null?d.toSetTextMoveDown:v.toSetMoveDown;}
   void finish(){if(d.animator!=null)d.animator.end();}
 }
 static void text(Subject s,String expected){ok(expected.contentEquals(s.d.currentText),"current text "+expected+" vs "+s.d.currentText);}
 static void assertClean(Subject s){ok(s.pending()==null&&!s.direction(),"pending and direction cleared");}

 static String queued(boolean view,boolean legacy,String target,boolean direction,boolean replace) {
   ValueAnimator.all.clear();
   int a=starts,b=cancels,e=ends;
   Subject s=new Subject(view,legacy);
   s.set("A",false,true);s.set("BB",true,true);
   if(replace)s.set("obsolete",true,!direction);
   ValueAnimator first=s.d.animator;
   s.set(target,true,direction);
   ok(s.d.animator==first&&first.running,"new value is queued while first animation runs");
   ok(target.contentEquals(s.pending())&&s.direction()==direction,"latest pending direction stored");
   int l=layouts, w=s.d.widthCalls, f=s.d.finishCalls, r=view?s.v.requests:0;
   s.finish();
   text(s,target);assertClean(s);
   if(view&&legacy&&!direction){
      ok(!s.d.isAnimating()&&s.d.animator==null&&starts==a+1,"old wrapper loses upward animation");
      ok(s.d.oldParts==null,"old wrapper snaps immediately");
      ok(s.d.finishCalls==f+1,"old wrapper fires only original finish");
      return "snap";
   }
   ValueAnimator second=s.d.animator;
   ok(second!=null&&second!=first&&second.running,"queued animation starts");
   ok(s.d.moveDown==direction,"queued direction preserved");
   ok(s.d.oldParts!=null&&"BB".contentEquals(s.d.oldText),"native source transition retained");
   ok(s.d.rawT==0&&s.d.t==0&&second.delay==5&&second.duration==320,"native start interpolation and timing");
   ok(second.interpolation==s.d.LINEAR_INTERPOLATOR,"native interpolator");
   ok(layouts==l+2&&s.d.widthCalls==w+2,"native old/new parts and width listeners");
   if(view)ok(s.v.requests==r+(target.length()>2?1:0),"wrapper width growth requests layout only when needed");
   second.step(.4f);ok(s.d.t==.4f&&second.running&&s.d.oldParts!=null,"active transition advances");
   s.finish();text(s,target);assertClean(s);
   ok(!s.d.isAnimating()&&s.d.animator==null&&s.d.oldParts==null,"settles to latest text");
   ok(starts==a+2&&cancels==b&&ends==e+2,"exact two animations and no cancel");
   ok(s.d.finishCalls==f+(view?2:1),"native finish ownership");
   return target+":"+direction+":"+(starts-a)+":"+(ends-e)+":"+(layouts-l)+":"+(s.d.widthCalls-w);
 }
 public static void main(String[] args){
    for(String target:new String[]{"C","CC","longer value",""})for(boolean replace:new boolean[]{false,true}){
      for(boolean direction:new boolean[]{false,true}){
         String direct=queued(false,false,target,direction,replace);
         ok(direct.equals(queued(false,true,target,direction,replace)),"direct drawable unchanged");
         ok(direct.equals(queued(true,false,target,direction,replace)),"wrapper now matches direct queued motion");
         String old=queued(true,true,target,direction,replace);
         ok(direction?direct.equals(old):"snap".equals(old),"old direction-specific proof");
      }
    }
    java.lang.System.out.println("PASS "+checks+" exact queued upward/downward animation, replacement, width/layout/timing/finish assertions");
 }
}
'''
for key,val in [('CANCEL_D',cancel),('CAND_D',d),('OLD_D',od),('CAND_V',v),('OLD_V',ov),('OLD_FINISH',ofinish),('NEW_FINISH',finish)]:
    java=java.replace(key,val)
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'AnimatedTextPendingCheck.java'
    f.write_text(java)
    subprocess.run(['java',str(f)],check=True)
