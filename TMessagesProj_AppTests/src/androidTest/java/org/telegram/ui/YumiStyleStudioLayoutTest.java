package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

public class YumiStyleStudioLayoutTest {
    @Test
    public void largeFontStudioKeepsItsActionsVisibleOnRotation() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        assertEquals("Studio layout is only allowed on the isolated QA target",
                "me.yumigram.app.web.pickerqa", target.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> check = new FutureTask<>(() -> {
                Configuration configuration = new Configuration(target.getResources().getConfiguration());
                configuration.fontScale = 2f;
                configuration.screenWidthDp = 320;
                configuration.smallestScreenWidthDp = 320;
                Context context = target.createConfigurationContext(configuration);
                float density = context.getResources().getDisplayMetrics().density;
                ClassLoader loader = target.getClassLoader();
                Class<?> activity = loader.loadClass("org.telegram.ui.YumiInterfaceSettingsActivity");
                Class<?> style = loader.loadClass("org.telegram.messenger.yumigram.style.InterfaceStyle");
                Method factory = activity.getDeclaredMethod("createStudioContent", Context.class, style);
                factory.setAccessible(true);
                for (Object variant : style.getEnumConstants()) {
                    Object fragment = activity.getConstructor().newInstance();
                    Object studio = factory.invoke(fragment, context, variant);
                    Method getRoot = studio.getClass().getDeclaredMethod("root");
                    getRoot.setAccessible(true);
                    ScrollView root = (ScrollView) getRoot.invoke(studio);
                    host.attach(root);
                    verifyViewport(root, density, 320, 600, false);
                    verifyViewport(root, density, 600, 296, false);
                    // A short split pane can leave no weighted sample body
                    // at all after real 2x localized actions and tabs. The
                    // same hierarchy must become one outer scroll, with
                    // every action still reachable from physical bottom.
                    verifyViewport(root, density, 320, 160, true);
                    verifyViewport(root, density, 320, 600, false);
                    if (((Enum<?>) variant).name().equals("YUMI"))
                        verifyPointerRouting(context, host, root, density);
                }
                return null;
            });
            instrumentation.runOnMainSync(check);
            check.get();
        }
    }

    private static void verifyViewport(ScrollView root, float density, int widthDp, int heightDp,
                                       boolean compact) {
        int width = Math.round(widthDp * density);
        int height = Math.round(heightDp * density);
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        LinearLayout column = (LinearLayout) root.getChildAt(0);
        HorizontalScrollView tabs = (HorizontalScrollView) column.getChildAt(1);
        ScrollView preview = (ScrollView) column.getChildAt(2);
        LinearLayout actions = (LinearLayout) column.getChildAt(3);
        assertTrue(tabs.getBottom() <= preview.getTop());
        assertTrue(preview.getHeight() > 0 && preview.getBottom() <= actions.getTop());
        assertTrue(root.getHeight() <= height);
        assertTrue(actions.getBottom() <= column.getHeight());
        for (int i = 0; i < actions.getChildCount(); i++) {
            assertTrue("Buttons keep the 48 dp touch target", actions.getChildAt(i).getHeight() >= Math.round(48 * density));
            assertTrue(actions.getChildAt(i).getBottom() <= actions.getHeight());
            assertTrue(actions.getChildAt(i).isClickable() || actions.getChildAt(i).isFocusable());
        }
        int innerExtent = Math.max(0, preview.getChildAt(0).getHeight()
                + preview.getPaddingTop() + preview.getPaddingBottom() - preview.getHeight());
        int outerExtent = Math.max(0, column.getHeight() - root.getHeight());
        if (compact) {
            assertTrue("Short pane must expose a real outer scroll range", outerExtent > 0);
            assertEquals("Expanded body has no second vertical scroll range", 0, innerExtent);
            root.scrollTo(0, outerExtent);
            assertEquals(outerExtent, root.getScrollY());
            assertTrue("Footer can be scrolled inside the short viewport", actions.getBottom() - root.getScrollY() <= root.getHeight());
        } else {
            assertEquals("Ordinary Studio has no outer vertical scroll", 0, outerExtent);
            assertEquals("Returning from short pane retires obsolete outer offset", 0, root.getScrollY());
            assertTrue("The fixed actions remain inside the normal viewport", actions.getBottom() <= root.getHeight());
            if (heightDp < 320) assertTrue("The normal shortened sample still scrolls", innerExtent > 0);
        }
    }

    /** Use real native dispatch and parent interception flags. The parent
     * fixture reproduces BottomSheet's downward dismiss threshold, but does
     * not show/dismiss a real application sheet or mutate a style. */
    private static void verifyPointerRouting(Context context, AttachedInterfaceTestHost host,
                                             ScrollView root, float density) {
        ((ViewGroup) root.getParent()).removeView(root);
        DownwardDismissParent parent = new DownwardDismissParent(context, Math.round(8 * density));
        parent.addView(root, new FrameLayout.LayoutParams(-1, -2));
        host.attach(parent);
        for (boolean compact : new boolean[]{false, true}) {
            int width = Math.round((compact ? 320 : 600) * density);
            int height = Math.round((compact ? 160 : 296) * density);
            parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            parent.layout(0, 0, width, height);
            LinearLayout column = (LinearLayout) root.getChildAt(0);
            ScrollView page = (ScrollView) column.getChildAt(2);
            ScrollView active = compact ? root : page;
            active.setOverScrollMode(View.OVER_SCROLL_NEVER); // deterministic return-to-zero, no test edge stretch
            int extent = compact ? column.getHeight() - root.getHeight()
                    : page.getChildAt(0).getHeight() + page.getPaddingTop() + page.getPaddingBottom() - page.getHeight();
            assertTrue("The active fixture scroller needs a real range", extent > 0);
            int offset = Math.min(extent, Math.round(12 * density));
            active.scrollTo(0, offset);
            assertTrue(active.canScrollVertically(-1));
            float x = root.getLeft() + root.getWidth() * .4f;
            float y = root.getTop() + Math.round(8 * density);
            if (!compact) y += column.getTop() + page.getTop();

            // A horizontal motion reaches the native hierarchy unchanged;
            // claiming the ancestor does not consume the pointer or scroll
            // the vertical body. Cancel clears protection without a fling.
            long down = SystemClock.uptimeMillis();
            send(parent, down, 0, MotionEvent.ACTION_DOWN, x, y);
            assertTrue("Scrolled content protects the ancestor stream", parent.disallowed);
            send(parent, down, 16, MotionEvent.ACTION_MOVE, x + Math.round(32 * density), y);
            assertEquals(offset, active.getScrollY());
            assertEquals(0, parent.intercepts);
            send(parent, down, 32, MotionEvent.ACTION_CANCEL, x + Math.round(32 * density), y);
            assertFalse(parent.disallowed);

            // A real downward native drag must return toward the top, not
            // trigger the parent's dismiss. A descendant's false release
            // cannot take away ancestor protection; local arbitration still
            // allows either the page or the active outer scroll to intercept.
            active.scrollTo(0, offset);
            down = SystemClock.uptimeMillis();
            send(parent, down, 0, MotionEvent.ACTION_DOWN, x, y);
            assertTrue(parent.disallowed);
            root.requestDisallowInterceptTouchEvent(true);
            root.requestDisallowInterceptTouchEvent(false);
            assertTrue("Child's local release keeps ancestor protected", parent.disallowed);
            send(parent, down, 16, MotionEvent.ACTION_MOVE, x, y + Math.round(24 * density));
            send(parent, down, 32, MotionEvent.ACTION_MOVE, x, y + Math.round(48 * density));
            assertEquals("Real active native scroll returns to top", 0, active.getScrollY());
            assertEquals("Ancestor never intercepted this return gesture", 0, parent.intercepts);
            assertTrue("Reaching zero mid-stream does not release the lock", parent.disallowed);
            send(parent, down, 48, MotionEvent.ACTION_CANCEL, x, y + Math.round(48 * density));
            assertFalse("Cancel releases protected stream", parent.disallowed);

            // A fresh downward gesture at top is the original native sheet
            // dismiss path. Do not make Studio impossible to dismiss by swipe.
            active.scrollTo(0, 0);
            down = SystemClock.uptimeMillis();
            send(parent, down, 0, MotionEvent.ACTION_DOWN, x, y);
            assertFalse("No custom lock at actual scroll start", parent.disallowed);
            send(parent, down, 16, MotionEvent.ACTION_MOVE, x, y + Math.round(24 * density));
            assertEquals("A new top-down gesture still belongs to parent", 1, parent.intercepts);
            send(parent, down, 32, MotionEvent.ACTION_UP, x, y + Math.round(24 * density));
            parent.intercepts = 0;
        }
    }

    private static void send(View parent, long down, long elapsed, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(down, down + elapsed, action, x, y, 0);
        try { parent.dispatchTouchEvent(event); }
        finally { event.recycle(); }
    }

    private static final class DownwardDismissParent extends FrameLayout {
        final int slop;
        float startX, startY;
        boolean disallowed;
        int intercepts;

        DownwardDismissParent(Context context, int slop) {
            super(context);
            this.slop = slop;
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                startX = event.getX();
                startY = event.getY();
                return false;
            }
            if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float dy = event.getY() - startY;
                if (dy > 0 && dy / 3f > Math.abs(event.getX() - startX) && dy >= slop) {
                    intercepts++;
                    return true;
                }
            }
            return false;
        }

        @Override public boolean onTouchEvent(MotionEvent event) { return true; }

        @Override public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
            disallowed = disallowIntercept;
            super.requestDisallowInterceptTouchEvent(disallowIntercept);
        }
    }

}
