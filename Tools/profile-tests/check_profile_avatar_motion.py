#!/usr/bin/env python3
"""Replay ProfileActivity's real avatar callbacks against deterministic animator/view fixtures.

Android ValueAnimator calls both cancel and end listeners on cancel. The fake animator
reproduces those callbacks, including an immediate end at start (zero duration).
This is a host regression, not an emulator or signed-in PhotoViewer test.
"""
from pathlib import Path
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java").read_text()
assert "private RecyclerListView listView;" in source and "final ClippedListView capturedList = listView;" not in source


def extract(signature):
    start = source.index(signature)
    brace = source.index("{", start)
    level = 0
    for end in range(brace, len(source)):
        if source[end] == "{":
            level += 1
        elif source[end] == "}":
            level -= 1
            if level == 0:
                return source[start:end + 1]
    raise AssertionError("Missing method end: " + signature)


# Ensure the real activity wires view-lifetime disposal before the underlying view changes.
for signature, endpoint in (
    ("public void clearViews()", "super.clearViews();"),
    ("public void onFragmentDestroy()", "super.onFragmentDestroy();"),
    ("public View createView(Context context)", "Theme.createProfileResources(context);"),
):
    body = extract(signature)
    assert body.index("disposeAvatarExpandAnimator();") < body.index(endpoint), signature
create_view = extract("public View createView(Context context)")
assert create_view.index("expandAnimator = ValueAnimator.ofFloat(0f, 1f);") < create_view.index("needLayout(false);")

# Run the same listener setup and visible-state ordering as the expansion/collapse code.
runs = source.split("final long avatarExpandRun = beginAvatarExpandTransition();")
assert len(runs) == 3
expand_seq, collapse_seq = runs[1], runs[2]
expand_listener = re.search(r"expandAnimator\.addListener\(avatarExpandListener\(avatarExpandRun, true\)\);", expand_seq).group()
expand_start = re.search(
    r"avatarsViewPager\.setAlpha\(0f\);\s*avatarsViewPager\.setVisibility\(View\.VISIBLE\);\s*expandAnimator\.start\(\);",
    expand_seq,
).group()
collapse_listener = re.search(r"expandAnimator\.addListener\(avatarExpandListener\(avatarExpandRun, false\)\);", collapse_seq).group()
collapse_start = re.search(
    r"avatarImage\.setForegroundAlpha\(1f\);\s*avatarContainer\.setVisibility\(View\.VISIBLE\);\s*avatarsViewPager\.setAlpha\(0f\);\s*expandAnimator\.start\(\);",
    collapse_seq,
).group()

production = "\n".join(extract(signature) for signature in (
    "private void releaseAvatarExpansionScrollLock()",
    "private long beginAvatarExpandTransition()",
    "private boolean isCurrentAvatarExpandTransition(",
    "private AnimatorListenerAdapter avatarExpandListener(",
    "private void disposeAvatarExpandAnimator()",
    "private void collapseAvatarInstant()",
    "private boolean expandAvatar()",
    "private void smoothProfileV2PhotoScroll(int distance)",
    "private void requestAvatarRelayoutAfterTransition()",
))
assert source.count("requestAvatarRelayoutAfterTransition();") == 1

fixtures = r"""
import java.util.ArrayList;
import java.util.HashMap;

public final class ProfileAvatarMotionCheck {
    static class Animator {
        interface AnimatorListener {
            default void onAnimationStart(Animator a) {}
            default void onAnimationCancel(Animator a) {}
            default void onAnimationEnd(Animator a) {}
        }
        final ArrayList<AnimatorListener> listeners = new ArrayList<>();
        boolean running, immediate;
        int updateListeners = 1;
        void addListener(AnimatorListener l) { listeners.add(l); }
        void removeListener(AnimatorListener l) { listeners.remove(l); }
        void removeAllListeners() { listeners.clear(); }
        void removeAllUpdateListeners() { updateListeners = 0; }
        boolean isRunning() { return running; }
        void start() {
            running = true;
            for (AnimatorListener l : new ArrayList<>(listeners)) l.onAnimationStart(this);
            if (immediate) finish();
        }
        void finish() {
            if (!running) return;
            running = false;
            for (AnimatorListener l : new ArrayList<>(listeners)) l.onAnimationEnd(this);
        }
        void cancel() {
            if (!running) return;
            for (AnimatorListener l : new ArrayList<>(listeners)) l.onAnimationCancel(this);
            finish();
        }
    }
    static class ValueAnimator extends Animator {}
    static class AnimatorListenerAdapter implements Animator.AnimatorListener {}
    static class View {
        static final int VISIBLE = 0, GONE = 8;
        int visibility = VISIBLE, background, top;
        float alpha = 1f;
        void setVisibility(int v) { visibility = v; }
        void setBackgroundColor(int color) { background = color; }
        void setAlpha(float a) { alpha = a; }
        int getTop() { return top; }
    }
    static class Carousel extends View {
        int resets;
        void setAnimatedFileMaybe(Object animation) {}
        void resetCurrentItem() { resets++; }
    }
    static class AvatarImage extends View {
        static class Receiver {
            boolean hasNotThumb() { return true; }
            Object getAnimation() { return null; }
        }
        final Receiver receiver = new Receiver();
        int clearCount;
        Receiver getImageReceiver() { return receiver; }
        void clearForeground() { clearCount++; }
        void setForegroundAlpha(float alpha) {}
    }
    static class RecyclerView {
        static class ViewHolder { int getAdapterPosition() { return 0; } }
    }
    static class RecyclerListView extends View {
        boolean canStopFlinger = true;
        final ArrayList<View> children = new ArrayList<>();
        final ArrayList<Runnable> posted = new ArrayList<>();
        int scrolls;
        int scrollDuration = -1;
        int getChildCount() { return children.size(); }
        View getChildAt(int i) { return children.get(i); }
        int getChildAdapterPosition(View v) { return children.indexOf(v); }
        RecyclerView.ViewHolder findContainingViewHolder(View v) { return new RecyclerView.ViewHolder(); }
        int getPaddingTop() { return 400; }
        void smoothScrollBy(int x, int y, Object interpolator) { scrolls++; scrollDuration = -1; }
        void smoothScrollBy(int x, int y, int duration, Object interpolator) { scrolls++; scrollDuration = duration; }
        void post(Runnable r) { posted.add(r); }
        void runPosted() { for (Runnable r : new ArrayList<>(posted)) r.run(); posted.clear(); }
    }
    static class LayoutManager { void scrollToPositionWithOffset(int p, int o) {} }
    static class GlassEngine { int invalidations; void invalidate() { invalidations++; } }
    static class ActionBar {
        int selector;
        void setItemsBackgroundColor(int color, boolean b) { selector = color; }
        int getMeasuredHeight() { return 56; }
    }
    static class Theme {
        static final int ACTION_BAR_WHITE_SELECTOR_COLOR = 11;
        static final int key_avatar_actionBarSelectorBlue = 22;
    }
    static class Color { static final int BLACK = 33; }
    static class AndroidUtilities {
        static boolean isTablet() { return false; }
        static boolean isAccessibilityScreenReaderEnabled() { return false; }
    }
    static class CubicBezierInterpolator { static final Object EASE_OUT_QUINT = new Object(); }

    ValueAnimator expandAnimator = new ValueAnimator();
    long avatarExpandGeneration, avatarRelayoutGeneration = -1;
    int avatarExpandViewGeneration;
    RecyclerListView profileV2PhotoFitCollapsePending;
    View fragmentView = new View(), avatarContainer = new View(), topView = new View();
    AvatarImage avatarImage = new AvatarImage();
    Carousel avatarsViewPager = new Carousel();
    RecyclerListView listView = new RecyclerListView();
    LayoutManager layoutManager = new LayoutManager();
    GlassEngine glassEngine = new GlassEngine();
    ActionBar actionBar = new ActionBar();
    HashMap<Integer, Integer> positionToOffset = new HashMap<>();
    boolean justFullyExpanded, isPulledDown, doNotSetForeground, openingAvatar, ignoreScrollOnFullExpand,
            allowPullingDown, hasMainTabs, isInLandscapeMode;
    Object peerColor;
    float currentExpandAnimatorValue;
    float[] expandAnimatorValues = {0f, 1f};
    int storyUpdates, foregroundUpdates, layoutCalls, progressCalls;
    void setForegroundImage(boolean b) { foregroundUpdates++; }
    int getThemedColor(int key) { return key; }
    void updateStoriesViewBounds(boolean b) { storyUpdates++; }
    void needLayout(boolean animated) { layoutCalls++; }
    void setAvatarExpandProgress(float progress) { progressCalls++; }
    int getHeaderExtraHeight() { return 263; }
    // The real fit helper and all entry routes have their own production fixture.
    // Drive only the result here to check interaction with the motion flags.
    boolean photoFits = true;
    boolean canFitProfileV2ExpandedPhoto() { return photoFits; }
    // Reduction policy itself is replayed in check_profile_reduced_photo_motion.py.
    boolean reducedMotion;
    boolean usesReducedProfileV2Motion() { return reducedMotion; }

    static int checks;
    static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        checks++;
    }
"""
runner = r"""
    void startExpand(boolean immediate) {
        isPulledDown = true;
        final long avatarExpandRun = beginAvatarExpandTransition();
        expandAnimatorValues[1] = 1f;
        expandAnimator.immediate = immediate;
        EXPAND_LISTENER
        justFullyExpanded = true;
        listView.canStopFlinger = false;
        EXPAND_START
    }
    void startCollapse(boolean immediate) {
        isPulledDown = false;
        final long avatarExpandRun = beginAvatarExpandTransition();
        expandAnimatorValues[1] = 0f;
        expandAnimator.immediate = immediate;
        COLLAPSE_LISTENER
        COLLAPSE_START
    }
    void checkExpanded(String label) {
        check(avatarContainer.visibility == View.GONE, label + ": avatar hidden");
        check(avatarsViewPager.visibility == View.VISIBLE && avatarsViewPager.alpha == 1f,
                label + ": gallery visible and opaque");
        check(!justFullyExpanded && listView.canStopFlinger, label + ": scroll unlocked");
    }
    void checkCollapsed(String label) {
        check(avatarContainer.visibility == View.VISIBLE, label + ": avatar visible");
        check(avatarsViewPager.visibility == View.GONE && avatarsViewPager.alpha == 1f,
                label + ": gallery hidden and reset");
        check(!justFullyExpanded && listView.canStopFlinger, label + ": scroll unlocked");
    }
    static void testEndAndImmediate() {
        for (boolean immediate : new boolean[] {false, true}) {
            ProfileAvatarMotionCheck f = new ProfileAvatarMotionCheck();
            f.startExpand(immediate);
            if (!immediate) {
                check(f.avatarsViewPager.alpha == 0f, "initial fade state");
                f.expandAnimator.finish();
            }
            f.checkExpanded("expand");
            check(f.avatarImage.clearCount == 1, "one expand cleanup");
            f.startCollapse(immediate);
            if (!immediate) f.expandAnimator.finish();
            f.checkCollapsed("collapse");
            check(f.avatarImage.clearCount == 2 && f.storyUpdates == 2, "one collapse cleanup");
            check(f.expandAnimator.listeners.isEmpty(), "terminal listeners removed");
        }
    }
    static void testReverse() {
        ProfileAvatarMotionCheck f = new ProfileAvatarMotionCheck();
        f.startExpand(false);
        Animator.AnimatorListener staleExpand = f.expandAnimator.listeners.get(0);
        f.doNotSetForeground = true;
        f.startCollapse(false); // Android invokes old cancel + end during begin.
        check(f.topView.background != Color.BLACK, "cancelled expansion never applies black endpoint");
        check(f.avatarImage.clearCount == 0 && f.doNotSetForeground, "cancelled expansion does not clear foreground");
        check(f.avatarContainer.visibility == View.VISIBLE, "reverse keeps avatar visible");
        Animator.AnimatorListener staleCollapse = f.expandAnimator.listeners.get(0);
        f.startExpand(false);
        check(f.avatarsViewPager.visibility == View.VISIBLE && f.avatarsViewPager.alpha == 0f,
                "new expansion starts from visible transparent gallery");
        staleExpand.onAnimationEnd(f.expandAnimator);
        staleCollapse.onAnimationEnd(f.expandAnimator);
        check(f.justFullyExpanded && !f.listView.canStopFlinger, "stale callback can't unlock new scroll");
        check(f.avatarsViewPager.visibility == View.VISIBLE && f.avatarsViewPager.alpha == 0f,
                "old end callbacks can't change new gallery");
        check(f.avatarImage.clearCount == 0, "old generations can't clear foreground");
        f.expandAnimator.finish();
        f.checkExpanded("rapidly reversed expansion");
        check(f.avatarImage.clearCount == 1 && f.storyUpdates == 1, "only final generation cleans up");
    }
    static void testRebuild() {
        ProfileAvatarMotionCheck f = new ProfileAvatarMotionCheck();
        f.startExpand(false);
        ValueAnimator old = f.expandAnimator;
        Animator.AnimatorListener oldListener = old.listeners.get(0);
        f.openingAvatar = f.ignoreScrollOnFullExpand = true;
        f.disposeAvatarExpandAnimator();
        check(!old.running && old.listeners.isEmpty() && old.updateListeners == 0, "dispose cancels and removes all callbacks");
        check(f.avatarImage.clearCount == 0 && f.storyUpdates == 0, "dispose doesn't render old endpoint");
        check(!f.justFullyExpanded && f.listView.canStopFlinger, "dispose unlocks old list");
        check(!f.openingAvatar && !f.ignoreScrollOnFullExpand, "dispose resets transient gestures");
        f.expandAnimator = new ValueAnimator();
        f.avatarImage = new AvatarImage();
        f.avatarsViewPager = new Carousel();
        f.startCollapse(false);
        oldListener.onAnimationEnd(old);
        check(f.avatarImage.clearCount == 0 && f.avatarsViewPager.alpha == 0f, "old view callbacks ignore replacement");
        f.expandAnimator.finish();
        f.checkCollapsed("new view");
    }
    static void testPostedCollapseAndMissingRow() {
        ProfileAvatarMotionCheck f = new ProfileAvatarMotionCheck();
        f.currentExpandAnimatorValue = 1f;
        f.allowPullingDown = true;
        f.collapseAvatarInstant();
        RecyclerListView oldList = f.listView;
        f.disposeAvatarExpandAnimator();
        f.listView = new RecyclerListView();
        oldList.runPosted();
        check(f.layoutCalls == 0 && f.progressCalls == 0, "old posted collapse cannot mutate new view");
        f.collapseAvatarInstant();
        f.listView.runPosted();
        check(f.layoutCalls == 1 && f.progressCalls == 1, "current posted collapse works");
        f.allowPullingDown = false;
        check(!f.expandAvatar() && !f.openingAvatar && !f.allowPullingDown, "missing header row keeps gesture state unchanged");
        f.listView.children.add(new View());
        check(!f.expandAvatar() && !f.openingAvatar && !f.allowPullingDown, "missing row offset keeps gesture state unchanged");
        f.positionToOffset.put(0, 0);
        f.photoFits = false;
        check(!f.expandAvatar() && !f.openingAvatar && !f.allowPullingDown
                && f.listView.scrolls == 0, "short viewport cannot start or lock expansion");
        f.photoFits = true;
        check(f.expandAvatar() && f.openingAvatar && f.allowPullingDown && f.listView.scrolls == 1, "valid header expansion works");
        check(f.listView.scrollDuration == -1, "normal entry uses ordinary flinger duration");
        f.reducedMotion = true;
        check(f.expandAvatar() && f.listView.scrolls == 2 && f.listView.scrollDuration == 1,
                "reduced entry uses a positive 1ms scroll through the actual dispatcher");
    }
    static void testResetListener() {
        ProfileAvatarMotionCheck f = new ProfileAvatarMotionCheck();
        f.startExpand(false);
        f.requestAvatarRelayoutAfterTransition();
        f.requestAvatarRelayoutAfterTransition();
        check(f.expandAnimator.listeners.size() == 2, "relayout listener deduplicated per generation");
        Animator.AnimatorListener staleRelayout = f.expandAnimator.listeners.get(1);
        f.startCollapse(false);
        check(f.layoutCalls == 0, "cancelled direction does not relayout");
        check(!f.expandAnimator.listeners.contains(staleRelayout), "stale relayout listener removed");
        f.requestAvatarRelayoutAfterTransition();
        f.startExpand(false); // Reversing again must not revalidate the first expansion's stale callback.
        f.requestAvatarRelayoutAfterTransition();
        staleRelayout.onAnimationEnd(f.expandAnimator);
        check(f.layoutCalls == 0 && f.expandAnimator.listeners.size() == 2, "old relayout cannot disturb new generation");
        f.expandAnimator.finish();
        check(f.layoutCalls == 1, "current direction relayouts once");
        check(f.expandAnimator.listeners.isEmpty(), "current relayout listener removed");
    }
    public static void main(String[] args) {
        testEndAndImmediate();
        testReverse();
        testRebuild();
        testPostedCollapseAndMissingRow();
        testResetListener();
        System.out.println(checks + " real ProfileActivity avatar callback regression assertions passed.");
    }
}
"""
runner = (runner.replace("EXPAND_LISTENER", expand_listener).replace("EXPAND_START", expand_start)
          .replace("COLLAPSE_LISTENER", collapse_listener).replace("COLLAPSE_START", collapse_start))

with tempfile.TemporaryDirectory() as temp:
    java = Path(temp) / "ProfileAvatarMotionCheck.java"
    java.write_text(fixtures + production + "\n" + runner)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", temp, str(java)], check=True)
    subprocess.run(["java", "-cp", temp, "ProfileAvatarMotionCheck"], check=True)
