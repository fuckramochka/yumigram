"""Compile exact YumiMusicPlayer lifecycle fragments inside an isolated framework Dialog."""
import re
import sys
from pathlib import Path

source = Path(sys.argv[1]).read_text(encoding="utf-8")


def block(start, indent=4, *, required=True, text=source):
    """Production Java member/block with an indentation-matching closing brace."""
    match = re.search(rf"(?m)^ {{{indent}}}{re.escape(start)}.*?^ {{{indent}}}\}}", text, re.S | re.M)
    if match:
        return match[0]
    if required:
        raise SystemExit(f"Could not extract {start}")
    return ""


def exact_line(line, method, *, required=True):
    if line not in method.splitlines():
        if required:
            raise SystemExit(f"Missing production line: {line}")
        return ""
    return line


show = block("@Override public void show() {", required=False)
start = block("@Override protected void onStart() {")
stop = block("@Override protected void onStop() {")
playback = block("private void syncPlaybackState(boolean animated) {")
event = block("@Override public void didReceivedNotification(int id, int account, Object... args) {")
global_line = "        NotificationCenter global = NotificationCenter.getGlobalInstance();"
assert global_line in start.splitlines() and global_line in stop.splitlines()
owner_add = exact_line("        global.addObserver(this, NotificationCenter.activeAccountChanged);", start, required=False)
owner_remove = exact_line("        global.removeObserver(this, NotificationCenter.activeAccountChanged);", stop, required=False)
owner_handler = block("if (id == NotificationCenter.activeAccountChanged) {", 8, text=event, required=False)
cleanup = "\n".join(exact_line(line, stop) for line in (
    "        frameRunning = false;",
    "        Choreographer.getInstance().removeFrameCallback(this);",
))
capture = exact_line("        selectedAccountAtOpen = UserConfig.selectedAccount;", source, required=False)
# Old revision has none of the account lifecycle code. A partly extracted modern
# revision must fail instead of silently making the slice appear to be the old one.
owner_parts = [bool(x) for x in (owner_add, owner_remove, owner_handler, capture)]
if any(owner_parts) and not all(owner_parts):
    raise SystemExit("Incomplete account lifecycle; update extraction deliberately")

print("""package org.telegram.ui;
import android.app.Activity;
import android.app.Dialog;
import android.view.Choreographer;
import java.util.LinkedHashSet;
import java.util.ArrayList;

final class ProductionDialogSlice extends Dialog implements Choreographer.FrameCallback {
    static final class UserConfig { static int selectedAccount; }
    static final class NotificationCenter {
        static final int activeAccountChanged = 1;
        static final NotificationCenter global = new NotificationCenter();
        final LinkedHashSet<ProductionDialogSlice> listeners = new LinkedHashSet<>();
        int additions, removals;
        static NotificationCenter getGlobalInstance() { return global; }
        void addObserver(ProductionDialogSlice d, int id) { if (listeners.add(d)) additions++; }
        void removeObserver(ProductionDialogSlice d, int id) { if (listeners.remove(d)) removals++; }
        void switchAccount(int next) {
            UserConfig.selectedAccount = next;
            for (ProductionDialogSlice d : new ArrayList<>(listeners)) {
                d.didReceivedNotification(activeAccountChanged, -1, next);
            }
        }
    }
    final int selectedAccountAtOpen;
    final Object song = new Object();
    private void loadLocalMark(Object current) {} // Covered in the separate mark storage/touch replay.
    boolean paused, frameRunning, showingDuringStart;
    int frames;
    ProductionDialogSlice(Activity activity) {
        super(activity);
""")
print(capture or "        selectedAccountAtOpen = -1;")
print("    }")
print(show)
print("""    @Override protected void onStart() {
        super.onStart();
        showingDuringStart = isShowing();
""")
print(global_line, owner_add, exact_line("        syncFrameTicker();", playback), sep="\n")
print("    }\n    @Override protected void onStop() {")
print(cleanup, global_line, owner_remove, "        super.onStop();\n    }", sep="\n")
print("    void didReceivedNotification(int id, int account, Object... args) {")
print(owner_handler)
print("    }")
print(block("private void syncFrameTicker() {"))
print("""    @Override public void doFrame(long time) { if (frameRunning && isShowing()) frames++; }
}""")
