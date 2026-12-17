#!/usr/bin/env python3
"""JDK 17 regression for the retained DialogsActivity folder recreation wiring."""
import os
from pathlib import Path
import subprocess
import tempfile

checkout = Path(os.environ.get("YUMI_TEST_CHECKOUT", Path(__file__).resolve().parents[2]))
root = checkout / "TMessagesProj/src/main/java/org/telegram"
source = (root / "ui/DialogsActivity.java").read_text()
start = source.index("    @Override\n    public View createView(final Context context)")
if "private YumiSpaceNavigation.Owner filterViewOwner;" not in source:
    raise SystemExit("FAIL: createView replaces filter tabs and pages without retaining the displayed folder")
capture = source[source.index("    private YumiSpaceNavigation.Owner filterViewOwner;"):start]
init_start = source.index("        int recreatedViewFolderId", start)
init = source[init_start:source.index("        searching = false;", init_start)]
assert "updateFilterTabs(true, false, recreatedViewFolderId);" in source
yumi_start = source.index("                    int target = org.telegram.messenger.yumigram.style.YumiSpaceNavigation.restore(")
yumi = source[yumi_start:source.index("                    if (target >= 0)", yumi_start)].replace(
    "org.telegram.messenger.yumigram.style.YumiSpaceNavigation", "YumiSpaceNavigation")
stock_start = source.index("                    int target = YumiSpaceNavigation.requested(filters.size()")
stock = source[stock_start:source.index("                    } else if (stableId >= 0)", stock_start)] + "}"
java = """
import java.util.List;
import org.telegram.messenger.yumigram.style.YumiSpaceNavigation;
public class FolderRecreation extends Fragment {
    int currentAccount, shown, displayedSpaceId;
    long userId = 101;
    Object fragmentView = new Object();
    record Filter(int id, boolean locked) {}
    record Config(long getClientUserId) {}
    static class Page { int selectedType; }
    Page[] viewPages = {new Page()};
    class Tabs {
        boolean hasTab(int i) { return !yumi || i != hidden; }
        boolean selectTabWithStableId(int id) { return true; }
    }
    Tabs filterTabsView = new Tabs();
    boolean yumi;
    int hidden = -1;
    Config getUserConfig() { return new Config(userId); }
    int getDisplayedSpaceId() { return shown; }
    boolean isSelectableYumiSpace(Filter f) { return !f.locked; }
    int filterTabStableId(Filter f) { return f.id; }
""" + capture + """
    int recreate(boolean yumi, int hidden, boolean lock) {
        this.yumi = yumi;
        this.hidden = hidden;
""" + init + """
        var filters = List.of(new Filter(0, false), new Filter(23, false), new Filter(42, lock));
        int[] orderedFilterIndices = {2, 0, 1};
        boolean updateCurrentTab = false;
        viewPages[0] = new Page();
        if (yumi) {
""" + yumi + """
            return target;
        } else {
""" + stock + """
            return viewPages[0].selectedType;
        }
    }
    static void check(int expected, int actual) {
        if (actual != expected) throw new AssertionError("expected " + expected + ", got " + actual);
    }
    public static void main(String[] args) {
        var d = new FolderRecreation();
        check(0, d.recreate(false, -1, false));
        for (boolean yumi : new boolean[]{false, true}) {
            d.shown = 42;
            d.clearViews();
            check(2, d.recreate(yumi, -1, false));
            d.clearViews();
            check(0, d.recreate(yumi, -1, true));
        }
        d.clearViews();
        check(0, d.recreate(true, 2, false));
        d.clearViews();
        d.userId++;
        check(0, d.recreate(false, -1, false));
        d.clearViews();
        d.currentAccount++;
        check(0, d.recreate(true, -1, false));
        System.out.println("PASS: stable folder ID, initial launch, locked/hidden, owner/account");
    }
}
class Fragment { public void clearViews() {} }
"""
with tempfile.TemporaryDirectory() as directory:
    fixture = Path(directory) / "FolderRecreation.java"
    fixture.write_text(java)
    jdk = Path(os.environ["JAVA_HOME"]) / "bin" if "JAVA_HOME" in os.environ else Path(".")
    subprocess.run([str(jdk / "javac"), "-d", directory, str(fixture),
                    str(root / "messenger/yumigram/style/YumiSpaceNavigation.java")], check=True)
    subprocess.run([str(jdk / "java"), "-cp", directory, "FolderRecreation"], check=True)
