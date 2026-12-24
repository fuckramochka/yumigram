package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.Layout;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.Components.AnimatedTextView;
import org.telegram.ui.Components.LayoutHelper;

/** Profile V2 personal channel title and trailing count, independent of the
 * native chat preview row and its existing actions. */
final class ProfileV2ChannelHeader extends FrameLayout {
    private final TextView title;
    private final AnimatedTextView subscribers;
    private boolean subscribersShown;
    private int countWidth, titleWidth;

    ProfileV2ChannelHeader(Context context, TextView title, AnimatedTextView subscribers) {
        super(context);
        this.title = title;
        this.subscribers = subscribers;
        title.setTypeface(AndroidUtilities.regular());
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setIncludeFontPadding(false);
        subscribers.setTypeface(AndroidUtilities.regular());
        subscribers.setTextSize(AndroidUtilities.dpf2(13));
        subscribers.setPadding(0, 0, 0, 0);
        addView(title, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        addView(subscribers, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        subscribers.setVisibility(GONE);
    }

    void setSubscribersShown(boolean shown) {
        if (subscribersShown == shown) return;
        subscribersShown = shown;
        subscribers.setVisibility(shown ? VISIBLE : GONE);
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final boolean rtl = LocaleController.isRTL;
        title.setGravity(Gravity.CENTER_VERTICAL | (rtl ? Gravity.RIGHT : Gravity.LEFT));
        subscribers.setGravity(rtl ? Gravity.LEFT : Gravity.RIGHT);
        final CharSequence count = subscribers.getText();
        final int desired = subscribersShown && !TextUtils.isEmpty(count)
                ? (int) Math.ceil(Layout.getDesiredWidth(count, subscribers.getPaint())) : 0;
        countWidth = ProfileV2ChannelHeaderGeometry.subscribersWidth(width, dp(16), desired);
        titleWidth = ProfileV2ChannelHeaderGeometry.titleWidth(width, dp(16), dp(8), countWidth);
        title.measure(MeasureSpec.makeMeasureSpec(titleWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        final int textHeight = Math.max(title.getMeasuredHeight(), countWidth > 0 ? subscribers.getTextHeight() : 0);
        if (subscribersShown) {
            // An AnimatedTextView with temporarily empty bounds still needs a
            // legal one-pixel layout internally; its outer rect is zero width.
            subscribers.measure(MeasureSpec.makeMeasureSpec(Math.max(1, countWidth), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(textHeight, MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, textHeight + 2 * dp(7));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final int width = right - left;
        final boolean rtl = LocaleController.isRTL;
        final int titleLeft = ProfileV2ChannelHeaderGeometry.titleLeft(width, dp(16), titleWidth, rtl);
        final int titleTop = (getMeasuredHeight() - title.getMeasuredHeight()) / 2;
        title.layout(titleLeft, titleTop, titleLeft + titleWidth, titleTop + title.getMeasuredHeight());
        if (subscribersShown) {
            final int countLeft = ProfileV2ChannelHeaderGeometry.subscribersLeft(width, dp(16), countWidth, rtl);
            subscribers.setPivotX(rtl ? 0 : countWidth);
            subscribers.layout(countLeft, dp(7), countLeft + countWidth, dp(7) + subscribers.getMeasuredHeight());
        }
    }
}
