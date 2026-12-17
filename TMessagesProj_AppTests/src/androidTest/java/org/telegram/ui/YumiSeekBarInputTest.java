package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class YumiSeekBarInputTest {
    @Test
    public void realSeekBarRoutesKeyAccessibleAndPointerEvents() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        FutureTask<Void> checks = new FutureTask<>(() -> {
            verify(instrumentation.getTargetContext(), View.LAYOUT_DIRECTION_LTR);
            verify(instrumentation.getTargetContext(), View.LAYOUT_DIRECTION_RTL);
            return null;
        });
        assumeTrue(Build.VERSION.SDK_INT >= 24);
        instrumentation.runOnMainSync(checks);
        checks.get();
    }

    private static void verify(Context context, int direction) throws Exception {
        ClassLoader loader = context.getClassLoader();
        Class<?> type = loader.loadClass("org.telegram.ui.music.YumiSeekBar");
        Class<?> listenerType = loader.loadClass(type.getName() + "$Listener");
        Constructor<?> constructor = type.getDeclaredConstructor(Context.class, int.class, boolean.class);
        boolean[] allow = {true};
        int[] route = {0, 0, 0, 0}; // begin, cancel, touch commit, direct commit
        float[] lastTouch = {Float.NaN};
        Object listener = Proxy.newProxyInstance(loader, new Class<?>[]{listenerType}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "canSeek": return allow[0];
                case "onStartScrub": route[0]++; return null;
                case "onCancelScrub": route[1]++; return null;
                case "onFinishScrub": route[2]++; return null;
                case "onAccessibilitySeek": route[3]++; return true;
                case "onScrub": lastTouch[0] = (Float) args[0]; return null;
                default: throw new AssertionError(method);
            }
        });
        constructor.setAccessible(true);
        View bar = (View) constructor.newInstance(context, 0xfffdfdfd, true);
        Method setListener = type.getDeclaredMethod("setListener", listenerType);
        setListener.setAccessible(true);
        setListener.invoke(bar, listener);
        Method setProgress = type.getDeclaredMethod("setProgress", float.class);
        setProgress.setAccessible(true);
        setProgress.invoke(bar, .5f);
        bar.setLayoutDirection(direction);
        bar.layout(0, 200, 300, 248);

        assertTrue("right must seek, not jump focus", key(bar, KeyEvent.KEYCODE_DPAD_RIGHT));
        assertEquals(.55f, progress(bar), .0001f);
        assertTrue(key(bar, KeyEvent.KEYCODE_DPAD_LEFT));
        assertEquals(.50f, progress(bar), .0001f);
        int set = AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId();
        assertFalse(bar.performAccessibilityAction(set, null));
        Bundle value = new Bundle();
        value.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, .25f);
        assertTrue(bar.performAccessibilityAction(set, value));
        assertArrayEquals(new int[]{0, 0, 0, 3}, route);
        assertEquals(.25f, progress(bar), .0001f);

        long start = SystemClock.uptimeMillis();
        assertTrue(touch(bar, start, MotionEvent.ACTION_DOWN, new int[]{19}, 90));
        assertFalse(bar.performAccessibilityAction(set, value));
        assertTrue(touch(bar, start, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{19, 6}, 90, 270));
        assertTrue(touch(bar, start, MotionEvent.ACTION_MOVE, new int[]{6, 19}, 270, 150));
        assertEquals(.50f, lastTouch[0], .001f);
        assertTrue(touch(bar, start, MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{6, 19}, 270, 150));
        touch(bar, start, MotionEvent.ACTION_UP, new int[]{6}, 270);
        assertArrayEquals(new int[]{1, 1, 0, 3}, route);
        assertEquals(.25f, progress(bar), .0001f);

        assertTrue(touch(bar, start, MotionEvent.ACTION_DOWN, new int[]{6}, 210));
        assertTrue(touch(bar, start, MotionEvent.ACTION_CANCEL, new int[]{6}, 210));
        assertEquals(.25f, progress(bar), .0001f);
        assertTrue(touch(bar, start, MotionEvent.ACTION_DOWN, new int[]{6}, 210));
        assertTrue(touch(bar, start, MotionEvent.ACTION_UP, new int[]{6}, 210));
        assertArrayEquals(new int[]{3, 2, 1, 3}, route);
        assertEquals(.70f, progress(bar), .0001f);

        allow[0] = false;
        assertFalse(key(bar, KeyEvent.KEYCODE_DPAD_RIGHT));
        assertFalse(bar.performAccessibilityAction(set, value));
        assertArrayEquals(new int[]{3, 2, 1, 3}, route);
    }

    private static boolean key(View bar, int code) {
        return bar.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
    }

    private static float progress(View bar) {
        AccessibilityNodeInfo node = bar.createAccessibilityNodeInfo();
        try {
            assertNotNull(node.getRangeInfo());
            return node.getRangeInfo().getCurrent();
        } finally {
            node.recycle();
        }
    }

    private static boolean touch(View bar, long down, int action, int[] ids, float... xs) {
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[ids.length];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[ids.length];
        for (int i = 0; i < ids.length; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = ids[i];
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = xs[i];
            coords[i].y = 24;
            coords[i].pressure = coords[i].size = 1f;
        }
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action,
                ids.length, properties, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            return bar.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }
}
