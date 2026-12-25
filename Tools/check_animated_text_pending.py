#!/usr/bin/env python3
"""Exact AnimatedTextDrawable and AnimatedTextView setText/finish queue methods.
Host uses synthetic layouts and animator lifecycle; no actual UI or frame timing.
"""
from pathlib import Path
import tempfile
import subprocess
import sys

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/ui/Components/AnimatedTextView.java').read_text()
def block(t,a,start=0):
    i=t.index(a,start);e=t.index('{',i)+1;d=1
    while d:d+=(t[e]=='{')-(t[e]=='}');e+=1
    return t[i:e]
old_d='''                if (TextUtils.equals(text, currentText)) {
                    return;
                }'''
new_d='''                if (TextUtils.equals(text, currentText)) {
                    // The latest value is already the animation target; discard an older queued value.
                    toSetText = null;
                    toSetTextMoveDown = false;
                    return;
                }'''
old_v='''        if (animated && !TextUtils.equals(text, drawable.getText())) {
            if (drawable.allowCancel) {'''
new_v='''        if (animated) {
            if (TextUtils.equals(text, drawable.getText())) {
                // The view has its own pending value while the drawable animates.
                toSetText = null;
                toSetMoveDown = false;
            } else if (drawable.allowCancel) {'''
assert s.count(new_d)==s.count(new_v)==1
legacy=s.replace(new_d,old_d).replace(new_v,old_v)
# If the later reset fix is present, preserve its nonanimated-only condition
# when reconstructing the old combined animated-and-different-text branch.
# Otherwise that reconstructed branch would clear the old queue even for an
# animated same-target request, hiding the very ABA regression under test.
reset_else = """        } else {
            // The drawable's cancelled animation can invoke the view's finish listener.
            toSetText = null;
            toSetMoveDown = false;
        }
        int wasWidth"""
if reset_else in s:
    assert legacy.count(reset_else)==1
    legacy=legacy.replace(reset_else,reset_else.replace("        } else {","        }\n        if (!animated) {",1))
if len(sys.argv)>2:
    assert legacy==Path(sys.argv[2]).read_text(),'outside approved queue edits changed'
sig='public void setText(CharSequence text, boolean animated, boolean moveDown)'
def extract(t):
    d=block(t,sig)
    v=block(t,sig,t.index(d)+len(d))
    at=t.index('public AnimatedTextView(Context context, boolean splitByWords, boolean preserveIndex, boolean startFromEnd, boolean enforceByLetter, boolean startEndDiff)')
    finish=block(t,'drawable.setOnAnimationFinishListener(() -> {',at)+');'
    return d,v,finish
d,v,finish=extract(s)
od,ov,ofinish=extract(legacy)
assert finish==ofinish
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
   static ValueAnimator ofFloat(float a,float b){return new ValueAnimator();}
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
 public static void main(String[] args){
   for(boolean view:new boolean[]{false,true}){
      aba(view,"2");aba(view,"");
      for(int mode=0;mode<5;mode++)ok(trace(view,true,mode).equals(trace(view,false,mode)),"unaffected original trace parity "+mode+" view "+view);
      Subject s=new Subject(view,false);
      s.set("1");s.set("2");s.set("3");s.d.allowCancel=true;s.set("2");assertClean(s);s.finish();text(s,"2");
      s.set("4");s.d.allowCancel=false;s.set("5");s.set("4");assertClean(s);s.set("new",false,true);text(s,"new");
      ok(!s.d.isAnimating(),"cleared ABA then immediate native reset");
      s.set(null,false,true);text(s,"");
   }
   java.lang.System.out.println("PASS "+checks+" actual direct/view ABA queue, native finish, timing, reset/null/empty and unaffected trace checks");
 }
}
'''
for key,val in [('CAND_D',d),('OLD_D',od),('CAND_V',v),('OLD_V',ov),('FINISH',finish)]:
    java=java.replace(key,val)
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'AnimatedTextPendingCheck.java'
    f.write_text(java)
    subprocess.run(['java',str(f)],check=True)
