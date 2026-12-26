package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.text.TextUtils;
import android.text.StaticLayout;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.yumigram.util.YumiLocale;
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
    private final TextView title, subtitle;
    private final TransferDetail detail;
    private final LinearLayout statusCard, headerRow, labels;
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
        statusCard.setOrientation(VERTICAL);
        statusCard.setGravity(Gravity.TOP);
        headerRow = new LinearLayout(context);
        headerRow.setOrientation(HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        statusCard.setPaddingRelative(dp(12), dp(12), dp(12), dp(12));
        icon = new ImageView(context);
        icon.setImageResource(R.drawable.yumior_tide_update);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(4), dp(4), dp(4), dp(4));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        headerRow.addView(icon, dp(32), dp(32));

        labels = new LinearLayout(context);
        labels.setOrientation(VERTICAL);
        title = label(labels);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        subtitle = label(labels);
        headerRow.addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        statusCard.addView(headerRow, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        // Full-width metadata below the identity row: the icon must not steal
        // text width from wrapped bytes/rate/ETA at large accessibility sizes.
        detail = new TransferDetail(context);
        detail.setGravity(Gravity.START | Gravity.TOP);
        detail.setPadding(0, dp(6), 0, 0);
        detail.setMinLines(2);
        detail.setFontFeatureSettings("tnum");
        statusCard.addView(detail, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        detail.setVisibility(GONE);
        track = new TransferTrack(context);
        track.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams trackParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(4));
        trackParams.topMargin = dp(6);
        statusCard.addView(track, trackParams);
        track.setVisibility(GONE);
        addView(statusCard, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        updateColors();
    }

    @Override public void updateColors() {
        tokens = YumiorTokens.resolve(provider);
        boolean rtl = YumiorStyle.isRtl(this);
        // Telegram mirrors locale layouts manually even on installs with
        // framework RTL disabled. Keep explicit order/padding, not START alone.
        statusCard.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        headerRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        int iconIndex = rtl ? 1 : 0;
        if (headerRow.indexOfChild(icon) != iconIndex) {
            android.view.ViewGroup.LayoutParams params = icon.getLayoutParams();
            headerRow.removeView(icon);
            headerRow.addView(icon, iconIndex, params);
        }
        labels.setPadding(rtl ? 0 : dp(10), 0, rtl ? dp(10) : 0, 0);
        int gravity = (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP;
        for (TextView text : new TextView[]{title, subtitle, detail}) {
            text.setGravity(gravity);
            text.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
        }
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
        boolean stateChanged = this.state != state;
        this.state = state;
        if (!TextUtils.equals(title.getText(), heading)) title.setText(heading);
        if (!TextUtils.equals(subtitle.getText(), version)) subtitle.setText(version);
        if (stateChanged) updateStateInk();
        progress(info, percent);
    }

    void progress(String info, int percent) {
        boolean transfer = state == State.DOWNLOADING || state == State.PAUSED
                || state == State.VERIFYING || state == State.ERROR && info != null;
        // Verification is still part of the transfer. Keep the geometry
        // without implying a percentage or an extra status sentence.
        detail.setVisibility(transfer ? VISIBLE : GONE);
        String message = transfer && state != State.VERIFYING && info != null ? info : "";
        if (!TextUtils.equals(detail.getText(), message)) detail.setText(message);
        // Unknown lengths are not 0%. Keep the rail's geometry reserved during
        // transfer but never draw an invented fill or spin a decorative logo.
        int shownPercent = state == State.VERIFYING ? -1 : percent;
        track.setVisibility(!transfer ? GONE : shownPercent >= 0 ? VISIBLE : INVISIBLE);
        track.setPercent(shownPercent);
    }

    /**
     * Reserve the actual localized transfer-label shapes once per measured
     * width and text size, not a fixed pixel box. The updater accepts up to
     * 2 GiB; its elapsed-time denominator is at least one second and ETA is
     * clamped to an int before formatting. The exemplars below are measurements
     * only, never bound to a TextView as data or exposed to accessibility.
     * Unexpected longer real labels still expand naturally rather than clip.
     */
    private static final class TransferDetail extends TextView {
        private int reserveWidth = -1, reserveHeight;
        private float reserveTextSize = -1;
        private java.util.Locale reserveLocale;
        private String reserveLanguage;
        private boolean reserveRtl;
        private android.graphics.Typeface reserveTypeface;

        TransferDetail(Context context) { super(context); }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            int width = Math.max(1, getMeasuredWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight());
            float size = getPaint().getTextSize();
            java.util.Locale locale = java.util.Locale.getDefault();
            // The app language can change independently of the system locale.
            String language = YumiLocale.getString(R.string.YumiUpdatePreparingDownload);
            boolean rtl = YumiorStyle.isRtl(this);
            android.graphics.Typeface typeface = getTypeface();
            if (width != reserveWidth || size != reserveTextSize || !locale.equals(reserveLocale)
                    || !TextUtils.equals(language, reserveLanguage) || rtl != reserveRtl
                    || !java.util.Objects.equals(typeface, reserveTypeface)) {
                reserveWidth = width;
                reserveTextSize = size;
                reserveLocale = locale;
                reserveLanguage = language;
                reserveRtl = rtl;
                reserveTypeface = typeface;
                reserveHeight = 0;
                for (String candidate : transferLayoutSamples()) {
                    StaticLayout layout = StaticLayout.Builder.obtain(candidate, 0, candidate.length(), getPaint(), width)
                            .setTextDirection(rtl
                                    ? android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL
                                    : android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR)
                            .setIncludePad(getIncludeFontPadding())
                            .setLineSpacing(getLineSpacingExtra(), getLineSpacingMultiplier())
                            .setBreakStrategy(getBreakStrategy())
                            .setHyphenationFrequency(getHyphenationFrequency()).build();
                    reserveHeight = Math.max(reserveHeight, layout.getHeight());
                }
                reserveHeight += getCompoundPaddingTop() + getCompoundPaddingBottom();
            }
            int height = Math.max(getMeasuredHeight(), reserveHeight);
            setMeasuredDimension(getMeasuredWidth(), resolveSize(height, heightSpec));
        }
    }

    /** Measuring examples, not simulated progress. Bound strings use the same
     * localized byte/rate/duration formatters as the visible update page. */
    private static String[] transferLayoutSamples() {
        String[] bytes = {
                AndroidUtilities.formatFileSize(888L),
                AndroidUtilities.formatFileSize(1024L * 1024 - 1),
                AndroidUtilities.formatFileSize(1000L * 1024 * 1024 - 1),
                AndroidUtilities.formatFileSize(2147483648L)
        };
        String slow = LocaleController.formatDuration(Integer.MAX_VALUE);
        String allUnits = LocaleController.formatDuration((Integer.MAX_VALUE / 3600 - 1) * 3600 + 3599);
        String second = YumiLocale.getString(R.string.YumiUpdateSeconds);
        java.util.ArrayList<String> examples = new java.util.ArrayList<>();
        examples.add(YumiLocale.getString(R.string.YumiUpdatePreparingDownload));
        // Each unit can wrap differently. The longest ETA contains all
        // duration units, and both formatter extrema cover plural variants.
        for (String amount : bytes) {
            for (String rate : bytes) {
                String prefix = "100% · " + amount + " / " + amount + " · " + rate + "/" + second + " · ≈ ";
                examples.add(prefix + slow);
                examples.add(prefix + allUnits);
            }
        }
        return examples.toArray(new String[0]);
    }

    private static final class TransferTrack extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int outline, accent;
        private int percent = -1;
        TransferTrack(Context context) { super(context); }
        void setColors(int outline, int accent) {
            if (this.outline == outline && this.accent == accent) return;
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
