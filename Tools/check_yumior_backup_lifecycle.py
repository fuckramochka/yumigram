"""Drive exact backup owner/result production code with synthetic Android lifecycle."""
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

root=Path(__file__).resolve().parents[1]
src=(root/"TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java").read_text()

def block(marker):
    begin=src.index(marker)
    i=src.index("{", begin)
    depth=1
    for j in range(i+1,len(src)):
        if src[j]=="{": depth+=1
        if src[j]=="}":
            depth-=1
            if depth==0: return src[begin:j+1]
    raise AssertionError(marker)

markers=[
 "private static final class BackupRequest", "private BackupRequest startBackupRequest(",
 "private void retireBackupRequest(", "private void completeBackupRequest(",
 "private void deliverBackupResult(", "private boolean backupAccountIsCurrent(",
 "public void onActivityResultFragment(",
]
production="\n".join(block(m) for m in markers)
# Isolate Android URI/provider and worker scheduling only. Real production
# decisions, byte limits, stream handling and out-of-order result checks stay.
for old,new in {
 "android.app.Dialog":"Dialog", "android.app.Activity.RESULT_OK":"-1",
 "android.content.Intent":"Intent", "android.content.Context":"Context",
 "android.net.Uri":"Uri", "org.telegram.messenger.Utilities.globalQueue":"worker",
 "org.telegram.messenger.AndroidUtilities.runOnUIThread":"ui.add",
 "org.telegram.ui.ActionBar.AlertDialog":"AlertDialog",
}.items(): production=production.replace(old,new)

assert "retireBackupRequest();" in block("public void onFragmentDestroy(")
assert "deliverBackupResult();" in block("@Override public void onResume()")
assert "deliverBackupResult();" in block("@Override public void onBecomeFullyVisible()")
assert "deliverBackupResult();" in block("@Override protected void onDialogDismiss(")
assert "host == fragmentView" in block("@Override protected void onDialogDismiss(")
preview=block("private android.app.Dialog showBackupPreview(")
assert preview.index("previewHost != fragmentView") < preview.index("!previewHost.isAttachedToWindow()") < preview.index("finishSettingsDialog(d)") < preview.index("!backupAccountIsCurrent(operation)",preview.index("finishSettingsDialog(d)")) < preview.index("retireBackupRequest();") < preview.index("YumiSettingsRegistry.applyBackup(backup)")
assert "operation.phase != BackupRequest.DELIVERED" in preview
assert preview.index("operation.previewDialog != d") < preview.index("finishSettingsDialog(d)")
assert "operation.previewDialog = shown" in block("private void deliverBackupResult(")

fixture='''
import java.io.*; import java.util.*;
class BackupBase { public void onActivityResultFragment(int request,int result,BackupLifecycleTest.Intent data) {} }
public class BackupLifecycleTest extends BackupBase {
 static final int REQUEST_EXPORT_BACKUP=5510, REQUEST_IMPORT_BACKUP=5511;
 static final class Uri {byte[] input;boolean closeFails; ByteArrayOutputStream output=new ByteArrayOutputStream(){
  @Override public void close() throws IOException {super.close();if(closeFails)throw new IOException("provider flush failed");}
 };Uri(String s){input=s.getBytes(java.nio.charset.StandardCharsets.UTF_8);}}
 static final class Intent {Uri uri; Intent(Uri u){uri=u;}Uri getData(){return uri;}}
 static final class Context {
  Context getApplicationContext(){return this;} Context getContentResolver(){return this;}
  InputStream openInputStream(Uri u){return new ByteArrayInputStream(u.input);}
  OutputStream openOutputStream(Uri u,String m){if(!"wt".equals(m))throw new AssertionError(m);return u.output;}
 }
 static class Worker {ArrayDeque<Runnable> tasks=new ArrayDeque<>();boolean reject,rejectFalse;boolean postRunnable(Runnable r){if(reject)throw new IllegalStateException();if(rejectFalse)return false;tasks.add(r);return true;}}
 static class Dialog {int label;boolean showing=true;Dialog(int l){label=l;}boolean isShowing(){return showing;}}
 static class AlertDialog { static class Builder {
   int label;Builder(Object a,Object b){} Builder setTitle(int k){label=k;return this;}Builder setMessage(int k){label=k;return this;} Builder setPositiveButton(int k,Object cb){return this;} Dialog create(){return new Dialog(label);}
 }}
 static class R {static class string {static final int YumiBackupExported=1,YumiBackupInvalid=2,OK=3;}}
 static class YumiSettingsRegistry {
   record BackupData(String value) {}
   static BackupData parseBackupData(String text){if(!text.startsWith("{"))throw new IllegalArgumentException();return new BackupData(text);}
 }
 static class View {boolean attached=true; boolean isAttachedToWindow(){return attached;}}
 ArrayDeque<Runnable> ui=new ArrayDeque<>(); Worker worker=new Worker(); BackupRequest backupRequest;
 View fragmentView=new View(); int currentAccount=2; long settingsOwner=123; boolean ownerCurrent=true,isFinished,finishing,paused,blockDialog,activity=true; Dialog visible;
 int shown,previewCount;String previewContent;Context context=new Context();
 boolean isSettingsAccountCurrent(){return ownerCurrent;}
 Object getParentActivity(){return activity?this:null;} Object tideProvider(){return this;}
 Context getContext(){return context;} boolean isFinishing(){return finishing;} boolean isPaused(){return paused;}
 Dialog getVisibleDialog(){return visible;} int getString(int label){return label;}
 Dialog showDialog(Dialog d){if(blockDialog)return null;shown++;return visible=d;}
 Dialog showBackupPreview(BackupRequest request,YumiSettingsRegistry.BackupData backup){
    if(blockDialog)return null; if(!backupAccountIsCurrent(request))throw new AssertionError("stale preview");
    previewCount++;previewContent=backup.value();return showDialog(new Dialog(99));
 }
 PRODUCTION
 void pump(){while(!worker.tasks.isEmpty())worker.tasks.remove().run();while(!ui.isEmpty())ui.remove().run();}
 static int assertions;
 static void check(boolean okay,String text){assertions++;if(!okay)throw new AssertionError(text);}
 static BackupLifecycleTest make(){return new BackupLifecycleTest();}
 public static void main(String[] args){
  var p=make();p.paused=true;var a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);
  check(a!=null&&p.startBackupRequest(REQUEST_EXPORT_BACKUP)==null,"single picker");
  p.onActivityResultFragment(REQUEST_EXPORT_BACKUP,-1,new Intent(new Uri("{wrong}")));
  check(a.phase==BackupRequest.PICKER&&p.worker.tasks.isEmpty(),"wrong code ignored");
  p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{real}")));p.pump();
  check(p.shown==0&&a.phase==BackupRequest.READY,"paused valid import queued");
  p.paused=false;p.deliverBackupResult();p.deliverBackupResult();
  check(p.shown==1&&p.previewCount==1&&"{real}".equals(p.previewContent)&&a.imported==null,"resume shows once and releases payload");
  check(a.previewDialog == p.visible,"exact native preview dialog recorded");
  p.visible.showing=false;p.deliverBackupResult();check(p.shown==1,"not replayed after dismiss");
  p=make();a=p.startBackupRequest(REQUEST_EXPORT_BACKUP);a.exportContent="{out}";Uri dest=new Uri("");
  p.onActivityResultFragment(REQUEST_EXPORT_BACKUP,-1,new Intent(dest));p.paused=true;p.pump();
  check("{out}".equals(dest.output.toString()),"selected URI written once");
  check(a.exportContent==null&&p.shown==0&&a.phase==BackupRequest.READY,"paused export retained honest result");
  p.paused=false;p.deliverBackupResult();check(p.visible.label==1&&p.shown==1,"actual export success shown");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("bad")));p.paused=true;p.pump();
  p.paused=false;p.blockDialog=true;p.deliverBackupResult();check(a.phase==BackupRequest.READY&&p.shown==0,"native refusal retries");
  p.blockDialog=false;p.visible=new Dialog(400);p.deliverBackupResult();check(p.shown==0&&a.phase==BackupRequest.READY,"existing modal preserved");
  p.visible.showing=false;p.deliverBackupResult();check(p.visible.label==2&&p.shown==1,"invalid backup shown once");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{old}")));
  var b=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{new}")));p.pump();
  check(p.shown==1&&p.previewCount==1&&"{new}".equals(p.previewContent)&&b.phase==BackupRequest.DELIVERED,"old worker cannot present under new owner");
  check(!p.backupAccountIsCurrent(a)&&p.backupAccountIsCurrent(b)&&a.previewDialog==null,"old confirmation no longer owns request");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,0,null);
  check(p.backupRequest==null&&p.worker.tasks.isEmpty(),"cancel releases request");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{ok}")));
  p.ownerCurrent=false;p.pump();check(p.shown==0&&p.backupRequest==null,"owner changed during read");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.paused=true;p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{ok}")));p.pump();
  p.settingsOwner++;p.paused=false;p.deliverBackupResult();check(p.shown==0&&p.backupRequest==null&&a.imported==null,"slot reused after result");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{ok}")));
  p.isFinished=true;p.retireBackupRequest();p.pump();check(p.shown==0,"destroyed fragment");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.paused=true;p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{ok}")));p.pump();
  p.fragmentView=new View();p.fragmentView.attached=false;p.paused=false;p.deliverBackupResult();check(p.shown==0,"detached new view");
  p.fragmentView.attached=true;p.deliverBackupResult();check(p.shown==1,"same fragment account may reattach result");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.worker.reject=true;p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{ok}")));
  check(p.visible.label==2&&p.shown==1,"worker rejection has actual error result");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);p.worker.rejectFalse=true;p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{ok}")));
  check(p.visible.label==2&&p.shown==1,"worker false return has actual error result");
  p=make();a=p.startBackupRequest(REQUEST_EXPORT_BACKUP);a.exportContent="{out}";dest=new Uri("");dest.closeFails=true;
  p.onActivityResultFragment(REQUEST_EXPORT_BACKUP,-1,new Intent(dest));p.pump();
  check(p.visible.label==2&&p.shown==1,"provider close failure is not successful export");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);
  p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{"+"x".repeat(65536))));
  p.pump();check(p.visible.label==2&&p.previewCount==0,"size limit remains enforced");
  p=make();a=p.startBackupRequest(REQUEST_IMPORT_BACKUP);
  p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{ok}")));
  p.onActivityResultFragment(REQUEST_IMPORT_BACKUP,-1,new Intent(new Uri("{duplicate}")));p.pump();
  check(p.previewCount==1&&"{ok}".equals(p.previewContent),"duplicate activity result ignored");
  System.out.println("PASS: "+assertions+" backup picker/worker/lifecycle/result assertions");
 }
}
'''.replace("PRODUCTION",production)
with TemporaryDirectory() as temp:
 p=Path(temp)/"BackupLifecycleTest.java"
 p.write_text(fixture)
 subprocess.run(["javac","-d",temp,p],check=True)
 subprocess.run(["java","-cp",temp,"BackupLifecycleTest"],check=True)
