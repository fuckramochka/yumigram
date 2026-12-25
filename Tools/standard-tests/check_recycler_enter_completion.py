#!/usr/bin/env python3
"""Exact RecyclerItemsEnterAnimator with fake view/observer/animator.
AOSP empty AnimatorSet.start synchronously end; no Android process or device timing.
"""
from pathlib import Path
import sys,subprocess,tempfile
root=Path(sys.argv[1]).resolve()
p=root if root.is_file() else root/"TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerItemsEnterAnimator.java"
s=p.read_text()
a='''                currentAnimations.add(animatorSet);
                animatorSet.start();
                animatorSet.addListener(new AnimatorListenerAdapter() {'''
b='''                currentAnimations.add(animatorSet);
                animatorSet.addListener(new AnimatorListenerAdapter() {'''
c='''                        }
                    }
                });
                return false;'''
d='''                        }
                    }
                });
                animatorSet.start();
                return false;'''
assert s.count(b)==s.count(d)==1
legacy=s.replace(b,a).replace(d,c)
if len(sys.argv)>2:assert legacy==Path(sys.argv[2]).read_text()
candidate=s[s.index('public class RecyclerItemsEnterAnimator {'):].replace('public class RecyclerItemsEnterAnimator {','static class RecyclerItemsEnterAnimator {',1)
historical=legacy[legacy.index('public class RecyclerItemsEnterAnimator {'):].replace('public class RecyclerItemsEnterAnimator {','static class LegacyEnterAnimator {',1).replace('public RecyclerItemsEnterAnimator(','public LegacyEnterAnimator(',1)
java=r'''
import java.util.*;
class EnterFixture {
 static int checks;
 static boolean syncNonempty;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class SparseArray<T>{
   final Map<Integer,T> map=new HashMap<>();
   int clears;
   T get(int k,T fallback){return map.getOrDefault(k,fallback);}
   void put(int k,T v){map.put(k,v);}
   void remove(int k){map.remove(k);}
   void clear(){clears++;map.clear();}
   int size(){return map.size();}
 }
 static class View{static final Object ALPHA=new Object();int position,top;float alpha=1;
   View(int p,int t){position=p;top=t;}
   void setAlpha(float a){alpha=a;}float getAlpha(){return alpha;}int getTop(){return top;}
 }
 static class FlickerLoadingView extends View{FlickerLoadingView(int p,int t){super(p,t);}}
 static class ViewTreeObserver{
   interface OnPreDrawListener{boolean onPreDraw();}
   final ArrayList<OnPreDrawListener> listeners=new ArrayList<>();int calls;
   void removeOnPreDrawListener(OnPreDrawListener listener){listeners.remove(listener);}
   void addOnPreDrawListener(OnPreDrawListener listener){listeners.add(listener);}
   void dispatch(){for(var l:new ArrayList<>(listeners)){calls++;ok(!l.onPreDraw(),"native preDraw return false");}}
 }
 static class RecyclerView{
   static class LayoutManager{final Set<View> ignored=new HashSet<>();void ignoreView(View v){ignored.add(v);}void stopIgnoringView(View v){ignored.remove(v);}}
 }
 static class RecyclerListView extends RecyclerView{
   final ArrayList<View> children=new ArrayList<>();final ViewTreeObserver observer=new ViewTreeObserver();
   final LayoutManager manager=new LayoutManager();int invalidates;Object registered;
   int getChildCount(){return children.size();}View getChildAt(int i){return children.get(i);}
   int getChildAdapterPosition(View v){return v.position;}
   void setItemsEnterAnimator(Object o){registered=o;}
   LayoutManager getLayoutManager(){return manager;}
   void removeView(View v){children.remove(v);}void addView(View v){children.add(v);}
   ViewTreeObserver getViewTreeObserver(){return observer;}
   int getMeasuredHeight(){return 100;}
   void invalidate(){invalidates++;}
 }
 static class AnimatorListenerAdapter{public void onAnimationEnd(Animator a){}}
 static class Animator{
   final ArrayList<AnimatorListenerAdapter> listeners=new ArrayList<>();
   boolean running,finished;
   void addListener(AnimatorListenerAdapter l){listeners.add(l);}
   void start(){running=true;}
   void end(){if(!running||finished)return;running=false;finished=true;for(var l:new ArrayList<>(listeners))l.onAnimationEnd(this);}
   void cancel(){end();}
 }
 interface UpdateListener{void update(ValueAnimator a);}
 static class ValueAnimator extends Animator{
   static final ArrayList<ValueAnimator> standalone=new ArrayList<>();
   final ArrayList<UpdateListener> updates=new ArrayList<>();long delay,duration;float value;
   static ValueAnimator ofFloat(float a,float b){ValueAnimator v=new ValueAnimator();standalone.add(v);return v;}
   void addUpdateListener(UpdateListener a){updates.add(a);}
   void setStartDelay(long d){delay=d;}void setDuration(long d){duration=d;}
   Object getAnimatedValue(){return value;}
   void step(float v){value=v;for(var u:updates)u.update(this);}
   @Override void end(){if(running&&!finished)step(1);super.end();}
 }
 static class ObjectAnimator extends ValueAnimator{
   View target;
   static ObjectAnimator ofFloat(View v,Object property,float a,float b){ObjectAnimator o=new ObjectAnimator();o.target=v;standalone.add(o);return o;}
   @Override void step(float v){target.setAlpha(1-v);super.step(v);}
 }
 static class AnimatorSet extends Animator{
   final ArrayList<ValueAnimator> childAnimations=new ArrayList<>();
   int starts;
   void playTogether(ValueAnimator a){childAnimations.add(a);ValueAnimator.standalone.remove(a);}
   @Override void start(){starts++;super.start();for(var a:childAnimations)a.start();if(childAnimations.isEmpty()||syncNonempty)end();}
   @Override void end(){if(running&&!finished){for(var a:childAnimations)a.end();super.end();}}
 }
'''
java+=candidate+chr(10)+historical+chr(10)
java+=r'''
 static class Subject{
   RecyclerListView list=new RecyclerListView();
   RecyclerItemsEnterAnimator c;LegacyEnterAnimator l;
   boolean historical;
   Subject(boolean old,boolean always){historical=old;if(old)l=new LegacyEnterAnimator(list,always);else c=new RecyclerItemsEnterAnimator(list,always);}
   void add(int p,int t){list.addView(new View(p,t));}void show(int from){if(historical)l.showItemsAnimated(from);else c.showItemsAnimated(from);}
   void draw(){if(historical)l.dispatchDraw();else c.dispatchDraw();}
   void cancel(){if(historical)l.cancel();else c.cancel();}
   void detach(){if(historical)l.onDetached();else c.onDetached();}
   ArrayList<AnimatorSet> active(){return historical?l.currentAnimations:c.currentAnimations;}
   ArrayList<ViewTreeObserver.OnPreDrawListener> pending(){return historical?l.preDrawListeners:c.preDrawListeners;}
   SparseArray<Float> alphas(){return historical?l.listAlphaItems:c.listAlphaItems;}
   Set<View> ignored(){return historical?l.ignoreView:c.ignoreView;}
   void alphaProgress(boolean v){if(historical)l.animateAlphaProgressView=v;else c.animateAlphaProgressView=v;}
 }
 static void empty(boolean old,boolean rows){
   Subject s=new Subject(old,false);
   if(rows){s.add(1,0);s.add(2,80);}
   for(int i=0;i<500;i++){
      s.show(100);
      ok(s.pending().size()==1&&s.list.observer.listeners.size()==1,"one pending native preDraw");
      s.list.observer.dispatch();
      ok(s.pending().isEmpty()&&s.list.observer.listeners.isEmpty(),"preDraw retired");
      ok(s.alphas().size()==0,"no visible eligible rows");
      ok(s.active().size()==(old?i+1:0),"old retains completed set; candidate retires synchronously");
      if(old)ok(s.active().get(i).finished,"retained set already ended");
   }
   ok(s.alphas().clears==(old?0:500),"native final cleanup runs for each completed lone set");
   s.detach();ok(s.active().isEmpty()&&s.pending().isEmpty()&&s.alphas().size()==0,"detach still clears");
 }
 static void overlap(boolean old,boolean always){
   Subject s=new Subject(old,always);s.add(3,-20);s.add(4,75);s.show(4);s.list.observer.dispatch();
   ok(s.alphas().size()==2&&s.active().size()==1,"two native eligible children");
   AnimatorSet first=s.active().get(0);
   s.draw();ok(s.list.children.get(0).alpha==0&&s.list.children.get(1).alpha==0,"native initial alpha");
   ok(first.childAnimations.get(0).delay==0&&first.childAnimations.get(1).delay==75,"native stagger delay");
   for(var a:first.childAnimations){ok(a.duration==200,"native 200ms duration");a.step(.5f);}
   s.draw();ok(s.list.children.get(0).alpha==.5f&&s.list.children.get(1).alpha==.5f,"native alpha half");
   s.show(4);s.list.observer.dispatch(); // same positions already active → empty set.
   ok(s.active().size()==(old?2:1)&&s.alphas().size()==2,"completed overlap empty cannot steal active alpha");
   s.draw();ok(s.list.children.get(0).alpha==.5f,"native alpha remains");
   s.add(5,120);s.show(6);s.list.observer.dispatch();
   AnimatorSet second=s.active().get(s.active().size()-1);
   ok(second.childAnimations.size()==1&&second.childAnimations.get(0).delay==100,"new visible row independent and delay clamped");
   first.end();s.draw();
   ok(s.alphas().size()==1&&s.list.children.get(0).alpha==1&&s.list.children.get(2).alpha==0,"overlap first end leaves newer alpha");
   second.end();s.draw();ok(s.alphas().size()==0&&s.list.children.get(2).alpha==1,"native second end restores alpha");
   ok(s.active().size()==(old?1:0)&&s.alphas().clears==(old?0:1),"last active cleanup now reached");
   s.cancel();ok(s.active().isEmpty(),"native explicit cancel cleanup");
 }
 static String normal(boolean old,boolean progress,boolean alphaProgress,boolean cancel,boolean always){
   ValueAnimator.standalone.clear();
   Subject s=new Subject(old,always);s.alphaProgress(alphaProgress);
   s.add(1,0);s.add(2,30);
   FlickerLoadingView f=null;
   if(progress){f=new FlickerLoadingView(3,80);s.list.addView(f);}
   s.show(2);
   if(progress){ok(s.ignored().contains(f)&&s.list.manager.ignored.contains(f),"native progress ignored during exit");ok(ValueAnimator.standalone.size()==1,"native progress separate animator");}
   s.list.observer.dispatch();ok(s.active().size()==1,"native nonempty set registered");
   AnimatorSet a=s.active().get(0);ok(a.childAnimations.size()==2,"native two new records");
   for(var x:a.childAnimations)x.step(.2f);
   s.draw();ok(s.list.children.get(0).alpha==.2f,"native drawing during animation");
   if(cancel)s.cancel();else a.end();
   if(progress){ValueAnimator.standalone.get(0).end();ok(!s.ignored().contains(f)&&!s.list.manager.ignored.contains(f)&&!s.list.children.contains(f)&&f.alpha==1,"native progress end restores/releases");}
   s.draw();ok(s.active().isEmpty()&&s.alphas().size()==0&&s.pending().isEmpty(),"native end/cancel complete");
   ok(s.list.children.get(0).alpha==1&&s.list.children.get(1).alpha==1,"normal final alpha");
   return s.list.invalidates+":"+s.alphas().clears+":"+s.list.observer.calls;
 }
 static void pendingCancel(boolean old){
   Subject s=new Subject(old,false);s.add(1,0);s.show(0);s.detach();s.list.observer.dispatch();
   ok(s.pending().isEmpty()&&s.active().isEmpty()&&s.list.observer.calls==0,"native detach cancels pending preDraw");
 }
 static void syncCompletion(boolean old){
   syncNonempty=true;Subject s=new Subject(old,false);s.add(0,0);s.show(0);s.list.observer.dispatch();s.draw();
   ok(s.active().size()==(old?1:0)&&s.alphas().size()==0&&s.list.children.get(0).alpha==1,"synthetic synchronous nonempty callback ownership stress");
   syncNonempty=false;
 }
 public static void main(String[] args){
   for(boolean old:new boolean[]{false,true}){
      for(boolean rows:new boolean[]{false,true})empty(old,rows);
      for(boolean always:new boolean[]{false,true})overlap(old,always);
      pendingCancel(old);syncCompletion(old);
   }
   for(boolean p:new boolean[]{false,true})for(boolean pe:new boolean[]{false,true})for(boolean c:new boolean[]{false,true})for(boolean a:new boolean[]{false,true})
      ok(normal(false,p,pe,c,a).equals(normal(true,p,pe,c,a)),"ordinary nonempty/progress/cancel trace parity");
   System.out.println("PASS "+checks+" exact enter-animation ownership/empty/overlap/alpha/cancel assertions; 2000 synthetic empty preDraw routes");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"EnterFixture.java";f.write_text(java)
    subprocess.run(["java",str(f)],check=True)
