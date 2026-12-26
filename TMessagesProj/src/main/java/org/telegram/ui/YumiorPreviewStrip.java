package org.telegram.ui;

import android.content.Context;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/** Native scroll strip for built-in appearance previews. Telegram disables
 * framework RTL, so derive the logical reading order from the app locale and
 * mirror the measured child slots without changing logical child identity. */
final class YumiorPreviewStrip extends HorizontalScrollView {
    private final boolean rtl;
    private final LogicalRow row;
    private int pendingFromStart;
    private int lastExtent;

    YumiorPreviewStrip(Context context, boolean rtl, int fromStart) {
        super(context);
        this.rtl = rtl;
        pendingFromStart = Math.max(0, fromStart);
        // Scroll X is always physical; never let the framework perform an
        // independent RTL restoration/mirror in addition to our logical row.
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        setHorizontalScrollBarEnabled(false);
        row = new LogicalRow(context, rtl);
        addView(row, new HorizontalScrollView.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
    }

    boolean isAppRtl() { return rtl; }

    LinearLayout row() { return row; }

    int offsetFromStart() {
        return pendingFromStart >= 0 ? pendingFromStart
                : StudioSwipeDirection.logicalScroll(getScrollX(), lastExtent, rtl);
    }

    private int extent() {
        return Math.max(0, row.getWidth() + getPaddingLeft() + getPaddingRight() - getWidth());
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final int fromStart = offsetFromStart();
        super.onLayout(changed, left, top, right, bottom);
        final int extent = extent();
        if (getWidth() > 0 && row.getWidth() > 0 && (pendingFromStart >= 0 || extent != lastExtent)) {
            // Initial RTL starts on the right even at logical offset zero.
            // Rebuilds and width changes preserve logical distance, clamped
            // to the actual new content. A normal same-size relayout leaves
            // native focus/drag scrolling alone.
            pendingFromStart = -1;
            scrollTo(StudioSwipeDirection.physicalScroll(fromStart, extent, rtl), 0);
        }
        lastExtent = extent;
    }

    void centerChild(View child, boolean animate) {
        if (child == null || child.getParent() != row || child.getWidth() <= 0 || getWidth() <= 0) return;
        int physical = StudioSwipeDirection.centeredScroll(row.getLeft() + child.getLeft(),
                child.getWidth(), getWidth(), extent());
        if (animate) smoothScrollTo(physical, 0);
        else scrollTo(physical, 0);
    }

    /** Row remains in logical child order for keyboard/accessibility; only
     * physical layout bounds are mirrored after the ordinary native layout. */
    static final class LogicalRow extends LinearLayout {
        private final boolean rtl;

        LogicalRow(Context context, boolean rtl) {
            super(context);
            this.rtl = rtl;
            setOrientation(HORIZONTAL);
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            if (!rtl) return;
            int width = right - left;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                int mirroredLeft = StudioSwipeDirection.childLeft(width, child.getLeft(), child.getRight(), true);
                int childWidth = child.getWidth();
                child.layout(mirroredLeft, child.getTop(), mirroredLeft + childWidth, child.getBottom());
            }
        }
    }
}
