package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/** Real native appearance-strip layout (no authenticated account or style mutation). */
public class YumiorPreviewDirectionTest {
    @Test
    public void physicalRtlPreservesLogicalOrderAndOffset() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        assertEquals("Use only the isolated QA application",
                "me.yumigram.app.web.pickerqa", context.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> task = new FutureTask<>(() -> {
                for (boolean rtl : new boolean[]{false, true}) verify(context, host, rtl);
                return null;
            });
            instrumentation.runOnMainSync(task);
            task.get();
        }
    }

    private static void verify(Context context, AttachedInterfaceTestHost host, boolean rtl) throws Exception {
        Class<?> type = context.getClassLoader().loadClass("org.telegram.ui.YumiorPreviewStrip");
        Constructor<?> ctor = type.getDeclaredConstructor(Context.class, boolean.class, int.class);
        ctor.setAccessible(true);
        Method rowMethod = method(type, "row");
        Method logical = method(type, "offsetFromStart");
        Method direction = method(type, "isAppRtl");
        Method center = method(type, "centerChild", View.class, boolean.class);
        HorizontalScrollView strip = (HorizontalScrollView) ctor.newInstance(context, rtl, 0);
        strip.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        LinearLayout row = (LinearLayout) rowMethod.invoke(strip);
        View[] children = addRows(context, row);
        host.attach(strip);
        int wide = dp(context, 220), narrow = dp(context, 160), height = dp(context, 56);
        size(strip, wide, height);
        assertTrue(strip.isHorizontalScrollBarEnabled());
        assertTrue(strip.isScrollbarFadingEnabled());
        assertEquals(View.SCROLLBARS_INSIDE_OVERLAY, strip.getScrollBarStyle());
        assertEquals(View.LAYOUT_DIRECTION_LTR, strip.getLayoutDirection());
        assertEquals(View.LAYOUT_DIRECTION_LTR, row.getLayoutDirection());
        assertEquals(rtl, direction.invoke(strip));
        assertTrue("Synthetic native strip must overflow its viewport", max(strip, row) > 0);
        for (int n = 0; n < children.length; n++) {
            assertSame("Logical child order unchanged", children[n], row.getChildAt(n));
            assertEquals(dp(context, 96), children[n].getWidth());
            if (n != 0) assertTrue("Physical order follows app RTL, not framework direction",
                    rtl ? children[n].getRight() < children[n - 1].getLeft()
                            : children[n - 1].getRight() < children[n].getLeft());
        }
        assertEquals(rtl ? max(strip, row) : 0, strip.getScrollX());
        assertEquals(0, logical.invoke(strip));

        int logicalOffset = dp(context, 60);
        assertTrue(max(strip, row) > logicalOffset);
        strip.scrollTo(rtl ? max(strip, row) - logicalOffset : logicalOffset, 0);
        assertEquals(logicalOffset, logical.invoke(strip));
        size(strip, narrow, height);
        assertEquals("Same logical scroll after width resize", logicalOffset, logical.invoke(strip));
        assertEquals(rtl ? max(strip, row) - logicalOffset : logicalOffset, strip.getScrollX());
        size(strip, narrow, height);
        assertEquals("Repeat layout must not move scroll", logicalOffset, logical.invoke(strip));

        // Rebuild under the opposite app language direction, just as a
        // settings view replacement does. The old physical pixel is not a
        // logical start offset, but the component-owned offset is portable.
        HorizontalScrollView rebuilt = (HorizontalScrollView) ctor.newInstance(context, !rtl, logical.invoke(strip));
        rebuilt.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        LinearLayout rebuiltRow = (LinearLayout) rowMethod.invoke(rebuilt);
        View[] rebuiltChildren = addRows(context, rebuiltRow);
        host.attach(rebuilt);
        size(rebuilt, wide, height);
        assertEquals(logicalOffset, logical.invoke(rebuilt));
        assertEquals(!rtl ? max(rebuilt, rebuiltRow) - logicalOffset : logicalOffset, rebuilt.getScrollX());

        View middle = rebuiltChildren[2];
        center.invoke(rebuilt, middle, false); // reduced-motion path: actual native scroll, not animation
        int centerX = rebuiltRow.getLeft() + middle.getLeft() - (rebuilt.getWidth() - middle.getWidth()) / 2;
        assertEquals(Math.max(0, Math.min(max(rebuilt, rebuiltRow), centerX)), rebuilt.getScrollX());
        size(rebuilt, dp(context, 800), height);
        assertEquals(0, max(rebuilt, rebuiltRow));
        assertEquals(0, rebuilt.getScrollX());
        assertEquals(0, logical.invoke(rebuilt));
    }

    private static Method method(Class<?> type, String name, Class<?>... args) throws Exception {
        Method method = type.getDeclaredMethod(name, args);
        method.setAccessible(true);
        return method;
    }

    private static View[] addRows(Context context, LinearLayout row) {
        View[] children = new View[5];
        for (int n = 0; n < children.length; n++) {
            children[n] = new View(context);
            children[n].setContentDescription("Sample option " + n);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(context, 96), dp(context, 48));
            lp.rightMargin = dp(context, 6);
            row.addView(children[n], lp);
        }
        return children;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static int max(HorizontalScrollView strip, LinearLayout row) {
        return Math.max(0, row.getWidth() + strip.getPaddingLeft() + strip.getPaddingRight() - strip.getWidth());
    }

    private static void size(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }
}
