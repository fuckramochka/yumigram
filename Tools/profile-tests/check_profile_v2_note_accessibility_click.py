#!/usr/bin/env python3
"""Verify exact guarded V2 note host accessibility routing (host fixture).

This is not a signed-in device test. The source methods delegate to the existing
gesture click listener; no actual private note or menu operation is performed.
"""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import subprocess,tempfile
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
p=normalize_tl_fixture_names((ui/"ProfileActivity.java").read_text())
r=normalize_tl_fixture_names((ui/"Components/RecyclerListView.java").read_text())
def method(source,sig):
    start=source.index(sig);end=source.index("{",start)+1;depth=1
    while depth:
        depth+=(source[end]=="{")-(source[end]=="}");end+=1
    return source[start:end]
guard=method(p,"private boolean isProfileRowClickValid(")
route=method(p,"private boolean performProfileV2NoteAccessibilityClick(")
delegate=method(r,"public boolean performAccessibilityAction(View host, int action, android.os.Bundle arguments)").replace("android.os.Bundle","Bundle")
click=method(r,"public void clickItem(View item, int position)")
# ProfileActivity uses the stock list, not a Yumior UniversalRecyclerView.
# Exercise the exact default guard and predicate rather than mocking a result.
default_guard=method(r,"protected java.util.function.BooleanSupplier captureItemActionGuard(")
is_current=method(r,"private static boolean isItemActionCurrent(")
long_click_label=method(r,"private CharSequence itemAccessibilityLongClickLabel(")
long_click_listener=method(r,"public interface OnItemAccessibilityLongClickListener")
assert "if (profileClickV2) {\n            profileClickList.setOnItemAccessibilityClickListener" in p
assert "profileClickDialog, view));" in p
assert "if (getParentActivity() == null || !isProfileRowClickValid(profileClickV2," in p
assert "else if (position == noteRow) {\n                editNotes(view, position);" in p
assert "protected void" not in route and "source.clickItem(view, position);" in route
assert "editNotes(" not in route and "getConnectionsManager" not in route
assert "child.setAccessibilityDelegate(accessibilityDelegate);" in r
harness=r"""
class Bundle {}
class AccessibilityNodeInfo {static final int ACTION_CLICK=16,ACTION_LONG_CLICK=32;}
class AccessibilityEvent {static final int TYPE_VIEW_CLICKED=1;}
class Rect{int bottom;boolean empty;boolean isEmpty(){return empty;}}
class View {
 static final int VISIBLE=0;
 Object parent;
 boolean shown=true,enabled=true,windowFocus=true,visible=true,empty=false;float alpha=1f;
 int windowVisibility=0,bottom=500,events;
 Object getParent(){return parent;}boolean isShown(){return shown;}boolean isEnabled(){return enabled;}
 boolean hasWindowFocus(){return windowFocus;}int getWindowVisibility(){return windowVisibility;}
 float getAlpha(){return alpha;}
 boolean getGlobalVisibleRect(Rect r){r.bottom=bottom;r.empty=empty;return visible;}
 void sendAccessibilityEvent(int type){if(type!=1)throw new AssertionError("event");events++;}
 static class AccessibilityDelegate{
   int defaults;
   public boolean performAccessibilityAction(View host,int action,Bundle args){defaults++;return false;}
 }
}
class TextDetailCell extends View{}
class UserConfig{static int selectedAccount=0;long owner=5;long getClientUserId(){return owner;}}
class TLRPC {static class UserFull {Object note=new Object();}}
class MessagesController{TLRPC.UserFull info=new TLRPC.UserFull();TLRPC.UserFull getUserFull(long id){return info;}}
class RecyclerView{
 static class ViewHolder{
  View itemView;int position=4,type=30;
  int getAdapterPosition(){return position;}int getItemViewType(){return type;}
 }
}
class ListAdapter {
 static final int VIEW_TYPE_TEXT_DETAIL_MULTILINE_2=30;
 boolean enabled=true;int type=30;
 boolean isEnabled(RecyclerView.ViewHolder h){return enabled;}int getItemViewType(int position){return type;}
}
class RecyclerListView extends View{
 ListAdapter adapter;boolean attached=true,pendingUpdates,computingLayout;int position=4;
 RecyclerView.ViewHolder holder=new RecyclerView.ViewHolder();
 Object getAdapter(){return adapter;}boolean isAttachedToWindow(){return attached;}
 boolean hasPendingAdapterUpdates(){return pendingUpdates;}boolean isComputingLayout(){return computingLayout;}
 int getChildAdapterPosition(View v){return position;}
 RecyclerView.ViewHolder getChildViewHolder(View v){return holder;}
 interface OnItemClickListener {void onItemClick(View view,int pos);}
 interface OnItemClickListenerExtended {void onItemClick(View view,int pos,float x,float y);}
 interface OnItemAccessibilityClickListener {boolean onItemAccessibilityClick(View view);}
 OnItemClickListener onItemClickListener;OnItemClickListenerExtended onItemClickListenerExtended;
 OnItemAccessibilityClickListener onItemAccessibilityClickListener;
""" + long_click_listener + "\nOnItemAccessibilityLongClickListener onItemAccessibilityLongClickListener;\n" + default_guard + "\n" + is_current + "\n" + long_click_label + r"""
 boolean stockGuardIsNull(View row){return captureItemActionGuard(row, getChildAdapterPosition(row))==null
      && isItemActionCurrent(captureItemActionGuard(row,getChildAdapterPosition(row)));}
 View.AccessibilityDelegate accessibilityDelegate = new View.AccessibilityDelegate(){
""" + delegate + r"""
 };
""" + click + r"""
}
class NoteClickCheck extends View {
 boolean v2=true,myProfile,fullyVisible=true,paused=false;
 Object activity=new Object();int currentAccount=0,noteRow=4,rowCount=8,opened;
 long userId=9,dialog=9;
 ListAdapter listAdapter=new ListAdapter();RecyclerListView listView=new RecyclerListView();
 TextDetailCell row=new TextDetailCell();
 View actionBar=new View(),simpleActionBar=new View();
 UserConfig config=new UserConfig();MessagesController mc=new MessagesController();TLRPC.UserFull userInfo=mc.info;
 boolean isProfileV2User(){return v2;}boolean isPaused(){return paused;}Object getParentActivity(){return activity;}
 long getDialogId(){return dialog;}UserConfig getUserConfig(){return config;}MessagesController getMessagesController(){return mc;}
""" + guard + "\n" + route + r"""
 NoteClickCheck(){
   row.parent=listView;listView.holder.itemView=row;listView.adapter=listAdapter;
   actionBar.bottom=simpleActionBar.bottom=80;
   final RecyclerListView captured=listView;final ListAdapter adapter=listAdapter;
   listView.onItemAccessibilityClickListener=view->performProfileV2NoteAccessibilityClick(true,captured,adapter,0,5,9,view);
   listView.onItemClickListenerExtended=(view,pos,x,y)->{
     if(isProfileRowClickValid(true,captured,adapter,0,5,9,view,pos)&&pos==noteRow){
       if(x!=0||y!=0)throw new AssertionError("native host click coords");
       opened++;
     }
   };
 }
 boolean click(View v){return listView.accessibilityDelegate.performAccessibilityAction(v,AccessibilityNodeInfo.ACTION_CLICK,null);}
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 void reject(String name){check(!click(row)&&opened==1,name);}
 public static void main(String[] args){
   NoteClickCheck c=new NoteClickCheck();
   check(c.listView.stockGuardIsNull(c.row),"stock list has no scoped guard");
   check(c.click(c.row)&&c.opened==1&&c.row.events==1,"valid note host opens existing menu once");
   View more=new View();more.parent=c.row;
   check(!c.click(more)&&c.opened==1,"child More/QR cannot invoke host route");
   c.listView.position=3;c.reject("different row");c.listView.position=4;
   c.noteRow=-1;c.reject("removed note");c.noteRow=4;
   c.currentAccount=1;c.reject("stale account");c.currentAccount=0;
   UserConfig.selectedAccount=1;c.reject("other selected account");UserConfig.selectedAccount=0;
   c.config.owner=6;c.reject("stale owner");c.config.owner=5;
   c.dialog=10;c.reject("stale peer");c.dialog=9;
   c.listView.adapter=new ListAdapter();c.reject("stale adapter");c.listView.adapter=c.listAdapter;
   c.listView.attached=false;c.reject("detached list");c.listView.attached=true;
   c.listView.pendingUpdates=true;c.reject("adapter update not reflected in holder");c.listView.pendingUpdates=false;
   c.listView.computingLayout=true;c.reject("layout in progress");c.listView.computingLayout=false;
   c.row.shown=false;c.reject("hidden row");c.row.shown=true;
   c.row.enabled=false;c.reject("disabled row");c.row.enabled=true;
   c.row.windowFocus=false;c.reject("background window");c.row.windowFocus=true;
   c.row.windowVisibility=8;c.reject("hidden window");c.row.windowVisibility=0;
   c.row.alpha=0;c.reject("transparent row");c.row.alpha=1;
   c.listView.alpha=0;c.reject("transparent list");c.listView.alpha=1;
   c.row.visible=false;c.reject("clipped");c.row.visible=true;
   c.row.empty=true;c.reject("empty visible rect");c.row.empty=false;
   c.row.bottom=60;c.reject("under actionbar");c.row.bottom=500;
   c.simpleActionBar.bottom=550;c.reject("under simple actionbar");c.simpleActionBar.bottom=80;
   c.listView.holder.position=5;c.reject("holder shifted");c.listView.holder.position=4;
   c.listView.holder.itemView=new View();c.reject("different item");c.listView.holder.itemView=c.row;
   c.listView.holder.type=29;c.reject("different holder type");c.listView.holder.type=30;
   c.listAdapter.type=29;c.reject("different current adapter type");c.listAdapter.type=30;
   c.listAdapter.enabled=false;c.reject("adapter disabled");c.listAdapter.enabled=true;
   Object note=c.mc.info.note;c.mc.info.note=null;c.reject("note missing");c.mc.info.note=note;
   c.userInfo=new TLRPC.UserFull();c.reject("different fragment note identity");c.userInfo=c.mc.info;
   c.paused=true;c.reject("paused");c.paused=false;
   c.fullyVisible=false;c.reject("transition hidden");c.fullyVisible=true;
   c.myProfile=true;c.reject("own profile not note host");c.myProfile=false;
   c.v2=false;c.reject("legacy default");c.v2=true;
   RecyclerListView old=c.listView;c.listView=new RecyclerListView();
   check(!old.accessibilityDelegate.performAccessibilityAction(c.row,16,null)&&c.opened==1,"replaced list rejects captured callback");
   int defaults=c.listView.accessibilityDelegate.defaults;
   check(!c.listView.accessibilityDelegate.performAccessibilityAction(c.row,16,null)
      && c.listView.accessibilityDelegate.defaults==defaults+1,"ordinary list default fallback unchanged");
   check(!old.accessibilityDelegate.performAccessibilityAction(c.row,64,null),"non-click native fallback");
   defaults=old.accessibilityDelegate.defaults;
   check(!old.accessibilityDelegate.performAccessibilityAction(c.row,32,null)
      && old.accessibilityDelegate.defaults==defaults+1,"stock long-click fallback unchanged when no opt-in");
   check(c.row.events==1,"no hidden/stale event or menu action");
   // Editor can mutate the exact cached full-user instance before its old
   // holder is rebound. Identity still matches, but pending layout must fail.
   NoteClickCheck fresh=new NoteClickCheck();
   fresh.mc.info.note=new Object();
   fresh.listView.pendingUpdates=true;
   check(!fresh.click(fresh.row)&&fresh.opened==0,"new note object with old holder during pending diff");
   fresh.listView.pendingUpdates=false;fresh.listView.computingLayout=true;
   check(!fresh.click(fresh.row)&&fresh.opened==0,"active layout still rejects");
   fresh.listView.computingLayout=false;
   check(fresh.click(fresh.row)&&fresh.opened==1&&fresh.row.events==1,"current note host accepted once after layout");
   System.out.println("PASS: actual note host scope, pending/active layout rejection & post-layout route, hidden/child/legacy; no direct menu action");
 }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/"NoteClickCheck.java";f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(f)],check=True)
    subprocess.run(["java","-cp",tmp,"NoteClickCheck"],check=True)
