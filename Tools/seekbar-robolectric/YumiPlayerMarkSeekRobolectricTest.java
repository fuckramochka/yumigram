package org.telegram.ui.music;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE, application = android.app.Application.class)
public final class YumiPlayerMarkSeekRobolectricTest {
    @Test
    public void exactMarkAndNoSnapOnDragOrCancelInEitherDirection() {
        Context context = RuntimeEnvironment.getApplication();
        org.telegram.messenger.AndroidUtilities.density = context.getResources().getDisplayMetrics().density;
        for (int direction : new int[]{View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL}) {
            YumiSeekBar bar = new YumiSeekBar(context, 0xffeeddcc, false);
            bar.setLayoutDirection(direction);
            bar.layout(0, 0, 300, 48);
            long[] position = {-1};
            int[] regular = {0};
            bar.setLocalMarks(new float[]{.20f, .50f, .70f}, new long[]{19_785, 50_321, 70_007});
            bar.setListener(new YumiSeekBar.Listener() {
                public void onStartScrub() {}
                public void onScrub(float progress, float precision) {}
                public void onFinishScrub(float progress) { regular[0]++; }
                public void onFinishLocalMark(long millis, float progress) { position[0] = millis; }
            });
            touch(bar, MotionEvent.ACTION_DOWN, 151);
            touch(bar, MotionEvent.ACTION_UP, 150);
            assertEquals(50_321L, position[0]);
            assertEquals(0, regular[0]);
            touch(bar, MotionEvent.ACTION_DOWN, 59);
            touch(bar, MotionEvent.ACTION_MOVE, 230);
            touch(bar, MotionEvent.ACTION_UP, 230);
            assertEquals(50_321L, position[0]);
            assertEquals(1, regular[0]);
            touch(bar, MotionEvent.ACTION_DOWN, 210);
            touch(bar, MotionEvent.ACTION_CANCEL, 210);
            assertEquals(50_321L, position[0]);
            touch(bar, MotionEvent.ACTION_DOWN, 210);
            touch(bar, MotionEvent.ACTION_UP, 210);
            assertEquals(70_007L, position[0]);
        }
    }
    private static void touch(YumiSeekBar bar, int action, float x) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, 22f, 0);
        try { assertTrue(bar.onTouchEvent(event)); } finally { event.recycle(); }
    }
}
