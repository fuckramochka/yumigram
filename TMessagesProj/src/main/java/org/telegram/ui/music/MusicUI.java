package org.telegram.ui.music;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import org.telegram.messenger.LocaleController;
import static org.telegram.messenger.AndroidUtilities.dp;

final class MusicUI {
    static String tr(String ru, String en) {
        java.util.Locale locale = LocaleController.getInstance().getCurrentLocale();
        return locale != null && "ru".equals(locale.getLanguage()) ? ru : en;
    }

    static GradientDrawable rounded(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    static TextView label(Context c, String text, int size, int color) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    static LinearLayout row(Context c) {
        LinearLayout v = new LinearLayout(c);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    static void weight(LinearLayout row, View child) {
        row.addView(child, new LinearLayout.LayoutParams(0, -1, 1));
    }

    static void action(View v, Runnable run) {
        v.setOnClickListener(button -> {
            button.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            run.run();
        });
    }
}
