package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.text.Layout;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

import static org.junit.Assert.*;

/**
 * Signed-out, attached Android acceptance of production Yumior controls.
 * The fixture owns synthetic callback IDs and states, not settings/account data.
 * It is not an end-to-end settings navigation or TalkBack utterance test.
 */
public class YumiorNativeControlsTest {
    private static final String PREFIX = "org.telegram.ui.Components.yumior.";
    private static final String TITLE = "A long translated setting label that must remain fully readable";
    private static final String VALUE = "A longer translated value that must wrap below the title";
    private static final CharSequence[] SHORT = {"Small", "Default", "Large"};
    private static final CharSequence[] FULL = {
            "A small preview with a longer accessible name",
            "Default size with a longer accessible name",
            "A large preview with a longer accessible name"};
    private static final int[] IDS = {101, 202, 303};

    @Test
    public void actualControlsAcrossWidthFontDirectionAndTheme() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        assertEquals("Only the disposable, signed-out QA package may attach this test",
                "me.yumigram.app.web.pickerqa", target.getPackageName());
        ClassLoader loader = target.getClassLoader();
        Field rtlField = loader.loadClass("org.telegram.messenger.LocaleController").getField("isRTL");
        boolean originalRtl = onMain(instrumentation, () -> rtlField.getBoolean(null));
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            for (int widthDp : new int[]{320, 412}) {
                for (float font : new float[]{1f, 2f}) {
                    for (boolean rtl : new boolean[]{false, true}) {
                        for (boolean dark : new boolean[]{false, true}) {
                            String caseName = widthDp + "dp/" + font + "/rtl=" + rtl + "/dark=" + dark;
                            Context context = scopedContext(target, widthDp, font);
                            Object provider = onMain(instrumentation, () -> {
                                rtlField.setBoolean(null, rtl);
                                return themedProvider(loader, dark);
                            });
                            verifyChoice(instrumentation, host, context, provider, widthDp, rtl, caseName);
                            verifyRow(instrumentation, host, context, provider, widthDp, rtl, false, caseName);
                            verifyRow(instrumentation, host, context, provider, widthDp, rtl, true, caseName);
                        }
                    }
                }
            }
        } finally {
            onMain(instrumentation, () -> { rtlField.setBoolean(null, originalRtl); return null; });
        }
    }

    private static Context scopedContext(Context target, int widthDp, float fontScale) {
        Configuration configuration = new Configuration(target.getResources().getConfiguration());
        configuration.fontScale = fontScale;
        configuration.screenWidthDp = widthDp;
        configuration.smallestScreenWidthDp = widthDp;
        return target.createConfigurationContext(configuration);
    }

    private static <T> T onMain(Instrumentation instrumentation, Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        instrumentation.runOnMainSync(task);
        return task.get();
    }

    private static Class<?> providerClass(ClassLoader loader) throws Exception {
        return loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
    }

    /** Per-control provider only; no global theme or persistent settings mutation. */
    private static Object themedProvider(ClassLoader loader, boolean dark) throws Exception {
        Class<?> theme = loader.loadClass("org.telegram.ui.ActionBar.Theme");
        Class<?> provider = providerClass(loader);
        int background = dark ? 0xff17151a : 0xfff9f8f7;
        int text = dark ? 0xffededee : 0xff242124;
        int secondary = dark ? 0xffb1abaf : 0xff666066;
        int extremeAccent = dark ? 0xff100021 : 0xfffafff5;
        int accentKey = theme.getField("key_windowBackgroundWhiteBlueText").getInt(null);
        int primaryKey = theme.getField("key_windowBackgroundWhiteBlackText").getInt(null);
        int secondaryKey = theme.getField("key_windowBackgroundWhiteGrayText").getInt(null);
        int outlineKey = theme.getField("key_windowBackgroundWhiteGrayText4").getInt(null);
        int errorKey = theme.getField("key_text_RedRegular").getInt(null);
        return Proxy.newProxyInstance(loader, new Class<?>[]{provider}, (self, method, args) -> {
            switch (method.getName()) {
                case "getColor":
                case "getCurrentColor":
                case "getColorOrDefault":
                    int key = (Integer) args[0];
                    return key == accentKey ? extremeAccent : key == primaryKey ? text
                            : key == secondaryKey || key == outlineKey ? secondary
                            : key == errorKey ? 0xffd64c55 : background;
                case "isDark": return dark;
                case "isCompactMode":
                case "hasGradientService": return false;
                case "getPaint": return new android.graphics.Paint();
                case "equals": return self == args[0];
                case "hashCode": return System.identityHashCode(self);
                case "toString": return "Synthetic isolated Yumior palette";
                default: return null;
            }
        });
    }

    private static LinearLayout createChoice(Context context, Object provider, int selected, IntConsumer callback)
            throws Exception {
        ClassLoader loader = context.getClassLoader();
        Class<?> group = loader.loadClass(PREFIX + "YumiorChoiceGroup");
        Class<?> marker = loader.loadClass(PREFIX + "YumiorChoiceGroup$MarkerMode");
        Object densityMarker = null;
        for (Object value : marker.getEnumConstants()) {
            if ("DENSITY".equals(((Enum<?>) value).name())) densityMarker = value;
        }
        assertNotNull(densityMarker);
        Method create = group.getMethod("create", Context.class, providerClass(loader),
                CharSequence[].class, CharSequence[].class, int[].class, int.class, marker, IntConsumer.class);
        return (LinearLayout) create.invoke(null, context, provider, SHORT, FULL, IDS, selected, densityMarker, callback);
    }

    private static void verifyChoice(Instrumentation inst, AttachedInterfaceTestHost host, Context context,
                                     Object provider, int widthDp, boolean rtl, String label) throws Exception {
        AtomicInteger selected = new AtomicInteger(-1);
        AtomicInteger calls = new AtomicInteger();
        LinearLayout group = onMain(inst, () -> {
            LinearLayout actual = createChoice(context, provider, IDS[0], id -> {
                selected.set(id);
                calls.incrementAndGet();
            });
            assertNotNull(actual);
            host.attach(actual);
            measureNatural(actual, widthDp);
            checkChoice(actual, provider, widthDp, rtl, IDS[0], label);
            return actual;
        });
        inst.waitForIdleSync();
        onMain(inst, () -> {
            // Reapply the requested test width after the real attached window's layout pass.
            measureNatural(group, widthDp);
            RadioButton button = (RadioButton) group.getChildAt(1);
            assertTrue(label, button.isFocusable());
            // Real native focus (not an artificially set selected bit). The
            // non-touch focus path is allowed on this disposable test window.
            assertTrue(label + " cannot focus option", button.requestFocusFromTouch());
            assertTrue(label, button.isFocused());
            long focused = assertDraws(button, label + " focused");
            button.setPressed(true);
            long pressed = assertDraws(button, label + " pressed");
            assertNotEquals(label + " focus/press paint identical", focused, pressed);
            button.setPressed(false);
            button.clearFocus();
            tap(group, button.getLeft() + button.getWidth() / 2f, button.getTop() + button.getHeight() / 2f);
            return null;
        });
        inst.waitForIdleSync();
        assertEquals(label + " click callback ID", IDS[1], selected.get());
        assertEquals(label + " duplicate callback", 1, calls.get());
        onMain(inst, () -> {
            // Production intentionally defers checked-state ownership to the adapter.
            assertTrue(label, ((RadioButton) group.getChildAt(0)).isChecked());
            assertFalse(label, ((RadioButton) group.getChildAt(1)).isChecked());
            LinearLayout rebound = createChoice(context, provider, selected.get(), id -> calls.incrementAndGet());
            host.attach(rebound);
            measureNatural(rebound, widthDp);
            checkChoice(rebound, provider, widthDp, rtl, IDS[1], label + " rebind");
            return null;
        });
    }

    private static void checkChoice(LinearLayout group, Object provider, int widthDp, boolean rtl, int checked, String label)
            throws Exception {
        assertEquals(label, 3, group.getChildCount());
        assertEquals(label, pixels(group.getContext(), widthDp), group.getWidth());
        boolean horizontal = widthDp >= 412 && group.getResources().getConfiguration().fontScale == 1f;
        assertEquals(label, horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL, group.getOrientation());
        ClassLoader loader = group.getContext().getClassLoader();
        Class<?> tokensType = loader.loadClass(PREFIX + "YumiorTokens");
        Object tokens = tokensType.getMethod("resolve", providerClass(loader)).invoke(null, provider);
        int rowFill = tokensType.getField("rowSurface").getInt(tokens);
        int accent = tokensType.getField("accent").getInt(tokens);
        int selectedFill = (Integer) tokensType.getMethod("mix", int.class, int.class, double.class)
                .invoke(null, rowFill, accent, .10);
        Method contrast = tokensType.getMethod("contrast", int.class, int.class);
        int checkedCount = 0;
        for (int i = 0; i < 3; i++) {
            RadioButton button = (RadioButton) group.getChildAt(i);
            assertEquals(label, IDS[i], button.getId());
            assertEquals(label, horizontal ? SHORT[i] : FULL[i], button.getText().toString());
            assertEquals(label, FULL[i], button.getContentDescription().toString());
            assertBounds(group, button, label);
            assertTrue(label, button.getHeight() >= pixels(button.getContext(), 48));
            assertTrue(label, button.getWidth() >= pixels(button.getContext(), 48));
            assertFullLabel(button, label);
            assertScaledSp(button, 14, label);
            assertTrue(label + " label contrast below target",
                    (Double) contrast.invoke(null, button.getCurrentTextColor(),
                            button.isChecked() ? selectedFill : rowFill) >= 4.5);
            if (button.isChecked()) checkedCount++;
            assertNode(button, "android.widget.RadioButton", IDS[i] == checked, label);
            if (i > 0) {
                View previous = group.getChildAt(i - 1);
                assertTrue(label, horizontal
                        ? (rtl ? button.getRight() <= previous.getLeft() : button.getLeft() >= previous.getRight())
                        : button.getTop() >= previous.getBottom());
            }
        }
        assertEquals(label, 1, checkedCount);
    }

    private static void verifyRow(Instrumentation inst, AttachedInterfaceTestHost host, Context context,
                                  Object provider, int widthDp, boolean rtl, boolean isSwitch, String label) throws Exception {
        AtomicInteger clicks = new AtomicInteger();
        ViewGroup row = onMain(inst, () -> {
            ClassLoader loader = context.getClassLoader();
            Object bridge = loader.loadClass(PREFIX + "YumiorControls")
                    .getConstructor(providerClass(loader)).newInstance(provider);
            Class<?> rowClass = loader.loadClass(isSwitch
                    ? "org.telegram.ui.Cells.TextCheckCell" : "org.telegram.ui.Cells.DialogRadioCell");
            ViewGroup v = (ViewGroup) (isSwitch
                    ? rowClass.getConstructor(Context.class, int.class, boolean.class, providerClass(loader))
                        .newInstance(context, 21, false, bridge)
                    : rowClass.getConstructor(Context.class, boolean.class, providerClass(loader))
                        .newInstance(context, false, bridge));
            rowClass.getMethod("setTideGroupedRow", boolean.class).invoke(v, true);
            if (isSwitch) {
                rowClass.getMethod("setTextAndValueAndCheck", String.class, String.class,
                        boolean.class, boolean.class, boolean.class).invoke(v, TITLE, VALUE, false, true, false);
            } else {
                rowClass.getMethod("setScalableText", boolean.class).invoke(v, true);
                rowClass.getMethod("setTextAndValue", CharSequence.class, CharSequence.class,
                        boolean.class, boolean.class).invoke(v, TITLE, VALUE, false, false);
            }
            // Actual adapter owns the setting action. Use an isolated callback
            // to exercise full row touch with no preference/account write.
            v.setFocusable(true);
            v.setOnClickListener(ignored -> {
                clicks.incrementAndGet();
                try {
                    if (isSwitch) rowClass.getMethod("setChecked", boolean.class).invoke(v, true);
                    else rowClass.getMethod("setChecked", boolean.class, boolean.class).invoke(v, true, false);
                } catch (Exception e) { throw new AssertionError(e); }
            });
            host.attach(v);
            measureNatural(v, widthDp);
            verifyRowLayout(v, rtl, isSwitch, label);
            return v;
        });
        inst.waitForIdleSync();
        onMain(inst, () -> {
            measureNatural(row, widthDp);
            assertNode(row, isSwitch ? "android.widget.Switch" : "android.widget.RadioButton", false, label);
            assertDraws(row, label);
            TextView title = (TextView) privateField(row, "textView");
            // Touch the title text, not the tiny painted switch/radio indicator.
            tap(row, title.getLeft() + title.getWidth() / 2f, title.getTop() + title.getHeight() / 2f);
            return null;
        });
        inst.waitForIdleSync();
        assertEquals(label + " whole row callback", 1, clicks.get());
        onMain(inst, () -> {
            assertNode(row, isSwitch ? "android.widget.Switch" : "android.widget.RadioButton", true, label);
            if (isSwitch) {
                Object control = privateField(row, "checkBox");
                Method scoped = control.getClass().getDeclaredMethod("usesTidePlainRenderer");
                scoped.setAccessible(true);
                assertEquals(label, true, scoped.invoke(control));
                control.getClass().getMethod("setChecked", boolean.class, boolean.class).invoke(control, true, false);
                assertEquals(label, 1f, (Float) control.getClass().getMethod("getProgress").invoke(control), 0f);
                assertDraws((View) control, label + " checked switch");
            }
            return null;
        });
    }

    private static void verifyRowLayout(ViewGroup row, boolean rtl, boolean isSwitch, String label) throws Exception {
        TextView title = (TextView) privateField(row, "textView");
        TextView value = (TextView) privateField(row, "valueTextView");
        View indicator = (View) privateField(row, isSwitch ? "checkBox" : "radioButton");
        assertTrue(label, row.getHeight() >= pixels(row.getContext(), 48));
        for (View child : new View[]{title, value, indicator}) assertBounds(row, child, label);
        assertFullLabel(title, label);
        assertFullLabel(value, label);
        assertScaledSp(title, 16, label);
        assertScaledSp(value, 13, label);
        assertTrue(label, title.getBottom() <= value.getTop());
        assertTrue(label, rtl ? indicator.getRight() <= title.getLeft() : indicator.getLeft() >= title.getRight());
        assertEquals(label, View.IMPORTANT_FOR_ACCESSIBILITY_NO, title.getImportantForAccessibility());
        assertEquals(label, View.IMPORTANT_FOR_ACCESSIBILITY_NO, value.getImportantForAccessibility());
        assertEquals(label, View.IMPORTANT_FOR_ACCESSIBILITY_NO, indicator.getImportantForAccessibility());
    }

    private static Object privateField(Object obj, String field) throws Exception {
        Field f = obj.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return f.get(obj);
    }

    private static int pixels(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private static void measureNatural(View view, int widthDp) {
        int width = pixels(view.getContext(), widthDp);
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        assertTrue(view.isAttachedToWindow());
        assertEquals(width, view.getWidth());
    }

    private static void assertBounds(ViewGroup parent, View child, String label) {
        assertTrue(label + " empty or clipped child", child.getWidth() > 0 && child.getHeight() > 0
                && child.getLeft() >= 0 && child.getTop() >= 0
                && child.getRight() <= parent.getWidth() && child.getBottom() <= parent.getHeight());
    }

    private static void assertScaledSp(TextView text, float sp, String label) {
        float expected = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp,
                text.getResources().getDisplayMetrics());
        assertEquals(label + " font scale ignored", expected, text.getTextSize(), .51f);
    }

    private static void assertFullLabel(TextView text, String label) {
        Layout layout = text.getLayout();
        assertNotNull(label, layout);
        assertTrue(label, layout.getLineCount() > 0);
        assertEquals(label, text.length(), layout.getLineEnd(layout.getLineCount() - 1));
        assertTrue(label + " text exceeds vertical bounds", layout.getHeight()
                <= text.getHeight() - text.getCompoundPaddingTop() - text.getCompoundPaddingBottom());
        for (int line = 0; line < layout.getLineCount(); line++) {
            assertEquals(label + " ellipsized", 0, layout.getEllipsisCount(line));
        }
    }

    private static void assertNode(View view, String klass, boolean checked, String label) {
        AccessibilityNodeInfo node = view.createAccessibilityNodeInfo();
        try {
            assertEquals(label, klass, node.getClassName().toString());
            assertTrue(label, node.isCheckable());
            assertEquals(label, checked, node.isChecked());
            assertTrue(label, node.isClickable() && node.isEnabled());
            assertTrue(label, node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
        } finally {
            node.recycle();
        }
    }

    /** Android MotionEvent dispatch, not performClick() or a direct callback invocation. */
    private static void tap(View view, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, x, y, 0);
        try {
            assertTrue(view.dispatchTouchEvent(down));
            assertTrue(view.dispatchTouchEvent(up));
        } finally {
            down.recycle();
            up.recycle();
        }
    }

    private static long assertDraws(View view, String label) {
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            view.draw(new Canvas(bitmap));
            Set<Integer> colors = new HashSet<>();
            int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
            bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
            long hash = 1;
            for (int color : pixels) {
                if (colors.size() < 2 && (color >>> 24) != 0) colors.add(color);
                hash = hash * 31 + color;
            }
            assertTrue(label + " native drawing has no visible differentiated content", colors.size() >= 2);
            return hash;
        } finally {
            bitmap.recycle();
        }
    }
}
