#!/usr/bin/env python3
"""Exact native AnimatableAdapter/coordinating cancel/clear/end callback, fake views/animator.
No Android rendering, accounts, actual chat data or messages.
"""
from pathlib import Path
import sys,subprocess,tempfile
root=Path(sys.argv[1]).resolve()
p=root if root.is_file() else root/"TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerAnimationScrollHelper.java"
s=p.read_text()
old='''        public void onAnimationEnd() {
            animationRunning = false;
            if (shouldNotifyDataSetChanged || !rangeInserted.isEmpty() || !rangeRemoved.isEmpty()) {
                notifyDataSetChanged();
            }
        }'''
new='''        public void onAnimationEnd() {
            if (!animationRunning) {
                return;
            }
            animationRunning = false;
            final boolean hasPendingChanges = shouldNotifyDataSetChanged || !rangeInserted.isEmpty() || !rangeRemoved.isEmpty();
            shouldNotifyDataSetChanged = false;
            rangeInserted.clear();
            rangeRemoved.clear();
            if (hasPendingChanges) {
                notifyDataSetChanged();
            }
        }'''
assert s.count(new)==1
legacy=s.replace(new,old)
if len(sys.argv)>2:assert legacy==Path(sys.argv[2]).read_text()
def block(t,a):
    i=t.index(a);e=t.index('{',i)+1;d=1
    while d:d+=(t[e]=='{')-(t[e]=='}');e+=1
    return t[i:e]
candidate=block(s,'public static abstract class AnimatableAdapter')
historical=block(legacy,'public static abstract class AnimatableAdapter').replace('class AnimatableAdapter ','class LegacyAnimatableAdapter ',1)
cancel=block(s,'public void cancel()')
clear=block(s,'private void clear()')
end=block(s,'public void onAnimationEnd(Animator animation)')
assert cancel==block(legacy,'public void cancel()')
assert clear==block(legacy,'private void clear()')
assert end==block(legacy,'public void onAnimationEnd(Animator animation)')
java=r'''
import java.util.*;
class AdapterEndFixture {
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class RecyclerView {
   static class Adapter{}
 }
 static class RecyclerListView extends RecyclerView {
   static class SelectionAdapter extends RecyclerView.Adapter {
     final List<String> trace=new ArrayList<>();
     int full;
     Runnable afterNotify;
     public void notifyDataSetChanged(){full++;trace.add("full");Runnable r=afterNotify;afterNotify=null;if(r!=null)r.run();}
     public void notifyItemInserted(int p){trace.add("insert:"+p);}
     public void notifyItemRangeInserted(int p,int n){trace.add("insertRange:"+p+":"+n);}
     public void notifyItemRemoved(int p){trace.add("remove:"+p);}
     public void notifyItemRangeRemoved(int p,int n){trace.add("removeRange:"+p+":"+n);}
     public void notifyItemChanged(int p){trace.add("change:"+p);}
     public void notifyItemRangeChanged(int p,int n){trace.add("changeRange:"+p+":"+n);}
   }
   RecyclerView.Adapter adapter;
   boolean fastScrollAnimationRunning=true;
   int scrollEnableCalls,scrollBarCalls;
   RecyclerView.Adapter getAdapter(){return adapter;}
   void setVerticalScrollBarEnabled(boolean v){scrollBarCalls++;}
   void setScrollEnabled(boolean v){scrollEnableCalls++;}
   final List<View> children=new ArrayList<>();
   int getChildCount(){return children.size();}
   View getChildAt(int i){return children.get(i);}
   void removeView(View v){children.remove(v);}
   final ChildHelper mChildHelper=new ChildHelper();
   class ChildHelper{int getChildCount(){return children.size();}int getHiddenChildCount(){return 0;}}
 }
 static class View{float y;void setTranslationY(float v){y=v;}}
 interface IMessageCell{void setAnimationRunning(boolean a,boolean b);}
 static class LayoutManager{void stopIgnoringView(View v){}}
 static class BuildVars{static final boolean DEBUG_PRIVATE_VERSION=true;}
 static class AnimationCallback{int ends;void ignoreView(View v,boolean b){}void recycleView(View v){}void onEndAnimation(){ends++;}}
 static class Animator {
    Runnable end;
    Animator(Runnable r){end=r;}
    void cancel(){Runnable c=end;end=null;if(c!=null)c.run();}
 }
'''
java+=candidate+chr(10)+historical+chr(10)
# Compile exact helper's listener and methods in native shape for each class.
# The only type rename is for coexisting historical adapter in this Java fixture.
for name,suffix in [('Helper','AnimatableAdapter'),('LegacyHelper','LegacyAnimatableAdapter')]:
    java+=f'''static class {name} {{
    final RecyclerListView recyclerView=new RecyclerListView();
    final LayoutManager layoutManager=new LayoutManager();
    final ArrayList<View> oldViews=new ArrayList<>(),incomingViews=new ArrayList<>();
    final Map<Integer,View> positionToOldView=new HashMap<>();
    final {suffix} finalAnimatableAdapter;
    final AnimationCallback animationCallback=new AnimationCallback();
    Animator animator;
    {name}({suffix} adapter,boolean started){{finalAnimatableAdapter=adapter;recyclerView.adapter=adapter;if(started)animator=new Animator(()->onAnimationEnd(animator));}}
    '''+cancel+clear.replace('AnimatableAdapter',suffix)+end+'}'+chr(10)
java+=r'''
 interface Control {
   void start();void finish();void cancel();boolean active();RecyclerListView.SelectionAdapter adapter();int callbacks();
 }
 static class Subject implements Control {
    AnimatableAdapter a;LegacyAnimatableAdapter b;Helper h;LegacyHelper j;boolean old;
    Subject(boolean legacy,boolean animator){
      old=legacy;if(old){b=new LegacyAnimatableAdapter(){};j=new LegacyHelper(b,animator);}
      else{a=new AnimatableAdapter(){};h=new Helper(a,animator);}
    }
    public void start(){if(old)b.onAnimationStart();else a.onAnimationStart();}
    public void finish(){if(old)b.onAnimationEnd();else a.onAnimationEnd();}
    public void cancel(){if(old)j.cancel();else h.cancel();}
    public boolean active(){return old?b.animationRunning:a.animationRunning;}
    public RecyclerListView.SelectionAdapter adapter(){return old?b:a;}
    public int callbacks(){return old?j.animationCallback.ends:h.animationCallback.ends;}
 }
 static void operation(RecyclerListView.SelectionAdapter a,int k){
   switch(k){
     case 0:a.notifyDataSetChanged();break;
     case 1:a.notifyItemInserted(4);break;
     case 2:a.notifyItemRangeInserted(5,3);break;
     case 3:a.notifyItemRemoved(8);break;
     case 4:a.notifyItemRangeRemoved(2,2);break;
     case 5:a.notifyItemChanged(6);break;
     case 6:a.notifyItemRangeChanged(1,3);break;
   }
 }
 static void ordinary(Subject s){
   var a=s.adapter();
   for(int k=0;k<7;k++)operation(a,k);
   ok(a.trace.equals(List.of("full","insert:4","insertRange:5:3","remove:8","removeRange:2:2","change:6","changeRange:1:3")),"all idle notifications unchanged");
   a.trace.clear();a.full=0;
 }
 static void scenario(boolean historical,int mask,boolean animator){
   Subject s=new Subject(historical,animator);
   ordinary(s);
   s.start();ok(s.active(),"native animation start");
   for(int k=0;k<7;k++)if((mask&(1<<k))!=0)operation(s.adapter(),k);
   ok(s.adapter().trace.isEmpty(),"native during-animation queue/suppression preserved");
   boolean has=(mask&31)!=0;
   s.cancel();ok(!s.active(),"native cancel terminates adapter");
   int expected=has?(historical&&animator?2:1):0;
   ok(s.adapter().full==expected,"actual cancel listener + clear old duplicate/candidate one flush");
   ok(s.callbacks()==(animator?1:0),"native animation callback once or no animator");
   for(int i=0;i<3;i++)s.cancel(); // repeated idle resize/pause calls, exact same native cancel.
   expected+=has&&historical?3:0;
   ok(s.adapter().full==expected,"historical stale idle replays vs candidate no repeat");
   s.start();ok(s.active(),"next animation starts");s.finish();
   ok(s.adapter().full==expected,"new empty animation cannot inherit old pending");
   s.start();operation(s.adapter(),1);s.finish();
   ok(s.adapter().full==expected+1,"new pending delivered once");
   s.finish();
   ok(s.adapter().full==expected+1+(historical?1:0),"duplicate finish guarded");
 }
 static void reentrant(){
   Subject s=new Subject(false,false);s.start();operation(s.adapter(),0);
   // While the old full notification runs, a fresh animation starts and queues work.
   // Clearing after notify would erase this new work. No helper ownership change involved.
   s.adapter().afterNotify=()->{ok(!s.active(),"first end enters notification inactive");s.finish();s.start();operation(s.adapter(),2);};
   s.finish();ok(s.active()&&s.adapter().full==1,"reentrant new-cycle work retained");
   s.finish();ok(!s.active()&&s.adapter().full==2,"new cycle flushes its own pending work once");
   s.finish();ok(s.adapter().full==2,"no stale flush");
 }
 public static void main(String[] args){
   for(int mask=0;mask<128;mask++)for(boolean animator:new boolean[]{false,true})for(boolean historical:new boolean[]{false,true})scenario(historical,mask,animator);
   reentrant();
   System.out.println("PASS "+checks+" exact adapter notification/animation-end/cancel/idle/reentrant assertions; 512 masks and callback routes");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"AdapterEndFixture.java";f.write_text(java)
    subprocess.run(["java",str(f)],check=True)
