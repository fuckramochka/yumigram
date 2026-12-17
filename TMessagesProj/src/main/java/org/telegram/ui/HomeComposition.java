package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.animation.ValueAnimator;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.glass.GlassTabView;

/** Only owns the chrome. The existing pager remains the owner of all four pages. */
final class HomeComposition {
    static final int MD3_LINE_BOTTOM_GAP = 2;
    static final int MD3_LINE_THICKNESS = 3;

    final InterfaceStyle style;
    final int inset;
    int maxWidth;
    boolean tabletRail;
    private final Theme.ResourcesProvider colors;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private View[][] pageViews;
    float page;

    static HomeComposition create(Theme.ResourcesProvider colors) {
        InterfaceStyle style = UiStyleManager.getCurrent();
        if (style == InterfaceStyle.STANDARD_TELEGRAM) return null;
        return new HomeComposition(style, colors, AndroidUtilities.isTablet());
    }

    private HomeComposition(InterfaceStyle style, Theme.ResourcesProvider colors, boolean tabletRail) {
        this.style = style;
        this.colors = colors;
        this.tabletRail = tabletRail;
        inset = style == InterfaceStyle.MD3_PIXEL ? 6 : 10;
        updateFormFactor(tabletRail);
    }

    void updateFormFactor(boolean tabletRail) {
        this.tabletRail = tabletRail;
        maxWidth = tabletRail ? dp(88) : style == InterfaceStyle.MD3_PIXEL ? 0
                : dp(style == InterfaceStyle.YUMI ? 380 : 268);
    }

    void configure(GlassTabView tab) {
        if (style == InterfaceStyle.MD3_PIXEL) {
            tab.setTextSizeDp(12);
        } else {
            tab.centerNavigationIcon();
            tab.setSkipDrawSelector(true);
        }
    }

    void setPageViews(View[][] pageViews) {
        this.pageViews = pageViews;
    }

    private float pageCenter(MainTabsLayout bar, int pageIndex) {
        if (pageViews == null || pageViews.length == 0) return Float.NaN;
        int index = Math.max(0, Math.min(pageViews.length - 1, pageIndex));
        for (View view : pageViews[index]) {
            if (view != null && bar.isViewVisible(view) && view.getWidth() > 0 && view.getHeight() > 0) {
                return tabletRail ? view.getY() + view.getHeight() / 2f : view.getX() + view.getWidth() / 2f;
            }
        }
        return Float.NaN;
    }

    private float pageCenter(MainTabsLayout bar, float pagePosition) {
        if (pageViews == null || pageViews.length == 0) return Float.NaN;
        float position = Math.max(0, Math.min(pageViews.length - 1, pagePosition));
        int before = -1, after = -1;
        float beforeCenter = Float.NaN, afterCenter = Float.NaN;
        for (int i = 0; i < pageViews.length; i++) {
            float center = pageCenter(bar, i);
            if (Float.isNaN(center)) continue;
            if (i <= position) { before = i; beforeCenter = center; }
            if (i >= position) { after = i; afterCenter = center; break; }
        }
        if (before < 0) return afterCenter;
        if (after < 0) return beforeCenter;
        if (before == after) return beforeCenter;
        float fraction = (position - before) / (after - before);
        return beforeCenter + (afterCenter - beforeCenter) * fraction;
    }

    private View nearestPageView(MainTabsLayout bar, float pagePosition) {
        if (pageViews == null) return null;
        View nearest = null;
        float distance = Float.MAX_VALUE;
        for (int i = 0; i < pageViews.length; i++) {
            for (View view : pageViews[i]) {
                if (view == null || !bar.isViewVisible(view) || view.getWidth() <= 0 || view.getHeight() <= 0) continue;
                float candidateDistance = Math.abs(i - pagePosition);
                if (candidateDistance < distance) {
                    distance = candidateDistance;
                    nearest = view;
                }
            }
        }
        return nearest;
    }

    void drawIndicator(Canvas canvas, MainTabsLayout bar) {
        if (tabletRail) {
            drawRailIndicator(canvas, bar);
            return;
        }
        float index = Math.max(0f, Math.min(3f, page));
        float cx = pageCenter(bar, index);
        if (Float.isNaN(cx)) return;
        int accent = Theme.getColor(Theme.key_glass_tabSelected, colors);
        if (style == InterfaceStyle.MD3_PIXEL) {
            // Pixel keeps the stock labeled tabs, but uses a crisp active rail
            // instead of the soft Telegram glass selector.
            float y = bar.getHeight() - bar.getPaddingBottom() - dp(MD3_LINE_BOTTOM_GAP);
            paint.setColor(accent);
            canvas.drawRoundRect(cx - dp(12), y - dp(MD3_LINE_THICKNESS), cx + dp(12), y,
                    dp(1), dp(1), paint);
        } else if (style == InterfaceStyle.YUMI) {
            float y = bar.getHeight() - bar.getPaddingBottom() - dp(5);
            paint.setColor(accent);
            canvas.drawRoundRect(cx - dp(10), y, cx + dp(10), y + dp(3), dp(2), dp(2), paint);
        } else {
            float cy = bar.getHeight() / 2f;
            View nearest = nearestPageView(bar, index);
            if (nearest == null) return;
            float radius = Math.min(nearest.getWidth() / 2f - dp(2), cy - bar.getPaddingTop());
            if (radius <= 0) return;
            float stretch = UiStyleManager.isReducedMotionEnabled() ? 0
                    : (float) Math.abs(Math.sin(index * Math.PI)) * dp(6);
            float left = cx - radius - stretch;
            float right = cx + radius + stretch;
            float top = cy - radius;
            float bottom = cy + radius;
            paint.setColor(Theme.multAlpha(accent, .16f));
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);

            // Liquid Glass gets a real layered control surface: a quiet outline
            // and a clipped-looking reflection, while the other variants retain
            // their own simpler indicator language.
            glassPaint.setStyle(Paint.Style.STROKE);
            glassPaint.setStrokeWidth(dp(.8f));
            glassPaint.setColor(Theme.multAlpha(
                    Theme.getColor(Theme.key_windowBackgroundWhite, colors), .52f));
            canvas.drawRoundRect(left + dp(.5f), top + dp(.5f), right - dp(.5f),
                    bottom - dp(.5f), radius, radius, glassPaint);
            glassPaint.setStyle(Paint.Style.FILL);
            glassPaint.setColor(Theme.multAlpha(
                    Theme.getColor(Theme.key_windowBackgroundWhite, colors), .22f));
            float reflectionInset = Math.max(dp(7), radius * .22f);
            float reflectionTop = top + dp(3);
            float reflectionBottom = Math.min(bottom - dp(4), reflectionTop + dp(2));
            if (reflectionBottom > reflectionTop) {
                canvas.drawRoundRect(left + reflectionInset, reflectionTop,
                        right - reflectionInset, reflectionBottom, dp(2), dp(2), glassPaint);
            }
        }
    }

    static int railGravity(boolean rtl) {
        // The app intentionally disables Android RTL mirroring. Resolve the app locale explicitly,
        // as the pager does when it reserves space for this rail.
        return (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP;
    }

    static int md3RailIndicatorLeft(boolean rtl, int width, int leftPadding, int rightPadding,
                                    int gap, int thickness) {
        return rtl ? width - rightPadding - gap - thickness : leftPadding + gap;
    }

    private void drawRailIndicator(Canvas canvas, MainTabsLayout bar) {
        float index = Math.max(0f, Math.min(3f, page));
        float cy = pageCenter(bar, index);
        if (Float.isNaN(cy)) return;
        int accent = Theme.getColor(Theme.key_glass_tabSelected, colors);
        float x = bar.getWidth() / 2f;
        if (style == InterfaceStyle.MD3_PIXEL) {
            int thickness = dp(MD3_LINE_THICKNESS);
            float left = md3RailIndicatorLeft(LocaleController.isRTL, bar.getWidth(),
                    bar.getPaddingLeft(), bar.getPaddingRight(), dp(2), thickness);
            paint.setColor(accent);
            canvas.drawRoundRect(left, cy - dp(12), left + thickness, cy + dp(12), dp(1.5f), dp(1.5f), paint);
        } else if (style == InterfaceStyle.YUMI) {
            paint.setColor(accent);
            canvas.drawRoundRect(x - dp(10), cy - dp(1.5f), x + dp(10), cy + dp(1.5f),
                    dp(1.5f), dp(1.5f), paint);
        } else {
            View nearest = nearestPageView(bar, index);
            if (nearest == null) return;
            float radius = Math.min(nearest.getHeight() / 2f - dp(2), bar.getWidth() / 2f - bar.getPaddingLeft());
            if (radius <= 0) return;
            float stretch = UiStyleManager.isReducedMotionEnabled() ? 0
                    : (float) Math.abs(Math.sin(index * Math.PI)) * dp(6);
            float left = x - radius - stretch;
            float right = x + radius + stretch;
            float top = cy - radius;
            float bottom = cy + radius;
            paint.setColor(Theme.multAlpha(accent, .16f));
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
            glassPaint.setStyle(Paint.Style.STROKE);
            glassPaint.setStrokeWidth(dp(.8f));
            glassPaint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhite, colors), .52f));
            canvas.drawRoundRect(left + dp(.5f), top + dp(.5f), right - dp(.5f), bottom - dp(.5f), radius, radius, glassPaint);
            glassPaint.setStyle(Paint.Style.FILL);
            glassPaint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhite, colors), .22f));
            float reflectionInset = Math.max(dp(7), radius * .22f);
            float reflectionTop = top + dp(3);
            float reflectionBottom = Math.min(bottom - dp(4), reflectionTop + dp(2));
            if (reflectionBottom > reflectionTop) {
                canvas.drawRoundRect(left + reflectionInset, reflectionTop,
                        right - reflectionInset, reflectionBottom, dp(2), dp(2), glassPaint);
            }
        }
    }

    View createHub(Context context, Runnable open, Runnable hold) {
        View hub = new View(context) {
            private final Path mark = new Path();
            private float pressProgress;
            private ValueAnimator pressAnimator;
            private boolean pressedState;
            {
                mark.moveTo(-10, -9);
                mark.lineTo(0, 1);
                mark.lineTo(10, -9);
                mark.moveTo(0, 1);
                mark.lineTo(0, 11);
            }
            @Override protected void onDraw(Canvas canvas) {
                float scale = Math.min(getWidth(), getHeight()) / 52f;
                canvas.save();
                canvas.translate(getWidth() / 2f, getHeight() / 2f);
                if (isFocused()) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(1.4f));
                    paint.setColor(Theme.getColor(Theme.key_featuredStickers_addButton, colors));
                    float focusBounds = dp(26);
                    float focusRadius = dp(19);
                    canvas.drawRoundRect(-focusBounds, -focusBounds, focusBounds, focusBounds,
                            focusRadius, focusRadius, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
                if (!UiStyleManager.isReducedMotionEnabled()) scale *= 1f - .08f * pressProgress;
                canvas.scale(scale, scale);
                paint.setColor(Theme.getColor(Theme.key_featuredStickers_addButton, colors));
                canvas.drawRoundRect(-24, -24, 24, 24, 17, 17, paint);
                paint.setColor(Theme.getColor(Theme.key_featuredStickers_buttonText, colors));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(4);
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawPath(mark, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.restore();
            }
            @Override protected void drawableStateChanged() {
                super.drawableStateChanged();
                float target = isPressed() ? 1f : 0f;
                if (pressedState != isPressed()) {
                    pressedState = isPressed();
                    if (UiStyleManager.isReducedMotionEnabled()) {
                        pressProgress = target;
                    } else {
                        if (pressAnimator != null) pressAnimator.cancel();
                        pressAnimator = ValueAnimator.ofFloat(pressProgress, target);
                        pressAnimator.setDuration(UiStyleManager.duration(150));
                        pressAnimator.setInterpolator(new DecelerateInterpolator());
                        pressAnimator.addUpdateListener(animation -> {
                            pressProgress = (float) animation.getAnimatedValue();
                            invalidate();
                        });
                        pressAnimator.start();
                    }
                }
                invalidate();
            }
            @Override protected void onDetachedFromWindow() {
                if (pressAnimator != null) {
                    pressAnimator.cancel();
                    pressAnimator = null;
                }
                pressProgress = 0f;
                super.onDetachedFromWindow();
            }
        };
        hub.setContentDescription(org.telegram.messenger.yumigram.util.YumiLocale.getString(
                org.telegram.messenger.R.string.YumiHubAccessibility));
        hub.setFocusable(true);
        hub.setClickable(true);
        hub.setLongClickable(true);
        hub.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
                info.setClickable(true);
                info.setLongClickable(true);
            }
        });
        hub.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        hub.setOnFocusChangeListener((view, focused) -> view.invalidate());
        hub.setOnClickListener(v -> open.run());
        hub.setOnLongClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            hold.run();
            return true;
        });
        return hub;
    }
}
