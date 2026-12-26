package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/** Runs native adapter binding, layout, accessibility, software drawing and list gestures.
 * Synthetic rows only, with no account access or preference writes. */
public class YumiorNativeGroupedRowsTest {
    private static final String PREFIX = "org.telegram.ui.Components.";
    private static final String LONG_TITLE = "Darstellung und Bedienung der Anwendung";
    private static final String LONG_VALUE = "Ein langer lokalisierter Wert\nfür die Einstellungen der Anwendung";
    private static final String RTL_TITLE = "إعدادات عرض التطبيق والتحكم في واجهة المستخدم";
    private static final String RTL_VALUE = "قيمة إعداد طويلة للاختبار\nدون حذف النص المعروض";

    @Test
    public void nativeRowsMeasureDrawAndRebindAtNarrowWidthLargeFontAndRtl() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = isolatedContext(instrumentation);
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> run = new FutureTask<>(() -> {
                Field rtl = target.getClassLoader().loadClass("org.telegram.messenger.LocaleController").getField("isRTL");
                boolean original = rtl.getBoolean(null);
                try {
                    for (boolean rightToLeft : new boolean[]{false, true}) {
                        rtl.setBoolean(null, rightToLeft); // In-memory layout flag only, restored in finally.
                        verifyGeometry(host, configured(target, 1f), rightToLeft, false);
                        verifyGeometry(host, configured(target, 2f), rightToLeft, true);
                    }
                } finally {
                    rtl.setBoolean(null, original);
                }
                return null;
            });
            instrumentation.runOnMainSync(run);
            run.get();
        }
    }

    @Test
    public void fullRowNativeTouchRoutesDoNotRequireHittingTheIcon() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = isolatedContext(instrumentation);
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> run = new FutureTask<>(() -> {
                Field rtl = target.getClassLoader().loadClass("org.telegram.messenger.LocaleController").getField("isRTL");
                boolean original = rtl.getBoolean(null);
                try {
                    for (boolean rightToLeft : new boolean[]{false, true}) {
                        rtl.setBoolean(null, rightToLeft);
                        verifyTouch(host, configured(target, 1f), rightToLeft);
                    }
                } finally {
                    rtl.setBoolean(null, original);
                }
                return null;
            });
            instrumentation.runOnMainSync(run);
            run.get();
        }
    }

    @Test
    public void explicitFlatNativeRowAccessibilityKeepsItsBoundStateDescription() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = isolatedContext(instrumentation);
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> run = new FutureTask<>(() -> {
                Context context = configured(target, 1f);
                List<Object> rows = new ArrayList<>();
                List<Integer> clicks = new ArrayList<>();
                Object approved = item(context, 0, 71, "Track", "Author", false, true);
                Object excluded = item(context, 0, 72, "Unapproved", null, false, true);
                Class<?> callback = context.getClassLoader().loadClass("org.telegram.messenger.Utilities$Callback");
                Object description = Proxy.newProxyInstance(context.getClassLoader(), new Class[]{callback}, (proxy, method, args) -> {
                    if (method.getName().equals("run") && android.os.Build.VERSION.SDK_INT >= 30)
                        ((View) args[0]).setStateDescription("Paused");
                    return null;
                });
                call(approved, "onBind", new Class[]{callback}, description);
                call(excluded, "onBind", new Class[]{callback}, description);
                rows.add(approved);
                rows.add(excluded);
                ViewGroup list = newList(context, rows, clicks);
                Object adapter = list.getClass().getField("adapter").get(list);
                call(adapter, "setYumiTideNativeActionIds", new Class[]{int[].class}, new int[]{71});
                host.attach(list);
                layoutList(context, list);
                View row = list.getChildAt(0), other = list.getChildAt(1);
                assertFalse((Boolean) call(row.getBackground(), "isGrouped", new Class[0]));
                assertFalse((Boolean) call(other.getBackground(), "isGrouped", new Class[0]));
                if (android.os.Build.VERSION.SDK_INT >= 30) assertEquals("Paused", row.getStateDescription().toString());
                assertTrue(row.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
                assertFalse(other.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
                assertEquals(List.of(71), clicks);
                Object holder = call(list, "findViewHolderForAdapterPosition", new Class[]{int.class}, 0);
                call(approved, "setEnabled", new Class[]{boolean.class}, false);
                bind(context, adapter, holder, 0);
                AccessibilityNodeInfo disabled = row.createAccessibilityNodeInfo();
                try {
                    assertFalse(disabled.isEnabled());
                    assertFalse(disabled.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
                } finally {
                    disabled.recycle();
                }
                assertFalse(row.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
                assertEquals(List.of(71), clicks);
                return null;
            });
            instrumentation.runOnMainSync(run);
            run.get();
        }
    }

    @Test
    public void delayedTouchDoesNotInvokeReplacementAtSamePosition() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = isolatedContext(instrumentation);
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            // Keep test data and the same real holder across main-loop phases.
            List<Integer> clicks = new ArrayList<>();
            ViewGroup[] list = {null};
            Object[] adapter = {null}, holder = {null}, bound = {null};
            FutureTask<Void> first = new FutureTask<>(() -> {
                Context context = configured(target, 1f);
                bound[0] = item(context, 0, 81, "Action A", null, false, true);
                List<Object> rows = new ArrayList<>();
                rows.add(bound[0]);
                list[0] = newList(context, rows, clicks);
                adapter[0] = list[0].getClass().getField("adapter").get(list[0]);
                host.attach(list[0]);
                layoutList(context, list[0]);
                holder[0] = call(list[0], "findViewHolderForAdapterPosition", new Class[]{int.class}, 0);
                assertNotNull(holder[0]);
                call(list[0], "setInstantClick", new Class[]{boolean.class}, false);
                long now = SystemClock.uptimeMillis();
                tap(list[0], list[0].getChildAt(0), MotionEvent.ACTION_DOWN, now);
                tap(list[0], list[0].getChildAt(0), MotionEvent.ACTION_UP, now);
                // Change the real bound item at the same live adapter position before
                // the delayed press callback executes. The original holder remains.
                call(bound[0], "setId", new Class[]{int.class}, 82);
                bound[0].getClass().getField("text").set(bound[0], "Action B");
                bind(context, adapter[0], holder[0], 0);
                assertSame(holder[0], call(list[0], "findViewHolderForAdapterPosition", new Class[]{int.class}, 0));
                return null;
            });
            instrumentation.runOnMainSync(first);
            first.get();
            SystemClock.sleep(android.view.ViewConfiguration.getPressedStateDuration() + 100);
            instrumentation.waitForIdleSync();
            assertTrue("stale A press must never activate B", clicks.isEmpty());

            FutureTask<Void> second = new FutureTask<>(() -> {
                View row = list[0].getChildAt(0);
                long now = SystemClock.uptimeMillis();
                tap(list[0], row, MotionEvent.ACTION_DOWN, now);
                tap(list[0], row, MotionEvent.ACTION_UP, now);
                return null;
            });
            instrumentation.runOnMainSync(second);
            second.get();
            SystemClock.sleep(android.view.ViewConfiguration.getPressedStateDuration() + 100);
            instrumentation.waitForIdleSync();
            assertEquals("fresh touch still follows the identical native path", List.of(82), clicks);
        }
    }

    @Test
    public void keyboardActivatesFocusedNativeRowsOnceAndRestoresFlatFocus() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = isolatedContext(instrumentation);
        final boolean[] originalTouchMode = {false}, sampledTouchMode = {false};
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> run = new FutureTask<>(() -> {
                Context context = configured(target, 1f);
                List<Object> rows = new ArrayList<>();
                List<Integer> clicks = new ArrayList<>();
                rows.add(item(context, 0, 91, "Destination", null, false, true));
                rows.add(item(context, 1, 92, "Switch", null, false, true));
                rows.add(item(context, 2, 93, "Radio", null, true, true));
                Object plain = item(context, 1, 94, "Flat native row", null, false, true);
                plain.getClass().getField("transparent").setBoolean(plain, true);
                rows.add(plain);
                ViewGroup list = newList(context, rows, clicks);
                Object adapter = list.getClass().getField("adapter").get(list);
                host.attach(list);
                layoutList(context, list);
                originalTouchMode[0] = list.isInTouchMode();
                sampledTouchMode[0] = true;
                int[] keys = {KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE};
                for (int i = 0; i < 3; i++) {
                    View row = list.getChildAt(i);
                    assertTrue("each grouped native action has its own DPAD stop", row.isFocusable());
                    assertFalse("do not consume native list touch", row.isClickable());
                    assertTrue(row.requestFocusFromTouch());
                    assertSame(row, list.findFocus());
                    long now = SystemClock.uptimeMillis();
                    assertTrue(key(list, keys[i], KeyEvent.ACTION_DOWN, now, 0));
                    assertTrue(key(list, keys[i], KeyEvent.ACTION_DOWN, now, 1));
                    assertEquals(i, clicks.size());
                    assertTrue(key(list, keys[i], KeyEvent.ACTION_UP, now, 0));
                    assertEquals(i + 1, clicks.size());
                    assertFalse(row.isPressed());
                }
                assertEquals(List.of(91, 92, 93), clicks);

                View first = list.getChildAt(0);
                assertTrue(first.requestFocusFromTouch());
                long now = SystemClock.uptimeMillis();
                assertTrue(key(list, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.ACTION_DOWN, now, 0));
                Object holder = call(list, "findViewHolderForAdapterPosition", new Class[]{int.class}, 0);
                call(rows.get(0), "setId", new Class[]{int.class}, 95);
                rows.get(0).getClass().getField("text").set(rows.get(0), "Replacement");
                bind(context, adapter, holder, 0);
                key(list, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.ACTION_UP, now, 0);
                assertEquals("old held key must not activate replacement", List.of(91, 92, 93), clicks);

                // The same visible action returning after a different bind is
                // not the old key's action, even on the same attached holder.
                assertTrue(first.requestFocusFromTouch());
                now = SystemClock.uptimeMillis();
                assertTrue(key(list, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.ACTION_DOWN, now, 0));
                call(rows.get(0), "setId", new Class[]{int.class}, 96);
                rows.get(0).getClass().getField("text").set(rows.get(0), "Intermediate");
                bind(context, adapter, holder, 0);
                call(rows.get(0), "setId", new Class[]{int.class}, 95);
                rows.get(0).getClass().getField("text").set(rows.get(0), "Replacement");
                bind(context, adapter, holder, 0);
                key(list, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.ACTION_UP, now, 0);
                assertEquals("old held key must not resurrect after A-B-A", List.of(91, 92, 93), clicks);

                // Repeated identical binds do not interrupt a deliberate key
                // activation after an ordinary redraw.
                assertTrue(first.requestFocusFromTouch());
                now = SystemClock.uptimeMillis();
                assertTrue(key(list, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.ACTION_DOWN, now, 0));
                bind(context, adapter, holder, 0);
                assertTrue(key(list, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.ACTION_UP, now, 0));
                assertEquals(List.of(91, 92, 93, 95), clicks);

                View check = list.getChildAt(1);
                assertTrue(check.requestFocusFromTouch());
                now = SystemClock.uptimeMillis();
                assertTrue(key(list, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN, now, 0));
                Object checkHolder = call(list, "findViewHolderForAdapterPosition", new Class[]{int.class}, 1);
                call(rows.get(1), "setEnabled", new Class[]{boolean.class}, false);
                bind(context, adapter, checkHolder, 1);
                assertFalse(check.isFocusable());
                key(list, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP, now, 0);
                assertEquals(List.of(91, 92, 93, 95), clicks);
                call(rows.get(1), "setEnabled", new Class[]{boolean.class}, true);
                bind(context, adapter, checkHolder, 1);
                assertTrue(check.isFocusable());

                View flat = list.getChildAt(3);
                Object flatHolder = call(list, "findViewHolderForAdapterPosition", new Class[]{int.class}, 3);
                int baseline = flat.getFocusable();
                boolean baselineTouch = flat.isFocusableInTouchMode();
                plain.getClass().getField("transparent").setBoolean(plain, false);
                bind(context, adapter, flatHolder, 3);
                assertTrue(flat.isFocusable());
                plain.getClass().getField("transparent").setBoolean(plain, true);
                bind(context, adapter, flatHolder, 3);
                assertEquals(baseline, flat.getFocusable());
                assertEquals(baselineTouch, flat.isFocusableInTouchMode());
                return null;
            });
            instrumentation.runOnMainSync(run);
            run.get();
        } finally {
            if (sampledTouchMode[0]) instrumentation.setInTouchMode(originalTouchMode[0]);
        }
    }

    private static boolean key(ViewGroup list, int code, int action, long down, int repeat) {
        return list.dispatchKeyEvent(new KeyEvent(down, down + (action == KeyEvent.ACTION_UP ? 20 : repeat),
                action, code, repeat));
    }

    private static void layoutList(Context context, ViewGroup list) {
        list.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        int width = dp(context, 320), height = dp(context, 400);
        list.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, width, height);
    }

    private static void tap(ViewGroup list, View row, int action, long down) {
        MotionEvent event = MotionEvent.obtain(down, down + (action == MotionEvent.ACTION_UP ? 10 : 0), action,
                list.getWidth() / 2f, (row.getTop() + row.getBottom()) / 2f, 0);
        try {
            list.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    private static Context isolatedContext(Instrumentation instrumentation) {
        Context target = instrumentation.getTargetContext();
        assertEquals("Never run on an authenticated installation", "me.yumigram.app.web.pickerqa", target.getPackageName());
        return target;
    }

    private static Context configured(Context context, float scale) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.fontScale = scale;
        Context result = context.createConfigurationContext(config);
        assertEquals(scale, result.getResources().getConfiguration().fontScale, .01f);
        return result;
    }

    private static void verifyGeometry(AttachedInterfaceTestHost host, Context context, boolean rtl, boolean large) throws Exception {
        String title = rtl ? RTL_TITLE : LONG_TITLE;
        String value = rtl ? RTL_VALUE : LONG_VALUE;
        List<Object> rows = new ArrayList<>();
        ViewGroup list = newList(context, rows, new ArrayList<>());
        Object adapter = list.getClass().getField("adapter").get(list);
        int width = dp(context, 320);
        for (int kind = 0; kind < 3; kind++) {
            // A mixed native section; rebind the *same* holder at each exposed edge.
            Object holder = null;
            Drawable previous = null;
            View row = null;
            for (int position = 0; position < 3; position++) {
                rows.clear();
                for (int i = 0; i < 3; i++) {
                    int rowKind = i == position ? kind : (kind + 1) % 3;
                    rows.add(item(context, rowKind, 10 + i, title, value, true, i != 1));
                }
                call(adapter, "update", new Class[]{boolean.class}, false);
                if (holder == null) {
                    int type = (Integer) call(adapter, "getItemViewType", new Class[]{int.class}, position);
                    holder = call(adapter, "createViewHolder", new Class[]{ViewGroup.class, int.class}, list, type);
                    row = (View) holder.getClass().getField("itemView").get(holder);
                    row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // manifest disables mirroring
                    host.attach(row);
                }
                bind(context, adapter, holder, position);
                measure(row, width);
                assertTrue("minimum accessible row", row.getHeight() >= dp(context, 48));
                if (large) assertTrue("long large-font row grows", row.getHeight() > dp(context, 64));
                assertEquals("actual native enabled state", position != 1, row.isEnabled());
                assertEquals("disabled label readability is encoded by its semantic ink, not alpha",
                        1f, fieldView(row, "textView").getAlpha(), .02f);
                if (kind != 0) assertEquals(position == 1 ? .55f : 1f,
                        fieldView(row, kind == 1 ? "checkBox" : "radioButton").getAlpha(), .02f);
                assertGeometry(row, kind, rtl, value);
                assertNode(row, kind, title, value, true, position != 1);
                Drawable surface = row.getBackground();
                if (previous != null) assertSame("recycled drawable must not retain wrong edges", previous, surface);
                previous = surface;
                assertSurface(context, row, position == 0, position == 2, false);
            }
            // Same holder changes to plain, unchecked state. Ensure stale subtitle and
            // disabled alpha cannot survive a subsequent bind.
            rows.clear();
            rows.add(item(context, kind, 90, "Compact", null, false, true));
            call(adapter, "update", new Class[]{boolean.class}, false);
            bind(context, adapter, holder, 0);
            measure(row, width);
            assertSurface(context, row, true, true, false);
            assertNode(row, kind, "Compact", null, false, true);
            assertEquals(1f, fieldView(row, "textView").getAlpha(), .02f);
            if (kind != 0) {
                View indicator = fieldView(row, kind == 1 ? "checkBox" : "radioButton");
                assertEquals(1f, indicator.getAlpha(), .02f);
            }
            // Native group exclusion via real UItem.transparent exercises bindFlat.
            rows.get(0).getClass().getField("transparent").setBoolean(rows.get(0), true);
            bind(context, adapter, holder, 0);
            measure(row, width);
            assertSame(previous, row.getBackground());
            assertSurface(context, row, false, false, true);
        }
    }

    private static void assertGeometry(View row, int kind, boolean rtl, String expectedValue) throws Exception {
        View title = fieldView(row, "textView");
        View value;
        if (kind == 0) {
            value = fieldView(row, "tideWrappedValueView");
            assertEquals(View.VISIBLE, value.getVisibility());
        } else {
            value = fieldView(row, "valueTextView");
        }
        assertInside(row, title);
        assertInside(row, value);
        assertTrue("status belongs below title", value.getTop() >= title.getBottom());
        if (value instanceof TextView) {
            TextView text = (TextView) value;
            assertEquals(expectedValue, text.getText().toString());
            assertNoEllipsizedLine(text);
        }
        if (title instanceof TextView) assertNoEllipsizedLine((TextView) title);
        if (kind != 0) {
            View indicator = fieldView(row, kind == 1 ? "checkBox" : "radioButton");
            assertInside(row, indicator);
            for (View label : new View[]{title, value}) {
                assertTrue("indicator and words cannot overlap", rtl
                        ? label.getLeft() >= indicator.getRight()
                        : label.getRight() <= indicator.getLeft());
                assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, label.getImportantForAccessibility());
            }
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, indicator.getImportantForAccessibility());
        }
    }

    private static void assertInside(View parent, View child) {
        assertTrue(child.getWidth() > 0 && child.getHeight() > 0);
        assertTrue(child.getLeft() >= 0 && child.getTop() >= 0);
        assertTrue(child.getRight() <= parent.getWidth() && child.getBottom() <= parent.getHeight());
    }

    private static void assertNoEllipsizedLine(TextView view) {
        assertNotNull(view.getLayout());
        for (int i = 0; i < view.getLayout().getLineCount(); i++) assertEquals(0, view.getLayout().getEllipsisCount(i));
    }

    private static void assertNode(View row, int kind, String title, String value, boolean checked, boolean enabled) {
        AccessibilityNodeInfo node = row.createAccessibilityNodeInfo();
        try {
            assertEquals(enabled, node.isEnabled());
            if (kind != 0) {
                assertTrue(node.isCheckable());
                assertEquals(checked, node.isChecked());
                assertEquals(kind == 1 ? "android.widget.Switch" : "android.widget.RadioButton", node.getClassName().toString());
            }
            CharSequence accessible = kind == 1 ? node.getContentDescription() : node.getText();
            assertNotNull(accessible);
            assertTrue(accessible.toString().contains(title));
            if (value != null) assertTrue("actual full status exposed", accessible.toString().contains(value));
            else assertFalse("old status not exposed", accessible.toString().contains(LONG_VALUE) || accessible.toString().contains(RTL_VALUE));
            if (!enabled) assertFalse(node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
        } finally {
            node.recycle();
        }
    }

    private static void assertSurface(Context context, View row, boolean first, boolean last, boolean flat) throws Exception {
        Drawable surface = row.getBackground();
        assertEquals(PREFIX + "yumior.YumiorGroupSurface", surface.getClass().getName());
        int w = row.getWidth(), h = row.getHeight();
        int inset = dp(context, 12), edge = flat ? 0 : inset;
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            surface.setBounds(0, 0, w, h);
            Canvas canvas = new Canvas(bitmap);
            surface.draw(canvas);
            assertEquals(255, Color.alpha(bitmap.getPixel(w / 2, h / 2)));
            assertEquals(flat ? 255 : 0, Color.alpha(bitmap.getPixel(0, h / 2)));
            assertEquals(first ? 0 : 255, Color.alpha(bitmap.getPixel(edge + 1, 1)));
            assertEquals(last ? 0 : 255, Color.alpha(bitmap.getPixel(w - edge - 2, h - 2)));

            // Selector uses the actual translated native path, not the touch hit rectangle.
            bitmap.eraseColor(Color.TRANSPARENT);
            int dx = dp(context, 3), dy = dp(context, 5);
            int save = canvas.save();
            call(surface, "clipSelector", new Class[]{Canvas.class, Rect.class}, canvas, new Rect(dx, dy, dx + w, dy + h));
            canvas.drawColor(Color.RED);
            canvas.restoreToCount(save);
            assertEquals(Color.RED, bitmap.getPixel(w / 2 + dx, h / 2 + dy));
            assertEquals(flat ? Color.RED : Color.TRANSPARENT, bitmap.getPixel(dx, h / 2 + dy));
            assertEquals(first ? 0 : 255, Color.alpha(bitmap.getPixel(dx + edge + 1, dy + 1)));
            // Draw complete native row too: catches exceptions in native text/radio/switch drawing.
            bitmap.eraseColor(Color.TRANSPARENT);
            row.draw(canvas);
            assertTrue(Color.alpha(bitmap.getPixel(w / 2, h / 2)) > 0);
        } finally {
            bitmap.recycle();
        }
    }

    private static void verifyTouch(AttachedInterfaceTestHost host, Context context, boolean rtl) throws Exception {
        List<Object> rows = new ArrayList<>();
        List<Integer> clicks = new ArrayList<>();
        rows.add(item(context, 0, 11, "Open", null, false, true));
        rows.add(item(context, 1, 12, "Switch", null, false, true));
        rows.add(item(context, 2, 13, "Radio", null, true, true));
        rows.add(item(context, 0, 14, "Disabled", null, false, false));
        ViewGroup list = newList(context, rows, clicks);
        call(list, "setInstantClick", new Class[]{boolean.class}, true);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        host.attach(list);
        int width = dp(context, 320), height = dp(context, 400);
        list.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, width, height);
        assertEquals(4, list.getChildCount());
        for (int index = 0; index < 4; index++) {
            View row = list.getChildAt(index);
            assertEquals(index != 3, row.isEnabled());
            // Tap the outer inset, deliberately outside the drawn grouped plane
            // and nowhere near trailing switch or radio glyph.
            float x = rtl ? width - dp(context, 6) : dp(context, 6);
            float y = (row.getTop() + row.getBottom()) / 2f;
            long now = SystemClock.uptimeMillis();
            MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
            MotionEvent up = MotionEvent.obtain(now, now + 10, MotionEvent.ACTION_UP, x, y, 0);
            try {
                list.dispatchTouchEvent(down);
                list.dispatchTouchEvent(up);
            } finally {
                down.recycle();
                up.recycle();
            }
            assertEquals(Math.min(index + 1, 3), clicks.size());
        }
        assertEquals(List.of(11, 12, 13), clicks);
        clicks.clear();
        // Exercise the actual attached list accessibility delegate, not a
        // stand-in listener installed by the test. A row advertised as an
        // action must perform the same native route as a physical tap.
        for (int index = 0; index < 4; index++) {
            View row = list.getChildAt(index);
            AccessibilityNodeInfo node = row.createAccessibilityNodeInfo();
            try {
                assertEquals(index != 3,
                        node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
            } finally {
                node.recycle();
            }
            assertEquals(index != 3, row.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
            assertEquals(Math.min(index + 1, 3), clicks.size());
        }
        assertEquals(List.of(11, 12, 13), clicks);
    }

    @SuppressWarnings("unchecked")
    private static ViewGroup newList(Context context, List<Object> rows, List<Integer> clicks) throws Exception {
        ClassLoader loader = context.getClassLoader();
        Class<?> callback2 = loader.loadClass("org.telegram.messenger.Utilities$Callback2");
        Class<?> callback5 = loader.loadClass("org.telegram.messenger.Utilities$Callback5");
        Class<?> callback5Return = loader.loadClass("org.telegram.messenger.Utilities$Callback5Return");
        Class<?> provider = loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
        Object fill = Proxy.newProxyInstance(loader, new Class[]{callback2}, (proxy, method, args) -> {
            if (method.getName().equals("run")) ((List<Object>) args[0]).addAll(rows);
            return null;
        });
        Object click = Proxy.newProxyInstance(loader, new Class[]{callback5}, (proxy, method, args) -> {
            if (method.getName().equals("run")) clicks.add(args[0].getClass().getField("id").getInt(args[0]));
            return null;
        });
        Class<?> listType = loader.loadClass(PREFIX + "UniversalRecyclerView");
        ViewGroup list = (ViewGroup) listType.getConstructor(Context.class, int.class, int.class, callback2, callback5, callback5Return, provider)
                .newInstance(context, 0, 0, fill, click, null, null);
        Object adapter = listType.getField("adapter").get(list);
        call(adapter, "setYumiTideControlsEnabled", new Class[]{boolean.class}, true);
        call(adapter, "setYumiTideGroupedRowsEnabled", new Class[]{boolean.class}, true);
        return list;
    }

    private static Object item(Context context, int kind, int id, String title, String value, boolean checked, boolean enabled) throws Exception {
        Class<?> type = context.getClassLoader().loadClass(PREFIX + "UItem");
        String method = kind == 0 ? "asButton" : kind == 1 ? "asCheck" : "asRadio";
        Object item = type.getMethod(method, int.class, CharSequence.class).invoke(null, id, title);
        if (value != null) call(item, "setValue", new Class[]{CharSequence.class}, value);
        call(item, "setChecked", new Class[]{boolean.class}, checked);
        call(item, "setEnabled", new Class[]{boolean.class}, enabled);
        return item;
    }

    private static void bind(Context context, Object adapter, Object holder, int position) throws Exception {
        Class<?> holderType = context.getClassLoader().loadClass("androidx.recyclerview.widget.RecyclerView$ViewHolder");
        call(adapter, "onBindViewHolder", new Class[]{holderType, int.class}, holder, position);
    }

    private static View fieldView(View row, String name) throws Exception {
        Field field = row.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (View) field.get(row);
    }

    private static Object call(Object object, String name, Class<?>[] args, Object... values) throws Exception {
        Method method = object.getClass().getMethod(name, args);
        return method.invoke(object, values);
    }

    private static void measure(View row, int width) {
        row.forceLayout();
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        row.layout(0, 0, width, row.getMeasuredHeight());
    }

    private static int dp(Context context, float value) {
        return (int) Math.ceil(value * context.getResources().getDisplayMetrics().density);
    }
}
