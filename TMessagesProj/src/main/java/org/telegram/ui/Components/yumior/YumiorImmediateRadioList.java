package org.telegram.ui.Components.yumior;

import android.content.Context;
import android.text.Layout;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;

import org.telegram.ui.ActionBar.Theme;

import java.util.function.IntConsumer;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Native immediate-selection rows for an already scrollable dialog.
 * The displayed check belongs only to the supplied, committed choice. A tap
 * requests the original option ID; the caller owns acceptance and dismissal.
 */
public final class YumiorImmediateRadioList {
    private YumiorImmediateRadioList() {}

    static boolean isCheckedOption(int option, int checkedIndex, int count) {
        return option >= 0 && option < count && checkedIndex >= 0 && checkedIndex < count
                && option == checkedIndex;
    }

    public static View create(Context context, Theme.ResourcesProvider provider, CharSequence[] labels,
                              int checkedIndex, IntConsumer onSelected) {
        final YumiorTokens tokens = YumiorTokens.resolve(provider);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(YumiorTokens.EDGE_DP), 0, dp(YumiorTokens.EDGE_DP), dp(4));
        final boolean rtl = YumiorStyle.isRtl(root);
        for (int i = 0; i < labels.length; i++) {
            if (labels[i] == null) continue; // keep the original indexed option semantics
            final int option = i;
            final boolean checked = isCheckedOption(option, checkedIndex, labels.length);
            RadioButton row = new RadioButton(context) {
                // Do not show an accepted selection before the actual setting
                // route has accepted it (e.g. a native hardware preset).
                @Override public void toggle() {}
            };
            final int fill = checked ? YumiorTokens.mix(tokens.rowSurface, tokens.accent, .10) : tokens.surface;
            final int ink = YumiorTokens.ensure(tokens.ink, fill, 4.5);
            final int outline = YumiorTokens.ensure(tokens.accent, fill, 3);
            YumiorStyle.text(row, YumiorTokens.LABEL_SP, ink, true);
            row.setText(labels[option]);
            row.setSingleLine(false);
            row.setMaxLines(Integer.MAX_VALUE);
            row.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
            row.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
            row.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            row.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
            row.setGravity(Gravity.CENTER_VERTICAL | (rtl ? Gravity.RIGHT : Gravity.LEFT));
            row.setMinHeight(dp(YumiorTokens.MIN_TARGET_DP));
            row.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
            row.setFocusable(true);
            row.setChecked(checked);
            row.setBackground(YumiorStyle.choiceBackground(fill, ink, outline, checked));
            row.setPadding(dp(8), dp(10), dp(8), dp(10));
            YumiorFormControls.radioIndicator(row, outline, YumiorTokens.ensure(tokens.controlOutline, fill, 3), rtl);
            row.setOnClickListener(v -> onSelected.accept(option));
            root.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        return root;
    }
}
