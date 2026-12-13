package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import org.telegram.messenger.yumigram.player.YumiPlayerController.Curve;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;

import static org.telegram.messenger.AndroidUtilities.dp;
import static android.view.ViewGroup.LayoutParams.*;

final class YumiEqualizerView extends LinearLayout {
    private final Curve curve;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path();
    private final View plot;
    private int selected = -1;

    YumiEqualizerView(Context context, Curve curve, Runnable reload) {
        super(context);
        this.curve = curve;
        setOrientation(VERTICAL);
        int inset = UiStyleManager.getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 16 : UiStyleManager.spacing().contentInset;
        setPadding(dp(inset), dp(8), dp(inset), dp(12));
        plot = new View(context) {
            @Override protected void onDraw(Canvas canvas) { render(canvas, getWidth(), getHeight()); }
        };
        addView(plot, MATCH_PARENT, dp(116));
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
            seek.setContentDescription(frequency.getText() + ", " + gain.getText());
            seek.setMax(curve.max - curve.min);
            seek.setProgress(curve.gain[i] - curve.min);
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
                    // Re-read the platform equalizer after a manual edit so the
                    // preset row changes to "custom" without rebuilding sliders
                    // while the user is dragging them.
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
            row.addView(frequency, new LayoutParams(0,WRAP_CONTENT,1));
            row.addView(seek, new LayoutParams(0,dp(48),2));
            row.addView(gain, new LayoutParams(0,WRAP_CONTENT,1));
            addView(row, MATCH_PARENT, WRAP_CONTENT);
        }
    }

    private TextView label() {
        TextView text = new TextView(getContext());
        text.setTextSize(13);
        text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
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
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
        int inset = dp(UiStyleManager.getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 12 : UiStyleManager.spacing().sectionInset);
        float step = (width - 2f * inset) / Math.max(1,curve.gain.length - 1);
        float span = (height - 2f * inset) / Math.max(1, curve.max - curve.min);
        float baseline = inset + curve.max * span;
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(Theme.multAlpha(accent, .06f));
        float radius = dp(UiStyleManager.getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 18 : UiStyleManager.shapes().cardRadius);
        c.drawRoundRect(0,0,width,height,radius,radius,ink);
        ink.setStrokeWidth(dp(1));
        ink.setColor(Theme.multAlpha(accent, .25f));
        c.drawLine(inset,baseline,width-inset,baseline,ink);
        line.rewind();
        float previous = 0;
        for (int i = 0; i < curve.gain.length; i++) {
            float x = inset + i * step;
            float y = baseline - curve.gain[i] * span;
            if (i == 0) line.moveTo(x,y);
            else line.cubicTo(x-step/2, previous, x-step/2, y, x,y);
            previous = y;
            ink.setColor(Theme.multAlpha(accent, .18f));
            c.drawLine(x,inset,x,height-inset,ink);
            ink.setColor(accent);
            c.drawCircle(x,y,dp(selected == i ? 6 : 3),ink);
        }
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(dp(2));
        c.drawPath(line,ink);
    }
}
