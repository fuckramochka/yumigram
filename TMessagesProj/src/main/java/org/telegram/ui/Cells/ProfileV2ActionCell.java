package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;

/**
 * Dedicated, value-free action row for personal Profile V2. Standard Telegram
 * TextCell instances (and disclosure, permission and settings rows) are unchanged.
 *
 * Sources: Telegram-iOS 4334a025, ProfileModel/ProfileActionRow.swift and
 * PeerInfoScreen/ListItems/PeerInfoScreenActionItem.swift.
 */
public class ProfileV2ActionCell extends TextCell {
    private final Theme.ResourcesProvider profileResourcesProvider;
    private final Paint defaultTitlePaint = new Paint();
    private final Paint dividerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean profileDivider;
    private boolean layoutRtl;

    public ProfileV2ActionCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context, ProfileV2GroupedLayoutMetrics.HORIZONTAL_INSET_DP, false, false, resourcesProvider);
        profileResourcesProvider = resourcesProvider;
        setSubtitle(null);
        textView.setTextSizePx(dp(ProfileV2GroupedLayoutMetrics.ACTION_TITLE_SIZE_SP));
        textView.setMaxLines(1);
        layoutRtl = LocaleController.isRTL;
        textView.setGravity(layoutRtl ? Gravity.RIGHT : Gravity.LEFT);
    }

    @Override
    public void setText(CharSequence text, boolean divider) {
        reconcileLayoutDirection();
        super.setText(text, divider);
        profileDivider = divider;
    }

    @Override
    public void setTextAndIcon(CharSequence text, int resId, boolean divider) {
        reconcileLayoutDirection();
        super.setTextAndIcon(text, resId, divider);
        profileDivider = divider;
        imageView.setPadding(0, 0, 0, 0);
    }

    @Override
    public void setNeedDivider(boolean divider) {
        super.setNeedDivider(divider);
        profileDivider = divider;
    }

    private void reconcileLayoutDirection() {
        if (layoutRtl == LocaleController.isRTL) return;
        layoutRtl = LocaleController.isRTL;
        textView.setGravity(layoutRtl ? Gravity.RIGHT : Gravity.LEFT);
        // SimpleTextView.setGravity changes a field only: force its next
        // measurement to rebuild the text's actual offset, even at the
        // same width when the retained profile's language changes.
        textView.forceLayout();
        requestLayout();
    }

    private boolean hasIcon() {
        return imageView.getVisibility() == View.VISIBLE;
    }

    private int titleLeadingInset() {
        return dp(ProfileV2GroupedLayoutMetrics.HORIZONTAL_INSET_DP
                + (hasIcon() ? ProfileV2GroupedLayoutMetrics.ACTION_ICON_SLOT_DP
                + ProfileV2GroupedLayoutMetrics.ACTION_ICON_SPACING_DP : 0));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        reconcileLayoutDirection();
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        // The reference grows the default row by the increase in one line's
        // font metrics. Use Android's scaled text size, not a fixed 20dp box.
        final int titlePx = Math.max(1, Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, ProfileV2GroupedLayoutMetrics.ACTION_TITLE_SIZE_SP,
                getResources().getDisplayMetrics())));
        textView.setTextSizePx(titlePx);
        defaultTitlePaint.set(textView.getPaint());
        defaultTitlePaint.setTextSize(dp(ProfileV2GroupedLayoutMetrics.ACTION_TITLE_SIZE_SP));

        final int titleWidth = ProfileV2GroupedLayoutMetrics.titleWidth(width,
                titleLeadingInset(), dp(ProfileV2GroupedLayoutMetrics.HORIZONTAL_INSET_DP));
        textView.measure(MeasureSpec.makeMeasureSpec(Math.max(1, titleWidth), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int rowHeight = ProfileV2GroupedLayoutMetrics.actionHeight(
                dp(ProfileV2GroupedLayoutMetrics.ACTION_MIN_HEIGHT_DP), textView.getPaint().getFontSpacing(),
                defaultTitlePaint.getFontSpacing());
        rowHeight = Math.max(rowHeight, textView.getMeasuredHeight() + dp(8));
        if (hasIcon()) {
            imageView.measure(MeasureSpec.makeMeasureSpec(dp(ProfileV2GroupedLayoutMetrics.ACTION_ICON_SLOT_DP), MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.AT_MOST));
        }
        setMeasuredDimension(width, rowHeight);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final int width = right - left;
        final int height = bottom - top;
        final int leading = titleLeadingInset();
        final int titleLeft = LocaleController.isRTL ? width - leading - textView.getMeasuredWidth() : leading;
        final int titleTop = (height - textView.getMeasuredHeight()) / 2;
        textView.layout(titleLeft, titleTop, titleLeft + textView.getMeasuredWidth(), titleTop + textView.getMeasuredHeight());
        if (hasIcon()) {
            final int inset = dp(ProfileV2GroupedLayoutMetrics.HORIZONTAL_INSET_DP);
            final int iconLeft = LocaleController.isRTL ? width - inset - imageView.getMeasuredWidth() : inset;
            final int iconTop = (height - imageView.getMeasuredHeight()) / 2;
            imageView.layout(iconLeft, iconTop, iconLeft + imageView.getMeasuredWidth(), iconTop + imageView.getMeasuredHeight());
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!profileDivider) return;
        Paint paint = profileResourcesProvider == null ? null : profileResourcesProvider.getPaint(Theme.key_paint_divider);
        if (paint == null) paint = Theme.dividerPaint;
        final int startInset = titleLeadingInset() - (hasIcon() ? dp(1) : 0);
        final int endInset = dp(ProfileV2GroupedLayoutMetrics.HORIZONTAL_INSET_DP);
        final int start = LocaleController.isRTL ? endInset : startInset;
        final int end = getMeasuredWidth() - (LocaleController.isRTL ? startInset : endInset);
        ProfileV2CardDivider.draw(canvas, dividerFillPaint, paint,
                start, end, getMeasuredHeight(), org.telegram.messenger.AndroidUtilities.density);
    }
}
