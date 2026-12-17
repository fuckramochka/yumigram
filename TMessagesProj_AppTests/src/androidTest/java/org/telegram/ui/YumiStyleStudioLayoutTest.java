package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.assertTrue;

public class YumiStyleStudioLayoutTest {
    @Test
    public void largeFontStudioKeepsItsActionsVisibleOnRotation() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        FutureTask<Void> check = new FutureTask<>(() -> {
            Context target = instrumentation.getTargetContext();
            Configuration configuration = new Configuration(target.getResources().getConfiguration());
            configuration.fontScale = 2f;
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
                LinearLayout root = (LinearLayout) getRoot.invoke(studio);
                verifyViewport(root, density, 320, 600);
                // Re-measure the same production hierarchy, as when the window rotates.
                verifyViewport(root, density, 600, 296);
                verifyViewport(root, density, 320, 600);
            }
            return null;
        });
        instrumentation.runOnMainSync(check);
        check.get();
    }

    private static void verifyViewport(LinearLayout root, float density, int widthDp, int heightDp) {
        int width = Math.round(widthDp * density);
        int height = Math.round(heightDp * density);
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());

        HorizontalScrollView tabs = (HorizontalScrollView) root.getChildAt(1);
        ScrollView preview = (ScrollView) root.getChildAt(2);
        LinearLayout actions = (LinearLayout) root.getChildAt(3);
        assertTrue(tabs.getBottom() <= preview.getTop());
        assertTrue(preview.getHeight() > 0 && preview.getBottom() <= actions.getTop());
        assertTrue("The actions must remain inside the sheet, not below the scroll view",
                actions.getBottom() <= root.getHeight() && root.getHeight() <= height);
        for (int i = 0; i < actions.getChildCount(); i++) {
            assertTrue("Buttons keep the 48 dp touch target", actions.getChildAt(i).getHeight() >= Math.round(48 * density));
            assertTrue(actions.getChildAt(i).getBottom() <= actions.getHeight());
        }
        if (heightDp < 320) {
            assertTrue("The shortened preview can still scroll",
                    preview.getChildAt(0).getHeight() > preview.getHeight());
        }
    }
}
