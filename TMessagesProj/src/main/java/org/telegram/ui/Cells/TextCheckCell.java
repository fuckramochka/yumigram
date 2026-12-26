/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Cells;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.util.Property;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.SettingsTextLayout;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.AvatarSpan;
import org.telegram.ui.Components.AnimationProperties;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RLottieImageView;
import org.telegram.ui.Components.Switch;

import java.util.ArrayList;
import java.util.Locale;

public class TextCheckCell extends FrameLayout {
    private boolean isAnimatingToThumbInsteadOfTouch;

    public int itemId;

    private TextView textView;
    private TextView valueTextView;
    private Switch checkBox;
    private boolean needDivider;
    private boolean isMultiline;
    private int height = 50;
    private int animatedColorBackground;
    private float animationProgress;
    private Paint animationPaint;
    private float lastTouchX;
    private ObjectAnimator animator;
    private boolean drawCheckRipple;
    private int padding;
    private Theme.ResourcesProvider resourcesProvider;
    private final Theme.ResourcesProvider groupedLabelProvider;
    ImageView imageView;
    private boolean isRTL;
    private boolean adaptiveTextLayout = true;
    private boolean tideGroupedRow;

    public static final Property<TextCheckCell, Float> ANIMATION_PROGRESS = new AnimationProperties.FloatProperty<TextCheckCell>("animationProgress") {
        @Override
        public void setValue(TextCheckCell object, float value) {
            object.setAnimationProgress(value);
            object.invalidate();
        }

        @Override
        public Float get(TextCheckCell object) {
            return object.animationProgress;
        }
    };

    public TextCheckCell(Context context) {
        this(context, 21);
    }

    public TextCheckCell(Context context, int padding) {
        this(context, padding, false, null);
    }

    public TextCheckCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        this(context, 21, false, resourcesProvider);
    }

    public TextCheckCell(Context context, int padding, boolean dialog) {
        this(context, padding, dialog, null);
    }

    public TextCheckCell(Context context, int padding, boolean dialog, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        groupedLabelProvider = org.telegram.ui.Components.yumior.YumiorGroupedLabelColors.wrap(resourcesProvider,
                () -> tideGroupedRow && !isEnabled());

        this.padding = padding;
        height = org.telegram.messenger.yumigram.style.UiStyleManager.settingsMetrics().checkRowHeight;

        textView = new TextView(context);
        ThemeBind.textColor(textView, dialog ? Theme.key_dialogTextBlack : Theme.key_windowBackgroundWhiteBlackText, groupedLabelProvider);
        textView.setTextSize(usesTideTextLayout() ? android.util.TypedValue.COMPLEX_UNIT_SP : org.telegram.messenger.yumigram.style.UiStyleManager.textSizeUnit(),
                org.telegram.messenger.yumigram.style.UiStyleManager.scaledTextSize(16));
        textView.setLines(1);
        textView.setMaxLines(1);
        textView.setSingleLine(true);
        textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 70 : padding, 0, LocaleController.isRTL ? padding : 70, 0));

        valueTextView = new TextView(context);
        ThemeBind.textColor(valueTextView, dialog ? Theme.key_dialogIcon : Theme.key_windowBackgroundWhiteGrayText2, groupedLabelProvider);
        valueTextView.setTextSize(usesTideTextLayout() ? android.util.TypedValue.COMPLEX_UNIT_SP : org.telegram.messenger.yumigram.style.UiStyleManager.textSizeUnit(),
                org.telegram.messenger.yumigram.style.UiStyleManager.scaledTextSize(13));
        valueTextView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        valueTextView.setLines(1);
        valueTextView.setMaxLines(1);
        valueTextView.setSingleLine(true);
        valueTextView.setPadding(0, 0, 0, 0);
        valueTextView.setEllipsize(TextUtils.TruncateAt.END);
        addView(valueTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 70 : padding, 35, LocaleController.isRTL ? padding : 70, 0));

        checkBox = new Switch(context, resourcesProvider);
        checkBox.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
        addView(checkBox, LayoutHelper.createFrame(37, 20, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, 22, 0, 22, 0));

        setClipChildren(false);

        isRTL = LocaleController.isRTL;
        if (usesAdaptiveTextLayout()) {
            textView.setSingleLine(false);
            textView.setMaxLines(usesTideTextLayout() ? Integer.MAX_VALUE : 2);
        }
    }

    private boolean usesTideTextLayout() {
        return resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls;
    }

    /** The built-in grouped adapter uses this native switch row as a single action. */
    public void setTideGroupedRow(boolean grouped) {
        final boolean next = grouped && usesTideTextLayout();
        if (tideGroupedRow == next) return;
        tideGroupedRow = next;
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, next ? 16 : UiStyleManager.scaledTextSize(16));
        valueTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, next ? 13 : UiStyleManager.scaledTextSize(13));
        textView.setTypeface(next ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT);
        final int semantics = next ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_AUTO;
        textView.setImportantForAccessibility(semantics);
        valueTextView.setImportantForAccessibility(semantics);
        checkBox.setImportantForAccessibility(semantics);
        setImportantForAccessibility(next ? IMPORTANT_FOR_ACCESSIBILITY_YES : IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (!next) {
            checkBox.setEnabled(isEnabled());
            textView.setAlpha(isEnabled() ? 1f : .5f);
            valueTextView.setAlpha(isEnabled() ? 1f : .5f);
            checkBox.setAlpha(isEnabled() ? 1f : .5f);
        }
        ThemeBind.update(textView);
        ThemeBind.update(valueTextView);
        final LayoutParams switchParams = (LayoutParams) checkBox.getLayoutParams();
        switchParams.leftMargin = switchParams.rightMargin = AndroidUtilities.dp(next ? 26 : 22);
        requestLayout();
    }

    private boolean usesAdaptiveTextLayout() {
        return adaptiveTextLayout && (usesTideTextLayout() || UiStyleManager.getCurrent() != InterfaceStyle.STANDARD_TELEGRAM);
    }

    /** For subclasses that control the text block and its animated height themselves. */
    protected final void disableAdaptiveTextLayout() {
        adaptiveTextLayout = false;
        textView.setSingleLine(true);
        textView.setMaxLines(1);
    }

    private void measureAdaptiveText(int widthSpec) {
        if (isRTL != LocaleController.isRTL) {
            updateRTL();
        }
        final int width = MeasureSpec.getSize(widthSpec);
        final boolean withValue = valueTextView.getVisibility() == VISIBLE;
        final int start = AndroidUtilities.dp(imageView != null && imageView.getVisibility() == VISIBLE ? 65
                : tideGroupedRow ? Math.max(28, padding) : padding);
        final int end = AndroidUtilities.dp(checkBox.getVisibility() == VISIBLE
                ? (tideGroupedRow ? 74 : 70) : (tideGroupedRow ? 28 : 21));
        final int textWidth = Math.max(0, width - getPaddingLeft() - getPaddingRight() - start - end);
        final int exactWidth = MeasureSpec.makeMeasureSpec(textWidth, MeasureSpec.EXACTLY);
        final int naturalHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        textView.measure(exactWidth, naturalHeight);
        if (withValue) {
            valueTextView.measure(exactWidth, naturalHeight);
        }
        final int minimum = tideGroupedRow ? (withValue ? 64 : 52)
                : withValue ? UiStyleManager.settingsMetrics().valueRowHeight : height;
        final SettingsTextLayout fit = SettingsTextLayout.fit(
                Math.max(0, AndroidUtilities.dp(Math.max(48, minimum)) - getPaddingTop() - getPaddingBottom()),
                textView.getMeasuredHeight(), withValue ? valueTextView.getMeasuredHeight() : 0,
                AndroidUtilities.dp(tideGroupedRow ? 4 : 3), AndroidUtilities.dp(tideGroupedRow ? 10 : 9), needDivider ? 1 : 0);
        configureTextPosition(textView, start, end, fit.titleTop);
        configureTextPosition(valueTextView, start, end, fit.valueTop);
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(fit.height + getPaddingTop() + getPaddingBottom(), MeasureSpec.EXACTLY));
    }

    private void configureTextPosition(TextView view, int start, int end, int top) {
        final LayoutParams params = (LayoutParams) view.getLayoutParams();
        params.width = LayoutParams.MATCH_PARENT;
        params.height = LayoutParams.WRAP_CONTENT;
        params.leftMargin = isRTL ? end : start;
        params.rightMargin = isRTL ? start : end;
        params.topMargin = top;
        params.gravity = (isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP;
    }

    private void configureValueLines(boolean multiline) {
        valueTextView.setSingleLine(false);
        valueTextView.setMaxLines(multiline ? Integer.MAX_VALUE : 2);
        valueTextView.setEllipsize(multiline ? null : TextUtils.TruncateAt.END);
        valueTextView.setPadding(0, 0, 0, 0);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        checkBox.setEnabled(enabled);
        if (tideGroupedRow) applyGroupedEnabled(enabled);
    }

    private void applyGroupedEnabled(boolean enabled) {
        textView.animate().cancel();
        valueTextView.animate().cancel();
        checkBox.animate().cancel();
        // Keep disabled labels legible; the actual inactive switch and native
        // disabled accessibility semantics communicate that the row is inactive.
        textView.setAlpha(1f);
        valueTextView.setAlpha(1f);
        ThemeBind.update(textView);
        ThemeBind.update(valueTextView);
        checkBox.setAlpha(enabled ? 1f : .55f);
        checkBox.setEnabled(enabled);
    }

    public void setCheckBoxIcon(int icon) {
        checkBox.setIcon(icon);
    }

    public Switch getCheckBox() {
        return checkBox;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (usesAdaptiveTextLayout()) {
            measureAdaptiveText(widthMeasureSpec);
        } else if (isMultiline) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        } else {
            int targetHeight = valueTextView.getVisibility() == VISIBLE
                    ? org.telegram.messenger.yumigram.style.UiStyleManager.settingsMetrics().valueRowHeight : height;
            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(targetHeight) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY));
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        lastTouchX = event.getX();
        return super.onTouchEvent(event);
    }

    public void setDivider(boolean divider) {
        needDivider = divider;
        setWillNotDraw(!divider);
    }

    public void setTextAndCheck(CharSequence text, boolean checked, boolean divider) {
        AvatarSpan.checkSpansParent(text, this);
        textView.setText(text);
        isMultiline = false;
        checkBox.setVisibility(View.VISIBLE);
        checkBox.setChecked(checked, attached && (!usesTideTextLayout() || org.telegram.ui.Components.yumior.YumiorStyle.motionAllowed()));
        needDivider = divider;
        valueTextView.setVisibility(GONE);
        LayoutParams layoutParams = (LayoutParams) textView.getLayoutParams();
        layoutParams.height = LayoutParams.MATCH_PARENT;
        layoutParams.topMargin = 0;
        textView.setLayoutParams(layoutParams);
        setWillNotDraw(!divider);
    }

    public void updateRTL() {
        if (isRTL == LocaleController.isRTL) {
            return;
        }
        isRTL = LocaleController.isRTL;
        if (usesAdaptiveTextLayout()) {
            int gravity = isRTL ? Gravity.RIGHT : Gravity.LEFT;
            textView.setGravity(gravity | Gravity.CENTER_VERTICAL);
            valueTextView.setGravity(gravity);
            ((LayoutParams) checkBox.getLayoutParams()).gravity =
                    (isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL;
            if (imageView != null) {
                ((LayoutParams) imageView.getLayoutParams()).gravity = gravity | Gravity.CENTER_VERTICAL;
            }
            requestLayout();
            return;
        }

        textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        removeView(textView);
        addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 70 : padding, 0, LocaleController.isRTL ? padding : 70, 0));

        valueTextView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        removeView(valueTextView);
        addView(valueTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 64 : padding, 36, LocaleController.isRTL ? padding : 64, 0));

        removeView(checkBox);
        addView(checkBox, LayoutHelper.createFrame(37, 20, (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, 22, 0, 22, 0));
    }

    public void setColors(int key, int switchKey, int switchKeyChecked, int switchThumb, int switchThumbChecked) {
        ThemeBind.textColor(textView, key, groupedLabelProvider);
        checkBox.setColors(switchKey, switchKeyChecked, switchThumb, switchThumbChecked);
        textView.setTag(key);
    }

    public void setTypeface(Typeface typeface) {
        textView.setTypeface(typeface);
    }

    public void setHeight(int value) {
        height = value;
    }

    public void setDrawCheckRipple(boolean value) {
        drawCheckRipple = value;
    }

    @Override
    public void setPressed(boolean pressed) {
        if (drawCheckRipple) {
            checkBox.setDrawRipple(pressed);
        }
        super.setPressed(pressed);
    }

    public TextView getValueTextView() { // [AI-ALWAYS]
        return valueTextView;
    }

    public void setTextAndValueAndCheck(String text, String value, boolean checked, boolean multiline, boolean divider) {
        AvatarSpan.checkSpansParent(text, this);
        textView.setText(text);
        valueTextView.setText(value);
        checkBox.setVisibility(View.VISIBLE);
        checkBox.setChecked(checked, false);
        needDivider = divider;
        valueTextView.setVisibility(VISIBLE);
        isMultiline = multiline;
        if (usesAdaptiveTextLayout()) {
            configureValueLines(multiline);
        } else if (multiline) {
            valueTextView.setLines(0);
            valueTextView.setMaxLines(0);
            valueTextView.setSingleLine(false);
            valueTextView.setEllipsize(null);
            valueTextView.setPadding(0, 0, 0, AndroidUtilities.dp(11));
        } else {
            valueTextView.setLines(1);
            valueTextView.setMaxLines(1);
            valueTextView.setSingleLine(true);
            valueTextView.setEllipsize(TextUtils.TruncateAt.END);
            valueTextView.setPadding(0, 0, 0, 0);
        }
        LayoutParams layoutParams = (LayoutParams) textView.getLayoutParams();
        layoutParams.height = LayoutParams.WRAP_CONTENT;
        layoutParams.topMargin = AndroidUtilities.dp(10);
        textView.setLayoutParams(layoutParams);
        setWillNotDraw(!divider);
    }

    public void setTextAndValue(String text, String value, boolean multiline, boolean divider) {
        AvatarSpan.checkSpansParent(text, this);
        textView.setText(text);
        valueTextView.setText(value);
        checkBox.setVisibility(View.GONE);
        needDivider = divider;
        valueTextView.setVisibility(VISIBLE);
        isMultiline = multiline;
        if (usesAdaptiveTextLayout()) {
            configureValueLines(multiline);
        } else if (multiline) {
            valueTextView.setLines(0);
            valueTextView.setMaxLines(0);
            valueTextView.setSingleLine(false);
            valueTextView.setEllipsize(null);
            valueTextView.setPadding(0, 0, 0, AndroidUtilities.dp(11));
        } else {
            valueTextView.setLines(1);
            valueTextView.setMaxLines(1);
            valueTextView.setSingleLine(true);
            valueTextView.setEllipsize(TextUtils.TruncateAt.END);
            valueTextView.setPadding(0, 0, 0, 0);
        }
        LayoutParams layoutParams = (LayoutParams) textView.getLayoutParams();
        layoutParams.height = LayoutParams.WRAP_CONTENT;
        layoutParams.topMargin = AndroidUtilities.dp(10);
        textView.setLayoutParams(layoutParams);
        setWillNotDraw(!divider);
    }

    public void setEnabled(boolean value, ArrayList<Animator> animators) {
        super.setEnabled(value);
        if (tideGroupedRow) {
            applyGroupedEnabled(value);
            return;
        }
        // A Yumior holder can leave a disabled group before being rebound as
        // an enabled flat row. Restore the actual native child enabled state.
        if (usesTideTextLayout()) checkBox.setEnabled(value);
        if (animators != null) {
            animators.add(ObjectAnimator.ofFloat(textView, View.ALPHA, value ? 1.0f : 0.5f));
            animators.add(ObjectAnimator.ofFloat(checkBox, View.ALPHA, value ? 1.0f : 0.5f));
            if (valueTextView.getVisibility() == VISIBLE) {
                animators.add(ObjectAnimator.ofFloat(valueTextView, View.ALPHA, value ? 1.0f : 0.5f));
            }
        } else {
            textView.setAlpha(value ? 1.0f : 0.5f);
            checkBox.setAlpha(value ? 1.0f : 0.5f);
            if (valueTextView.getVisibility() == VISIBLE) {
                valueTextView.setAlpha(value ? 1.0f : 0.5f);
            }
        }
    }

    public void setChecked(boolean checked) {
        checkBox.setChecked(checked, !tideGroupedRow || org.telegram.ui.Components.yumior.YumiorStyle.motionAllowed());
    }

    public boolean isChecked() {
        return checkBox.isChecked();
    }

    @Override
    public void setBackgroundColor(int color) {
        if (animatedColorBackground != color) {
            clearAnimation();
            animatedColorBackground = 0;
            super.setBackgroundColor(color);
        }
    }

    public void setBackgroundColorAnimated(boolean checked, int color) {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (animatedColorBackground != 0) {
            setBackgroundColor(animatedColorBackground);
        }
        if (animationPaint == null) {
            animationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        }
        checkBox.setOverrideColor(checked ? 1 : 2);
        animatedColorBackground = color;
        animationPaint.setColor(animatedColorBackground);
        animationProgress = 0.0f;
        animator = ObjectAnimator.ofFloat(this, ANIMATION_PROGRESS, 0.0f, 1.0f);
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                animatedColorBackground = 0;
                setBackgroundColor(color);
                invalidate();
            }
        });
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT);
        animator.setDuration(240).start();
    }

    private void setAnimationProgress(float value) {
        animationProgress = value;
        float tx = getLastTouchX();
        float rad = Math.max(tx, getMeasuredWidth() - tx) + AndroidUtilities.dp(40);
        float cx = tx;
        int cy = getMeasuredHeight() / 2;
        float animatedRad = rad * animationProgress;
        checkBox.setOverrideColorProgress(cx, cy, animatedRad);
    }

    public void setBackgroundColorAnimatedReverse(int color) {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }

        int from = animatedColorBackground != 0 ? animatedColorBackground : getBackground() instanceof ColorDrawable ? ((ColorDrawable) getBackground()).getColor() : 0;
        if (animationPaint == null) animationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        animationPaint.setColor(from);

        setBackgroundColor(color);
        checkBox.setOverrideColor(1);
        animatedColorBackground = color;
        animator = ObjectAnimator.ofFloat(this, ANIMATION_PROGRESS, 1, 0).setDuration(240);
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                setBackgroundColor(color);
                animatedColorBackground = 0;
                invalidate();
            }
        });
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT);
        animator.start();
    }

    private float getLastTouchX() {
        return isAnimatingToThumbInsteadOfTouch ? (LocaleController.isRTL ? AndroidUtilities.dp(22) : getMeasuredWidth() - AndroidUtilities.dp(42)) : lastTouchX;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (animatedColorBackground != 0) {
            float tx = getLastTouchX();
            float rad = Math.max(tx, getMeasuredWidth() - tx) + AndroidUtilities.dp(40);
            float cx = tx;
            int cy = getMeasuredHeight() / 2;
            float animatedRad = rad * animationProgress;
            canvas.drawCircle(cx, cy, animatedRad, animationPaint);
        }
        if (needDivider) {
            Paint dividerPaint = resourcesProvider != null ? resourcesProvider.getPaint(Theme.key_paint_divider) : Theme.dividerPaint;
            if (dividerPaint != null) {
                if (imageView != null) {
                    int inset = org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                            == org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM
                            ? padding : Math.max(padding, org.telegram.messenger.yumigram.style.UiStyleManager.settingsMetrics().dividerInset);
                    int pixelInset = AndroidUtilities.dp(inset);
                    canvas.drawLine(LocaleController.isRTL ? 0 : pixelInset, getMeasuredHeight() - 1, getMeasuredWidth() - (LocaleController.isRTL ? pixelInset : 0), getMeasuredHeight() - 1, dividerPaint);
                } else {
                    int inset = org.telegram.messenger.yumigram.style.UiStyleManager.settingsMetrics().dividerInset;
                    canvas.drawLine(LocaleController.isRTL ? 0 : AndroidUtilities.dp(inset), getMeasuredHeight() - 1, getMeasuredWidth() - (LocaleController.isRTL ? AndroidUtilities.dp(inset) : 0), getMeasuredHeight() - 1, dividerPaint);
                }
            }
        }
    }

    public void setAnimatingToThumbInsteadOfTouch(boolean animatingToThumbInsteadOfTouch) {
        isAnimatingToThumbInsteadOfTouch = animatingToThumbInsteadOfTouch;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!usesAdaptiveTextLayout() || checkBox.getVisibility() == VISIBLE) {
            info.setClassName("android.widget.Switch");
            info.setCheckable(true);
            info.setChecked(checkBox.isChecked());
        }
        StringBuilder sb = new StringBuilder();
        sb.append(textView.getText());
        if ((!usesAdaptiveTextLayout() || valueTextView.getVisibility() == VISIBLE)
                && !TextUtils.isEmpty(valueTextView.getText())) {
            sb.append('\n');
            sb.append(valueTextView.getText());
        }
        info.setContentDescription(sb);
    }

    boolean attached;

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        attached = false;
    }

    public void setColorfullIcon(int color, int resId) {
        if (imageView == null) {
            imageView = new RLottieImageView(getContext());
            imageView.setScaleType(ImageView.ScaleType.CENTER);
            addView(imageView, LayoutHelper.createFrame(29, 29, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL, 19, 0, 19, 0));
            padding = AndroidUtilities.dp(65);
            ((MarginLayoutParams)textView.getLayoutParams()).leftMargin = LocaleController.isRTL ? 70 : padding;
            ((MarginLayoutParams)textView.getLayoutParams()).rightMargin = LocaleController.isRTL ? padding: 70;
        }
        imageView.setVisibility(VISIBLE);
        imageView.setPadding(AndroidUtilities.dp(2), AndroidUtilities.dp(2), AndroidUtilities.dp(2), AndroidUtilities.dp(2));
        imageView.setImageResource(resId);
        imageView.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        imageView.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(9), color));
    }
}
