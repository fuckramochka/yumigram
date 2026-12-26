#!/usr/bin/env python3
"""Source-extracted favorite confirmation and opt-in native accessibility route.
Synthetic rows, account IDs and dialog callbacks only; no private data or disk/media access.
Optionally compile the actual shared delegate against the staged Android API jar.
"""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
page=(ui/'YumiMusicFavoritesActivity.java').read_text()
recycler=(ui/'Components/RecyclerListView.java').read_text()
universal=(ui/'Components/UniversalRecyclerView.java').read_text()
def block(src,signature):
    start=src.index(signature);end=src.index('{',start)+1;level=1
    while level:
        level+=(src[end]=='{')-(src[end]=='}');end+=1
    return src[start:end]
remove=block(page,'protected boolean onLongClick(')
owner=block(page,'private boolean removalOriginCurrent(')
assert remove.index('dialog != getVisibleDialog()') < remove.index('dialog.dismiss();') < remove.index('YumiMusicLibrary.remove(')
assert remove.index('.setPositiveButton(') < remove.index('YumiMusicLibrary.remove(')
assert page.count('YumiMusicLibrary.remove(')==1
assert 'removalOriginCurrent(page, context, account, removalOwner)' in remove
assert 'return getActionLabel(view, position) != null && accessibilityList.longClickItem(view, position);' in page
assert 'if (item == null || !canDispatchYumiorRow(view, position, item)) return false;\n                return onLongClick.run(item, view, position, x, y);' in universal
assert 'adapter.getYumiorBoundAction(view) == pressed' in block(universal,'protected java.util.function.BooleanSupplier captureItemActionGuard(')
delegate=block(recycler,'private AccessibilityDelegate accessibilityDelegate =')
label=block(recycler,'private CharSequence itemAccessibilityLongClickLabel(')
listener=block(recycler,'public interface OnItemAccessibilityLongClickListener')
setter=block(recycler,'public void setOnItemAccessibilityLongClickListener(')
nativeclick=block(recycler,'public boolean longClickItem(')
predicate=block(recycler,'private static boolean isItemActionCurrent(')
registration=block(page,'new RecyclerListView.OnItemAccessibilityLongClickListener()')+' );'
methods='\n'.join(block(page,sig) for sig in ['private long documentId(','private MessageObject currentFavorite(','private boolean ownerCurrent(','private boolean removalOriginCurrent(','protected boolean onLongClick('])
methods=methods.replace('@Override protected boolean onLongClick','protected boolean onLongClick')
fixture=r'''
import java.util.*;
import java.util.function.*;
class Context {}
class Bundle {}
class AccessibilityNodeInfo {
 static final int ACTION_CLICK=16,ACTION_LONG_CLICK=32;
 final Map<Integer,CharSequence> actions=new HashMap<>(); boolean longClickable;
 static class AccessibilityAction {
  static final AccessibilityAction ACTION_CLICK=new AccessibilityAction(16,null), ACTION_LONG_CLICK=new AccessibilityAction(32,null);
  int id;CharSequence label;
  AccessibilityAction(int i,CharSequence l){id=i;label=l;}
 }
 void addAction(int id){actions.put(id,null);}
 void addAction(AccessibilityAction a){actions.put(a.id,a.label);}
 void removeAction(AccessibilityAction a){actions.remove(a.id);}
 void setLongClickable(boolean enabled){longClickable=enabled;}
}
class View {
 boolean attached=true,enabled=true;int token=1;
 boolean isAttachedToWindow(){return attached;}boolean isEnabled(){return enabled;}
}
class AccessibilityDelegate {
 int defaults;
 public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){}
 public boolean performAccessibilityAction(View v,int a,Bundle b){defaults++;return false;}
}
class RecyclerListView {
 interface OnItemAccessibilityClickListener {boolean onItemAccessibilityClick(View v);}
 interface OnItemLongClickListener {boolean onItemClick(View v,int p);}
 interface OnItemLongClickListenerExtended {boolean onItemClick(View v,int p,float x,float y);}
 OnItemAccessibilityClickListener onItemAccessibilityClickListener;
 OnItemAccessibilityLongClickListener onItemAccessibilityLongClickListener;
 OnItemLongClickListener onItemLongClickListener;
 OnItemLongClickListenerExtended onItemLongClickListenerExtended;
 boolean identityBound=true;int position=0;
 int getChildAdapterPosition(View v){return position;}
 java.util.function.BooleanSupplier captureItemActionGuard(View v,int p) {
  if(!identityBound)return null;
  int captured=v.token;return ()->v.attached&&v.enabled&&captured==v.token&&position==p&&p>=0;
 }
 LISTENER
 SETTER
 LABEL
 PREDICATE
 DELEGATE;
 AccessibilityDelegate testDelegate(){return accessibilityDelegate;}
 NATIVE_CLICK
}
class UniversalRecyclerView extends RecyclerListView {
 Adapter adapter=new Adapter();
}
class Adapter {UItem item;UItem getItem(int position){return position==0?item:null;}}
class MessageObject {
 final int currentAccount;Doc doc;String title;
 MessageObject(int a,long d,String t){currentAccount=a;doc=new Doc(d);title=t;}
 Doc getDocument(){return doc;}String getMusicTitle(){return title;}
}
class Doc {long id;Doc(long id){this.id=id;}}
class UItem {int id=1;boolean enabled=true;Object object;UItem(Object o){object=o;}}
class UserConfig {
 static int MAX_ACCOUNT_COUNT=16,selectedAccount=1;static long currentOwner=42;
 static UserConfig getInstance(int a){return new UserConfig();}
 long getClientUserId(){return currentOwner;}
}
class R {static class string {static final int YumiMusicFavoritesRemove=1,AudioUnknownTitle=2,Cancel=3,Remove=4;}}
class YumiLocale{static String getString(int i){return i==R.string.Remove?"Remove":i==R.string.AudioUnknownTitle?"Unknown title":"Confirm";}}
class YumiorPageDecoration {static Object providerFor(Object list,Object p){return p;}}
class YumiMusicLibrary{
 static int removes,account;static long owner,document;
 static void remove(int a,long o,long d){removes++;account=a;owner=o;document=d;}
}
class AlertDialog {
 interface Action {void run(AlertDialog dialog,int which);}
 final Context context;Action yes;String message;boolean showing,dismissed;
 Runnable onDismiss;
 AlertDialog(Context context){this.context=context;}
 boolean isShowing(){return showing;}boolean isDismissed(){return dismissed;}
 void dismiss(){if(dismissed)return;dismissed=true;showing=false;if(onDismiss!=null)onDismiss.run();}
 void confirm(){yes.run(this,-1);dismiss();}
 static class Builder {
  final AlertDialog d;Builder(Context c,Object provider){d=new AlertDialog(c);}
  Builder setTitle(String t){return this;}Builder setMessage(String m){d.message=m;return this;}
  Builder setNegativeButton(String label,Action action){return this;}
  Builder setPositiveButton(String label,Action action){d.yes=action;return this;}
  AlertDialog create(){return d;}
 }
}
public class Test {
 static final int TRACK=1;
 int currentAccount=1,reloads;
 long owner=42;
 boolean isFinished,paused,finishing,reorderMode;
 String query="";
 View fragmentView=new View();
 Context context=new Context();
 AlertDialog visible;
 UniversalRecyclerView listView=new UniversalRecyclerView();
 ArrayList<MessageObject> tracks=new ArrayList<>();
 Context getParentActivity(){return context;}boolean isFinishing(){return finishing;}boolean isPaused(){return paused;}
 Object getResourceProvider(){return null;}AlertDialog getVisibleDialog(){return visible;}
 void reload(){reloads++;}
 void showDialog(AlertDialog d){
  if(visible!=null)throw new AssertionError("unexpected nested modal");
  visible=d;d.showing=true;d.onDismiss=()->{if(visible==d)visible=null;};
 }
 METHODS
 Test(){
  tracks.add(new MessageObject(1,10,"Title"));
  listView.adapter.item=new UItem(tracks.get(0));
  listView.onItemLongClickListenerExtended=(view,p,x,y)->onLongClick(listView.adapter.getItem(p),view,p,x,y);
  install();
 }
 void install(){
  final View searchHost=fragmentView;
  final UniversalRecyclerView accessibilityList=listView;
  accessibilityList.setOnItemAccessibilityLongClickListener(REGISTRATION
 }
 void longPress(){onLongClick(listView.adapter.item,new View(),0,0,0);}
 int removeCount(){return YumiMusicLibrary.removes;}
 static int checks;
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void reset(){UserConfig.selectedAccount=1;UserConfig.currentOwner=42;}
 public static void main(String[] args){
  Test t=new Test();int count=t.removeCount();t.longPress();AlertDialog d=t.visible;
  check(d!=null&&d.isShowing()&&t.removeCount()==count,"explicit confirmation before mutation");
  t.longPress();check(t.visible==d,"duplicate long press cannot replace dialog");
  d.confirm();check(t.removeCount()==count+1&&YumiMusicLibrary.account==1&&YumiMusicLibrary.owner==42&&YumiMusicLibrary.document==10,"exact original key confirmed");
  d.confirm();check(t.removeCount()==count+1,"old callback replay cannot remove twice");
  Test fresh=new Test();fresh.longPress();d=fresh.visible;count=fresh.removeCount();
  fresh.tracks.set(0,new MessageObject(1,10,"New wrapper"));d.confirm();
  check(fresh.removeCount()==count+1,"same key in refreshed library remains valid");
  for(int scenario=0;scenario<13;scenario++){
   reset();Test x=new Test();x.longPress();d=x.visible;count=x.removeCount();
   switch(scenario){
    case 0:x.fragmentView=new View();break;
    case 1:x.fragmentView.attached=false;break;
    case 2:x.context=new Context();break;
    case 3:x.paused=true;break;
    case 4:x.isFinished=true;break;
    case 5:x.finishing=true;break;
    case 6:UserConfig.selectedAccount=2;x.currentAccount=2;break;
    case 7:UserConfig.currentOwner=8;break;
    case 8:d.dismiss();break;
    case 9:x.visible=new AlertDialog(x.context);break;
    case 10:d.showing=false;break;
    case 11:x.tracks.clear();break;
    case 12:d.onDismiss=()->{x.visible=null;x.paused=true;};break;
   }
   d.confirm();check(x.removeCount()==count,"stale confirmation "+scenario);
  }
  reset();Test cancel=new Test();cancel.longPress();count=cancel.removeCount();cancel.visible.dismiss();
  check(cancel.removeCount()==count,"dismiss without explicit confirm never removes");
  Test untitled=new Test();untitled.tracks.get(0).title=null;untitled.longPress();
  check("Unknown title".equals(untitled.visible.message),"same fallback title as visible row");

  Test a=new Test();View row=new View();count=a.removeCount();
  AccessibilityNodeInfo node=new AccessibilityNodeInfo();
  a.listView.testDelegate().onInitializeAccessibilityNodeInfo(row,node);
  check(node.longClickable&&"Remove".equals(node.actions.get(32)),"native labeled action exposed");
  check(a.listView.testDelegate().performAccessibilityAction(row,32,null)&&a.visible!=null,"routes to original confirmation");
  check(a.removeCount()==count,"accessibility action alone cannot remove");
  a.visible.confirm();check(a.removeCount()==count+1,"native confirmation exact key");
  for(int scenario=0;scenario<9;scenario++){
   reset();Test x=new Test();View target=new View();UniversalRecyclerView original=x.listView;
   switch(scenario){
    case 0:target.enabled=false;break;
    case 1:target.attached=false;break;
    case 2:original.identityBound=false;break;
    case 3:original.position=-1;break;
    case 4:x.listView=new UniversalRecyclerView();break;
    case 5:x.fragmentView=new View();break;
    case 6:x.reorderMode=true;break;
    case 7:original.adapter.item.id=2;break;
    case 8:original.adapter.item.enabled=false;break;
   }
   node=new AccessibilityNodeInfo();
   original.testDelegate().onInitializeAccessibilityNodeInfo(target,node);
   check(!node.longClickable&&!node.actions.containsKey(32),"invalid row advertises nothing "+scenario);
   check(!original.testDelegate().performAccessibilityAction(target,32,null)&&x.visible==null,"invalid row action rejected "+scenario);
  }
  Test race=new Test();View target=new View();
  race.listView.setOnItemAccessibilityLongClickListener(new RecyclerListView.OnItemAccessibilityLongClickListener(){
    public CharSequence getActionLabel(View v,int p){v.token++;return "Remove";}
    public boolean onItemAccessibilityLongClick(View v,int p){throw new AssertionError("generation changed while resolving action");}
  });
  check(!race.listView.testDelegate().performAccessibilityAction(target,32,null),"generation changed before dispatch rejected");
  RecyclerListView stock=new RecyclerListView();node=new AccessibilityNodeInfo();
  stock.testDelegate().onInitializeAccessibilityNodeInfo(new View(),node);
  check(!node.longClickable&&!node.actions.containsKey(32),"stock action unchanged without opt-in");
  check(!stock.testDelegate().performAccessibilityAction(new View(),32,null)&&stock.testDelegate().defaults==1,"stock native fallback unchanged");
  System.out.println(checks+" native delegate, stale removal, exact confirmation and stock fallback assertions passed (synthetic)");
 }
}
'''
# Match production native APIs while simulating Android event ordering.
fixture=fixture.replace(' LISTENER', '\n'+listener).replace(' SETTER','\n'+setter).replace(' LABEL','\n'+label).replace(' PREDICATE','\n'+predicate).replace(' DELEGATE','\n'+delegate.replace('android.os.Bundle','Bundle')).replace(' NATIVE_CLICK','\n'+nativeclick).replace(' METHODS','\n'+methods).replace('REGISTRATION',registration)
jdk=Path(os.environ.get('JAVA_HOME',str(root.parent/'T8-QA/jdk')))
javac=str(jdk/'bin/javac') if (jdk/'bin/javac').exists() else 'javac'
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else 'java'
with tempfile.TemporaryDirectory(prefix='yumior-removal-a11y-') as td:
    p=Path(td)
    (p/'android/text').mkdir(parents=True)
    (p/'android/text/TextUtils.java').write_text('package android.text;public class TextUtils{public static boolean isEmpty(CharSequence s){return s==null||s.length()==0;}}')
    (p/'Test.java').write_text(fixture)
    subprocess.run([javac,'-d',td,*map(str,p.rglob('*.java'))],check=True)
    subprocess.run([java,'-cp',td,'Test'],check=True)

# Compile production shared delegate and optional listener using actual Android View,
# AccessibilityNodeInfo, Bundle APIs (Telegram list methods are narrow stubs).
api=root.parent/'T8-QA/android/android.jar'
if api.exists():
    with tempfile.TemporaryDirectory(prefix='yumior-removal-api36-') as td:
        p=Path(td)
        f=p/'ApiCheck.java'
        f.write_text('''import android.view.View;
import android.view.View.AccessibilityDelegate;
import android.view.accessibility.AccessibilityNodeInfo;
class ApiCheck {
 int getChildAdapterPosition(View v){return 0;}
 java.util.function.BooleanSupplier captureItemActionGuard(View v,int p){return null;}
 interface OnItemAccessibilityClickListener{boolean onItemAccessibilityClick(View v);}
 OnItemAccessibilityClickListener onItemAccessibilityClickListener;
 OnItemAccessibilityLongClickListener onItemAccessibilityLongClickListener;
 '''+listener+'\n'+setter+'\n'+label+'\n'+predicate+'\n'+delegate+';\n}')
        subprocess.run([javac,'-cp',str(api),'-d',td,str(f)],check=True)
        print('Android API36 native accessibility delegate signature compile passed')
