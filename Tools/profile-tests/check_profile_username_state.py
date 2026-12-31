#!/usr/bin/env python3
"""Exercise actual Profile V2 name-mask, resume, and diff-content branches."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[2]
relative = "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
source = normalize_tl_fixture_names((root / relative).read_text()) if len(sys.argv) == 1 else subprocess.check_output(
    ["git", "show", f"{sys.argv[1]}:{relative}"], cwd=root, text=True
)
edit = normalize_tl_fixture_names((root / "TMessagesProj/src/main/java/org/telegram/ui/ChangeUsernameActivity.java").read_text())
request = edit.split("final TL_account.updateUsername req", 1)[1]
assert request.index("UPDATE_MASK_NAME") < request.index("sendRequest(req"), "Name mask precedes asynchronous success"
assert request.index("putUsers(users, false)") < request.index("finishFragment();")
assert "if (user != null && username != null) {\n                    usernameRow = rowCount++;" in source
assert "usernameRow = -1;" in source
assert "linkItem.setVisibility(UserObject.getPublicUsername(user) != null ? View.VISIBLE : View.GONE);" in source
assert "DiffUtil.calculateDiff(diffCallback).dispatchUpdatesTo(listAdapter);" in source

start = source.index("        } else if (id == NotificationCenter.updateInterfaces) {")
end = source.index("                if ((mask & MessagesController.UPDATE_MASK_PHONE) != 0)", start)
event = source[start:end].split("            if (userId != 0) {", 1)[1]
resume = source.split("public void onResume() {", 1)[1].split("if (!parentLayout.isInPreviewMode()", 1)[0]
resume = resume[resume.index("        if (listAdapter != null)"):]
start = source.index("        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition)")
diff = source[start:source.index("        public void fillPositions(", start)]
marker = "    private boolean hasProfilePublicUsername()"
if marker in source:
    start = source.index(marker)
    helper = source[start:source.index("    private void updateItemsUsername()", start)]
else:
    helper = "boolean hasProfilePublicUsername() { return UserObject.getPublicUsername(getMessagesController().getUser(userId)) != null; }"

harness = """
class UsernameStateCheck {
    static class MessagesController { static final int UPDATE_MASK_NAME = 1; }
    static class User { String username; }
    static class UserObject { static String getPublicUsername(User u) { return u == null ? null : u.username; } }
    static class Controller { User user = new User(); User getUser(long id) { return user; } }
    Controller[] accounts = { new Controller(), new Controller() };
    Controller getMessagesController() { return accounts[currentAccount]; }
    int currentAccount, usernameRow, userInfoRow = -1, noteRow = -1;
    long userId = 42;
    boolean v2, myProfile, sameIdentity, firstLayout;
    int headers, menus, refreshes, reflows, datasetChanges;
    String boundName;
    class Adapter { void notifyDataSetChanged() { datasetChanges++; boundName = usernameRow >= 0 ? accounts[currentAccount].user.username : null; } }
    Adapter listAdapter = new Adapter();
    boolean isProfileV2User() { return v2; }
    void updateProfileData(boolean animate) { headers++; } // avatar-present path doesn't rebuild rows
    void updateItemsUsername() { if (myProfile) menus++; }
    void updateRowsIds() { reflows++; usernameRow = hasProfilePublicUsername() ? 5 : -1; }
    void updateListAnimated(boolean online) { refreshes++; updateRowsIds(); }
    boolean areItemsTheSame(int oldRow, int newRow) { return sameIdentity; }
    HELPER
    void onUpdate(int mask, int account, boolean infoChanged) { EVENT }
    void onResume() { RESUME }
    DIFF
    static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
    public static void main(String[] args) {
        int cases = 0;
        if (!args[0].equals("resume") && !args[0].equals("diff")) {
            for (boolean v2 : new boolean[]{false,true}) {
                for (boolean own : new boolean[]{false,true}) {
                    for (boolean oldRow : new boolean[]{false,true}) {
                        for (boolean newName : new boolean[]{false,true}) {
                            for (int mask : new int[]{0,1,2,3}) {
                                for (int account : new int[]{0,1}) {
                                    UsernameStateCheck p = new UsernameStateCheck();
                                    p.v2 = v2; p.myProfile = own;
                                    p.usernameRow = oldRow ? 5 : -1;
                                    p.accounts[0].user.username = newName ? "new" : null;
                                    p.accounts[1].user.username = newName ? null : "other-account";
                                    p.onUpdate(mask, account, mask != 0);
                                    boolean notify = v2 && account == 0 && (mask & 1) != 0;
                                    boolean refresh = notify && (oldRow || newName);
                                    require((p.usernameRow >= 0) == (refresh ? newName : oldRow),
                                            "V2 name update must update username-row visibility");
                                    require(p.refreshes == (refresh ? 1 : 0),
                                            "V2 username content must be refreshed for name mask only");
                                    require(p.menus == (notify && own ? 1 : 0), "Own username menu refresh trigger");
                                    require(p.headers == (mask != 0 ? 1 : 0), "Existing header update intact");
                                    cases++;
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!args[0].equals("event") && !args[0].equals("diff")) {
            for (boolean v2 : new boolean[]{false,true}) {
                for (boolean oldRow : new boolean[]{false,true}) {
                    for (boolean newName : new boolean[]{false,true}) {
                        for (boolean hasAdapter : new boolean[]{false,true}) {
                            UsernameStateCheck p = new UsernameStateCheck();
                            p.v2 = v2; p.myProfile = true;
                            p.usernameRow = oldRow ? 5 : -1;
                            p.accounts[0].user.username = newName ? "new" : null;
                            if (!hasAdapter) p.listAdapter = null;
                            p.onResume();
                            boolean reflow = hasAdapter && v2 && oldRow != newName;
                            require((p.usernameRow >= 0) == (reflow ? newName : oldRow),
                                    "V2 resume must recompute username-row presence after edit completes");
                            require(p.reflows == (reflow ? 1 : 0), "Avoid redundant row rebuild");
                            require(p.datasetChanges == (hasAdapter ? 1 : 0), "Existing adapter reload preserved");
                            cases++;
                        }
                    }
                }
            }
        }
        if (!args[0].equals("event") && !args[0].equals("resume")) {
            for (boolean v2 : new boolean[]{false,true}) {
                for (int row : new int[]{-1,5}) {
                    for (int pos : new int[]{4,5,6}) {
                        for (boolean sameIdentity : new boolean[]{false,true}) {
                            UsernameStateCheck p = new UsernameStateCheck();
                            p.v2 = v2; p.usernameRow = row; p.sameIdentity = sameIdentity;
                            require(p.areContentsTheSame(4,pos) == (sameIdentity && !(v2 && row >= 0 && pos == row)),
                                    "V2 same-identity username row must rebind updated name/aliases");
                            cases++;
                        }
                    }
                }
            }
        }
        System.out.println(cases + " extracted username event/resume/diff states passed.");
    }
}
"""
harness = harness.replace("HELPER", helper).replace("EVENT", event).replace("RESUME", resume).replace("DIFF", diff)
with tempfile.TemporaryDirectory() as tmp:
    test = Path(tmp) / "UsernameStateCheck.java"
    test.write_text(harness)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp, str(test)], check=True)
    subprocess.run(["java", "-cp", tmp, "UsernameStateCheck", sys.argv[2] if len(sys.argv) > 2 else "all"], check=True)
print("6 username state source integration assertions passed.")
