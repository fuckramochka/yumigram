package org.telegram.ui;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/** Framework-level rebind test for the production focus helper (no app login or mock View). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
public class PickerKeyboardFocusRobolectricTest {
    @Test
    public void returnsOnlyToTheMatchingReplacedCardAndMakesItVisible() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout itemHolder = new FrameLayout(activity);
        activity.setContentView(itemHolder);
        View original = addCarousel(activity, itemHolder);
        layout(itemHolder);
        assertTrue(original.requestFocus());
        assertTrue(PickerKeyboardFocus.shouldReturnTo(original));

        itemHolder.removeAllViews();
        View baseline = addCarousel(activity, itemHolder);
        layout(itemHolder);
        assertFalse("Historical behavior: replacing item.view did not focus the same card", baseline.isFocused());

        itemHolder.removeAllViews();
        View replacement = addCarousel(activity, itemHolder);
        AtomicInteger accepted = new AtomicInteger();
        PickerKeyboardFocus.restoreAfterLayout(replacement, () -> accepted.getAndIncrement() == 0);
        layout(itemHolder);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertTrue(replacement.isFocused());
        HorizontalScrollView carousel = (HorizontalScrollView) replacement.getParent().getParent();
        assertTrue(replacement.getLeft() >= carousel.getScrollX());
        assertTrue(replacement.getRight() <= carousel.getScrollX() + carousel.getWidth());
        layout(itemHolder);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, accepted.get());
    }

    @Test
    public void doesNotMoveFocusWhenOriginIsUnfocusedOrTouchExplorationIsOn() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout itemHolder = new FrameLayout(activity);
        activity.setContentView(itemHolder);
        View card = addCarousel(activity, itemHolder);
        assertFalse(PickerKeyboardFocus.shouldReturnTo(card));

        PickerKeyboardFocus.restoreAfterLayout(card, () -> false);
        layout(itemHolder);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(card.isFocused());

        assertTrue(card.requestFocus());
        AccessibilityManager accessibility = (AccessibilityManager) activity.getSystemService(Context.ACCESSIBILITY_SERVICE);
        Shadows.shadowOf(accessibility).setTouchExplorationEnabled(true);
        assertFalse("Do not take over screen-reader focus", PickerKeyboardFocus.shouldReturnTo(card));
    }

    @Test
    public void stateColorsReachContrastWithoutChangingAlreadyReadableColor() {
        for (int[] fixture : new int[][]{
                {0xff808384, 0xff222222, 0xffffffff},
                {0xff4092cd, 0xff222222, 0xffe8f2f9},
                {0x6effffff, 0xfff5f5f5, 0xff1e1e1e},
                {0xff777777, 0xff777777, 0xff777777}
        }) {
            int fixed = PickerStateColors.withContrast(fixture[0], fixture[1], fixture[2], 4.5);
            assertTrue(androidx.core.graphics.ColorUtils.calculateContrast(fixed, fixture[2]) >= 4.5);
        }
        assertEquals(0xff112233, PickerStateColors.withContrast(0xff112233, 0xff111111, 0xffffffff, 4.5));
    }

    private static View addCarousel(Activity activity, FrameLayout itemHolder) {
        HorizontalScrollView carousel = new HorizontalScrollView(activity);
        LinearLayout row = new LinearLayout(activity);
        carousel.addView(row, new FrameLayout.LayoutParams(-2, -1));
        itemHolder.addView(carousel, new FrameLayout.LayoutParams(-1, -1));
        View liquid = null;
        for (String label : new String[]{"MD3", "Yumi", "Glass", "Standard"}) {
            View card = new View(activity);
            card.setFocusable(true);
            card.setContentDescription(label);
            row.addView(card, new LinearLayout.LayoutParams(214, 96));
            if (label.equals("Glass")) liquid = card;
        }
        return liquid;
    }

    private static void layout(FrameLayout holder) {
        holder.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
        holder.layout(0, 0, 320, 100);
    }
}
