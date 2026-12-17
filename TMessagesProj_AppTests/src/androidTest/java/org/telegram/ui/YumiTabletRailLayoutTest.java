package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class YumiTabletRailLayoutTest {
    @Test
    public void appLocaleAlignsRailAndPagerWithoutFrameworkRtlMirroring() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        FutureTask<Void> assertion = new FutureTask<>(() -> {
            Context context = instrumentation.getTargetContext();
            Class<?> composition = context.getClassLoader().loadClass("org.telegram.ui.HomeComposition");
            Method railGravity = composition.getDeclaredMethod("railGravity", boolean.class);
            railGravity.setAccessible(true);
            Method indicator = composition.getDeclaredMethod("md3RailIndicatorLeft",
                    boolean.class, int.class, int.class, int.class, int.class, int.class);
            indicator.setAccessible(true);

            FrameLayout window = new FrameLayout(context);
            // Yumigram's manifest disables framework mirroring; its app language can still be RTL.
            window.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            View pager = new View(context);
            View rail = new View(context);
            window.addView(pager);
            window.addView(rail);

            final int railWidth = 88;
            final int insetLeft = 9;
            final int insetRight = 23;
            final boolean[] appDirections = {false, true, true, false};
            final int[] windowWidths = {800, 800, 1024, 1024};
            for (int i = 0; i < windowWidths.length; i++) {
                final boolean appRtl = appDirections[i];
                final int width = windowWidths[i];
                FrameLayout.LayoutParams pagerParams = new FrameLayout.LayoutParams(-1, -1, Gravity.FILL);
                pagerParams.leftMargin = insetLeft + (appRtl ? 6 : 100);
                pagerParams.rightMargin = insetRight + (appRtl ? 100 : 6);
                pager.setLayoutParams(pagerParams);
                FrameLayout.LayoutParams railParams = new FrameLayout.LayoutParams(
                        railWidth, -1, (int) railGravity.invoke(null, appRtl));
                railParams.leftMargin = appRtl ? 0 : insetLeft;
                railParams.rightMargin = appRtl ? insetRight : 0;
                rail.setLayoutParams(railParams);
                window.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
                window.layout(0, 0, width, 600);

                int indicatorLeft = (int) indicator.invoke(null, appRtl, railWidth, 6, 6, 2, 3);
                if (appRtl) {
                    assertEquals(width - insetRight, rail.getRight());
                    assertTrue(rail.getLeft() >= pager.getRight());
                    assertEquals(railWidth - 6 - 2, indicatorLeft + 3);
                } else {
                    assertEquals(insetLeft, rail.getLeft());
                    assertTrue(rail.getRight() <= pager.getLeft());
                    assertEquals(6 + 2, indicatorLeft);
                }
            }
            return null;
        });
        instrumentation.runOnMainSync(assertion);
        assertion.get();
    }
}
