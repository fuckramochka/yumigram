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
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextUtils;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.text.style.URLSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.view.GestureDetectorCompat;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LinkPath;
import org.telegram.ui.Components.LinkSpanDrawable;
import org.telegram.ui.Components.LoadingDrawable;
import org.telegram.ui.Components.StaticLayoutEx;
import org.telegram.ui.Components.URLSpanNoUnderline;

import java.util.concurrent.atomic.AtomicReference;

public class AboutLinkCell extends FrameLayout implements Theme.Colorable {

    private StaticLayout textLayout;
    private String oldText;
    private boolean oldParseLinks;
    private int textX;
    private int textY;
    private boolean profileV2Layout;
    private boolean profileV2Colored;
    private int profileV2LabelColor;
    private int profileV2CardColor;
    private boolean profileV2Divider;
    private TextPaint profileV2TextPaint;
    private int profileV2LabelHeight;
    private int profileV2PreviewBodyHeight;
    private int profileV2CollapsedHeight;
    private boolean profileV2DirectionInitialized;
    private boolean profileV2Rtl;
    private final Paint profileV2DividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint profileV2DividerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private SpannableStringBuilder stringBuilder;
    private CharSequence accessibilityText;
    private TextView valueTextView;
    private TextView showMoreTextView;
    private FrameLayout showMoreTextBackgroundView;
    private FrameLayout bottomShadow;
    private Drawable showMoreBackgroundDrawable;

    private LinkSpanDrawable pressedLink;
    private float pressedLinkYOffset;
    private Layout pressedLinkLayout;
    private LinkSpanDrawable.LinkCollector links;
    private Point urlPathOffset = new Point();
    private LinkPath urlPath = new LinkPath(true);
    private Browser.Progress currentProgress;
    private LoadingDrawable currentLoading;

    private BaseFragment parentFragment;
    private Theme.ResourcesProvider resourcesProvider;

    private FrameLayout container;
    private Drawable rippleBackground;

    private StaticLayout firstThreeLinesLayout;
    private StaticLayout[] nextLinesLayouts = null;
    private int lastInlineLine = -1;
    private Point[] nextLinesLayoutsPositions;
    private boolean needSpace = false;
    private boolean moreButtonDisabled;

    private GestureDetectorCompat gestureDetector;

    public AboutLinkCell(Context context, BaseFragment fragment) {
        this(context, fragment, null);
    }

    public AboutLinkCell(Context context, BaseFragment fragment, Theme.ResourcesProvider resourcesProvider) {
        super(context);

        this.resourcesProvider = resourcesProvider;
        parentFragment = fragment;

        container = new FrameLayout(context);
        container.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        links = new LinkSpanDrawable.LinkCollector(container);
        rippleBackground = Theme.createRadSelectorDrawable(Theme.getColor(Theme.key_listSelector, resourcesProvider), 0, 0);

        valueTextView = new TextView(context);
        valueTextView.setVisibility(GONE);
        ThemeBind.textColor(valueTextView, Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
        valueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        valueTextView.setLines(1);
        valueTextView.setMaxLines(1);
        valueTextView.setSingleLine(true);
        valueTextView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        valueTextView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        valueTextView.setFocusable(false);
        container.addView(valueTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.BOTTOM, 18, 0, 18, 10));

        bottomShadow = new FrameLayout(context);
        Drawable shadowDrawable = context.getResources().getDrawable(R.drawable.gradient_bottom).mutate();
        ThemeBind.drawableColorFilter(this, shadowDrawable, Theme.key_windowBackgroundWhite, resourcesProvider, PorterDuff.Mode.SRC_ATOP);
        bottomShadow.setBackground(shadowDrawable);
        addView(bottomShadow, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 12, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL, 16, 0, 16, 0));

        addView(container, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.FILL_HORIZONTAL));

        showMoreTextView = new TextView(context) {
            private boolean pressed = false;
            @Override
            public boolean onTouchEvent(MotionEvent event) {
                boolean wasPressed = pressed;
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    pressed = true;
                } else if (event.getAction() != MotionEvent.ACTION_MOVE) {
                    pressed = false;
                }
                if (wasPressed != pressed) {
                    invalidate();
                }
                // A clickable TextView must receive ACTION_DOWN as well as ACTION_UP.
                return profileV2Layout ? super.onTouchEvent(event) || pressed : pressed || super.onTouchEvent(event);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                if (pressed) {
                    AndroidUtilities.rectTmp.set(0, 0, getWidth(), getHeight());
                    canvas.drawRoundRect(AndroidUtilities.rectTmp, dp(4), dp(4), Theme.chat_urlPaint);
                }
                super.onDraw(canvas);
            }
        };
        ThemeBind.textColor(showMoreTextView, Theme.key_windowBackgroundWhiteBlueText, resourcesProvider);
        showMoreTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        showMoreTextView.setLines(1);
        showMoreTextView.setMaxLines(1);
        showMoreTextView.setSingleLine(true);
        showMoreTextView.setText(LocaleController.getString(R.string.DescriptionMore));
        showMoreTextView.setOnClickListener(e -> {
            updateCollapse(true, true);
        });
        showMoreTextView.setPadding(dp(2), 0, dp(2), 0);
        showMoreTextBackgroundView = new FrameLayout(context);
        showMoreBackgroundDrawable = context.getResources().getDrawable(R.drawable.gradient_left).mutate();
        ThemeBind.drawableColorFilter(this, showMoreBackgroundDrawable, Theme.key_windowBackgroundWhite, resourcesProvider, PorterDuff.Mode.MULTIPLY);
        showMoreTextBackgroundView.setBackground(showMoreBackgroundDrawable);
        showMoreTextBackgroundView.setPadding(
            showMoreTextBackgroundView.getPaddingLeft() + dp(4),
            dp(1),
            0,
            dp(3)
        );
        showMoreTextBackgroundView.addView(showMoreTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        addView(showMoreTextBackgroundView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.RIGHT | Gravity.BOTTOM, 18 - showMoreTextBackgroundView.getPaddingLeft() / AndroidUtilities.density, 0, 18 - showMoreTextBackgroundView.getPaddingRight() / AndroidUtilities.density, 6));
        backgroundPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));

        setWillNotDraw(false);
    }

    protected int processColor(int color) {
        return color;
    }

    private int lastRippleColor;

    @Override
    public void updateColors() {
        getAboutTextPaint().linkColor = profileV2Colored ? Color.WHITE : processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider));
        if (profileV2Layout) {
            valueTextView.setTextColor(profileV2Colored ? profileV2LabelColor : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
            showMoreTextView.setTextColor(profileV2Colored ? Color.WHITE : Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourcesProvider));
            final int surface = profileV2Colored ? profileV2CardColor : Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider);
            if (bottomShadow.getBackground() != null) {
                Drawable shadow = bottomShadow.getBackground().mutate();
                shadow.setColorFilter(new PorterDuffColorFilter(surface, PorterDuff.Mode.SRC_ATOP));
                bottomShadow.setBackground(shadow);
            }
            // V2 reserves space for More; unlike legacy no gradient is needed.
            showMoreTextBackgroundView.setBackground(null);
        }
        try {
            final int rippleColor = Theme.getColor(Theme.key_listSelector, resourcesProvider);
            if (rippleBackground != null && rippleColor != lastRippleColor) { // recoloring a RippleDrawable allocates a ColorStateList
                lastRippleColor = rippleColor;
                Theme.setSelectorDrawableColor(rippleBackground, rippleColor, true);
            }
            backgroundPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int x = (int) event.getX();
        int y = (int) event.getY();

        if (showMoreTextView.getVisibility() == View.VISIBLE && showMoreTextBackgroundView.getAlpha() > 0.01f &&
            x >= showMoreTextBackgroundView.getLeft() && x <= showMoreTextBackgroundView.getRight() &&
            y >= showMoreTextBackgroundView.getTop() && y <= showMoreTextBackgroundView.getBottom()
        ) {
//            event.offsetLocation(showMoreTextBackgroundView.getLeft(), showMoreTextBackgroundView.getTop());
            return false;
        }

        boolean result = false;
        if (textLayout != null || nextLinesLayouts != null) {
            if (event.getAction() == MotionEvent.ACTION_DOWN || pressedLink != null && event.getAction() == MotionEvent.ACTION_UP) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    resetPressedLink();
                    LinkSpanDrawable link = hitLink(x, y);
                    if (link != null) {
                        result = true;
                        pressedLinkLayout = textLayout;
                        links.addLink(pressedLink = link);
                        AndroidUtilities.runOnUIThread(longPressedRunnable, ViewConfiguration.getLongPressTimeout());
                    }
                } else if (pressedLink != null) {
                    try {
                        onLinkClick((ClickableSpan) pressedLink.getSpan(), textLayout, pressedLinkYOffset);
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                    resetPressedLink();
                    result = true;
                }
            } else if (event.getAction() == MotionEvent.ACTION_CANCEL) {
                resetPressedLink();
            }
        }
        return result || super.onTouchEvent(event);
    }

    private void setShowMoreMarginBottom(int marginBottom) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) showMoreTextBackgroundView.getLayoutParams();
        if (lp.bottomMargin != marginBottom) {
            lp.bottomMargin = marginBottom;
            showMoreTextBackgroundView.setLayoutParams(lp);
        }
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        return false;
    }

    private Paint backgroundPaint = new Paint();
    @Override
    public void draw(Canvas canvas) {
        super.draw(canvas);

        View parent = (View) getParent();
        float alpha = parent == null ? 1f : (float) Math.pow(parent.getAlpha(), 2f);

        drawText(canvas);

        float viewAlpha = shouldExpand ? showMoreTextBackgroundView.getAlpha() : 0f;
        if (viewAlpha > 0) {
            final int saved = canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (viewAlpha * 255), Canvas.ALL_SAVE_FLAG);
            showMoreBackgroundDrawable.setAlpha((int) (alpha * 255));
            canvas.translate(showMoreTextBackgroundView.getLeft(), showMoreTextBackgroundView.getTop());
            showMoreTextBackgroundView.draw(canvas);
            canvas.restoreToCount(saved);
        }
        viewAlpha = shouldExpand ? bottomShadow.getAlpha() : 0f;
        if (viewAlpha > 0) {
            final int saved = canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (viewAlpha * 255), Canvas.ALL_SAVE_FLAG);
            canvas.translate(bottomShadow.getLeft(), bottomShadow.getTop());
            bottomShadow.draw(canvas);
            canvas.restoreToCount(saved);
        }

        container.draw(canvas);
        if (profileV2Divider) {
            Paint paint = profileV2Colored ? profileV2DividerPaint : resourcesProvider != null ? resourcesProvider.getPaint(Theme.key_paint_divider) : Theme.dividerPaint;
            if (paint == null) paint = Theme.dividerPaint;
            ProfileV2CardDivider.draw(canvas, profileV2DividerFillPaint, paint,
                    dp(16), getWidth() - dp(16), getHeight(), AndroidUtilities.density);
        }
    }

    final float SPACE = dp(3f);
    private void drawText(Canvas canvas) {
        canvas.save();
        if (profileV2Layout) {
            final int bodyTop = getBodyTop();
            canvas.clipRect(getBodyInset() - dp(8), bodyTop, getWidth() - getBodyInset(),
                    Math.min(getHeight(), bodyTop + getProfileV2VisibleBodyHeight()));
            canvas.translate(textX = getBodyInset(), 0);
            if (links != null && links.draw(canvas)) {
                invalidate();
            }
            canvas.translate(0, textY = bodyTop);
            if (textLayout != null) {
                // Reveal lines vertically. Do not reshape/reorder BiDi text
                // or construct mismatched clickable fragments during expansion.
                getAboutTextPaint();
                textLayout.draw(canvas);
            }
            canvas.restore();
            return;
        }
        canvas.clipRect(getBodyInset() - dp(8), dp(8), getWidth() - getBodyInset(), getHeight());
        canvas.translate(textX = getBodyInset(), 0);
        if (links != null && links.draw(canvas)) {
            invalidate();
        }
        canvas.translate(0, textY = getBodyTop());

        try {
            getAboutTextPaint().linkColor = profileV2Colored ? Color.WHITE : processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider));
            if (firstThreeLinesLayout == null || !shouldExpand) {
                if (textLayout != null) {
                    textLayout.draw(canvas);
                }
            } else {
                firstThreeLinesLayout.draw(canvas);
                int lastLine = firstThreeLinesLayout.getLineCount() - 1;
                float top = firstThreeLinesLayout.getLineTop(lastLine) + firstThreeLinesLayout.getTopPadding();
                float x = firstThreeLinesLayout.getLineRight(lastLine) + (needSpace ? SPACE : 0),
                      y = firstThreeLinesLayout.getLineBottom(lastLine) - firstThreeLinesLayout.getLineTop(lastLine) - firstThreeLinesLayout.getBottomPadding();
                float t = easeInOutCubic(1f - (float) Math.pow(expandT, 0.25f));
                if (nextLinesLayouts != null) {
                    for (int line = 0; line < nextLinesLayouts.length; ++line) {
                        final StaticLayout layout = nextLinesLayouts[line];
                        if (layout != null) {
                            final int c = canvas.save();
                            if (nextLinesLayoutsPositions[line] != null) {
                                nextLinesLayoutsPositions[line].set((int) (textX + x * t), (int) (textY + top + y * (1f - t)));
                            }
                            if (lastInlineLine != -1 && lastInlineLine <= line) {
                                canvas.translate(0, top + y);
                                canvas.saveLayerAlpha(0, 0, layout.getWidth(), layout.getHeight(), (int) (255 * expandT), Canvas.ALL_SAVE_FLAG);
                            } else {
                                canvas.translate(x * t, top + y * (1f - t));
                            }
                            layout.draw(canvas);
                            canvas.restoreToCount(c);
                            x += layout.getLineRight(0) + SPACE;
                            y += layout.getLineBottom(0) + layout.getTopPadding() - 1;
                        }
                    }
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        canvas.restore();
    }

    protected void didPressUrl(String url, Browser.Progress progress) {

    }
    protected void didResizeStart() {

    }
    protected void didResizeEnd() {

    }
    protected void didExtend() {}

    private void resetPressedLink() {
        links.clear();
        pressedLink = null;
        AndroidUtilities.cancelRunOnUIThread(longPressedRunnable);
        invalidate();
    }

    public void setProfileV2Divider(boolean divider) {
        if (profileV2Divider != divider) {
            profileV2Divider = divider;
            invalidate();
        }
    }

    public void setProfileV2Layout(boolean colored, int labelColor, int cardColor) {
        if (profileV2Layout && profileV2Colored == colored && profileV2LabelColor == labelColor && profileV2CardColor == cardColor) {
            if (reconcileProfileV2Presentation()) {
                checkTextLayout(lastMaxWidth, true);
                requestLayout();
            }
            return;
        }
        final boolean layoutChanged = !profileV2Layout;
        profileV2Layout = true;
        profileV2Colored = colored;
        profileV2LabelColor = labelColor;
        profileV2CardColor = cardColor;
        if (!layoutChanged) {
            updateColors();
            if (reconcileProfileV2Presentation()) {
                checkTextLayout(lastMaxWidth, true);
                requestLayout();
            }
            invalidate();
            return;
        }
        profileV2DividerPaint.setColor(Color.argb(38, 255, 255, 255));
        profileV2DividerPaint.setStrokeWidth(dp(.66f));
        if (profileV2TextPaint == null) {
            profileV2TextPaint = new TextPaint();
        }
        profileV2TextPaint.set(Theme.profile_aboutTextPaint);
        profileV2TextPaint.setTextSize(dp(17));
        showMoreTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        valueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        valueTextView.setSingleLine(false);
        valueTextView.setMaxLines(2);
        valueTextView.setEllipsize(TextUtils.TruncateAt.END);
        showMoreTextView.setEllipsize(TextUtils.TruncateAt.END);
        // The More label occupies its own measured space (inline where it
        // actually fits); the legacy left-fade would cover RTL or link text.
        showMoreTextBackgroundView.setBackground(null);
        showMoreTextBackgroundView.setPadding(0, 0, 0, 0);
        bottomShadow.setAlpha(0f);
        FrameLayout.LayoutParams moreParams =
                (FrameLayout.LayoutParams) showMoreTextBackgroundView.getLayoutParams();
        moreParams.gravity = Gravity.TOP | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
        moreParams.leftMargin = moreParams.rightMargin = dp(16);
        moreParams.bottomMargin = 0;
        showMoreTextBackgroundView.setLayoutParams(moreParams);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) valueTextView.getLayoutParams();
        params.gravity = Gravity.TOP | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        params.topMargin = dp(11);
        params.width = LayoutHelper.MATCH_PARENT;
        params.leftMargin = dp(16);
        params.rightMargin = dp(16);
        params.bottomMargin = 0;
        valueTextView.setLayoutParams(params);
        updateColors();
        checkTextLayout(lastMaxWidth, true);
        requestLayout();
    }

    private TextPaint getAboutTextPaint() {
        if (profileV2TextPaint == null) return Theme.profile_aboutTextPaint;
        profileV2TextPaint.setColor(profileV2Colored ? Color.WHITE : Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        profileV2TextPaint.linkColor = profileV2Colored ? Color.WHITE : processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider));
        return profileV2TextPaint;
    }

    private int getBodyInset() {
        return dp(profileV2Layout ? 16 : 18);
    }

    private int getBodyTop() {
        if (profileV2Layout && valueTextView.getVisibility() == VISIBLE) {
            return dp(11) + Math.max(dp(18), profileV2LabelHeight) + dp(3);
        }
        return dp(8);
    }

    public void setText(String text, boolean parseLinks) {
        setTextAndValue(text, null, parseLinks);
    }

    public void setTextAndValue(String text, String value, boolean parseLinks) {
        if (text == null) text = "";
        if (TextUtils.equals(text, oldText) && parseLinks == oldParseLinks) {
            final int previousVisibility = valueTextView.getVisibility();
            valueTextView.setText(value);
            valueTextView.setVisibility(TextUtils.isEmpty(value) ? GONE : VISIBLE);
            if (previousVisibility != valueTextView.getVisibility()) {
                checkTextLayout(lastMaxWidth, true);
                updateHeight();
            }
            requestLayout();
            return;
        }
        if (profileV2Layout && oldText != null && !TextUtils.equals(text, oldText)) {
            if (collapseAnimator != null) {
                collapseAnimator.cancel();
                collapseAnimator = null;
            }
            expanded = false;
            profileV2ExpansionRequested = false;
            profileV2ExpansionIdentity = null;
            profileV2ExpansionAdapter = null;
            profileV2ExpansionCompleted = null;
            expandT = 0f;
            rawCollapseT = 0f;
            showMoreTextBackgroundView.setAlpha(1f);
            bottomShadow.setAlpha(0f);
            resetPressedLink();
            if (currentProgress != null) {
                currentProgress.cancel();
                currentProgress = null;
            }
        }
        try {
            oldText = AndroidUtilities.getSafeString(text);
        } catch (Throwable e) {
            oldText = text;
        }
        oldParseLinks = parseLinks;
        stringBuilder = new SpannableStringBuilder(oldText);
        accessibilityText = null;
        MessageObject.addLinks(false, stringBuilder, false, false, !parseLinks);
        Emoji.replaceEmoji(stringBuilder, getAboutTextPaint().getFontMetricsInt(), false);
        if (lastMaxWidth <= 0) {
            lastMaxWidth = AndroidUtilities.displaySize.x - getBodyInset() * 2;
        }
        checkTextLayout(lastMaxWidth, true);
        int wasValueVisibility = valueTextView.getVisibility();
        if (TextUtils.isEmpty(value)) {
            if (profileV2Layout) valueTextView.setText(null);
            valueTextView.setVisibility(GONE);
        } else {
            valueTextView.setText(value);
            valueTextView.setVisibility(VISIBLE);
        }
        if (wasValueVisibility != valueTextView.getVisibility()) {
            checkTextLayout(lastMaxWidth, true);
        }
        updateHeight();
        requestLayout();
    }

    Runnable longPressedRunnable = new Runnable() {
        @Override
        public void run() {
            if (pressedLink != null) {
                String url;
                if (pressedLink.getSpan() instanceof URLSpanNoUnderline) {
                    url = ((URLSpanNoUnderline) pressedLink.getSpan()).getURL();
                } else if (pressedLink.getSpan() instanceof URLSpan) {
                    url = ((URLSpan) pressedLink.getSpan()).getURL();
                } else {
                    url = pressedLink.getSpan().toString();
                }

                try {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                } catch (Exception ignore) {}

                final Layout layout = pressedLinkLayout;
                final float yOffset = pressedLinkYOffset;

                if (getContext() != null) {
                    ClickableSpan pressedLinkFinal = (ClickableSpan) pressedLink.getSpan();
                    BottomSheet.Builder builder = new BottomSheet.Builder(getContext());
                    builder.setTitle(url);
                    builder.setItems(new CharSequence[]{LocaleController.getString(R.string.Open), LocaleController.getString(R.string.Copy)}, (dialog, which) -> {
                        if (which == 0) {
                            onLinkClick(pressedLinkFinal, layout, yOffset);
                        } else if (which == 1) {
                            AndroidUtilities.addToClipboard(url);
                            if (AndroidUtilities.shouldShowClipboardToast()) {
                                if (url.startsWith("@")) {
                                    BulletinFactory.of(parentFragment).createSimpleBulletin(R.raw.copy, LocaleController.getString(R.string.UsernameCopied)).show();
                                } else if (url.startsWith("#") || url.startsWith("$")) {
                                    BulletinFactory.of(parentFragment).createSimpleBulletin(R.raw.copy, LocaleController.getString(R.string.HashtagCopied)).show();
                                } else {
                                    BulletinFactory.of(parentFragment).createSimpleBulletin(R.raw.copy, LocaleController.getString(R.string.LinkCopied)).show();
                                }
                            }
                        }
                    });
                    builder.setOnPreDismissListener(di -> resetPressedLink());
                    builder.show();
                }

                pressedLink = null;
            }
        }
    };

    private LinkSpanDrawable hitLink(int x, int y) {
        if (profileV2Layout) {
            if (textLayout == null || x < getBodyInset() || x > getWidth() - getBodyInset()
                    || y < getBodyTop() || y >= getBodyTop() + getProfileV2VisibleBodyHeight()) {
                return null;
            }
            if (showMoreTextView.getVisibility() == VISIBLE
                    && x >= showMoreTextBackgroundView.getLeft() && x <= showMoreTextBackgroundView.getRight()
                    && y >= showMoreTextBackgroundView.getTop() && y <= showMoreTextBackgroundView.getBottom()) {
                return null;
            }
            return checkTouchTextLayout(textLayout, getBodyInset(), getBodyTop(), x, y);
        }
        if (x >= showMoreTextView.getLeft() && x <= showMoreTextView.getRight() &&
            y >= showMoreTextView.getTop() &&  y <= showMoreTextView.getBottom()) {
            return null;
        }
        if (getMeasuredWidth() > 0 && x > getMeasuredWidth() - getBodyInset()) {
            return null;
        }
        LinkSpanDrawable link;
        if (firstThreeLinesLayout != null && expandT < 1 && shouldExpand) {
            if ((link = checkTouchTextLayout(firstThreeLinesLayout, textX, textY, x, y)) != null) {
                return link;
            }
            if (nextLinesLayouts != null) {
                for (int i = 0; i < nextLinesLayouts.length; ++i) {
                    if ((link = checkTouchTextLayout(nextLinesLayouts[i], nextLinesLayoutsPositions[i].x, nextLinesLayoutsPositions[i].y, x, y)) != null) {
                        return link;
                    }
                }
            }
        }
        if ((link = checkTouchTextLayout(textLayout, textX, textY, x, y)) != null) {
            return link;
        }
        return null;
    }

    private LinkSpanDrawable checkTouchTextLayout(StaticLayout textLayout, int textX, int textY, int ex, int ey) {
        try {
            int x = (int) (ex - textX);
            int y = (int) (ey - textY);
            final int line = textLayout.getLineForVertical(y);
            final int off = textLayout.getOffsetForHorizontal(line, x);

            final float left = textLayout.getLineLeft(line);
            if (left <= x && left + textLayout.getLineWidth(line) >= x && y >= 0 && y <= textLayout.getHeight()) {
                Spannable buffer = (Spannable) textLayout.getText();
                ClickableSpan[] link = buffer.getSpans(off, off, ClickableSpan.class);
                if (link.length != 0 && !AndroidUtilities.isAccessibilityScreenReaderEnabled()) {
                    LinkSpanDrawable linkDrawable = new LinkSpanDrawable(link[0], resourcesProvider, ex, ey);
                    linkDrawable.setColor(processColor(Theme.getColor(Theme.key_chat_linkSelectBackground, resourcesProvider)));
                    int start = buffer.getSpanStart(link[0]);
                    int end = buffer.getSpanEnd(link[0]);
                    LinkPath path = linkDrawable.obtainNewPath();
                    path.setCurrentLayout(textLayout, start, pressedLinkYOffset = textY);
                    textLayout.getSelectionPath(start, end, path);
                    return linkDrawable;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return null;
    }

    private void onLinkClick(ClickableSpan pressedLink, Layout layout, float yOffset) {
        if (currentProgress != null) {
            currentProgress.cancel();
            currentProgress = null;
        }
        currentProgress = layout != null && pressedLink != null ? new Browser.Progress() {
            LoadingDrawable thisLoading;

            @Override
            public void init() {
                if (currentLoading != null) {
                    links.removeLoading(currentLoading, true);
                }
                currentLoading = thisLoading = LinkSpanDrawable.LinkCollector.makeLoading(layout, pressedLink, yOffset);
                final int color = processColor(Theme.getColor(Theme.key_chat_linkSelectBackground, resourcesProvider));
                thisLoading.setColors(
                    Theme.multAlpha(color, .8f),
                    Theme.multAlpha(color, 1.3f),
                    Theme.multAlpha(color, 1f),
                    Theme.multAlpha(color, 4f)
                );
                thisLoading.strokePaint.setStrokeWidth(AndroidUtilities.dpf2(1.25f));
                links.addLoading(thisLoading);
            }

            @Override
            public void end(boolean replacing) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (thisLoading != null) {
                        links.removeLoading(thisLoading, true);
                    }
                }, replacing ? 0 : 350);
            }
        } : null;
        if (pressedLink instanceof URLSpanNoUnderline) {
            String url = ((URLSpanNoUnderline) pressedLink).getURL();
            if (url.startsWith("@") || url.startsWith("#") || url.startsWith("$") || url.startsWith("/")) {
                didPressUrl(url, currentProgress);
            }
        } else {
            if (pressedLink instanceof URLSpan) {
                String url = ((URLSpan) pressedLink).getURL();
                if (AndroidUtilities.shouldShowUrlInAlert(url)) {
                    AlertsCreator.showOpenUrlAlert(parentFragment, url, true, true, true, currentProgress, null);
                } else {
                    Browser.openUrl(getContext(), Uri.parse(url), true, true, currentProgress);
                }
            } else {
                pressedLink.onClick(this);
            }
        }
    }

    private static final int COLLAPSED_HEIGHT = dp(8 + 20 * 3 + 8);
    private static final int MAX_OPEN_HEIGHT = COLLAPSED_HEIGHT;// + AndroidUtilities.dp(20);

    public class SpringInterpolator {
        public float tension;
        public float friction;
        public SpringInterpolator(float tension, float friction) {
            this.tension = tension;
            this.friction = friction;
        }

        private final float mass = 1f;
        private float position = 0, velocity = 0;
        public float getValue(float deltaTime) {
            deltaTime = Math.min(deltaTime, 250);
            final float MAX_DELTA_TIME = 18;
            while (deltaTime > 0) {
                final float step = Math.min(deltaTime, MAX_DELTA_TIME);
                step(step);
                deltaTime -= step;
            }
            return position;
        }

        private void step(float delta) {
            final float acceleration = (
                -tension * 0.000001f * (position - 1f) + // spring force
                -friction * 0.001f * velocity // damping force
            ) / mass; // pt/ms^2

            velocity = velocity + acceleration * delta; // pt/ms
            position = position + velocity * delta;
        }
    }

    private float expandT = 0f;
    private float rawCollapseT = 0f;
    private ValueAnimator collapseAnimator;
    private boolean expanded = false;
    private boolean profileV2ExpansionRequested;
    private java.lang.ref.WeakReference<String> profileV2ExpansionIdentity;
    private java.lang.ref.WeakReference<Object> profileV2ExpansionAdapter;
    private int profileV2ExpansionAccount;
    private long profileV2ExpansionOwner, profileV2ExpansionDialog;
    private boolean profileV2ExpansionMyProfile;
    private Runnable profileV2ExpansionCompleted;

    /** Page-owned request, including synthetic premeasure and width-only reflow. */
    public void setProfileV2Expansion(String identity, Object adapter, int account,
                                      long owner, long dialog, boolean ownProfile,
                                      boolean requested, Runnable onCompleted) {
        if (!profileV2Layout) return;
        final boolean sameIdentity = profileV2ExpansionIdentity != null && profileV2ExpansionAdapter != null
                && identity != null && profileV2ExpansionIdentity.get() == identity
                && profileV2ExpansionAdapter.get() == adapter && profileV2ExpansionAccount == account
                && profileV2ExpansionOwner == owner && profileV2ExpansionDialog == dialog
                && profileV2ExpansionMyProfile == ownProfile;
        if (!sameIdentity) {
            profileV2ExpansionCompleted = null;
            if (collapseAnimator != null) {
                collapseAnimator.cancel();
                collapseAnimator = null;
            }
            profileV2ExpansionIdentity = identity == null ? null : new java.lang.ref.WeakReference<>(identity);
            profileV2ExpansionAdapter = adapter == null ? null : new java.lang.ref.WeakReference<>(adapter);
            profileV2ExpansionAccount = account;
            profileV2ExpansionOwner = owner;
            profileV2ExpansionDialog = dialog;
            profileV2ExpansionMyProfile = ownProfile;
        }
        profileV2ExpansionCompleted = onCompleted;
        // A same-content rebind during the reveal must not snap it shut.
        if (sameIdentity && collapseAnimator != null && !requested) return;
        if (collapseAnimator != null) {
            collapseAnimator.cancel();
            collapseAnimator = null;
        }
        profileV2ExpansionRequested = requested;
        final float target = requested && shouldExpand ? 1f : 0f;
        if (expandT != target) {
            applyProfileV2Progress(target);
        }
        expanded = target == 1f;
    }

    private void finishProfileV2Expansion(float target) {
        expanded = target == 1f;
        final boolean newlyExpanded = expanded && !profileV2ExpansionRequested;
        profileV2ExpansionRequested = expanded;
        if (newlyExpanded && profileV2ExpansionCompleted != null) {
            profileV2ExpansionCompleted.run();
        }
    }

    public void updateCollapse(boolean value, boolean animated) {
        if (collapseAnimator != null) {
            collapseAnimator.cancel();
            collapseAnimator = null;
        }

        if (profileV2Layout) {
            updateProfileV2Collapse(value, animated);
            return;
        }

        float fromValue = expandT,
              toValue   = value ? 1f : 0f;
        if (animated) {
            if (toValue > 0) {
                didExtend();
            }

            float fullHeight = textHeight();
            float collapsedHeight = fromHeight();
            float fromHeight = AndroidUtilities.lerp(collapsedHeight, fullHeight, fromValue);
            float toHeight = AndroidUtilities.lerp(collapsedHeight, fullHeight, toValue);
            float dHeight = Math.abs(toHeight - fromHeight);
//            float speedMultiplier = Math.min(Math.max(dHeight / AndroidUtilities.dp(76), 0.5f), 2f);

            collapseAnimator = ValueAnimator.ofFloat(0, 1);
            final float duration = Math.abs(fromValue - toValue) * 1250 * 2f;
            final SpringInterpolator spring = new SpringInterpolator(380f, 20.17f);
            final AtomicReference<Float> lastValue = new AtomicReference<>(fromValue);
            collapseAnimator.addUpdateListener(a -> {
                float now = (float) a.getAnimatedValue();
                float deltaTime = (now - lastValue.getAndSet(now)) * 1000 * 8f;

                rawCollapseT = AndroidUtilities.lerp(fromValue, toValue, (float) a.getAnimatedValue());
                expandT = AndroidUtilities.lerp(fromValue, toValue, spring.getValue(deltaTime));
                if (expandT > 0.8f && container.getBackground() == null) {
                    container.setBackground(rippleBackground);
                }
                showMoreTextBackgroundView.setAlpha(1f - expandT);
                bottomShadow.setAlpha((float) Math.pow(1f - expandT, 2f));

                updateHeight();
                container.invalidate();
            });
            collapseAnimator.addListener(new AnimatorListenerAdapter() {
                private boolean cancelled;

                @Override
                public void onAnimationCancel(Animator animation) {
                    cancelled = true;
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    didResizeEnd();
                    if (container.getBackground() == null) {
                        container.setBackground(rippleBackground);
                    }
                    if (!cancelled) expanded = value;
                }

                @Override
                public void onAnimationStart(Animator animation) {
                    didResizeStart();
                }
            });
            collapseAnimator.setDuration((long) duration);
            collapseAnimator.start();
        } else {
            expandT = toValue;
            forceLayout();
        }
    }

    private void updateProfileV2Collapse(boolean value, boolean animated) {
        final float target = value && shouldExpand ? 1f : 0f;
        if (!animated || Math.abs(expandT - target) < .001f) {
            applyProfileV2Progress(target);
            finishProfileV2Expansion(target);
            return;
        }
        if (target > expandT) didExtend();
        final ValueAnimator animator = ValueAnimator.ofFloat(expandT, target);
        collapseAnimator = animator;
        animator.setDuration(ProfileBioCellLayout.animationDuration(expandT, target));
        animator.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
        animator.addUpdateListener(a -> applyProfileV2Progress((float) a.getAnimatedValue()));
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationStart(Animator animation) {
                didResizeStart();
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!cancelled) {
                    applyProfileV2Progress(target);
                    finishProfileV2Expansion(target);
                }
                if (collapseAnimator == animator) collapseAnimator = null;
                didResizeEnd();
            }
        });
        animator.start();
    }

    private void applyProfileV2Progress(float progress) {
        rawCollapseT = expandT = Math.max(0f, Math.min(1f, progress));
        final boolean collapsed = shouldExpand && expandT == 0f;
        showMoreTextView.setVisibility(collapsed ? VISIBLE : GONE);
        showMoreTextBackgroundView.setAlpha(collapsed ? 1f : 0f);
        bottomShadow.setAlpha(0f);
        if (!collapsed && container.getBackground() == null) container.setBackground(rippleBackground);
        if (collapsed && container.getBackground() != null) container.setBackground(null);
        updateHeight();
        invalidate();
    }

    private int getProfileV2VisibleBodyHeight() {
        if (textLayout == null) return 0;
        if (!shouldExpand) return textLayout.getHeight();
        return ProfileBioCellLayout.interpolateHeight(
                profileV2PreviewBodyHeight, textLayout.getHeight(), expandT);
    }

    /** A locale change can keep the top ProfileActivity and its rows alive. */
    private boolean reconcileProfileV2Presentation() {
        final boolean rtl = LocaleController.isRTL;
        boolean changed = !profileV2DirectionInitialized || profileV2Rtl != rtl;
        if (changed) {
            profileV2DirectionInitialized = true;
            profileV2Rtl = rtl;
            final int leading = rtl ? Gravity.RIGHT : Gravity.LEFT;
            final int trailing = rtl ? Gravity.LEFT : Gravity.RIGHT;
            valueTextView.setGravity(leading);
            ((FrameLayout.LayoutParams) valueTextView.getLayoutParams()).gravity = Gravity.TOP | leading;
            ((FrameLayout.LayoutParams) showMoreTextBackgroundView.getLayoutParams()).gravity =
                    Gravity.TOP | trailing;
        }
        final String more = LocaleController.getString(R.string.DescriptionMore);
        if (!TextUtils.equals(showMoreTextView.getText(), more)) {
            showMoreTextView.setText(more);
            changed = true;
        }
        return changed;
    }

    private void checkProfileV2TextLayout(int maxWidth, boolean force) {
        final boolean presentationChanged = reconcileProfileV2Presentation();
        maxWidth = Math.max(1, maxWidth);
        final int previousLabelHeight = profileV2LabelHeight;
        if (valueTextView.getVisibility() == VISIBLE) {
            valueTextView.measure(MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            profileV2LabelHeight = valueTextView.getMeasuredHeight();
        } else {
            profileV2LabelHeight = 0;
        }
        if (stringBuilder == null) return;
        if (force || presentationChanged || maxWidth != lastMaxWidth || previousLabelHeight != profileV2LabelHeight) {
            textLayout = makeTextLayout(stringBuilder, maxWidth);
            firstThreeLinesLayout = null;
            nextLinesLayouts = null;
            nextLinesLayoutsPositions = null;
            shouldExpand = ProfileBioCellLayout.usePreview(textLayout.getLineCount(), moreButtonDisabled);
            if (shouldExpand) {
                profileV2PreviewBodyHeight = textLayout.getLineBottom(2);
                showMoreTextView.setVisibility(VISIBLE);
                showMoreTextBackgroundView.measure(MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.AT_MOST), MOST_SPEC);
                final int moreWidth = showMoreTextBackgroundView.getMeasuredWidth();
                final int moreHeight = showMoreTextBackgroundView.getMeasuredHeight();
                final int gap = dp(4);
                final boolean inline = ProfileBioCellLayout.fitsInline(textLayout.getLineLeft(2),
                        textLayout.getLineRight(2), maxWidth, moreWidth, gap, LocaleController.isRTL)
                        && moreHeight <= textLayout.getLineBottom(2) - textLayout.getLineTop(2);
                // If the last preview line is full, reserve a small trailing
                // footer instead of obscuring text with a gradient or overlapped label.
                FrameLayout.LayoutParams moreParams =
                        (FrameLayout.LayoutParams) showMoreTextBackgroundView.getLayoutParams();
                moreParams.topMargin = getBodyTop() + profileV2PreviewBodyHeight
                        + (inline ? -moreHeight : gap);
                showMoreTextBackgroundView.setLayoutParams(moreParams);
                profileV2CollapsedHeight = ProfileBioCellLayout.collapsedHeight(getBodyTop(),
                        profileV2PreviewBodyHeight, moreHeight, gap, dp(10), inline, textHeight());
                shouldExpand = profileV2CollapsedHeight < textHeight();
            }
            if (!shouldExpand) {
                if (collapseAnimator != null) {
                    collapseAnimator.cancel();
                    collapseAnimator = null;
                }
                expanded = false;
                rawCollapseT = expandT = 0f;
                profileV2CollapsedHeight = textHeight();
            } else if (profileV2ExpansionRequested && collapseAnimator == null) {
                // The same expanded page may temporarily fit in four lines
                // on a wide screen, then need its full body again on rotation.
                expanded = true;
                rawCollapseT = expandT = 1f;
            }
            lastMaxWidth = maxWidth;
            container.setMinimumHeight(textHeight());
        }
        final boolean collapsed = shouldExpand && expandT == 0f;
        showMoreTextView.setVisibility(collapsed ? VISIBLE : GONE);
        showMoreTextBackgroundView.setAlpha(collapsed ? 1f : 0f);
        bottomShadow.setAlpha(0f);
        if (collapsed && container.getBackground() != null) container.setBackground(null);
        if (!collapsed && container.getBackground() == null) container.setBackground(rippleBackground);
    }

    private int fromHeight() {
        if (profileV2Layout) {
            return shouldExpand ? profileV2CollapsedHeight : textHeight();
        }
        int labelSpace = valueTextView.getVisibility() == View.VISIBLE ? dp(20) : 0;
        return Math.min(COLLAPSED_HEIGHT + labelSpace, textHeight());
    }
    private int updateHeight() {
        int textHeight = textHeight();
        float fromHeight = fromHeight();
        int height = shouldExpand ? (profileV2Layout
                ? ProfileBioCellLayout.interpolateHeight((int) fromHeight, textHeight, expandT)
                : (int) AndroidUtilities.lerp(fromHeight, textHeight, expandT)) : textHeight;
        setHeight(height);
        return height;
    }
    private void setHeight(int height) {
        RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) getLayoutParams();
        int wasHeight;
        boolean newHeight;
        if (lp == null) {
            newHeight = true;
            wasHeight = (getMinimumHeight() == 0 ? getHeight() : getMinimumHeight());
            lp = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height);
        } else {
            wasHeight = lp.height;
            newHeight = wasHeight != height;
            lp.height = height;
        }
        if (newHeight) {
            setLayoutParams(lp);
        }
    }

    private static final int MOST_SPEC = View.MeasureSpec.makeMeasureSpec(999999, View.MeasureSpec.AT_MOST);
    private int lastMaxWidth = 0;
    @SuppressLint("DrawAllocation")
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        checkTextLayout(MeasureSpec.getSize(widthMeasureSpec) - getBodyInset() * 2, false);
        int height = updateHeight();
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        );
    }

    private StaticLayout makeTextLayout(CharSequence string, int width) {
        if (Build.VERSION.SDK_INT >= 24) {
            return StaticLayout.Builder.obtain(string, 0, string.length(), getAboutTextPaint(), Math.max(1, width))
                    .setBreakStrategy(StaticLayout.BREAK_STRATEGY_SIMPLE)
                    .setHyphenationFrequency(StaticLayout.HYPHENATION_FREQUENCY_NONE)
                    .setLineSpacing(profileV2Layout ? dp(1) : 0f, 1f)
                    .setAlignment(LocaleController.isRTL ? StaticLayoutEx.ALIGN_RIGHT() : StaticLayoutEx.ALIGN_LEFT())
                    .build();
        } else {
            return new StaticLayout(string, getAboutTextPaint(), Math.max(1, width), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false);
        }
    }

    private void checkTextLayout(int maxWidth, boolean force) {
        if (profileV2Layout) {
            checkProfileV2TextLayout(maxWidth, force);
            return;
        }
        if (moreButtonDisabled) {
            shouldExpand = false;
        }
        if (stringBuilder != null && (maxWidth != lastMaxWidth || force)) {
            textLayout = makeTextLayout(stringBuilder, maxWidth);
            shouldExpand = !moreButtonDisabled && textLayout.getLineCount() >= 4;

            if (textLayout.getLineCount() >= 3 && shouldExpand) {
                int end = Math.max(textLayout.getLineStart(2), textLayout.getLineEnd(2));
                if (end > 0 && stringBuilder.charAt(end - 1) == '\n') {
                    end -= 1;
                }
                needSpace = end > 0 && stringBuilder.charAt(end - 1) != ' ' && stringBuilder.charAt(end - 1) != '\n';
                firstThreeLinesLayout = makeTextLayout(stringBuilder.subSequence(0, end), maxWidth);
                nextLinesLayouts = new StaticLayout[textLayout.getLineCount() - 3];
                nextLinesLayoutsPositions = new Point[textLayout.getLineCount() - 3];
                int lastLine = firstThreeLinesLayout.getLineCount() - 1;
                float x = firstThreeLinesLayout.getLineRight(lastLine) + (needSpace ? SPACE : 0);
                lastInlineLine = -1;
                if (showMoreTextBackgroundView.getMeasuredWidth() <= 0) {
                    showMoreTextBackgroundView.measure(MOST_SPEC, MOST_SPEC);
                }
                for (int line = 3; line < textLayout.getLineCount(); ++line) {
                    int s = textLayout.getLineStart(line),
                        e = textLayout.getLineEnd(line);
                    final StaticLayout layout = makeTextLayout(stringBuilder.subSequence(Math.min(s, e), Math.max(s, e)), maxWidth);
                    nextLinesLayouts[line - 3] = layout;
                    nextLinesLayoutsPositions[line - 3] = new Point();
                    if (lastInlineLine == -1 && x > maxWidth - showMoreTextBackgroundView.getMeasuredWidth() + showMoreTextBackgroundView.getPaddingLeft()) {
                        lastInlineLine = line - 3;
                    }
                    x += layout.getLineRight(0) + SPACE;
                }
                if (x < maxWidth - showMoreTextBackgroundView.getMeasuredWidth() + showMoreTextBackgroundView.getPaddingLeft()) {
                    shouldExpand = false;
                }
            }

            if (!shouldExpand) {
                firstThreeLinesLayout = null;
                nextLinesLayouts = null;
            }
            lastMaxWidth = maxWidth;

            container.setMinimumHeight(textHeight());

            if (shouldExpand && firstThreeLinesLayout != null) {
                setShowMoreMarginBottom(
                    fromHeight()
                    - getBodyTop()
                    -firstThreeLinesLayout.getLineBottom(firstThreeLinesLayout.getLineCount() - 1)
                    -showMoreTextBackgroundView.getPaddingBottom()
                    -showMoreTextView.getPaddingBottom()
                    -(showMoreTextView.getLayout() == null ? 0 : showMoreTextView.getLayout().getHeight() - showMoreTextView.getLayout().getLineBottom(showMoreTextView.getLineCount() - 1))
                );
            }
        }
        showMoreTextView.setVisibility(shouldExpand && (!profileV2Layout || expandT < 1f) ? View.VISIBLE : View.GONE);
        if (!shouldExpand && container.getBackground() == null) {
            container.setBackground(rippleBackground);
        }
        if (shouldExpand && expandT < 1 && container.getBackground() != null) {
            container.setBackground(null);
        }
    }

    private int textHeight() {
        final int bodyHeight = textLayout != null ? textLayout.getHeight() : dp(20);
        if (profileV2Layout) {
            final int height = getBodyTop() + bodyHeight + dp(10);
            return valueTextView.getVisibility() == VISIBLE ? Math.max(dp(64), height) : height;
        }
        return bodyHeight + dp(16) + (valueTextView.getVisibility() == VISIBLE ? dp(23) : 0);
    }
    private boolean shouldExpand = false;
//    private boolean shouldCollapse() {
//        return textLayout != null && textLayout.getLineCount() > 4/* && valueTextView.getVisibility() != View.VISIBLE*/;
//    }

    public boolean onClick() {
        if (shouldExpand && expandT <= 0) {
            updateCollapse(true, true);
            return true;
        }
        return false;
    }
    private float easeInOutCubic(float x) {
        return x < 0.5 ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (textLayout != null) {
            final CharSequence text = buildAccessibilityText();
            final CharSequence valueText = valueTextView.getText();
            info.setClassName("android.widget.TextView");
            if (TextUtils.isEmpty(valueText)) {
                info.setText(text);
            } else {
                info.setText(TextUtils.concat(valueText, ": ", text));
            }
        }
    }

    private CharSequence buildAccessibilityText() {
        if (accessibilityText != null) return accessibilityText;
        if (stringBuilder == null) return null;
        ClickableSpan[] spans = stringBuilder.getSpans(0, stringBuilder.length(), ClickableSpan.class);
        if (spans == null || spans.length == 0) {
            return accessibilityText = stringBuilder;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder(stringBuilder);
        for (ClickableSpan span : spans) {
            int start = sb.getSpanStart(span);
            int end = sb.getSpanEnd(span);
            if (start < 0 || end <= start) continue;
            sb.removeSpan(span);
            final ClickableSpan original = span;
            sb.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    onLinkClick(original, textLayout, 0);
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return accessibilityText = sb;
    }

    public void setMoreButtonDisabled(boolean moreButtonDisabled) {
        if (this.moreButtonDisabled == moreButtonDisabled) return;
        this.moreButtonDisabled = moreButtonDisabled;
        if (lastMaxWidth > 0) {
            checkTextLayout(lastMaxWidth, true);
            updateHeight();
        }
        requestLayout();
        invalidate();
    }
}
