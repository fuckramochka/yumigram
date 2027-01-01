#!/usr/bin/env python3
"""Exercise exact MusicLibraryDialog methods with synthetic Android views/queues.
No Android rendering, actual executor scheduling, account data, or APK is involved."""
from pathlib import Path
import re, subprocess, tempfile
root = Path(__file__).resolve().parents[2]
music = root / "TMessagesProj/src/main/java/org/telegram/ui/music"
dialog = (music / "MusicLibraryDialog.java").read_text()
controller = (music / "MusicLibraryController.java").read_text()

def method(src, signature):
    start = src.index(signature)
    end = src.index("{", start) + 1
    depth = 1
    while depth:
        depth += (src[end] == "{") - (src[end] == "}")
        end += 1
    return src[start:end]

methods = [
    "protected void onStart()", "protected void onStop()", "public void didReceivedNotification(",
    "private boolean ownerActive()", "private void load(", "private static void deliverLoad(",
    "private void onLoaded(", "private void showLoadedEmptyMessage()", "private String album(",
    "private void scheduleFilter(", "private void filter()", "private static void deliverProjection(",
    "private void acceptProjection(", "private void applyRows(", "private void playVisible(",
    "private void onRowClick(",
]
assert 'if (useProjectionWorker && (projectionPending || !ownerActive())) return;' in method(dialog, "private void onRowLongClick(")
assert 'scheduleFilter(s);' in dialog
flag_assignments = "\n".join(re.search(r"(?m)^\s*" + name + r" = [^;]+;", dialog).group(0)
    for name in ("useProjectionWorker", "useRustProjection"))
assert 'useProjectionWorker = BuildConfig.YUMI_CORE_QA_EXPERIMENT' in flag_assignments
assert 'lib.prefs.getBoolean("rust_music_projection_worker", true)' in flag_assignments
assert 'useRustProjection = useProjectionWorker && BuildConfig.YUMI_CORE_QA_EXPERIMENT' in dialog
assert 'lib.prefs.getBoolean("rust_music_projection_native", true)' in dialog
assert 'MusicLibraryFilter.projectLegacy(indexedSongs' in method(dialog, "private void filter()")
# Worker delivery has no strong captured outer 'this' and no dialog/view passed as Request input.
assert 'result -> deliverProjection(reference, result)' in method(dialog, "protected void onStart()")
assert 'result -> deliverLoad(reference, sequence, result)' in method(dialog, "private void load(")
java = r'''
package org.telegram.ui.music;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;

class Looper {
    static boolean main = true;
    static final Looper UI = new Looper(), WORK = new Looper();
    static Looper myLooper() { return main ? UI : WORK; }
    static Looper getMainLooper() { return UI; }
    static void assertMain() { if (!main) throw new AssertionError("Android access from worker"); }
}
class AndroidUtilities {
    static final ArrayDeque<Runnable> pending = new ArrayDeque<>();
    static void runOnUIThread(Runnable r) { pending.addLast(r); }
    static void drain() { Looper.assertMain(); while (!pending.isEmpty()) pending.removeFirst().run(); }
}
class TestExecutor extends AbstractExecutorService {
    final ArrayDeque<Runnable> pending = new ArrayDeque<>();
    boolean closed, reject;
    public void execute(Runnable r) {
        if (closed || reject) throw new RejectedExecutionException();
        pending.addLast(r);
    }
    public void shutdown() { closed = true; }
    public List<Runnable> shutdownNow() { closed = true; var copy = List.copyOf(pending); pending.clear(); return copy; }
    public boolean isShutdown() { return closed; }
    public boolean isTerminated() { return closed && pending.isEmpty(); }
    public boolean awaitTermination(long time, TimeUnit unit) { return isTerminated(); }
    void drain() {
        boolean last = Looper.main;
        Looper.main = false;
        try { while (!pending.isEmpty()) pending.removeFirst().run(); } finally { Looper.main = last; }
    }
}
class Executors {
    static TestExecutor last;
    static ExecutorService newSingleThreadExecutor() { return last = new TestExecutor(); }
}
class View {
    static final int VISIBLE = 0, GONE = 8;
    int visibility;
    Runnable callback;
    void setVisibility(int value) { Looper.assertMain(); visibility = value; }
    void removeCallbacks(Runnable r) { Looper.assertMain(); if (callback == r) callback = null; }
    void postDelayed(Runnable r, int time) { Looper.assertMain(); callback = r; }
    void runCallback() { Looper.assertMain(); Runnable r = callback; callback = null; if (r != null) r.run(); }
}
class TextView extends View {
    String text = "";
    void setText(String text) { Looper.assertMain(); this.text = text; }
    CharSequence getText() { Looper.assertMain(); return text; }
}
class TextUtils { static boolean equals(String a, String b) { return Objects.equals(a,b); } }
class Dialog {
    protected void onStart() {}
    protected void onStop() {}
    void dismiss() { onStop(); }
}
class MessageObject {
    final int currentAccount, id;
    final long dialog;
    final String title, author;
    boolean mediaExists;
    float audioProgress;
    MessageObject(int account, long dialog, int id, String title, String author, boolean downloaded) {
        this.currentAccount = account; this.dialog = dialog; this.id = id; this.title = title; this.author = author;
        mediaExists = downloaded;
    }
    int getId() { Looper.assertMain(); return id; }
    long getDialogId() { Looper.assertMain(); return dialog; }
    String getMusicTitle() { Looper.assertMain(); return title; }
    String getMusicAuthor() { Looper.assertMain(); return author; }
}
class UserConfig {
    static final UserConfig[] USERS = {new UserConfig(0), new UserConfig(11), new UserConfig(22)};
    static int selectedAccount = 1;
    long id;
    UserConfig(long id) { this.id = id; }
    static UserConfig getInstance(int slot) { Looper.assertMain(); return USERS[slot]; }
    long getClientUserId() { return id; }
}
class BuildConfig { static boolean YUMI_CORE_QA_EXPERIMENT; }
class MusicLibraryController {
    static final MusicLibraryController[] INSTANCES = new MusicLibraryController[3];
    final int account; final long user;
    final ArrayList<Callback> callbacks = new ArrayList<>();
    ArrayList<MessageObject> inline;
    MusicLibraryController(int account, long user) { this.account=account; this.user=user; INSTANCES[account]=this; }
    static String key(MessageObject m) { return ""+m.getDialogId()+":"+m.getId(); }
    static class Prefs {
        final Map<String,Boolean> flags = new HashMap<>();
        int boolReads;
        String getString(String key, String fallback) { Looper.assertMain(); return fallback; }
        boolean getBoolean(String key, boolean fallback) {
            Looper.assertMain(); boolReads++; return flags.getOrDefault(key, fallback);
        }
    }
    final Prefs prefs = new Prefs();
    interface Callback { void loaded(ArrayList<MessageObject> result); }
    void load(String name, Callback callback) {
        Looper.assertMain();
        if (inline != null) callback.loaded(inline);
        else callbacks.add(callback);
    }
    void finish(int i, ArrayList<MessageObject> result, boolean background) {
        boolean previous = Looper.main;
        Looper.main = !background;
        try { callbacks.get(i).loaded(result); } finally { Looper.main = previous; }
    }
    OWNER_METHOD
}
class NotificationCenter {
    static final int activeAccountChanged=1, appDidLogout=2, messagePlayingDidStart=3, messagePlayingPlayStateChanged=4,
        messagePlayingProgressDidChanged=5, messagePlayingDidReset=6;
    static final NotificationCenter global = new NotificationCenter();
    static final NotificationCenter[] accounts = {new NotificationCenter(), new NotificationCenter(), new NotificationCenter()};
    final Set<Integer> events = new HashSet<>();
    static NotificationCenter getGlobalInstance() { return global; }
    static NotificationCenter getInstance(int account) { return accounts[account]; }
    void addObserver(Object o, int id) { Looper.assertMain(); events.add(id); }
    void removeObserver(Object o, int id) { Looper.assertMain(); events.remove(id); }
}
class MediaController {
    static final MediaController MC = new MediaController();
    int plays;
    static MediaController getInstance() { return MC; }
    MessageObject getPlayingMessageObject() { return null; }
    void setPlaybackOrderType(int type) {}
    void playMusicQueue(ArrayList<MessageObject> rows, MessageObject song, boolean flag) { Looper.assertMain(); plays++; }
}
class SharedConfig { static boolean shuffleMusic; }
class YumiMusicPlayer { static YumiMusicPlayer open(Object a, Object b) { return new YumiMusicPlayer(); } void show() {} }
class DiffUtil {
    static abstract class Callback {
        public abstract int getOldListSize();
        public abstract int getNewListSize();
        public abstract boolean areItemsTheSame(int o,int n);
        public abstract boolean areContentsTheSame(int o,int n);
    }
    static class DiffResult { void dispatchUpdatesTo(Object adapter) { Looper.assertMain(); } }
    static DiffResult calculateDiff(Callback callback, boolean moved) {
        Looper.assertMain();
        for (int i = 0; i < Math.min(callback.getOldListSize(),callback.getNewListSize()); i++) {
            callback.areItemsTheSame(i,i); callback.areContentsTheSame(i,i);
        }
        return new DiffResult();
    }
}
public final class MusicProjectionDialogAudit extends Dialog {
    final MusicLibraryController lib;
    final boolean useProjectionWorker;
    final boolean useRustProjection;
    final MusicLibraryFilter.Loads loads = new MusicLibraryFilter.Loads();
    final MusicLibraryProjection.Gate projectionGate = new MusicLibraryProjection.Gate();
    ExecutorService projectionExecutor;
    MusicLibraryProjection.Worker projectionWorker;
    List<MessageObject> projectionSongs = Collections.emptyList();
    MusicLibraryProjection.Corpus projectionCorpus;
    long loadSequence;
    int selectedAccountAtStart;
    boolean projectionPending;
    List<MusicLibraryFilter.Entry<MessageObject>> indexedSongs = Collections.emptyList();
    final ArrayList<MusicLibraryFilter.Row<MessageObject>> visibleRows = new ArrayList<>();
    final View filterHost = new View(), clearSearch = new View(), quickActions = new View();
    final TextView search = new TextView(), heading = new TextView(), empty = new TextView(), countLabel = new TextView();
    final Runnable filterRunnable = this::filter;
    final Adapter adapter = new Adapter();
    final Object activity = new Object();
    boolean fromPlayer = true;
    int category, selectedTab;
    String list, group;
    MusicProjectionDialogAudit(MusicLibraryController lib, boolean enabled) { this.lib = lib; useProjectionWorker=enabled; useRustProjection=enabled; }
    String tr(String uk, String ru, String en) { return en; }
    void updateNowPlayingBar() { Looper.assertMain(); }
    void updateMiniProgress(float progress) { Looper.assertMain(); }
    void selectTabVisual(int index) { Looper.assertMain(); selectedTab=index; }
    static class Adapter { void notifyDataSetChanged() { Looper.assertMain(); } }
    METHODS

    static boolean[] evaluateFlags(MusicLibraryController lib) {
        boolean useProjectionWorker;
        boolean useRustProjection;
        FLAG_ASSIGNMENTS
        return new boolean[]{useProjectionWorker,useRustProjection};
    }
    static int assertions;
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); assertions++; }
    void query(String q) { search.setText(q); scheduleFilter(q); }
    static ArrayList<MessageObject> data(int owner) {
        return new ArrayList<>(List.of(new MessageObject(owner,5,1,"Alpha","A",true),
                new MessageObject(owner,6,1,"Beta","B",false),
                new MessageObject(owner,5,3,"Gamma","A",true)));
    }
    static void checkRows(MusicProjectionDialogAudit d, MessageObject... songs) {
        check(d.visibleRows.size() == songs.length, "visible count");
        for (int i = 0; i < songs.length; i++) check(d.visibleRows.get(i).song == songs[i], "visible identity");
    }
    static Object inspect(Object value, String field) {
        try {
            var f = value.getClass().getDeclaredField(field);
            f.setAccessible(true);
            return f.get(value);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    static void tick() { if (Executors.last != null) Executors.last.drain(); AndroidUtilities.drain(); }
    public static void main(String[] args) {
        UserConfig.selectedAccount = 1;
        var old = new MusicLibraryController(2,22); // cross-account playback window allowed while slot 1 selected
        for (boolean build : new boolean[]{false,true}) {
            for (boolean worker : new boolean[]{false,true}) {
                for (boolean nativeFlag : new boolean[]{false,true}) {
                    BuildConfig.YUMI_CORE_QA_EXPERIMENT=build;
                    old.prefs.flags.put("rust_music_projection_worker",worker);
                    old.prefs.flags.put("rust_music_projection_native",nativeFlag);
                    old.prefs.boolReads=0;
                    boolean[] result=evaluateFlags(old);
                    check(result[0]==(build&&worker) && result[1]==(build&&worker&&nativeFlag), "strict QA/rollback flag truth table");
                    check(build || old.prefs.boolReads==0, "ordinary rollback ignores retained QA prefs");
                }
            }
        }
        old.prefs.flags.clear();
        BuildConfig.YUMI_CORE_QA_EXPERIMENT=true;
        check(Arrays.equals(evaluateFlags(old),new boolean[]{true,true}), "qualification default enables both");
        BuildConfig.YUMI_CORE_QA_EXPERIMENT=false;
        check(Arrays.equals(evaluateFlags(old),new boolean[]{false,false}), "ordinary default disables both");
        var tracks = data(2);
        old.inline = tracks;
        var legacy = new MusicProjectionDialogAudit(old,false);
        legacy.onStart();
        checkRows(legacy, tracks.get(0), tracks.get(1), tracks.get(2));
        check(legacy.countLabel.text.equals("3 tracks") && !legacy.projectionPending, "warm default path");
        check(!NotificationCenter.global.events.contains(NotificationCenter.activeAccountChanged), "default no new global subscription");
        legacy.query("Beta");
        checkRows(legacy, tracks.get(0), tracks.get(1), tracks.get(2));
        legacy.filterHost.runCallback();
        checkRows(legacy, tracks.get(1));
        legacy.query("");
        legacy.category=MusicLibraryFilter.ARTISTS; legacy.load(null);
        check(legacy.visibleRows.size()==2 && legacy.visibleRows.get(0).groupName.equals("A") &&
                legacy.visibleRows.get(0).groupCount==2, "synchronous legacy grouping");
        legacy.load("list/Choice");
        check(legacy.category==0 && legacy.selectedTab==-1, "legacy playlist resets category");
        checkRows(legacy, tracks.get(0), tracks.get(1), tracks.get(2));
        legacy.onStop();

        var lib = new MusicLibraryController(1,11);
        tracks=data(1);
        var candidate = new MusicProjectionDialogAudit(lib,true);
        candidate.onStart();
        checkRows(candidate);
        check(candidate.empty.text.equals("Loading…"), "loading before delivery");
        check(NotificationCenter.global.events.contains(NotificationCenter.activeAccountChanged), "candidate fences account switch");
        lib.finish(0,tracks,true); // unexpected background controller callback
        check(candidate.projectionCorpus==null && AndroidUtilities.pending.size()==1, "normalize to UI owner");
        AndroidUtilities.drain();
        check(candidate.projectionPending && candidate.empty.text.equals("Loading…"), "still loading until worker result");
        checkRows(candidate);
        tick();
        checkRows(candidate,tracks.get(0),tracks.get(1),tracks.get(2));
        check(!candidate.projectionPending && candidate.countLabel.text.equals("3 tracks"), "UI applies exact rows");

        candidate.query("Al"); candidate.filterHost.runCallback();
        Executors.last.drain(); // result queued, not yet applied
        candidate.query("Beta");  // invalidates immediately on text change, even while debounce pending
        check(inspect(candidate.projectionWorker, "ready") == null, "text input releases ready result before debounce");
        check(inspect(candidate.projectionWorker, "index") != null, "text input retains same corpus index");
        AndroidUtilities.drain();
        checkRows(candidate,tracks.get(0),tracks.get(1),tracks.get(2));
        check(candidate.projectionPending, "old visible rows cannot be acted on while query pending");
        int plays=MediaController.MC.plays;
        candidate.playVisible(false); candidate.onRowClick(0);
        check(MediaController.MC.plays==plays, "stale click and queue rejected");
        candidate.filterHost.runCallback();
        tick();
        checkRows(candidate,tracks.get(1));

        candidate.query("");
        candidate.category=MusicLibraryFilter.ARTISTS; candidate.load(null);
        check(inspect(candidate.projectionWorker, "index") == null, "new list drops old index before controller reload");
        checkRows(candidate);
        candidate.category=MusicLibraryFilter.DOWNLOADS; candidate.load(null);
        lib.finish(1,tracks,false); // stale Artists load
        check(candidate.projectionCorpus==null,"stale category load rejected");
        lib.finish(2,tracks,false);
        check(candidate.projectionCorpus.category()==3,"latest downloads corpus");
        tick();
        checkRows(candidate,tracks.get(0),tracks.get(2));
        tracks.get(1).mediaExists=true;
        candidate.filter();
        tick();
        checkRows(candidate,tracks.get(0),tracks.get(1),tracks.get(2)); // fresh flags each request

        candidate.category=MusicLibraryFilter.ARTISTS; candidate.load(null);
        lib.finish(3,tracks,false);
        check(inspect(inspect(candidate.projectionWorker, "pending"), "downloaded") == null,
                "actual group-header projection does not capture download flags");
        tick();
        check(candidate.visibleRows.get(0).groupName.equals("A") && candidate.visibleRows.get(0).groupCount==2, "worker grouping");
        candidate.onRowClick(0);
        check(candidate.projectionPending && candidate.group.equals("A"), "enter group");
        check(((boolean[]) inspect(inspect(candidate.projectionWorker, "pending"), "downloaded")).length == tracks.size(),
                "actual group child captures fresh per-track download flags");
        tick();
        checkRows(candidate,tracks.get(0),tracks.get(2));
        candidate.load("list/Choice");
        lib.finish(4,tracks,false);
        Executors.last.reject=true;
        tick();
        // The submission already accepted; emulate the next rejected query once the queue is empty.
        candidate.query("Beta"); candidate.filterHost.runCallback();
        checkRows(candidate,tracks.get(1));
        check(!candidate.projectionPending,"immediate Java fallback on executor rejection");
        Executors.last.reject=false;

        candidate.query(""); candidate.filterHost.runCallback();
        Executors.last.drain(); // old result queued, owner changes before delivery
        UserConfig.selectedAccount=2;
        AndroidUtilities.drain();
        checkRows(candidate,tracks.get(1));
        candidate.didReceivedNotification(NotificationCenter.activeAccountChanged,0);
        check(candidate.projectionWorker==null && !NotificationCenter.global.events.contains(NotificationCenter.activeAccountChanged), "switch retires worker/listener");
        UserConfig.selectedAccount=1;
        candidate.onStart();
        lib.finish(5,tracks,false);
        tick();
        checkRows(candidate,tracks.get(0),tracks.get(1),tracks.get(2));
        candidate.query("Alpha"); candidate.filterHost.runCallback(); Executors.last.drain();
        UserConfig.USERS[1].id=99;
        new MusicLibraryController(1,99); // same slot, different account owner
        AndroidUtilities.drain();
        checkRows(candidate,tracks.get(0),tracks.get(1),tracks.get(2));
        candidate.onStop();
        lib.finish(5,tracks,true);
        AndroidUtilities.drain();
        check(candidate.projectionCorpus==null && candidate.projectionWorker==null,"old callbacks after stop cannot capture data");
        System.out.println("PASS "+assertions+" exact dialog worker/default lifecycle assertions (synthetic Android/executors)");
    }
}
'''
java = java.replace("FLAG_ASSIGNMENTS", flag_assignments)
java = java.replace("OWNER_METHOD", method(controller, "static synchronized boolean isCurrent(MusicLibraryController library)"))
java = java.replace("METHODS", "\n".join(method(dialog, sig) for sig in methods).replace("MusicLibraryDialog", "MusicProjectionDialogAudit"))
with tempfile.TemporaryDirectory() as temp:
    source = Path(temp) / "MusicProjectionDialogAudit.java"
    source.write_text(java)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-source","17","-target","17","-Xlint:-options",
                    "-d", temp, str(music/"MusicLibraryFilter.java"), str(music/"MusicLibraryProjection.java"),
                    str(music/"MusicLibraryOwner.java"), str(source)],check=True)
    subprocess.run(["java","-cp",temp,"org.telegram.ui.music.MusicProjectionDialogAudit"],check=True)
