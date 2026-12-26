#!/usr/bin/env python3
"""Run the actual AI modal owner/retirement code against synthetic dialogs."""
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
ai=(ui/"YumiAiSettingsActivity.java").read_text()
key=(ui/"Components/YumiApiKeyBottomSheet.java").read_text()
wheel=(ui/"Components/YumiWheelPickerDialog.java").read_text()
def block(source,needle):
    i=source.index(needle); start=source.index("{",i); depth=1
    for j in range(start+1,len(source)):
        depth+=(source[j]=="{")-(source[j]=="}")
        if not depth:return source[i:j+1]
    raise AssertionError(needle)

assert ai.count("dialog.show();")==1
assert ai.count("new AlertDialog.Builder(")==ai.count("showAiModal(modal, new AlertDialog.Builder(")+ai.count("showAiModal(confirmation, new AlertDialog.Builder(")==3
for n in ("private void showApiKeySheet(","private void showModelWheelPicker(","private void showLocalModelWheelPicker("):
    route=block(ai,n)
    assert route.index("beginAiModal()") < route.index("consumeSheet()") < route.index("showAiModal(modal, sheet)")
    assert "modal::canChoose" in route
assert ai.count("consumeAlert(dialog)")==3
for n in ("@Override public void onPause(","public View createView(","public void onFragmentDestroy("):
    assert "closeAiModal();" in block(ai,n)
save=block(key,"saveBtn.setOnClickListener(")
assert save.index("isDismissed()") < save.index("!saveAllowed.getAsBoolean()") < save.index("YumiConfig.setAiApiKey(key)")
for n in ("confirmButton.setOnClickListener(","apply.setOnClickListener("):
    pick=block(wheel,n)
    assert "!selectionAllowed.getAsBoolean()" in pick and "isDismissed()" in pick
    assert pick.index("setOnDismissListener(") < pick.index("dismiss();")

with tempfile.TemporaryDirectory(prefix="yumior-ai-owner-") as temp:
    folder=Path(temp)
    java=folder/"Test.java"
    extracted="\n".join(block(ai,n) for n in ("private final class AiModal","private AiModal beginAiModal(","private void showAiModal(","private void closeAiModal("))
    java.write_text("""
import java.util.function.Consumer;
class android {static class app {
 static class Activity{}
 static class Dialog {
  boolean showing,dismissing,async,reject; Consumer<Dialog> listener;
  boolean isShowing(){return showing;}
  void show(){if(reject)throw new RuntimeException("fixture");showing=true;}
  void setOnDismissListener(Consumer<Dialog> l){listener=l;}
  void dismiss(){dismissing=true;if(!async)finish();}
  void finish(){showing=false;if(listener!=null){var l=listener;listener=null;l.accept(this);}}
 }
}}
class AlertDialog extends android.app.Dialog {
 boolean isDismissed(){return dismissing;}
 // Telegram AlertDialog calls native listener before super.dismiss removes window.
 @Override void dismiss(){dismissing=true;if(listener!=null){var l=listener;listener=null;l.accept(this);} showing=false;}
}
class org {static class telegram {static class messenger {static class FileLog {static void e(RuntimeException e){}}}}}
public class Test {
 long downloadUiGeneration=1,settingsOwner=7; int currentAccount=1;
 boolean isFinished,paused,eligible=true; android.app.Activity parent=new android.app.Activity();
 AiModal activeAiModal; android.app.Dialog retiringAiDialog;
 android.app.Activity getParentActivity(){return parent;}
 boolean canShowDownloadNotice(long generation,int account,long owner){return eligible&&!paused&&generation==downloadUiGeneration&&account==currentAccount&&owner==settingsOwner;}
""" + extracted + """
 static int checks; static void ck(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
 public static void main(String[] args){
  Test t=new Test();
  AiModal first=t.beginAiModal(); AlertDialog alert=new AlertDialog();t.showAiModal(first,alert);
  ck(first.canChoose(),"visible current alert");
  ck(t.beginAiModal()==null,"reject stacked dialog");
  ck(!first.consumeAlert(new AlertDialog()),"reject wrong dialog");
  ck(first.consumeAlert(alert)&&!alert.isShowing(),"retire alert before continuation");
  ck(!first.consumeAlert(alert),"duplicate confirm blocked");
  AiModal sheet=t.beginAiModal();android.app.Dialog bottom=new android.app.Dialog();bottom.async=true;
  t.showAiModal(sheet,bottom);ck(sheet.canChoose(),"sheet active");
  ck(!sheet.consumeSheet(),"selection not delivered before retirement");
  bottom.setOnDismissListener(d->{ck(sheet.consumeSheet(),"actual dismiss continuation");});
  bottom.dismiss();ck(t.beginAiModal()==null,"no new dialog during sheet exit");
  bottom.finish();ck(!sheet.consumeSheet(),"duplicate dismissal callback");
  AiModal next=t.beginAiModal();android.app.Dialog pending=new android.app.Dialog();pending.async=true;
  t.showAiModal(next,pending);pending.setOnDismissListener(d->{ck(!next.consumeSheet(),"stale owner rejected");});
  t.closeAiModal();ck(!next.canChoose(),"close invalidates before native dismissal");
  ck(t.beginAiModal()==null,"retiring window blocks new modal");
  pending.finish();ck(t.beginAiModal()!=null,"new owner once retired");
  AiModal owner=t.activeAiModal;AlertDialog nextAlert=new AlertDialog();t.showAiModal(owner,nextAlert);
  t.currentAccount++;ck(!owner.canChoose()&&!owner.consumeAlert(nextAlert),"account changed");
  t.closeAiModal();
  AiModal onGeneration=t.beginAiModal();AlertDialog genAlert=new AlertDialog();t.showAiModal(onGeneration,genAlert);
  t.downloadUiGeneration++;ck(!onGeneration.canChoose(),"generation changed");t.closeAiModal();
  AiModal onParent=t.beginAiModal();AlertDialog parentAlert=new AlertDialog();t.showAiModal(onParent,parentAlert);
  t.parent=new android.app.Activity();ck(!onParent.canChoose(),"activity changed");t.closeAiModal();
  t.paused=true;ck(t.beginAiModal()==null,"paused owner");
  t.paused=false;t.eligible=false;ck(t.beginAiModal()==null,"invalid owner");
  t.eligible=true;t.isFinished=true;ck(t.beginAiModal()==null,"destroyed owner");
  t.isFinished=false;
  AiModal rejected=t.beginAiModal();AlertDialog bad=new AlertDialog();bad.reject=true;t.showAiModal(rejected,bad);
  ck(t.activeAiModal==null,"failed window releases reservation");
  AiModal cancelled=t.beginAiModal();AlertDialog cancel=new AlertDialog();t.showAiModal(cancelled,cancel);cancel.dismiss();
  ck(t.activeAiModal==null,"plain cancel releases reservation");
  System.out.println(checks+" actual AI modal owner checks passed");
 }
}
""")
    # AiModal is a non-static inner type; reference it from the enclosing Test class.
    subprocess.run(["javac","-d",temp,str(java)],check=True)
    subprocess.run(["java","-cp",temp,"Test"],check=True)
print("AI modal route and key/picker pre-write ownership guards passed")
