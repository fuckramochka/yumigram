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
}
