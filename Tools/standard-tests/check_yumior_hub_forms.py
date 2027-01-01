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
assert helper.index("dialog.isDismissed()") < helper.index("retireSettingsDialog();")
assert "getVisibleDialog() != dialog" in helper
assert "settingsDialogHostCurrent(ticket)" in helper
owner_guard=block(hub,"private boolean settingsDialogHostCurrent(")
assert "ticket.host == fragmentView" in owner_guard and "ticket.host.isAttachedToWindow()" in owner_guard
assert "!isFinished && !isFinishing() && !isPaused()" in owner_guard and "ticket.activity == getParentActivity()" in owner_guard

reset_scope = block(hub, "private void confirmResetSection(")
assert reset_scope.index("finishSettingsDialog(dialog)") < reset_scope.index("isSettingsAccountCurrent()") < reset_scope.index("YumiSettingsRegistry.setBoolean(")
on_click = block(hub, "protected void onClick(")
panel=(ui/"YumiDepthOrbitPanel.java").read_text()
assert "openOrbitReset();" in on_click and "owner.openOrbitReset();" in panel
reset=block(hub,"void openOrbitReset(")
assert "YumiImportProfilePreviewAction" in reset and ".setNegativeButton(getString(R.string.Cancel), null)" in reset
assert reset.index("finishSettingsDialog(d)") < reset.index("StringBuilder preview") < reset.index("YumiResetPreview")
assert reset.index("finishSettingsDialog(confirm)") < reset.index("YumiSettingsRegistry.resetAll()")
assert reset.index("isSettingsAccountCurrent()", reset.index("finishSettingsDialog(confirm)")) < reset.index("YumiSettingsRegistry.resetAll()")
assert "openOrbitBackup();" in on_click and "owner.openOrbitBackup();" in panel
backup_choice=block(hub,"void openOrbitBackup(")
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

# The expanded exact native owner guard is exercised in the T17-specific
# check_yumior_hub_modal_owner.py (includes the prior lifecycle mask cases).
print("Hub reset, backup, history, favorite and settings-account route checks passed")
