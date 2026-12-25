package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

/**
 * Modern, beautiful Gemini API Key input BottomSheet.
 * Includes direct Paste from clipboard, Cancel, Save buttons,
 * and a direct link to Google AI Studio.
 */
public class YumiApiKeyBottomSheet extends BottomSheet {

    public interface OnKeySavedListener {
        void onKeySaved(String key);
    }

    private final EditText inputField;

    public YumiApiKeyBottomSheet(Context context, String currentKey, OnKeySavedListener listener) {
        this(context, currentKey, null, listener);
    }

    public YumiApiKeyBottomSheet(Context context, String currentKey,
                                 Theme.ResourcesProvider provider, OnKeySavedListener listener) {
        super(context, true, provider);
        final boolean tide = provider instanceof org.telegram.ui.Components.yumior.YumiorControls;
        final int accent = Theme.getColor(tide ? Theme.key_dialogTextBlue2 : Theme.key_featuredStickers_addButton, provider);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(20));
        root.setBackgroundColor(Theme.getColor(Theme.key_dialogBackground, provider));

        // Top drag pill
        View pill = new View(context);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setCornerRadius(dp(3));
        pillBg.setColor(Theme.getColor(Theme.key_sheet_scrollUp, provider));
        pill.setBackground(pillBg);
        root.addView(pill, LayoutHelper.createLinear(36, 4, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 14));

        // Title
        TextView titleView = new TextView(context);
        titleView.setText("🔑 " + YumiLocale.getString(R.string.YumiAiApiKeyTitle));
        titleView.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 20);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        titleView.setGravity(Gravity.CENTER);
        root.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 6));

        // Subtitle
        TextView descView = new TextView(context);
        descView.setText(YumiLocale.getString(R.string.YumiAiApiKeyDescription));
        descView.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 13);
        descView.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, provider));
        descView.setGravity(Gravity.CENTER);
        root.addView(descView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 16));

        // Input container with Paste button
        LinearLayout inputContainer = new LinearLayout(context);
        inputContainer.setOrientation(tide ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        inputContainer.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setCornerRadius(dp(12));
        inputBg.setColor(Theme.getColor(Theme.key_windowBackgroundGray, provider));
        inputBg.setStroke(dp(1), Theme.getColor(tide ? Theme.key_dialogRadioBackground : Theme.key_divider, provider));
        inputContainer.setBackground(inputBg);
        inputContainer.setPadding(dp(14), dp(4), dp(6), dp(4));

        inputField = new EditText(context);
        inputField.setHint("AIzaSy...");
        inputField.setText(currentKey != null ? currentKey : "");
        inputField.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 15);
        inputField.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        inputField.setHintTextColor(Theme.getColor(Theme.key_dialogTextGray2, provider));
        inputField.setBackground(null);
        inputField.setSingleLine(true);
        inputField.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (tide) {
            inputField.setMinimumHeight(dp(48));
            inputContainer.addView(inputField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        } else {
            inputContainer.addView(inputField, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1.0f));
        }

        LinearLayout keyActions = inputContainer;
        if (tide) {
            keyActions = new LinearLayout(context);
            keyActions.setOrientation(LinearLayout.HORIZONTAL);
            keyActions.setGravity(Gravity.CENTER_VERTICAL);
            inputContainer.addView(keyActions, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }

        TextView visibilityButton = new TextView(context);
        visibilityButton.setText(YumiLocale.getString(R.string.YumiRevealSecret));
        visibilityButton.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 12);
        visibilityButton.setTypeface(AndroidUtilities.bold());
        visibilityButton.setTextColor(accent);
        visibilityButton.setPadding(dp(6), dp(8), dp(6), dp(8));
        visibilityButton.setOnClickListener(v -> {
            int selection = inputField.getSelectionStart();
            boolean reveal = inputField.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod;
            inputField.setTransformationMethod(reveal ? null : android.text.method.PasswordTransformationMethod.getInstance());
            inputField.setSelection(Math.max(0, Math.min(selection, inputField.length())));
            visibilityButton.setText(YumiLocale.getString(reveal ? R.string.YumiConcealSecret : R.string.YumiRevealSecret));
        });
        if (tide) {
            visibilityButton.setMinimumHeight(dp(48));
            visibilityButton.setGravity(Gravity.CENTER);
            keyActions.addView(visibilityButton, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1.0f));
        } else {
            inputContainer.addView(visibilityButton, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        }

        // Paste button
        TextView pasteButton = new TextView(context);
        pasteButton.setText("📋 " + YumiLocale.getString(R.string.YumiPaste));
        pasteButton.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 13);
        pasteButton.setTypeface(AndroidUtilities.bold());
        pasteButton.setTextColor(accent);
        pasteButton.setPadding(dp(6), dp(8), dp(6), dp(8));
        GradientDrawable pasteBg = new GradientDrawable();
        pasteBg.setCornerRadius(dp(8));
        pasteBg.setColor(tide ? Theme.multAlpha(accent, .12f) : accent & 0x1FFFFFFF);
        pasteButton.setBackground(pasteBg);
        pasteButton.setOnClickListener(v -> {
            try {
                ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence clip = cm.getPrimaryClip().getItemAt(0).getText();
                    if (!TextUtils.isEmpty(clip)) {
                        inputField.setText(clip.toString().trim());
                        inputField.setSelection(inputField.getText().length());
                    }
                }
            } catch (Exception ignored) {}
        });
        if (tide) {
            pasteButton.setMinimumHeight(dp(48));
            pasteButton.setGravity(Gravity.CENTER);
            keyActions.addView(pasteButton, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1.0f));
        } else {
            inputContainer.addView(pasteButton, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        }

        root.addView(inputContainer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 16));

        // Direct link to get API Key
        TextView getKeyLink = new TextView(context);
        getKeyLink.setText("🔗 " + YumiLocale.getString(R.string.YumiAiGetFreeKey));
        getKeyLink.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 13);
        getKeyLink.setTextColor(tide ? accent : Theme.getColor(Theme.key_chat_messageLinkIn, provider));
        if (tide) getKeyLink.setMinimumHeight(dp(48));
        getKeyLink.setGravity(Gravity.CENTER);
        getKeyLink.setPadding(0, dp(4), 0, dp(16));
        getKeyLink.setOnClickListener(v -> {
            try {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"));
                context.startActivity(browserIntent);
            } catch (Exception ignored) {}
        });
        root.addView(getKeyLink, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        // Bottom action buttons: Cancel and Save
        LinearLayout buttonsRow = new LinearLayout(context);
        buttonsRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancelBtn = new TextView(context);
        cancelBtn.setText(YumiLocale.getString(R.string.Cancel));
        cancelBtn.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 15);
        cancelBtn.setTypeface(AndroidUtilities.bold());
        cancelBtn.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        cancelBtn.setGravity(Gravity.CENTER);
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setCornerRadius(dp(10));
        cancelBg.setColor(Theme.getColor(Theme.key_windowBackgroundGray, provider));
        cancelBtn.setBackground(cancelBg);
        cancelBtn.setPadding(0, dp(12), 0, dp(12));
        if (tide) cancelBtn.setMinimumHeight(dp(48));
        cancelBtn.setOnClickListener(v -> dismiss());
        buttonsRow.addView(cancelBtn, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1.0f, 0, 0, 8, 0));

        TextView saveBtn = new TextView(context);
        saveBtn.setText(YumiLocale.getString(R.string.Save));
        saveBtn.setTextSize(tide ? TypedValue.COMPLEX_UNIT_SP : TypedValue.COMPLEX_UNIT_DIP, 15);
        saveBtn.setTypeface(AndroidUtilities.bold());
        saveBtn.setTextColor(tide ? org.telegram.ui.Components.yumior.YumiorTokens.ensure(Color.WHITE, accent, 4.5) : Color.WHITE);
        saveBtn.setGravity(Gravity.CENTER);
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setCornerRadius(dp(10));
        saveBg.setColor(accent);
        saveBtn.setBackground(saveBg);
        saveBtn.setPadding(0, dp(12), 0, dp(12));
        if (tide) saveBtn.setMinimumHeight(dp(48));
        saveBtn.setOnClickListener(v -> {
            String key = inputField.getText().toString().trim();
            if (!YumiConfig.setAiApiKey(key)) {
                android.widget.Toast.makeText(context,
                        YumiLocale.getString(R.string.YumiAiKeySecureStorageError), android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            if (listener != null) {
                listener.onKeySaved(key);
            }
            dismiss();
        });
        buttonsRow.addView(saveBtn, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1.0f, 8, 0, 0, 0));

        root.addView(buttonsRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        setCustomView(root);
    }
}
