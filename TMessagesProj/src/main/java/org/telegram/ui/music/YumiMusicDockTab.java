package org.telegram.ui.music;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

/** One focus target for the existing player shortcut, including its icon and caption. */
final class YumiMusicDockTab extends LinearLayout {
    private static final int IDLE_LABEL_ALPHA = 195;

    private final TextView label;
    private final int ink;

    YumiMusicDockTab(Context context, TextView label, int ink, Drawable icon, int iconSize, int captionGap) {
        super(context);
        this.label = label;
        this.ink = ink;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setContentDescription(label.getText());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setFocusable(true);

        ImageView image = new ImageView(context);
        image.setImageDrawable(icon);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(image, iconSize, iconSize);

        label.setGravity(Gravity.CENTER);
        label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        label.setTextColor(ColorUtils.setAlphaComponent(ink, IDLE_LABEL_ALPHA));
        LayoutParams caption = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        caption.topMargin = captionGap;
        addView(label, caption);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    void setPanelSelected(boolean selected) {
        if (isSelected() == selected) return;
        setSelected(selected);
        label.setTextColor(ColorUtils.setAlphaComponent(ink, selected ? 255 : IDLE_LABEL_ALPHA));
    }
}
