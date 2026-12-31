#!/usr/bin/env python3
"""Test actual V2 self-bio notification and DiffCallback logic with JVM stubs."""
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
load = source.split("} else if (id == NotificationCenter.userInfoDidLoad) {", 1)[1].split(
    "} else if (id == NotificationCenter.privacyRulesUpdated)", 1
)[0]
assert "if (uid == userId)" in load
assert "userInfo = (TLRPC.UserFull) args[1];" in load
assert "bioRow = -1;" in source
assert "if (UserObject.isUserSelf(user) && !myProfile)" in source
assert "if (isProfileV2User() && !TextUtils.isEmpty(userInfo.about)) {\n                        userInfoRow = rowCount++;" in source
assert "DiffUtil.calculateDiff(diffCallback).dispatchUpdatesTo(listAdapter);" in source

# Copy the production branch executed for self profile on UserFull arrival.
prefix = "                if (imageUpdater != null) {"
start = load.index(prefix) + len(prefix)
end = load.index("                } else {", start)
callback = load[start:end]
# Copy the production DiffCallback method (including the new row rebinding rule).
start = source.index("        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition)")
end = source.index("        public void fillPositions(", start)
diff = source[start:end]
harness = """
class SelfBioUpdateCheck {
    static class TextUtils {
        static boolean equals(CharSequence a, CharSequence b) {
            return java.util.Objects.equals(a == null ? null : a.toString(), b == null ? null : b.toString());
        }
    }
    static class UserFull { CharSequence about; }
    static class Adapter {
        java.util.List<Integer> changedRows = new java.util.ArrayList<>();
        void notifyItemChanged(int position) { changedRows.add(position); }
    }
    boolean profileV2, myProfile, sameIdentity;
    int bioRow, userInfoRow, diffUpdates;
    int usernameRow = -1, noteRow = -1;
    Adapter listAdapter = new Adapter();
    UserFull userInfo = new UserFull();
    CharSequence currentBio;
    boolean isProfileV2User() { return profileV2; }
    void updateListAnimated(boolean online) { diffUpdates++; }
    boolean areItemsTheSame(int oldRow, int newRow) { return sameIdentity; }
    void onUserInfoDidLoadSelf() { CALLBACK }
    DIFF
    static void require(boolean good, String label) {
        if (!good) throw new AssertionError(label);
    }
    public static void main(String[] args) {
        int cases = 0;
        for (boolean v2 : new boolean[]{false, true}) {
            for (boolean own : new boolean[]{false, true}) {
                for (int pos : new int[]{-1, 5}) {
                    for (boolean changed : new boolean[]{false, true}) {
                        for (boolean hasAdapter : new boolean[]{false, true}) {
                            SelfBioUpdateCheck p = new SelfBioUpdateCheck();
                            p.profileV2 = v2;
                            p.myProfile = own;
                            p.bioRow = pos;
                            p.currentBio = "old";
                            p.userInfo.about = changed ? "new" : "old";
                            if (!hasAdapter) p.listAdapter = null;
                            p.onUserInfoDidLoadSelf();
                            int expectedNotify = hasAdapter && changed && (!v2 || pos >= 0) ? 1 : 0;
                            if (hasAdapter) {
                                require(p.listAdapter.changedRows.size() == expectedNotify,
                                        "V2 self bio must not enqueue invalid adapter position");
                                if (expectedNotify == 1) {
                                    require(p.listAdapter.changedRows.get(0) == pos, "Legacy row notification unchanged");
                                }
                            }
                            require(p.diffUpdates == (own ? 1 : 0), "Own profile always refreshes rows");
                            cases++;
                        }
                    }
                }
            }
        }
        for (boolean v2 : new boolean[]{false, true}) {
            for (boolean own : new boolean[]{false, true}) {
                for (int row : new int[]{-1, 5}) {
                    for (int newPos : new int[]{1,5,6}) {
                        for (boolean same : new boolean[]{false, true}) {
                            SelfBioUpdateCheck p = new SelfBioUpdateCheck();
                            p.profileV2 = v2;
                            p.myProfile = own;
                            p.userInfoRow = row;
                            p.sameIdentity = same;
                            boolean actual = p.areContentsTheSame(4, newPos);
                            boolean expected = same && !(v2 && own && row >= 0 && newPos == row);
                            require(actual == expected, "Rebind actual V2 own bio but no other row/style");
                            cases++;
                        }
                    }
                }
            }
        }
        System.out.println(cases + " extracted self bio notification/diff cases passed.");
    }
}
"""
harness = harness.replace("CALLBACK", callback).replace("DIFF", diff)
with tempfile.TemporaryDirectory() as tmp:
    test = Path(tmp) / "SelfBioUpdateCheck.java"
    test.write_text(harness)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp, str(test)], check=True)
    subprocess.run(["java", "-cp", tmp, "SelfBioUpdateCheck"], check=True)
print("6 self bio source integration assertions passed.")
