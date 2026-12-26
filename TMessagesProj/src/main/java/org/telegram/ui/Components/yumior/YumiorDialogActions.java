package org.telegram.ui.Components.yumior;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.telegram.messenger.LocaleController;

/**
 * Native dialog buttons with a width-aware footer. The actual TextViews
 * retain tags, listeners, enabled/loading states and accessibility actions.
 * Only Yumior-owned dialogs use this layout.
 */
public final class YumiorDialogActions extends ScrollView {
    private final ActionLayout actions;

    public YumiorDialogActions(Context context, boolean forceVertical) {
        super(context);
        setFillViewport(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setVerticalScrollBarEnabled(true);
        actions = new ActionLayout(context, forceVertical);
        super.addView(actions, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void addAction(View button) {
        int index = actions.getChildCount();
        if (index > 0 && !Integer.valueOf(Dialog.BUTTON_POSITIVE).equals(button.getTag())
                && Integer.valueOf(Dialog.BUTTON_POSITIVE).equals(actions.getChildAt(index - 1).getTag())) {
            index--;
        }
        actions.addView(button, index, new ViewGroup.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    /** Keep AlertDialog.getButtonsLayout()'s native child access available to callers. */
    public ViewGroup actionContainer() {
        return actions;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int mode = MeasureSpec.getMode(heightMeasureSpec);
        // The dialog reserves a viewport for the body (including its header).
        // Scroll the footer if stacked accessible labels exceed its own cap.
        if (mode == MeasureSpec.EXACTLY) {
            heightMeasureSpec = MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec), MeasureSpec.AT_MOST);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    /** Reserve body space before its unbounded text is measured. */
    public static int footerHeightLimit(int windowContentHeight, int footerMargins, boolean hasBody) {
        int usable = Math.max(0, windowContentHeight - Math.max(0, footerMargins));
        int bodyReserve = hasBody ? Math.min(dp(96), usable / 3) : 0;
        return usable - bodyReserve;
    }

    static boolean shouldStack(boolean forceVertical, int count, int availableWidth, long desiredWidth, int gap) {
        return forceVertical || count > 2 || count > 1 && desiredWidth + (long) Math.max(0, gap) * (count - 1) > Math.max(0, availableWidth);
    }

    private static final class ActionLayout extends ViewGroup {
        private final boolean forceVertical;
        private View[] ordered = new View[4];
        private int[] naturalWidths = new int[4];
        private int count;
        private boolean stacked;

        ActionLayout(Context context, boolean forceVertical) {
            super(context);
            this.forceVertical = forceVertical;
        }

        @Override
        protected LayoutParams generateDefaultLayoutParams() {
            return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        }

        private void collectActions() {
            if (getChildCount() > ordered.length) {
                ordered = new View[getChildCount()];
                naturalWidths = new int[getChildCount()];
            }
            // Secondary actions precede the primary. Dialog.BUTTON_POSITIVE
            // is still the actual native tag, not an invented selection.
            count = 0;
            View primary = null;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                if (primary == null && Integer.valueOf(Dialog.BUTTON_POSITIVE).equals(child.getTag())) {
                    primary = child;
                } else {
                    ordered[count++] = child;
                }
            }
            if (primary != null) ordered[count++] = primary;
            for (int i = count; i < ordered.length; i++) ordered[i] = null;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            collectActions();
            int width = Math.max(0, MeasureSpec.getSize(widthMeasureSpec));
            int gap = dp(8);
            int naturalWidthSpec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST);
            int naturalHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            long totalWidth = 0;
            for (int i = 0; i < count; i++) {
                View child = ordered[i];
                child.measure(naturalWidthSpec, naturalHeightSpec);
                naturalWidths[i] = Math.min(width, child.getMeasuredWidth());
                totalWidth += naturalWidths[i];
            }
            stacked = shouldStack(forceVertical, count, width, totalWidth, gap);
            int extra = stacked || count == 0 ? 0
                    : Math.max(0, width - (int) totalWidth - gap * (count - 1));
            int height = 0;
            for (int i = 0; i < count; i++) {
                View child = ordered[i];
                int childWidth = stacked ? width : naturalWidths[i] + extra / count + (i < extra % count ? 1 : 0);
                child.measure(MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY), naturalHeightSpec);
                height = stacked
                        ? height + child.getMeasuredHeight() + (i == 0 ? 0 : gap)
                        : Math.max(height, child.getMeasuredHeight());
            }
            if (!stacked) {
                for (int i = 0; i < count; i++) {
                    View child = ordered[i];
                    if (child.getMeasuredHeight() != height) {
                        child.measure(MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(), MeasureSpec.EXACTLY),
                                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
                    }
                }
            }
            setMeasuredDimension(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int gap = dp(8), x = LocaleController.isRTL ? right - left : 0, y = 0;
            for (int i = 0; i < count; i++) {
                View child = ordered[i];
                int width = child.getMeasuredWidth(), height = child.getMeasuredHeight();
                if (stacked) {
                    child.layout(0, y, width, y + height);
                    y += height + gap;
                } else if (LocaleController.isRTL) {
                    child.layout(x - width, 0, x, height);
                    x -= width + gap;
                } else {
                    child.layout(x, 0, x + width, height);
                    x += width + gap;
                }
            }
        }
    }
}
