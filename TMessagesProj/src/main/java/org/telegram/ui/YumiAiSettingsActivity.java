package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.ai.YumiLocalAiManager;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.YumiApiKeyBottomSheet;
import org.telegram.ui.Components.YumiWheelPickerDialog;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;
import org.telegram.ui.ActionBar.AlertDialog;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Dedicated settings screen for Yumi AI Agent.
 * Features:
 * - Two explicit native engine choices; selection follows actual committed mode
 * - 3D Wheel Picker dialog for Primary and Fallback model selection
 * - Beautiful Gemini API key sheet with clipboard paste and Get Key shortcut
 * - Full AI Agent permissions & voice transcription
 */
public class YumiAiSettingsActivity extends YumiSettingsPage {

    private static final int ID_AI_OPEN_COPILOT = 1;
    private static final int ID_AI_ENABLED = 2;

    private static final int ID_AI_AGENT_READ_CHAT = 10;
    private static final int ID_AI_AGENT_SEND_MESSAGES = 11;
    private static final int ID_AI_AGENT_SMART_REPLIES = 12;
    private static final int ID_AI_VOICE_TRANSCRIPTION = 13;
    private static final int ID_AI_AGENT_CHANGE_SETTINGS = 14;
    private static final int ID_AI_AGENT_ACCESS_FILES = 15;
    private static final int ID_AI_AGENT_READ_SETTINGS = 16;

    // Keep the historical search fallback ID for the cloud choice; local
    // has a distinct stable identity while the committed engine changes.
    private static final int ID_AI_MODE_TOGGLE = 20;
    private static final int ID_AI_MODE_CLOUD = ID_AI_MODE_TOGGLE;
    private static final int ID_AI_MODE_LOCAL = 27;
    private static final int ID_AI_GET_KEY = 21;
    private static final int ID_AI_API_KEY = 22;
    private static final int ID_AI_PRIMARY_MODEL = 23;
    private static final int ID_AI_FALLBACK_MODEL = 24;
    private static final int ID_AI_LOCAL_MODEL = 25;
    private static final int ID_AI_DOWNLOAD_LOCAL = 26;

    private String downloadStatus = null;

    private void syncModelOperationStatus() {
        YumiLocalAiManager.OperationSnapshot operation = YumiLocalAiManager.getOperationSnapshot();
        if (operation == null) {
            downloadStatus = null;
            return;
        }
        String state = operation.deleting
                ? YumiLocale.getString(R.string.YumiAiRemovingLocalModel)
                : downloadProgressLabel(operation.percent, operation.downloadedBytes, operation.totalBytes);
        downloadStatus = YumiLocalAiManager.getModelInfo(operation.modelId).name + " · " + state;
    }

    private void refreshModelOperationStatus() {
        syncModelOperationStatus();
        updateList();
    }
    private String switchToLocalAfterDownloadModelId = null;
    private long downloadUiGeneration;
    private long settingsOwner;
    private boolean settingsPageDestroyed;
    // UItem compares custom rows by their View identity. Keep this genuine
    // workspace action stable across progress/prefs refills in one page.
    private View agentHeroView;
    private TideAgentHero agentHeroContent;
    private final Runnable modelOperationObserver = () -> {
        if (!canShowDownloadNotice(downloadUiGeneration, currentAccount, settingsOwner)) return;
        refreshModelOperationStatus();
    };

    private AiModal activeAiModal;
    private android.app.Dialog retiringAiDialog;

    /** The AI sheets deliver a chosen value from the real onDismiss event.
     * Keep a separate owner rather than replacing BaseFragment's dismiss listener. */
    private final class AiModal {
        final long generation = downloadUiGeneration;
        final int account = currentAccount;
        final long owner = settingsOwner;
        final android.app.Activity activity = getParentActivity();
        android.app.Dialog dialog;

        boolean isCurrent() {
            return activeAiModal == this && activity != null && activity == getParentActivity()
                    && !isFinished && canShowDownloadNotice(generation, account, owner);
        }

        boolean canChoose() {
            return isCurrent() && dialog != null && dialog.isShowing();
        }

        boolean consumeAlert(AlertDialog source) {
            if (!canChoose() || source != dialog || source.isDismissed()) return false;
            activeAiModal = null;
            retiringAiDialog = source;
            source.dismiss();
            return true;
        }

        boolean consumeSheet() {
            if (!isCurrent() || dialog == null || dialog.isShowing()) return false;
            activeAiModal = null;
            return true;
        }
    }

    private AiModal beginAiModal() {
        if (!canShowDownloadNotice(downloadUiGeneration, currentAccount, settingsOwner) || isFinished) return null;
        // Never stack a new window over a visible or dismissing sheet.
        if (retiringAiDialog != null) {
            if (retiringAiDialog.isShowing()) return null;
            retiringAiDialog = null;
        }
        if (activeAiModal != null && activeAiModal.dialog != null && activeAiModal.dialog.isShowing()) return null;
        AiModal modal = new AiModal();
        activeAiModal = modal;
        return modal;
    }

    private void showAiModal(AiModal modal, android.app.Dialog dialog) {
        if (!modal.isCurrent()) return;
        modal.dialog = dialog;
        // The choice sheet installs its own real dismissal callback only
        // on successful Save/Apply; that path consumes its owner explicitly.
        dialog.setOnDismissListener(dismissed -> {
            if (activeAiModal == modal) activeAiModal = null;
            if (retiringAiDialog == dialog && !dialog.isShowing()) retiringAiDialog = null;
        });
        try {
            dialog.show();
        } catch (RuntimeException error) {
            if (activeAiModal == modal) activeAiModal = null;
            org.telegram.messenger.FileLog.e(error);
        }
    }

    private void closeAiModal() {
        AiModal modal = activeAiModal;
        activeAiModal = null;
        if (modal != null && modal.dialog != null && modal.dialog.isShowing()) {
            retiringAiDialog = modal.dialog;
            modal.dialog.dismiss();
        }
    }

    @Override public void onResume() {
        super.onResume();
        YumiLocalAiManager.addOperationObserver(modelOperationObserver);
        refreshModelOperationStatus();
    }

    @Override public void onPause() {
        YumiLocalAiManager.removeOperationObserver(modelOperationObserver);
        closeAiModal();
        super.onPause();
    }

    private static void setAiModeWithHistory(String mode) {
        String before = YumiLocale.getString(YumiConfig.isLocalAi()
                ? R.string.YumiAiModeLocal : R.string.YumiAiModeCloud);
        YumiConfig.setAiMode(mode);
        String after = YumiLocale.getString("local".equals(mode)
                ? R.string.YumiAiModeLocal : R.string.YumiAiModeCloud);
        YumiSettingsRegistry.recordNamedChange(R.string.YumiAiMode, before, after);
    }

    private static void setAiModelWithHistory(int title, String before, String after,
                                               java.util.function.Consumer<String> setter) {
        setter.accept(after);
        YumiSettingsRegistry.recordNamedChange(title, before, after);
    }

    static int searchItemIdForQuery(String query) {
        for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.search(query)) {
            if (!"ai".equals(entry.section)) continue;
            switch (entry.key) {
                case "ai_enabled": return ID_AI_ENABLED;
                case "ai_read_chat": return ID_AI_AGENT_READ_CHAT;
                case "ai_read_settings": return ID_AI_AGENT_READ_SETTINGS;
                case "ai_send_messages": return ID_AI_AGENT_SEND_MESSAGES;
                case "ai_change_settings": return ID_AI_AGENT_CHANGE_SETTINGS;
                case "ai_access_files": return ID_AI_AGENT_ACCESS_FILES;
                case "ai_smart_replies": return ID_AI_AGENT_SMART_REPLIES;
                case "ai_voice_transcription": return ID_AI_VOICE_TRANSCRIPTION;
            }
        }
        if (YumiSettingsRegistry.matches(query, "ai assistant agent api key gemini developer token ключ api ключ токен")) return ID_AI_API_KEY;
        if (YumiSettingsRegistry.matches(query, "ai assistant agent fallback model backup secondary запасная резервная резервний запасна модель")) return ID_AI_FALLBACK_MODEL;
        if (YumiSettingsRegistry.matches(query, "ai assistant agent local model offline локальная локальна офлайн модель")) return ID_AI_LOCAL_MODEL;
        if (YumiSettingsRegistry.matches(query, "ai assistant agent model gemini primary main модель основная основна")) return ID_AI_PRIMARY_MODEL;
        if (YumiSettingsRegistry.matches(query, "ai assistant agent download local model скачать модель завантажити модель")) return ID_AI_DOWNLOAD_LOCAL;
        return ID_AI_ENABLED;
    }

    static int searchFallbackItemId() {
        if (!YumiConfig.isAiEnabled()) return ID_AI_ENABLED;
        // Hidden engine-specific search results must point at the other
        // engine, not a checked no-op radio.
        return YumiConfig.isLocalAi() ? ID_AI_MODE_CLOUD : ID_AI_MODE_LOCAL;
    }

    private void retireAgentHero() {
        agentHeroView = null;
        agentHeroContent = null;
    }

    private View getOrCreateAgentHero(Context context) {
        if (agentHeroView == null || agentHeroView.getContext() != context || agentHeroContent == null) {
            retireAgentHero();
            agentHeroView = createAgentHero(context);
        }
        agentHeroContent.bindWorkspace();
        return agentHeroView;
    }

    private View createAgentHero(Context context) {
        android.widget.FrameLayout inset = new android.widget.FrameLayout(context);
        inset.setPaddingRelative(YumiorStyle.dp(YumiorTokens.EDGE_DP), YumiorStyle.dp(2),
                YumiorStyle.dp(YumiorTokens.EDGE_DP), YumiorStyle.dp(6));
        inset.setClickable(true); // suppress wrapper row gestures; only the native inner button has an action.
        inset.setFocusable(false);
        inset.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        agentHeroContent = new TideAgentHero(context);
        inset.addView(agentHeroContent, new android.widget.FrameLayout.LayoutParams(-1, -2));
        return inset;
    }

    /** Built-in settings entry only. The AI workspace itself keeps its existing renderer. */
    private final class TideAgentHero extends LinearLayout implements org.telegram.ui.ActionBar.Theme.Colorable {
        private final ImageView mark, arrow;
        private final TextView title;
        private final LinearLayout labels;
        private boolean rtl;
        private int previousSurface, previousInk, previousAccent, previousSecondary, previousOutline;
        private boolean colored;

        TideAgentHero(Context context) {
            super(context);
            setOrientation(LinearLayout.HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPaddingRelative(YumiorStyle.dp(12), YumiorStyle.dp(9), YumiorStyle.dp(12), YumiorStyle.dp(9));
            setMinimumHeight(YumiorStyle.dp(56));
            mark = new ImageView(context);
            mark.setImageResource(R.drawable.yumior_tide_ai);
            mark.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(mark, org.telegram.ui.Components.LayoutHelper.createLinear(32, 44));

            labels = new LinearLayout(context);
            labels.setOrientation(LinearLayout.VERTICAL);
            title = new TextView(context);
            // The mode and model are real values in their own settings rows below.
            // Do not duplicate them or suggest a disabled agent is online.
            title.setText(YumiLocale.getString(R.string.YumiTideOpenAiWorkspace));
            labels.addView(title, org.telegram.ui.Components.LayoutHelper.createLinear(-1, -2));
            addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

            arrow = new ImageView(context);
            arrow.setImageResource(R.drawable.msg_arrowright);
            arrow.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(arrow, org.telegram.ui.Components.LayoutHelper.createLinear(20, 44));
            applyDirection(org.telegram.messenger.LocaleController.isRTL);
            labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            setContentDescription(title.getText());
            setFocusable(true);
            setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host,
                        android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(android.widget.Button.class.getName());
                }
            });
            final long generation = downloadUiGeneration;
            final int account = currentAccount;
            final long owner = settingsOwner;
            setOnClickListener(v -> {
                if (isAttachedToWindow() && !isFinished && canShowDownloadNotice(generation, account, owner)) {
                    presentFragment(new YumiAiCopilotActivity());
                }
            });
            updateColors();
        }

        void bindWorkspace() {
            String label = YumiLocale.getString(R.string.YumiTideOpenAiWorkspace);
            if (!TextUtils.equals(title.getText(), label)) {
                title.setText(label);
                setContentDescription(title.getText());
            }
            if (rtl != org.telegram.messenger.LocaleController.isRTL) {
                applyDirection(org.telegram.messenger.LocaleController.isRTL);
                requestLayout();
            }
            updateColors();
        }

        // Telegram disables framework RTL in its manifest. Use physical
        // text alignment and padding; mirror the children after native layout
        // only when the framework did not already honor the locale.
        private void applyDirection(boolean nextRtl) {
            rtl = nextRtl;
            setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            labels.setPadding(YumiorStyle.dp(rtl ? 6 : 10), 0, YumiorStyle.dp(rtl ? 10 : 6), 0);
            title.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            title.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
            arrow.setScaleX(rtl ? -1f : 1f);
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (rtl != org.telegram.messenger.LocaleController.isRTL) {
                applyDirection(org.telegram.messenger.LocaleController.isRTL);
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            if (rtl && getLayoutDirection() != View.LAYOUT_DIRECTION_RTL) {
                final int width = right - left;
                for (int i = 0; i < getChildCount(); i++) {
                    View child = getChildAt(i);
                    child.layout(width - child.getRight(), child.getTop(), width - child.getLeft(), child.getBottom());
                }
            }
        }

        @Override public void updateColors() {
            YumiorTokens t = YumiorTokens.resolve(getResourceProvider());
            if (colored && previousSurface == t.quickSurface && previousInk == t.quickInk
                    && previousAccent == t.quickAccent && previousSecondary == t.secondaryInk
                    && previousOutline == t.controlOutline) return;
            colored = true;
            previousSurface = t.quickSurface;
            previousInk = t.quickInk;
            previousAccent = t.quickAccent;
            previousSecondary = t.secondaryInk;
            previousOutline = t.controlOutline;
            final int mutedInk = YumiorTokens.ensure(t.secondaryInk, t.quickSurface, 4.5);
            // Keep the actual card fill and its threshold-contrast label
            // identical under press/focus; reuse the shared solid outline.
            setBackground(YumiorStyle.choiceBackground(t.quickSurface, t.quickInk, t.controlOutline, false));
            mark.setColorFilter(t.quickAccent, android.graphics.PorterDuff.Mode.SRC_IN);
            YumiorStyle.text(title, 16, t.quickInk, true);
            arrow.setColorFilter(mutedInk, android.graphics.PorterDuff.Mode.SRC_IN);
        }
    }

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiMenuAI);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        closeAiModal();
        retireAgentHero();
        setHasOwnBackground(true);
        settingsPageDestroyed = false;
        settingsOwner = org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId();
        downloadUiGeneration++;
        switchToLocalAfterDownloadModelId = null;
        syncModelOperationStatus();
        fragmentView = super.createView(context);
        listView.setSections();
        org.telegram.ui.Components.yumior.YumiorPageDecoration.flatten(listView);
        revealSearchTarget();
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        syncModelOperationStatus();
        // 1. One visual entry point to the AI workspace.
        Context context = getParentActivity();
        if (context != null) items.add(UItem.asCustomShadow(getOrCreateAgentHero(context), android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        else items.add(UItem.asButton(ID_AI_OPEN_COPILOT, R.drawable.msg_bot, YumiLocale.getString(R.string.YumiTideOpenAiWorkspace)));

        // 2. Master AI Agent Switch
        boolean aiEnabled = YumiConfig.isAiEnabled();
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionAI)));
        items.add(UItem.asCheck(ID_AI_ENABLED, YumiLocale.getString(R.string.YumiAiEnabled))
                .setChecked(aiEnabled).setValue(YumiLocale.getString(R.string.YumiAiEnabledInfo)));

        if (!aiEnabled) {
            return;
        }

        // Permissions follow model configuration rather than hiding the
        // engine behind seven unrelated switches.
        appendEngineConfiguration(items);
        appendAgentPermissions(items);
    }

    private void appendAgentPermissions(ArrayList<UItem> items) {
        // Keep each permission a real, separately named native control.
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiAiAgentPermissions)));
        items.add(UItem.asCheck(ID_AI_AGENT_READ_CHAT, YumiLocale.getString(R.string.YumiAiAgentReadChat))
                .setChecked(YumiConfig.isAiAgentReadChatEnabled()).setValue(YumiLocale.getString(R.string.YumiAiAgentReadChatInfo)));
        items.add(UItem.asCheck(ID_AI_AGENT_READ_SETTINGS, YumiLocale.getString(R.string.YumiAiAgentReadSettings))
                .setChecked(YumiConfig.isAiAgentReadSettingsEnabled()).setValue(YumiLocale.getString(R.string.YumiAiAgentReadSettingsInfo)));
        items.add(UItem.asCheck(ID_AI_AGENT_SEND_MESSAGES, YumiLocale.getString(R.string.YumiAiAgentSendMessages))
                .setChecked(YumiConfig.isAiAgentSendMessagesEnabled()).setValue(YumiLocale.getString(R.string.YumiAiAgentSendMessagesInfo)));
        items.add(UItem.asCheck(ID_AI_AGENT_CHANGE_SETTINGS, YumiLocale.getString(R.string.YumiAiAgentChangeSettings))
                .setChecked(YumiConfig.isAiAgentChangeSettingsEnabled()).setValue(YumiLocale.getString(R.string.YumiAiAgentChangeSettingsInfo)));
        items.add(UItem.asCheck(ID_AI_AGENT_ACCESS_FILES, YumiLocale.getString(R.string.YumiAiAgentAccessFiles))
                .setChecked(YumiConfig.isAiAgentAccessFilesEnabled()).setValue(YumiLocale.getString(R.string.YumiAiAgentAccessFilesInfo)));
        items.add(UItem.asCheck(ID_AI_AGENT_SMART_REPLIES, YumiLocale.getString(R.string.YumiAiAgentSmartReplies))
                .setChecked(YumiConfig.isAiAgentSmartRepliesEnabled()).setValue(YumiLocale.getString(R.string.YumiAiAgentSmartRepliesInfo)));
        items.add(UItem.asCheck(ID_AI_VOICE_TRANSCRIPTION, YumiLocale.getString(R.string.YumiAiVoiceTranscription))
                .setChecked(YumiConfig.isAiVoiceTranscriptionEnabled()).setValue(YumiLocale.getString(R.string.YumiAiVoiceTranscriptionInfo)));
    }

    private void appendEngineConfiguration(ArrayList<UItem> items) {
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiAiMode)));
        final boolean isLocal = YumiConfig.isLocalAi();
        // No pending selection: only the committed mode is checked. A key
        // prompt, model confirmation, or failed download cannot check a radio.
        items.add(UItem.asRadio(ID_AI_MODE_CLOUD, YumiLocale.getString(R.string.YumiAiModeCloud)).setChecked(!isLocal));
        items.add(UItem.asRadio(ID_AI_MODE_LOCAL, YumiLocale.getString(R.string.YumiAiModeLocal),
                !isLocal ? downloadStatus : null).setChecked(isLocal).setEnabled(isLocal || downloadStatus == null));

        if (!isLocal) {
            // Cloud Gemini Settings
            // Show setup status, not characters from the stored secret or a claim
            // that the provider has authenticated it. Editing remains in the key sheet.
            String keyStatus = YumiLocale.getString(TextUtils.isEmpty(YumiConfig.getAiApiKey())
                    ? R.string.YumiCloudApiKeyNotSet : R.string.YumiAiKeyConfigured);
            items.add(UItem.asButton(ID_AI_API_KEY, YumiLocale.getString(R.string.YumiAiApiKeyTitle), keyStatus));
            items.add(UItem.asButton(ID_AI_GET_KEY, R.drawable.msg_link,
                    YumiLocale.getString(R.string.YumiAiGetApiKey)));
            items.add(UItem.asButton(ID_AI_PRIMARY_MODEL, YumiLocale.getString(R.string.YumiAiSelectPrimaryModel), YumiConfig.getAiPrimaryModel()));
            items.add(UItem.asButton(ID_AI_FALLBACK_MODEL, YumiLocale.getString(R.string.YumiAiSelectFallbackModel), YumiConfig.getAiFallbackModel()));
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiAiCloudModeDesc)));
        } else {
            // Local Hugging Face Settings
            YumiLocalAiManager.LocalModelInfo modelInfo = YumiLocalAiManager.getModelInfo(YumiConfig.getAiLocalModelId());
            boolean downloaded = YumiLocalAiManager.isModelDownloaded(modelInfo.id);
            if (!YumiLocalAiManager.isLocalInferenceSupported()) {
                items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiAiLocalUnsupportedInfo)));
                if (downloaded) appendLocalDownloadAction(items, true);
            } else {
                items.add(UItem.asButton(ID_AI_LOCAL_MODEL, YumiLocale.getString(R.string.YumiAiSelectLocalModel), modelInfo.name + " (" + modelInfo.size + ")")
                        .setEnabled(downloadStatus == null));
                appendLocalDownloadAction(items, downloaded);
                items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiAiLocalModeDesc)));
            }
        }
    }

    private void appendLocalDownloadAction(ArrayList<UItem> items, boolean downloaded) {
        // Stable action title; operation state is a real secondary value, not a
        // changing button label. In-progress taps already had no effect.
        String action = YumiLocale.getString(downloaded ? R.string.YumiAiRemoveLocalModel : R.string.YumiAiDownloadLocal);
        items.add(UItem.asButton(ID_AI_DOWNLOAD_LOCAL, action, downloadStatus).setEnabled(downloadStatus == null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item == null || isFinished || !canShowDownloadNotice(downloadUiGeneration, currentAccount, settingsOwner)) return;
        if (item.id != ID_AI_OPEN_COPILOT && item.id != ID_AI_ENABLED && !YumiConfig.isAiEnabled()) return;
        switch (item.id) {
            case ID_AI_OPEN_COPILOT:
                presentFragment(new YumiAiCopilotActivity());
                break;
            case ID_AI_ENABLED:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_enabled", !YumiConfig.isAiEnabled());
                updateList();
                break;
            case ID_AI_AGENT_READ_CHAT:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_read_chat", !YumiConfig.isAiAgentReadChatEnabled());
                updateList();
                break;
            case ID_AI_AGENT_READ_SETTINGS:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_read_settings", !YumiConfig.isAiAgentReadSettingsEnabled());
                updateList();
                break;
            case ID_AI_AGENT_SEND_MESSAGES:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_send_messages", !YumiConfig.isAiAgentSendMessagesEnabled());
                updateList();
                break;
            case ID_AI_AGENT_CHANGE_SETTINGS:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_change_settings", !YumiConfig.isAiAgentChangeSettingsEnabled());
                updateList();
                break;
            case ID_AI_AGENT_ACCESS_FILES:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_access_files", !YumiConfig.isAiAgentAccessFilesEnabled());
                updateList();
                break;
            case ID_AI_AGENT_SMART_REPLIES:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_smart_replies", !YumiConfig.isAiAgentSmartRepliesEnabled());
                updateList();
                break;
            case ID_AI_VOICE_TRANSCRIPTION:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("ai_voice_transcription", !YumiConfig.isAiVoiceTranscriptionEnabled());
                updateList();
                break;
            case ID_AI_MODE_CLOUD:
            case ID_AI_MODE_LOCAL:
                // Tapping the selected mode is a no-op even if a stale row
                // click arrives after adapter diffing. Do not create history,
                // confirmation dialogs or requests for an already active mode.
                final boolean wantsLocal = item.id == ID_AI_MODE_LOCAL;
                if (wantsLocal == YumiConfig.isLocalAi()) break;
                if (!wantsLocal) {
                    if (TextUtils.isEmpty(YumiConfig.getAiApiKey())) {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip,
                                YumiLocale.getString(R.string.YumiAiApiKeyRequired)).show();
                        showApiKeySheet();
                        break;
                    }
                    setAiModeWithHistory("cloud");
                    switchToLocalAfterDownloadModelId = null;
                } else {
                    if (!YumiLocalAiManager.isLocalInferenceSupported()) {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, YumiLocale.getString(R.string.YumiAiLocalUnsupportedInfo)).show();
                        break;
                    }
                    if (YumiLocalAiManager.getOperationSnapshot() != null) {
                        refreshModelOperationStatus();
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, YumiLocale.getString(R.string.YumiAiLocalDownloadInProgress)).show();
                        break;
                    }
                    YumiLocalAiManager.LocalModelInfo model = YumiLocalAiManager.getModelInfo(YumiConfig.getAiLocalModelId());
                    if (!YumiLocalAiManager.isModelDownloaded(model.id)) {
                        AiModal modal = beginAiModal();
                        if (modal == null) break;
                        showAiModal(modal, new AlertDialog.Builder(getParentActivity(), tideDialogProvider())
                                .setTitle(YumiLocale.getString(R.string.YumiAiSwitchLocalRequiresDownloadTitle))
                                .setMessage(String.format(YumiLocale.getString(R.string.YumiAiSwitchLocalRequiresDownloadMessage), model.name, model.size))
                                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                                .setPositiveButton(YumiLocale.getString(R.string.YumiAiSwitchLocalDownloadAction), (dialog, which) -> {
                                    if (!modal.consumeAlert(dialog)) return;
                                    if (YumiLocalAiManager.getOperationSnapshot() != null) {
                                        refreshModelOperationStatus();
                                        return;
                                    }
                                    if (YumiLocalAiManager.isModelDownloaded(model.id)) {
                                        setAiModelWithHistory(R.string.YumiAiSelectLocalModel,
                                                YumiConfig.getAiLocalModelId(), model.id, YumiConfig::setAiLocalModelId);
                                        setAiModeWithHistory("local");
                                        updateList();
                                        return;
                                    }
                                    startLocalModelDownload(model.id, true);
                                }).create());
                        break;
                    }
                    setAiModeWithHistory("local");
                }
                updateList();
                break;
            case ID_AI_GET_KEY:
                if (YumiConfig.isLocalAi()) break;
                try {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"));
                    getParentActivity().startActivity(browserIntent);
                } catch (Exception ignored) {}
                break;
            case ID_AI_API_KEY:
                if (YumiConfig.isLocalAi()) break;
                showApiKeySheet();
                break;
            case ID_AI_PRIMARY_MODEL:
                if (YumiConfig.isLocalAi()) break;
                showModelWheelPicker(true);
                break;
            case ID_AI_FALLBACK_MODEL:
                if (YumiConfig.isLocalAi()) break;
                showModelWheelPicker(false);
                break;
            case ID_AI_LOCAL_MODEL:
                if (!YumiConfig.isLocalAi() || !YumiLocalAiManager.isLocalInferenceSupported()) break;
                if (YumiLocalAiManager.getOperationSnapshot() != null) {
                    refreshModelOperationStatus();
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, YumiLocale.getString(R.string.YumiAiLocalDownloadInProgress)).show();
                } else {
                    showLocalModelWheelPicker();
                }
                break;
            case ID_AI_DOWNLOAD_LOCAL:
                if (!YumiConfig.isLocalAi()) break;
                if (!YumiLocalAiManager.isLocalInferenceSupported()
                        && !YumiLocalAiManager.isModelDownloaded(YumiConfig.getAiLocalModelId())) break;
                startLocalModelDownload();
                break;
        }
    }

    private void showApiKeySheet() {
        AiModal modal = beginAiModal();
        if (modal == null) return;
        YumiApiKeyBottomSheet sheet = new YumiApiKeyBottomSheet(getParentActivity(), YumiConfig.getAiApiKey(), tideDialogProvider(), key -> {
            if (!modal.consumeSheet()) return;
            updateList();
            if (!TextUtils.isEmpty(key)) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip,
                        YumiLocale.getString(R.string.YumiAiApiKeySaved)).show();
            }
        });
        sheet.setSaveAllowed(modal::canChoose);
        showAiModal(modal, sheet);
    }

    private void showModelWheelPicker(boolean isPrimary) {
        AiModal modal = beginAiModal();
        if (modal == null) return;
        List<String> models = Arrays.asList(YumiConfig.CLOUD_MODELS);
        String current = isPrimary ? YumiConfig.getAiPrimaryModel() : YumiConfig.getAiFallbackModel();
        int initialIndex = Math.max(0, models.indexOf(current));

        String title = YumiLocale.getString(isPrimary ? R.string.YumiAiSelectPrimaryModel : R.string.YumiAiSelectFallbackModel);
        YumiWheelPickerDialog sheet = new YumiWheelPickerDialog(getParentActivity(), title, models, initialIndex, tideDialogProvider(), (index, value) -> {
            if (!modal.consumeSheet()) return;
            if (isPrimary) {
                setAiModelWithHistory(R.string.YumiAiSelectPrimaryModel,
                        YumiConfig.getAiPrimaryModel(), value, YumiConfig::setAiPrimaryModel);
            } else {
                setAiModelWithHistory(R.string.YumiAiSelectFallbackModel,
                        YumiConfig.getAiFallbackModel(), value, YumiConfig::setAiFallbackModel);
            }
            updateList();
        });
        sheet.setSelectionAllowed(modal::canChoose);
        showAiModal(modal, sheet);
    }

    private void showLocalModelWheelPicker() {
        AiModal modal = beginAiModal();
        if (modal == null) return;
        List<YumiLocalAiManager.LocalModelInfo> list = YumiLocalAiManager.AVAILABLE_LOCAL_MODELS;
        List<String> names = new ArrayList<>();
        String currentId = YumiConfig.getAiLocalModelId();
        int initialIndex = 0;

        for (int i = 0; i < list.size(); i++) {
            YumiLocalAiManager.LocalModelInfo m = list.get(i);
            boolean dl = YumiLocalAiManager.isModelDownloaded(m.id);
            names.add(m.name + " (" + m.size + ")" + (dl ? " · " + YumiLocale.getString(R.string.YumiAiLocalModelReady) : ""));
            if (m.id.equals(currentId)) {
                initialIndex = i;
            }
        }

        YumiWheelPickerDialog sheet = new YumiWheelPickerDialog(getParentActivity(), YumiLocale.getString(R.string.YumiAiSelectLocalModel), names, initialIndex, tideDialogProvider(), (index, value) -> {
            if (!modal.consumeSheet()) return;
            if (YumiLocalAiManager.getOperationSnapshot() != null) {
                refreshModelOperationStatus();
                return;
            }
            if (index >= 0 && index < list.size()) {
                YumiLocalAiManager.LocalModelInfo selected = list.get(index);
                if (!YumiLocalAiManager.isModelDownloaded(selected.id)) {
                    AiModal confirmation = beginAiModal();
                    if (confirmation == null) return;
                    showAiModal(confirmation, new AlertDialog.Builder(getParentActivity(), tideDialogProvider())
                            .setTitle(YumiLocale.getString(R.string.YumiAiSwitchLocalRequiresDownloadTitle))
                            .setMessage(String.format(YumiLocale.getString(R.string.YumiAiSwitchLocalRequiresDownloadMessage), selected.name, selected.size))
                            .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                            .setPositiveButton(YumiLocale.getString(R.string.YumiAiSwitchLocalDownloadAction), (dialog, which) -> {
                                if (!confirmation.consumeAlert(dialog)) return;
                                if (YumiLocalAiManager.getOperationSnapshot() != null) {
                                    refreshModelOperationStatus();
                                    return;
                                }
                                if (YumiLocalAiManager.isModelDownloaded(selected.id)) {
                                    setAiModelWithHistory(R.string.YumiAiSelectLocalModel,
                                            YumiConfig.getAiLocalModelId(), selected.id, YumiConfig::setAiLocalModelId);
                                    updateList();
                                    return;
                                }
                                startLocalModelDownload(selected.id, true);
                            }).create());
                    return;
                }
                setAiModelWithHistory(R.string.YumiAiSelectLocalModel,
                        YumiConfig.getAiLocalModelId(), selected.id, YumiConfig::setAiLocalModelId);
                updateList();
            }
        });
        sheet.setSelectionAllowed(modal::canChoose);
        showAiModal(modal, sheet);
    }

    private void startLocalModelDownload() {
        startLocalModelDownload(YumiConfig.getAiLocalModelId(), false);
    }

    private void startLocalModelDownload(String modelId, boolean enableAfterDownload) {
        if (!canShowDownloadNotice(downloadUiGeneration, currentAccount, settingsOwner)) return;
        if (YumiLocalAiManager.getOperationSnapshot() != null) {
            refreshModelOperationStatus();
            return;
        }
        final int account = currentAccount;
        final long owner = settingsOwner;
        final long generation = downloadUiGeneration;
        YumiLocalAiManager.LocalModelInfo info = YumiLocalAiManager.getModelInfo(modelId);
        switchToLocalAfterDownloadModelId = enableAfterDownload ? info.id : null;
        if (YumiLocalAiManager.isModelDownloaded(info.id)) {
            if (switchToLocalAfterDownloadModelId != null && switchToLocalAfterDownloadModelId.equals(info.id)) {
                setAiModelWithHistory(R.string.YumiAiSelectLocalModel,
                        YumiConfig.getAiLocalModelId(), info.id, YumiConfig::setAiLocalModelId);
                setAiModeWithHistory("local");
                switchToLocalAfterDownloadModelId = null;
                updateList();
                return;
            }
            AiModal modal = beginAiModal();
            if (modal == null) return;
            showAiModal(modal, new AlertDialog.Builder(getParentActivity(), tideDialogProvider())
                    .setTitle(YumiLocale.getString(R.string.YumiAiDeleteLocalModelTitle))
                    .setMessage(String.format(YumiLocale.getString(R.string.YumiAiDeleteLocalModelMessage), info.name, info.size))
                    .setNegativeButton(YumiLocale.getString(R.string.YumiAiDeleteLocalModelCancel), null)
                    .setPositiveButton(YumiLocale.getString(R.string.YumiAiDeleteLocalModelAction), (dialog, which) -> {
                        if (!modal.consumeAlert(dialog) || !isDownloadUiCurrent(generation, account, owner)) return;
                        if (YumiLocalAiManager.getOperationSnapshot() != null) {
                            refreshModelOperationStatus();
                            return;
                        }
                        YumiLocalAiManager.deleteModel(info.id, new YumiLocalAiManager.DeleteModelCallback() {
                            @Override public void onSuccess() {
                                if (!isDownloadUiCurrent(generation, account, owner)) return;
                                if (YumiConfig.isLocalAi() && YumiConfig.getAiLocalModelId().equals(info.id)) {
                                    setAiModeWithHistory("cloud");
                                }
                                refreshModelOperationStatus();
                                if (canShowDownloadNotice(generation, account, owner)) {
                                    BulletinFactory.of(YumiAiSettingsActivity.this).createSimpleBulletin(R.raw.chats_infotip,
                                            YumiLocale.getString(R.string.YumiAiLocalModelRemoved)).show();
                                }
                            }
                            @Override public void onError(String error) {
                                if (!isDownloadUiCurrent(generation, account, owner)) return;
                                refreshModelOperationStatus();
                                if (canShowDownloadNotice(generation, account, owner))
                                    BulletinFactory.of(YumiAiSettingsActivity.this).createSimpleBulletin(R.raw.error, error).show();
                            }
                        });
                        refreshModelOperationStatus();
                    }).create());
            return;
        }

        YumiLocalAiManager.downloadModel(info.id, new YumiLocalAiManager.DownloadProgressCallback() {
            @Override
            public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                // Visible pages observe the real manager snapshot. The initiator
                // alone retains the existing completion intent below.
            }

            @Override
            public void onSuccess(File modelFile) {
                if (!isDownloadUiCurrent(generation, account, owner)) return;
                if (switchToLocalAfterDownloadModelId != null && info.id.equals(switchToLocalAfterDownloadModelId)) {
                    // A newly admitted delete may race the origin's posted
                    // completion. Do not select a missing/removing model.
                    YumiLocalAiManager.OperationSnapshot current = YumiLocalAiManager.getOperationSnapshot();
                    if ((current == null || !current.deleting || !info.id.equals(current.modelId))
                            && YumiLocalAiManager.isModelDownloaded(info.id)) {
                        setAiModelWithHistory(R.string.YumiAiSelectLocalModel,
                                YumiConfig.getAiLocalModelId(), info.id, YumiConfig::setAiLocalModelId);
                        setAiModeWithHistory("local");
                    }
                    switchToLocalAfterDownloadModelId = null;
                }
                refreshModelOperationStatus();
                if (canShowDownloadNotice(generation, account, owner)) {
                    BulletinFactory.of(YumiAiSettingsActivity.this).createSimpleBulletin(R.raw.chats_infotip,
                            YumiConfig.isLocalAi() ? YumiLocale.getString(R.string.YumiAiLocalModeEnabledAfterDownload)
                                    : YumiLocale.getString(R.string.YumiAiModelDownloaded)).show();
                }
            }

            @Override
            public void onError(String error) {
                if (!isDownloadUiCurrent(generation, account, owner)) return;
                switchToLocalAfterDownloadModelId = null;
                refreshModelOperationStatus();
                if (canShowDownloadNotice(generation, account, owner)) {
                    BulletinFactory.of(YumiAiSettingsActivity.this).createSimpleBulletin(R.raw.error,
                            String.format(YumiLocale.getString(R.string.YumiAiDownloadError), error)).show();
                }
            }
        });
        refreshModelOperationStatus();
    }

    private static String downloadProgressLabel(int percent, long downloadedBytes, long totalBytes) {
        if (totalBytes > 0 && downloadedBytes >= 0 && downloadedBytes <= totalBytes && percent >= 0 && percent <= 100) {
            return YumiLocale.formatString("YumiTideDownloadingPercent", R.string.YumiTideDownloadingPercent, percent);
        }
        if (downloadedBytes > 0) {
            return YumiLocale.formatString("YumiTideDownloadingBytes", R.string.YumiTideDownloadingBytes,
                    org.telegram.messenger.AndroidUtilities.formatFileSize(downloadedBytes));
        }
        return YumiLocale.getString(R.string.Downloading);
    }

    private boolean isDownloadUiCurrent(long generation, int account, long owner) {
        return !settingsPageDestroyed && generation == downloadUiGeneration
                && getParentActivity() != null && account == currentAccount
                && account >= 0 && account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && account == org.telegram.messenger.UserConfig.selectedAccount && owner != 0
                && owner == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
    }

    private boolean canShowDownloadNotice(long generation, int account, long owner) {
        return isDownloadUiCurrent(generation, account, owner) && !isPaused();
    }

    @Override
    public void onFragmentDestroy() {
        settingsPageDestroyed = true;
        downloadUiGeneration++;
        switchToLocalAfterDownloadModelId = null;
        YumiLocalAiManager.removeOperationObserver(modelOperationObserver);
        closeAiModal();
        retireAgentHero();
        super.onFragmentDestroy();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }
}
