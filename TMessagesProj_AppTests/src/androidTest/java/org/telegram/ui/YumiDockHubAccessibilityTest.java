package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/** Exercises the production quick-access button without opening an authenticated destination. */
public class YumiDockHubAccessibilityTest {
    @Test
    public void nativeHubExposesOnlyPrimaryClickInBothDirections() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> checks = new FutureTask<>(() -> {
                Context context = instrumentation.getTargetContext();
                verifyHub(context, host, View.LAYOUT_DIRECTION_LTR);
                verifyHub(context, host, View.LAYOUT_DIRECTION_RTL);
                return null;
            });
            instrumentation.runOnMainSync(checks);
            checks.get();
        }
    }

    private static void verifyHub(Context context, AttachedInterfaceTestHost host, int direction) throws Exception {
        ClassLoader loader = context.getClassLoader();
        Class<?> compositionType = loader.loadClass("org.telegram.ui.HomeComposition");
        Class<?> styleType = loader.loadClass("org.telegram.messenger.yumigram.style.InterfaceStyle");
        Class<?> providerType = loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
        Object yumi = styleType.getField("YUMI").get(null);
        // Construct the same production chrome explicitly so the test doesn't read or change the selected style.
        Constructor<?> constructor = compositionType.getDeclaredConstructor(styleType, providerType, boolean.class);
        constructor.setAccessible(true);
        Object composition = constructor.newInstance(yumi, null, false);
        Method createHub = compositionType.getDeclaredMethod("createHub", Context.class, Runnable.class);
        createHub.setAccessible(true);
        int[] routed = {0};
        View hub = (View) createHub.invoke(composition, context,
                (Runnable) () -> routed[0]++);
        hub.setLayoutDirection(direction);
        host.attach(hub);

        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, hub.getImportantForAccessibility());
        // Focusability is a contract; taking focus still depends on system touch mode.
        assertTrue("DPAD focus target", hub.isFocusable());
        assertFalse("No retired long-press route", hub.isLongClickable());

        AccessibilityNodeInfo node = hub.createAccessibilityNodeInfo();
        try {
            assertEquals("android.widget.Button", node.getClassName().toString());
            assertTrue(node.isEnabled());
            assertTrue(node.isFocusable());
            assertTrue(node.isClickable());
            assertFalse(node.isLongClickable());
            assertNotNull(node.getContentDescription());
            assertFalse(node.getContentDescription().toString().trim().isEmpty());
            assertTrue(node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
            assertFalse(node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK));
        } finally {
            node.recycle();
        }

        assertArrayEquals(new int[]{0}, routed);
        assertTrue(hub.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
        assertArrayEquals(new int[]{1}, routed);
        assertFalse(hub.performAccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, null));
        assertFalse(hub.performLongClick());
        assertArrayEquals(new int[]{1}, routed);
        assertTrue(hub.performClick());
        assertArrayEquals(new int[]{2}, routed);
    }
}
