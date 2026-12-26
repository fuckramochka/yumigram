package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.telegram.ui.Components.yumior.YumiorFormControls;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/** Attached native footer/secondary-action state and accessibility acceptance, with synthetic actions only. */
public class YumiorFormActionStatesTest {
    private static final int E = android.R.attr.state_enabled;
    private static final int F = android.R.attr.state_focused;
    private static final int P = android.R.attr.state_pressed;
    private static final int[] REST = {E}, FOCUS = {E,F}, PRESS = {E,P}, DISABLED_FOCUS = {F};

    @Test
    public void nativeButtonRolesAndNonTintedStates() throws Exception {
        Instrumentation inst = InstrumentationRegistry.getInstrumentation();
        Context context = inst.getTargetContext();
        assertEquals("Only isolated signed-out target may run this test",
                "me.yumigram.app.web.pickerqa", context.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(inst)) {
            FutureTask<Void> task = new FutureTask<>(() -> {
                for (YumiorTokens tokens : new YumiorTokens[] {
                        YumiorTokens.fromColors(0xffffffff,0xffffffff,0xff767676,0xff767676,0xff767676,0xff999999,0xffc00000),
                        YumiorTokens.fromColors(0xff000000,0xff111111,0xffbbbbbb,0xff888888,0xffaf91d5,0xff666666,0xffff4444)}) {
                    for (int mode = 0; mode < 3; mode++) verify(host, context, tokens, mode);
                }
                return null;
            });
            inst.runOnMainSync(task);
            task.get();
        }
    }

    private static void verify(AttachedInterfaceTestHost host, Context context, YumiorTokens tokens, int mode) {
        String label = "Synthetic form action";
        TextView action = new TextView(context);
        action.setText(label);
        AtomicInteger clicks = new AtomicInteger();
        action.setOnClickListener(v -> clicks.incrementAndGet());
        if (mode == 0) YumiorFormControls.plainAction(action, tokens);
        else YumiorFormControls.footerAction(action, tokens, mode == 2);
        int fill = mode == 0 ? tokens.surface : mode == 1 ? tokens.rowSurface : tokens.accent;
        int disabledFill = mode == 0 ? tokens.surface : tokens.rowSurface;
        host.attach(action);
        float density = context.getResources().getDisplayMetrics().density;
        int width = Math.round(density * 240);
        int height = Math.round(density * 64);
        action.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        action.layout(0,0,width,height);
        assertTrue(action.getMinimumHeight() >= Math.round(density * 48));
        assertTrue(action.requestFocusFromTouch());
        assertTrue(action.hasFocus());
        assertNativeNode(action, label, true);
        int idle = render(action, REST, fill, width, height);
        int focused = render(action, FOCUS, fill, width, height);
        int pressed = render(action, PRESS, fill, width, height);
        int disabled = render(action, DISABLED_FOCUS, disabledFill, width, height);
        assertTrue("Focus and press draw independently visible outlines", focused > idle && pressed > focused);
        assertEquals("Inactive action has no focus/press outline", idle, disabled);

        action.setEnabled(false);
        assertNativeNode(action, label, false);
        long now = SystemClock.uptimeMillis();
        for (int ev : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now,now,ev,width/2f,height/2f,0);
            try { action.dispatchTouchEvent(event); } finally {event.recycle();}
        }
        assertEquals("Disabled action must not dispatch native touch", 0, clicks.get());
        action.setEnabled(true);
        assertNativeNode(action, label, true);
        assertTrue(action.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
        assertEquals("Existing action dispatched once through native accessibility", 1, clicks.get());
    }

    private static void assertNativeNode(TextView action, String label, boolean enabled) {
        AccessibilityNodeInfo info = action.createAccessibilityNodeInfo();
        try {
            assertEquals("android.widget.Button", info.getClassName().toString());
            assertEquals(label, info.getText().toString());
            assertEquals(enabled, info.isEnabled());
            if(enabled) {
                assertTrue(info.isClickable());
                assertTrue(info.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
            }
        } finally { info.recycle(); }
    }

    /** Draw actual state-list background (not text) and verify unchanged center backing and label ink. */
    private static int render(TextView action, int[] state, int fill, int width, int height) {
        Drawable background = action.getBackground();
        background.setBounds(0,0,width,height);
        background.setState(state);
        Bitmap bitmap = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        try {
            background.draw(new Canvas(bitmap));
            assertEquals("No backing tint", fill, bitmap.getPixel(width/2,height/2));
            assertTrue("Label readable on actual resolved fill", YumiorTokens.contrast(
                    action.getTextColors().getColorForState(state,0), fill)>=4.5);
            // Ignore antialiased outer corners: count fully opaque non-fill pixels
            // in the middle third of each long edge instead.
            int count=0;
            for(int x=width/3;x<2*width/3;x++)for(int y=0;y<height;y++){
                int pixel=bitmap.getPixel(x,y);
                if((pixel>>>24)==255 && pixel!=fill) {
                    if (YumiorTokens.contrast(pixel,fill)>=3) count++;
                }
            }
            return count;
        } finally {bitmap.recycle();}
    }
}
