#!/usr/bin/env python3
"""Host regression using production row observer and repo's actual adapter notification dispatch."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[2]
profile_path = Path("TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java")
profile = normalize_tl_fixture_names((root / profile_path).read_text()) if len(sys.argv) == 1 else subprocess.check_output(
    ["git", "show", f"{sys.argv[1]}:{profile_path}"], cwd=root, text=True
)
rv = normalize_tl_fixture_names((root / "TMessagesProj/src/main/java/androidx/recyclerview/widget/RecyclerView.java").read_text())
observer = root / "TMessagesProj/src/main/java/org/telegram/ui/ProfileV2RowMeasurementObserver.java"
assert "registerAdapterDataObserver(profileV2MeasurementObserver);" in profile, "V2 row changes must invalidate separate measurement cache"
assert "unregisterAdapterDataObserver(profileV2MeasurementObserver);" in profile
assert "isProfileV2User() && !profileV2MeasurementObserverAttached" in profile
assert "if (listAdapter == ListAdapter.this)" in profile
invalidate = profile.split("private void invalidateProfileV2RowMeasurements()", 1)[1].split(
    "    private boolean openingAvatar", 1
)[0]
assert "if (!isProfileV2User())" in invalidate and "lastMeasuredContentWidth = 0;" in invalidate
assert "fragmentView.requestLayout();" in invalidate and "notify" not in invalidate
assert "public void onConfigurationChanged(Configuration newConfig) {\n        invalidateProfileV2RowMeasurements();" in profile
assert "userInfo = (TLRPC.UserFull) args[1];\n                invalidateProfileV2RowMeasurements();" in profile
assert "NotificationCenter.reloadInterface) {\n            invalidateProfileV2RowMeasurements();" in profile
assert "listAdapter = new ListAdapter(context);\n        invalidateProfileV2RowMeasurements();" in profile

def block(source, marker):
    start = source.index(marker)
    depth = 0
    opening = source.index("{", start)
    for n in range(opening, len(source)):
        if source[n] == "{":
            depth += 1
        elif source[n] == "}":
            depth -= 1
            if depth == 0:
                return source[start:n+1]
    raise AssertionError(marker)

# Compile the repository's actual RecyclerView observer and observable bodies.
# Only android.database.Observable/Nullable are represented by minimal JVM stand-ins.
rv_code = """package androidx.recyclerview.widget;
public class RecyclerView {
  @interface Nullable {}
  static class Observable<T> {
    protected java.util.ArrayList<T> mObservers = new java.util.ArrayList<>();
    public void registerObserver(T observer) { mObservers.add(observer); }
    public void unregisterObserver(T observer) { mObservers.remove(observer); }
  }
  OBSERVER_BODY
  OBSERVABLE_BODY
}
""".replace("OBSERVER_BODY", block(rv, "public abstract static class AdapterDataObserver")).replace(
    "OBSERVABLE_BODY", block(rv, "static class AdapterDataObservable extends Observable<AdapterDataObserver>")
)
# Extract precisely the old cache policy for a numerical same-size regression.
start = profile.index("if (listView == null || prevRowsCount > rowCount")
end = profile.index("        if (listView != null)", start)
old_policy = profile[start:end]
harness = """package androidx.recyclerview.widget;
import org.telegram.ui.ProfileV2RowMeasurementObserver;

public class MeasurementCacheCheck {
    static void require(boolean b, String label) { if(!b) throw new AssertionError(label); }
    static class Viewport { int getMeasuredHeight() { return 600; } }
    static class Cache {
        int lastMeasuredContentWidth = 320, prevRowsCount = 5, rowCount = 5;
        int listContentHeight = 560, actionBarHeight = 50;
        Viewport listView = new Viewport();
        int getHeaderExtraHeight() { return 50; }
        void oldRowPolicy() { OLD_POLICY }
        int nextPadding(int newContentHeight) {
            if (lastMeasuredContentWidth == 0) {
                listContentHeight = newContentHeight;
                lastMeasuredContentWidth = 320;
            }
            return Math.max(0, listView.getMeasuredHeight() - listContentHeight - actionBarHeight - getHeaderExtraHeight());
        }
    }
    public static void main(String[] args) {
        Cache before = new Cache();
        before.oldRowPolicy();
        require(before.nextPadding(300) == 0, "Reproduced old cached-height bug");
        Cache fixed = new Cache();
        int[] calls = {0};
        RecyclerView.AdapterDataObservable events = new RecyclerView.AdapterDataObservable();
        ProfileV2RowMeasurementObserver observer = new ProfileV2RowMeasurementObserver(() -> {
            fixed.lastMeasuredContentWidth = 0;
            calls[0]++;
        });
        events.registerObserver(observer);
        Runnable[] actualDispatch = {
            events::notifyChanged,
            () -> events.notifyItemRangeChanged(2,1),
            () -> events.notifyItemRangeChanged(2,1,new Object()),
            () -> events.notifyItemRangeInserted(2,1),
            () -> events.notifyItemRangeRemoved(2,1),
            () -> events.notifyItemMoved(2,4)
        };
        for (int i=0;i<actualDispatch.length;i++) {
            fixed.listContentHeight=560;
            fixed.lastMeasuredContentWidth=320;
            fixed.oldRowPolicy();
            actualDispatch[i].run();
            require(fixed.lastMeasuredContentWidth == 0 && fixed.nextPadding(300) == 200,
                    "Fixed same-viewport measurement and correct bottom padding");
            require(calls[0] == i+1, "exactly one invalidation per notification");
        }
        events.notifyItemRangeChanged(0,0);
        events.notifyItemRangeInserted(0,0);
        events.notifyItemRangeRemoved(0,0);
        events.notifyItemMoved(1,1);
        require(calls[0] == actualDispatch.length, "no invalidation for empty operation");
        events.unregisterObserver(observer);
        fixed.lastMeasuredContentWidth=320;
        events.notifyChanged();
        require(fixed.lastMeasuredContentWidth == 320, "detached adapter no longer invalidates");
        System.out.println("Old stale-padding case reproduced; six real observer dispatch routes, four empty events, and unregister passed.");
    }
}
""".replace("OLD_POLICY", old_policy)
with tempfile.TemporaryDirectory() as tmp:
    tmp = Path(tmp)
    recycler = tmp / "RecyclerView.java"
    recycler.write_text(rv_code)
    check = tmp / "MeasurementCacheCheck.java"
    check.write_text(harness)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", str(tmp),
                    str(recycler), str(observer), str(check)], check=True)
    subprocess.run(["java", "-cp", str(tmp), "androidx.recyclerview.widget.MeasurementCacheCheck"], check=True)
print("10 measurement cache wiring assertions passed; no Android rendering executed.")
