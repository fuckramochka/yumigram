package org.telegram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;

import static org.telegram.messenger.AndroidUtilities.dp;

final class UpdateHero extends LinearLayout implements Theme.Colorable {
    enum State { IDLE, CHECKING, AVAILABLE, DOWNLOADING, PAUSED, VERIFYING, READY, ERROR }
    private final TextView title, subtitle, detail;
    private final Logo logo;
    private final Theme.ResourcesProvider provider;

    UpdateHero(Context context) {
        this(context, null);
    }

    UpdateHero(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setPadding(dp(16), dp(12), dp(16), dp(20));
        addView(logo = new Logo(context), dp(92), dp(92));
        title = label(21, Theme.key_windowBackgroundWhiteBlackText);
        title.setTypeface(AndroidUtilities.bold());
        subtitle = label(14, Theme.key_windowBackgroundWhiteGrayText4);
        detail = label(15, Theme.key_featuredStickers_addButton);
        updateColors();
    }

    @Override public void updateColors() {
        YumiorTokens tokens = YumiorTokens.resolve(provider);
        YumiorStyle.text(title, 21, tokens.ink, true);
        YumiorStyle.text(subtitle, 14, tokens.secondaryInk, false);
        YumiorStyle.text(detail, 15, tokens.accent, false);
        logo.accent = tokens.accent;
        logo.error = tokens.error;
        logo.secondary = tokens.secondaryInk;
        logo.invalidate();
    }

    private TextView label(int size, int key) {
        TextView label = new TextView(getContext());
        label.setTextSize(size);
        label.setTextColor(Theme.getColor(key));
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(5), 0, 0);
        addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        return label;
    }

    void bind(State state, String heading, String version, String info, int percent) {
        title.setText(heading);
        subtitle.setText(version);
        progress(info, percent);
        if (logo.state != state) {
            logo.state = state;
            logo.play();
        }
    }

    void progress(String info, int percent) {
        detail.setVisibility(info == null ? GONE : VISIBLE);
        detail.setText(info);
        logo.progress = Math.max(0, Math.min(100, percent)) / 100f;
        logo.invalidate();
    }

    private static final class Logo extends View {
        final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path y = new Path();
        final ValueAnimator animation = ValueAnimator.ofFloat(0, 1);
        State state = State.IDLE;
        int accent, error, secondary;
        float progress, phase = 1;

        Logo(Context context) {
            super(context);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ink.setStrokeCap(Paint.Cap.ROUND);
            ink.setStrokeJoin(Paint.Join.ROUND);
            animation.setInterpolator(new LinearInterpolator());
            animation.addUpdateListener(a -> {
                phase = a.getAnimatedFraction();
                invalidate();
            });
        }

        void play() {
            animation.cancel();
            phase = 1;
            if (isShown() && YumiorStyle.motionAllowed()) {
                boolean loop = state == State.CHECKING || state == State.VERIFYING;
                animation.setDuration(loop ? 1450 : 540);
                animation.setRepeatCount(loop ? ValueAnimator.INFINITE : 0);
                animation.start();
            }
            invalidate();
        }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); play(); }
        @Override protected void onDetachedFromWindow() { animation.cancel(); super.onDetachedFromWindow(); }
        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (!isShown()) animation.cancel();
            else if (!animation.isRunning()) play();
        }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (animation == null) return;
            if (visibility != VISIBLE) animation.cancel();
            else if (!animation.isRunning()) play();
        }

        @Override protected void onDraw(Canvas c) {
            int color = state == State.ERROR ? error : state == State.PAUSED ? secondary : accent;
            c.save();
            c.translate(getWidth() / 2f, getHeight() / 2f);
            float scale = getWidth() / 124f;
            c.scale(scale, scale);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(Theme.multAlpha(color, .095f));
            c.drawCircle(0, 0, 47, ink);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(4);
            c.drawCircle(0, 0, 53, ink);
            ink.setColor(color);
            boolean running = state == State.DOWNLOADING || state == State.PAUSED;
            if (running) c.drawArc(-53,-53,53,53,-90,360 * progress,false,ink);
            else if (state == State.CHECKING || state == State.VERIFYING) {
                for (int i = 0; i < 3; i++) c.drawArc(-53,-53,53,53,phase * 360 + 120*i,65,false,ink);
            } else if (state == State.READY) c.drawArc(-53,-53,53,53,-90,phase*360,false,ink);
            float t = state == State.READY ? phase : 0;
            if (state == State.ERROR) c.rotate(-18 * (float)Math.sin(phase * Math.PI * 2) * (1-phase));
            if (state == State.CHECKING) c.rotate(-360 * phase);
            if (state == State.AVAILABLE) c.scale(.65f + phase * .35f,.65f + phase * .35f);
            y.rewind();
            y.moveTo(-18, -18 + t * 20);
            y.lineTo(-5*t, 2 + t * 12);
            y.lineTo(18, -18 + t * 5);
            y.moveTo(-5*t, 2 + t * 12);
            y.lineTo(-5*t, 22 - t * 8);
            ink.setStrokeWidth(9);
            if (running) {
                ink.setColor(Theme.multAlpha(color, .2f));
                c.drawPath(y, ink);
                c.clipRect(-40, 27 - 54 * progress, 40, 40);
                ink.setColor(color);
            }
            c.drawPath(y, ink);
            c.restore();
        }
    }
}
