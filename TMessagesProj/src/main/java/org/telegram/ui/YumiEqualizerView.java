package org.telegram.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.yumigram.player.YumiPlayerController.Curve;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;

import static org.telegram.messenger.AndroidUtilities.dp;
import static android.view.ViewGroup.LayoutParams.*;

public final class YumiEqualizerView extends LinearLayout implements Theme.Colorable {
    private final Curve curve;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path();
    private final Path fillPath = new Path();
    private final View plot;
    private int textColor;
    private int accentColor;
    private final boolean tideSettings;
    private int tideOutline;
    private int tideChartSurface, tideChartInk, tideChartAccent, tideChartOutline;
    private final Theme.ResourcesProvider tideProvider;
    private final java.util.ArrayList<TextView> tideLabels = new java.util.ArrayList<>();
    private final java.util.ArrayList<SeekBar> tideSliders = new java.util.ArrayList<>();
    private LinearGradient areaGrad;
    private int lastPlotH;
    private int selected = -1;

    public YumiEqualizerView(Context context, Curve curve, Runnable reload) {
        this(context, curve, reload,
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText),
                Theme.getColor(Theme.key_featuredStickers_addButton));
    }

    public YumiEqualizerView(Context context, Curve curve, Runnable reload, int textColor, int accentColor) {
        this(context, curve, reload, textColor, accentColor, false, 0, null);
    }

    /** Explicit settings-only surface; keep existing player constructors and render path unchanged. */
    public static YumiEqualizerView forTide(Context context, Curve curve, Runnable reload, Theme.ResourcesProvider provider) {
        YumiorTokens t = YumiorTokens.resolve(provider);
        return new YumiEqualizerView(context, curve, reload, t.ink, t.accent, true, t.controlOutline, provider);
    }

    private YumiEqualizerView(Context context, Curve curve, Runnable reload, int textColor, int accentColor,
                             boolean tideSettings, int tideOutline, Theme.ResourcesProvider tideProvider) {
        super(context);
        this.curve = curve;
        this.textColor = textColor;
        this.accentColor = accentColor;
        this.tideSettings = tideSettings;
        this.tideOutline = tideOutline;
        this.tideProvider = tideProvider;
        if (tideSettings) applyTideChartTokens(YumiorTokens.resolve(tideProvider));
        setOrientation(VERTICAL);
        int inset = UiStyleManager.getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 12 : UiStyleManager.spacing().contentInset;
        if (tideSettings) inset = YumiorTokens.EDGE_DP;
        setPadding(dp(inset), dp(8), dp(inset), dp(10));
        plot = new View(context) {
            @Override protected void onDraw(Canvas canvas) { render(canvas, getWidth(), getHeight()); }
        };
        if (tideSettings) plot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams plotLp = new LayoutParams(MATCH_PARENT, dp(tideSettings ? 92 : 122));
        plotLp.bottomMargin = dp(8);
        addView(plot, plotLp);
        for (int i = 0; i < curve.gain.length; i++) {
            int band = i;
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView frequency = label();
            frequency.setText(formatFrequency(curve.frequency[i]));
            TextView gain = label();
            gain.setGravity(Gravity.END);
            gain.setText(db(curve.gain[i]));
            SeekBar seek = new SeekBar(context);
            if (tideSettings) {
                tideLabels.add(frequency);
                tideLabels.add(gain);
                tideSliders.add(seek);
            }
            seek.setContentDescription(frequency.getText() + ", " + gain.getText());
            seek.setMax(curve.max - curve.min);
            seek.setProgress(curve.gain[i] - curve.min);
            if (Build.VERSION.SDK_INT >= 21) {
                seek.setThumbTintList(ColorStateList.valueOf(accentColor));
                seek.setProgressTintList(ColorStateList.valueOf(accentColor));
                seek.setProgressBackgroundTintList(ColorStateList.valueOf(tideSettings ? tideOutline : ColorUtils.setAlphaComponent(textColor, 48)));
            }
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                private boolean changed;
                private int originalGain;
                public void onStartTrackingTouch(SeekBar bar) {
                    changed = false;
                    originalGain = curve.gain[band];
                    selected = band;
                    plot.invalidate();
                }
                public void onStopTrackingTouch(SeekBar bar) {
                    selected = -1;
                    plot.invalidate();
                    if (changed && originalGain != curve.gain[band]) {
                        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                                org.telegram.messenger.R.string.YumiMusicShort,
                                formatFrequency(curve.frequency[band]) + " · " + db(originalGain),
                                formatFrequency(curve.frequency[band]) + " · " + db(curve.gain[band]));
                    }
                    if (changed) {
                        post(reload);
                    }
                }
                public void onProgressChanged(SeekBar bar, int position, boolean user) {
                    if (!user) return;
                    int value = position + curve.min;
                    if (!curve.adjust(band, value)) {
                        bar.setEnabled(false);
                        post(reload);
                        return;
                    }
                    changed = true;
                    gain.setText(db(value));
                    seek.setContentDescription(frequency.getText() + ", " + gain.getText());
                    plot.invalidate();
                }
            });
            if (tideSettings) {
                // Measure real labels before choosing a one-line band. A 48dp
                // SeekBar remains full-width below the labels when they cannot fit.
                seek.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
                addView(new TideBandLayout(context, frequency, seek, gain,
                        new String[]{db(curve.min), db(curve.max), db(0)}), MATCH_PARENT, WRAP_CONTENT);
            } else {
                row.addView(frequency, new LayoutParams(0, WRAP_CONTENT, 1));
                row.addView(seek, new LayoutParams(0, dp(44), 2.2f));
                row.addView(gain, new LayoutParams(0, WRAP_CONTENT, 1));
                addView(row, MATCH_PARENT, WRAP_CONTENT);
            }
        }
    }

    /** Widths are actual measured pixels; the slider keeps a usable width and 48dp height. */
    static boolean fitsTideBand(int width, int frequencyWidth, int gainWidth,
                                int gap, int minimumSlider, float fontScale) {
        return width > 0 && frequencyWidth >= 0 && gainWidth >= 0 && gap >= 0 && minimumSlider > 0
                && fontScale > 0 && fontScale <= 1.30f
                && (long) frequencyWidth + gainWidth + 2L * gap + minimumSlider <= width;
    }

    /** One set of native children: no reparenting or synthetic slider value. */
    private static final class TideBandLayout extends ViewGroup {
        private final TextView frequency, gain;
        private final SeekBar seek;
        private final String[] gainBounds;
        private boolean horizontal, rtl;
        private int gap, labelHeight;

        TideBandLayout(Context context, TextView frequency, SeekBar seek, TextView gain, String[] gainBounds) {
            super(context);
            this.frequency = frequency;
            this.seek = seek;
            this.gain = gain;
            this.gainBounds = gainBounds;
            // The native SeekBar's contentDescription includes both labels and current dB.
            frequency.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            gain.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            setClipChildren(false);
            addView(frequency, new ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
            addView(seek, new ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            addView(gain, new ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            final int width = Math.max(0, MeasureSpec.getSize(widthSpec));
            final int natural = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            final int target = dp(YumiorTokens.MIN_TARGET_DP);
            rtl = YumiorStyle.isRtl(this);
            final int startGravity = rtl ? Gravity.RIGHT : Gravity.LEFT;
            final int endGravity = rtl ? Gravity.LEFT : Gravity.RIGHT;
            if (frequency.getGravity() != startGravity) frequency.setGravity(startGravity);
            if (gain.getGravity() != endGravity) gain.setGravity(endGravity);
            frequency.measure(natural, natural);
            // Reserve the signed dB extrema even while crossing zero or decimal
            // digit boundaries. A changing gain must not move the native slider.
            int gainWidth = 0;
            for (String bound : gainBounds) {
                gainWidth = Math.max(gainWidth, (int) Math.ceil(gain.getPaint().measureText(bound)));
            }
            gainWidth += gain.getCompoundPaddingLeft() + gain.getCompoundPaddingRight();
            gap = dp(8);
            float scale = Math.max(1f, getResources().getConfiguration().fontScale)
                    * Math.max(1f, UiStyleManager.scaledTextSize(1f));
            horizontal = fitsTideBand(width, frequency.getMeasuredWidth(), gainWidth,
                    gap, dp(112), scale);
            if (horizontal) {
                gain.measure(MeasureSpec.makeMeasureSpec(gainWidth, MeasureSpec.EXACTLY), natural);
                int sliderWidth = width - frequency.getMeasuredWidth() - gainWidth - gap * 2;
                seek.measure(MeasureSpec.makeMeasureSpec(sliderWidth, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(target, MeasureSpec.EXACTLY));
                labelHeight = Math.max(frequency.getMeasuredHeight(), gain.getMeasuredHeight());
                setMeasuredDimension(width, Math.max(target, labelHeight));
            } else {
                int first = width / 2;
                frequency.measure(MeasureSpec.makeMeasureSpec(first, MeasureSpec.EXACTLY), natural);
                gain.measure(MeasureSpec.makeMeasureSpec(width - first, MeasureSpec.EXACTLY), natural);
                seek.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(target, MeasureSpec.EXACTLY));
                labelHeight = Math.max(frequency.getMeasuredHeight(), gain.getMeasuredHeight());
                setMeasuredDimension(width, labelHeight + target);
            }
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            final int width = Math.max(0, r - l), height = Math.max(0, b - t);
            final int fw = frequency.getMeasuredWidth(), gw = gain.getMeasuredWidth();
            final int fh = frequency.getMeasuredHeight(), gh = gain.getMeasuredHeight();
            final int sh = seek.getMeasuredHeight();
            if (horizontal) {
                final int fLeft = rtl ? width - fw : 0;
                final int gLeft = rtl ? 0 : width - gw;
                final int sLeft = (rtl ? gw : fw) + gap;
                frequency.layout(fLeft, (height - fh) / 2, fLeft + fw, (height + fh) / 2);
                gain.layout(gLeft, (height - gh) / 2, gLeft + gw, (height + gh) / 2);
                final int top = (height - sh) / 2;
                seek.layout(sLeft, top, sLeft + seek.getMeasuredWidth(), top + sh);
            } else {
                final int fLeft = rtl ? width - fw : 0;
                final int gLeft = rtl ? 0 : width - gw;
                frequency.layout(fLeft, 0, fLeft + fw, fh);
                gain.layout(gLeft, 0, gLeft + gw, gh);
                seek.layout(0, labelHeight, width, labelHeight + sh);
            }
        }
    }

    private boolean applyTideChartTokens(YumiorTokens t) {
        int outline = YumiorTokens.mix(t.quickSurface,
                YumiorTokens.ensure(t.controlOutline, t.quickSurface, 3), .42);
        boolean changed = tideChartSurface != t.quickSurface || tideChartInk != t.quickInk
                || tideChartAccent != t.quickAccent || tideChartOutline != outline;
        tideChartSurface = t.quickSurface;
        tideChartInk = t.quickInk;
        tideChartAccent = t.quickAccent;
        tideChartOutline = outline;
        return changed;
    }

    @Override public void updateColors() {
        if (!tideSettings) return;
        YumiorTokens t = YumiorTokens.resolve(tideProvider);
        boolean chartChanged = applyTideChartTokens(t);
        if (textColor == t.ink && accentColor == t.accent && tideOutline == t.controlOutline) {
            if (chartChanged) plot.invalidate();
            return;
        }
        textColor = t.ink;
        accentColor = t.accent;
        tideOutline = t.controlOutline;
        for (TextView label : tideLabels) label.setTextColor(t.ink);
        for (SeekBar slider : tideSliders) {
            slider.setThumbTintList(ColorStateList.valueOf(t.accent));
            slider.setProgressTintList(ColorStateList.valueOf(t.accent));
            slider.setProgressBackgroundTintList(ColorStateList.valueOf(t.controlOutline));
        }
        plot.invalidate();
    }

    private TextView label() {
        TextView text = new TextView(getContext());
        text.setTextSize(tideSettings ? UiStyleManager.scaledTextSize(12.5f) : 12.5f);
        text.setTextColor(tideSettings ? textColor : ColorUtils.setAlphaComponent(textColor, 220));
        if (Build.VERSION.SDK_INT >= 21) text.setFontFeatureSettings("tnum");
        return text;
    }

    private String db(int gain) { return String.format(java.util.Locale.getDefault(), "%+.1f dB", gain / 100f); }

    private String formatFrequency(int millihertz) {
        float hertz = millihertz / 1000f;
        return hertz >= 1000f
                ? String.format(java.util.Locale.getDefault(), "%.1f kHz", hertz / 1000f)
                : String.format(java.util.Locale.getDefault(), "%.0f Hz", hertz);
    }

    private void render(Canvas c, int width, int height) {
        if (width <= 0 || height <= 0) return;
        int inset = dp(tideSettings ? 14 : UiStyleManager.getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 14 : UiStyleManager.spacing().sectionInset);
        int graphInk = tideSettings ? tideChartInk : textColor;
        int graphAccent = tideSettings ? tideChartAccent : accentColor;
        float step = (width - 2f * inset) / Math.max(1, curve.gain.length - 1);
        float span = (height - 2f * inset) / Math.max(1, curve.max - curve.min);
        float baseline = inset + curve.max * span;

        ink.setStyle(Paint.Style.FILL);
        ink.setColor(tideSettings ? tideChartSurface : ColorUtils.setAlphaComponent(accentColor, 18));
        float radius = dp(tideSettings ? 18 : UiStyleManager.getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 18 : UiStyleManager.shapes().cardRadius);
        c.drawRoundRect(0, 0, width, height, radius, radius, ink);

        // Subtle border around graph surface
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(Math.max(1f, dp(0.75f)));
        ink.setColor(tideSettings ? tideChartOutline : ColorUtils.setAlphaComponent(textColor, 26));
        c.drawRoundRect(0.5f, 0.5f, width - 0.5f, height - 0.5f, radius, radius, ink);

        // 0 dB reference line
        ink.setStrokeWidth(dp(1));
        ink.setColor(ColorUtils.setAlphaComponent(graphInk, 46));
        c.drawLine(inset, baseline, width - inset, baseline, ink);

        line.rewind();
        fillPath.rewind();
        float previous = 0;
        float firstX = inset;
        float lastX = inset;
        for (int i = 0; i < curve.gain.length; i++) {
            float x = inset + i * step;
            float y = baseline - curve.gain[i] * span;
            if (i == 0) {
                line.moveTo(x, y);
                fillPath.moveTo(x, baseline);
                fillPath.lineTo(x, y);
                firstX = x;
            } else {
                line.cubicTo(x - step / 2f, previous, x - step / 2f, y, x, y);
                fillPath.cubicTo(x - step / 2f, previous, x - step / 2f, y, x, y);
            }
            previous = y;
            lastX = x;
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(dp(1));
            ink.setColor(ColorUtils.setAlphaComponent(graphInk, 24));
            c.drawLine(x, inset, x, height - inset, ink);
        }
        fillPath.lineTo(lastX, baseline);
        fillPath.lineTo(firstX, baseline);
        fillPath.close();

        // TIDE uses a restrained flat fill; the existing player gradient is unchanged.
        if (tideSettings) {
            fillPaint.setShader(null);
            fillPaint.setColor(ColorUtils.setAlphaComponent(graphAccent, 35));
        } else if (areaGrad == null || lastPlotH != height) {
            lastPlotH = height;
            areaGrad = new LinearGradient(0, inset, 0, height - inset,
                    ColorUtils.setAlphaComponent(accentColor, 82),
                    ColorUtils.setAlphaComponent(accentColor, 10),
                    Shader.TileMode.CLAMP);
            fillPaint.setShader(areaGrad);
        }
        c.drawPath(fillPath, fillPaint);

        // Crisp Bezier curve stroke
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeWidth(dp(2.5f));
        ink.setColor(graphAccent);
        c.drawPath(line, ink);

        // Band nodes follow the real gain values.
        ink.setStyle(Paint.Style.FILL);
        for (int i = 0; i < curve.gain.length; i++) {
            float x = inset + i * step;
            float y = baseline - curve.gain[i] * span;
            if (selected == i) {
                ink.setColor(ColorUtils.setAlphaComponent(graphAccent, 64));
                c.drawCircle(x, y, dp(10), ink);
            }
            ink.setColor(graphAccent);
            c.drawCircle(x, y, dp(selected == i ? 5.5f : 3.5f), ink);
        }
    }
}
