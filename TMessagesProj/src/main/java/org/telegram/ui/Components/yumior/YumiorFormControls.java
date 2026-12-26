package org.telegram.ui.Components.yumior;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import org.telegram.ui.ActionBar.Theme;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Scoped native form styling; never changes the input type, text, filters or stored values. */
public final class YumiorFormControls {
    private YumiorFormControls() {}

    public static void styleInput(EditText field, YumiorTokens tokens, boolean multiline, boolean technicalLtr) {
        if (tokens == null) return;
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, YumiorTokens.ROW_LABEL_SP);
        field.setTextColor(YumiorTokens.ensure(tokens.ink, tokens.rowSurface, 4.5));
        field.setHintTextColor(YumiorTokens.ensure(tokens.secondaryInk, tokens.rowSurface, 4.5));
        field.setBackground(YumiorStyle.outlinedControlBackground(tokens.rowSurface, tokens.ink, tokens.controlOutline));
        field.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
        field.setPadding(dp(12), dp(10), dp(12), dp(10));
        boolean rtl = YumiorStyle.isRtl(field);
        field.setGravity((technicalLtr || !rtl ? Gravity.LEFT : Gravity.RIGHT)
                | (multiline ? Gravity.TOP : Gravity.CENTER_VERTICAL));
        field.setTextDirection(technicalLtr ? View.TEXT_DIRECTION_LTR
                : rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
    }

    /** Dialog content inset is outside the field, so the background/focus stays coherent. */
    public static View dialogInput(EditText field, Theme.ResourcesProvider provider, boolean multiline, boolean technicalLtr) {
        if (!(provider instanceof YumiorControls)) return field;
        YumiorTokens tokens = ((YumiorControls) provider).getTokens();
        styleInput(field, tokens, multiline, technicalLtr);
        FrameLayout inset = new FrameLayout(field.getContext());
        inset.setPadding(dp(YumiorTokens.EDGE_DP), dp(4), dp(YumiorTokens.EDGE_DP), dp(4));
        inset.addView(field, new FrameLayout.LayoutParams(-1, -2));
        return inset;
    }

    /** Initial binding for an owned native radio row. Telegram's manifest disables
     * framework RTL, so move the actual stateful mark to the physical right when
     * the current locale calls for it. Native checked state and actions stay intact.
     */
    public static void radioIndicator(RadioButton radio, int checkedInk, int uncheckedInk, boolean rtl) {
        ColorStateList tint = new ColorStateList(
                new int[][] {new int[]{android.R.attr.state_checked}, new int[0]},
                new int[]{checkedInk, uncheckedInk});
        radio.setButtonTintList(tint);
        if (rtl && radio.getButtonDrawable() != null) {
            Drawable indicator = radio.getButtonDrawable().mutate();
            radio.setButtonDrawable((Drawable) null);
            indicator.setTintList(tint);
            radio.setCompoundDrawablesWithIntrinsicBounds(null, null, indicator, null);
            radio.setCompoundDrawablePadding(dp(8));
        }
    }

    /** Secondary text actions are flat, full-width rows, not decorative capsules. */
    public static void plainAction(TextView action, YumiorTokens tokens) {
        int ink = YumiorTokens.ensure(tokens.accent, tokens.surface, 4.5);
        YumiorStyle.text(action, YumiorTokens.ROW_LABEL_SP, ink, true);
        action.setTextColor(new ColorStateList(
                new int[][] {new int[]{-android.R.attr.state_enabled}, new int[0]},
                new int[] {tokens.disabledInk, ink}));
        // The sheet root is the resolved solid surface. Use the shared
        // non-tinting press/focus state so exact-threshold text stays legible.
        action.setBackground(actionBackground(tokens.surface,
                YumiorStyle.choiceBackground(tokens.surface, ink, tokens.controlOutline, false)));
        action.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
        action.setPadding(dp(12), dp(8), dp(12), dp(8));
        action.setGravity((YumiorStyle.isRtl(action) ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        action.setFocusable(true);
        bindButtonRole(action);
    }

    /** Primary and secondary form footer actions use stable, non-tinting feedback. */
    public static void footerAction(TextView action, YumiorTokens tokens, boolean primary) {
        int fill = primary ? tokens.accent : tokens.rowSurface;
        int ink = YumiorTokens.ensure(primary ? tokens.onAccent : tokens.ink, fill, 4.5);
        YumiorStyle.text(action, YumiorTokens.ROW_LABEL_SP, ink, true);
        // An inactive Save must not retain the active accent/shaded press state.
        // Use a solid readable disabled label on the neutral footer surface.
        action.setTextColor(new ColorStateList(
                new int[][] {new int[]{-android.R.attr.state_enabled}, new int[0]},
                new int[] {tokens.disabledInk, ink}));
        action.setBackground(actionBackground(tokens.rowSurface,
                YumiorStyle.choiceBackground(fill, ink, tokens.controlOutline, false)));
        action.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));
        action.setPadding(dp(10), dp(10), dp(10), dp(10));
        action.setGravity(Gravity.CENTER);
        action.setFocusable(true);
        bindButtonRole(action);
    }

    private static Drawable actionBackground(int disabledFill, Drawable enabledBackground) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},
                YumiorStyle.rounded(disabledFill, YumiorStyle.CHOICE_RADIUS_DP));
        states.addState(new int[0], enabledBackground);
        return states;
    }

    // Scope to owned plain TextViews. Keep the native action, current label,
    // click listener, enabled state and accessibility click handling untouched.
    private static void bindButtonRole(TextView action) {
        action.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
    }

    public static boolean stackFooter(int widthDp, float fontScale) {
        // Below this width/scale, two longer localized action labels may wrap
        // unpredictably. Keep separate full-width action rows with natural height.
        return widthDp < 360 || !Float.isFinite(fontScale) || fontScale >= 1.25f;
    }
}
