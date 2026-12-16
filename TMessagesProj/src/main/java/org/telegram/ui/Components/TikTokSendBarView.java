package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;

import java.util.Locale;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/**
 * Compact floating pill bar shown above the chat composer whenever a TikTok video/photo URL is detected.
 * Allows 1-tap "Send as media" conversion with smooth inline download progress & cancel button.
 */
public final class TikTokSendBarView extends FrameLayout {
    public interface Listener {
        void onSendAsMedia();
        void onCancelLoading();
        void onDismissBar();
    }

    private final Theme.ResourcesProvider resourcesProvider;
    private final Listener listener;
    private final View progressFill;
    private final TextView statusText;
    private final TextView actionButton;
    private final TextView dismissButton;

    private boolean loading;
    private float progressFraction;

    public TikTokSendBarView(Context context, Theme.ResourcesProvider resourcesProvider, Listener listener) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.listener = listener;
        setVisibility(GONE);
        setClipToOutline(true);
        setElevation(dp(4));

        int bg = Theme.getColor(Theme.key_chat_messagePanelBackground, resourcesProvider);
        int textCol = Theme.getColor(Theme.key_chat_messagePanelText, resourcesProvider);
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider);
        int stroke = ColorUtils.setAlphaComponent(textCol, 28);

        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(ColorUtils.setAlphaComponent(bg, 245));
        pillBg.setCornerRadius(dpf2(20));
        pillBg.setStroke(Math.max(1, dp(0.75f)), stroke);
        setBackground(pillBg);

        // Subtle horizontal progress wash behind content
        progressFill = new View(context);
        progressFill.setBackgroundColor(ColorUtils.setAlphaComponent(accent, 36));
        progressFill.setVisibility(GONE);
        addView(progressFill, new LayoutParams(0, LayoutParams.MATCH_PARENT, Gravity.START));

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(6), dp(8), dp(6));

        // Crisp TikTok music-note emblem badge
        View badge = new TikTokBadgeView(context, accent);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(26), dp(26));
        bLp.rightMargin = dp(9);
        row.addView(badge, bLp);

        statusText = new TextView(context);
        statusText.setTextSize(13.5f);
        statusText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        statusText.setTextColor(textCol);
        statusText.setSingleLine(true);
        statusText.setEllipsize(TextUtils.TruncateAt.END);
        statusText.setText(tr("Посилання TikTok", "Ссылка TikTok", "TikTok link"));
        row.addView(statusText, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        actionButton = new TextView(context);
        actionButton.setTextSize(13f);
        actionButton.setTypeface(Typeface.DEFAULT_BOLD);
        actionButton.setTextColor(Color.WHITE);
        actionButton.setGravity(Gravity.CENTER);
        actionButton.setPadding(dp(12), dp(6), dp(12), dp(6));
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(accent);
        btnBg.setCornerRadius(dpf2(14));
        actionButton.setBackground(btnBg);
        actionButton.setText(tr("Надіслати як медіа", "Отправить как медиа", "Send as media"));
        actionButton.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (listener == null) return;
            if (loading) listener.onCancelLoading();
            else listener.onSendAsMedia();
        });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(30));
        aLp.leftMargin = dp(8);
        row.addView(actionButton, aLp);

        dismissButton = new TextView(context);
        dismissButton.setText("✕");
        dismissButton.setTextSize(14f);
        dismissButton.setTextColor(ColorUtils.setAlphaComponent(textCol, 145));
        dismissButton.setGravity(Gravity.CENTER);
        dismissButton.setOnClickListener(v -> {
            if (listener != null) listener.onDismissBar();
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        dLp.leftMargin = dp(4);
        row.addView(dismissButton, dLp);

        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void showReady() {
        loading = false;
        progressFraction = 0f;
        progressFill.setVisibility(GONE);
        statusText.setText(tr("Посилання TikTok", "Ссылка TikTok", "TikTok link"));
        actionButton.setText(tr("Надіслати як медіа", "Отправить как медиа", "Send as media"));
        dismissButton.setVisibility(VISIBLE);
        animate().cancel();
        if (getVisibility() != VISIBLE) {
            setVisibility(VISIBLE);
            setAlpha(0f);
            setScaleY(0.92f);
            animate().alpha(1f).scaleY(1f).setDuration(180).start();
        } else {
            setAlpha(1f);
            setScaleY(1f);
        }
    }

    public void showResolving() {
        loading = true;
        progressFraction = 0.12f;
        progressFill.setVisibility(VISIBLE);
        updateProgressFillWidth();
        statusText.setText(tr("Отримання медіа…", "Получение медиа…", "Resolving TikTok…"));
        actionButton.setText(tr("Скасувати", "Отмена", "Cancel"));
        dismissButton.setVisibility(GONE);
        animate().cancel();
        setAlpha(1f);
        setScaleY(1f);
        if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
    }

    public void showProgress(float fraction, int completed, int total) {
        loading = true;
        progressFraction = Math.max(0.12f, Math.min(1f, fraction));
        progressFill.setVisibility(VISIBLE);
        updateProgressFillWidth();
        if (total > 1) {
            statusText.setText(tr("Фото ", "Фото ", "Photos ") + completed + "/" + total + "…");
        } else {
            int pct = Math.round(fraction * 100f);
            statusText.setText(tr("Завантаження… ", "Загрузка… ", "Downloading… ") + pct + "%");
        }
        actionButton.setText(tr("Скасувати", "Отмена", "Cancel"));
        dismissButton.setVisibility(GONE);
    }

    public void hideBar() {
        loading = false;
        animate().cancel();
        if (getVisibility() == GONE) return;
        animate().alpha(0f).setDuration(140).withEndAction(() -> setVisibility(GONE)).start();
    }

    public boolean isLoading() {
        return loading;
    }

    private void updateProgressFillWidth() {
        int w = getWidth();
        if (w <= 0) return;
        LayoutParams lp = (LayoutParams) progressFill.getLayoutParams();
        int target = Math.round(w * progressFraction);
        if (Math.abs(lp.width - target) >= 2) {
            lp.width = target;
            progressFill.setLayoutParams(lp);
        }
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (loading) updateProgressFillWidth();
    }

    public static String tr(String uk, String ru, String en) {
        Locale locale = LocaleController.getInstance().getCurrentLocale();
        String lang = locale == null ? "" : locale.getLanguage();
        if ("uk".equals(lang)) return uk;
        if ("ru".equals(lang)) return ru;
        return en;
    }

    public static String sendAsMediaMenuTitle() {
        return tr("Надіслати як медіа (TikTok)", "Отправить как медиа (TikTok)", "Send as media (TikTok)");
    }

    public static String resolveFailedHint() {
        return tr("Не вдалося завантажити TikTok — можна надіслати посиланням",
                "Не удалось загрузить TikTok — можно отправить ссылкой",
                "Couldn't load TikTok media — you can still send as a link");
    }

    public static String mediaRestrictedHint() {
        return tr("У цьому чаті заборонено надсилати медіа",
                "В этом чате запрещено отправлять медиа",
                "Sending media is not allowed in this chat");
    }

    private static final class TikTokBadgeView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint notePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        TikTokBadgeView(Context c, int accent) {
            super(c);
            bgPaint.setColor(ColorUtils.setAlphaComponent(accent, 34));
            notePaint.setColor(accent);
            notePaint.setStrokeCap(Paint.Cap.ROUND);
            notePaint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float r = Math.min(w, h) * 0.5f;
            canvas.drawCircle(w * 0.5f, h * 0.5f, r, bgPaint);

            // Stylized musical note silhouette
            notePaint.setStyle(Paint.Style.STROKE);
            notePaint.setStrokeWidth(dp(2));
            float cx = w * 0.52f, cy = h * 0.5f;
            canvas.drawLine(cx, cy + dp(4), cx, cy - dp(5), notePaint);
            canvas.drawLine(cx, cy - dp(5), cx + dp(4.5f), cy - dp(3), notePaint);
            notePaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx - dp(2.2f), cy + dp(4.2f), dp(2.7f), notePaint);
        }
    }
}
