#!/usr/bin/env python3
"""Exercise production Add-to-Contacts row eligibility, notification and click guard."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[2]
relative = "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
source = (root / relative).read_text() if len(sys.argv) == 1 else subprocess.check_output(
    ["git", "show", f"{sys.argv[1]}:{relative}"], cwd=root, text=True
)
# Generated Telegram user class retains the same fixture fields.
source = source.replace("TLGen_User", "TLRPC.User")
# Profile row predicate: baseline has an inline expression; fixed source extracts it.
marker = "    private boolean shouldShowAddToContactsRow(TLRPC.User user)"
if marker in source:
    begin = source.index(marker)
    brace = source.index("{", begin)
    level = 1
    end = brace + 1
    while level:
        level += (source[end] == "{") - (source[end] == "}")
        end += 1
    eligibility = source[begin:end]
    assert "if (shouldShowAddToContactsRow(user)) {\n                    addToContactsRow = rowCount++;" in source
else:
    start = source.index("                if (!myProfile && showAddToContacts && user != null")
    end = source.index(") {", start)
    condition = source[start + len("                if ("):end]
    eligibility = "boolean shouldShowAddToContactsRow(TLRPC.User user) { return " + condition + "; }"

# Extract actual event body and exact Add row guard, then stub unrelated Android UI.
contact_start = source.index("} else if (id == NotificationCenter.contactsDidLoad || id == NotificationCenter.channelRightsUpdated) {")
contact_end = source.index("        } else if (id == NotificationCenter.encryptedChatCreated)", contact_start)
event = source[source.index("{", contact_start) + 1:contact_end]
tap_start = source.index("            } else if (position == addToContactsRow) {")
tap_end = source.index("                Bundle args = new Bundle();", tap_start)
tap = source[source.index("{", tap_start) + 1:tap_end]
assert "getNotificationCenter().addWeakObserver(this, NotificationCenter.contactsDidLoad);" in source
assert "addToContactsRow = -1;" in source
assert "if (currentAddToContactsRow >= 0)" in source
assert "openAddToContact(user, args);" in source

harness = """
class ContactStateCheck {
    static class NotificationCenter {
        static final int contactsDidLoad = 1, channelRightsUpdated = 2;
    }
    static class TLRPC { static class User { long id; boolean contact, bot; } }
    static class UserObject { static boolean isService(long id) { return id == 777000; } }
    static class Controller { TLRPC.User user; TLRPC.User getUser(long id) { return user; } }
    Controller[] accounts = {new Controller(), new Controller()};
    Controller getMessagesController() { return accounts[currentAccount]; }
    int currentAccount, addToContactsRow, menus, refreshes;
    long userId = 42;
    boolean myProfile, showAddToContacts, v2, opened;
    boolean isProfileV2User() { return v2; }
    void createActionBarMenu(boolean animated) { menus++; }
    void updateListAnimated(boolean online) {
        refreshes++;
        addToContactsRow = shouldShowAddToContactsRow(getMessagesController().user) ? 6 : -1;
    }
    ELIGIBILITY
    void notifyEvent(int id, int account) { EVENT }
    void clickStaleAddRow() { TAP opened = true; }
    static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
    public static void main(String[] args) {
        int cases = 0;
        for (boolean v2 : new boolean[]{false,true}) {
            for (boolean own : new boolean[]{false,true}) {
                for (boolean show : new boolean[]{false,true}) {
                    for (int peer : new int[]{0,1,2,3,4}) {
                        boolean eligible = !own && show && peer == 1;
                        for (boolean present : new boolean[]{false,true}) {
                            for (int event : new int[]{1,2}) {
                                for (int account : new int[]{0,1}) {
                                    ContactStateCheck p = new ContactStateCheck();
                                    p.v2 = v2;
                                    p.myProfile = own;
                                    p.showAddToContacts = show;
                                    if (peer != 0) {
                                        TLRPC.User u = new TLRPC.User();
                                        u.id = peer == 4 ? 777000 : 42;
                                        u.contact = peer == 2;
                                        u.bot = peer == 3;
                                        p.accounts[0].user = u;
                                    }
                                    // Different account has different peer state.
                                    p.accounts[1].user = new TLRPC.User();
                                    p.accounts[1].user.contact = !eligible;
                                    p.addToContactsRow = present ? 6 : -1;
                                    require(p.shouldShowAddToContactsRow(p.accounts[0].user) == eligible, "Existing row eligibility changes");
                                    p.notifyEvent(event, account);
                                    boolean refresh = v2 && event == 1 && account == 0 && present != eligible;
                                    if (!args[0].equals("clicks")) {
                                        require(p.refreshes == (refresh ? 1 : 0), "V2 contact update must reconcile stale Add-to-Contacts row");
                                        require(p.menus == 1, "Existing overflow refresh must remain");
                                        require((p.addToContactsRow >= 0) == (refresh ? eligible : present), "Row visibility follows account-local state");
                                    }
                                    if (!args[0].equals("events")) {
                                        int beforeClick = p.refreshes;
                                        p.clickStaleAddRow();
                                        require(p.opened == (!v2 || eligible), "V2 stale/ineligible add row must not open add-contact form");
                                        require(p.refreshes == beforeClick + (v2 && !eligible ? 1 : 0), "Stale click refreshes row");
                                    }
                                    cases++;
                                }
                            }
                        }
                    }
                }
            }
        }
        System.out.println(cases + " extracted profile contacts state/event/tap cases passed.");
    }
}
"""
harness = harness.replace("ELIGIBILITY", eligibility).replace("EVENT", event).replace("TAP", tap)
with tempfile.TemporaryDirectory() as tmp:
    test = Path(tmp) / "ContactStateCheck.java"
    test.write_text(harness)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp, str(test)], check=True)
    subprocess.run(["java", "-cp", tmp, "ContactStateCheck", sys.argv[2] if len(sys.argv) > 2 else "all"], check=True)
print("5 contact state source integration assertions passed.")
