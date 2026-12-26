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
import android.util.TypedValue;
import android.view.Gravity;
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

import java.util.List;
import java.util.HashSet;

public class GraySectionCell extends FrameLayout implements Theme.Colorable {

    private AnimatedEmojiSpan.TextViewEmojis textView;
    private AnimatedTextView rightTextView;
    private FrameLayout.LayoutParams rightTextViewLayoutParams;
    private final Theme.ResourcesProvider resourcesProvider;
    private final int sectionPaddingDp;
    private TextView tideResetAction;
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
        final boolean tide = resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls;
        if (tide) layerHeight = 48;

        ThemeBind.backgroundColor(this, Theme.key_graySection, resourcesProvider);

        textView = new AnimatedEmojiSpan.TextViewEmojis(getContext());
        textView.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 14);
        textView.setTypeface(tide ? android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                : AndroidUtilities.bold());
        ThemeBind.textColor(textView, Theme.key_graySectionText, resourcesProvider);
        textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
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
        if (tideResetAction != null) tideResetAction.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = dp(layerHeight);
        if (tideResetAction != null && tideResetAction.getVisibility() == VISIBLE) {
            // A real, localized action can be wider than an icon. Keep a distinct,
            // at-least-48dp target and let both title and action wrap independently.
            final int gap = dp(8);
            final int usable = Math.max(1, width - dp(sectionPaddingDp * 2) - gap);
            final int desired = (int) Math.ceil(android.text.Layout.getDesiredWidth(
                    tideResetAction.getText(), tideResetAction.getPaint())) + dp(16);
            final int actionWidth = org.telegram.ui.Components.yumior.YumiorRowLayout.sectionActionWidth(usable, desired, dp(48));
            final FrameLayout.LayoutParams actionParams = (FrameLayout.LayoutParams) tideResetAction.getLayoutParams();
            actionParams.width = actionWidth;
            actionParams.gravity = (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP;
            final FrameLayout.LayoutParams titleParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
            titleParams.gravity = (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP;
            textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            titleParams.leftMargin = dp(sectionPaddingDp) + (LocaleController.isRTL ? actionWidth + gap : 0);
            titleParams.rightMargin = dp(sectionPaddingDp) + (LocaleController.isRTL ? 0 : actionWidth + gap);
            final int titleWidth = Math.max(1, usable - actionWidth);
            textView.measure(MeasureSpec.makeMeasureSpec(titleWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            tideResetAction.measure(MeasureSpec.makeMeasureSpec(actionWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            height = Math.max(height, Math.max(textView.getMeasuredHeight() + dp(12),
                    tideResetAction.getMeasuredHeight()));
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
        if (!(resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls)) {
            setText(title, action, listener);
            return;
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
            tideResetAction.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            tideResetAction.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
            tideResetAction.setFocusable(true);
            ThemeBind.textColor(tideResetAction, Theme.key_windowBackgroundWhiteGrayText, resourcesProvider);
            ThemeBind.selectorBackground(tideResetAction,
                    Theme.createSelectorDrawable(getThemedColor(Theme.key_settings_listSelector), 2),
                    null, ThemeBind.of(Theme.key_settings_listSelector), resourcesProvider);
            addView(tideResetAction, LayoutHelper.createFrame(48, LayoutHelper.MATCH_PARENT,
                    (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP,
                    sectionPaddingDp, 0, sectionPaddingDp, 0));
        }
        textView.setText(title);
        tideResetAction.setText(action);
        rightTextView.setVisibility(GONE);
        rightTextView.setOnClickListener(null);
        tideResetAction.setContentDescription(android.text.TextUtils.concat(action, ": ", title));
        if (android.os.Build.VERSION.SDK_INT >= 26) tideResetAction.setTooltipText(action);
        tideResetAction.setOnClickListener(listener);
        tideResetAction.setVisibility(VISIBLE);
    }

    public void clearTideResetAction() {
        if (tideResetAction == null || tideResetAction.getVisibility() != VISIBLE) return;
        tideResetAction.setVisibility(GONE);
        tideResetAction.setOnClickListener(null);
        tideResetAction.setContentDescription(null);
        tideResetAction.setText(null);
        if (android.os.Build.VERSION.SDK_INT >= 26) tideResetAction.setTooltipText(null);
        final FrameLayout.LayoutParams titleParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
        titleParams.leftMargin = titleParams.rightMargin = dp(sectionPaddingDp);
        textView.setLayoutParams(titleParams);
    }

    public void setText(CharSequence text) {
        textView.setText(text);
        rightTextView.setVisibility(GONE);
        rightTextView.setOnClickListener(null);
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
