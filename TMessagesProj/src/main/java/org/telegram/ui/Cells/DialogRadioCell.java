/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RadioButton;

import java.util.ArrayList;

public class DialogRadioCell extends FrameLayout {

    public int itemId;

    private TextView textView;
    private TextView valueTextView;
    private RadioButton radioButton;
    private boolean needDivider;
    private boolean scalableText;
    private final boolean tideText;
    private final Theme.ResourcesProvider groupedLabelProvider;
    private boolean tideGroupedRow;
    private int padding = 23;

    public DialogRadioCell(Context context) {
        this(context, false);
    }

    public DialogRadioCell(Context context, boolean dialog) {
        this(context, dialog, null);
    }

    public DialogRadioCell(Context context, boolean dialog, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        tideText = resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls;
        groupedLabelProvider = org.telegram.ui.Components.yumior.YumiorGroupedLabelColors.wrap(resourcesProvider,
                () -> tideGroupedRow && !isEnabled());

        textView = new TextView(context);
        if (dialog) {
            ThemeBind.textColor(textView, Theme.key_dialogTextBlack, groupedLabelProvider);
        } else {
            ThemeBind.textColor(textView, Theme.key_windowBackgroundWhiteBlackText, groupedLabelProvider);
        }
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        textView.setLines(1);
        textView.setMaxLines(1);
        textView.setSingleLine(true);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 61 : 23, 0, LocaleController.isRTL ? 23 : 61, 0));

        valueTextView = new TextView(context);
        if (dialog) {
            ThemeBind.textColor(valueTextView, Theme.key_dialogTextBlue2, groupedLabelProvider);
        } else {
            ThemeBind.textColor(valueTextView, Theme.key_windowBackgroundWhiteValueText, groupedLabelProvider);
        }
        valueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        valueTextView.setLines(1);
        valueTextView.setMaxLines(1);
        valueTextView.setSingleLine(true);
        valueTextView.setEllipsize(TextUtils.TruncateAt.END);
        valueTextView.setGravity((LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL);
        valueTextView.setVisibility(View.GONE);
        addView(valueTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP, 23, 0, 23, 0));

        radioButton = new RadioButton(context);
        radioButton.setSize(dp(20));
        if (dialog) {
            ThemeBind.radioColors(radioButton, Theme.key_dialogRadioBackground, Theme.key_dialogRadioBackgroundChecked, resourcesProvider);
        } else {
            ThemeBind.radioColors(radioButton, Theme.key_radioBackground, Theme.key_radioBackgroundChecked, resourcesProvider);
        }
        addView(radioButton, LayoutHelper.createFrame(22, 22, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP, 20, 15, 20, 0));

        if (tideText) {
            // The fallback row is the actionable radio option, not three
            // separate nodes for the title, value, and painted indicator.
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            textView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            valueTextView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            radioButton.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        updateLayout();
    }

    /** Horizontal text padding: 23 in dialogs, 21 in settings lists to line up with headers and switches. */
    public void setHorizontalPadding(int paddingDp) {
        if (padding != paddingDp) {
            padding = paddingDp;
            ((MarginLayoutParams) valueTextView.getLayoutParams()).leftMargin = dp(paddingDp);
            ((MarginLayoutParams) valueTextView.getLayoutParams()).rightMargin = dp(paddingDp);
            updateLayout();
        }
    }

    public void setTideGroupedRow(boolean grouped) {
        final boolean next = grouped && tideText;
        if (tideGroupedRow == next) return;
        tideGroupedRow = next;
        textView.setTypeface(next
                ? android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                : android.graphics.Typeface.DEFAULT);
        valueTextView.setTextSize(next ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, next ? 13 : 16);
        valueTextView.setSingleLine(!next);
        valueTextView.setMaxLines(next ? Integer.MAX_VALUE : 1);
        valueTextView.setEllipsize(next ? null : TextUtils.TruncateAt.END);
        if (!next) {
            radioButton.setEnabled(isEnabled());
            textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            valueTextView.setGravity((LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL);
            valueTextView.setLayoutParams(LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.MATCH_PARENT,
                    (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP, padding, 0, padding, 0));
        }
        ThemeBind.update(textView);
        ThemeBind.update(valueTextView);
        updateLayout();
    }

    public void setScalableText(boolean scalableText) {
        if (tideGroupedRow) {
            this.scalableText = true;
            textView.setSingleLine(false);
            textView.setMaxLines(Integer.MAX_VALUE);
            textView.setEllipsize(null);
            textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            updateLayout();
            return;
        }
        if (this.scalableText != scalableText) {
            this.scalableText = scalableText;
            textView.setSingleLine(!scalableText);
            updateLayout();
        }
        textView.setTextSize(tideText ? TypedValue.COMPLEX_UNIT_SP : scalableText ? UiStyleManager.textSizeUnit() : TypedValue.COMPLEX_UNIT_DIP,
                scalableText ? UiStyleManager.scaledTextSize(16) : 16);
        if (tideText) {
            // The constructor sets a one-line limit for normal dialogs.
            // Make the multi-line fallback explicit after every recycle.
            textView.setMaxLines(scalableText ? Integer.MAX_VALUE : 1);
            textView.setEllipsize(scalableText ? null : TextUtils.TruncateAt.END);
        }
    }

    private void updateLayout() {
        if (tideGroupedRow) {
            final boolean rtl = LocaleController.isRTL;
            final int gravity = (rtl ? Gravity.RIGHT : Gravity.LEFT);
            textView.setGravity(gravity | Gravity.TOP);
            valueTextView.setGravity(gravity | Gravity.TOP);
            textView.setLayoutParams(LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT,
                    gravity | Gravity.TOP, rtl ? 60 : 28, 0, rtl ? 28 : 60, 0));
            valueTextView.setLayoutParams(LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT,
                    gravity | Gravity.TOP, rtl ? 60 : 28, 0, rtl ? 28 : 60, 0));
            radioButton.setLayoutParams(LayoutHelper.createFrame(22, 22,
                    (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, 26, 0, 26, 0));
            return;
        }
        textView.setLayoutParams(
            valueTextView.getVisibility() == View.VISIBLE ?
                LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? padding : 61, 0, LocaleController.isRTL ? 61 : padding, 0) :
                LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 61 : padding, 0, LocaleController.isRTL ? padding : 61, 0)
        );
        radioButton.setLayoutParams(
            valueTextView.getVisibility() == View.VISIBLE ?
                LayoutHelper.createFrame(22, 22, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, 20, 15, 20, 0) :
                LayoutHelper.createFrame(22, 22, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) |
                        (scalableText ? Gravity.CENTER_VERTICAL : Gravity.TOP), 20, scalableText ? 0 : 15, 20, 0)
        );
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int rowWidth = MeasureSpec.getSize(widthMeasureSpec);
        final int dividerHeight = needDivider ? 1 : 0;
        if (tideGroupedRow) {
            // Measured text block + native trailing indication: even a translated
            // long value does not squeeze away title or overlap its check target.
            final boolean rtl = LocaleController.isRTL;
            final int start = dp(28), end = dp(60);
            final int exactWidth = MeasureSpec.makeMeasureSpec(Math.max(0, rowWidth - start - end
                    - getPaddingLeft() - getPaddingRight()), MeasureSpec.EXACTLY);
            final int natural = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            textView.measure(exactWidth, natural);
            final boolean value = valueTextView.getVisibility() == VISIBLE;
            if (value) valueTextView.measure(exactWidth, natural);
            final org.telegram.messenger.yumigram.style.SettingsTextLayout fit =
                    org.telegram.messenger.yumigram.style.SettingsTextLayout.fit(dp(value ? 64 : 52),
                            textView.getMeasuredHeight(), value ? valueTextView.getMeasuredHeight() : 0, dp(4), dp(10), dividerHeight);
            configureGroupedTextPosition(textView, rtl, start, end, fit.titleTop);
            configureGroupedTextPosition(valueTextView, rtl, start, end, fit.valueTop);
            final LayoutParams indicator = (LayoutParams) radioButton.getLayoutParams();
            indicator.gravity = (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL;
            super.onMeasure(MeasureSpec.makeMeasureSpec(rowWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(fit.height + getPaddingTop() + getPaddingBottom(), MeasureSpec.EXACTLY));
            return;
        }
        if (scalableText && valueTextView.getVisibility() == View.GONE) {
            final int textWidth = MeasureSpec.makeMeasureSpec(
                    Math.max(0, rowWidth - getPaddingLeft() - getPaddingRight() - dp(61 + padding)),
                    MeasureSpec.EXACTLY);
            textView.measure(textWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            final int contentHeight = Math.max(dp(50), textView.getMeasuredHeight() + dp(12));
            textView.measure(textWidth, MeasureSpec.makeMeasureSpec(contentHeight, MeasureSpec.EXACTLY));
            final int radioSize = MeasureSpec.makeMeasureSpec(dp(22), MeasureSpec.EXACTLY);
            radioButton.measure(radioSize, radioSize);
            setMeasuredDimension(rowWidth, contentHeight + dividerHeight);
            return;
        }
        setMeasuredDimension(rowWidth, dp(50) + dividerHeight);

        int availableWidth = getMeasuredWidth() - getPaddingLeft() - getPaddingRight() - dp(61 + padding + (valueTextView.getVisibility() == View.VISIBLE ? 12 : 0));
        radioButton.measure(MeasureSpec.makeMeasureSpec(dp(22), MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(dp(22), MeasureSpec.EXACTLY));
        if (valueTextView.getVisibility() == View.VISIBLE) {
            valueTextView.measure(MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
            availableWidth -= valueTextView.getMeasuredWidth() + dp(12);
        }
        textView.measure(MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    private void configureGroupedTextPosition(TextView text, boolean rtl, int start, int end, int top) {
        final LayoutParams params = (LayoutParams) text.getLayoutParams();
        params.width = LayoutParams.MATCH_PARENT;
        params.height = LayoutParams.WRAP_CONTENT;
        params.gravity = (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP;
        params.leftMargin = rtl ? end : start;
        params.rightMargin = rtl ? start : end;
        params.topMargin = top;
        text.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
    }

    public void setTextColor(int color) {
        textView.setTextColor(color);
    }

    public void setText(CharSequence text, boolean checked, boolean divider) {
        valueTextView.setVisibility(View.GONE);
        textView.setText(text);
        radioButton.setChecked(checked, false);
        needDivider = divider;
        updateLayout();
        setWillNotDraw(!divider);
    }

    public void setTextAndValue(CharSequence text, CharSequence value, boolean checked, boolean divider) {
        valueTextView.setVisibility(View.VISIBLE);
        valueTextView.setText(value);
        textView.setText(text);
        radioButton.setChecked(checked, false);
        needDivider = divider;
        updateLayout();
        setWillNotDraw(!divider);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!tideText) return;
        info.setClassName(android.widget.RadioButton.class.getName());
        info.setCheckable(true);
        info.setChecked(radioButton.isChecked());
        CharSequence label = textView.getText();
        if (valueTextView.getVisibility() == VISIBLE && !TextUtils.isEmpty(valueTextView.getText())) {
            label = TextUtils.concat(label, "\n", valueTextView.getText());
        }
        info.setText(label);
    }

    public boolean isChecked() {
        return radioButton.isChecked();
    }

    public void setChecked(boolean checked, boolean animated) {
        radioButton.setChecked(checked, animated);
    }

    public void setEnabled(boolean value, boolean animated) {
        super.setEnabled(value);
        if (tideGroupedRow) {
            textView.animate().cancel();
            valueTextView.animate().cancel();
            radioButton.animate().cancel();
            textView.setAlpha(1f);
            valueTextView.setAlpha(1f);
            ThemeBind.update(textView);
            ThemeBind.update(valueTextView);
            radioButton.setAlpha(value ? 1f : .55f);
            radioButton.setEnabled(value);
            return;
        }
        // On grouped -> flat reuse, do not retain the old disabled indicator.
        if (tideText) radioButton.setEnabled(value);
        if (animated) {
            textView.animate().alpha(value ? 1.0f : 0.5f).start();
            valueTextView.animate().alpha(value ? 1.0f : 0.5f).start();
            radioButton.animate().alpha(value ? 1.0f : 0.5f).start();
        } else {
            textView.setAlpha(value ? 1.0f : 0.5f);
            valueTextView.setAlpha(value ? 1.0f : 0.5f);
            radioButton.setAlpha(value ? 1.0f : 0.5f);
        }
    }

   public void setEnabled(boolean value, ArrayList<Animator> animators) {
        if (tideGroupedRow) {
            setEnabled(value, false);
            return;
        }
        if (tideText) {
            super.setEnabled(value);
            radioButton.setEnabled(value);
        }
        if (animators != null) {
            animators.add(ObjectAnimator.ofFloat(textView, "alpha", value ? 1.0f : 0.5f));
            animators.add(ObjectAnimator.ofFloat(valueTextView, "alpha", value ? 1.0f : 0.5f));
            animators.add(ObjectAnimator.ofFloat(radioButton, "alpha", value ? 1.0f : 0.5f));
        } else {
            textView.setAlpha(value ? 1.0f : 0.5f);
            valueTextView.setAlpha(value ? 1.0f : 0.5f);
            radioButton.setAlpha(value ? 1.0f : 0.5f);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (needDivider) {
            canvas.drawLine(dp(LocaleController.isRTL ? 0 : padding), getHeight() - 1, getMeasuredWidth() - dp(LocaleController.isRTL ? padding : 0), getHeight() - 1, Theme.dividerPaint);
        }
    }
}
