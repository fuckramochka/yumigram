#!/usr/bin/env python3
"""Replay the real V2 profile scroll/entry helpers and their integration statements.

The host fixtures model named RecyclerView rows, overscan, layout offsets, and scope
changes; they do not claim to drive the actual Android view hierarchy.
"""
from pathlib import Path
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
assert "private RecyclerListView listView;" in source and "final ClippedListView capturedList = listView;" not in source


def extract(signature, text=source):
    start = text.index(signature)
    brace = text.index("{", start)
    level = 0
    for end in range(brace, len(text)):
        if text[end] == "{":
            level += 1
        elif text[end] == "}":
            level -= 1
            if level == 0:
                return text[start:end + 1]
    raise AssertionError("Missing method end: " + signature)


create = extract("public View createView(Context context)")
update = extract("private void updateListAnimated(boolean updateOnlineCount, boolean triedInLayout)")
fill = extract("public void fillPositions(SparseIntArray sparseIntArray)")
assert "sharedMediaRow" in fill
assert update.index("saveScrollPosition();") < update.index("updateRowsIds();", update.index("saveScrollPosition();"))
assert update.index("remapProfileV2ScrollAfterRows(diffCallback);") < update.index("DiffUtil.calculateDiff")
assert update.index("DiffUtil.calculateDiff") < update.index("layoutManager.scrollToPositionWithOffset(savedScrollPosition")
assert create.index("profileV2RebuildDiff.fillPositions(profileV2RebuildDiff.oldPositionToItem);") < create.index("listView = new ClippedListView")
assert create.index("profileV2RebuildDiff.fillPositions(profileV2RebuildDiff.newPositionToItem);") > create.index("listView = new ClippedListView")
assert "if (isProfileV2User()) {\n                                layout = true;\n                            }" in create

entry = extract("if ((openSimilar || openGifts || openCommonChats || profileV2StoriesEntry)", create)
force = re.search(
    r"if \(\(actionBar\.isSearchFieldVisible\(\)\s*\|\| \(isProfileV2User\(\) \? savedScrollToSharedMedia : openSimilar\)\) && sharedMediaRow >= 0\)",
    create,
).group()
force = force[4:-1]
after_layout = re.search(
    r"finishProfileV2MediaEntryIfPinned\(\);\s*savedScrollPosition = -1;",
    create,
).group()
user_drag = extract("if (isProfileV2User() && savedScrollToSharedMedia)", create)
capture_scope = re.search(
    r"final boolean sameProfileV2ScrollScope = !isProfileV2User\(\) \|\| refreshProfileV2ScrollScope\(\);\s*"
    r"if \(isProfileV2User\(\) && profileV2MediaEntryConsumed\) \{\s*savedScrollToSharedMedia = false;\s*\}",
    create,
).group()
capture_rebuild = create[create.index("DiffCallback profileV2RebuildDiff = null;"):create.index("searchMode = false;", create.index("DiffCallback profileV2RebuildDiff = null;"))]
restore_rebuild = extract("if (profileV2RebuildDiff != null && !savedScrollToSharedMedia)", create)
post_block = extract("if (isProfileV2User())", update[update.index("if (!triedInLayout && listView.isInLayout())"):])
assert "capturedList == listView" in post_block and "owner == getUserConfig().getClientUserId()" in post_block
# The real resolved album/Posts entry chooses the Stories outer tab before
# the constructor's default/main-tab selection, then uses the one-shot pin.
assert "final boolean profileV2StoriesEntry = isExplicitProfileV2StoriesEntry();" in create
assert "else if (profileV2StoriesEntry) {\n            initialTab = SharedMediaLayout.TAB_STORIES;" in create
assert "storyAlbumForStartup = isProfileV2User() && !profileV2StoriesEntry ? -1 : initialStoryAlbum" in create
media = (root / "TMessagesProj/src/main/java/org/telegram/ui/Components/SharedMediaLayout.java").read_text()
assert "initialTab == TAB_STORIES && parent instanceof ProfileActivity" in media
assert "((ProfileActivity) parent).isExplicitProfileV2StoriesEntry();" in media
posts_guard = "main_tab == TLGen_ProfileTab.profileTabPosts" if "main_tab == TLGen_ProfileTab.profileTabPosts" in media else "main_tab instanceof TLRPC.TL_profileTabPosts"
assert media.index("if (explicitV2Stories || initialTab == TAB_GIFTS") < media.index(posts_guard)
launch = (root / "TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java").read_text()
assert 'args.putInt("open_story_album_id", storyAlbumId);' in launch

production = "\n".join(extract(signature) for signature in (
    "private boolean refreshProfileV2ScrollScope()",
    "public boolean isExplicitProfileV2StoriesEntry()",
    "private boolean beginProfileV2MediaEntry()",
    "private void finishProfileV2MediaEntry()",
    "private void finishProfileV2MediaEntryIfPinned()",
    "private static int findProfileV2RowAfterDiff(",
    "private void remapProfileV2ScrollAfterRows(",
    "private void saveScrollPosition()",
))
fixture = r"""
import java.util.ArrayList;
import java.util.TreeMap;

public final class ProfileMediaScrollCheck {
    static class View {
        int position, top, bottom;
        View(int position, int top, int bottom) {
            this.position = position; this.top = top; this.bottom = bottom;
        }
        int getTop() { return top; }
        int getBottom() { return bottom; }
    }
    static class RecyclerListView {
        static final int NO_POSITION = -1;
        final ArrayList<View> children = new ArrayList<>();
        final ArrayList<Runnable> posted = new ArrayList<>();
        int getChildCount() { return children.size(); }
        View getChildAt(int i) { return children.get(i); }
        int getChildAdapterPosition(View v) { return v.position; }
        int getHeight() { return 700; }
        int getPaddingTop() { return 500; }
        void post(Runnable callback) { posted.add(callback); }
        void runPosted() { for (Runnable r : new ArrayList<>(posted)) r.run(); posted.clear(); }
    }
    static class LayoutManager {
        RecyclerListView list;
        int position = -1, offset, requests;
        LayoutManager(RecyclerListView list) { this.list = list; }
        View findViewByPosition(int position) {
            for (View v : list.children) if (v.position == position) return v;
            return null;
        }
        void scrollToPositionWithOffset(int position, int offset) {
            this.position = position; this.offset = offset; requests++;
        }
    }
    static class SparseIntArray {
        final TreeMap<Integer, Integer> map = new TreeMap<>();
        int get(int key, int fallback) { return map.getOrDefault(key, fallback); }
        void put(int key, int value) { map.put(key, value); }
        int indexOfValue(int value) {
            int index = 0;
            for (int v : map.values()) { if (v == value) return index; index++; }
            return -1;
        }
        int keyAt(int index) { return new ArrayList<>(map.keySet()).get(index); }
    }
    class DiffCallback {
        int oldRowCount;
        final SparseIntArray oldPositionToItem = new SparseIntArray();
        final SparseIntArray newPositionToItem = new SparseIntArray();
        void fillPositions(SparseIntArray target) {
            target.map.clear();
            target.map.putAll(currentMap.map);
        }
    }
    static class UserConfig {
        long owner = 11;
        long getClientUserId() { return owner; }
    }
    static class ActionBar {
        boolean searching;
        boolean isSearchFieldVisible() { return searching; }
    }

    int currentAccount, rowCount = 20;
    long dialog = 42;
    UserConfig config = new UserConfig();
    long getDialogId() { return dialog; }
    UserConfig getUserConfig() { return config; }
    boolean isV2 = true;
    boolean isProfileV2User() { return isV2; }
    boolean openSimilar, openGifts, openCommonChats;
    int initialStoryAlbum=-1;
    static class ProfileTabMemory { static final String EXPLICIT_SCROLL="explicit"; }
    static class Bundle {
        boolean explicit;
        boolean getBoolean(String key,boolean fallback) { return explicit; }
    }
    Bundle arguments=new Bundle();
    int sharedMediaRow = -1;
    ActionBar actionBar = new ActionBar();
    boolean allowPullingDown;
    int rowsChanged;
    int getHeaderExtraHeight() { return 263; }
    void updateRowsIds() { rowsChanged++; }
    void scrollToSharedMedia() {
        if (sharedMediaRow >= 0) layoutManager.scrollToPositionWithOffset(sharedMediaRow, -listView.getPaddingTop());
    }
    RecyclerListView listView = new RecyclerListView();
    LayoutManager layoutManager = new LayoutManager(listView);
    Object fragmentView = new Object();
    SparseIntArray currentMap = new SparseIntArray();
    int asyncUpdates;
    void updateListAnimated(boolean updateOnlineCount, boolean tried) { asyncUpdates++; }

    int savedScrollPosition = -1, savedScrollOffset;
    boolean savedScrollToSharedMedia, profileV2MediaEntryConsumed;
    int profileV2ScrollAccount = -1;
    long profileV2ScrollOwner, profileV2ScrollDialog;

    static int checks;
    static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
        checks++;
    }
"""
runner = r"""
    void directEntry() { final boolean profileV2StoriesEntry = isExplicitProfileV2StoriesEntry(); ENTRY }
    boolean shouldForceMedia() { return FORCE; }
    void afterLayout() { AFTER_LAYOUT }
    void manualDrag() { USER_DRAG }
    void deferUpdate() {
        boolean updateOnlineCount = true;
        POST_BLOCK
    }
    void simulateRebuild(SparseIntArray newMap) {
        CAPTURE_SCOPE
        CAPTURE_REBUILD
        currentMap = newMap;
        listView = new RecyclerListView();
        layoutManager = new LayoutManager(listView);
        RESTORE_REBUILD
    }

    DiffCallback diff(int oldCount, int[][] oldRows, int[][] newRows) {
        DiffCallback d = new DiffCallback();
        d.oldRowCount = oldCount;
        for (int[] p : oldRows) d.oldPositionToItem.put(p[0], p[1]);
        for (int[] p : newRows) d.newPositionToItem.put(p[0], p[1]);
        return d;
    }

    static void testExplicitEntries() {
        for (int kind = 0; kind < 5; kind++) {
            ProfileMediaScrollCheck f = new ProfileMediaScrollCheck();
            f.refreshProfileV2ScrollScope();
            f.openSimilar = kind == 0; f.openGifts = kind == 1; f.openCommonChats = kind == 2;
            f.initialStoryAlbum = kind == 3 ? 7 : -1;
            f.arguments.explicit = kind == 4;
            f.sharedMediaRow = 8;
            check(f.isExplicitProfileV2StoriesEntry() == (kind >= 3), "story/post only explicit Stories startup");
            f.directEntry();
            check(f.savedScrollToSharedMedia && f.savedScrollPosition == 8 && f.savedScrollOffset == 0,
                    "one initial media request");
            check(f.shouldForceMedia() && f.layoutManager.position == 8, "initial media layout targets the row");
            View media = new View(8, 20, 720);
            f.listView.children.add(media);
            f.afterLayout();
            check(f.savedScrollToSharedMedia && !f.profileV2MediaEntryConsumed, "not consumed before pin");
            media.top = 0;
            f.afterLayout();
            check(!f.savedScrollToSharedMedia && f.profileV2MediaEntryConsumed, "pin consumes request");
            check(!f.shouldForceMedia(), "immutable launch flags no longer force later layout");
            check(!f.isExplicitProfileV2StoriesEntry(), "consumed entry cannot reselect Stories/album on rebuild");
            f.directEntry();
            check(!f.savedScrollToSharedMedia && f.rowsChanged == 1, "same view scope cannot rearm launch entry");
            media.position = 6; media.top = 15;
            f.saveScrollPosition();
            check(f.savedScrollPosition == 6 && f.savedScrollOffset == 15, "subsequent normal saves work");
        }
        ProfileMediaScrollCheck legacy = new ProfileMediaScrollCheck();
        legacy.isV2 = false; legacy.openSimilar = true; legacy.sharedMediaRow = 8;
        legacy.directEntry();
        legacy.listView.children.add(new View(8, 0, 700));
        legacy.afterLayout();
        check(legacy.savedScrollToSharedMedia && legacy.shouldForceMedia(), "legacy behavior unchanged");
    }

    static void testDelayedEntry() {
        ProfileMediaScrollCheck f = new ProfileMediaScrollCheck();
        f.refreshProfileV2ScrollScope(); f.openGifts = true;
        f.directEntry();
        check(f.savedScrollToSharedMedia && f.savedScrollPosition == -1 && !f.shouldForceMedia(), "missing initial media row stays pending");
        f.afterLayout();
        f.sharedMediaRow = 12;
        f.remapProfileV2ScrollAfterRows(f.diff(5, new int[][] {{1,1}}, new int[][] {{12,50}}));
        check(f.savedScrollPosition == 12 && f.savedScrollOffset == 0 && f.shouldForceMedia(), "late media uses actual new row");
        f.sharedMediaRow = 15;
        f.remapProfileV2ScrollAfterRows(f.diff(13, new int[][] {{12,50}}, new int[][] {{15,50}}));
        check(f.savedScrollPosition == 15, "pending media identity survives inserted rows");
        f.listView.children.add(new View(15, 0, 700));
        f.afterLayout();
        check(f.profileV2MediaEntryConsumed && !f.savedScrollToSharedMedia, "late media pins and consumes");

        ProfileMediaScrollCheck user = new ProfileMediaScrollCheck();
        user.refreshProfileV2ScrollScope(); user.openCommonChats = true; user.directEntry();
        user.manualDrag();
        check(user.profileV2MediaEntryConsumed && !user.savedScrollToSharedMedia && user.savedScrollPosition == -1,
                "manual scrolling cancels delayed jump");
        user.sharedMediaRow = 10;
        check(!user.shouldForceMedia(), "late data after user drag does not jump");
        user.actionBar.searching = true;
        check(user.shouldForceMedia(), "actual search can still pin media");

        for (int kind = 0; kind < 2; kind++) {
            ProfileMediaScrollCheck late = new ProfileMediaScrollCheck();
            late.refreshProfileV2ScrollScope();
            late.initialStoryAlbum = kind == 0 ? 15 : -1;
            late.arguments.explicit = kind == 1;
            late.directEntry();
            check(late.savedScrollToSharedMedia && late.savedScrollPosition == -1, "story/Posts waits for media data");
            late.manualDrag();
            late.sharedMediaRow = 8;
            late.directEntry();
            check(!late.shouldForceMedia() && late.rowsChanged == 1, "manual drag cancels pending deep-link repin");
            late.config.owner = 99;
            late.refreshProfileV2ScrollScope();
            check(late.isExplicitProfileV2StoriesEntry(), "new owner scope may process its own explicit request");
        }
        ProfileMediaScrollCheck legacy = new ProfileMediaScrollCheck();
        legacy.isV2=false;legacy.initialStoryAlbum=15;legacy.arguments.explicit=true;legacy.directEntry();
        check(!legacy.isExplicitProfileV2StoriesEntry()&&!legacy.savedScrollToSharedMedia,"legacy Story/Posts startup unchanged");
    }

    static void testRowIdentityAndOverscan() {
        ProfileMediaScrollCheck f = new ProfileMediaScrollCheck();
        f.refreshProfileV2ScrollScope();
        f.listView.children.add(new View(0,-95,-5)); // behind translucent header, not visible
        f.listView.children.add(new View(7,-10,50));
        f.listView.children.add(new View(8,50,130));
        f.saveScrollPosition();
        check(f.savedScrollPosition == 7 && f.savedScrollOffset == -10,
                "first visible row chosen instead of offscreen overscan");
        int[][] oldRows = {{0,11},{7,60},{8,61}}, movedRows = {{0,12},{10,60},{11,61}};
        f.rowCount = 15;
        f.remapProfileV2ScrollAfterRows(f.diff(10,oldRows,movedRows));
        check(f.savedScrollPosition == 10 && f.savedScrollOffset == -10,
                "insertions preserve logical row and pixel offset");
        f.saveScrollPosition();
        check(f.savedScrollPosition == 10, "second update before layout cannot recapture stale child");
        f.remapProfileV2ScrollAfterRows(f.diff(15,movedRows,new int[][] {{0,12},{3,61},{6,60}}));
        check(f.savedScrollPosition == 6 && f.savedScrollOffset == -10, "reorder preserves identity");
        f.remapProfileV2ScrollAfterRows(f.diff(15,new int[][] {{6,60},{9,61}},new int[][] {{4,61}}));
        check(f.savedScrollPosition == 4 && f.savedScrollOffset == -10, "removed anchor chooses next surviving row");
        f.savedScrollPosition = 8;
        f.remapProfileV2ScrollAfterRows(f.diff(15,new int[][] {{6,60},{8,61}},new int[][] {{2,60}}));
        check(f.savedScrollPosition == 2, "no next row uses prior surviving row");
        f.savedScrollPosition = 0;
        f.remapProfileV2ScrollAfterRows(f.diff(15,new int[][] {{0,11}},new int[][] {{0,12}}));
        check(f.savedScrollPosition == 0, "equivalent spacer identity remains first row");
        f.savedScrollPosition = 18; f.rowCount = 2;
        f.remapProfileV2ScrollAfterRows(f.diff(20,new int[][] {},new int[][] {}));
        check(f.savedScrollPosition == 1, "unknown/removed rows clamp to valid range");
        f.rowCount = 0;
        f.remapProfileV2ScrollAfterRows(f.diff(2,new int[][] {},new int[][] {}));
        check(f.savedScrollPosition == -1, "empty new list clears invalid anchor");

        ProfileMediaScrollCheck rest = new ProfileMediaScrollCheck();
        rest.refreshProfileV2ScrollScope();
        rest.listView.children.add(new View(0,300,310));
        rest.saveScrollPosition();
        check(rest.savedScrollOffset == 263 && rest.layoutManager.offset == 263 - rest.listView.getPaddingTop(),
                "first row request respects collapsed header limit");
        ProfileMediaScrollCheck legacy = new ProfileMediaScrollCheck();
        legacy.isV2 = false;
        legacy.listView.children.add(new View(0,-95,-5));
        legacy.listView.children.add(new View(7,-10,50));
        legacy.saveScrollPosition();
        check(legacy.savedScrollPosition == 0, "legacy anchor selection unchanged");
    }

    static void testRebuildAndScope() {
        ProfileMediaScrollCheck f = new ProfileMediaScrollCheck();
        f.refreshProfileV2ScrollScope(); f.openSimilar = true; f.sharedMediaRow = 8;
        f.directEntry();
        f.listView.children.add(new View(8,0,700));
        f.afterLayout();
        f.currentMap.put(0,11); f.currentMap.put(8,60);
        SparseIntArray replacement = new SparseIntArray();
        replacement.put(0,12); replacement.put(10,60);
        f.simulateRebuild(replacement);
        check(f.profileV2MediaEntryConsumed && !f.savedScrollToSharedMedia
                && f.savedScrollPosition == 10 && f.layoutManager.position == 10,
                "same profile rebuild preserves consumed launch and media identity");

        f.deferUpdate();
        RecyclerListView old = f.listView;
        f.currentAccount = 1;
        f.refreshProfileV2ScrollScope();
        old.runPosted();
        check(f.asyncUpdates == 0, "old scoped post ignored after account change");
        check(!f.profileV2MediaEntryConsumed && f.savedScrollPosition == -1 && f.savedScrollOffset == 0,
                "different account clears consumed and saved scroll");
        f.sharedMediaRow = 4;
        f.directEntry();
        check(f.savedScrollToSharedMedia && f.savedScrollPosition == 4, "new account can explicitly open media");
        f.afterLayout();
        f.config.owner = 99; // same account slot, different signed-in user
        f.refreshProfileV2ScrollScope();
        check(!f.savedScrollToSharedMedia && !f.profileV2MediaEntryConsumed && f.savedScrollPosition == -1,
                "account owner replacement invalidates pending scroll");
        f.directEntry();
        f.dialog = 84;
        f.refreshProfileV2ScrollScope();
        check(!f.savedScrollToSharedMedia && f.savedScrollPosition == -1, "different dialog never inherits anchor");

        f.deferUpdate();
        f.listView.runPosted();
        check(f.asyncUpdates == 1, "current scoped post still runs");
        f.deferUpdate();
        RecyclerListView oldView = f.listView;
        f.listView = new RecyclerListView();
        oldView.runPosted();
        check(f.asyncUpdates == 1, "old RecyclerView callbacks ignored after rebuild");
    }

    public static void main(String[] args) {
        testExplicitEntries();
        testDelayedEntry();
        testRowIdentityAndOverscan();
        testRebuildAndScope();
        System.out.println(checks + " real Profile V2 media entry and scroll-anchor assertions passed.");
    }
}
"""
runner = (runner.replace("ENTRY", entry).replace("FORCE", force)
          .replace("AFTER_LAYOUT", after_layout).replace("USER_DRAG", user_drag)
          .replace("POST_BLOCK", post_block).replace("CAPTURE_SCOPE", capture_scope)
          .replace("CAPTURE_REBUILD", capture_rebuild).replace("RESTORE_REBUILD", restore_rebuild))
with tempfile.TemporaryDirectory() as t:
    java = Path(t) / "ProfileMediaScrollCheck.java"
    java.write_text(fixture + production + "\n" + runner)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", t, str(java)], check=True)
    subprocess.run(["java", "-cp", t, "ProfileMediaScrollCheck"], check=True)
