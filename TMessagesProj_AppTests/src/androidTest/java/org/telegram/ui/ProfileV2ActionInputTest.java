package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import androidx.test.platform.app.InstrumentationRegistry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.FutureTask;

import org.junit.Test;

import static org.junit.Assert.*;

/** Actual production action-row drawing and input in an attached, signed-out test window. */
public class ProfileV2ActionInputTest {
    @Test
    public void actionNodesAndClicksFollowVisibleRowAcrossCollapseAndResize() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            for (int direction : new int[]{View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL}) {
                FutureTask<Fixture> setup = new FutureTask<>(() -> {
                    Context target = instrumentation.getTargetContext();
                    Configuration configuration = new Configuration(target.getResources().getConfiguration());
                    configuration.fontScale = 2f;
                    Context context = target.createConfigurationContext(configuration);
                    Fixture f = new Fixture(context, direction);
                    host.attach(f.view);
                    return f;
                });
                instrumentation.runOnMainSync(setup);
                Fixture fixture = setup.get();
                // applyVisibleActions posts to the application UI queue.
                instrumentation.waitForIdleSync();
                FutureTask<Void> checks = new FutureTask<>(() -> {
                    fixture.verify(320);
                    fixture.verify(240);
                    fixture.verify(600);
                    fixture.verify(320);
                    return null;
                });
                instrumentation.runOnMainSync(checks);
                checks.get();
            }
        }
    }

    private static final class Fixture {
        final View view;
        final Method updatePosition;
        final Field clipHeight;
        final int[] actionKeys;
        final int rowHeight;
        final float density;
        int callbacks;
        int lastKey = -1;

        Fixture(Context context, int direction) throws Exception {
            ClassLoader loader = context.getClassLoader();
            Class<?> type = loader.loadClass("org.telegram.ui.Components.ProfileActionsView");
            Class<?> listener = loader.loadClass(type.getName() + "$OnActionClickListener");
            density = context.getResources().getDisplayMetrics().density;
            rowHeight = dp(107);
            view = (View) type.getConstructor(Context.class, int.class, boolean.class)
                    .newInstance(context, rowHeight, true);
            type.getField("mode").setInt(view, type.getField("MODE_USER").getInt(null));
            view.setLayoutDirection(direction);
            updatePosition = type.getMethod("updatePosition", float.class, float.class);
            clipHeight = type.getField("clipHeight");
            actionKeys = new int[]{
                    key(type, "KEY_MESSAGE"), key(type, "KEY_CALL"), key(type, "KEY_NOTIFICATION"),
                    key(type, "KEY_VIDEO"), key(type, "KEY_MORE")
            };
            Object sink = Proxy.newProxyInstance(loader, new Class<?>[]{listener}, (proxy, method, args) -> {
                if ("onClick".equals(method.getName())) {
                    callbacks++;
                    lastKey = (Integer) args[0];
                    return null;
                }
                throw new AssertionError(method);
            });
            type.getMethod("setOnActionClickListener", listener).invoke(view, sink);
            type.getMethod("beginApplyingActions").invoke(view);
            Method set = type.getMethod("set", int.class, boolean.class);
            for (int i = 0; i < 4; i++) set.invoke(view, actionKeys[i], true);
            type.getMethod("commitActions").invoke(view);
        }

        private int dp(int value) { return (int) Math.ceil(value * density); }
        private static int key(Class<?> type, String name) throws Exception {
            return type.getField(name).getInt(null);
        }

        private void showAt(int widthDp) throws Exception {
            clipHeight.setFloat(view, -1f);
            updatePosition.invoke(view, 0f, (float) rowHeight);
            int width = dp(widthDp);
            view.setAlpha(1f);
            view.setVisibility(View.VISIBLE);
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(rowHeight, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
            Bitmap bitmap = Bitmap.createBitmap(width, rowHeight, Bitmap.Config.ARGB_8888);
            try {
                // onDraw creates the same action rectangles and text layout as a profile.
                view.draw(new Canvas(bitmap));
            } finally {
                bitmap.recycle();
            }
        }

        private void verify(int widthDp) throws Exception {
            showAt(widthDp);
            AccessibilityNodeProvider provider = view.getAccessibilityNodeProvider();
            assertNotNull(provider);
            AccessibilityNodeInfo host = provider.createAccessibilityNodeInfo(AccessibilityNodeProvider.HOST_VIEW_ID);
            assertNotNull(host);
            try {
                assertEquals(actionKeys.length, host.getChildCount());
            } finally {
                host.recycle();
            }

            Rect first = null;
            Rect[] actionBounds = new Rect[actionKeys.length];
            for (int i = 0; i < actionKeys.length; i++) {
                Rect bounds = new Rect();
                AccessibilityNodeInfo node = provider.createAccessibilityNodeInfo(actionKeys[i]);
                assertNotNull("visible action has a virtual node", node);
                try {
                    node.getBoundsInParent(bounds);
                    assertFalse(bounds.isEmpty());
                    assertTrue(bounds.left >= 0);
                    assertTrue(bounds.right <= view.getWidth());
                    assertTrue(bounds.top >= 0);
                    assertTrue(bounds.bottom <= view.getHeight());
                    assertTrue(node.isClickable() && node.isVisibleToUser());
                    assertNotNull(node.getText());
                    assertFalse(node.getText().toString().trim().isEmpty());
                } finally {
                    node.recycle();
                }
                for (int j = 0; j < i; j++) {
                    assertFalse("adjacent virtual action bounds overlap", Rect.intersects(actionBounds[j], bounds));
                }
                actionBounds[i] = bounds;
                if (i == 0) first = bounds;
            }
            assertNotNull(first);
            int before = callbacks;
            assertTrue(provider.performAction(actionKeys[0], AccessibilityNodeInfo.ACTION_CLICK, null));
            assertEquals(before + 1, callbacks);
            assertEquals(actionKeys[0], lastKey);
            assertTrue(touch(MotionEvent.ACTION_DOWN, first.centerX(), first.centerY()));
            touch(MotionEvent.ACTION_UP, first.centerX(), first.centerY());
            assertEquals(before + 2, callbacks);
            assertEquals(actionKeys[0], lastKey);

            // Collapse after a valid DOWN, before any new draw. Cached rectangles
            // must not commit this gesture or expose now-hidden accessibility actions.
            assertTrue(touch(MotionEvent.ACTION_DOWN, first.centerX(), first.centerY()));
            updatePosition.invoke(view, 0f, 0f);
            touch(MotionEvent.ACTION_UP, first.centerX(), first.centerY());
            assertEquals(before + 2, callbacks);
            assertHidden(provider, first, before + 2);

            // Reopen without changing the profile's data, then fully clip the row
            // at its top as happens during the gallery/header transition.
            showAt(widthDp);
            clipHeight.setFloat(view, 0f);
            assertHidden(provider, first, before + 2);

            showAt(widthDp);
            clipHeight.setFloat(view, dp(40));
            AccessibilityNodeInfo partial = provider.createAccessibilityNodeInfo(actionKeys[0]);
            assertNotNull(partial);
            try {
                Rect clipped = new Rect();
                partial.getBoundsInParent(clipped);
                assertTrue(clipped.bottom <= dp(40));
                assertFalse(clipped.isEmpty());
            } finally {
                partial.recycle();
            }
            assertFalse(touch(MotionEvent.ACTION_DOWN, first.centerX(), first.bottom - 1));
            assertEquals(before + 2, callbacks);

            showAt(widthDp);
            view.setAlpha(0f);
            assertHidden(provider, first, before + 2);
            showAt(widthDp);
            view.setVisibility(View.GONE);
            assertHidden(provider, first, before + 2);
        }

        private void assertHidden(AccessibilityNodeProvider provider, Rect old, int before) {
            AccessibilityNodeInfo host = provider.createAccessibilityNodeInfo(AccessibilityNodeProvider.HOST_VIEW_ID);
            try {
                assertEquals("hidden action no longer enumerated", 0, host.getChildCount());
            } finally {
                host.recycle();
            }
            assertNull(provider.createAccessibilityNodeInfo(actionKeys[0]));
            assertFalse(provider.performAction(actionKeys[0], AccessibilityNodeInfo.ACTION_CLICK, null));
            assertFalse(touch(MotionEvent.ACTION_DOWN, old.centerX(), old.centerY()));
            assertEquals(before, callbacks);
        }

        private boolean touch(int action, float x, float y) {
            long now = SystemClock.uptimeMillis();
            MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
            try {
                return view.onTouchEvent(event);
            } finally {
                event.recycle();
            }
        }
    }
}
