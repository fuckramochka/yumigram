package org.telegram.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** The appearance Studio normally keeps title, tabs and actions fixed while
 * its sample scrolls. In a very short pane those fixed rows can consume the
 * entire viewport. Expand the inner sample to its natural height and scroll
 * the whole column instead; never leave two active vertical scroll ranges. */
final class YumiorStudioLayout extends ScrollView {
    private final LinearLayout content;
    private final ScrollView page;
    private final int minimumSampleHeight;
    private final boolean pageScrollbar;
    private boolean outerScroll;

    YumiorStudioLayout(Context context, LinearLayout content, ScrollView page, int minimumSampleHeight) {
        super(context);
        this.content = content;
        this.page = page;
        this.minimumSampleHeight = Math.max(0, minimumSampleHeight);
        pageScrollbar = page.isVerticalScrollBarEnabled();
        setFillViewport(false);
        setNestedScrollingEnabled(false);
        page.setNestedScrollingEnabled(false);
        setVerticalScrollBarEnabled(false);
        setScrollBarStyle(SCROLLBARS_INSIDE_OVERLAY);
        addView(content, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    static boolean needsOuterScroll(boolean bounded, int offeredHeight, long fixedHeight, int minimumSampleHeight) {
        return bounded && (long) Math.max(0, offeredHeight) - Math.max(0L, fixedHeight)
                < Math.max(0, minimumSampleHeight);
    }

    static int sampleHeight(boolean bounded, boolean outer, boolean exact, int available,
                            int measured, int minimum) {
        int natural = Math.max(Math.max(0, measured), Math.max(0, minimum));
        if (!bounded || outer) return natural;
        int remaining = Math.max(0, available);
        return exact ? remaining : Math.min(remaining, natural);
    }

    private int childWidthSpec(int widthSpec, LinearLayout.LayoutParams params) {
        return ViewGroup.getChildMeasureSpec(widthSpec,
                content.getPaddingLeft() + content.getPaddingRight() + params.leftMargin + params.rightMargin,
                params.width);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Measure the actual localized title, tabs and footer, not a font-
        // scale guess. LayoutParams are adjusted synchronously below without
        // requestLayout, reparenting children, or posting a second layout.
        int contentWidth = ViewGroup.getChildMeasureSpec(widthMeasureSpec,
                getPaddingLeft() + getPaddingRight(), LayoutParams.MATCH_PARENT);
        int unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        long fixedHeight = (long) getPaddingTop() + getPaddingBottom()
                + content.getPaddingTop() + content.getPaddingBottom();
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (child == page || child.getVisibility() == GONE) continue;
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) child.getLayoutParams();
            child.measure(childWidthSpec(contentWidth, params), ViewGroup.getChildMeasureSpec(unbounded,
                    params.topMargin + params.bottomMargin, params.height));
            fixedHeight += (long) child.getMeasuredHeight() + params.topMargin + params.bottomMargin;
        }
        LinearLayout.LayoutParams body = (LinearLayout.LayoutParams) page.getLayoutParams();
        fixedHeight += (long) body.topMargin + body.bottomMargin;
        int mode = MeasureSpec.getMode(heightMeasureSpec);
        int offered = MeasureSpec.getSize(heightMeasureSpec);
        boolean bounded = mode != MeasureSpec.UNSPECIFIED;
        boolean nextOuter = needsOuterScroll(bounded, offered, fixedHeight, minimumSampleHeight);
        int available = (int) Math.max(0L, (long) offered - Math.max(0L, fixedHeight));
        int sampleSpec = bounded && !nextOuter
                ? MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST) : unbounded;
        page.measure(childWidthSpec(contentWidth, body), sampleSpec);
        body.height = sampleHeight(bounded, nextOuter, mode == MeasureSpec.EXACTLY,
                available, page.getMeasuredHeight(), minimumSampleHeight);
        body.weight = 0f;
        if (outerScroll != nextOuter) {
            outerScroll = nextOuter;
            setVerticalScrollBarEnabled(outerScroll);
            page.setVerticalScrollBarEnabled(!outerScroll && pageScrollbar);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        // After viewport changes either the sample or the outer column is
        // fully expanded; discard any obsolete scroll offset on that branch.
        if (outerScroll) {
            if (page.getScrollY() != 0) page.scrollTo(0, 0);
        } else if (getScrollY() != 0) {
            scrollTo(0, 0);
        }
    }

    // An inactive outer scroll must never intercept the ordinary Studio's
    // native page scroll or the horizontal preview gestures.
    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        return outerScroll && super.onInterceptTouchEvent(event);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        return outerScroll && super.onTouchEvent(event);
    }
}
