package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Compact, honest update state; no decorative animation or synthetic progress. */
final class UpdateHero extends LinearLayout implements Theme.Colorable {
    enum State { IDLE, CHECKING, AVAILABLE, DOWNLOADING, PAUSED, VERIFYING, READY, ERROR }
    private final TextView title, subtitle, detail;
    private final LinearLayout statusCard, labels;
    private final ImageView icon;
    private final TransferTrack track;
    private final Theme.ResourcesProvider provider;
    private State state = State.IDLE;
    private YumiorTokens tokens;

    UpdateHero(Context context) { this(context, null); }

    UpdateHero(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setOrientation(VERTICAL);
        setPaddingRelative(dp(YumiorTokens.EDGE_DP), 0, dp(YumiorTokens.EDGE_DP), dp(8));
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        statusCard = new LinearLayout(context);
        statusCard.setOrientation(HORIZONTAL);
        statusCard.setGravity(Gravity.CENTER_VERTICAL);
        statusCard.setPaddingRelative(dp(12), dp(12), dp(12), dp(12));
        icon = new ImageView(context);
        icon.setImageResource(R.drawable.yumior_tide_update);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(4), dp(4), dp(4), dp(4));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        statusCard.addView(icon, dp(32), dp(32));

        labels = new LinearLayout(context);
        labels.setOrientation(VERTICAL);
        labels.setPaddingRelative(dp(10), 0, 0, 0);
        title = label(labels);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        subtitle = label(labels);
        detail = label(labels);
        detail.setMinLines(2);
        detail.setVisibility(GONE);
        track = new TransferTrack(context);
        track.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams trackParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(4));
        trackParams.topMargin = dp(6);
        labels.addView(track, trackParams);
        track.setVisibility(GONE);
        statusCard.addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        addView(statusCard, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        updateColors();
    }

    @Override public void updateColors() {
        tokens = YumiorTokens.resolve(provider);
        statusCard.setLayoutDirection(YumiorStyle.isRtl(this) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        statusCard.setBackground(YumiorStyle.rounded(tokens.rowSurface, 16));
        final int mutedInk = YumiorTokens.ensure(tokens.secondaryInk, tokens.rowSurface, 4.5);
        YumiorStyle.text(title, 17, YumiorTokens.ensure(tokens.ink, tokens.rowSurface, 4.5), true);
        YumiorStyle.text(subtitle, 13, mutedInk, false);
        YumiorStyle.text(detail, 13, mutedInk, false);
        updateStateInk();
    }

    private void updateStateInk() {
        int ink = state == State.ERROR ? tokens.error : state == State.PAUSED
                ? tokens.secondaryInk : tokens.accent;
        icon.setColorFilter(YumiorTokens.ensure(ink, tokens.rowSurface, 4.5));
        track.setColors(tokens.controlOutline, YumiorTokens.ensure(tokens.accent, tokens.rowSurface, 3));
    }

    private TextView label(LinearLayout parent) {
        TextView label = new TextView(getContext());
        label.setGravity(Gravity.START);
        label.setPadding(0, dp(2), 0, 0);
        parent.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        return label;
    }

    void bind(State state, String heading, String version, String info, int percent) {
        this.state = state;
        if (!TextUtils.equals(title.getText(), heading)) title.setText(heading);
        if (!TextUtils.equals(subtitle.getText(), version)) subtitle.setText(version);
        updateStateInk();
        progress(info, percent);
    }

    void progress(String info, int percent) {
        boolean transfer = state == State.DOWNLOADING || state == State.PAUSED
                || state == State.ERROR && info != null;
        detail.setVisibility(transfer ? VISIBLE : GONE);
        String message = transfer && info != null ? info : "";
        if (!TextUtils.equals(detail.getText(), message)) detail.setText(message);
        // Unknown lengths are not 0%. Keep the rail's geometry reserved during
        // transfer but never draw an invented fill or spin a decorative logo.
        track.setVisibility(!transfer ? GONE : percent >= 0 ? VISIBLE : INVISIBLE);
        track.setPercent(percent);
    }

    private static final class TransferTrack extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int outline, accent;
        private int percent = -1;
        TransferTrack(Context context) { super(context); }
        void setColors(int outline, int accent) {
            this.outline = outline;
            this.accent = accent;
            invalidate();
        }
        void setPercent(int percent) {
            int next = percent < 0 ? -1 : Math.min(percent, 100);
            if (this.percent == next) return;
            this.percent = next;
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            if (percent < 0 || getWidth() <= 0 || getHeight() <= 0) return;
            float w = getWidth(), h = getHeight(), radius = h / 2f;
            paint.setColor(outline);
            canvas.drawRoundRect(0, 0, w, h, radius, radius, paint);
            if (percent == 0) return;
            float fill = w * percent / 100f;
            paint.setColor(accent);
            boolean rtl = YumiorStyle.isRtl(this);
            canvas.drawRoundRect(rtl ? w - fill : 0, 0, rtl ? w : fill, h,
                    Math.min(radius, fill / 2f), Math.min(radius, fill / 2f), paint);
        }
    }
}
