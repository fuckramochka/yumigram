/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.AnimatedTextView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.yumior.YumiorStyle;

import java.util.List;
import java.util.HashSet;

public class GraySectionCell extends FrameLayout implements Theme.Colorable {

    private AnimatedEmojiSpan.TextViewEmojis textView;
    private AnimatedTextView rightTextView;
    private FrameLayout.LayoutParams rightTextViewLayoutParams;
    private final Theme.ResourcesProvider resourcesProvider;
    private final int sectionPaddingDp;
    private TextView tideResetAction;
    private Object tideResetScope;
    private String tideResetTitle, tideResetLabel;
    private int resetOutlineSurface, resetOutlineInk;
    private final boolean tide;
    private int layerHeight = 32;

    public GraySectionCell(Context context) {
        this(context, null);
    }

    public GraySectionCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        this(context, 16, resourcesProvider);
    }

    public GraySectionCell(Context context, int padding, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.sectionPaddingDp = padding;
        tide = resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls;
        if (tide) layerHeight = 48;

        ThemeBind.backgroundColor(this, Theme.key_graySection, resourcesProvider);

        textView = new AnimatedEmojiSpan.TextViewEmojis(getContext());
        textView.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 14);
        textView.setTypeface(tide ? android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                : AndroidUtilities.bold());
        ThemeBind.textColor(textView, Theme.key_graySectionText, resourcesProvider);
        textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        if (tide) {
            textView.setSingleLine(false);
            textView.setMaxLines(Integer.MAX_VALUE);
            textView.setEllipsize(null);
        }
        addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, padding, 0, padding, 0));

        rightTextView = new AnimatedTextView(getContext(), true, true, true) {
            @Override
            public CharSequence getAccessibilityClassName() {
                return Button.class.getName();
            }
        };
        rightTextView.setPadding(dp(2), 0, dp(2), 0);
        rightTextView.setAnimationProperties(.9f, 0, 420, CubicBezierInterpolator.EASE_OUT_QUINT);
        rightTextView.setTextSize(tide ? TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14, getResources().getDisplayMetrics()) : dp(14));
        if (tide) rightTextView.setMinimumWidth(dp(48));
        ThemeBind.textColor(rightTextView, Theme.key_graySectionText, resourcesProvider);
        rightTextView.setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
        addView(rightTextView, rightTextViewLayoutParams = LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP, padding, 0, padding, 0));

        ViewCompat.setAccessibilityHeading(this, true);
    }

    private boolean noBackground;
    public void setNoBackground(boolean no) {
        this.noBackground = no;
        updateColors();
    }

    public void updateColors() {
        setBackgroundColor(noBackground ? 0 : getThemedColor(Theme.key_graySection));
        textView.setTextColor(getThemedColor(Theme.key_graySectionText));
        rightTextView.setTextColor(getThemedColor(Theme.key_graySectionText));
        if (tideResetAction != null) updateTideResetColors();
    }

    private void updateTideResetColors() {
        // The hub's section and its transparent list/header backing share this
        // exact opaque Yumior token. Do not tint the backing beneath the label.
        final int surface = getThemedColor(Theme.key_graySection);
        final int ink = getThemedColor(Theme.key_windowBackgroundWhiteGrayText);
        tideResetAction.setTextColor(ink);
        if (tideResetAction.getForeground() == null || resetOutlineSurface != surface || resetOutlineInk != ink) {
            resetOutlineSurface = surface;
            resetOutlineInk = ink;
            tideResetAction.setForeground(YumiorStyle.outlineFeedback(surface, ink, YumiorStyle.CHOICE_RADIUS_DP));
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = dp(layerHeight);
        final boolean reset = tideResetAction != null && tideResetAction.getVisibility() == VISIBLE;
        if (tide && (reset || rightTextView.getVisibility() != VISIBLE)) {
            // Both reset and title-only search headers use the actual localized
            // title's natural height. Always resolve physical margins after an
            // RTL/recycled binding; the manifest opts out of framework RTL.
            final boolean rtl = LocaleController.isRTL;
            final int innerWidth = Math.max(0, width - getPaddingLeft() - getPaddingRight());
            final int inset = Math.min(dp(sectionPaddingDp), innerWidth / 2);
            final int contentWidth = innerWidth - 2 * inset;
            final int gap = dp(8);
            final boolean stacked = reset && contentWidth < 2L * dp(48) + gap;
            final int usable = Math.max(0, contentWidth - gap);
            int actionWidth = 0;
            if (reset) {
                final int desired = (int) Math.ceil(android.text.Layout.getDesiredWidth(
                        tideResetAction.getText(), tideResetAction.getPaint())) + dp(16);
                actionWidth = stacked ? contentWidth :
                        org.telegram.ui.Components.yumior.YumiorRowLayout.sectionActionWidth(usable, desired, dp(48));
            }
            final FrameLayout.LayoutParams titleParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
            titleParams.gravity = (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP;
            titleParams.leftMargin = inset + (reset && !stacked && rtl ? actionWidth + gap : 0);
            titleParams.rightMargin = inset + (reset && !stacked && !rtl ? actionWidth + gap : 0);
            titleParams.topMargin = 0;
            titleParams.width = LayoutHelper.MATCH_PARENT;
            titleParams.height = LayoutHelper.MATCH_PARENT;
            textView.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            textView.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
            final int titleWidth = Math.max(1, reset && !stacked ? usable - actionWidth : contentWidth);
            textView.measure(MeasureSpec.makeMeasureSpec(titleWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            final int titleHeight = textView.getMeasuredHeight() + dp(12);
            height = Math.max(height, titleHeight);

            if (reset) {
                final FrameLayout.LayoutParams actionParams = (FrameLayout.LayoutParams) tideResetAction.getLayoutParams();
                actionParams.width = actionWidth;
                actionParams.leftMargin = actionParams.rightMargin = inset;
                actionParams.gravity = (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP;
                actionParams.topMargin = 0;
                actionParams.height = LayoutHelper.MATCH_PARENT;
                tideResetAction.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
                tideResetAction.measure(MeasureSpec.makeMeasureSpec(Math.max(1, actionWidth), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                final int actionHeight = Math.max(dp(48), tideResetAction.getMeasuredHeight());
                if (stacked) {
                    // Extremely narrow windows cannot fit two 48dp columns.
                    // Keep each full-width row accessible instead of squeezing.
                    titleParams.height = titleHeight;
                    actionParams.topMargin = titleHeight;
                    actionParams.height = actionHeight;
                    height = Math.max(height, titleHeight + actionHeight);
                } else {
                    height = Math.max(height, actionHeight);
                }
            }
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    public void setLayerHeight(int dp){
        layerHeight = dp;
        requestLayout();
    }

    public void setTextColor(int key) {
        ThemeBind.textColor(textView, key, resourcesProvider);
        ThemeBind.textColor(rightTextView, key, resourcesProvider);
    }

    public CharSequence getText() {
        return textView.getText();
    }

    /** Explicitly named reset action on the opted-in Yumigram hub. */
    public void setTideResetAction(CharSequence title, CharSequence action, OnClickListener listener) {
        // Existing callers without a semantic key cannot safely reuse a
        // different listener's interactive child.
        setTideResetAction(title, action, listener, listener);
    }

    public void setTideResetAction(CharSequence title, CharSequence action, Object scope, OnClickListener listener) {
        if (!tide) {
            setText(title, action, listener);
            return;
        }
        if (listener == null || TextUtils.isEmpty(action)) {
            setText(title);
            return;
        }
        if (tideResetAction != null && (!java.util.Objects.equals(tideResetScope, scope)
                || !TextUtils.equals(tideResetTitle, title) || !TextUtils.equals(tideResetLabel, action))) {
            // Platform PerformClick is deferred and reads the View's current
            // listener. Retire the actual old child when its action changes;
            // a posted click/down belonging to A cannot reset B (or A after ABA).
            clearTideResetAction();
        }
        if (tideResetAction == null) {
            tideResetAction = new TextView(getContext()) {
                @Override
                public CharSequence getAccessibilityClassName() {
                    return Button.class.getName();
                }
            };
            tideResetAction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tideResetAction.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            tideResetAction.setGravity(Gravity.CENTER);
            tideResetAction.setPadding(dp(8), dp(6), dp(8), dp(6));
            tideResetAction.setMinimumHeight(dp(48));
            tideResetAction.setSingleLine(false);
            tideResetAction.setMaxLines(Integer.MAX_VALUE);
            tideResetAction.setEllipsize(null);
            tideResetAction.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            tideResetAction.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
            tideResetAction.setFocusable(true);
            ThemeBind.textColor(tideResetAction, Theme.key_windowBackgroundWhiteGrayText, resourcesProvider);
            updateTideResetColors();
            addView(tideResetAction, LayoutHelper.createFrame(48, LayoutHelper.MATCH_PARENT,
                    (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP,
                    sectionPaddingDp, 0, sectionPaddingDp, 0));
        }
        tideResetScope = scope;
        tideResetTitle = title == null ? null : title.toString();
        tideResetLabel = action == null ? null : action.toString();
        textView.setText(title);
        tideResetAction.setText(action);
        hideRightLabel();
        tideResetAction.setContentDescription(TextUtils.concat(action, ": ", title));
        if (android.os.Build.VERSION.SDK_INT >= 26) tideResetAction.setTooltipText(action);
        final TextView bound = tideResetAction;
        tideResetAction.setOnClickListener(v -> {
            if (listener != null && v == bound && bound == tideResetAction
                    && isAttachedToWindow() && bound.isAttachedToWindow()
                    // SelectionAdapter disables the non-clickable heading
                    // itself. Its distinct, enabled Reset child is actionable.
                    && bound.isEnabled() && bound.isShown()) listener.onClick(v);
        });
        tideResetAction.setVisibility(VISIBLE);
    }

    private void hideRightLabel() {
        rightTextView.setVisibility(GONE);
        rightTextView.setOnClickListener(null);
        if (tide) {
            rightTextView.setClickable(false);
            rightTextView.setText(null, false);
            rightTextView.setContentDescription(null);
        }
    }

    public void clearTideResetAction() {
        if (tideResetAction == null) return;
        final TextView retired = tideResetAction;
        tideResetAction = null;
        tideResetScope = null;
        tideResetTitle = tideResetLabel = null;
        retired.cancelPendingInputEvents();
        retired.setPressed(false);
        retired.setVisibility(GONE);
        retired.setOnClickListener(null);
        retired.setClickable(false);
        retired.setEnabled(false);
        retired.setContentDescription(null);
        retired.setText(null);
        if (android.os.Build.VERSION.SDK_INT >= 26) retired.setTooltipText(null);
        removeView(retired);
        final FrameLayout.LayoutParams titleParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
        titleParams.leftMargin = titleParams.rightMargin = dp(sectionPaddingDp);
        titleParams.height = LayoutHelper.MATCH_PARENT;
        textView.setLayoutParams(titleParams);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (tideResetAction != null) {
            tideResetAction.cancelPendingInputEvents();
            tideResetAction.setPressed(false);
        }
        super.onDetachedFromWindow();
    }

    public void setText(CharSequence text) {
        if (tide) clearTideResetAction();
        textView.setText(text);
        hideRightLabel();
    }

    public void setText(CharSequence left, CharSequence right, OnClickListener onClickListener) {
        textView.setText(left);
        rightTextView.setText(right, false);
        rightTextView.setOnClickListener(onClickListener);
        rightTextView.setVisibility(VISIBLE);
    }

    public void setRightText(CharSequence right) {
        setRightText(right, true);
    }

    public void setRightTextMargin(int marginDp) {
        rightTextViewLayoutParams.leftMargin = dp(marginDp);
        rightTextViewLayoutParams.rightMargin = dp(marginDp);
        rightTextView.setLayoutParams(rightTextViewLayoutParams);
    }

    public void setRightText(CharSequence right, boolean moveDown) {
        rightTextView.setText(right, true, moveDown);
        rightTextView.setVisibility(VISIBLE);
    }

    public void setRightText(CharSequence right, OnClickListener onClickListener) {
        rightTextView.setText(right, false);
        rightTextView.setOnClickListener(onClickListener);
        rightTextView.setVisibility(VISIBLE);
    }

    public void setRightText(CharSequence right, boolean moveDown, OnClickListener onClickListener) {
        rightTextView.setText(right, true, moveDown);
        rightTextView.setOnClickListener(onClickListener);
        rightTextView.setVisibility(VISIBLE);
    }

    public static void createThemeDescriptions(List<ThemeDescription> descriptions, RecyclerListView listView) {
    }

    public TextView getTextView() {
        return textView;
    }

    private int getThemedColor(int key) {
        return Theme.getColor(key, resourcesProvider);
    }
}
