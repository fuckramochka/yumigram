#!/usr/bin/env python3
"""Hub action transitions: exact native guard with synthetic dialogs; no Android render."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
hub = (ui/"YumiSettingsActivity.java").read_text()
native = (ui/"ActionBar/AlertDialog.java").read_text()

def block(source, needle):
    start = source.index(needle)
    opening = source.index("{", start)
    depth = 1
    for i in range(opening+1, len(source)):
        depth += (source[i] == "{") - (source[i] == "}")
        if depth == 0: return source[start:i+1]
    raise AssertionError(needle)

# Native listener calls first; explicit retirement is therefore intentional.
for listener in ("onClickListener.onClick(AlertDialog.this", "positiveButtonListener.onClick(AlertDialog.this"):
    i = native.index(listener)
    assert native.index("dismiss();", i) > i
helper = block(hub, "private boolean finishSettingsDialog(")
assert helper.index("dialog.isDismissed()") < helper.index("dialog.dismiss();")
assert "getVisibleDialog() != dialog" in helper
assert "isFinished || isPaused()" in helper and "getParentActivity() == null" in helper

reset_scope = block(hub, "private void confirmResetSection(")
assert reset_scope.index("finishSettingsDialog(dialog)") < reset_scope.index("isSettingsAccountCurrent()") < reset_scope.index("YumiSettingsRegistry.setBoolean(")
on_click = block(hub, "protected void onClick(")
reset = on_click[on_click.index("case ID_RESET:"):on_click.index("case ID_DIAGNOSTICS:")]
assert "YumiImportProfilePreviewAction" in reset and ".setNegativeButton(getString(R.string.Cancel), null)" in reset
assert reset.index("finishSettingsDialog(d)") < reset.index("StringBuilder preview") < reset.index("YumiResetPreview")
assert reset.index("finishSettingsDialog(confirm)") < reset.index("YumiSettingsRegistry.resetAll()")
assert reset.index("isSettingsAccountCurrent()", reset.index("finishSettingsDialog(confirm)")) < reset.index("YumiSettingsRegistry.resetAll()")
backup_choice = on_click[on_click.index("case ID_BACKUPS:"):on_click.index("case ID_MENU_AI:")]
assert backup_choice.index("index < 0 || index > 1") < backup_choice.index("finishSettingsDialog(d)") < backup_choice.index("beginBackupExport()")
assert backup_choice.index("isSettingsAccountCurrent()") < backup_choice.index("beginBackupImport()")
history = block(hub, "private void showHistory(")
assert history.index("finishSettingsDialog(d)") < history.index("openTarget(")
assert history.index("finishSettingsDialog(d)") < history.index("openNamedHistoryTarget(")
assert history.index("finishSettingsDialog(d)",history.index("YumiHistoryClear")) < history.index("YumiSettingsRegistry.clearHistory()")
assert history.index("isSettingsAccountCurrent()",history.index("YumiHistoryClear")) < history.index("YumiSettingsRegistry.clearHistory()")
apply = block(hub, "private android.app.Dialog showBackupPreview(")
assert apply.index("finishSettingsDialog(d)") < apply.index("!backupAccountIsCurrent(operation)", apply.index("finishSettingsDialog(d)")) < apply.index("YumiSettingsRegistry.applyBackup(") < apply.index("YumiBackupApplied")
longclick = block(hub, "protected boolean onLongClick(")
assert longclick.index("finishSettingsDialog(dialog)") < longclick.index("dashboard.toggleFavorite(")
assert longclick.index("finishSettingsDialog(dialog)") < longclick.index("YumiResetNoChanges")
assert longclick.index("finishSettingsDialog(confirm)") < longclick.index("YumiSettingsRegistry.setBoolean(")
assert longclick.count("dashboard.toggleFavorite(") == 1

# Build the exact helper with minimal state doubles. A rejected stale callback
# must never dismiss a newer modal or invoke its continuation. Successful
# dismissal is one-shot even if the native default tries to dismiss again.
with tempfile.TemporaryDirectory(prefix="yumior-hub-form-") as tmp:
    folder = Path(tmp)
    interface = folder/"android/content/DialogInterface.java"
    interface.parent.mkdir(parents=True)
    interface.write_text("package android.content; public interface DialogInterface { void dismiss(); }")
    dialog=folder/"org/telegram/ui/ActionBar/AlertDialog.java"
    dialog.parent.mkdir(parents=True)
    dialog.write_text("""package org.telegram.ui.ActionBar;
public class AlertDialog implements android.content.DialogInterface {
 public boolean dismissed, showing=true; public int retirements;
 public boolean isDismissed(){return dismissed;}
 public boolean isShowing(){return showing;}
 public void dismiss(){if(!dismissed){retirements++; dismissed=true; showing=false;}}
}""")
    test = folder/"Test.java"
    test.write_text("""import org.telegram.ui.ActionBar.AlertDialog;
import android.content.DialogInterface;
public class Test {
 boolean isFinished, paused; Object parent = new Object();
 AlertDialog visible;
 boolean isPaused(){return paused;}
 Object getParentActivity(){return parent;}
 AlertDialog getVisibleDialog(){return visible;}
 """ + helper + """
 public static void main(String[] args){
  int checked=0;
  for(int mask=0;mask<128;mask++){
   Test t=new Test(); AlertDialog d=new AlertDialog();
   d.dismissed=(mask&1)!=0; d.showing=(mask&2)==0;
   t.isFinished=(mask&4)!=0; t.paused=(mask&8)!=0;
   if((mask&16)!=0)t.parent=null;
   if((mask&32)!=0)t.visible=new AlertDialog();
   else if((mask&64)!=0)t.visible=d;
   boolean expected=(mask&63)==0;
   if(t.finishSettingsDialog(d)!=expected)throw new AssertionError("guard "+mask);
   if(d.retirements!=(expected?1:0))throw new AssertionError("retired "+mask);
   if(t.visible!=null&&t.visible!=d&&t.visible.retirements!=0)throw new AssertionError("retired wrong dialog");
   if(expected&&t.finishSettingsDialog(d))throw new AssertionError("duplicate");
   checked++;
  }
  Test t=new Test();
  if(t.finishSettingsDialog(null))throw new AssertionError("null accepted");
  if(t.finishSettingsDialog(()->{}))throw new AssertionError("foreign dialog accepted");
  System.out.println((checked+2)+" native guard scenarios passed");
 }
}""")
    subprocess.run(["javac", "-d", str(folder), str(interface), str(dialog), str(test)], check=True)
    subprocess.run(["java", "-cp", str(folder), "Test"], check=True)
print("Hub reset, backup, history, favorite and settings-account route checks passed")
