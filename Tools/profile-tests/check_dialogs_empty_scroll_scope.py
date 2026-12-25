#!/usr/bin/env python3
"""Actual DialogsAdapter/ViewPage/LinearLayoutManager empty-scroll transitions.

Android View/Animator, diff dispatch and data-controller item population are
synthetic stand-ins; exact adapter bind/reconcile/lifecycle methods, original
global lock route, LLM scroll policy and cell animation listeners are compiled
and executed. No real app data, permission prompts or device claims.
"""
from pathlib import Path
import os,re,sys,subprocess,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
override=Path(sys.argv[2]).resolve() if len(sys.argv)>2 and sys.argv[2]!='-' else None
mode=sys.argv[3] if len(sys.argv)>3 else 'all'
src=root/'TMessagesProj/src/main/java'
adapter=(override/'DialogsAdapter.java' if override else src/'org/telegram/ui/Adapters/DialogsAdapter.java').read_text()
cell=(override/'DialogsEmptyCell.java' if override else src/'org/telegram/ui/Cells/DialogsEmptyCell.java').read_text()
activity=(src/'org/telegram/ui/DialogsActivity.java').read_text()
llm=(src/'androidx/recyclerview/widget/LinearLayoutManager.java').read_text()
def method(s,needle):
 a=s.index(needle); i=s.index('{',a)+1; d=1
 while d:d+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
def optional(s,needle):return method(s,needle) if needle in s else ''
is_new='private void bindEmptyCell(' in adapter
if is_new:
 bind=method(adapter,'private void bindEmptyCell(').replace('private void','void',1)
 assert 'bindEmptyCell((DialogsEmptyCell) holder.itemView);' in method(adapter,'public void onBindViewHolder(')
else:
 sub=method(adapter,'public void onBindViewHolder(')
 a=sub.index('case VIEW_TYPE_EMPTY: {'); b=sub.index('case VIEW_TYPE_REQUIRED_EMPTY:',a)
 old=sub[a:b].replace('case VIEW_TYPE_EMPTY: {','void bindEmptyCell(DialogsEmptyCell cell) {',1)
 old=old.replace('DialogsEmptyCell cell = (DialogsEmptyCell) holder.itemView;','').replace('                break;','')
 bind=old
methods='\n'.join(optional(adapter,n) for n in [
 'public void setRecyclerListView(', 'private void releaseEmptyScrollLock()',
 'private void releaseEmptyScrollLock(DialogsEmptyCell owner, Object token)',
 'private void acquireEmptyScrollLock(', 'private void reconcileEmptyScrollLock()',
 'public void setDialogsType(', 'public void notifyDataSetChanged()',
 'public void updateList(Runnable saveScrollPosition)',
 'public void onViewDetachedFromWindow(RecyclerView.ViewHolder',
 'public void onViewRecycled(RecyclerView.ViewHolder',
 'public void onDetachedFromRecyclerView(RecyclerView recyclerView)',
])
# UI test instrumentation provides snapshots from the real source list update;
# RecyclerView adapter callbacks and controller data only are mocked.
fields='\n'.join(re.findall(r'(?m)^    private (?:DialogsEmptyCell|Object|RecyclerListView|LinearLayoutManager) emptyScrollLock\w+;',adapter))
cell_methods='\n'.join(method(cell,n) for n in [
 'public void setOnUtyanAnimationEndListener(', 'public void setOnUtyanAnimationUpdateListener(',
 'public boolean isUtyanAnimationTriggered()', 'public void startUtyanExpandAnimation()',
 'public void startUtyanCollapseAnimation('])
assert 'if (currentType == TYPE_WELCOME_WITH_CONTACTS)' in method(cell,'public void setType(')
assert 'startUtyanCollapseAnimation(true);' in method(cell,'public void setType(')
llm_methods='\n'.join(method(llm,n) for n in ['public boolean canScrollVertically()', 'public boolean canScrollHorizontally()', 'public void setScrollDisabled('])
activity_method=method(activity,'public void setScrollDisabled(')
rv=(src/'androidx/recyclerview/widget/RecyclerView.java').read_text()
change_adapter=method(rv,'private void setAdapterInternal(')
assert change_adapter.index('mAdapter.onDetachedFromRecyclerView(this)') < change_adapter.index('mAdapter = adapter')
change_layout=method(rv,'public void setLayoutManager(')
assert change_layout.index('mLayout.removeAndRecycleAllViews(') < change_layout.index('mLayout = layout')
source=r'''
import java.util.*;
import java.util.function.Consumer;
class Check {
 static int checks;
 static void req(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class RecyclerView {
  Object adapter; Object layout;
  Object getAdapter(){return adapter;}
  Object getLayoutManager(){return layout;}
  static class ViewHolder {Object itemView;ViewHolder(Object v){itemView=v;}}
  static class Adapter {
   public void notifyDataSetChanged(){}
   public void onViewDetachedFromWindow(ViewHolder h){}
   public void onViewRecycled(ViewHolder h){}
   public void onDetachedFromRecyclerView(RecyclerView v){}
  }
 }
 static class RecyclerListView extends RecyclerView{
  RecyclerListView(){layout=new LinearLayoutManager();}
  LinearLayoutManager llm(){return (LinearLayoutManager) layout;}
 }
 static class LinearLayoutManager{
  static final int HORIZONTAL=0,VERTICAL=1;
  boolean mDisableScroll;int mOrientation=VERTICAL;
  LLM
 }
 static class ViewPage{RecyclerListView listView;ViewPage(RecyclerListView l){listView=l;}}
 static class DialogsActivity{
  ViewPage[] viewPages;float alpha=1f;int alphaCalls;
  DialogsActivity(RecyclerListView... lists){viewPages=Arrays.stream(lists).map(ViewPage::new).toArray(ViewPage[]::new);}
  void setContactsAlpha(float f){alpha=f;alphaCalls++;}
  GLOBAL
 }
 static class DiffUtil{
  static abstract class Callback{
   abstract int getOldListSize();abstract int getNewListSize();
   abstract boolean areItemsTheSame(int a,int b);abstract boolean areContentsTheSame(int a,int b);
  }
  static class DiffResult{void dispatchUpdatesTo(RecyclerView.Adapter a){}}
  static DiffResult calculateDiff(Callback c){return new DiffResult();}
 }
 static class Utilities{static Queue searchQueue=new Queue();static class Queue{void postRunnable(Runnable r){r.run();}}}
 static class AndroidUtilities{
  static void runOnUIThread(Runnable r){r.run();}
  static boolean isTablet(){return false;}static boolean isSmallTablet(){return false;}
 }
 static class DialogsAdapter extends RecyclerView.Adapter{
  static final int VIEW_TYPE_EMPTY=5,VIEW_TYPE_DIALOG=0;
  static final boolean ALLOW_UPDATE_IN_BACKGROUND=false;
  DialogsActivity parentFragment;RecyclerListView recyclerListView;
  int dialogsCount,nextCount,dialogsType,lastDialogsEmptyType=DialogsEmptyCell.TYPE_WELCOME_NO_CONTACTS,nextType=DialogsEmptyCell.TYPE_WELCOME_NO_CONTACTS;
  boolean isTransitionSupport,isOnlySelect,forceUpdatingContacts,hasEmptyRow=true,isCalculatingDiff,updateListPending;
  ArrayList<Integer> onlineContacts;
  static class ItemInternal {
   int viewType,emptyType;ItemInternal(int v,int e){viewType=v;emptyType=e;}
   boolean compare(ItemInternal b){return viewType==b.viewType&&emptyType==b.emptyType;}
  }
  ArrayList<ItemInternal> itemInternals=new ArrayList<>(),oldItems=new ArrayList<>();
  FIELDS
  DialogsAdapter(DialogsActivity p,RecyclerListView l){parentFragment=p;if(l!=null)l.adapter=this;setRecyclerListView(l);}
  int dialogsEmptyType(){return nextType;}
  void updateItemList(){
   dialogsCount=nextCount;itemInternals.clear();
   if(nextCount>0)itemInternals.add(new ItemInternal(VIEW_TYPE_DIALOG,0));
   else if(hasEmptyRow)itemInternals.add(new ItemInternal(VIEW_TYPE_EMPTY,nextType));
  }
  METHODS
  BIND
 }
 static class Animator{}
 static class AnimatorListenerAdapter{
  public void onAnimationEnd(Animator a){}
 }
 static class Easings{static Object easeOutQuad;}
 static class R{static class string{static int NoChatsContactsHelp=1;}}
 static class LocaleController{static String getString(int i){return "fixture";}}
 static class Text{void setText(String x,boolean b){}}
 static class ValueAnimator extends Animator {
  static boolean zero;
  final List<AnimatorListenerAdapter> ls=new ArrayList<>();final List<Consumer<ValueAnimator>> us=new ArrayList<>();
  float from,to,value; boolean active;
  static ValueAnimator ofFloat(float f,float t){ValueAnimator a=new ValueAnimator();a.from=f;a.to=t;return a;}
  ValueAnimator setDuration(long d){return this;}void setInterpolator(Object o){}
  void addUpdateListener(Consumer<ValueAnimator> c){us.add(c);}
  void addListener(AnimatorListenerAdapter l){ls.add(l);}
  Object getAnimatedValue(){return value;}
  void step(float v){value=v;for(Consumer<ValueAnimator> c:us)c.accept(this);}
  void start(){active=true;if(zero){step(to);end();}}
  void end(){active=false;for(AnimatorListenerAdapter l:ls)l.onAnimationEnd(this);}
  void cancel(){if(active)end();}
 }
 static class DialogsEmptyCell{
  static final int TYPE_WELCOME_NO_CONTACTS=0,TYPE_WELCOME_WITH_CONTACTS=1,TYPE_FILTER_NO_UNREAD_CHATS=2;
  int currentType=-1;float utyanCollapseProgress;boolean utyanAnimationTriggered;
  Runnable onUtyanAnimationEndListener;Consumer<Float> onUtyanAnimationUpdateListener;
  ValueAnimator utyanAnimator;final Text subtitleView=new Text();
  void requestLayout(){}
  // Unrelated text/icon binding mocked. Actual animation-start condition from
  // source setType is asserted by Python before this isolated test.
  void setType(int value,boolean forward){
   if(currentType==value)return;currentType=value;
   if(currentType==TYPE_WELCOME_WITH_CONTACTS&&!isUtyanAnimationTriggered())startUtyanCollapseAnimation(true);
  }
  CELL
 }
 static class Scene{
  final RecyclerListView list=new RecyclerListView(),other=new RecyclerListView();
  final DialogsActivity parent=new DialogsActivity(list,other);
  final DialogsAdapter a=new DialogsAdapter(parent,list),b=new DialogsAdapter(parent,other);
 }
 static void refresh(Scene s,int count,boolean update){
  s.a.nextCount=count;
  if(update)s.a.updateList(null);else s.a.notifyDataSetChanged();
 }
 static void expectLocked(Scene s,String why){req(!s.list.llm().canScrollVertically(),why);}
 static void expectUnlocked(Scene s,String why){req(s.list.llm().canScrollVertically(),why);}
 public static void main(String[] args){
  Scene first=new Scene();DialogsEmptyCell one=new DialogsEmptyCell();
  first.a.bindEmptyCell(one);expectLocked(first,"original empty welcome lock");
  refresh(first,2,false);
  expectUnlocked(first,"transient empty→nonempty without animation completion must unlock");
  if(args.length>0&&args[0].equals("baseline"))return;
  for(boolean diff:new boolean[]{false,true}){
   Scene s=new Scene();DialogsEmptyCell c=new DialogsEmptyCell();
   s.a.bindEmptyCell(c);expectLocked(s,"welcome lock");
   req(s.other.llm().canScrollVertically(),"never disable sibling folder");
   refresh(s,4,diff);expectUnlocked(s,"real item replacement unlocks before repaint");
   req(s.other.llm().canScrollVertically(),"sibling unaffected after replacement");
   s.a.nextCount=0;s.a.notifyDataSetChanged();s.a.bindEmptyCell(c);expectLocked(s,"subsequent welcome lock");
   s.a.hasEmptyRow=false;refresh(s,0,diff);expectUnlocked(s,"loading/archive/required empty replaces owner");
   s.a.hasEmptyRow=true;s.a.nextType=DialogsEmptyCell.TYPE_FILTER_NO_UNREAD_CHATS;
   refresh(s,0,diff);s.a.bindEmptyCell(new DialogsEmptyCell());expectUnlocked(s,"no-unread empty route never locks");
  }
  Scene two=new Scene();
  DialogsEmptyCell firstCell=new DialogsEmptyCell(),otherCell=new DialogsEmptyCell();
  two.a.bindEmptyCell(firstCell);two.b.bindEmptyCell(otherCell);
  expectLocked(two,"independent page A lock");
  req(!two.other.llm().canScrollVertically(),"independent page B lock");
  two.a.setDialogsType(0);expectLocked(two,"same type refresh preserves eligible lock");
  two.a.nextCount=3;two.a.updateList(null);expectUnlocked(two,"page A nonempty");
  req(!two.other.llm().canScrollVertically(),"page A release cannot unlock page B");
  two.b.onViewDetachedFromWindow(new RecyclerView.ViewHolder(otherCell));
  req(two.other.llm().canScrollVertically(),"page B own detach releases");
  for(int type:new int[]{7,8}){
   Scene s=new Scene();s.a.bindEmptyCell(new DialogsEmptyCell());expectLocked(s,"type change from welcome");
   s.a.setDialogsType(type);expectUnlocked(s,"changed folder releases lock");
   s.a.bindEmptyCell(new DialogsEmptyCell());expectUnlocked(s,"folder type not eligible");
  }
  for(int route=0;route<4;route++){
   Scene s=new Scene();DialogsEmptyCell c=new DialogsEmptyCell();s.a.bindEmptyCell(c);expectLocked(s,"lifecycle start");
   switch(route){
    case 0:s.a.onViewDetachedFromWindow(new RecyclerView.ViewHolder(c));break;
    case 1:s.a.onViewRecycled(new RecyclerView.ViewHolder(c));break;
    case 2:s.a.onDetachedFromRecyclerView(s.list);break;
    case 3:s.a.setRecyclerListView(s.other);break;
   }
   expectUnlocked(s,"detach/recycle/replacement released own list "+route);
   req(s.other.llm().canScrollVertically(),"lifecycle did not alter other owner");
  }
  Scene ext=new Scene();ext.list.llm().setScrollDisabled(true);
  ext.a.bindEmptyCell(new DialogsEmptyCell());ext.a.setDialogsType(7);
  req(!ext.list.llm().canScrollVertically(),"caller must not own unrelated disabled scroll");
  Scene support=new Scene();DialogsAdapter fake=new DialogsAdapter(support.parent,null);fake.isTransitionSupport=true;
  fake.bindEmptyCell(new DialogsEmptyCell());req(support.list.llm().canScrollVertically()&&support.other.llm().canScrollVertically(),"support adapter cannot disable live pages");
  Scene horizontal=new Scene();horizontal.list.llm().mOrientation=LinearLayoutManager.HORIZONTAL;
  horizontal.a.bindEmptyCell(new DialogsEmptyCell());horizontal.a.setDialogsType(7);
  req(horizontal.list.llm().canScrollHorizontally(),"horizontal layout not owned");
  Scene supportWithList=new Scene();supportWithList.a.isTransitionSupport=true;supportWithList.a.bindEmptyCell(new DialogsEmptyCell());
  expectUnlocked(supportWithList,"even bound transition adapter cannot lock live scroll manager");
  Scene normal=new Scene();DialogsEmptyCell c=new DialogsEmptyCell();
  normal.a.bindEmptyCell(c);expectLocked(normal,"initial no contacts locks as before");
  req(normal.parent.alpha==0f,"native initial contacts fade retained");
  normal.a.onlineContacts=new ArrayList<>();normal.a.nextType=DialogsEmptyCell.TYPE_WELCOME_WITH_CONTACTS;
  normal.a.bindEmptyCell(c);
  req(c.isUtyanAnimationTriggered()&&c.utyanAnimator!=null,"native collapse starts on contact load");
  c.utyanAnimator.step(.6f);req(normal.parent.alpha==.6f,"native contact fade unchanged");
  c.utyanAnimator.end();expectUnlocked(normal,"matching collapse end releases");
  for(boolean zero:new boolean[]{false,true}){
   ValueAnimator.zero=zero;
   Scene s=new Scene();DialogsEmptyCell a=new DialogsEmptyCell();
   s.a.forceUpdatingContacts=true;s.a.bindEmptyCell(a);
   if(zero)expectUnlocked(s,"zero-duration animator immediately releases");
   else {expectLocked(s,"animated lock");a.utyanAnimator.cancel();expectUnlocked(s,"cancel releases lock");}
  }
  ValueAnimator.zero=true;
  Scene reduce=new Scene();DialogsEmptyCell reducedCell=new DialogsEmptyCell();
  reduce.a.bindEmptyCell(reducedCell);expectLocked(reduce,"initial welcome waiting");
  reduce.a.nextType=DialogsEmptyCell.TYPE_WELCOME_WITH_CONTACTS;reduce.a.onlineContacts=new ArrayList<>();
  reduce.a.bindEmptyCell(reducedCell);expectUnlocked(reduce,"setType duration-zero completion releases existing owner");
  ValueAnimator.zero=false;
  Scene stale=new Scene();stale.a.forceUpdatingContacts=true;
  DialogsEmptyCell old=new DialogsEmptyCell(),fresh=new DialogsEmptyCell();
  stale.a.bindEmptyCell(old);ValueAnimator oldAnim=old.utyanAnimator;
  stale.a.bindEmptyCell(fresh);ValueAnimator freshAnim=fresh.utyanAnimator;expectLocked(stale,"new owner has lock");
  oldAnim.end();expectLocked(stale,"stale old cell end cannot unlock fresh owner");
  stale.a.onViewRecycled(new RecyclerView.ViewHolder(old));expectLocked(stale,"recycling old holder cannot unlock fresh owner");
  freshAnim.end();expectUnlocked(stale,"fresh matching end releases");
  // A reused same cell can still receive the previous animation generation.
  Scene reuse=new Scene();reuse.a.forceUpdatingContacts=true;DialogsEmptyCell same=new DialogsEmptyCell();
  reuse.a.bindEmptyCell(same);
  same.startUtyanExpandAnimation();ValueAnimator oldExpand=same.utyanAnimator;
  reuse.a.onViewRecycled(new RecyclerView.ViewHolder(same));
  reuse.a.forceUpdatingContacts=false;reuse.a.bindEmptyCell(same);
  expectLocked(reuse,"reused cell has fresh token while waiting for contacts");
  oldExpand.end();expectLocked(reuse,"old same-cell animator token cannot release newer lock");
  same.startUtyanCollapseAnimation(true);same.utyanAnimator.end();expectUnlocked(reuse,"new same-cell token completion releases");
  Scene replace=new Scene();DialogsEmptyCell a=new DialogsEmptyCell();replace.a.forceUpdatingContacts=true;
  replace.a.bindEmptyCell(a);ValueAnimator delayed=a.utyanAnimator;
  replace.a.onDetachedFromRecyclerView(replace.list);
  DialogsAdapter next=new DialogsAdapter(replace.parent,replace.list);next.bindEmptyCell(new DialogsEmptyCell());
  expectLocked(replace,"new adapter owns same list lock");delayed.end();expectLocked(replace,"old adapter delayed callback cannot unlock new adapter");
  next.setDialogsType(7);expectUnlocked(replace,"new adapter releases its own lock");
  Scene swap=new Scene();DialogsEmptyCell swapCell=new DialogsEmptyCell();swap.a.forceUpdatingContacts=true;
  swap.a.bindEmptyCell(swapCell);ValueAnimator swapOld=swapCell.utyanAnimator;
  LinearLayoutManager original=swap.list.llm();swap.a.onViewDetachedFromWindow(new RecyclerView.ViewHolder(swapCell));
  req(original.canScrollVertically(),"layout-manager swap recycles/detaches before replacing");
  swap.list.layout=new LinearLayoutManager();swap.a.bindEmptyCell(new DialogsEmptyCell());
  expectLocked(swap,"new layout manager owned");
  swapOld.end();expectLocked(swap,"stale old layout animation cannot alter new manager");
  swap.a.onDetachedFromRecyclerView(swap.list);expectUnlocked(swap,"new manager owner detaches cleanly");
  System.out.println("PASS "+checks+" actual adapter/LLM lifecycle and animation ownership assertions; synthetic UI");
 }
}
'''
source=source.replace('  LLM\n',llm_methods+'\n').replace('  GLOBAL\n',activity_method+'\n').replace('  FIELDS\n',fields+'\n').replace('  METHODS\n',methods+'\n').replace('  BIND\n',bind+'\n').replace('  CELL\n',cell_methods+'\n')
with tempfile.TemporaryDirectory() as tmp:
 p=Path(tmp)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(p)],check=True)
 subprocess.run(['java','-cp',tmp,'Check',mode],check=True)
if is_new:
 assert 'reconcileEmptyScrollLock();' in method(adapter,'public void notifyDataSetChanged()')
 assert 'reconcileEmptyScrollLock();' in method(adapter,'public void updateList(')
 assert 'parentFragment.setScrollDisabled(' not in adapter
 assert 'if (animation != utyanAnimator) return;' in method(cell,'public void startUtyanCollapseAnimation(')
 assert 'final Runnable endListener = onUtyanAnimationEndListener;' in method(cell,'public void startUtyanExpandAnimation()')
 print('PASS actual native update/notify/animation source wiring, no global lock acquisition')
