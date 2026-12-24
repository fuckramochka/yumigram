package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;


import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

public class ProfileBalanceView extends ProfileMusicView {
    private final Drawable gramIcon;
    private final Drawable gramColorIcon;
    private Text label;
    private Text amount;
    private String formattedBalance = "0";
    private boolean profileV2Layout;
    private float profileV2NaturalContentWidth;
    private final Paint chevronPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path chevron = new Path();
    private float ejectProgress;
    private final DecimalFormat balanceFormat = new DecimalFormat("#,##0.##", new DecimalFormatSymbols(LocaleController.getInstance().getSystemDefaultLocale()));

    public ProfileBalanceView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context, resourcesProvider);
        gramIcon = context.getResources().getDrawable(R.drawable.profile_balance_gram).mutate();
        gramColorIcon = context.getResources().getDrawable(R.drawable.profile_balance_gram_color).mutate();
        label = new Text(getString(R.string.StarsBalance) + ":", 11);
        chevronPaint.setStyle(Paint.Style.STROKE);
        chevronPaint.setStrokeCap(Paint.Cap.ROUND);
        chevronPaint.setStrokeJoin(Paint.Join.ROUND);
        chevronPaint.setStrokeWidth(dpf2(1.16f));
        chevron.moveTo(0, -dpf2(3.33f));
        chevron.lineTo(dpf2(3.16f), 0);
        chevron.lineTo(0, dpf2(3.33f));
        setBalance(0);
    }

    public void setBalance(long nanograms) {
        final BigDecimal amount = BigDecimal.valueOf(nanograms, 9).setScale(2, RoundingMode.DOWN).stripTrailingZeros();
        formattedBalance = balanceFormat.format(amount);
        updateBalanceText();
        setContentDescription(getString(R.string.StarsBalance) + ": " + formattedBalance);
        invalidate();
    }

    @Override
    public void setProfileV2(boolean enabled) {
        super.setProfileV2(enabled);
        if (profileV2Layout != enabled) {
            profileV2Layout = enabled;
            updateBalanceText();
        }
    }

    private void updateBalanceText() {
        final int textSize = profileV2Layout ? 12 : 11;
        label = new Text(getString(R.string.StarsBalance) + ":", textSize,
                profileV2Layout ? AndroidUtilities.regular() : null);
        SpannableString amountText = new SpannableString(formattedBalance);
        final int separator = formattedBalance.indexOf(balanceFormat.getDecimalFormatSymbols().getDecimalSeparator());
        if (profileV2Layout && separator >= 0 && separator + 1 < formattedBalance.length()) {
            amountText.setSpan(new RelativeSizeSpan(.75f), separator, formattedBalance.length(), 0);
        }
        amount = new Text(amountText, textSize, AndroidUtilities.bold());
    }

    @Override
    protected float getPillWidth(float maxWidth) {
        final float inset = dp(profileV2Layout ? 24 : 16);
        return Math.min(Math.max(0, maxWidth), inset + getContentWidth(Math.max(0, maxWidth - inset)));
    }

    @Override
    protected float getProfileV2ContentInset() {
        return dp(12);
    }

    @Override
    protected float getProfileV2ContentScale(float availableWidth) {
        if (!profileV2Layout || profileV2NaturalContentWidth <= 0f) return 1f;
        return Math.min(1f, availableWidth / profileV2NaturalContentWidth);
    }

    /** Pushes the content up out of the pill, as if the wallet card is being ejected from it. */
    public void setEjectProgress(float progress) {
        if (ejectProgress == progress) return;
        ejectProgress = progress;
        invalidate();
    }

    @Override
    protected float getContentWidth(float maxWidth) {
        label.ellipsize(-1);
        amount.ellipsize(-1);
        final int iconSize = profileV2Layout ? 14 : 13;
        final int iconGap = profileV2Layout ? 4 : 2;
        final int trailingWidth = profileV2Layout ? 10 : 8;
        if (profileV2Layout) {
            profileV2NaturalContentWidth = label.getWidth() + dp(4 + iconSize + iconGap + trailingWidth) + amount.getWidth();
            return profileV2NaturalContentWidth;
        }
        final float available = Math.max(0, maxWidth - dp(4 + iconSize + iconGap + trailingWidth));
        // Prefer the numeric balance when a translation or a large amount needs more room.
        label.ellipsize(Math.max(0, available - amount.getWidth()));
        amount.ellipsize(Math.max(0, available - label.getWidth()));
        return label.getWidth() + dp(4 + iconSize + iconGap + trailingWidth) + amount.getWidth();
    }

    @Override
    protected void drawContent(Canvas canvas, float alpha) {
        final float cy = getHeight() / 2f;
        canvas.translate(0, -dp(20) * ejectProgress);
        label.draw(canvas, 0, cy, textColor, (profileV2Layout ? 1f : 0.85f) * alpha);
        canvas.translate(label.getWidth() + dp(4), 0);
        final Drawable icon = hasProfileColor ? gramColorIcon : gramIcon;
        final int size = dp(profileV2Layout ? 14 : 13);
        icon.setBounds(0, (int) cy - size / 2, size, (int) cy - size / 2 + size);
        icon.setAlpha((int) (255 * alpha));
        icon.draw(canvas);
        canvas.translate(size + dp(profileV2Layout ? 4 : 2), 0);
        amount.draw(canvas, 0, cy, textColor, alpha);
        canvas.translate(amount.getWidth() + dpf2(profileV2Layout ? 4f : 4.8f), cy);
        chevronPaint.setColor(Theme.multAlpha(textColor, (profileV2Layout ? 1f : 0.85f) * alpha));
        canvas.drawPath(chevron, chevronPaint);
    }
}
