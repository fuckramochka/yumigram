package org.telegram.ui;

import android.app.Activity;
import android.app.Dialog;
import android.app.Instrumentation;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.Components.YumiApiKeyBottomSheet;
import org.telegram.ui.Components.yumior.YumiorControls;
import org.telegram.ui.Components.yumior.YumiorDialogActions;
import org.telegram.ui.Components.yumior.YumiorFormControls;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Real settings-owned Android views, not a screenshot mock or a host layout model.
 * Only the throwaway pickerqa target is allowed; never click the API save,
 * clipboard, or browser actions and never enter an authenticated Activity.
 */
public class YumiorNativeFormsTest {
    @Test
    public void syntheticFormAndNativeModalAtShortViewportLargeTextRtl() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        assertEquals("Use the isolated QA target", "me.yumigram.app.web.pickerqa",
                instrumentation.getTargetContext().getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> task = new FutureTask<>(() -> {
                // The host is deliberately signed out. Obtain its real window's Activity,
                // rather than constructing a Dialog from an application context.
                Activity activity = (Activity) field(AttachedInterfaceTestHost.class, "activity").get(host);
                boolean oldRtl = LocaleController.isRTL;
                try {
                    for (boolean rtl : new boolean[]{false, true}) {
                        LocaleController.isRTL = rtl;
                        Context context = narrowContext(activity, rtl);
                        YumiorControls provider = new YumiorControls(null);
                        verifyFieldView(context, host, provider, rtl);
                        verifyApiSheetContent(context, host, provider);
                        verifyNativeDialog(activity, context, provider);
                    }
                } finally {
                    LocaleController.isRTL = oldRtl;
                }
                return null;
            });
            instrumentation.runOnMainSync(task);
            task.get();
        }
    }

    private static Context narrowContext(Activity activity, boolean rtl) {
        Configuration config = new Configuration(activity.getResources().getConfiguration());
        config.screenWidthDp = 320;
        config.smallestScreenWidthDp = 320;
        config.screenHeightDp = 240;
        config.fontScale = 2f;
        config.setLayoutDirection(rtl ? new java.util.Locale("ar") : java.util.Locale.ENGLISH);
        ContextThemeWrapper wrapper = new ContextThemeWrapper(activity, android.R.style.Theme_Material_Light_NoActionBar);
        wrapper.applyOverrideConfiguration(config);
        return wrapper;
    }

    private static int px(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private static void layout(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        assertTrue(view.getMeasuredWidth() > 0 && view.getMeasuredHeight() > 0);
    }

    private static void draw(View view) {
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            view.draw(new Canvas(bitmap));
            boolean pixels = false;
            for (int x = 0; x < bitmap.getWidth() && !pixels; x += Math.max(1, bitmap.getWidth()/12)) {
                for (int y = 0; y < bitmap.getHeight(); y += Math.max(1, bitmap.getHeight()/12)) {
                    if (bitmap.getPixel(x, y) != 0) { pixels = true; break; }
                }
            }
            assertTrue("The actual form draws visible content", pixels);
        } finally { bitmap.recycle(); }
    }

    private static void verifyFieldView(Context context, AttachedInterfaceTestHost host,
                                        YumiorControls provider, boolean rtl) {
        EditText field = new EditText(context);
        field.setText("Synthetic display name");
        field.setHint("Name");
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        int inputType = field.getInputType();
        View wrapped = YumiorFormControls.dialogInput(field, provider, false, false);
        host.attach(wrapped);
        layout(wrapped, px(context, 320), px(context, 180));
        assertEquals("Synthetic display name", field.getText().toString());
        assertEquals(inputType, field.getInputType());
        assertEquals(rtl ? Gravity.RIGHT : Gravity.LEFT, field.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
        assertTrue(field.getHeight() >= px(context, 48));
        assertTrue(field.getTextSize() > px(context, 17));
        assertTrue(field.requestFocus());
        assertTrue(field.hasFocus());
        assertTrue(field.getBackground().isStateful());
        EditorInfo info = new EditorInfo();
        assertNotNull("Real editable view can negotiate an IME connection", field.onCreateInputConnection(info));
        assertEquals(inputType, info.inputType);
        assertTrue(field.createAccessibilityNodeInfo().isEditable());
        draw(wrapped);
    }

    private static void verifyApiSheetContent(Context context, AttachedInterfaceTestHost host,
                                              YumiorControls provider) throws Exception {
        AtomicInteger callback = new AtomicInteger();
        // Synthetic text stays transient: do not click Save, even when disabled.
        YumiApiKeyBottomSheet sheet = new YumiApiKeyBottomSheet(context, "qa-fixture-text", provider,
                key -> callback.incrementAndGet());
        ScrollView scroll = (ScrollView) field(BottomSheet.class, "customView").get(sheet);
        assertNotNull(scroll);
        host.attach(scroll);
        layout(scroll, px(context, 320), px(context, 240));
        LinearLayout root = (LinearLayout) scroll.getChildAt(0);
        EditText input = (EditText) field(YumiApiKeyBottomSheet.class, "inputField").get(sheet);
        assertEquals(View.TEXT_DIRECTION_LTR, input.getTextDirection());
        assertTrue(input.getTransformationMethod() instanceof PasswordTransformationMethod);
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, input.getInputType() & InputType.TYPE_MASK_VARIATION);
        if (android.os.Build.VERSION.SDK_INT >= 26) assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO, input.getImportantForAutofill());
        assertTrue(input.getHeight() >= px(context, 48));
        assertTrue(input.getWidth() > px(context, 240));
        assertTrue(input.requestFocus());
        input.setSelection(3);
        EditorInfo info = new EditorInfo();
        assertNotNull(input.onCreateInputConnection(info));
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, info.inputType & InputType.TYPE_MASK_VARIATION);

        LinearLayout inputContainer = (LinearLayout) input.getParent();
        LinearLayout actions = (LinearLayout) inputContainer.getChildAt(1);
        TextView reveal = (TextView) actions.getChildAt(0);
        assertTrue(reveal.getWidth() >= input.getWidth());
        assertTrue(reveal.getHeight() >= px(context, 48));
        assertTrue(reveal.performClick()); // local reveal only
        assertNull(input.getTransformationMethod());
        assertEquals(3, input.getSelectionStart());
        assertTrue(reveal.performClick());
        assertTrue(input.getTransformationMethod() instanceof PasswordTransformationMethod);
        assertEquals("qa-fixture-text", input.getText().toString());
        LinearLayout footer = (LinearLayout) root.getChildAt(root.getChildCount() - 1);
        assertEquals(LinearLayout.VERTICAL, footer.getOrientation());
        assertEquals(2, footer.getChildCount());
        assertTrue("Short viewport scrolls instead of clipping footer forever", root.getHeight() > scroll.getHeight());
        for (int i = 0; i < footer.getChildCount(); i++) {
            View action = footer.getChildAt(i);
            assertTrue(action.getHeight() >= px(context, 48));
            assertTrue(action.getWidth() >= px(context, 240));
            scrollToAction(scroll, action);
            assertTrue(action.createAccessibilityNodeInfo().isClickable());
        }
        assertEquals(0, callback.get());
        draw(scroll);
        // This sheet was never shown: detach the synthetic view, no real save/dismiss.
        host.attach(new View(context));
    }

    private static void scrollToAction(ScrollView scroll, View action) {
        Rect bounds = new Rect(0, 0, action.getWidth(), action.getHeight());
        scroll.offsetDescendantRectToMyCoords(action, bounds);
        // The descendant rectangle is in the ScrollView's content coordinate
        // space. Its own scroll position defines the visible interval.
        scroll.scrollTo(0, bounds.top);
        int top = scroll.getScrollY();
        assertTrue("Action is reachable by scrolling: " + bounds,
                bounds.bottom > top && bounds.top < top + scroll.getHeight());
    }

    private static void verifyNativeDialog(Activity activity, Context context, YumiorControls provider) throws Exception {
        YumiSettingsActivity owner = new YumiSettingsActivity();
        // Supply only the host Activity to the real finishSettingsDialog guard.
        // No application fragment lifecycle, navigation or account is opened.
        INavigationLayout navigation = (INavigationLayout) Proxy.newProxyInstance(
                INavigationLayout.class.getClassLoader(), new Class<?>[]{INavigationLayout.class},
                (object, method, args) -> {
                    if (method.getName().equals("getParentActivity")) return activity;
                    throw new AssertionError("Unexpected navigation call " + method.getName());
                });
        field(BaseFragment.class, "parentLayout").set(owner, navigation);
        field(BaseFragment.class, "isPaused").setBoolean(owner, false);
        Method retire = YumiSettingsActivity.class.getDeclaredMethod("finishSettingsDialog", DialogInterface.class);
        retire.setAccessible(true);
        AtomicInteger clicks = new AtomicInteger();
        final AlertDialog[] second = new AlertDialog[1];
        AlertDialog first = new AlertDialog.Builder(context, provider)
                .setTitle("Synthetic settings review with a sufficiently long title")
                .setMessage("Review these test values. ".repeat(20))
                .setNegativeButton("Cancel this review", null)
                .setPositiveButton("Confirm synthetic review and proceed", (dialog, which) -> {
                    try {
                        assertEquals(Dialog.BUTTON_POSITIVE, which);
                        assertTrue((boolean) retire.invoke(owner, dialog));
                        assertTrue(dialog.isDismissed());
                        assertFalse(dialog.isShowing());
                        clicks.incrementAndGet();
                        second[0] = new AlertDialog.Builder(activity, provider)
                                .setMessage("Next synthetic step").setPositiveButton("OK", null).create();
                        second[0].show();
                        owner.setVisibleDialog(second[0]);
                        assertFalse((boolean) retire.invoke(owner, dialog));
                    } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
                }).create();
        try {
            first.show();
            owner.setVisibleDialog(first);
            View nativeContent = (View) field(AlertDialog.class, "containerView").get(first);
            layout(nativeContent, px(context, 320), px(context, 240));
            View positive = first.getButton(Dialog.BUTTON_POSITIVE);
            View negative = first.getButton(Dialog.BUTTON_NEGATIVE);
            assertNotNull(positive);
            assertNotNull(negative);
            assertTrue(positive.getHeight() >= px(context, 48));
            assertTrue(negative.getHeight() >= px(context, 48));
            assertTrue(positive.getTop() >= negative.getBottom());
            YumiorDialogActions footer = (YumiorDialogActions) positive.getParent().getParent();
            ScrollView body = (ScrollView) field(AlertDialog.class, "contentScrollView").get(first);
            assertTrue(footer.getHeight() > 0);
            assertTrue("Long body retains a scroll viewport", body.getHeight() > 0);
            scrollToAction(footer, positive);
            assertTrue(positive.requestFocusFromTouch());
            assertTrue(positive.hasFocus());
            positive.setEnabled(false);
            assertFalse(positive.createAccessibilityNodeInfo().isEnabled());
            // Native disabled touch handling, not performClick() which bypasses enabled.
            touch(positive);
            assertEquals(0, clicks.get());
            assertTrue(first.isShowing());
            positive.setEnabled(true);
            assertTrue(positive.createAccessibilityNodeInfo().isEnabled());
            draw(nativeContent);
            assertTrue(positive.performClick());
            assertEquals(1, clicks.get());
            assertFalse(first.isShowing());
            assertNotNull(second[0]);
            assertTrue(second[0].isShowing());
        } finally {
            if (first.isShowing()) first.dismiss();
            if (second[0] != null && second[0].isShowing()) second[0].dismiss();
        }
    }

    private static void touch(View view) {
        long t = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(t, t, action, view.getWidth()/2f, view.getHeight()/2f, 0);
            try { view.dispatchTouchEvent(event); } finally { event.recycle(); }
        }
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
