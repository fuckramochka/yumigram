package org.telegram.messenger.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.Business.ProfileHoursCell;
import org.telegram.ui.Components.ClickableAnimatedTextView;

import java.lang.reflect.Field;

@RunWith(AndroidJUnit4.class)
public class ProfileV2HoursCellTest {
    private static Object field(ProfileHoursCell cell, String name) {
        try {
            Field field = ProfileHoursCell.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(cell);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void expanded(ProfileHoursCell cell, boolean value) {
        try {
            Field f = ProfileHoursCell.class.getDeclaredField("expanded");
            f.setAccessible(true);
            f.setBoolean(cell, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void layout(ProfileHoursCell cell, int width) {
        cell.measure(View.MeasureSpec.makeMeasureSpec(dp(width), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        cell.layout(0, 0, cell.getMeasuredWidth(), cell.getMeasuredHeight());
    }

    private static boolean disjoint(View a, View b) {
        return a.getRight() <= b.getLeft() || b.getRight() <= a.getLeft()
                || a.getBottom() <= b.getTop() || b.getBottom() <= a.getTop();
    }

    @Test
    public void narrowHoursUseActualMeasuredTextWithoutRealScheduleOrTimezone() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            final boolean previous = LocaleController.isRTL;
            try {
                LocaleController.isRTL = false;
                ProfileHoursCell cell = new ProfileHoursCell(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(), null);
                cell.setProfileV2Layout();
                // Synthetic presentation strings only; do not bind a business schedule.
                TextView status = (TextView) field(cell, "textView");
                TextView[] labels = (TextView[]) field(cell, "labelText");
                TextView[] today = (TextView[]) field(cell, "labelTimeText");
                TextView[][] times = (TextView[][]) field(cell, "timeText");
                ViewGroup[] rows = (ViewGroup[]) field(cell, "lines");
                View outer = (View) field(cell, "todayTimeContainer");
                View nested = (View) field(cell, "todayTimeTextContainer2");
                ClickableAnimatedTextView timezone = (ClickableAnimatedTextView) field(cell, "switchText");
                View arrow = (View) field(cell, "arrowView");
                status.setText("Closed for the moment");
                labels[0].setText("Business hours");
                for (TextView t : today) t.setText("opens in 59 minutes");
                for (int i = 0; i < times.length; i++) {
                    if (i > 0) labels[i].setText("Wednesday");
                    for (TextView t : times[i]) t.setText("08:00–12:00\n14:00–22:00");
                }
                arrow.setVisibility(View.VISIBLE);
                timezone.setText("local time", false);
                timezone.setVisibility(View.VISIBLE);
                for (boolean rtl : new boolean[]{false, true, false}) {
                    LocaleController.isRTL = rtl;
                    for (boolean open : new boolean[]{false, true, false}) {
                        expanded(cell, open);
                        for (int width : new int[]{208, 288, 480}) {
                            layout(cell, width);
                            assertTrue(labels[0].getBottom() <= status.getTop());
                            assertTrue(disjoint(status, outer));
                            assertTrue(rows[0].getHeight() >= outer.getBottom() + dp(10));
                            for (int i = 1; i < rows.length; i++) {
                                assertEquals(open ? View.VISIBLE : View.GONE, rows[i].getVisibility());
                                if (open) {
                                    assertTrue(disjoint(labels[i], (View) times[i][0].getParent()));
                                }
                            }
                            if (width == 208) {
                                Bitmap bitmap = Bitmap.createBitmap(cell.getWidth(), cell.getHeight(),
                                        Bitmap.Config.ARGB_8888);
                                try {
                                    cell.draw(new Canvas(bitmap));
                                    Rect hit = timezone.getClickBounds();
                                    assertFalse(hit.isEmpty());
                                    float x = rows[0].getX() + outer.getX() + nested.getX()
                                            + timezone.getX() + hit.exactCenterX();
                                    float y = rows[0].getY() + outer.getY() + nested.getY()
                                            + timezone.getY() + hit.exactCenterY();
                                    long now = SystemClock.uptimeMillis();
                                    MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
                                    try {
                                        assertTrue(cell.onTouchEvent(down));
                                    } finally {
                                        down.recycle();
                                    }
                                } finally {
                                    bitmap.recycle();
                                }
                            }
                        }
                    }
                }
                ProfileHoursCell legacy = new ProfileHoursCell(cell.getContext(), null);
                assertEquals(16f * cell.getResources().getDisplayMetrics().density,
                        ((TextView) field(legacy, "textView")).getTextSize(), 1f);
            } finally {
                LocaleController.isRTL = previous;
            }
        });
    }
}
