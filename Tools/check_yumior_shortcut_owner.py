"""Compile and drive actual Yumior dashboard slot action/owner helpers."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
src=(Path(__file__).resolve().parents[1]/"TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java").read_text()
def block(marker):
    start=src.index(marker); i=src.index("{",start); depth=1
    for j in range(i+1,len(src)):
        if src[j]=="{": depth+=1
        if src[j]=="}":
            depth-=1
            if depth==0:return src[start:j+1]
    raise AssertionError(marker)
methods="\n".join(block(m) for m in [
 "private static final class ShortcutDrag", "private boolean isCurrentDashboard(", "private boolean isRenderedActionCurrent(",
 "private boolean slotSnapshotCurrent(", "private boolean isShortcutDragCurrent(", "private void retireSlotDialog(",
 "private boolean consumeSlotDialog(", "private void assignSlot(", "private void editSlot()", "private void choose(",
]).replace("android.app.Dialog","Dialog").replace("android.content.DialogInterface","DialogInterface")
assert "++renderedActions" in block("void refresh()")
assert "retireSlotDialog();" in block("public void onViewDetachedFromWindow(")
pin=block("item.setOnLongClickListener(")
assert "isRenderedActionCurrent(v, actionGeneration) && isFavorite(entry.key)" in pin and pin.count("toggleFavorite(entry.key)")==1
drag=block("tile.setOnDragListener(")
assert drag.count("isShortcutDragCurrent(target, event.getLocalState(), actionGeneration)") >= 3
assert "assignSlot(slot, drag.snapshot[drag.source], drag.snapshot)" in drag and "target.setPressed(false)" in drag
assert "target.setAlpha(" not in drag
fixture='''
import java.util.*;
public class YumiDashboard {
 interface DialogInterface {}
 interface Click {void tap(DialogInterface d,int i);}
 static class Dialog implements DialogInterface {
   boolean showing=true, dismissed, async; Owner owner;
   boolean isShowing(){return showing;}
   void dismiss(){if(!showing||async)return;dismissed=true;showing=false;if(owner.visible==this)owner.visible=null;}
 }
 static class AlertDialog extends Dialog {
   Click action;
   boolean isDismissed(){return dismissed;}
   void select(int i){action.tap(this,i);dismiss();} // actual native ordering
   static class Builder {
     AlertDialog a=new AlertDialog();
     Builder(Object c,Object p){} Builder setTitle(String title){return this;}
     Builder setItems(String[] titles,Click fn){a.action=fn;return this;}
     AlertDialog create(){return a;}
   }
 }
 static class Owner {
   YumiDashboard dashboard; boolean active=true; Dialog visible;
   int overlaps,shown;
   boolean isDashboardPollingCurrent(YumiDashboard d){return d==dashboard&&active;}
   Dialog getVisibleDialog(){return visible;}
   Object tideProvider(){return this;}
   Dialog showDialog(Dialog d){if(visible!=null&&visible.isShowing())overlaps++;visible=d;d.owner=this;shown++;return d;}
 }
 static class View {boolean attached=true; boolean isAttachedToWindow(){return attached;}}
 static class R {static class string {static final int YumiQuickAccess=42;}}
 static String getString(int n){return String.valueOf(n);}
 static class SharedPreferences {
   int[] saved={1,2,3}; int writes;
   Editor edit(){return new Editor();}
   class Editor {int[] staged=saved.clone();Editor putInt(String k,int value){staged[Integer.parseInt(k.substring(8))]=value;return this;}
   void apply(){saved=staged;writes++;}}
 }
 static class YumiSettingsRegistry {
   static int histories; static int[] dashboardSlots(SharedPreferences p){return p.saved.clone();}
   static void recordNamedChange(int n,String before,String after){if(before.equals(after))throw new AssertionError("no-op recorded");histories++;}
 }
 final Owner owner=new Owner(); final int[] slots={1,2,3}; final int[] labels={0,1,2,3,4,5};
 final SharedPreferences prefs=new SharedPreferences();long renderedActions=1;Dialog slotDialog;
 boolean attached=true,shown=true;int refreshes;ArrayDeque<Runnable> pending=new ArrayDeque<>();
 YumiDashboard(){owner.dashboard=this;}
 boolean isAttachedToWindow(){return attached;}boolean isShown(){return shown;}
 Object getContext(){return this;}
 void post(Runnable r){pending.add(r);}void drain(){while(!pending.isEmpty())pending.remove().run();}
 void refresh(){renderedActions++;refreshes++;}
 METHODS
 static int checks;
 static void check(boolean trueValue,String label){checks++;if(!trueValue)throw new AssertionError(label);}
 static boolean order(YumiDashboard d,int... values){return Arrays.equals(d.slots,values)&&Arrays.equals(d.prefs.saved,values);}
 public static void main(String[] args){
   var d=new YumiDashboard();d.editSlot();var first=(AlertDialog)d.slotDialog;first.select(0);
   var second=(AlertDialog)d.slotDialog;check(first.dismissed&&second!=first&&second.showing&&d.owner.overlaps==0,"dismiss first before opening second");
   second.select(1);check(order(d,2,1,3)&&d.prefs.writes==1&&YumiSettingsRegistry.histories==1,"same as native swap");
   second.action.tap(second,2);check(d.prefs.writes==1&&order(d,2,1,3),"repeat callback cannot mutate");
   d.drain();check(d.refreshes==1,"one posted refresh");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;first.select(1);second=(AlertDialog)d.slotDialog;second.select(1);
   check(d.prefs.writes==0&&d.pending.isEmpty(),"select current action is no-op");
   d.editSlot();first=(AlertDialog)d.slotDialog;first.select(-1);check(d.owner.shown==3&&d.prefs.writes==0,"out of bounds first modal");
   d.editSlot();first=(AlertDialog)d.slotDialog;first.select(2);second=(AlertDialog)d.slotDialog;second.select(9);check(d.prefs.writes==0,"out of bounds second modal");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;d.owner.active=false;first.select(2);check(d.owner.shown==1&&d.prefs.writes==0,"pause/account change");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;d.attached=false;first.select(2);check(d.owner.shown==1,"detached dashboard");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;d.owner.dashboard=new YumiDashboard();first.select(2);check(d.owner.shown==1,"replaced dashboard");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;d.refresh();first.select(1);second=(AlertDialog)d.slotDialog;second.select(4);check(order(d,1,5,3),"same dashboard size reflow permitted if order unchanged");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;first.select(1);second=(AlertDialog)d.slotDialog;d.prefs.saved=new int[]{1,3,2};second.select(4);check(d.prefs.writes==0,"changed persisted slots reject stale selection");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;first.async=true;first.select(0);check(d.owner.overlaps==0&&d.owner.shown==1,"async dismiss cannot overlap");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;d.owner.visible=new Dialog();first.select(0);check(d.owner.shown==1,"different native modal not replaced");
   d=new YumiDashboard();d.editSlot();first=(AlertDialog)d.slotDialog;d.retireSlotDialog();check(first.dismissed&&d.slotDialog==null,"detach retires exact modal");
   d=new YumiDashboard();var view=new View();var drag=new ShortcutDrag(d,d.renderedActions,0,d.slots.clone());
   check(d.isShortcutDragCurrent(view,drag,d.renderedActions),"valid rendered drag");
   check(!d.isShortcutDragCurrent(view,Integer.valueOf(0),d.renderedActions),"foreign integer payload");
   check(!d.isShortcutDragCurrent(view,new ShortcutDrag(new YumiDashboard(),d.renderedActions,0,d.slots.clone()),d.renderedActions),"foreign dashboard drag");
   check(!d.isShortcutDragCurrent(view,new ShortcutDrag(d,d.renderedActions,-1,d.slots.clone()),d.renderedActions),"invalid source slot");
   view.attached=false;check(!d.isShortcutDragCurrent(view,drag,d.renderedActions),"detached drag target");view.attached=true;
   d.assignSlot(2,drag.snapshot[drag.source],drag.snapshot);check(order(d,3,2,1)&&d.prefs.writes==1,"drag uses same swap");
   check(!d.isShortcutDragCurrent(view,drag,drag.generation),"old generation retired before deferred refresh");
   d.drain();check(d.refreshes==1,"one rebuild after drag dispatch");
   d=new YumiDashboard();drag=new ShortcutDrag(d,d.renderedActions,0,d.slots.clone());d.refresh();
   check(!d.isShortcutDragCurrent(view,drag,drag.generation),"stale drag across width refresh");
   d=new YumiDashboard();drag=new ShortcutDrag(d,d.renderedActions,0,d.slots.clone());d.prefs.saved=new int[]{3,2,1};
   check(!d.isShortcutDragCurrent(view,drag,drag.generation),"stale drag after external prefs changed");
   System.out.println("PASS: "+checks+" exact dashboard modal, slot and drag ownership assertions");
 }
}
'''.replace("METHODS",methods)
with TemporaryDirectory() as tmp:
 p=Path(tmp)/"YumiDashboard.java";p.write_text(fixture)
 subprocess.run(["javac","-d",tmp,p],check=True)
 subprocess.run(["java","-cp",tmp,"YumiDashboard"],check=True)
