"""Exact real settings dialog ownership and lifecycle, synthetic native dialogs."""
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
root=Path(__file__).resolve().parents[1]
src=(root/"TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java").read_text()
def block(marker):
    start=src.index(marker); i=src.index("{",start); depth=1
    for j in range(i+1,len(src)):
        if src[j]=="{":depth+=1
        if src[j]=="}":
            depth-=1
            if depth==0:return src[start:j+1]
    raise AssertionError(marker)
methods="\n".join(block(m) for m in [
 "private static final class SettingsDialogOwner","private boolean settingsDialogHostCurrent(",
 "private android.app.Dialog showSettingsDialog(","private void retireSettingsDialog(",
 "private boolean finishSettingsDialog(",
]).replace("android.app.Dialog","Dialog").replace("android.app.Activity","Activity").replace("android.content.DialogInterface","DialogInterface").replace("org.telegram.ui.ActionBar.AlertDialog","AlertDialog")
for marker in ("public View createView(","public void onFragmentDestroy()","@Override public void onPause()"):
 assert "retireSettingsDialog();" in block(marker)
assert "settingsDialogOwner.dialog == dialog) settingsDialogOwner = null" in block("@Override protected void onDialogDismiss(")
assert "retireBackupRequest();" not in block("public View createView(")
# Every pre-existing mutation/continuation now originates in the owned wrapper,
# while no-change/notification-only information dialogs remain native.
for marker, count in [("private void confirmResetSection(",1),("protected void onClick(",0),("void openOrbitReset(",2),("void openOrbitAbout(",0),("void openOrbitBackup(",1),("private void showHistory(",1),("private android.app.Dialog showBackupPreview(",1),("protected boolean onLongClick(",2)]:
 assert block(marker).count("showSettingsDialog(new ")==count,marker
# Both the ordinary hub row and orbit route call the same owner-account checked
# modal entry point. Keep all four originally owned onClick dialog paths covered.
click=block("protected void onClick(")
panel=(root/"TMessagesProj/src/main/java/org/telegram/ui/YumiDepthOrbitPanel.java").read_text()
for marker in ("openOrbitReset", "openOrbitBackup"):
 entry=block("void "+marker+"(")
 assert marker+"();" in click and "owner."+marker+"();" in panel, marker
 assert "isSettingsAccountCurrent()" in entry and "finishSettingsDialog(" in entry, marker
reset=block("void openOrbitReset(")
assert reset.count("if (!finishSettingsDialog(")==2
assert reset.count("isSettingsAccountCurrent()")>=3
assert reset.index("finishSettingsDialog(confirm)") < reset.index("YumiSettingsRegistry.resetAll()")
about=block("void openOrbitAbout(")
assert "isSettingsAccountCurrent()" in about and "presentFragment(new YumiAboutActivity())" in about
assert "openOrbitAbout();" in click and "owner.openOrbitAbout();" in panel
fixture='''
public class HubModal {
 static class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 static class Activity {}
 interface DialogInterface {void dismiss();}
 static class Dialog implements DialogInterface {
   boolean showing=true,dismissed,async;int retirements;Runnable onRetire;
   boolean isShowing(){return showing;}
   public void dismiss(){if(dismissed || async)return;retirements++;dismissed=true;showing=false;if(onRetire!=null)onRetire.run();}
 }
 static class AlertDialog extends Dialog {boolean isDismissed(){return dismissed;}}
 SettingsDialogOwner settingsDialogOwner;
 View fragmentView=new View();Activity parent=new Activity();Dialog visible;
 int currentAccount=1;long settingsOwner=42;boolean ownerCurrent=true,isFinished,paused,finishing,sheet,refuse,changeOnShow;Runnable onDismiss;
 boolean isSettingsAccountCurrent(){return ownerCurrent;}boolean isPaused(){return paused;}boolean isFinishing(){return finishing;}
 Activity getParentActivity(){return parent;}Dialog getVisibleDialog(){return visible;}
 Dialog showDialog(Dialog dialog){
   if(refuse)return null;
   if(!sheet)visible=dialog;
   dialog.onRetire=()->{if(settingsDialogOwner!=null&&settingsDialogOwner.dialog==dialog)settingsDialogOwner=null; if(visible==dialog)visible=null;if(onDismiss!=null)onDismiss.run();};
   if(changeOnShow)fragmentView=new View();
   return dialog;
 }
 METHODS
 static int checks; static void check(boolean yes,String label){checks++;if(!yes)throw new AssertionError(label);}
 public static void main(String... ignored){
   // Previous 128 lifecycle/visible-dialog combinations, expanded to 4096:
   // missing/replaced view or Activity, detached host, wrong owner/account,
   // and the old null visibleDialog case are all covered.
   for(int mask=0;mask<4096;mask++){
     var p=new HubModal();var d=new AlertDialog();p.sheet=(mask&64)==0;
     check(p.showSettingsDialog(d)==d,"native accepted owner");
     d.dismissed=(mask&1)!=0;d.showing=(mask&2)==0;
     p.isFinished=(mask&4)!=0;p.paused=(mask&8)!=0;
     if((mask&16)!=0)p.parent=null;
     if((mask&32)!=0)p.visible=new AlertDialog();
     if((mask&128)!=0)p.fragmentView=new View();
     if((mask&256)!=0)p.fragmentView.attached=false;
     if((mask&512)!=0)p.settingsOwner++;
     if((mask&1024)!=0)p.currentAccount++;
     if((mask&2048)!=0)p.ownerCurrent=false;
     boolean expected=(mask&~64)==0;
     check(p.finishSettingsDialog(d)==expected,"guard "+mask);
     check(d.retirements==(expected?1:0),"exact retire "+mask);
     if(p.visible!=null&&p.visible!=d)check(p.visible.retirements==0,"foreign dialog untouched");
     if(expected)check(!p.finishSettingsDialog(d),"duplicate");
   }
   var p=new HubModal();var d=new AlertDialog();
   check(!p.finishSettingsDialog(null)&&!p.finishSettingsDialog(()->{}),"null and foreign rejected");
   check(!p.finishSettingsDialog(d),"untracked but showing rejected");
   p.showSettingsDialog(d);check(p.showSettingsDialog(new AlertDialog())==null,"never nest");
   p.retireSettingsDialog();check(d.dismissed&&!p.finishSettingsDialog(d),"native pause or rebuild retirement");
   p=new HubModal();d=new AlertDialog();p.showSettingsDialog(d);p.parent=new Activity();
   check(!p.finishSettingsDialog(d)&&d.retirements==0,"same owner but replaced host Activity");
   p=new HubModal();d=new AlertDialog();p.showSettingsDialog(d);p.finishing=true;
   check(!p.finishSettingsDialog(d),"finishing fragment");
   p=new HubModal();d=new AlertDialog();p.showSettingsDialog(d);d.async=true;
   check(!p.finishSettingsDialog(d)&&p.settingsDialogOwner==null&&d.showing,"async dismiss refuses continuation");
   p=new HubModal();d=new AlertDialog();p.showSettingsDialog(d);HubModal owner=p;p.onDismiss=()->owner.settingsOwner++;
   check(!p.finishSettingsDialog(d)&&d.dismissed,"dismiss-time owner change rejected");
   p=new HubModal();d=new AlertDialog();p.showSettingsDialog(d);HubModal page=p;p.onDismiss=()->page.fragmentView=new View();
   check(!p.finishSettingsDialog(d)&&d.dismissed,"dismiss-time view rebuild rejected");
   p=new HubModal();d=new AlertDialog();p.showSettingsDialog(d);HubModal host=p;p.onDismiss=()->host.showSettingsDialog(new AlertDialog());
   check(!p.finishSettingsDialog(d)&&p.visible!=null&&p.visible!=d&&p.visible.showing,"newer dialog during dismissal kept");
   p=new HubModal();d=new AlertDialog();p.refuse=true;
   check(p.showSettingsDialog(d)==null&&p.settingsDialogOwner==null,"native refusal cannot authorize");
   p=new HubModal();d=new AlertDialog();p.changeOnShow=true;
   check(p.showSettingsDialog(d)==null&&d.dismissed,"native show reentry stale owner retired");
   p=new HubModal();d=new AlertDialog();p.sheet=true;
   check(p.showSettingsDialog(d)==d&&p.visible==null&&p.finishSettingsDialog(d),"sheet route exact returned identity");
   p=new HubModal();d=new AlertDialog();p.paused=true;
   check(p.showSettingsDialog(d)==null&&p.settingsDialogOwner==null,"paused page cannot open active confirmation");
   System.out.println("PASS: "+checks+" exact settings modal host/account/dialog ownership assertions");
 }
}
'''.replace("METHODS",methods)
with TemporaryDirectory() as t:
 p=Path(t)/"HubModal.java";p.write_text(fixture)
 subprocess.run(["javac","-d",t,p],check=True)
 subprocess.run(["java","-cp",t,"HubModal"],check=True)
