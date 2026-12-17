package org.telegram.ui;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.view.accessibility.AccessibilityManager;

import java.util.function.BooleanSupplier;

/** Keeps a keyboard user's place when staging replaces the picker item view. */
final class PickerKeyboardFocus {
    private PickerKeyboardFocus() {}

    static boolean shouldReturnTo(View origin) {
        if (!origin.isFocused() || origin.isInTouchMode() || origin.isAccessibilityFocused()) return false;
        return !isExploringByTouch(origin);
    }

    static void restoreAfterLayout(View card, BooleanSupplier stillPending) {
        card.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int oldL, int oldT, int oldR, int oldB) {
                if (r <= l || b <= t) return;
                v.removeOnLayoutChangeListener(this);
                v.post(() -> {
                    if (!v.isAttachedToWindow() || !stillPending.getAsBoolean()) return;
                    if (v.isInTouchMode() || isExploringByTouch(v)) return;
                    if (v.requestFocus()) {
                        // Bring the actual physical bounds into view without a second smooth
                        // scroll. An already-visible card keeps the carousel's saved offset.
                        v.requestRectangleOnScreen(new Rect(0, 0, v.getWidth(), v.getHeight()), true);
                    }
                });
            }
        });
    }

    private static boolean isExploringByTouch(View view) {
        AccessibilityManager manager = (AccessibilityManager) view.getContext()
                .getSystemService(Context.ACCESSIBILITY_SERVICE);
        return manager != null && manager.isTouchExplorationEnabled();
    }
}
