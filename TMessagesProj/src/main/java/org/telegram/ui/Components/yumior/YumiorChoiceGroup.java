package org.telegram.ui.Components.yumior;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.messenger.LocaleController;

import java.util.function.IntConsumer;

/** A native three-choice TIDE group. It renders existing IDs and checked states; it owns no settings. */
public final class YumiorChoiceGroup extends LinearLayout implements Theme.Colorable {
    private static final int COUNT = YumiorChoiceGroupMetrics.COUNT;
    private static final int EDGE_DP = YumiorChoiceGroupMetrics.EDGE_DP;
    private static final int GAP_DP = YumiorChoiceGroupMetrics.GAP_DP;
    private static final int SIDE_PADDING_DP = 6;
    private static final int LABEL_SP = 14;
    private static final int LABEL_LINES = 2;
    private static final int MARKER_DP = 18;
    private static final int PILL_RADIUS_DP = 26;

    /** The option glyph describes its actual setting; checked state is a separate mark. */
    public enum MarkerMode { RADIO, DENSITY, TEXT_SIZE, AVATAR }

    private final Theme.ResourcesProvider provider;
    private final MarkerMode markerMode;
    private final Choice[] choices = new Choice[COUNT];
    private final CharSequence[] visibleLabels, fullLabels;
    private boolean horizontal = true;
    private boolean rtl;
    private int lastMeasureWidth = -1;
    private float lastMeasureFontScale = -1, lastMeasureDensity = -1;
    private int lastSurface, lastAccent, lastInk, lastOnAccent, lastOutline;
    private boolean colorsBound;

    private static int dp(int value, float density) {
        return YumiorChoiceGroupMetrics.dp(value, density);
    }

    /**
     * Check actual localized glyph metrics, no assumed truncation. If not suitable,
     * the caller retains its three original radio rows and original search IDs.
     */
    public static boolean fits(Context context, int availableWidthPx, CharSequence[] labels) {
        if (context == null || labels == null || labels.length != COUNT) return false;
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float fontScale = context.getResources().getConfiguration().fontScale;
        if (!YumiorChoiceGroupMetrics.fitsGeometry(availableWidthPx, dm.density, fontScale)) return false;
        int width = YumiorChoiceGroupMetrics.columnWidth(availableWidthPx, dp(EDGE_DP, dm.density), dp(GAP_DP, dm.density))
                - 2 * dp(SIDE_PADDING_DP, dm.density);
        if (width <= 0) return false;
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, LABEL_SP, dm));
        for (CharSequence label : labels) {
            if (TextUtils.isEmpty(label)) return false;
            StaticLayout layout = StaticLayout.Builder.obtain(label, 0, label.length(), paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .setMaxLines(LABEL_LINES + 1)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
                    .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                    .build();
            if (layout.getLineCount() > LABEL_LINES || layout.getLineCount() == 0
                    || layout.getLineEnd(layout.getLineCount() - 1) < label.length()) return false;
            for (int line = 0; line < layout.getLineCount(); line++) {
                if (layout.getLineWidth(line) > width + .5f) return false;
            }
        }
        return true;
    }

    /** Returns null for invalid data so a caller can keep the original three native radio rows. */
    public static View create(Context context, Theme.ResourcesProvider provider, CharSequence[] labels,
                              int[] itemIds, int selectedId, IntConsumer onSelected) {
        return create(context, provider, labels, labels, itemIds, selectedId, onSelected);
    }

    public static View create(Context context, Theme.ResourcesProvider provider, CharSequence[] labels,
                              CharSequence[] fullLabels, int[] itemIds, int selectedId, IntConsumer onSelected) {
        return create(context, provider, labels, fullLabels, itemIds, selectedId, MarkerMode.RADIO, onSelected);
    }

    public static View create(Context context, Theme.ResourcesProvider provider, CharSequence[] labels,
                              CharSequence[] fullLabels, int[] itemIds, int selectedId, MarkerMode markerMode,
                              IntConsumer onSelected) {
        if (context == null || labels == null || labels.length != COUNT || fullLabels == null
                || fullLabels.length != COUNT || !YumiorChoiceGroupMetrics.validIds(itemIds, selectedId)
                || markerMode == null || onSelected == null) return null;
        for (int i = 0; i < COUNT; i++) if (TextUtils.isEmpty(labels[i]) || TextUtils.isEmpty(fullLabels[i])) return null;
        return new YumiorChoiceGroup(context, provider, labels, fullLabels, itemIds, selectedId, markerMode, onSelected);
    }

    private YumiorChoiceGroup(Context context, Theme.ResourcesProvider provider, CharSequence[] labels,
                              CharSequence[] fullLabels, int[] ids, int selectedId, MarkerMode markerMode, IntConsumer onSelected) {
        super(context);
        this.provider = provider;
        this.markerMode = markerMode;
        this.visibleLabels = labels.clone();
        this.fullLabels = fullLabels.clone();
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        rtl = LocaleController.isRTL;
        setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        setPaddingRelative(YumiorStyle.dp(EDGE_DP), YumiorStyle.dp(4), YumiorStyle.dp(EDGE_DP), YumiorStyle.dp(6));
        setBaselineAligned(false);
        for (int i = 0; i < COUNT; i++) {
            Choice button = new Choice(context);
            final int id = ids[i];
            button.setId(id);
            button.setText(this.visibleLabels[i]);
            button.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
            button.setContentDescription(this.fullLabels[i]);
            button.setChecked(id == selectedId);
            button.setSelected(id == selectedId);
            button.setOnClickListener(v -> onSelected.accept(id));
            choices[i] = button;
            LayoutParams params = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
            if (i != 0 && markerMode != MarkerMode.DENSITY) params.setMarginStart(YumiorStyle.dp(GAP_DP));
            addView(button, params);
        }
        updateColors();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        float fontScale = getResources().getConfiguration().fontScale;
        float density = getResources().getDisplayMetrics().density;
        boolean rtlChanged = rtl != LocaleController.isRTL;
        if (rtlChanged) {
            rtl = LocaleController.isRTL;
            setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            for (Choice b : choices) {
                b.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
                b.setGravity(horizontal ? Gravity.CENTER : (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            }
            colorsBound = false;
        }
        if (rtlChanged || lastMeasureWidth != width || lastMeasureFontScale != fontScale || lastMeasureDensity != density) {
            lastMeasureWidth = width;
            lastMeasureFontScale = fontScale;
            lastMeasureDensity = density;
            // The real content width can differ from the preflight width on split-screen/tablets.
            // Keep the exact same native radio children and callback IDs, vertically laid out if needed.
            boolean nextHorizontal = fits(getContext(), width, visibleLabels);
            if (nextHorizontal != horizontal) {
                horizontal = nextHorizontal;
                setOrientation(horizontal ? HORIZONTAL : VERTICAL);
                for (int i = 0; i < COUNT; i++) {
                    Choice b = choices[i];
                    b.setText(horizontal ? visibleLabels[i] : fullLabels[i]);
                    b.setIncludeFontPadding(!horizontal);
                    b.setGravity(horizontal ? Gravity.CENTER : (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
                    LayoutParams params = (LayoutParams) b.getLayoutParams();
                    params.width = horizontal ? 0 : LayoutParams.MATCH_PARENT;
                    params.height = horizontal ? LayoutParams.MATCH_PARENT : LayoutParams.WRAP_CONTENT;
                    params.weight = horizontal ? 1f : 0f;
                    params.setMarginStart(horizontal && i != 0 && markerMode != MarkerMode.DENSITY
                            ? YumiorStyle.dp(GAP_DP) : 0);
                    params.topMargin = !horizontal && i != 0 ? YumiorStyle.dp(GAP_DP) : 0;
                    b.setLayoutParams(params);
                }
                colorsBound = false; // reposition checked markers alongside vertical labels
            }
            // Font scaling may change without a palette change.
            for (Choice b : choices) b.setTextSize(TypedValue.COMPLEX_UNIT_SP, currentLabelSize());
            updateColors();
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        // Telegram's manifest may leave framework RTL disabled. Mirror positions
        // when its native LinearLayout didn't; keep original logical child order for TalkBack.
        if (horizontal && rtl && getLayoutDirection() != View.LAYOUT_DIRECTION_RTL) {
            int width = right - left;
            for (Choice b : choices) b.layout(width - b.getRight(), b.getTop(), width - b.getLeft(), b.getBottom());
        }
    }

    @Override public void updateColors() {
        YumiorTokens t = YumiorTokens.resolve(provider);
        if (colorsBound && lastSurface == t.surface && lastAccent == t.accent
                && lastInk == t.ink && lastOnAccent == t.onAccent && lastOutline == t.controlOutline) return;
        colorsBound = true;
        lastSurface = t.surface;
        lastAccent = t.accent;
        lastInk = t.ink;
        lastOnAccent = t.onAccent;
        lastOutline = t.controlOutline;
        // Different settings use different meaningful visual affordances. The
        // actual checked RadioButtons and callbacks remain identical. In narrow
        // or large-font fallback, the full native radio-row style is retained.
        boolean densityRail = horizontal && markerMode == MarkerMode.DENSITY;
        boolean sculpted = horizontal && (markerMode == MarkerMode.TEXT_SIZE || markerMode == MarkerMode.AVATAR);
        if (densityRail) {
            GradientDrawable rail = new GradientDrawable();
            rail.setColor(Color.TRANSPARENT);
            rail.setCornerRadius(YumiorStyle.dp(24));
            rail.setStroke(Math.max(1, YumiorStyle.dp(1)), t.divider);
            setBackground(new InsetDrawable(rail, YumiorStyle.dp(EDGE_DP), YumiorStyle.dp(4),
                    YumiorStyle.dp(EDGE_DP), YumiorStyle.dp(6)));
        } else {
            setBackground(null);
        }
        // InsetDrawable may expose intrinsic padding. Explicitly keep the same
        // measured width as the existing conservative fit preflight.
        setPaddingRelative(YumiorStyle.dp(EDGE_DP), YumiorStyle.dp(4), YumiorStyle.dp(EDGE_DP), YumiorStyle.dp(6));
        for (int i = 0; i < COUNT; i++) {
            Choice button = choices[i];
            if (button == null) continue;
            boolean checked = button.isChecked();
            int fill = checked ? t.accent : t.surface;
            int ink = checked ? t.onAccent : t.ink;
            int ring = checked ? t.onAccent : t.controlOutline;
            if (densityRail) {
                // A single segmented track, not three disconnected pills.
                // Checked state is a filled rounded segment and stronger text;
                // every RadioButton retains its own 48dp native touch target.
                YumiorStyle.text(button, LABEL_SP, ink, checked);
                Drawable segment = pillRipple(checked ? t.accent : Color.TRANSPARENT,
                        checked ? t.onAccent : t.accent, ring, true);
                button.setBackground(new InsetDrawable(segment, YumiorStyle.dp(2), YumiorStyle.dp(3),
                        YumiorStyle.dp(2), YumiorStyle.dp(3)));
                button.setCompoundDrawables(null, null, null, null);
                button.setPaddingRelative(YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(6),
                        YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(6));
                continue;
            }
            if (sculpted) {
                // A-sized disks and real avatar outlines are separate from
                // their labels, echoing the reference instead of repeated cards.
                YumiorStyle.text(button, currentLabelSize(), checked ? t.accent : t.ink, checked);
                button.setBackground(pillRipple(Color.TRANSPARENT, t.accent, ring, true));
                Drawable marker = new SculptedMarker(markerMode, i, t.ink, t.accent, t.onAccent,
                        t.controlOutline, checked, rtl);
                marker.setBounds(0, 0, YumiorStyle.dp(48), YumiorStyle.dp(44));
                button.setCompoundDrawables(null, marker, null, null);
                button.setPaddingRelative(YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(4),
                        YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(6));
                continue;
            }
            YumiorStyle.text(button, LABEL_SP, ink, true);
            button.setBackground(pillRipple(fill, ink, ring, checked));
            button.setPaddingRelative(YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(8),
                    YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(8));
            Drawable marker;
            if (markerMode == MarkerMode.RADIO) {
                marker = new RadioMarker(ring, checked);
                int size = YumiorStyle.dp(MARKER_DP);
                marker.setBounds(0, 0, size, size);
            } else {
                marker = new OptionMarker(markerMode, i, ink, fill, checked);
                marker.setBounds(0, 0, YumiorStyle.dp(28), YumiorStyle.dp(24));
            }
            if (horizontal) button.setCompoundDrawables(null, marker, null, null);
            else if (rtl) button.setCompoundDrawables(null, null, marker, null);
            else button.setCompoundDrawables(marker, null, null, null);
        }
    }

    private int currentLabelSize() {
        return horizontal && (markerMode == MarkerMode.TEXT_SIZE || markerMode == MarkerMode.AVATAR)
                ? 13 : LABEL_SP;
    }

    private static Drawable pillRipple(int fill, int ink, int outline, boolean checked) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(fill);
        content.setCornerRadius(YumiorStyle.dp(PILL_RADIUS_DP));
        if (!checked) content.setStroke(YumiorStyle.dp(1), outline);
        return new RippleDrawable(ColorStateList.valueOf((ink & 0x00ffffff) | 0x26000000),
                content, YumiorStyle.rounded(0xffffffff, PILL_RADIUS_DP));
    }

    private static final class Choice extends RadioButton {
        Choice(Context context) {
            super(context);
            setButtonDrawable((Drawable) null);
            setGravity(Gravity.CENTER);
            setAllCaps(false);
            setSingleLine(false);
            // fits() checks this limit; retaining more lines is harmless if a configuration changes before rebuild.
            setMaxLines(Integer.MAX_VALUE);
            setIncludeFontPadding(false);
            setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
            setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
            setCompoundDrawablePadding(YumiorStyle.dp(4));
            setPaddingRelative(YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(8),
                    YumiorStyle.dp(SIDE_PADDING_DP), YumiorStyle.dp(8));
            setMinHeight(YumiorStyle.dp(YumiorTokens.MIN_TARGET_DP));
            setMinimumHeight(YumiorStyle.dp(YumiorTokens.MIN_TARGET_DP));
            setMinWidth(YumiorStyle.dp(YumiorTokens.MIN_TARGET_DP));
            setMinimumWidth(YumiorStyle.dp(YumiorTokens.MIN_TARGET_DP));
            setFocusable(true);
        }

        // Native radio semantics remain checked/unchecked. Only the original settings callback owns state;
        // CompoundButton.performClick must not optimistically toggle a second option before the adapter rebind.
        @Override public void toggle() {}
    }

    /** Compact artwork for the normal-width text/shape choices only. */
    private static final class SculptedMarker extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final MarkerMode mode;
        private final int index, ink, accent, onAccent, outline;
        private final boolean checked, rtl;
        private int alpha = 255;

        SculptedMarker(MarkerMode mode, int index, int ink, int accent, int onAccent,
                        int outline, boolean checked, boolean rtl) {
            this.mode = mode;
            this.index = index;
            this.ink = ink;
            this.accent = accent;
            this.onAccent = onAccent;
            this.outline = outline;
            this.checked = checked;
            this.rtl = rtl;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        private void color(int value, Paint.Style style, float thickness) {
            paint.setColor(value);
            paint.setAlpha(alpha * (value >>> 24) / 255);
            paint.setStyle(style);
            paint.setStrokeWidth(YumiorStyle.dp(thickness));
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            float radius = Math.max(0, Math.min(b.width(), b.height()) * .5f - YumiorStyle.dp(5));
            if (mode == MarkerMode.TEXT_SIZE) {
                color(checked ? accent : outline, checked ? Paint.Style.FILL : Paint.Style.STROKE, 1.2f);
                canvas.drawCircle(cx, cy, radius, paint);
                color(checked ? onAccent : ink, Paint.Style.FILL, 0);
                paint.setTextSize(YumiorStyle.dp(index == 0 ? 15f : index == 1 ? 21f : 26f));
                paint.setTextAlign(Paint.Align.CENTER);
                Paint.FontMetrics m = paint.getFontMetrics();
                canvas.drawText("A", cx, cy - (m.ascent + m.descent) / 2f, paint);
            } else {
                color(checked ? accent : outline, Paint.Style.STROKE, checked ? 2.2f : 1.3f);
                if (index == 0) {
                    // Match-style is neutral about the actual avatar outline.
                    // A sparkle shows inheritance, not a fictitious polygon.
                    float r = radius * .70f;
                    canvas.drawLine(cx, cy - r, cx, cy + r, paint);
                    canvas.drawLine(cx - r, cy, cx + r, cy, paint);
                    float d = r * .55f;
                    canvas.drawLine(cx - d, cy - d, cx + d, cy + d, paint);
                    canvas.drawLine(cx - d, cy + d, cx + d, cy - d, paint);
                } else if (index == 1) {
                    canvas.drawCircle(cx, cy, radius, paint);
                } else {
                    float corner = radius * .35f;
                    canvas.drawRoundRect(cx - radius, cy - radius, cx + radius, cy + radius,
                            corner, corner, paint);
                }
            }
            // Filled check is a separate selected-state cue, also on a selected
            // outline (do not rely on the user's theme hue alone).
            if (checked) {
                float bx = rtl ? b.left + YumiorStyle.dp(8) : b.right - YumiorStyle.dp(8);
                float by = b.bottom - YumiorStyle.dp(7);
                color(accent, Paint.Style.FILL, 0);
                canvas.drawCircle(bx, by, YumiorStyle.dp(5.5f), paint);
                color(onAccent, Paint.Style.STROKE, 1.4f);
                canvas.drawLine(bx - YumiorStyle.dp(2.5f), by, bx - YumiorStyle.dp(.5f), by + YumiorStyle.dp(2), paint);
                canvas.drawLine(bx - YumiorStyle.dp(.5f), by + YumiorStyle.dp(2), bx + YumiorStyle.dp(3), by - YumiorStyle.dp(2), paint);
            }
        }

        @Override public void setAlpha(int value) { alpha = Math.max(0, Math.min(255, value)); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Actual three-way setting glyphs: density spacing, text size, or avatar shape.
     * A selected option receives a separate contrasting check badge, not a color-only indication.
     */
    private static final class OptionMarker extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final MarkerMode mode;
        private final int index, color, fill;
        private final boolean checked;
        private int alpha = 255;

        OptionMarker(MarkerMode mode, int index, int color, int fill, boolean checked) {
            this.mode = mode;
            this.index = index;
            this.color = color;
            this.fill = fill;
            this.checked = checked;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            final float cx = bounds.exactCenterX() - YumiorStyle.dp(3);
            final float cy = bounds.exactCenterY();
            paint.setColor(color);
            paint.setAlpha(alpha);
            paint.setStrokeWidth(YumiorStyle.dp(1.6f));
            paint.setStyle(Paint.Style.STROKE);
            switch (mode) {
                case DENSITY -> {
                    float half = YumiorStyle.dp(7);
                    float spacing = YumiorStyle.dp(3 + 2 * index);
                    for (int row = -1; row <= 1; row++) {
                        float y = cy + spacing * row;
                        canvas.drawLine(cx - half, y, cx + half, y, paint);
                    }
                }
                case TEXT_SIZE -> {
                    // Visual ordering follows the real discrete text-scale choices, not percentages.
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextSize(YumiorStyle.dp(index == 0 ? 15f : index == 1 ? 17f : 20f));
                    paint.setTextAlign(Paint.Align.CENTER);
                    Paint.FontMetrics m = paint.getFontMetrics();
                    canvas.drawText("A", cx, cy - (m.ascent + m.descent) / 2f, paint);
                }
                case AVATAR -> {
                    float radius = YumiorStyle.dp(7);
                    if (index == 0) {
                        // STYLE_DEFAULT follows whichever style is applied. A sparkle is intentionally
                        // neutral about the avatar outline; never show a misleading fixed circle/square.
                        canvas.drawLine(cx, cy - radius, cx, cy + radius, paint);
                        canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
                        float d = radius * .55f;
                        canvas.drawLine(cx - d, cy - d, cx + d, cy + d, paint);
                        canvas.drawLine(cx - d, cy + d, cx + d, cy - d, paint);
                    } else if (index == 1) {
                        canvas.drawCircle(cx, cy, radius, paint);
                    } else {
                        float corner = YumiorStyle.dp(3);
                        canvas.drawRoundRect(cx - radius, cy - radius, cx + radius, cy + radius,
                                corner, corner, paint);
                    }
                }
                default -> { }
            }
            if (checked) {
                float bx = bounds.right - YumiorStyle.dp(5);
                float by = bounds.top + YumiorStyle.dp(5);
                float radius = YumiorStyle.dp(4.5f);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(bx, by, radius, paint);
                paint.setColor(fill);
                paint.setAlpha(alpha);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(YumiorStyle.dp(1.3f));
                canvas.drawLine(bx - YumiorStyle.dp(2), by, bx - YumiorStyle.dp(.5f), by + YumiorStyle.dp(1.5f), paint);
                canvas.drawLine(bx - YumiorStyle.dp(.5f), by + YumiorStyle.dp(1.5f), bx + YumiorStyle.dp(2.4f), by - YumiorStyle.dp(1.6f), paint);
            }
        }

        @Override public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** A visible shape/check-state marker in addition to the selected pill color. */
    private static final class RadioMarker extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private final boolean checked;
        private int alpha = 255;
        RadioMarker(int color, boolean checked) {
            this.color = color;
            this.checked = checked;
        }
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            float r = Math.max(0, Math.min(b.width(), b.height()) / 2f - YumiorStyle.dp(2));
            paint.setColor(color);
            paint.setAlpha(alpha);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(YumiorStyle.dp(2));
            canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), r, paint);
            if (checked) {
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), r * .55f, paint);
            }
        }
        @Override public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
