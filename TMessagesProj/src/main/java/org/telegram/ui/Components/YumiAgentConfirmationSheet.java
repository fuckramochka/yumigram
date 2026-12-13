package org.telegram.ui.Components;

import android.content.Context;
import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

/** Consistent Telegram-themed confirmation surface for AI-initiated actions. */
public final class YumiAgentConfirmationSheet {
    private YumiAgentConfirmationSheet() {}

    public static void show(Context context, String title, String message, String cancelLabel, String confirmLabel,
                            boolean destructive, Runnable onCancel, Runnable onConfirm) {
        showForAccount(context, UserConfig.selectedAccount, title, message, cancelLabel, confirmLabel,
                destructive, onCancel, onConfirm);
    }

    public static void showForAccount(Context context, int expectedAccount, String title, String message,
                                      String cancelLabel, String confirmLabel, boolean destructive,
                                      Runnable onCancel, Runnable onConfirm) {
        if (expectedAccount < 0 || expectedAccount >= UserConfig.MAX_ACCOUNT_COUNT) {
            if (onCancel != null) onCancel.run();
            return;
        }
        showForAccount(context, expectedAccount, UserConfig.getInstance(expectedAccount).getClientUserId(),
                title, message, cancelLabel, confirmLabel, destructive, onCancel, onConfirm);
    }

    public static void showForAccount(Context context, int expectedAccount, long expectedOwner,
                                      String title, String message, String cancelLabel, String confirmLabel,
                                      boolean destructive, Runnable onCancel, Runnable onConfirm) {
        if (context == null || context instanceof Activity && (((Activity) context).isFinishing()
                || ((Activity) context).isDestroyed())
                || expectedAccount < 0 || expectedAccount >= UserConfig.MAX_ACCOUNT_COUNT) {
            if (onCancel != null) onCancel.run();
            return;
        }
        final int account = expectedAccount;
        final long owner = expectedOwner;
        if (owner == 0 || account != UserConfig.selectedAccount
                || owner != UserConfig.getInstance(account).getClientUserId()) {
            if (onCancel != null) onCancel.run();
            return;
        }
        int textColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        int hintColor = Theme.getColor(Theme.key_windowBackgroundWhiteHintText);
        int surfaceColor = Theme.getColor(Theme.key_windowBackgroundWhite);
        int accentColor = Theme.getColor(destructive ? Theme.key_color_red : Theme.key_chat_messagePanelSend);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(4), AndroidUtilities.dp(20), AndroidUtilities.dp(20));

        TextView description = new TextView(context);
        description.setText(message == null ? "" : message);
        description.setTextSize(15);
        description.setTextColor(textColor);
        description.setLineSpacing(AndroidUtilities.dp(3), 1f);
        description.setGravity(Gravity.START);
        description.setPadding(0, 0, AndroidUtilities.dp(4), AndroidUtilities.dp(18));
        ScrollView messageScroll = new ScrollView(context);
        messageScroll.setFillViewport(false);
        messageScroll.setClipToPadding(false);
        messageScroll.addView(description, new ScrollView.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        int maxMessageHeight = Math.min(AndroidUtilities.dp(320), (int) (context.getResources().getDisplayMetrics().heightPixels * .38f));
        content.addView(messageScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, maxMessageHeight));

        TextView confirm = action(context, confirmLabel, 0xffffffff, accentColor);
        content.addView(confirm, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 0, 0, 8));
        TextView cancel = action(context, cancelLabel, textColor, surfaceColor);
        cancel.setTextColor(hintColor);
        content.addView(cancel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 46));

        BottomSheet sheet = new BottomSheet.Builder(context, false)
                .setTitle(title, true)
                .setCustomView(content)
                .create();
        final boolean[] handled = {false};
        sheet.setOnDismissListener(d -> {
            if (!handled[0] && onCancel != null) onCancel.run();
        });
        confirm.setOnClickListener(v -> {
            if (handled[0]) return;
            handled[0] = true;
            confirm.setEnabled(false);
            cancel.setEnabled(false);
            sheet.dismiss();
            if (account != UserConfig.selectedAccount || owner == 0
                    || owner != UserConfig.getInstance(account).getClientUserId()) {
                if (onCancel != null) onCancel.run();
                return;
            }
            if (onConfirm != null) onConfirm.run();
        });
        cancel.setOnClickListener(v -> {
            if (handled[0]) return;
            handled[0] = true;
            confirm.setEnabled(false);
            cancel.setEnabled(false);
            sheet.dismiss();
            if (onCancel != null) onCancel.run();
        });
        // The host can be dismissed while the confirmation view is being assembled.
        // In that case never leave the caller waiting for a result that cannot arrive.
        if (context instanceof Activity && (((Activity) context).isFinishing()
                || ((Activity) context).isDestroyed()) || account != UserConfig.selectedAccount
                || owner != UserConfig.getInstance(account).getClientUserId()) {
            handled[0] = true;
            if (onCancel != null) onCancel.run();
            return;
        }
        try {
            sheet.show();
        } catch (android.view.WindowManager.BadTokenException | IllegalStateException error) {
            handled[0] = true;
            if (onCancel != null) onCancel.run();
        }
    }

    private static TextView action(Context context, String label, int textColor, int backgroundColor) {
        TextView view = new TextView(context);
        view.setText(label == null ? YumiLocale.getString(R.string.Continue) : label);
        view.setTextColor(textColor);
        view.setTextSize(15);
        view.setGravity(Gravity.CENTER);
        int radius = UiStyleManager.getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 16 : UiStyleManager.shapes().buttonRadius;
        view.setBackground(Theme.createSimpleSelectorRoundRectDrawable(
                AndroidUtilities.dp(radius), backgroundColor, Theme.multAlpha(backgroundColor, .82f)));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }
}
