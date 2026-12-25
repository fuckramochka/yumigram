#!/usr/bin/env python3
"""Exact AnimatedTextDrawable/View nonanimated reset queue ownership.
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
old_d="""            } else {
                if (animator != null) {
                    animator.cancel();
                }
                animator = null;
                toSetText = null;
                toSetTextMoveDown = false;
                rawT = t = 0;"""
new_d="""            } else {
                // Cancellation also invokes onAnimationEnd. Retire queued text first.
                toSetText = null;
                toSetTextMoveDown = false;
                if (animator != null) {
                    animator.cancel();
                }
                animator = null;
                rawT = t = 0;"""
old_v="""                toSetMoveDown = moveDown;
                return;
            }
        }
        int wasWidth = (int) drawable.getWidth();"""
new_v="""                toSetMoveDown = moveDown;
                return;
            }
        } else {
            // The drawable's cancelled animation can invoke the view's finish listener.
            toSetText = null;
            toSetMoveDown = false;
        }
        int wasWidth = (int) drawable.getWidth();"""
assert s.count(new_d)==s.count(new_v)==1
legacy=s.replace(new_d,old_d).replace(new_v,old_v)
if len(sys.argv)>2:assert legacy==Path(sys.argv[2]).read_text(),'outside approved reset ordering changed'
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
assert finish==ofinish and cancel==block(legacy,'public void cancelAnimation()')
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
   AnimatedTextView(boolean old){legacy=old;drawable=new AnimatedTextDrawable(old);FINISH}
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
 static void aba(boolean view,String target){
   Subject old=new Subject(view,true),candidate=new Subject(view,false);
   for(Subject s:new Subject[]{old,candidate}){
      s.set("1");s.set(target);s.set("stale");
      ok("stale".contentEquals(s.pending())&&s.direction(),"older pending");
      ValueAnimator animator=s.d.animator;
      int a=starts,b=cancels,l=layouts,i=s.d.invalidations,w=s.d.widthCalls;
      s.set(target);
      ok(s.d.animator==animator&&starts==a&&cancels==b&&layouts==l&&s.d.invalidations==i&&s.d.widthCalls==w,"same-target request preserves active animation/layout/callbacks");
      ok(animator.duration==320&&animator.delay==5,"native animation timing");
      if(s==old)ok("stale".contentEquals(s.pending()),"baseline stale queue confirmed");
      else assertClean(s);
      s.finish();
      if(s==old){text(s,"stale");s.finish();}
      else {text(s,target);ok(!s.d.isAnimating()&&s.d.finishCalls==1,"no extra animation, native finish once");}
   }
 }
 static String trace(boolean view,boolean legacy,int mode){
   int start=starts, cancel=cancels, end=ends, lay=layouts;
   Subject s=new Subject(view,legacy);
   if(mode==0){
      s.set("1");s.set("2");s.set("3",true,false);s.set("4",true,true);
      ok("4".contentEquals(s.pending()),"latest distinct value replaces pending");
      s.finish();text(s,"4");s.finish();assertClean(s);
   }else if(mode==1){
      s.d.allowCancel=true;s.set("1");s.set("2");s.set("3",true,false);s.set("2",true,true);
      ValueAnimator prior=s.d.animator;s.set("2");ok(s.d.animator==prior,"allowCancel true same target unchanged");
      text(s,"2");s.finish();assertClean(s);
   }else if(mode==2){
      s.set("1");s.set("2");s.set("reset",false,false);text(s,"reset");ok(!s.d.isAnimating(),"nonanimated reset remains immediate");
      s.set(null,false,true);text(s,"");ok(!s.d.isAnimating(),"null reset remains empty");assertClean(s);
      s.set("",false,true);text(s,"");
   }else if(mode==3){
      s.set("",false,true);s.set("2");s.set("",true,false);s.finish();text(s,"");s.finish();assertClean(s);
   }else{
      s.set("1");s.set("2");s.d.animator.step(.45f);s.set("2");s.finish();text(s,"2");assertClean(s);
   }
   return s.d.currentText+":"+(starts-start)+":"+(cancels-cancel)+":"+(ends-end)+":"+(layouts-lay)+":"+s.d.invalidations+":"+s.d.widthCalls+":"+s.d.finishCalls+":"+(s.v==null?0:s.v.requests);
 }
 static long running(){return ValueAnimator.all.stream().filter(a->a.running).count();}
 static void resetProof(boolean view,boolean legacy,CharSequence target,boolean allowAfterQueue,boolean nullAnimated){
    ValueAnimator.all.clear();
    Subject s=new Subject(view,legacy);
    s.set("1");s.set("2");s.set("3",true,true);
    ok("3".contentEquals(s.pending())&&s.direction(),"older queued text");
    if(allowAfterQueue)s.d.allowCancel=true;
    int a=starts,b=cancels,e=ends,f=s.d.finishCalls;
    s.set(target,nullAnimated,true);
    text(s,target==null?"":target.toString());
    assertClean(s);
    ok(!s.d.isAnimating(),"nonanimated facade settled");
    if(legacy){
       ok(starts==a+1&&cancels==b+1&&ends==e+1&&running()==1,"old cancellation replays pending and leaves orphan");
       ValueAnimator orphan=ValueAnimator.all.stream().filter(x->x.running).findFirst().orElseThrow();
       s.set("next");ValueAnimator next=s.d.animator;
       ok(next!=null&&next!=orphan&&next.running&&s.d.oldParts!=null,"actual next animation starts");
       orphan.end();
       ok(next.running&&s.d.animator==null&&s.d.oldParts==null,"old orphan end corrupts next animator and parts");
       next.end();
    } else {
       ok(starts==a&&cancels==b+1&&ends==e+1&&running()==0,"reset cancels current only, no obsolete animation");
       ok(s.d.finishCalls==f+1,"ordinary cancel still invokes native finish callback once");
       s.set("next");ValueAnimator next=s.d.animator;
       ok(next!=null&&next.running&&s.d.oldParts!=null&&running()==1,"next animation has exclusive owner");
       ok(next.duration==320&&next.delay==5,"native animation timings unchanged");
       next.step(.4f);ok(s.d.animator==next&&s.d.oldParts!=null,"next animation survives update");
       s.finish();text(s,"next");ok(!s.d.isAnimating()&&running()==0,"next animation ends normally");assertClean(s);
    }
 }
 static String cancelTrace(boolean view,boolean legacy){
    int a=starts,b=cancels,e=ends,l=layouts;
    Subject s=new Subject(view,legacy);
    s.set("a");s.set("b");s.set("c");
    s.d.cancelAnimation();
    text(s,"c");ok(s.d.isAnimating(),"explicit cancelAnimation still completes pending queue natively");
    s.finish();assertClean(s);
    return s.d.currentText+":"+(starts-a)+":"+(cancels-b)+":"+(ends-e)+":"+(layouts-l)+":"+s.d.finishCalls+":"+s.d.invalidations+":"+s.d.widthCalls;
 }
 public static void main(String[] args){
    for(boolean view:new boolean[]{false,true}){
       for(CharSequence reset:new CharSequence[]{"reset","2","",null}){
          for(boolean toggle:new boolean[]{false,true}){
             resetProof(view,true,reset,toggle,false);
             resetProof(view,false,reset,toggle,false);
          }
       }
       if(!view){resetProof(false,true,null,false,true);resetProof(false,false,null,false,true);}
       for(int mode=0;mode<5;mode++)ok(trace(view,true,mode).equals(trace(view,false,mode)),"unaffected normal layout/callback/timing trace parity "+mode+" view "+view);
       ok(cancelTrace(view,true).equals(cancelTrace(view,false)),"explicit cancelAnimation behavior preserved");
    }
    java.lang.System.out.println("PASS "+checks+" exact nonanimated reset/orphan/new owner, allowCancel/null/empty and normal callback/timing/layout parity assertions");
 }
}
'''

for key,val in [('CANCEL_D',cancel),('CAND_D',d),('OLD_D',od),('CAND_V',v),('OLD_V',ov),('FINISH',finish)]:
    java=java.replace(key,val)
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'AnimatedTextPendingCheck.java'
    f.write_text(java)
    subprocess.run(['java',str(f)],check=True)
