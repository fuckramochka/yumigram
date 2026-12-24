package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.graphics.drawable.Drawable;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.speech.RecognizerIntent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Color;
import android.text.TextUtils;
import android.text.Editable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.text.util.Linkify;
import android.text.method.LinkMovementMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.TLRPC;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.ai.AgentTaskRunner;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.messenger.yumigram.ai.YumiAgentEngine;
import org.telegram.messenger.yumigram.ai.YumiAgentConversationStore;
import org.telegram.messenger.yumigram.ai.YumiAiManager;
import org.telegram.messenger.yumigram.ai.YumiLocalAiManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.YumiAgentConfirmationSheet;
import org.telegram.ui.Components.YumiAgentTheme;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Modern AI Agent Copilot Chat for Yumigram.
 * - Powered by autonomous YumiAgentEngine (Telegram tools, reasoning, smart actions)
 * - Persistent chat history saved to disk
 * - Telegram-native bubble styling with copy/share
 * - Quick prompt suggestion chips
 * - Clear history action
 */
public class YumiAiCopilotActivity extends BaseFragment {

    private static final Pattern RESEARCH_CITATION = Pattern.compile("\\[(\\d{1,2})\\]");

    private static final String HISTORY_FILE = "yumi_agent_chat.json";
    private static final int MENU_HISTORY = 1;
    private static final int REQUEST_VOICE_INPUT = 7412;
    private static final int REQUEST_AVATAR_IMAGE = 7413;
    private static final int REQUEST_SEND_FILE = 7414;

    public static class ChatEntry {
        public final String id;
        public final boolean isAi;
        public String text;
        public boolean isThinking;
        private java.util.List<AgentTaskRunner.Source> sources;
        public String attachmentName;
        public String attachmentMime;

        public ChatEntry(boolean isAi, String text) {
            this(UUID.randomUUID().toString(), isAi, text, false);
        }

        public ChatEntry(boolean isAi, String text, boolean isThinking) {
            this(UUID.randomUUID().toString(), isAi, text, isThinking);
        }

        public ChatEntry(String id, boolean isAi, String text, boolean isThinking) {
            this.id = id == null ? UUID.randomUUID().toString() : id;
            this.isAi = isAi;
            this.text = text;
            this.isThinking = isThinking;
        }
    }

    private final ArrayList<ChatEntry> messages = new ArrayList<>();
    private RecyclerView recyclerView;
    private ChatAdapter adapter;
    private RecyclerView conversationsRecyclerView;
    private ConversationAdapter conversationAdapter;
    private EditText historySearch;
    private TextView historyEmptyView;
    private final ArrayList<YumiAgentConversationStore.Conversation> conversationItems = new ArrayList<>();
    private FrameLayout rootView;
    private FrameLayout drawerOverlay;
    private FrameLayout drawerPanel;
    private android.widget.ScrollView welcomePanel;
    private LinearLayout composerCard;
    private EditText inputEditText;
    private ImageView sendButton;
    private TextView modelStatusView;
    private String conversationId;
    private int conversationAccount = -1;
    private long conversationOwner;
    private boolean conversationReady;
    private boolean isAgentWorking = false;
    private int agentRequestGeneration;
    private AgentTaskRunner research;
    private YumiAiManager.AiRequestHandle agentRequest;
    private ChatEntry activeThinkingEntry;
    private int activeThinkingPosition = -1;
    private android.app.AlertDialog sourceReview;
    private boolean destroyed;
    private int pendingAvatarAccount = -1;
    private long pendingAvatarOwner;
    private int pendingAvatarRequestGeneration = -1;
    private int pendingVoiceAccount = -1;
    private long pendingVoiceOwner;
    private String pendingVoiceConversationId;
    private boolean voiceInputPending;
    private long pendingFileDialogId;
    private int pendingFileAccount = -1;
    private long pendingFileOwner;
    private int pendingFileRequestGeneration = -1;
    private String pendingFileCaption;
    private String pendingFileRecipient;
    private ChatEntry pendingFileThinkingEntry;
    private int pendingFileThinkingPosition = -1;
    private int conversationSearchGeneration;
    private Runnable pendingConversationSearch;
    private ChatEntry composerFileEntry;
    private String composerDraftForViewRebuild = "";

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(YumiLocale.getString(R.string.YumiAiWorkspaceTitle));
        updateModelTitle();

        ActionBarMenu menu = actionBar.createMenu();
        menu.addItem(41, R.drawable.msg_customize);
        menu.addItem(MENU_HISTORY, R.drawable.msg_recent);

        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (drawerPanel != null && drawerPanel.getVisibility() == View.VISIBLE) hideConversationDrawer();
                    else finishFragment();
                } else if (id == 41) {
                    chooseModel();
                } else if (id == MENU_HISTORY) {
                    showConversationDrawer();
                }
            }
        });

        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(YumiAgentTheme.colors().background);
        fragmentView = root;
        rootView = root;

        recyclerView = new RecyclerView(context);
        LinearLayoutManager layoutManager = new LinearLayoutManager(context);
        layoutManager.setStackFromEnd(true);
        recyclerView.setLayoutManager(layoutManager);
        adapter = new ChatAdapter();
        recyclerView.setAdapter(adapter);
        recyclerView.setClipToPadding(false);
        recyclerView.setPadding(0, dp(8), 0, dp(12));
        root.addView(recyclerView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP, 0, 0, 0, 96));

        welcomePanel = new android.widget.ScrollView(context);
        welcomePanel.setVerticalScrollBarEnabled(false);
        welcomePanel.addView(buildWelcomePanel(context));
        root.addView(welcomePanel, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 24, 0, 24, 92));

        LinearLayout bottomPanel = new LinearLayout(context);
        bottomPanel.setOrientation(LinearLayout.VERTICAL);
        bottomPanel.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable dock = new GradientDrawable();
        dock.setColor(YumiAgentTheme.colors().surface);
        float dockRadius = dp(22);
        dock.setCornerRadii(new float[]{dockRadius, dockRadius, dockRadius, dockRadius, 0, 0, 0, 0});
        dock.setStroke(dp(1), YumiAgentTheme.colors().outline);
        bottomPanel.setBackground(dock);

        composerCard = new LinearLayout(context);
        composerCard.setOrientation(LinearLayout.VERTICAL);
        composerCard.setPadding(dp(8), dp(4), dp(8), dp(4));
        composerCard.setBackground(agentSurface(YumiAgentTheme.colors().surface, dp(24), YumiAgentTheme.colors().outline));

        LinearLayout inputBar = new LinearLayout(context);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setPadding(dp(2), dp(2), dp(2), dp(2));
        inputBar.setGravity(Gravity.CENTER_VERTICAL);

        inputEditText = new EditText(context);
        inputEditText.setHint(YumiLocale.getString(R.string.YumiAiWorkspaceInputHint));
        inputEditText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        inputEditText.setTextColor(YumiAgentTheme.colors().primaryText);
        inputEditText.setHintTextColor(YumiAgentTheme.colors().secondaryText);
        inputEditText.setBackground(null);
        inputEditText.setMinLines(1);
        inputEditText.setMaxLines(5);
        inputEditText.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        inputBar.addView(inputEditText, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1.0f));

        ImageView attachButton = createComposerButton(context, R.drawable.msg_add, YumiLocale.getString(R.string.YumiAiAttachFile));
        attachButton.setOnClickListener(v -> openRecipientPickerForFile());
        inputBar.addView(attachButton, LayoutHelper.createLinear(40, 40));

        ImageView voiceButton = createComposerButton(context, R.drawable.msg_voicechat, YumiLocale.getString(R.string.Voice));
        voiceButton.setContentDescription(YumiLocale.getString(R.string.Voice));
        voiceButton.setOnClickListener(v -> startVoiceInput());
        inputBar.addView(voiceButton, LayoutHelper.createLinear(40, 40));

        sendButton = new ImageView(context);
        sendButton.setImageResource(R.drawable.ic_send);
        sendButton.setColorFilter(YumiAgentTheme.colors().accent);
        sendButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        sendButton.setOnClickListener(v -> {
            if (research != null) research.cancel();
            else if (agentRequest != null) cancelAgentRequest();
            else sendMessage();
        });
        sendButton.setContentDescription(YumiLocale.getString(R.string.Send));
        inputBar.addView(sendButton, LayoutHelper.createLinear(40, 40));
        inputEditText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                composerDraftForViewRebuild = s == null ? "" : s.toString();
                updateComposerState();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        if (!TextUtils.isEmpty(composerDraftForViewRebuild)) {
            inputEditText.setText(composerDraftForViewRebuild);
            inputEditText.setSelection(inputEditText.length());
        }

        composerCard.addView(inputBar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        modelStatusView = new TextView(context);
        modelStatusView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        modelStatusView.setTextColor(YumiAgentTheme.colors().secondaryText);
        modelStatusView.setGravity(Gravity.CENTER);
        modelStatusView.setOnClickListener(v -> chooseModel());
        modelStatusView.setText(YumiLocale.getString(YumiConfig.isLocalAi() ? R.string.YumiAiWorkspaceLocalNotice : R.string.YumiAiWorkspaceCloudNotice));
        composerCard.addView(modelStatusView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 24));
        bottomPanel.addView(composerCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        root.addView(bottomPanel, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        drawerOverlay = new FrameLayout(context);
        drawerOverlay.setBackgroundColor(0x99000000);
        drawerOverlay.setVisibility(View.GONE);
        drawerOverlay.setOnClickListener(v -> hideConversationDrawer());
        root.addView(drawerOverlay, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        drawerPanel = buildConversationDrawer(context);
        drawerPanel.setVisibility(View.GONE);
        int drawerWidth = Math.max(dp(240), Math.min(dp(360), context.getResources().getDisplayMetrics().widthPixels - dp(40)));
        root.addView(drawerPanel, LayoutHelper.createFrame(drawerWidth, LayoutHelper.MATCH_PARENT, Gravity.START));

        updateWelcomeVisibility();
        updateComposerState();
        loadChatHistory();

        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        updateModelTitle();
        int selectedAccount = org.telegram.messenger.UserConfig.selectedAccount;
        if (conversationAccount >= 0 && (selectedAccount != conversationAccount || !conversationIdentityCurrent()) && adapter != null) {
            composerDraftForViewRebuild = "";
            if (inputEditText != null) inputEditText.setText("");
            agentRequestGeneration++;
            if (agentRequest != null) cancelAgentRequest();
            if (research != null) research.cancel();
            messages.clear();
            adapter.notifyDataSetChanged();
            conversationId = null;
            loadChatHistory();
        }
    }

    @Override
    public void clearViews() {
        if (inputEditText != null) composerDraftForViewRebuild = inputEditText.getText().toString();
        super.clearViews();
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (drawerPanel != null && drawerPanel.getVisibility() == View.VISIBLE) {
            if (invoked) hideConversationDrawer();
            return false;
        }
        return super.onBackPressed(invoked);
    }

    private GradientDrawable agentSurface(int color, int radius, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        if (strokeColor != Color.TRANSPARENT) drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    /** Chat bubbles with a subtle "tail" on the side they are anchored to. */
    private Drawable agentBubble(int color, int strokeColor, boolean incoming) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        float radius = dp(18);
        float tail = dp(6);
        if (incoming) {
            drawable.setCornerRadii(new float[]{radius, radius, radius, radius, radius, radius, tail, tail});
        } else {
            drawable.setCornerRadii(new float[]{radius, radius, radius, radius, tail, tail, radius, radius});
        }
        if (strokeColor != Color.TRANSPARENT) drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private ImageView createComposerButton(Context context, int icon, String description) {
        ImageView button = new ImageView(context);
        button.setImageResource(icon);
        button.setColorFilter(YumiAgentTheme.colors().accent);
        button.setPadding(dp(9), dp(9), dp(9), dp(9));
        button.setContentDescription(description);
        return button;
    }

    private void updateModelTitle() {
        if (actionBar == null) return;
        String modeLabel = YumiLocale.getString(YumiConfig.isLocalAi() ? R.string.YumiAiWorkspaceSubtitleLocal : R.string.YumiAiWorkspaceSubtitleCloud);
        String modelLabel = YumiConfig.isLocalAi()
                ? YumiLocalAiManager.getModelInfo(YumiConfig.getAiLocalModelId()).name
                : YumiConfig.getAiPrimaryModel();
        actionBar.setSubtitle(modeLabel + "  ·  " + modelLabel);

        if (modelStatusView != null) modelStatusView.setText(YumiLocale.getString(YumiConfig.isLocalAi()
                ? R.string.YumiAiWorkspaceLocalNotice : R.string.YumiAiWorkspaceCloudNotice));
    }

    private void chooseModel() {
        if (isAgentWorking || destroyed || getParentActivity() == null) return;
        boolean local = YumiConfig.isLocalAi();
        ArrayList<String> names = new ArrayList<>();
        ArrayList<String> ids = new ArrayList<>();
        String selected = local ? YumiConfig.getAiLocalModelId() : YumiConfig.getAiPrimaryModel();
        if (local) {
            for (var model : YumiLocalAiManager.AVAILABLE_LOCAL_MODELS) {
                if (YumiLocalAiManager.isModelDownloaded(model.id)) {
                    names.add(model.name);
                    ids.add(model.id);
                }
            }
        } else {
            java.util.Collections.addAll(names, YumiConfig.CLOUD_MODELS);
            ids.addAll(names);
        }
        int active = ids.indexOf(selected);
        if (active >= 0) names.set(active, "✓  " + names.get(active));
        names.add(YumiLocale.getString(R.string.Settings));
        showDialog(new AlertDialog.Builder(getParentActivity())
                .setTitle(YumiLocale.getString(local ? R.string.YumiAiSelectLocalModel : R.string.YumiAiSelectPrimaryModel))
                .setItems(names.toArray(new String[0]), (dialog, index) -> {
                    if (destroyed || isAgentWorking || local != YumiConfig.isLocalAi()) return;
                    if (index == ids.size()) {
                        presentFragment(new YumiAiSettingsActivity());
                        return;
                    }
                    if (index < 0 || index >= ids.size()) return;
                    String nextModel = ids.get(index);
                    if (local) {
                        YumiConfig.setAiLocalModelId(nextModel);
                    } else {
                        YumiConfig.setAiPrimaryModel(nextModel);
                    }
                    org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                            local ? R.string.YumiAiSelectLocalModel : R.string.YumiAiSelectPrimaryModel,
                            selected, nextModel);
                    updateModelTitle();
                }).create());
    }

    private LinearLayout buildWelcomePanel(Context context) {
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(8), dp(12), dp(8), dp(12));

        ImageView mark = new ImageView(context);
        mark.setImageDrawable(new com.exteragram.messenger.badges.YumiBadgeDrawable(2));
        mark.setPadding(dp(12),dp(12),dp(12),dp(12));
        mark.setBackground(agentSurface(YumiAgentTheme.colors().accentSoft,dp(28),YumiAgentTheme.colors().outline));
        panel.addView(mark, LayoutHelper.createLinear(84,84,Gravity.CENTER_HORIZONTAL,0,0,0,18));
        if (!org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled()) {
            mark.setScaleX(.8f);
            mark.setScaleY(.8f);
            mark.animate().scaleX(1).scaleY(1).setDuration(400).start();
        }

        TextView title = new TextView(context);
        title.setText(YumiLocale.getString(R.string.YumiAiWelcomeTitle));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 27);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setTextColor(YumiAgentTheme.colors().primaryText);
        title.setGravity(Gravity.CENTER);
        panel.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 8));

        TextView subtitle = new TextView(context);
        subtitle.setText(YumiLocale.getString(R.string.YumiAiWelcomeDescription));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        subtitle.setTextColor(YumiAgentTheme.colors().secondaryText);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setMaxWidth(dp(340));
        panel.addView(subtitle, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 8, 0, 8, 18));

        int[] prompts = {R.string.YumiAiStarterSummary, R.string.YumiAiStarterSearch,
                R.string.YumiAiStarterReply, R.string.YumiAiStarterTranslate};
        int[] titles = {R.string.YumiAiSummaryTile, R.string.YumiAiSearchTile, R.string.YumiAiDraftTile, R.string.YumiAiTranslateTile};
        int[] icons = {R.drawable.msg_recent, R.drawable.outline_header_search, R.drawable.msg_bot, R.drawable.msg_customize};
        int columns = context.getResources().getConfiguration().fontScale > 1.25f ? 1 : 2;
        LinearLayout row = null;
        for (int i = 0; i < prompts.length; i++) {
            if (i % columns == 0) {
                row = new LinearLayout(context);
                panel.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            }
            String prompt = YumiLocale.getString(prompts[i]);
            TextView suggestion = new TextView(context);
            suggestion.setText(YumiLocale.getString(titles[i]));
            suggestion.setTextSize(15);
            suggestion.setTextColor(YumiAgentTheme.colors().primaryText);
            android.graphics.drawable.Drawable icon = context.getDrawable(icons[i]).mutate();
            icon.setTint(YumiAgentTheme.colors().accent);
            icon.setBounds(0,0,dp(24),dp(24));
            suggestion.setCompoundDrawables(null, icon, null, null);
            suggestion.setCompoundDrawablePadding(dp(10));
            suggestion.setGravity(Gravity.CENTER);
            suggestion.setPadding(dp(9), dp(16), dp(9), dp(16));
            suggestion.setBackground(agentSurface(YumiAgentTheme.colors().surface, dp(20), YumiAgentTheme.colors().outline));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            lp.setMargins(dp(4),dp(4),dp(4),dp(4));
            row.addView(suggestion, lp);
            suggestion.setOnClickListener(v -> {
                inputEditText.setText(prompt);
                inputEditText.setSelection(inputEditText.length());
                inputEditText.requestFocus();
            });
        }
        return panel;
    }

    private FrameLayout buildConversationDrawer(Context context) {
        FrameLayout panel = new FrameLayout(context);
        panel.setBackgroundColor(YumiAgentTheme.colors().surface);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(28), dp(12), dp(12));
        panel.addView(content, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText(YumiLocale.getString(R.string.YumiAiHistoryTitle));
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 19);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setTextColor(YumiAgentTheme.colors().primaryText);
        header.addView(title, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1));
        TextView newChat = new TextView(context);
        newChat.setText("＋");
        newChat.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 24);
        newChat.setTextColor(YumiAgentTheme.colors().accent);
        newChat.setGravity(Gravity.CENTER);
        newChat.setBackground(agentSurface(YumiAgentTheme.colors().accentSoft, dp(14), YumiAgentTheme.colors().outline));
        newChat.setContentDescription(YumiLocale.getString(R.string.YumiAiNewChat));
        header.addView(newChat, LayoutHelper.createLinear(44, 44));
        newChat.setOnClickListener(v -> startNewConversation());
        content.addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));

        historySearch = new EditText(context);
        historySearch.setSingleLine(true);
        historySearch.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        historySearch.setHint(YumiLocale.getString(R.string.YumiAiHistorySearch));
        historySearch.setHintTextColor(YumiAgentTheme.colors().secondaryText);
        historySearch.setTextColor(YumiAgentTheme.colors().primaryText);
        historySearch.setPadding(dp(14), 0, dp(14), 0);
        historySearch.setBackground(agentSurface(YumiAgentTheme.colors().background, dp(14), Color.TRANSPARENT));
        content.addView(historySearch, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44, 0, 10, 0, 12));

        conversationsRecyclerView = new RecyclerView(context);
        conversationsRecyclerView.setLayoutManager(new LinearLayoutManager(context));
        conversationAdapter = new ConversationAdapter();
        conversationsRecyclerView.setAdapter(conversationAdapter);
        FrameLayout historyContainer = new FrameLayout(context);
        historyContainer.addView(conversationsRecyclerView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        historyEmptyView = new TextView(context);
        historyEmptyView.setText(YumiLocale.getString(R.string.YumiAiHistoryEmpty));
        historyEmptyView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        historyEmptyView.setTextColor(YumiAgentTheme.colors().secondaryText);
        historyEmptyView.setGravity(Gravity.CENTER);
        historyEmptyView.setVisibility(View.GONE);
        historyContainer.addView(historyEmptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        content.addView(historyContainer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1));
        historySearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                queueConversationSearch(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        return panel;
    }

    private void showConversationDrawer() {
        if (drawerOverlay == null || drawerPanel == null) return;
        refreshConversationList();
        drawerOverlay.setVisibility(View.VISIBLE);
        drawerPanel.setVisibility(View.VISIBLE);
        drawerPanel.setTranslationX(drawerHiddenTranslation());
        if (org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled()) {
            drawerPanel.setTranslationX(0);
            return;
        }
        drawerPanel.animate().translationX(0).setDuration(190).start();
    }

    private void hideConversationDrawer() {
        if (drawerOverlay == null || drawerPanel == null) return;
        if (org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled()) {
            drawerPanel.setTranslationX(drawerHiddenTranslation());
            drawerPanel.setVisibility(View.GONE);
            drawerOverlay.setVisibility(View.GONE);
            return;
        }
        drawerPanel.animate().translationX(drawerHiddenTranslation()).setDuration(160).withEndAction(() -> {
            if (drawerPanel != null) drawerPanel.setVisibility(View.GONE);
            if (drawerOverlay != null) drawerOverlay.setVisibility(View.GONE);
        }).start();
    }

    private float drawerHiddenTranslation() {
        float sign = org.telegram.messenger.LocaleController.isRTL ? 1f : -1f;
        return sign * dp(360);
    }

    private void refreshConversationList() {
        if (conversationAccount < 0) return;
        int account = conversationAccount;
        long owner = conversationOwner;
        YumiAgentConversationStore.listConversations(account, new YumiAgentConversationStore.Callback<List<YumiAgentConversationStore.Conversation>>() {
            @Override public void onResult(List<YumiAgentConversationStore.Conversation> rows) {
                if (!conversationIdentityCurrent(account, owner) || conversationAdapter == null) return;
                conversationItems.clear();
                if (rows != null) conversationItems.addAll(rows);
                searchConversationList(historySearch == null ? "" : historySearch.getText().toString());
            }
            @Override public void onError(String error) { FileLog.e("Yumi AI: " + error); }
        });
    }

    private void searchConversationList(String query) {
        if (conversationAdapter == null || conversationAccount < 0) return;
        int account = conversationAccount;
        long owner = conversationOwner;
        int generation = ++conversationSearchGeneration;
        YumiAgentConversationStore.searchConversations(account, query, new YumiAgentConversationStore.Callback<List<YumiAgentConversationStore.Conversation>>() {
            @Override public void onResult(List<YumiAgentConversationStore.Conversation> rows) {
                if (!conversationIdentityCurrent(account, owner) || generation != conversationSearchGeneration || conversationAdapter == null) return;
                conversationAdapter.showRows(rows, query);
            }
            @Override public void onError(String error) {
                if (conversationIdentityCurrent(account, owner) && generation == conversationSearchGeneration) showHistoryError(error);
            }
        });
    }

    private void queueConversationSearch(String query) {
        if (conversationAdapter == null || conversationAccount < 0) return;
        org.telegram.messenger.AndroidUtilities.cancelRunOnUIThread(pendingConversationSearch);
        // Invalidate an in-flight result as soon as the user changes the query.
        conversationSearchGeneration++;
        int account = conversationAccount;
        long owner = conversationOwner;
        pendingConversationSearch = () -> {
            if (!conversationIdentityCurrent(account, owner)
                    || conversationAdapter == null || conversationAccount != account) return;
            searchConversationList(query);
        };
        org.telegram.messenger.AndroidUtilities.runOnUIThread(pendingConversationSearch, 250L);
    }

    private void loadChatHistory() {
        messages.clear();
        conversationReady = false;
        conversationAccount = org.telegram.messenger.UserConfig.selectedAccount;
        int account = conversationAccount;
        conversationOwner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        long owner = conversationOwner;
        String legacy = readLegacyHistory();
        YumiAgentConversationStore.importLegacyHistory(account, legacy, new YumiAgentConversationStore.Callback<String>() {
            @Override public void onResult(String importedConversationId) {
                if (!conversationIdentityCurrent(account, owner)) return;
                YumiAgentConversationStore.listConversations(account, new YumiAgentConversationStore.Callback<List<YumiAgentConversationStore.Conversation>>() {
                    @Override public void onResult(List<YumiAgentConversationStore.Conversation> rows) {
                        if (!conversationIdentityCurrent(account, owner)) return;
                        if (rows == null || rows.isEmpty()) {
                            createInitialConversation(account);
                            return;
                        }
                        String id = !TextUtils.isEmpty(importedConversationId) ? importedConversationId : rows.get(0).id;
                        openConversation(account, id);
                    }
                    @Override public void onError(String error) {
                        if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
                    }
                });
            }
            @Override public void onError(String error) {
                if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
            }
        });
    }

    private String readLegacyHistory() {
        File file = new File(ApplicationLoader.applicationContext.getFilesDir(), HISTORY_FILE);
        if (!file.exists()) return "[]";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            StringBuilder value = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) value.append(line);
            return value.toString();
        } catch (Exception e) {
            FileLog.e(e);
            return "[]";
        }
    }

    private void createInitialConversation(int account) {
        long owner = conversationOwner;
        YumiAgentConversationStore.createConversation(account, new YumiAgentConversationStore.Callback<YumiAgentConversationStore.Conversation>() {
            @Override public void onResult(YumiAgentConversationStore.Conversation conversation) {
                if (conversationIdentityCurrent(account, owner)) openConversation(account, conversation.id);
            }
            @Override public void onError(String error) {
                if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
            }
        });
    }

    private void openConversation(int account, String id) {
        long owner = conversationOwner;
        if (!TextUtils.equals(conversationId, id)) {
            // Drop delayed tool/model callbacks from the previous history before
            // changing the conversation identity they belong to.
            if (agentRequest != null) cancelAgentRequest();
            else agentRequestGeneration++;
            if (research != null) research.cancel();
            research = null;
            isAgentWorking = false;
        }
        conversationId = id;
        conversationReady = false;
        messages.clear();
        adapter.notifyDataSetChanged();
        updateWelcomeVisibility();
        updateComposerState();
        YumiAgentConversationStore.loadMessages(account, id, new YumiAgentConversationStore.Callback<List<YumiAgentConversationStore.AgentMessage>>() {
            @Override public void onResult(List<YumiAgentConversationStore.AgentMessage> rows) {
                if (!conversationIdentityCurrent(account, owner) || !TextUtils.equals(id, conversationId)) return;
                messages.clear();
                if (rows != null) for (YumiAgentConversationStore.AgentMessage row : rows) {
                    ChatEntry entry = new ChatEntry(row.id, row.role == YumiAgentConversationStore.ROLE_ASSISTANT, row.content, false);
                    entry.attachmentName = row.attachmentName;
                    entry.attachmentMime = row.attachmentMime;
                    entry.sources = AgentTaskRunner.Source.restore(account, row.sourceRefs);
                    messages.add(entry);
                }
                conversationReady = true;
                adapter.notifyDataSetChanged();
                updateWelcomeVisibility();
                updateComposerState();
                if (!messages.isEmpty()) recyclerView.scrollToPosition(messages.size() - 1);
                refreshConversationList();
            }
            @Override public void onError(String error) {
                if (conversationIdentityCurrent(account, owner) && TextUtils.equals(id, conversationId)) showHistoryError(error);
            }
        });
    }

    private void startNewConversation() {
        if (isAgentWorking || !conversationIdentityCurrent()) return;
        int account = conversationAccount;
        long owner = conversationOwner;
        YumiAgentConversationStore.createConversation(account, new YumiAgentConversationStore.Callback<YumiAgentConversationStore.Conversation>() {
            @Override public void onResult(YumiAgentConversationStore.Conversation conversation) {
                if (!conversationIdentityCurrent(account, owner)) return;
                openConversation(account, conversation.id);
                hideConversationDrawer();
            }
            @Override public void onError(String error) {
                if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
            }
        });
    }

    private void showConversationActions(YumiAgentConversationStore.Conversation conversation) {
        if (getParentActivity() == null || conversation == null
                || !conversationIdentityCurrent()) return;
        final int account = conversationAccount;
        final long owner = conversationOwner;
        CharSequence[] actions = {
                YumiLocale.getString(conversation.pinned ? R.string.UnpinFromTop : R.string.PinToTop),
                YumiLocale.getString(R.string.Rename),
                YumiLocale.getString(R.string.YumiAiClearConversationTitle),
                YumiLocale.getString(R.string.Delete)
        };
        new org.telegram.ui.ActionBar.BottomSheet.Builder(getParentActivity())
                .setTitle(flattenConfirmationText(getConversationTitle(conversation)))
                .setItems(actions, (dialog, which) -> {
                    if (!conversationIdentityCurrent(account, owner)) return;
                    if (which == 0) {
                        YumiAgentConversationStore.setConversationPinned(account, conversation.id, !conversation.pinned,
                                new YumiAgentConversationStore.Callback<Boolean>() {
                                    @Override public void onResult(Boolean result) {
                                        if (conversationIdentityCurrent(account, owner)) refreshConversationList();
                                    }
                                    @Override public void onError(String error) {
                                        if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
                                    }
                                });
                    } else if (which == 1) showRenameConversation(conversation);
                    else if (which == 2) confirmClearConversation(conversation);
                    else if (which == 3) confirmDeleteConversation(conversation);
                }).show();
    }

    private void showRenameConversation(YumiAgentConversationStore.Conversation conversation) {
        if (getParentActivity() == null || !conversationIdentityCurrent()) return;
        int account = conversationAccount;
        long owner = conversationOwner;
        EditText edit = new EditText(getParentActivity());
        edit.setSingleLine(true);
        edit.setText(getConversationTitle(conversation));
        edit.setSelection(edit.length());
        edit.setPadding(dp(18), dp(12), dp(18), dp(12));
        new org.telegram.ui.ActionBar.BottomSheet.Builder(getParentActivity())
                .setTitle(YumiLocale.getString(R.string.YumiAiRenameChat), true)
                .setCustomView(edit)
                .setItems(new CharSequence[]{YumiLocale.getString(R.string.Save), YumiLocale.getString(R.string.Cancel)}, (sheet, which) -> {
                    if (which != 0) return;
                    if (!conversationIdentityCurrent(account, owner)) return;
                    String title = edit.getText().toString().trim();
                    YumiAgentConversationStore.renameConversation(account, conversation.id, title, new YumiAgentConversationStore.Callback<Boolean>() {
                        @Override public void onResult(Boolean result) {
                            if (conversationIdentityCurrent(account, owner)) refreshConversationList();
                        }
                        @Override public void onError(String error) {
                            if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
                        }
                    });
                }).show();
    }

    private void confirmClearConversation(YumiAgentConversationStore.Conversation conversation) {
        if (conversation == null || !conversationIdentityCurrent()) return;
        final int account = conversationAccount;
        final long owner = conversationOwner;
        YumiAgentConfirmationSheet.showForAccount(getParentActivity(), account, owner,
                YumiLocale.getString(R.string.YumiAiClearConversationTitle),
                YumiLocale.getString(R.string.YumiAiClearConversationBody), YumiLocale.getString(R.string.Cancel),
                YumiLocale.getString(R.string.Clear), true,
                null, () -> {
                    if (!conversationIdentityCurrent(account, owner)) return;
                    stopConversationWork(conversation.id);
                    YumiAgentConversationStore.clearConversation(account, conversation.id, new YumiAgentConversationStore.Callback<Boolean>() {
                        @Override public void onResult(Boolean result) {
                            if (!conversationIdentityCurrent(account, owner)) return;
                            if (TextUtils.equals(conversationId, conversation.id)) {
                                messages.clear();
                                adapter.notifyDataSetChanged();
                                conversationReady = true;
                                updateWelcomeVisibility();
                                updateComposerState();
                            }
                            refreshConversationList();
                        }
                        @Override public void onError(String error) {
                            if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
                        }
                    });
                });
    }

    private void confirmDeleteConversation(YumiAgentConversationStore.Conversation conversation) {
        if (conversation == null || !conversationIdentityCurrent()) return;
        final int account = conversationAccount;
        final long owner = conversationOwner;
        YumiAgentConfirmationSheet.showForAccount(getParentActivity(), account, owner,
                YumiLocale.getString(R.string.YumiAiDeleteConversationTitle),
                YumiLocale.formatString("YumiAiDeleteConversationBody", R.string.YumiAiDeleteConversationBody,
                        flattenConfirmationText(getConversationTitle(conversation))),
                YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Delete), true,
                null, () -> {
                    if (!conversationIdentityCurrent(account, owner)) return;
                    stopConversationWork(conversation.id);
                    YumiAgentConversationStore.deleteConversation(account, conversation.id, new YumiAgentConversationStore.Callback<Boolean>() {
                        @Override public void onResult(Boolean result) {
                            if (!conversationIdentityCurrent(account, owner)) return;
                            if (TextUtils.equals(conversationId, conversation.id)) {
                                conversationId = null;
                                conversationReady = false;
                                messages.clear();
                                adapter.notifyDataSetChanged();
                                updateWelcomeVisibility();
                                updateComposerState();
                                createInitialConversation(account);
                            }
                            refreshConversationList();
                        }
                        @Override public void onError(String error) {
                            if (conversationIdentityCurrent(account, owner)) showHistoryError(error);
                        }
                    });
                });
    }

    /** Invalidates pending tools and model callbacks before the active transcript is cleared or deleted. */
    private void stopConversationWork(String targetConversationId) {
        if (!TextUtils.equals(conversationId, targetConversationId)) return;
        conversationReady = false;
        updateComposerState();
        if (agentRequest != null) {
            cancelAgentRequest();
            return;
        }
        agentRequestGeneration++;
        if (research != null) research.cancel();
    }

    private void showHistoryError(String error) {
        if (getParentActivity() == null) return;
        conversationReady = false;
        updateComposerState();
        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, error).show();
    }

    private void updateWelcomeVisibility() {
        if (welcomePanel == null || recyclerView == null) return;
        boolean show = messages.isEmpty();
        welcomePanel.setVisibility(show ? View.VISIBLE : View.GONE);
        recyclerView.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    private void updateComposerState() {
        if (sendButton == null || inputEditText == null) return;
        boolean hasText = !TextUtils.isEmpty(inputEditText.getText());
        boolean busy = research != null || agentRequest != null;
        boolean enabled = busy || conversationReady && !isAgentWorking && hasText;
        sendButton.setAlpha(enabled ? 1f : .42f);
        sendButton.setEnabled(enabled);
        sendButton.setImageResource(busy ? R.drawable.msg_cancel : R.drawable.ic_send);
        sendButton.setContentDescription(YumiLocale.getString(busy ? R.string.Stop : R.string.Send));
    }

    private void persistEntry(ChatEntry entry) {
        if (entry == null || !conversationReady || !conversationIdentityCurrent() || TextUtils.isEmpty(entry.text)) return;
        YumiAgentConversationStore.saveMessage(conversationAccount, conversationId, entry.id,
                entry.isAi ? YumiAgentConversationStore.ROLE_ASSISTANT : YumiAgentConversationStore.ROLE_USER,
                entry.text, entry.attachmentName, entry.attachmentMime, AgentTaskRunner.Source.references(entry.sources),
                new YumiAgentConversationStore.Callback<Boolean>() {
                    @Override public void onResult(Boolean saved) { refreshConversationList(); }
                    @Override public void onError(String error) { FileLog.e("Yumi AI history: " + error); }
                });
    }

    private void startVoiceInput() {
        if (getParentActivity() == null || voiceInputPending || !conversationReady || !conversationIdentityCurrent()) return;
        pendingVoiceAccount = conversationAccount;
        pendingVoiceOwner = conversationOwner;
        pendingVoiceConversationId = conversationId;
        voiceInputPending = true;
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, YumiLocale.getString(R.string.YumiAiVoicePrompt));
            startActivityForResult(intent, REQUEST_VOICE_INPUT);
        } catch (Exception e) {
            clearPendingVoiceInput();
            Toast.makeText(getParentActivity(), YumiLocale.getString(R.string.YumiAiVoiceUnavailable), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode == REQUEST_SEND_FILE) {
            handleSendFilePickerResult(resultCode, data);
            return;
        }
        if (requestCode == REQUEST_AVATAR_IMAGE) {
            if (resultCode == android.app.Activity.RESULT_OK && data != null && data.getData() != null) {
                if (pendingAvatarAccount != org.telegram.messenger.UserConfig.selectedAccount
                        || pendingAvatarOwner == 0 || pendingAvatarRequestGeneration != agentRequestGeneration
                        || pendingAvatarOwner != org.telegram.messenger.UserConfig.getInstance(pendingAvatarAccount).getClientUserId()) {
                    pendingAvatarAccount = -1;
                    pendingAvatarOwner = 0;
                    pendingAvatarRequestGeneration = -1;
                    appendAgentNotice(YumiLocale.getString(R.string.YumiAiAvatarAccountChanged));
                } else {
                    uploadAvatarFromUri(data.getData());
                }
            } else {
                pendingAvatarAccount = -1;
                pendingAvatarOwner = 0;
                pendingAvatarRequestGeneration = -1;
            }
            return;
        }
        if (requestCode == REQUEST_VOICE_INPUT) {
            int voiceAccount = pendingVoiceAccount;
            long voiceOwner = pendingVoiceOwner;
            String voiceConversation = pendingVoiceConversationId;
            clearPendingVoiceInput();
            if (destroyed) return;
            boolean sameConversation = voiceAccount == conversationAccount
                    && conversationIdentityCurrent(voiceAccount, voiceOwner)
                    && TextUtils.equals(voiceConversation, conversationId);
            if (!sameConversation) {
                if (getParentActivity() != null) Toast.makeText(getParentActivity(),
                        YumiLocale.getString(R.string.YumiAiVoiceDiscarded), Toast.LENGTH_SHORT).show();
                return;
            }
            ArrayList<String> results = data == null ? null : data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (resultCode == android.app.Activity.RESULT_OK && results != null && !results.isEmpty() && inputEditText != null) {
                inputEditText.setText(results.get(0));
                inputEditText.setSelection(inputEditText.length());
            }
        }
    }

    private void clearPendingVoiceInput() {
        pendingVoiceAccount = -1;
        pendingVoiceOwner = 0;
        pendingVoiceConversationId = null;
        voiceInputPending = false;
    }

    private void handleSendFilePickerResult(int resultCode, Intent data) {
        if (!pendingFileIdentityCurrent()) {
            discardPendingFileAction();
            return;
        }
        Uri uri = resultCode == android.app.Activity.RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) {
            finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFilePickerCanceled));
            return;
        }
        if (!"content".equalsIgnoreCase(uri.getScheme())) {
            finishPendingFileAction(YumiLocale.getString(R.string.YumiAiUnsupportedFileUri));
            return;
        }
        android.app.Activity activity = getParentActivity();
        if (activity == null || !pendingFileIdentityCurrent()) {
            discardPendingFileAction();
            return;
        }
        String mimeType = activity.getContentResolver().getType(uri);
        if (TextUtils.isEmpty(mimeType)) mimeType = "application/octet-stream";
        String displayName = getUriDisplayName(uri);
        if (TextUtils.isEmpty(displayName)) displayName = YumiLocale.getString(R.string.YumiAiAttachFile);
        displayName = flattenConfirmationText(displayName);
        if (displayName.length() > 160) displayName = displayName.substring(0, 157) + "…";

        final String selectedName = displayName;
        final String selectedMimeType = mimeType;
        final Uri selectedUri = uri;
        if (pendingFileThinkingEntry != null) {
            pendingFileThinkingEntry.attachmentName = selectedName;
            pendingFileThinkingEntry.attachmentMime = selectedMimeType;
            pendingFileThinkingEntry.text = YumiLocale.getString(R.string.YumiAiAttachFile) + " · " + selectedName + (TextUtils.isEmpty(pendingFileCaption) ? "" : "\n" + pendingFileCaption);
            int pendingPosition = messages.indexOf(pendingFileThinkingEntry);
            if (pendingPosition >= 0) adapter.notifyItemChanged(pendingPosition);
        }
        String caption = TextUtils.isEmpty(pendingFileCaption) ? YumiLocale.getString(R.string.YumiAiFileCaptionEmpty) : flattenConfirmationText(pendingFileCaption);
        String safeRecipient = flattenConfirmationText(pendingFileRecipient);
        org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(activity, pendingFileAccount, pendingFileOwner,
                YumiLocale.getString(R.string.YumiAiSendFileConfirmationTitle),
                YumiLocale.formatString("YumiAiSendFileConfirmationBody", R.string.YumiAiSendFileConfirmationBody,
                        safeRecipient, selectedName, flattenConfirmationText(selectedMimeType), caption),
                YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Send), false,
                () -> {
                    if (pendingFileIdentityCurrent()) finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFilePickerCanceled));
                    else discardPendingFileAction();
                }, () -> {
                    if (!pendingFileIdentityCurrent()) {
                        discardPendingFileAction();
                        return;
                    }
                    if (!YumiConfig.isAiEnabled() || !YumiConfig.isAiAgentSendMessagesEnabled()
                            || !YumiConfig.isAiAgentAccessFilesEnabled()) {
                        finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFilePermissionInfo));
                        return;
                    }
                    try {
                        org.telegram.messenger.SendMessagesHelper.prepareSendingDocument(
                                org.telegram.messenger.AccountInstance.getInstance(pendingFileAccount),
                                null, null, selectedUri, pendingFileCaption, selectedMimeType,
                                pendingFileDialogId, null, null, null, null, null,
                                true, 0, null, null, false);
                        finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFileQueued));
                    } catch (Exception e) {
                        FileLog.e(e);
                        finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFileQueueFailed));
                    }
                });
    }

    private String getUriDisplayName(Uri uri) {
        android.app.Activity activity = getParentActivity();
        if (activity == null || uri == null) return null;
        try (android.database.Cursor cursor = activity.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return uri.getLastPathSegment();
    }

    private String flattenConfirmationText(String value) {
        return flattenConfirmationText(value, 1200);
    }

    private String flattenConfirmationText(String value, int maxLength) {
        if (value == null) return "";
        StringBuilder safe = new StringBuilder(Math.min(value.length(), maxLength));
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\n' || c == '\r' || Character.isISOControl(c)) {
                safe.append(' ');
            } else if (c == '\u202A' || c == '\u202B' || c == '\u202D' || c == '\u202E' || c == '\u202C' ||
                    c == '\u2066' || c == '\u2067' || c == '\u2068' || c == '\u2069') {
                continue;
            } else {
                safe.append(c);
            }
            if (safe.length() >= maxLength) break;
        }
        return safe.toString().trim();
    }

    private void finishPendingFileAction(String result) {
        if (pendingFileRequestGeneration == agentRequestGeneration) isAgentWorking = false;
        completeThinkingEntry(pendingFileThinkingEntry, pendingFileThinkingPosition, result);
        clearPendingFileAction();
    }

    private void discardPendingFileAction() {
        if (pendingFileRequestGeneration == agentRequestGeneration) isAgentWorking = false;
        clearPendingFileAction();
    }

    private void clearPendingFileAction() {
        pendingFileDialogId = 0;
        pendingFileAccount = -1;
        pendingFileOwner = 0;
        pendingFileRequestGeneration = -1;
        pendingFileCaption = null;
        pendingFileRecipient = null;
        pendingFileThinkingEntry = null;
        pendingFileThinkingPosition = -1;
        composerFileEntry = null;
        updateComposerState();
    }

    private void startSendFilePicker(String recipient, String caption, long dialogId, ChatEntry entry, int position) {
        android.app.Activity activity = getParentActivity();
        if (!conversationIdentityCurrent()) {
            isAgentWorking = false;
            updateComposerState();
            return;
        }
        if (activity == null || dialogId == 0) {
            isAgentWorking = false;
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiFileChatUnavailable));
            return;
        }
        int captionLimit = org.telegram.messenger.MessagesController.getInstance(org.telegram.messenger.UserConfig.selectedAccount).getCaptionMaxLengthLimit();
        if (caption != null && caption.length() > captionLimit) {
            isAgentWorking = false;
            completeThinkingEntry(entry, position, YumiLocale.formatString("YumiAiFileCaptionTooLong",
                    R.string.YumiAiFileCaptionTooLong, captionLimit));
            return;
        }
        pendingFileDialogId = dialogId;
        pendingFileAccount = conversationAccount;
        pendingFileOwner = conversationOwner;
        pendingFileRequestGeneration = agentRequestGeneration;
        pendingFileCaption = caption == null ? "" : caption;
        pendingFileRecipient = getDialogDisplayName(pendingFileAccount, dialogId, recipient);
        pendingFileThinkingEntry = entry;
        pendingFileThinkingPosition = position;
            completeThinkingEntry(entry, position, YumiLocale.formatString("YumiAiChooseFileForRecipient",
                    R.string.YumiAiChooseFileForRecipient, flattenConfirmationText(recipient)));
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_SEND_FILE);
        } catch (Exception e) {
            FileLog.e(e);
            finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFilePickerOpenFailed));
        }
    }

    private void openRecipientPickerForFile() {
        if (!conversationIdentityCurrent()) {
            isAgentWorking = false;
            updateComposerState();
            return;
        }
        if (!conversationReady || isAgentWorking || !YumiConfig.isAiEnabled()
                || !YumiConfig.isAiAgentSendMessagesEnabled() || !YumiConfig.isAiAgentAccessFilesEnabled()) {
            appendAgentNotice(YumiLocale.getString(R.string.YumiAiFilePermissionInfo));
            return;
        }
        int account = conversationAccount;
        composerFileEntry = new ChatEntry(true, YumiLocale.getString(R.string.YumiAiFileRecipientMissing), true);
        messages.add(composerFileEntry);
        adapter.notifyItemInserted(messages.size() - 1);
        int entryPosition = messages.size() - 1;
        pendingFileAccount = account;
        pendingFileOwner = conversationOwner;
        pendingFileRequestGeneration = agentRequestGeneration;
        pendingFileThinkingEntry = composerFileEntry;
        pendingFileThinkingPosition = entryPosition;
        pendingFileCaption = inputEditText == null ? "" : inputEditText.getText().toString().trim();
        pendingFileRecipient = YumiLocale.getString(R.string.YumiAiTelegramChatLabel);
        isAgentWorking = true;
        updateComposerState();
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_DEFAULT);
        final boolean[] selected = {false};
        DialogsActivity picker = new DialogsActivity(args) {
            @Override
            public void onFragmentDestroy() {
                super.onFragmentDestroy();
                if (!selected[0] && composerFileEntry != null) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (pendingFileIdentityCurrent()) finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFileRecipientPickerCanceled));
                        else discardPendingFileAction();
                    });
                }
            }
        };
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
            if (dids == null || dids.isEmpty()) return false;
            long dialogId = dids.get(0).dialogId;
            if (!pendingFileIdentityCurrent()) {
                discardPendingFileAction();
                selected[0] = true;
                return true;
            }
            selected[0] = true;
            pendingFileDialogId = dialogId;
            pendingFileAccount = account;
            pendingFileRecipient = getDialogDisplayName(account, dialogId, YumiLocale.getString(R.string.YumiAiTelegramChatLabel));
            fragment.finishFragment();
            AndroidUtilities.runOnUIThread(() -> launchComposerFilePicker(account));
            return true;
        });
        presentFragment(picker);
    }

    private void launchComposerFilePicker(int account) {
        if (account != pendingFileAccount || !pendingFileIdentityCurrent() || getParentActivity() == null) {
            discardPendingFileAction();
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_SEND_FILE);
        } catch (Exception e) {
            FileLog.e(e);
            finishPendingFileAction(YumiLocale.getString(R.string.YumiAiFilePickerOpenFailed));
        }
    }

    private boolean pendingFileIdentityCurrent() {
        return pendingFileAccount >= 0 && pendingFileAccount < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && pendingFileAccount == conversationAccount && pendingFileOwner == conversationOwner
                && pendingFileOwner != 0 && pendingFileRequestGeneration == agentRequestGeneration
                && pendingFileAccount == org.telegram.messenger.UserConfig.selectedAccount
                && pendingFileOwner == org.telegram.messenger.UserConfig.getInstance(pendingFileAccount).getClientUserId();
    }

    private boolean conversationIdentityCurrent() {
        return !destroyed && conversationAccount >= 0 && conversationAccount < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && conversationOwner != 0 && conversationAccount == org.telegram.messenger.UserConfig.selectedAccount
                && conversationOwner == org.telegram.messenger.UserConfig.getInstance(conversationAccount).getClientUserId();
    }

    private boolean conversationIdentityCurrent(int account, long owner) {
        return account == conversationAccount && owner == conversationOwner && conversationIdentityCurrent();
    }

    private String getDialogDisplayName(int account, long dialogId, String fallback) {
        try {
            if (dialogId > 0) {
                TLRPC.User user = org.telegram.messenger.MessagesController.getInstance(account).getUser(dialogId);
                if (user != null) return org.telegram.messenger.UserObject.getUserName(user);
            } else if (dialogId < 0) {
                TLRPC.Chat chat = org.telegram.messenger.MessagesController.getInstance(account).getChat(-dialogId);
                if (chat != null && !TextUtils.isEmpty(chat.title)) return chat.title;
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return TextUtils.isEmpty(fallback) ? YumiLocale.getString(R.string.YumiAiTelegramChatLabel) : fallback;
    }

    private void chooseAvatarImage() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(intent, YumiLocale.getString(R.string.YumiAiChooseProfilePhoto)), REQUEST_AVATAR_IMAGE);
        } catch (Exception e) {
            FileLog.e(e);
            pendingAvatarAccount = -1;
            pendingAvatarOwner = 0;
            pendingAvatarRequestGeneration = -1;
            if (getParentActivity() != null) appendAgentNotice(YumiLocale.getString(R.string.YumiAiProfilePhotoPickerFailed));
        }
    }

    private void uploadAvatarFromUri(Uri uri) {
        android.app.Activity activity = getParentActivity();
        if (activity == null || uri == null) {
            pendingAvatarAccount = -1;
            pendingAvatarOwner = 0;
            pendingAvatarRequestGeneration = -1;
            return;
        }
        final int avatarAccount = pendingAvatarAccount;
        final long avatarOwner = pendingAvatarOwner;
        final int avatarGeneration = pendingAvatarRequestGeneration;
        ContentResolver contentResolver = activity.getContentResolver();
        org.telegram.messenger.Utilities.globalQueue.postRunnable(() -> {
            File avatarFile = new File(ApplicationLoader.applicationContext.getCacheDir(), "yumi_avatar_" + System.currentTimeMillis() + ".jpg");
            try (InputStream input = contentResolver.openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(avatarFile)) {
                if (input == null) throw new IllegalStateException(YumiLocale.getString(R.string.YumiAiProfilePhotoReadFailed));
                byte[] buffer = new byte[8192];
                int read;
                long totalBytes = 0;
                while ((read = input.read(buffer)) != -1) {
                    totalBytes += read;
                    if (totalBytes > 20L * 1024L * 1024L) throw new IllegalStateException(
                            YumiLocale.formatString("YumiAiProfilePhotoTooLarge", R.string.YumiAiProfilePhotoTooLarge, 20));
                    output.write(buffer, 0, read);
                }
                org.telegram.messenger.MediaController.PhotoEntry entry = new org.telegram.messenger.MediaController.PhotoEntry(0, 0, 0, avatarFile.getAbsolutePath(), 0, false, 0, 0, avatarFile.length());
                AndroidUtilities.runOnUIThread(() -> {
                    if (getParentActivity() == null || avatarAccount != org.telegram.messenger.UserConfig.selectedAccount
                            || avatarOwner == 0 || avatarGeneration != agentRequestGeneration
                            || avatarOwner != org.telegram.messenger.UserConfig.getInstance(avatarAccount).getClientUserId()) {
                        avatarFile.delete();
                        pendingAvatarAccount = -1;
                        pendingAvatarOwner = 0;
                        pendingAvatarRequestGeneration = -1;
                        return;
                    }
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), avatarAccount, avatarOwner,
                            YumiLocale.getString(R.string.YumiAiSetProfilePhotoTitle),
                            YumiLocale.getString(R.string.YumiAiSetProfilePhotoBody), YumiLocale.getString(R.string.Cancel),
                            YumiLocale.getString(R.string.YumiAiSetProfilePhotoAction), false, () -> {
                                avatarFile.delete();
                                pendingAvatarAccount = -1;
                                pendingAvatarOwner = 0;
                                pendingAvatarRequestGeneration = -1;
                            }, () -> {
                                if (avatarAccount != org.telegram.messenger.UserConfig.selectedAccount || avatarOwner == 0
                                        || avatarGeneration != agentRequestGeneration || avatarOwner != org.telegram.messenger.UserConfig.getInstance(avatarAccount).getClientUserId()) {
                                    avatarFile.delete();
                                    pendingAvatarAccount = -1;
                                    pendingAvatarOwner = 0;
                                    pendingAvatarRequestGeneration = -1;
                                    return;
                                }
                                if (!YumiConfig.isAiEnabled() || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    avatarFile.delete();
                                    pendingAvatarAccount = -1;
                                    pendingAvatarOwner = 0;
                                    pendingAvatarRequestGeneration = -1;
                                    appendAgentNotice(YumiLocale.getString(R.string.YumiAiProfilePhotoNotChanged));
                                    return;
                                }
                                org.telegram.messenger.utils.PhotoUtilities.setImageAsAvatar(entry, YumiAiCopilotActivity.this, () -> {
                                    avatarFile.delete();
                                    pendingAvatarAccount = -1;
                                    pendingAvatarOwner = 0;
                                    pendingAvatarRequestGeneration = -1;
                                    appendAgentNotice(YumiLocale.getString(R.string.YumiAiProfilePhotoUpdated));
                                });
                            });
                });
            } catch (Exception e) {
                FileLog.e(e);
                avatarFile.delete();
                AndroidUtilities.runOnUIThread(() -> {
                    pendingAvatarAccount = -1;
                    pendingAvatarOwner = 0;
                    pendingAvatarRequestGeneration = -1;
                    if (getParentActivity() != null) appendAgentNotice(YumiLocale.getString(R.string.YumiAiProfilePhotoReadFailed));
                });
            }
        });
    }

    private String getConversationTitle(YumiAgentConversationStore.Conversation conversation) {
        if (conversation == null || TextUtils.equals(conversation.title, YumiAgentConversationStore.DEFAULT_TITLE)) {
            return YumiLocale.getString(R.string.YumiAiNewChat);
        }
        return conversation.title;
    }

    private void sendMessage() {
        if (isAgentWorking || !conversationReady || !conversationIdentityCurrent()) return;
        if (!YumiConfig.isAiEnabled()) {
            appendAgentNotice(YumiLocale.getString(R.string.YumiAiDisabledNotice));
            return;
        }

        String text = inputEditText.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;
        inputEditText.setText("");

        ChatEntry userEntry = new ChatEntry(false, text);
        messages.add(userEntry);
        persistEntry(userEntry);
        int userPos = messages.size() - 1;
        adapter.notifyItemInserted(userPos);
        updateWelcomeVisibility();

        // Add thinking placeholder
        ChatEntry thinkingEntry = new ChatEntry(true, "✨ " + YumiLocale.getString(R.string.YumiAiAssistantWorking), true);
        messages.add(thinkingEntry);
        int thinkingPos = messages.size() - 1;
        adapter.notifyItemInserted(thinkingPos);
        recyclerView.scrollToPosition(thinkingPos);

        isAgentWorking = true;
        activeThinkingEntry = thinkingEntry;
        activeThinkingPosition = thinkingPos;
        updateComposerState();

        final int requestAccount = conversationAccount;
        final long requestOwner = conversationOwner;
        final int requestGeneration = ++agentRequestGeneration;
        agentRequest = YumiAgentEngine.executePromptWithContext(requestAccount, text, buildConversationContext(), new YumiAgentEngine.AgentCallback() {
            @Override
            public void onResponse(String agentResponse) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) return;
                    if (!conversationIdentityCurrent(requestAccount, requestOwner)) {
                        isAgentWorking = false;
                        updateComposerState();
                        return;
                    }
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, agentResponse);
                });
            }

            @Override
            public void onError(String error) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) return;
                    if (!conversationIdentityCurrent(requestAccount, requestOwner)) {
                        isAgentWorking = false;
                        updateComposerState();
                        return;
                    }
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiAgentError",
                            R.string.YumiAiAgentError, error));
                });
            }

            @Override
            public void onSendMessageDraft(String recipient, String draftText) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) return;
                    if (!conversationIdentityCurrent(requestAccount, requestOwner)) {
                        isAgentWorking = false;
                        updateComposerState();
                        return;
                    }
                    isAgentWorking = false;
                    if (completeThinkingEntry(thinkingEntry, thinkingPos,
                            YumiLocale.getString(R.string.YumiAiDraftTile) + " · " + recipient + "\n\n" + draftText)) {
                        editDraft(draftText, requestAccount);
                    }
                });
            }

            @Override
            public void onSendFileDraft(String recipient, String caption) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) return;
                    if (requestAccount != conversationAccount || !conversationIdentityCurrent()) {
                        isAgentWorking = false;
                        updateComposerState();
                        return;
                    }
                    if (!YumiConfig.isAiEnabled() || !YumiConfig.isAiAgentSendMessagesEnabled()
                            || !YumiConfig.isAiAgentAccessFilesEnabled()) {
                        isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiFilePermissionInfo));
                        return;
                    }
                    String normalizedRecipient = recipient == null ? "" : recipient.trim();
                    if (normalizedRecipient.isEmpty()) {
                        isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiFileRecipientMissing));
                        return;
                    }
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, normalizedRecipient);
                    if (target != null) {
                        startSendFilePicker(normalizedRecipient, caption, target.id, thinkingEntry, thinkingPos);
                        return;
                    }
                    if (normalizedRecipient.startsWith("@") && normalizedRecipient.length() > 1) {
                        int account = requestAccount;
                        String username = normalizedRecipient.substring(1);
                        org.telegram.messenger.MessagesController.getInstance(account).getUserNameResolver().resolve(username, resolvedDialogId -> {
                            if (requestGeneration != agentRequestGeneration) {
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                                return;
                            }
                            if (resolvedDialogId == null || resolvedDialogId == 0 || resolvedDialogId == Long.MAX_VALUE) {
                                isAgentWorking = false;
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiUserNotFound",
                                        R.string.YumiAiUserNotFound, username));
                                return;
                            }
                            if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                return;
                            }
                            startSendFilePicker(normalizedRecipient, caption, resolvedDialogId, thinkingEntry, thinkingPos);
                        });
                        return;
                    }
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiFileRecipientNotFound",
                            R.string.YumiAiFileRecipientNotFound, normalizedRecipient));
                });
            }

            @Override
            public void onSetUserBlocked(String user, boolean blocked) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    String normalizedUser = user == null ? "" : user.trim();
                    if (normalizedUser.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyUser));
                        return;
                    }
                    int targetAccount = requestAccount;
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, normalizedUser);
                    String displayName = target != null && target.id > 0
                            ? getDialogDisplayName(targetAccount, target.id, normalizedUser)
                            : normalizedUser;
                    if (getParentActivity() == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiConfirmationUnavailable));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiPendingBlock",
                            R.string.YumiAiPendingBlock,
                            YumiLocale.getString(blocked ? R.string.BlockUser : R.string.Unblock), displayName));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner,
                            YumiLocale.getString(blocked ? R.string.YumiAiConfirmBlockTitle : R.string.YumiAiConfirmUnblockTitle),
                            flattenConfirmationText(displayName), YumiLocale.getString(R.string.Cancel),
                            YumiLocale.getString(blocked ? R.string.BlockUser : R.string.Unblock), true,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (!conversationIdentityCurrent(targetAccount, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                YumiAgentEngine.setUserBlocked(targetAccount, requestOwner, normalizedUser, blocked, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) {
                                        AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result));
                                    }
                                    @Override public void onError(String error) {
                                        AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos,
                                                YumiLocale.formatString("YumiAiBlockChangeFailed", R.string.YumiAiBlockChangeFailed, error)));
                                    }
                                });
                            });
                });
            }

            @Override
            public void onOpenChat(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatNotOpened));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog dialog = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (dialog == null) {
                        String normalizedName = chatName == null ? "" : chatName.trim();
                        if (normalizedName.isEmpty()) {
                            completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyChat));
                            return;
                        }
                        if (normalizedName.startsWith("@") && normalizedName.length() > 1) {
                            int account = requestAccount;
                            String username = normalizedName.substring(1);
                            org.telegram.messenger.MessagesController.getInstance(account).getUserNameResolver().resolve(username, resolvedDialogId -> {
                                if (requestGeneration != agentRequestGeneration) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                                    return;
                                }
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatNotOpened));
                                    return;
                                }
                                if (resolvedDialogId == null || resolvedDialogId == 0 || resolvedDialogId == Long.MAX_VALUE) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiUserNotFound",
                                            R.string.YumiAiUserNotFound, username));
                                    return;
                                }
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiOpenUsername",
                                        R.string.YumiAiOpenUsername, username));
                                Bundle args = new Bundle();
                                if (resolvedDialogId > 0) args.putLong("user_id", resolvedDialogId);
                                else args.putLong("chat_id", -resolvedDialogId);
                                presentFragment(new ChatActivity(args));
                            });
                            return;
                        }
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiOpenChatSearch",
                                R.string.YumiAiOpenChatSearch, chatName));
                        DialogsActivity dialogsActivity = new DialogsActivity(new Bundle());
                        dialogsActivity.setInitialSearchString(normalizedName);
                        presentFragment(dialogsActivity);
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiOpenChat",
                            R.string.YumiAiOpenChat, chatName));
                    Bundle args = new Bundle();
                    if (dialog.id > 0) args.putLong("user_id", dialog.id);
                    else args.putLong("chat_id", -dialog.id);
                    presentFragment(new ChatActivity(args));
                });
            }

            @Override
            public void onOpenProfile(String userName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiProfileNotOpened));
                        return;
                    }
                    isAgentWorking = false;
                    String normalizedName = userName == null ? "" : userName.trim();
                    if (normalizedName.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyProfile));
                        return;
                    }
                    TLRPC.Dialog dialog = YumiAgentEngine.findDialog(requestAccount, normalizedName);
                    if (dialog != null) {
                        openProfile(dialog.id, normalizedName, thinkingEntry, thinkingPos);
                        return;
                    }
                    if (normalizedName.startsWith("@") && normalizedName.length() > 1) {
                        int account = requestAccount;
                        String username = normalizedName.substring(1);
                        org.telegram.messenger.MessagesController.getInstance(account).getUserNameResolver().resolve(username, resolvedDialogId -> {
                            if (requestGeneration != agentRequestGeneration) {
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                                return;
                            }
                            if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiProfileNotOpened));
                                return;
                            }
                            if (resolvedDialogId == null || resolvedDialogId == 0 || resolvedDialogId == Long.MAX_VALUE) {
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiUserNotFound",
                                        R.string.YumiAiUserNotFound, username));
                                return;
                            }
                            openProfile(resolvedDialogId, normalizedName, thinkingEntry, thinkingPos);
                        });
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiOpenProfileSearch",
                            R.string.YumiAiOpenProfileSearch, normalizedName));
                    DialogsActivity dialogsActivity = new DialogsActivity(new Bundle());
                    dialogsActivity.setInitialSearchString(normalizedName);
                    presentFragment(dialogsActivity);
                });
            }

            @Override
            public void onOpenSettings(String section) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    String normalized = section == null ? "" : section.toLowerCase(Locale.ROOT);
                    if (normalized.contains("ghost") || normalized.contains("невид")
                            || normalized.contains("призрак") || normalized.contains("привид")
                            || normalized.contains("geistermodus") || normalized.contains("anti-delete")
                            || normalized.contains("antidelete") || normalized.contains("deleted archive")
                            || normalized.contains("deleted messages") || normalized.contains("view-once")
                            || normalized.contains("view once") || normalized.contains("one-time media")
                            || normalized.contains("one time media") || normalized.contains("одноразов")
                            || normalized.contains("архів видален") || normalized.contains("видалені повідомлення")
                            || normalized.contains("архив удалён") || normalized.contains("архив удален")
                            || normalized.contains("удалённые сообщения") || normalized.contains("удаленные сообщения")
                            || normalized.contains("einmalmedien") || normalized.contains("einmaligen ansicht")
                            || normalized.contains("gelöschte nachrichten") || normalized.contains("gelöschter nachrichten")
                            || normalized.contains("yumigram gallery storage") || normalized.contains("галереї yumigram")
                            || normalized.contains("галерее yumigram") || normalized.contains("galeriespeicher von yumigram")) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiSettingsNoResults));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiOpenSettings",
                            R.string.YumiAiOpenSettings, section));
                    if (normalized.contains("ai") || normalized.contains("ии") || ((normalized.contains("voice") || normalized.contains("transcription") || normalized.contains("голос") || normalized.contains("транск")) && !normalized.contains("call") && !normalized.contains("звон"))) presentFragment(new YumiAiSettingsActivity());
                    else if (normalized.contains("privacy") || normalized.contains("приват")) presentFragment(new PrivacySettingsActivity());
                    else if (normalized.contains("notification") || normalized.contains("уведом")) presentFragment(new NotificationsSettingsActivity());
                    else if (normalized.contains("data") || normalized.contains("storage") || normalized.contains("данн") || normalized.contains("памят")) presentFragment(new DataSettingsActivity());
                    else if (normalized.contains("device") || normalized.contains("session") || normalized.contains("устрой") || normalized.contains("сеанс") || normalized.contains("активн")) presentFragment(new SessionsActivity(SessionsActivity.TYPE_DEVICES));
                    else if (normalized.contains("folder") || normalized.contains("filter") || normalized.contains("папк") || normalized.contains("фильтр")) presentFragment(new FiltersSetupActivity());
                    else if (normalized.contains("archive") || normalized.contains("архив")) presentFragment(new ArchiveSettingsActivity());
                    else if (normalized.contains("language") || normalized.contains("язык")) presentFragment(new LanguageSelectActivity());
                    else if (normalized.contains("theme") || normalized.contains("тема") || normalized.contains("темы") || normalized.contains("темн")) presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC));
                    else if (normalized.contains("player") || normalized.contains("music") || normalized.contains("spotify") || normalized.contains("плеер") || normalized.contains("музык")) presentFragment(new YumiPlayerSettingsActivity());
                    else if (normalized.contains("interface") || normalized.contains("appearance") || normalized.contains("интерфейс") || normalized.contains("внешн") || normalized.contains("оформлен")) presentFragment(new YumiInterfaceSettingsActivity());
                    else if (normalized.contains("lite") || normalized.contains("performance") || normalized.contains("анимац") || normalized.contains("производитель")) presentFragment(new LiteModeSettingsActivity());
                    else if (normalized.contains("sticker") || normalized.contains("emoji") || normalized.contains("стикер") || normalized.contains("эмодзи")) presentFragment(new StickersActivity(org.telegram.messenger.MediaDataController.TYPE_IMAGE, null));
                    else if (normalized.contains("proxy") || normalized.contains("прокс")) presentFragment(new ProxyListActivity());
                    else if (normalized.contains("call") || normalized.contains("звон")) presentFragment(new CallLogActivity());
                    else if (normalized.contains("profile") || normalized.contains("account") || normalized.contains("username") || normalized.contains("avatar") || normalized.contains("nickname") || normalized.contains("профил") || normalized.contains("аккаунт") || normalized.contains("обліков") || normalized.contains("аватар") || normalized.contains("нік") || normalized.contains("ник") || normalized.contains("біо") || normalized.contains("bio")) {
                        Bundle args = new Bundle();
                        args.putLong("user_id", org.telegram.messenger.UserConfig.getInstance(requestAccount).getClientUserId());
                        presentFragment(new ProfileActivity(args));
                    } else if (normalized.contains("chat") || normalized.contains("dialog") || normalized.contains("чат") || normalized.contains("діалог")) {
                        presentFragment(new DialogsActivity(new Bundle()));
                    } else presentFragment(new SettingsActivity());
                });
            }

            @Override
            public void onOpenContacts() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenContacts));
                    presentFragment(new ContactsActivity(new Bundle()));
                });
            }

            @Override
            public void onCreateContact() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    if (getParentActivity() == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCreateContactUnavailable));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCreateContact));
                    new NewContactBottomSheet(YumiAiCopilotActivity.this, getParentActivity()).show();
                });
            }

            @Override
            public void onOpenCallLog() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenCallLog));
                    presentFragment(new CallLogActivity());
                });
            }

            @Override
            public void onOpenSavedMessages() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenSavedMessages));
                    Bundle args = new Bundle();
                    args.putLong("user_id", org.telegram.messenger.UserConfig.getInstance(requestAccount).getClientUserId());
                    presentFragment(new ChatActivity(args));
                });
            }

            @Override
            public void onOpenArchive() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenArchive));
                    Bundle args = new Bundle();
                    args.putInt("folderId", 1);
                    presentFragment(new DialogsActivity(args));
                });
            }

            @Override
            public void onCreateGroup() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    int account = requestAccount;
                    if (org.telegram.messenger.MessagesController.getInstance(account).isFrozen()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCreateGroupFrozen));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCreateGroup));
                    presentFragment(new GroupCreateActivity(new Bundle()));
                });
            }

            @Override
            public void onCreateChannel() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    int account = requestAccount;
                    if (org.telegram.messenger.MessagesController.getInstance(account).isFrozen()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCreateChannelFrozen));
                        return;
                    }
                    Bundle args = new Bundle();
                    args.putInt("step", 0);
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCreateChannel));
                    presentFragment(new ChannelCreateActivity(args));
                });
            }

            @Override
            public void onSuggestReply(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration
                            || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos,
                                YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    if (TextUtils.isEmpty(chatName) || TextUtils.isEmpty(chatName.trim())) {
                        isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyReplyChat));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiPreparingReplies));
                    YumiAgentEngine.generateSmartReplySuggestions(conversationAccount, chatName, new YumiAgentEngine.AgentCallback() {
                        @Override public void onResponse(String result) {
                            AndroidUtilities.runOnUIThread(() -> {
                                if (requestGeneration != agentRequestGeneration
                                        || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(R.string.YumiAiActionCancelled));
                                    return;
                                }
                                isAgentWorking = false;
                                completeThinkingEntry(thinkingEntry, thinkingPos, result);
                            });
                        }
                        @Override public void onError(String error) {
                            AndroidUtilities.runOnUIThread(() -> {
                                if (requestGeneration != agentRequestGeneration
                                        || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(R.string.YumiAiActionCancelled));
                                    return;
                                }
                                isAgentWorking = false;
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiReplySuggestionsFailed", R.string.YumiAiReplySuggestionsFailed, error));
                            });
                        }
                    });
                });
            }

            @Override
            public void onSearchWeb(String query) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration
                            || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos,
                                YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    String trimmed = query == null ? "" : query.trim();
                    if (trimmed.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyWebSearch));
                        return;
                    }
                    String url = "https://www.google.com/search?q=" + Uri.encode(trimmed);
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiWebSearchPending", R.string.YumiAiWebSearchPending, trimmed));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmWebSearchTitle),
                            flattenConfirmationText(trimmed), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Open), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration
                                        || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                if (!org.telegram.messenger.yumigram.ai.AgentPermissionManager
                                        .canSendActions(requestAccount, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionDeniedSearch));
                                    return;
                                }
                                Browser.openUrl(getParentActivity(), Uri.parse(url));
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiWebSearchOpened));
                            });
                });
            }

            @Override
            public void onOpenUrl(String rawUrl) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration
                            || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos,
                                YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    String value = rawUrl == null ? "" : rawUrl.trim();
                    Uri uri = Uri.parse(value);
                    String scheme = uri.getScheme();
                    if (TextUtils.isEmpty(value) || TextUtils.isEmpty(uri.getHost()) ||
                            !TextUtils.isEmpty(uri.getUserInfo()) ||
                            !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenLinkInvalid));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenLinkPending));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmOpenLinkTitle),
                            flattenConfirmationText(uri.getHost()) + "\n" + flattenConfirmationText(uri.toString()), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Open), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration
                                        || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                if (!org.telegram.messenger.yumigram.ai.AgentPermissionManager
                                        .canSendActions(requestAccount, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenLinkDenied));
                                    return;
                                }
                                Browser.openUrl(getParentActivity(), uri);
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiOpenLinkDone));
                            });
                });
            }

            @Override
            public void onStartCall(String userQuery, boolean video) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    isAgentWorking = false;
                    String targetName = userQuery == null ? "" : userQuery.trim();
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCallNotStarted));
                        return;
                    }
                    if (targetName.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyCallTarget));
                        return;
                    }
                    int account = requestAccount;
                    TLRPC.Dialog dialog = YumiAgentEngine.findDialog(requestAccount, targetName);
                    Runnable confirmCall = () -> {
                        if (requestGeneration != agentRequestGeneration
                                || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                            completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCallNotStarted));
                            return;
                        }
                        TLRPC.User user = dialog == null ? null : org.telegram.messenger.MessagesController.getInstance(account).getUser(dialog.id);
                        if (user == null && targetName.startsWith("@")) {
                            org.telegram.messenger.MessagesController.getInstance(account).getUserNameResolver().resolve(targetName.substring(1), resolvedDialogId -> {
                                if (requestGeneration != agentRequestGeneration
                                        || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCallNotStarted));
                                    return;
                                }
                                if (resolvedDialogId == null || resolvedDialogId <= 0 || resolvedDialogId == Long.MAX_VALUE) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCallUserNotFound));
                                    return;
                                }
                                startConfirmedCall(account, resolvedDialogId, targetName, video, thinkingEntry, thinkingPos);
                            });
                            return;
                        }
                        if (user == null || user.id == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId()) {
                            completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCallOtherTelegramUserOnly));
                            return;
                        }
                        startConfirmedCall(account, user.id, targetName, video, thinkingEntry, thinkingPos);
                    };
                    String callType = YumiLocale.getString(video ? R.string.YumiAiCallTypeVideo : R.string.YumiAiCallTypeVoice);
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiCallPending", R.string.YumiAiCallPending, callType));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmCallTitle),
                            YumiLocale.formatString("YumiAiCallPreview", R.string.YumiAiCallPreview, callType, flattenConfirmationText(targetName)), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Call), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), confirmCall);
                });
            }

            private void startConfirmedCall(int account, long userId, String targetName, boolean video, ChatEntry thinkingEntry, int thinkingPos) {
                if (requestGeneration != agentRequestGeneration
                        || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCallNotStarted));
                    return;
                }
                TLRPC.User user = org.telegram.messenger.MessagesController.getInstance(account).getUser(userId);
                if (user == null) {
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCallUserUnavailable));
                    return;
                }
                TLRPC.UserFull userFull = org.telegram.messenger.MessagesController.getInstance(account).getUserFull(userId);
                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiCallStarting", R.string.YumiAiCallStarting, targetName));
                org.telegram.ui.Components.voip.VoIPHelper.startCall(user, video, userFull != null && userFull.video_calls_available,
                        getParentActivity(), userFull, org.telegram.messenger.AccountInstance.getInstance(account));
            }

            @Override
            public void onRenameChat(String chatName, String newTitle) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog dialog = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (dialog == null || dialog.id == 0 || org.telegram.messenger.DialogObject.isEncryptedDialog(dialog.id) || TextUtils.isEmpty(newTitle)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiRenameChatInvalid));
                        return;
                    }
                    int account = requestAccount;
                    if (dialog.id > 0) {
                        TLRPC.User user = org.telegram.messenger.MessagesController.getInstance(account).getUser(dialog.id);
                        if (user == null || !user.contact) {
                            completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiRenameContactOnly));
                            return;
                        }
                    }
                    long dialogId = dialog.id;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiRenameChatPending",
                            R.string.YumiAiRenameChatPending, flattenConfirmationText(chatName)));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner,
                            YumiLocale.getString(dialogId > 0 ? R.string.YumiAiRenameContactTitle : R.string.YumiAiRenameGroupTitle),
                            YumiLocale.formatString("YumiAiRenamePreview", R.string.YumiAiRenamePreview,
                                    flattenConfirmationText(chatName), flattenConfirmationText(newTitle)), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Rename), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(R.string.YumiAiActionCancelled));
                                    return;
                                }
                                YumiAgentEngine.confirmRenameChat(account, dialogId, newTitle, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result)); }
                                    @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, error)); }
                                });
                            });
                });
            }

            @Override
            public void onUpdateProfile(String firstName, String lastName, String bio) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    isAgentWorking = false;
                    StringBuilder changes = new StringBuilder();
                    if (!TextUtils.isEmpty(firstName)) changes.append(YumiLocale.formatString("YumiAiProfileFirstName",
                            R.string.YumiAiProfileFirstName, flattenConfirmationText(firstName))).append('\n');
                    if (!TextUtils.isEmpty(lastName)) changes.append(YumiLocale.formatString("YumiAiProfileLastName",
                            R.string.YumiAiProfileLastName, flattenConfirmationText(lastName))).append('\n');
                    if (!TextUtils.isEmpty(bio)) changes.append(YumiLocale.formatString("YumiAiProfileBio",
                            R.string.YumiAiProfileBio, flattenConfirmationText(bio)));
                    if (changes.length() == 0) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiProfileFieldMissing));
                        return;
                    }
                    int account = requestAccount;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiProfileChangePending));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmProfileTitle),
                            changes.toString(), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Save), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(R.string.YumiAiActionCancelled));
                                    return;
                                }
                                YumiAgentEngine.confirmProfileUpdate(account, firstName, lastName, bio, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result)); }
                                    @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, error)); }
                                });
                            });
                });
            }

            @Override
            public void onResearch(String query, String chat, boolean yesterday, int daysBack,
                                   String fromDate, String toDate) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (destroyed || !messages.contains(thinkingEntry) || research != null) return;
                    agentRequest = null;
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)
                            || !YumiConfig.isAiAgentReadChatEnabled()) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiResearchStopped));
                        return;
                    }
                    final AgentTaskRunner[] taskRef = new AgentTaskRunner[1];
                    AgentTaskRunner task = new AgentTaskRunner(requestAccount, text, new AgentTaskRunner.Listener() {
                        @Override public void review(java.util.List<AgentTaskRunner.Source> sources, String model) {
                            AgentTaskRunner currentTask = taskRef[0];
                            if (currentTask == null || research != currentTask) return;
                            if (destroyed || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)
                                    || getParentActivity() == null || !messages.contains(thinkingEntry)) {
                                currentTask.cancel();
                                return;
                            }
                            boolean[] selected = new boolean[sources.size()];
                            String[] labels = new String[sources.size()];
                            for (int i = 0; i < sources.size(); i++) {
                                AgentTaskRunner.Source source = sources.get(i);
                                labels[i] = sourceLabel(source) + "\n" + researchExcerpt(source.text, 280);
                            }
                            thinkingEntry.text = YumiLocale.getString(R.string.YumiResearchReview);
                            int currentPosition = messages.indexOf(thinkingEntry);
                            if (currentPosition >= 0) adapter.notifyItemChanged(currentPosition);
                            sourceReview = new android.app.AlertDialog.Builder(getParentActivity())
                                    .setTitle(researchSelectionTitle(thinkingEntry.text, model, selected))
                                    .setMultiChoiceItems(labels, selected, (dialog, which, checked) -> {
                                        selected[which] = checked;
                                        boolean any = false;
                                        for (boolean choice : selected) any |= choice;
                                        android.app.AlertDialog alert = (android.app.AlertDialog) dialog;
                                        alert.setTitle(researchSelectionTitle(thinkingEntry.text, model, selected));
                                        alert.getButton(-1).setEnabled(any);
                                    })
                                    .setNeutralButton(YumiLocale.getString(R.string.YumiResearchSelectAll), null)
                                    .setNegativeButton(YumiLocale.getString(R.string.Cancel), (d, i) -> currentTask.cancel())
                                    .setOnCancelListener(d -> currentTask.cancel())
                                    .setPositiveButton(YumiLocale.getString(R.string.Continue), (d, i) -> {
                                        if (research != currentTask || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                            currentTask.cancel();
                                            return;
                                        }
                                        sourceReview = null;
                                        thinkingEntry.text = YumiLocale.getString(R.string.YumiResearchAnalyzing);
                                        int updatedPosition = messages.indexOf(thinkingEntry);
                                        if (updatedPosition >= 0) adapter.notifyItemChanged(updatedPosition);
                                        currentTask.analyze(selected);
                                    }).show();
                            sourceReview.getButton(-1).setEnabled(false);
                            sourceReview.getButton(-3).setOnClickListener(v -> {
                                boolean selectAll = false;
                                for (boolean choice : selected) if (!choice) { selectAll = true; break; }
                                for (int i = 0; i < selected.length; i++) {
                                    selected[i] = selectAll;
                                    sourceReview.getListView().setItemChecked(i, selectAll);
                                }
                                sourceReview.setTitle(researchSelectionTitle(thinkingEntry.text, model, selected));
                                sourceReview.getButton(-1).setEnabled(selectAll);
                                sourceReview.getButton(-3).setText(YumiLocale.getString(selectAll
                                        ? R.string.YumiResearchClearSelection : R.string.YumiResearchSelectAll));
                            });
                        }

                        @Override public void progress(String accumulatedAnswer) {
                            if (destroyed || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)
                                    || !messages.contains(thinkingEntry)) return;
                            thinkingEntry.text = accumulatedAnswer;
                            int currentPosition = messages.indexOf(thinkingEntry);
                            if (currentPosition >= 0) adapter.notifyItemChanged(currentPosition);
                        }

                        @Override public void finish(String answer, java.util.List<AgentTaskRunner.Source> sources, boolean cancelled) {
                            AgentTaskRunner currentTask = taskRef[0];
                            if (currentTask == null || research != currentTask) return;
                            research = null;
                            if (sourceReview != null) sourceReview.dismiss();
                            sourceReview = null;
                            if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                            if (destroyed) return;
                            if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                // The selected account may have changed while research was running.
                                // Clear the transient spinner in this view, but do not attach any
                                // sources or persist a result under a different account identity.
                                completeThinkingEntry(thinkingEntry, thinkingPos,
                                        YumiLocale.getString(R.string.YumiResearchStopped));
                                return;
                            }
                            thinkingEntry.sources = AgentTaskRunner.Source.restore(requestAccount,
                                    AgentTaskRunner.Source.references(sources));
                            completeThinkingEntry(thinkingEntry, thinkingPos, answer != null ? answer :
                                    YumiLocale.getString(cancelled ? R.string.YumiResearchStopped : R.string.NoResult));
                        }
                    });
                    taskRef[0] = task;
                    research = task;
                    thinkingEntry.text = YumiLocale.getString(R.string.YumiResearchSearching);
                    int currentPosition = messages.indexOf(thinkingEntry);
                    if (currentPosition >= 0) adapter.notifyItemChanged(currentPosition);
                    updateComposerState();
                    task.start(query, chat, yesterday, daysBack, fromDate, toDate);
                });
            }

            @Override
            public void onSearchMessages(String query, String chat) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    YumiAgentEngine.searchMessages(query, chat, this);
                });
            }

            @Override
            public void onReactToMessage(String query, String chat, String reaction) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    YumiAgentEngine.searchMessagesForReaction(query, chat, reaction, this);
                });
            }

            @Override
            public void onForwardMessage(String query, String chat, String recipient) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    YumiAgentEngine.searchMessagesForForward(query, chat, recipient, this);
                });
            }

            @Override
            public void onReplyToMessage(String query, String chat, String text) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    YumiAgentEngine.searchMessagesForReply(query, chat, text, this);
                });
            }

            @Override
            public void onTogglePinMessage(String query, String chat) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    YumiAgentEngine.searchMessagesForPin(query, chat, this);
                });
            }

            @Override
            public void onSearchResults(int account, String chat, ArrayList<TLRPC.Message> results) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || account != requestAccount
                            || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
                        return;
                    }
                    isAgentWorking = false;
                    if (getParentActivity() == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsUnavailable));
                        return;
                    }
                    if (results == null || results.isEmpty()) { completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiNothingFound)); return; }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiMessagesFound", R.string.YumiAiMessagesFound, results.size()));
                    CharSequence[] labels = new CharSequence[Math.min(20, results.size())];
                    for (int i = 0; i < labels.length; i++) {
                        TLRPC.Message message = results.get(i);
                        String text = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
                        if (text.length() > 80) text = text.substring(0, 77) + "…";
                        labels[i] = flattenConfirmationText(getMessageChatTitle(message, account) + ": " + text);
                    }
                    new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiAiSearchResults))
                            .setItems(labels, (d, which) -> {
                                if (requestGeneration != agentRequestGeneration || account != requestAccount
                                        || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
                                    return;
                                }
                                if (which < 0 || which >= results.size()) return;
                                TLRPC.Message message = results.get(which);
                                long dialogId = message.dialog_id;
                                if (dialogId == 0 && message.peer_id != null) dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
                                if (dialogId == 0 && !TextUtils.isEmpty(chat)) {
                                    TLRPC.Dialog target = YumiAgentEngine.findDialog(account, chat);
                                    if (target != null) dialogId = target.id;
                                }
                                Bundle args = new Bundle();
                                if (dialogId > 0) args.putLong("user_id", dialogId);
                                else if (dialogId < 0) args.putLong("chat_id", -dialogId);
                                args.putInt("message_id", message.id);
                                presentFragment(new ChatActivity(args));
                            }).setNegativeButton(YumiLocale.getString(R.string.Close), null).show();
                });
            }

            @Override
            public void onReactionMessageResults(int account, String chat, String reaction, ArrayList<TLRPC.Message> results) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || account != requestAccount
                            || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    if (getParentActivity() == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsUnavailable));
                        return;
                    }
                    if (results == null || results.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChooseReaction", R.string.YumiAiChooseReaction, results.size(), reaction));
                    CharSequence[] labels = new CharSequence[Math.min(20, results.size())];
                    for (int i = 0; i < labels.length; i++) {
                        TLRPC.Message message = results.get(i);
                        String body = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
                        if (body.length() > 90) body = body.substring(0, 87) + "…";
                        labels[i] = getMessageChatTitle(message) + " · " + body;
                    }
                    new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiAiChooseMessage))
                            .setItems(labels, (dialog, which) -> {
                                if (account != requestAccount || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
                                    return;
                                }
                                if (which < 0 || which >= labels.length) return;
                                TLRPC.Message message = results.get(which);
                                long dialogId = message.dialog_id;
                                if (dialogId == 0 && message.peer_id != null) dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
                                if (dialogId == 0 && !TextUtils.isEmpty(chat)) {
                                    TLRPC.Dialog target = YumiAgentEngine.findDialog(account, chat);
                                    if (target != null) dialogId = target.id;
                                }
                                if (dialogId == 0) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCouldNotResolveMessageChat));
                                    return;
                                }
                                long targetDialogId = dialogId;
                                String messageText = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : message.message;
                                String preview = flattenConfirmationText(messageText);
                                if (preview.length() > 300) preview = preview.substring(0, 297) + "…";
                                String recipientForReaction = flattenConfirmationText(getDialogDisplayName(account, targetDialogId, chat));
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiReactionPending",
                                        R.string.YumiAiReactionPending, reaction));
                                org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmReactionTitle),
                                        YumiLocale.formatString("YumiAiReactionConfirmationBody", R.string.YumiAiReactionConfirmationBody,
                                                recipientForReaction, preview, reaction),
                                        YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Add), false,
                                        () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                            if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                                    || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                                return;
                                            }
                                            YumiAgentEngine.confirmReactToMessage(account, targetDialogId, message, message.message, reaction, new YumiAgentEngine.AgentCallback() {
                                                @Override public void onResponse(String result) {
                                                    AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result));
                                                }
                                                @Override public void onError(String error) {
                                                    AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos,
                                                            YumiLocale.formatString("YumiAiReactionFailed", R.string.YumiAiReactionFailed, error)));
                                                }
                                            });
                                        });
                            }).setNegativeButton(YumiLocale.getString(R.string.Close), null).show();
                });
            }

            @Override
            public void onForwardMessageResults(int account, String sourceChat, String recipient, ArrayList<TLRPC.Message> results) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || account != requestAccount
                            || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiForwardNotDone));
                        return;
                    }
                    isAgentWorking = false;
                    if (getParentActivity() == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiForwardScreenClosed));
                        return;
                    }
                    if (results == null || results.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
                        return;
                    }
                    TLRPC.Dialog localTarget = YumiAgentEngine.findDialog(account, recipient);
                    if (localTarget != null) {
                        showForwardMessagePicker(account, requestOwner, sourceChat, recipient, getDialogDisplayName(account, localTarget.id, recipient), localTarget.id, results, thinkingEntry, thinkingPos);
                        return;
                    }
                    if (recipient != null && recipient.trim().startsWith("@") && recipient.trim().length() > 1) {
                        String username = recipient.trim().substring(1);
                        org.telegram.messenger.MessagesController.getInstance(account).getUserNameResolver().resolve(username, targetDialogId -> {
                            if (requestGeneration != agentRequestGeneration) {
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                                return;
                            }
                            if (targetDialogId == null || targetDialogId == 0 || targetDialogId == Long.MAX_VALUE) {
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound",
                                        R.string.YumiAiChatNotFound, "@" + username));
                                return;
                            }
                            if (account != requestAccount || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiForwardNotDone));
                                return;
                            }
                            showForwardMessagePicker(account, requestOwner, sourceChat, recipient, getDialogDisplayName(account, targetDialogId, recipient), targetDialogId, results, thinkingEntry, thinkingPos);
                        });
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiRecipientChatAmbiguous));
                });
            }

            @Override
            public void onReplyMessageResults(int account, String chat, String text, ArrayList<TLRPC.Message> results) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || account != requestAccount
                            || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    showReplyMessagePicker(account, requestOwner, chat, text, results, thinkingEntry, thinkingPos);
                });
            }

            @Override
            public void onPinMessageResults(int account, String chat, ArrayList<TLRPC.Message> results) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || account != requestAccount
                            || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    showPinMessagePicker(account, requestOwner, chat, results, thinkingEntry, thinkingPos);
                });
            }

            @Override
            public void onDeleteMessage(String query, String chat) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                        return;
                    }
                    YumiAgentEngine.searchMessagesForDeletion(query, chat, this);
                });
            }

            @Override
            public void onDeleteMessageResults(int account, String chat, ArrayList<TLRPC.Message> results) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || account != requestAccount
                            || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
                        return;
                    }
                    isAgentWorking = false;
                    if (getParentActivity() == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsUnavailable));
                        return;
                    }
                    if (results == null || results.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiSelectMessagesToDelete", R.string.YumiAiSelectMessagesToDelete, results.size()));
                    CharSequence[] labels = new CharSequence[Math.min(20, results.size())];
                    for (int i = 0; i < labels.length; i++) {
                        TLRPC.Message message = results.get(i);
                        String text = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
                        if (text.length() > 90) text = text.substring(0, 87) + "…";
                        labels[i] = flattenConfirmationText(getMessageChatTitle(message, account) + " · " +
                                (message.out ? YumiLocale.getString(R.string.YumiAiYouPrefix) : "") + text);
                    }
                    new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiAiChooseMessage))
                            .setItems(labels, (dialog, which) -> {
                                if (account != requestAccount || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
                                    return;
                                }
                                if (which < 0 || which >= labels.length) return;
                                TLRPC.Message message = results.get(which);
                                long dialogId = message.dialog_id;
                                if (dialogId == 0 && message.peer_id != null) dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
                                if (dialogId == 0 && !TextUtils.isEmpty(chat)) {
                                    TLRPC.Dialog target = YumiAgentEngine.findDialog(account, chat);
                                    if (target != null) dialogId = target.id;
                                }
                                if (dialogId == 0) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiCouldNotResolveMessageChat));
                                    return;
                                }
                                long targetDialogId = dialogId;
                                String scope = YumiLocale.getString(message.out ? R.string.YumiAiDeleteScopeEveryone : R.string.YumiAiDeleteScopeAccount);
                                String deletePreview = flattenConfirmationText(TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : message.message);
                                if (deletePreview.length() > 700) deletePreview = deletePreview.substring(0, 697) + "…";
                                org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmDeleteMessageTitle),
                                        YumiLocale.formatString("YumiAiDeleteMessageBody", R.string.YumiAiDeleteMessageBody, deletePreview, scope), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Delete), true,
                                        () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                            if (account != requestAccount || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                                if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                                return;
                                            }
                                            completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiDeletingMessage));
                                            YumiAgentEngine.confirmDeleteMessage(account, targetDialogId, message.id, message.message, message.out, new YumiAgentEngine.AgentCallback() {
                                                @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result)); }
                                                @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, error)); }
                                            });
                                        });
                            }).setNegativeButton(YumiLocale.getString(R.string.Close), null).show();
                });
            }

            @Override
            public void onEditMessage(String query, String chat, String newText) {
                if (requestGeneration != agentRequestGeneration) {
                    AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos,
                            YumiLocale.getString(R.string.YumiAiActionCancelled)));
                    return;
                }
                if (TextUtils.isEmpty(newText)) {
                    isAgentWorking = false;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyReplacementText));
                    return;
                }
                YumiAgentEngine.searchMessages(query, chat, new YumiAgentEngine.AgentCallback() {
                    @Override public void onResponse(String text) { AndroidUtilities.runOnUIThread(() -> { if (requestGeneration != agentRequestGeneration) { completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)); return; } isAgentWorking = false; completeThinkingEntry(thinkingEntry, thinkingPos, text); }); }
                    @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> { if (requestGeneration != agentRequestGeneration) { completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)); return; } isAgentWorking = false; completeThinkingEntry(thinkingEntry, thinkingPos, error); }); }
                    @Override public void onSearchResults(int resultAccount, String resultChat, ArrayList<TLRPC.Message> results) {
                        AndroidUtilities.runOnUIThread(() -> {
                            if (requestGeneration != agentRequestGeneration || resultAccount != requestAccount
                                    || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled));
                                return;
                            }
                            showEditMessagePicker(resultAccount, requestOwner, requestGeneration,
                                    resultChat, results, newText, thinkingEntry, thinkingPos);
                        });
                    }
                });
            }

            @Override
            public void onToggleMute(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (target == null) { completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound", R.string.YumiAiChatNotFound, chatName)); return; }
                    int account = requestAccount;
                    boolean currentlyMuted = org.telegram.messenger.MessagesController.getInstance(account).isDialogMuted(target.id, 0);
                    boolean desiredMuted = !currentlyMuted;
                    String action = YumiLocale.getString(currentlyMuted ? R.string.UnmuteNotifications : R.string.MuteNotifications);
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiPendingChatAction", R.string.YumiAiPendingChatAction, action, chatName));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, action + "?",
                            flattenConfirmationText(chatName), YumiLocale.getString(R.string.Cancel), action, false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                org.telegram.messenger.MessagesController controller = org.telegram.messenger.MessagesController.getInstance(account);
                                if (controller.getDialog(target.id) == null) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString(
                                            "YumiAiChatNotFound", R.string.YumiAiChatNotFound, flattenConfirmationText(chatName)));
                                    return;
                                }
                                boolean isMutedNow = controller.isDialogMuted(target.id, 0);
                                if (isMutedNow != desiredMuted) {
                                    org.telegram.messenger.NotificationsController.getInstance(account).muteDialog(target.id, 0, desiredMuted);
                                }
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(desiredMuted
                                        ? R.string.YumiAiNotificationsDisabled : R.string.YumiAiNotificationsEnabled));
                            });
                });
            }

            @Override
            public void onSetAvatar() {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiAvatarAccountChanged));
                        return;
                    }
                    isAgentWorking = false;
                    pendingAvatarAccount = requestAccount;
                    pendingAvatarOwner = requestOwner;
                    pendingAvatarRequestGeneration = requestGeneration;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiAvatarPickerOpening));
                    chooseAvatarImage();
                });
            }

            @Override
            public void onTogglePin(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (target == null) { completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound", R.string.YumiAiChatNotFound, chatName)); return; }
                    boolean desiredPinned = !target.pinned;
                    String action = desiredPinned ? YumiLocale.getString(R.string.PinToTop) : YumiLocale.getString(R.string.UnpinFromTop);
                    int account = requestAccount;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiPendingChatAction", R.string.YumiAiPendingChatAction, action, chatName));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner,
                            YumiLocale.formatString("YumiAiConfirmChatPinTitle", R.string.YumiAiConfirmChatPinTitle, action),
                            flattenConfirmationText(chatName), YumiLocale.getString(R.string.Cancel), action, false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiPinNotChanged)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                org.telegram.messenger.MessagesController controller = org.telegram.messenger.MessagesController.getInstance(account);
                                TLRPC.Dialog current = controller.getDialog(target.id);
                                if (current == null) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiPinChangeFailed));
                                    return;
                                }
                                if (current.pinned == desiredPinned) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(
                                            desiredPinned ? R.string.YumiAiPinRequested : R.string.YumiAiUnpinRequested));
                                    return;
                                }
                                boolean updated = controller.pinDialog(target.id, desiredPinned, controller.getInputPeer(target.id), 0);
                                completeThinkingEntry(thinkingEntry, thinkingPos, updated
                                        ? YumiLocale.getString(desiredPinned ? R.string.YumiAiPinRequested : R.string.YumiAiUnpinRequested)
                                        : YumiLocale.getString(R.string.YumiAiPinChangeFailed));
                            });
                });
            }

            @Override
            public void onArchiveChat(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (target == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound", R.string.YumiAiChatNotFound, chatName));
                        return;
                    }
                    boolean archive = target.folder_id != 1;
                    String action = YumiLocale.getString(archive ? R.string.YumiAiArchiveMove : R.string.YumiAiArchiveReturn);
                    int account = requestAccount;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiPendingChatAction", R.string.YumiAiPendingChatAction, action, chatName));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner,
                            YumiLocale.formatString("YumiAiConfirmChatArchiveTitle", R.string.YumiAiConfirmChatArchiveTitle, action),
                            flattenConfirmationText(chatName), YumiLocale.getString(R.string.Cancel), action, false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                org.telegram.messenger.MessagesController controller = org.telegram.messenger.MessagesController.getInstance(account);
                                TLRPC.Dialog current = controller.getDialog(target.id);
                                if (current == null) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatReadStateNotChanged));
                                    return;
                                }
                                if ((current.folder_id == 1) == archive) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(archive ? R.string.YumiAiArchiveMoved : R.string.YumiAiArchiveReturned));
                                    return;
                                }
                                int folderId = archive ? 1 : 0;
                                int result = controller.addDialogToFolder(target.id, folderId, 0, 0);
                                completeThinkingEntry(thinkingEntry, thinkingPos,
                                        result > 0
                                                ? YumiLocale.getString(archive ? R.string.YumiAiArchiveMoved : R.string.YumiAiArchiveReturned)
                                                : YumiLocale.getString(R.string.YumiAiFolderChangeFailed));
                            });
                });
            }

            @Override
            public void onMarkChatRead(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatReadStateNotChanged));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (target == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound", R.string.YumiAiChatNotFound, chatName));
                        return;
                    }
                    if (org.telegram.messenger.DialogObject.isEncryptedDialog(target.id)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSecretMarkReadUnsupported));
                        return;
                    }
                    if (target.top_message <= 0) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiNoMessageToMarkRead));
                        return;
                    }
                    int account = requestAccount;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiMarkReadPending", R.string.YumiAiMarkReadPending, chatName));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmMarkReadTitle),
                            YumiLocale.formatString("YumiAiMarkReadConfirmationBody", R.string.YumiAiMarkReadConfirmationBody,
                                    flattenConfirmationText(chatName)), YumiLocale.getString(R.string.Cancel),
                            YumiLocale.getString(R.string.YumiAiMarkReadAction), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatReadStateNotChanged));
                                    return;
                                }
                                TLRPC.Dialog current = org.telegram.messenger.MessagesController.getInstance(account).getDialog(target.id);
                                if (current == null || current.top_message <= 0) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiNoMessageToMarkRead));
                                    return;
                                }
                                YumiAgentEngine.confirmMarkChatRead(account, target.id, current.top_message, new YumiAgentEngine.AgentCallback() {
                                @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result)); }
                                @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, error)); }
                                });
                            });
                });
            }

            @Override
            public void onMarkChatUnread(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (target == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound", R.string.YumiAiChatNotFound, chatName));
                        return;
                    }
                    int account = requestAccount;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiMarkUnreadPending", R.string.YumiAiMarkUnreadPending, chatName));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiConfirmMarkUnreadTitle),
                            flattenConfirmationText(chatName), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.YumiAiMarkUnreadAction), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                org.telegram.messenger.MessagesController controller = org.telegram.messenger.MessagesController.getInstance(account);
                                TLRPC.Dialog current = controller.getDialog(target.id);
                                if (current == null) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatUnreadStateNotChanged));
                                    return;
                                }
                                if (current.unread_mark) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatUnreadQueued));
                                    return;
                                }
                                controller.markDialogAsUnread(target.id, controller.getInputPeer(target.id), 0);
                                completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatUnreadQueued));
                            });
                });
            }

            @Override
            public void onSetUsername(String username) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiUsernameNotChanged));
                        return;
                    }
                    isAgentWorking = false;
                    int account = requestAccount;
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiUsernameChangePending));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner,
                            YumiLocale.getString(R.string.YumiAiConfirmUsernameTitle),
                            "@" + flattenConfirmationText(username.replace("@", "")), YumiLocale.getString(R.string.Cancel),
                            YumiLocale.getString(R.string.YumiAiUsernameChangeAction), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner)) {
                                    if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiUsernameNotChanged));
                                    return;
                                }
                                YumiAgentEngine.confirmUsername(account, username, new YumiAgentEngine.AgentCallback() {
                                @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result)); }
                                @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, error)); }
                                });
                            });
                });
            }

            @Override
            public void onSetAppSetting(String setting, boolean enabled) {
                onSetAppSettings(java.util.Collections.singletonList(
                        new YumiAgentEngine.SettingChange(setting, enabled)));
            }

            @Override
            public void onSetAppSettings(List<YumiAgentEngine.SettingChange> changes) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos,
                                YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    if (changes == null || changes.isEmpty() || changes.size() > 8) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiUnknownSetting));
                        return;
                    }
                    LinkedHashMap<String, Boolean> expected = new LinkedHashMap<>();
                    LinkedHashMap<String, Boolean> target = new LinkedHashMap<>();
                    StringBuilder preview = new StringBuilder();
                    int changedCount = 0;
                    for (YumiAgentEngine.SettingChange change : changes) {
                        String label = change == null ? null : YumiSettingsRegistry.title(change.setting);
                        Boolean before = change == null ? null : YumiSettingsRegistry.getBoolean(change.setting);
                        if (label == null || before == null || expected.containsKey(change.setting)) {
                            completeThinkingEntry(thinkingEntry, thinkingPos,
                                    YumiLocale.getString(R.string.YumiAiUnknownSetting));
                            return;
                        }
                        expected.put(change.setting, before);
                        target.put(change.setting, change.enabled);
                        if (before == change.enabled) continue;
                        changedCount++;
                        if (preview.length() > 0) preview.append('\n');
                        preview.append(YumiLocale.formatString("YumiAiSettingChangePreview",
                                R.string.YumiAiSettingChangePreview, label,
                                YumiLocale.getString(before ? R.string.YumiOn : R.string.YumiOff),
                                YumiLocale.getString(change.enabled ? R.string.YumiOn : R.string.YumiOff)));
                    }
                    if (preview.length() == 0) {
                        completeThinkingEntry(thinkingEntry, thinkingPos,
                                YumiLocale.formatString("YumiAiSettingsBatchAlreadyValue",
                                        R.string.YumiAiSettingsBatchAlreadyValue, changes.size()));
                        return;
                    }
                    final int changesToApply = changedCount;
                    completeThinkingEntry(thinkingEntry, thinkingPos,
                            YumiLocale.formatString("YumiAiSettingsBatchPreview",
                                    R.string.YumiAiSettingsBatchPreview, changesToApply));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner,
                            YumiLocale.getString(R.string.YumiAiSettingsBatchTitle), preview.toString(),
                            YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Apply), false,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSettingsBatchCancelled)), () -> {
                                if (!org.telegram.messenger.yumigram.ai.AgentPermissionManager
                                        .canChangeSettings(requestAccount, requestOwner)
                                        || requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSettingPermissionDenied));
                                    return;
                                }
                                for (Map.Entry<String, Boolean> original : expected.entrySet()) {
                                    Boolean current = YumiSettingsRegistry.getBoolean(original.getKey());
                                    if (current == null || current.booleanValue() != original.getValue()) {
                                        completeThinkingEntry(thinkingEntry, thinkingPos,
                                                YumiLocale.formatString("YumiAiSettingStale",
                                                        R.string.YumiAiSettingStale,
                                                        YumiSettingsRegistry.title(original.getKey())));
                                        return;
                                    }
                                }
                                if (YumiSettingsRegistry.applyBooleanChanges(expected, target)) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.formatString("YumiAiSettingsBatchApplied",
                                                    R.string.YumiAiSettingsBatchApplied, changesToApply));
                                } else {
                                    completeThinkingEntry(thinkingEntry, thinkingPos,
                                            YumiLocale.getString(R.string.YumiAiSettingsBatchFailed));
                                }
                            });
                });
            }

            @Override
            public void onFindChats(String query) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    if (TextUtils.isEmpty(query) || TextUtils.isEmpty(query.trim())) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiFindChatsHint));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiSearchingChats", R.string.YumiAiSearchingChats, query.trim()));
                    DialogsActivity dialogsActivity = new DialogsActivity(new Bundle());
                    dialogsActivity.setInitialSearchString(query.trim());
                    presentFragment(dialogsActivity);
                });
            }

            @Override
            public void onDeleteChat(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatNotDeleted));
                        return;
                    }
                    isAgentWorking = false;
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, chatName);
                    if (target == null) { completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound", R.string.YumiAiChatNotFound, chatName)); return; }
                    int account = requestAccount;
                    String effect = YumiLocale.getString(target.id < 0
                            ? R.string.YumiAiDeleteGroupChatEffect : R.string.YumiAiDeletePersonalChatEffect);
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiDeleteChatPending",
                            R.string.YumiAiDeleteChatPending, flattenConfirmationText(chatName)));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiDeleteChatTitle),
                            "«" + flattenConfirmationText(chatName) + "»\n\n" + effect, YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Delete), true,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner)) {
                                    if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiChatNotDeleted));
                                    return;
                                }
                                if (org.telegram.messenger.MessagesController.getInstance(account).getDialog(target.id) == null) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString(
                                            "YumiAiChatNotFound", R.string.YumiAiChatNotFound, flattenConfirmationText(chatName)));
                                    return;
                                }
                                YumiAgentEngine.confirmDeleteDialog(account, target.id, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result)); }
                                    @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, error)); }
                                });
                            });
                });
            }

            @Override
            public void onClearChatHistory(String chatName) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(requestAccount, requestOwner)) {
                        if (requestGeneration == agentRequestGeneration) isAgentWorking = false;
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                        return;
                    }
                    isAgentWorking = false;
                    String normalizedChat = chatName == null ? "" : chatName.trim();
                    if (normalizedChat.isEmpty()) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiSpecifyHistoryChat));
                        return;
                    }
                    TLRPC.Dialog target = YumiAgentEngine.findDialog(requestAccount, normalizedChat);
                    if (target == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiChatNotFound", R.string.YumiAiChatNotFound, flattenConfirmationText(normalizedChat)));
                        return;
                    }
                    int account = requestAccount;
                    if (org.telegram.messenger.DialogObject.isEncryptedDialog(target.id)) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiClearSecretHistoryUnsupported));
                        return;
                    }
                    if (getParentActivity() == null) {
                        completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiClearHistoryUnavailable));
                        return;
                    }
                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString("YumiAiClearHistoryPending",
                            R.string.YumiAiClearHistoryPending, flattenConfirmationText(normalizedChat)));
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), requestAccount, requestOwner, YumiLocale.getString(R.string.YumiAiClearHistoryTitle),
                            YumiLocale.getString(R.string.YumiAiClearHistoryPreview), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.YumiAiClearHistoryAction), true,
                            () -> completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, requestOwner) || !YumiConfig.isAiEnabled()
                                        || !YumiConfig.isAiAgentSendMessagesEnabled()) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                if (org.telegram.messenger.MessagesController.getInstance(account).getDialog(target.id) == null) {
                                    completeThinkingEntry(thinkingEntry, thinkingPos, YumiLocale.formatString(
                                            "YumiAiChatNotFound", R.string.YumiAiChatNotFound, flattenConfirmationText(normalizedChat)));
                                    return;
                                }
                                YumiAgentEngine.confirmClearChatHistory(account, target.id, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, result)); }
                                    @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> completeThinkingEntry(thinkingEntry, thinkingPos, error)); }
                                });
                            });
                });
            }
        });
        updateComposerState();
    }

    private String buildConversationContext() {
        ArrayList<org.telegram.messenger.yumigram.ai.AgentContextManager.Turn> turns = new ArrayList<>();
        // sendMessage() appends the prompt and a thinking placeholder before building context.
        // Exclude both: the prompt is sent separately, and the placeholder is UI-only.
        int end = Math.max(0, messages.size() - 2);
        for (int i = 0; i < end; i++) {
            ChatEntry entry = messages.get(i);
            if (entry.isThinking || TextUtils.isEmpty(entry.text)) continue;
            turns.add(new org.telegram.messenger.yumigram.ai.AgentContextManager.Turn(entry.isAi, entry.text));
        }
        return org.telegram.messenger.yumigram.ai.AgentContextManager.build(turns, 10, 3600, 700);
    }

    private String getMessageChatTitle(TLRPC.Message message) {
        return getMessageChatTitle(message, org.telegram.messenger.UserConfig.selectedAccount);
    }

    private String getMessageChatTitle(TLRPC.Message message, int account) {
        if (message == null) return YumiLocale.getString(R.string.YumiAiGenericChat);
        long dialogId = message.dialog_id;
        if (dialogId == 0 && message.peer_id != null) dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
        if (dialogId > 0) {
            TLRPC.User user = org.telegram.messenger.MessagesController.getInstance(account).getUser(dialogId);
            return user == null ? YumiLocale.getString(R.string.YumiAiPersonalChat) : org.telegram.messenger.UserObject.getUserName(user);
        }
        if (dialogId < 0) {
            TLRPC.Chat chat = org.telegram.messenger.MessagesController.getInstance(account).getChat(-dialogId);
            return chat == null ? YumiLocale.getString(R.string.YumiAiGroupOrChannel) : chat.title;
        }
        return YumiLocale.getString(R.string.YumiAiGenericChat);
    }

    private void openProfile(long dialogId, String displayName, ChatEntry entry, int position) {
        Bundle args = new Bundle();
        if (dialogId > 0) args.putLong("user_id", dialogId);
        else if (dialogId < 0) args.putLong("chat_id", -dialogId);
        else {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiProfileCouldNotResolve));
            return;
        }
        completeThinkingEntry(entry, position, YumiLocale.formatString("YumiAiOpenProfile", R.string.YumiAiOpenProfile, displayName));
        presentFragment(new ProfileActivity(args));
    }

    private void showForwardMessagePicker(int account, long owner, String sourceChat, String recipient, String recipientDisplayName, long targetDialogId, ArrayList<TLRPC.Message> results, ChatEntry entry, int position) {
        final int requestGeneration = agentRequestGeneration;
        if (!conversationIdentityCurrent(account, owner)) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiForwardNotDone));
            return;
        }
        if (getParentActivity() == null) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiForwardScreenClosed));
            return;
        }
        if (results == null || results.isEmpty()) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
            return;
        }
        completeThinkingEntry(entry, position, YumiLocale.formatString("YumiAiSelectMessagesToForward", R.string.YumiAiSelectMessagesToForward, results.size(), recipientDisplayName));
        CharSequence[] labels = new CharSequence[Math.min(20, results.size())];
        for (int i = 0; i < labels.length; i++) {
            TLRPC.Message message = results.get(i);
            String body = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
            if (body.length() > 90) body = body.substring(0, 87) + "…";
            labels[i] = getMessageChatTitle(message) + " · " + body;
        }
        new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiAiChooseMessage))
                .setItems(labels, (dialog, which) -> {
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, owner)) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiForwardNotDone));
                        return;
                    }
                    if (which < 0 || which >= labels.length) return;
                    TLRPC.Message message = results.get(which);
                    long resolvedSourceDialogId = message.dialog_id;
                    if (resolvedSourceDialogId == 0 && message.peer_id != null) resolvedSourceDialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
                    if (resolvedSourceDialogId == 0 && !TextUtils.isEmpty(sourceChat)) {
                        TLRPC.Dialog source = YumiAgentEngine.findDialog(account, sourceChat);
                        if (source != null) resolvedSourceDialogId = source.id;
                    }
                    if (resolvedSourceDialogId == 0) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiCouldNotResolveMessageChat));
                        return;
                    }
                    final long sourceDialogId = resolvedSourceDialogId;
                    if (org.telegram.messenger.DialogObject.isEncryptedDialog(sourceDialogId) || org.telegram.messenger.DialogObject.isEncryptedDialog(targetDialogId)) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSecretForwardUnsupported));
                        return;
                    }
                    String body = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
                    if (body.length() > 500) body = body.substring(0, 497) + "…";
                    String sourceName = getDialogDisplayName(account, sourceDialogId, sourceChat);
                    String targetName = flattenConfirmationText(recipientDisplayName);
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), account, owner, YumiLocale.getString(R.string.YumiAiForwardTitle),
                            YumiLocale.formatString("YumiAiForwardPreview", R.string.YumiAiForwardPreview,
                                    flattenConfirmationText(sourceName), targetName, body),
                            YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Forward), false,
                            () -> completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, owner)) {
                                    completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiForwardNotDone));
                                    return;
                                }
                                if (!YumiConfig.isAiEnabled() || !org.telegram.messenger.yumigram.ai.AgentPermissionManager.canSendActions(account, owner)) {
                                    completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiForwardDisabled));
                                    return;
                                }
                                YumiAgentEngine.forwardMessage(account, sourceDialogId, message, targetDialogId, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) {
                                        AndroidUtilities.runOnUIThread(() -> {
                                            if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner)) completeThinkingEntry(entry, position, result);
                                        });
                                    }
                                    @Override public void onError(String error) {
                                        AndroidUtilities.runOnUIThread(() -> {
                                            if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner)) completeThinkingEntry(entry, position,
                                                    YumiLocale.formatString("YumiAiForwardFailed", R.string.YumiAiForwardFailed, error));
                                        });
                                    }
                                });
                            });
                })
                .setNegativeButton(YumiLocale.getString(R.string.Close), null)
                .show();
    }

    private void showPinMessagePicker(int account, long owner, String chat, ArrayList<TLRPC.Message> results, ChatEntry entry, int position) {
        final int requestGeneration = agentRequestGeneration;
        isAgentWorking = false;
        if (!conversationIdentityCurrent(account, owner)) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
            return;
        }
        if (getParentActivity() == null) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSearchResultsUnavailable));
            return;
        }
        if (results == null || results.isEmpty()) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
            return;
        }
        completeThinkingEntry(entry, position, YumiLocale.formatString("YumiAiSelectMessageToPin", R.string.YumiAiSelectMessageToPin, results.size()));
        CharSequence[] labels = new CharSequence[Math.min(20, results.size())];
        for (int i = 0; i < labels.length; i++) {
            TLRPC.Message message = results.get(i);
            String body = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
            if (body.length() > 90) body = body.substring(0, 87) + "…";
            labels[i] = flattenConfirmationText(getMessageChatTitle(message, account) + (message.pinned
                    ? " · " + YumiLocale.getString(R.string.YumiAiPinnedMarker) + " · " : " · ") + body);
        }
        new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiAiChooseMessage))
                .setItems(labels, (dialog, which) -> {
                    if (which < 0 || which >= labels.length) return;
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, owner)) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiMessageNotChanged));
                        return;
                    }
                    TLRPC.Message message = results.get(which);
                    long dialogId = message.dialog_id;
                    if (dialogId == 0 && message.peer_id != null) dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
                    if (dialogId == 0 && !TextUtils.isEmpty(chat)) {
                        TLRPC.Dialog target = YumiAgentEngine.findDialog(account, chat);
                        if (target != null) dialogId = target.id;
                    }
                    if (dialogId == 0 || org.telegram.messenger.DialogObject.isEncryptedDialog(dialogId)) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiCouldNotResolveMessageChat));
                        return;
                    }
                    final long targetDialogId = dialogId;
                    boolean unpin = message.pinned;
                    String body = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
                    if (body.length() > 500) body = body.substring(0, 497) + "…";
                    String action = YumiLocale.getString(unpin ? R.string.YumiAiUnpinAction : R.string.YumiAiPinAction);
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), account, owner,
                            YumiLocale.getString(R.string.YumiAiConfirmMessagePinTitle),
                            YumiLocale.formatString("YumiAiPinConfirmationBody", R.string.YumiAiPinConfirmationBody,
                                    flattenConfirmationText(getDialogDisplayName(account, targetDialogId, chat)), action, body),
                            YumiLocale.getString(R.string.Cancel), unpin ? YumiLocale.getString(R.string.UnpinFromTop) : YumiLocale.getString(R.string.PinToTop), false,
                            () -> completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiPinNotChanged)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, owner)
                                        || !YumiConfig.isAiEnabled() || !org.telegram.messenger.yumigram.ai.AgentPermissionManager.canSendActions(account, owner)) {
                                    completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiActionPermissionChanged));
                                    return;
                                }
                                completeThinkingEntry(entry, position, YumiLocale.getString(unpin
                                        ? R.string.YumiAiUnpinningMessage : R.string.YumiAiPinningMessage));
                                YumiAgentEngine.confirmPinMessage(account, targetDialogId, message, message.message, unpin, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) {
                                        AndroidUtilities.runOnUIThread(() -> {
                                            if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner)) completeThinkingEntry(entry, position, result);
                                        });
                                    }
                                    @Override public void onError(String error) {
                                        AndroidUtilities.runOnUIThread(() -> {
                                            if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner)) completeThinkingEntry(entry, position, error);
                                        });
                                    }
                                });
                            });
                }).setNegativeButton(YumiLocale.getString(R.string.Close), null).show();
    }

    private void showReplyMessagePicker(int account, long owner, String chat, String replyText, ArrayList<TLRPC.Message> results, ChatEntry entry, int position) {
        final int requestGeneration = agentRequestGeneration;
        isAgentWorking = false;
        if (!conversationIdentityCurrent(account, owner)) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
            return;
        }
        if (getParentActivity() == null) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiReplyNotSent));
            return;
        }
        if (results == null || results.isEmpty()) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
            return;
        }
        completeThinkingEntry(entry, position, YumiLocale.formatString("YumiAiChooseReply", R.string.YumiAiChooseReply, results.size()));
        CharSequence[] labels = new CharSequence[Math.min(20, results.size())];
        for (int i = 0; i < labels.length; i++) {
            TLRPC.Message message = results.get(i);
            String body = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
            if (body.length() > 90) body = body.substring(0, 87) + "…";
            labels[i] = flattenConfirmationText(getMessageChatTitle(message, account) + " · " + body);
        }
        new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiAiChooseMessage))
                .setItems(labels, (dialog, which) -> {
                    if (which < 0 || which >= labels.length) return;
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, owner)) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiReplyNotSent));
                        return;
                    }
                    TLRPC.Message message = results.get(which);
                    long dialogId = message.dialog_id;
                    if (dialogId == 0 && message.peer_id != null) dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
                    if (dialogId == 0 && !TextUtils.isEmpty(chat)) {
                        TLRPC.Dialog target = YumiAgentEngine.findDialog(account, chat);
                        if (target != null) dialogId = target.id;
                    }
                    if (dialogId == 0) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiCouldNotResolveMessageChat));
                        return;
                    }
                    if (org.telegram.messenger.DialogObject.isEncryptedDialog(dialogId)) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSecretReplyUnsupported));
                        return;
                    }
                    final long targetDialogId = dialogId;
                    String sourceText = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
                    if (sourceText.length() > 500) sourceText = sourceText.substring(0, 497) + "…";
                    String replyPreview = flattenConfirmationText(replyText, 5000);
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), account, owner, YumiLocale.getString(R.string.YumiAiReplyTitle),
                            YumiLocale.formatString("YumiAiReplyPreview", R.string.YumiAiReplyPreview,
                                    flattenConfirmationText(getDialogDisplayName(account, targetDialogId, chat)), sourceText, replyPreview),
                            YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.YumiAiSendReplyAction), false,
                            () -> completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, owner)) {
                                    completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiReplyNotSent));
                                    return;
                                }
                                if (!YumiConfig.isAiEnabled() || !org.telegram.messenger.yumigram.ai.AgentPermissionManager.canSendActions(account, owner)) {
                                    completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiReplyDisabled));
                                    return;
                                }
                                completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSendingReply));
                                YumiAgentEngine.replyToMessage(account, targetDialogId, message, replyText, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) {
                                        AndroidUtilities.runOnUIThread(() -> {
                                            if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner)) completeThinkingEntry(entry, position, result);
                                        });
                                    }
                                    @Override public void onError(String error) {
                                        AndroidUtilities.runOnUIThread(() -> {
                                            if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner)) completeThinkingEntry(entry, position,
                                                    YumiLocale.formatString("YumiAiReplyFailed", R.string.YumiAiReplyFailed, error));
                                        });
                                    }
                                });
                            });
                }).setNegativeButton(YumiLocale.getString(R.string.Close), null).show();
    }

    private void showEditMessagePicker(int account, long owner, int requestGeneration, String chat,
                                       ArrayList<TLRPC.Message> results, String newText,
                                       ChatEntry entry, int position) {
        if (requestGeneration != agentRequestGeneration) return;
        isAgentWorking = false;
        if (!conversationIdentityCurrent(account, owner)
                || !org.telegram.messenger.yumigram.ai.AgentPermissionManager.canSendActions(account, owner)) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSearchResultsClosed));
            return;
        }
        if (getParentActivity() == null) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiSearchResultsUnavailable));
            return;
        }
        if (results == null || results.isEmpty()) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
            return;
        }
        ArrayList<TLRPC.Message> editableResults = new ArrayList<>();
        for (TLRPC.Message message : results) if (message.out) editableResults.add(message);
        if (editableResults.isEmpty()) {
            completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiNoMessagesFound));
            return;
        }
        completeThinkingEntry(entry, position, YumiLocale.formatString("YumiAiChooseEdit", R.string.YumiAiChooseEdit, editableResults.size()));
        CharSequence[] labels = new CharSequence[Math.min(20, editableResults.size())];
        for (int i = 0; i < labels.length; i++) {
            TLRPC.Message message = editableResults.get(i);
            String body = TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : flattenConfirmationText(message.message);
            if (body.length() > 90) body = body.substring(0, 87) + "…";
            labels[i] = flattenConfirmationText(getMessageChatTitle(message, account) + " · " +
                    (message.out ? YumiLocale.getString(R.string.YumiAiYouPrefix) : "") + body);
        }
        new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiAiChooseMessage))
                .setItems(labels, (dialog, which) -> {
                    if (which < 0 || which >= labels.length) return;
                    if (requestGeneration != agentRequestGeneration || !conversationIdentityCurrent(account, owner)
                            || !org.telegram.messenger.yumigram.ai.AgentPermissionManager.canSendActions(account, owner)) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiMessageNotChanged));
                        return;
                    }
                    TLRPC.Message message = editableResults.get(which);
                    long dialogId = message.dialog_id;
                    if (dialogId == 0 && message.peer_id != null) dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(message.peer_id);
                    if (dialogId == 0 && !TextUtils.isEmpty(chat)) {
                        TLRPC.Dialog target = YumiAgentEngine.findDialog(account, chat);
                        if (target != null) dialogId = target.id;
                    }
                    if (dialogId == 0) {
                        completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiCouldNotResolveMessageChat));
                        return;
                    }
                    long targetDialogId = dialogId;
                    String oldText = flattenConfirmationText(TextUtils.isEmpty(message.message) ? YumiLocale.getString(R.string.YumiAiMessageWithoutText) : message.message);
                    if (oldText.length() > 500) oldText = oldText.substring(0, 497) + "…";
                    String newTextPreview = flattenConfirmationText(newText);
                    if (newTextPreview.length() > 500) newTextPreview = newTextPreview.substring(0, 497) + "…";
                    org.telegram.ui.Components.YumiAgentConfirmationSheet.showForAccount(getParentActivity(), account, owner, YumiLocale.getString(R.string.YumiAiEditTitle),
                            YumiLocale.formatString("YumiAiEditPreview", R.string.YumiAiEditPreview, oldText, newTextPreview), YumiLocale.getString(R.string.Cancel), YumiLocale.getString(R.string.Save), false,
                            () -> completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiActionCancelled)), () -> {
                                if (requestGeneration != agentRequestGeneration
                                        || !org.telegram.messenger.yumigram.ai.AgentPermissionManager.canSendActions(account, owner)) {
                                    completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiMessageNotChanged));
                                    return;
                                }
                                completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiEditingMessage));
                                YumiAgentEngine.confirmEditMessage(account, targetDialogId, message.id, message.message, newText, new YumiAgentEngine.AgentCallback() {
                                    @Override public void onResponse(String result) { AndroidUtilities.runOnUIThread(() -> {
                                        if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner))
                                            completeThinkingEntry(entry, position, result);
                                    }); }
                                    @Override public void onError(String error) { AndroidUtilities.runOnUIThread(() -> {
                                        if (requestGeneration == agentRequestGeneration && conversationIdentityCurrent(account, owner))
                                            completeThinkingEntry(entry, position, error);
                                    }); }
                                });
                            });
                }).setNegativeButton(YumiLocale.getString(R.string.Close), null).show();
    }

    @Override
    public void onFragmentDestroy() {
        destroyed = true;
        org.telegram.messenger.AndroidUtilities.cancelRunOnUIThread(pendingConversationSearch);
        pendingConversationSearch = null;
        // Invalidate queued callbacks before cancelling their transports. Some
        // providers can still deliver a terminal callback after cancellation.
        agentRequestGeneration++;
        if (agentRequest != null) {
            agentRequest.cancel();
            agentRequest = null;
        }
        activeThinkingEntry = null;
        activeThinkingPosition = -1;
        if (research != null) research.cancel();
        super.onFragmentDestroy();
    }

    private void cancelAgentRequest() {
        YumiAiManager.AiRequestHandle request = agentRequest;
        if (request == null) return;
        agentRequestGeneration++;
        request.cancel();
        isAgentWorking = false;
        ChatEntry entry = activeThinkingEntry;
        int position = activeThinkingPosition;
        if (!completeThinkingEntry(entry, position, YumiLocale.getString(R.string.YumiAiRequestStopped))) {
            agentRequest = null;
            activeThinkingEntry = null;
            activeThinkingPosition = -1;
            updateComposerState();
        }
    }

    private boolean completeThinkingEntry(ChatEntry entry, int position, String text) {
        if (destroyed || entry == null) return false;
        // Async tools can finish after other rows have been inserted. Resolve
        // the placeholder by identity so a stale adapter position can never
        // replace an unrelated message or leave the task spinner stuck.
        int currentPosition = messages.indexOf(entry);
        if (currentPosition < 0) return false;
        position = currentPosition;
        if (activeThinkingEntry == entry) {
            agentRequest = null;
            activeThinkingEntry = null;
            activeThinkingPosition = -1;
        }
        entry.text = text;
        entry.isThinking = false;
        adapter.notifyItemChanged(position);
        persistEntry(entry);
        updateWelcomeVisibility();
        updateComposerState();
        if (recyclerView != null) recyclerView.scrollToPosition(Math.max(0, messages.size() - 1));
        return true;
    }

    private void appendAgentNotice(String text) {
        if (destroyed) return;
        ChatEntry entry = new ChatEntry(true, text);
        messages.add(entry);
        adapter.notifyItemInserted(messages.size() - 1);
        persistEntry(entry);
        updateWelcomeVisibility();
        if (recyclerView != null) recyclerView.scrollToPosition(messages.size() - 1);
    }

    private String sourceLabel(AgentTaskRunner.Source source) {
        return org.telegram.messenger.DialogObject.getName(source.account, source.dialog) + " · "
                + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                .format(new java.util.Date(source.date * 1000L));
    }

    private String researchSelectionTitle(String title, String model, boolean[] selected) {
        int count = 0;
        for (boolean choice : selected) if (choice) count++;
        return title + "\n" + model + "\n" + YumiLocale.formatString("YumiResearchSelectedCount",
                R.string.YumiResearchSelectedCount, count, selected.length);
    }

    private static String researchExcerpt(String text, int maxCodePoints) {
        if (TextUtils.isEmpty(text) || maxCodePoints <= 0) return "";
        int count = text.codePointCount(0, text.length());
        if (count <= maxCodePoints) return text;
        return text.substring(0, text.offsetByCodePoints(0, maxCodePoints)).trim() + "…";
    }

    private boolean draftAllowed(int account, long owner) {
        return !destroyed && account == conversationAccount && account == org.telegram.messenger.UserConfig.selectedAccount
                && owner != 0 && owner == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId()
                && YumiConfig.isAiEnabled() && YumiConfig.isAiAgentSendMessagesEnabled();
    }

    private void editDraft(String initial, int account) {
        long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        if (getParentActivity() == null || !draftAllowed(account, owner)) return;
        EditText edit = new EditText(getParentActivity());
        edit.setTextColor(YumiAgentTheme.colors().primaryText);
        edit.setPadding(dp(20),dp(8),dp(20),dp(8));
        edit.setMinLines(3);
        edit.setMaxLines(9);
        edit.setText(initial);
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(YumiLocale.getString(R.string.YumiEditDraft))
                .setView(edit).setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.YumiChooseRecipient), (dialog, which) -> {
                    String text = edit.getText().toString().trim();
                    if (text.isEmpty() || !draftAllowed(account, owner)) return;
                    Bundle args = new Bundle();
                    args.putBoolean("onlySelect", true);
                    args.putBoolean("checkCanWrite", true);
                    DialogsActivity picker = new DialogsActivity(args);
                    picker.setDelegate((fragment, ids, ignored, param, notify, date, repeat, topics) -> {
                        if (ids == null || ids.size() != 1 || fragment.getCurrentAccount() != account
                                || !draftAllowed(account, owner)) return false;
                        long id = ids.get(0).dialogId, topic = ids.get(0).topicId;
                        if (id == 0 || org.telegram.messenger.DialogObject.isEncryptedDialog(id)) return false;
                        String name = getDialogDisplayName(account, id, "Telegram");
                        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity()).setTitle(name)
                                .setMessage(text).setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                                .setPositiveButton(YumiLocale.getString(R.string.YumiOpenDraft), (d, button) -> {
                                    if (!draftAllowed(account, owner)) return;
                                    if (org.telegram.messenger.MediaDataController.getInstance(account).getDraft(id, topic) != null) {
                                        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity())
                                                .setMessage(YumiLocale.getString(R.string.YumiDraftExists))
                                                .setPositiveButton(YumiLocale.getString(R.string.OK), null).create());
                                        return;
                                    }
                                    Bundle chat = new Bundle();
                                    chat.putLong(id > 0 ? "user_id" : "chat_id", Math.abs(id));
                                    if (topic != 0) chat.putLong("topic_id", topic);
                                    chat.putString("start_text", text);
                                    fragment.presentFragment(new ChatActivity(chat), true);
                                }).create());
                        // Keep the delegate when the confirmation is dismissed so a different chat can be selected.
                        return false;
                    });
                    presentFragment(picker);
                }).create());
    }

    private void openSource(AgentTaskRunner.Source source) {
        if (source == null || destroyed || !conversationIdentityCurrent(source.account, source.owner)
                || !source.accessible()) return;
        Bundle args = new Bundle();
        args.putLong(source.dialog > 0 ? "user_id" : "chat_id", Math.abs(source.dialog));
        args.putInt("message_id", source.id);
        presentFragment(new ChatActivity(args));
    }

    private CharSequence withSources(ChatEntry entry, String value) {
        CharSequence formatted = renderAgentText(value == null ? "" : value.replace("<<<DRAFT>>>", YumiLocale.getString(R.string.YumiAiDraftTile)));
        if (entry.sources == null || entry.sources.isEmpty()) return formatted;
        SpannableStringBuilder result = new SpannableStringBuilder(formatted);
        addResearchCitationLinks(result, entry.sources);
        if (YumiConfig.isAiAgentSendMessagesEnabled() && value != null && value.contains("<<<DRAFT>>>")) {
            result.append("\n\n");
            int edit = result.length();
            result.append(YumiLocale.getString(R.string.YumiEditDraft));
            result.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(View widget) {
                    if (!entry.sources.get(0).accessible()) return;
                    int split = value.lastIndexOf("<<<DRAFT>>>");
                    String draft = split < 0 ? value : value.substring(split + 11).trim();
                    editDraft(draft, entry.sources.get(0).account);
                }
            }, edit, result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        result.append("\n\n").append(YumiLocale.formatString("YumiResearchSourcesCount",
                R.string.YumiResearchSourcesCount, entry.sources.size()));
        for (int i = 0; i < entry.sources.size(); i++) {
            AgentTaskRunner.Source source = entry.sources.get(i);
            if (!source.accessible()) continue;
            result.append("\n");
            int start = result.length();
            result.append("[" + (i + 1) + "] " + sourceLabel(source));
            result.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(View widget) { openSource(source); }
            }, start, result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return result;
    }

    /** Link model citations to the reviewed messages, without making code examples interactive. */
    private void addResearchCitationLinks(SpannableStringBuilder text,
                                          List<AgentTaskRunner.Source> sources) {
        Matcher matcher = RESEARCH_CITATION.matcher(text);
        while (matcher.find()) {
            int citation;
            try {
                citation = Integer.parseInt(matcher.group(1)) - 1;
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (citation < 0 || citation >= sources.size()) continue;
            int start = matcher.start();
            int end = matcher.end();
            boolean insideCode = false;
            for (TypefaceSpan code : text.getSpans(start, end, TypefaceSpan.class)) {
                int codeStart = text.getSpanStart(code);
                int codeEnd = text.getSpanEnd(code);
                if (codeStart < end && codeEnd > start) {
                    insideCode = true;
                    break;
                }
            }
            if (insideCode) continue;
            AgentTaskRunner.Source source = sources.get(citation);
            if (!source.accessible()) continue;
            text.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(View widget) { openSource(source); }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private CharSequence renderAgentText(String value) {
        String normalized = normalizeMarkdownBlocks(formatMarkdownTables(value == null ? "" : value));
        SpannableStringBuilder text = new SpannableStringBuilder(normalized);
        replaceMarkdown(text, Pattern.compile("```(?:[a-zA-Z0-9_+-]+)?\\s*([\\s\\S]*?)```"), true);
        replaceMarkdown(text, Pattern.compile("`([^`\\n]+)`"), true);
        replaceMarkdown(text, Pattern.compile("\\*\\*(.+?)\\*\\*"), false);
        replaceMarkdownStyle(text, Pattern.compile("(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)"), true);
        replaceMarkdownStyle(text, Pattern.compile("~~(.+?)~~"), false);
        replaceMarkdown(text, Pattern.compile("(?m)^#{1,3}\\s+(.+)$"), false);
        linkifyOutsideCode(text);
        return text;
    }

    private void linkifyOutsideCode(SpannableStringBuilder text) {
        TypefaceSpan[] spans = text.getSpans(0, text.length(), TypefaceSpan.class);
        ArrayList<int[]> codeRanges = new ArrayList<>(spans.length);
        for (TypefaceSpan span : spans) {
            int start = text.getSpanStart(span);
            int end = text.getSpanEnd(span);
            if (start >= 0 && end > start) codeRanges.add(new int[]{start, end});
        }
        codeRanges.sort((left, right) -> Integer.compare(left[0], right[0]));
        int cursor = 0;
        for (int[] range : codeRanges) {
            if (range[0] > cursor) addLinksInRange(text, cursor, range[0]);
            cursor = Math.max(cursor, range[1]);
        }
        if (cursor < text.length()) addLinksInRange(text, cursor, text.length());
    }

    private void addLinksInRange(SpannableStringBuilder text, int start, int end) {
        if (start < 0 || end <= start || end > text.length()) return;
        SpannableStringBuilder segment = new SpannableStringBuilder(text.subSequence(start, end));
        Linkify.addLinks(segment, Linkify.WEB_URLS);
        for (URLSpan span : segment.getSpans(0, segment.length(), URLSpan.class)) {
            int spanStart = segment.getSpanStart(span);
            int spanEnd = segment.getSpanEnd(span);
            if (spanStart >= 0 && spanEnd > spanStart) {
                text.setSpan(new URLSpan(span.getURL()), start + spanStart, start + spanEnd,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    /** Turns GFM tables into compact, screen-reader-friendly label/value rows. */
    private String formatMarkdownTables(String value) {
        String[] lines = value.split("\n", -1);
        StringBuilder output = new StringBuilder(value.length());
        boolean fencedCode = false;
        for (int i = 0; i < lines.length; i++) {
            if (isMarkdownFence(lines[i])) {
                output.append(lines[i]);
                if (i + 1 < lines.length) output.append('\n');
                fencedCode = !fencedCode;
                continue;
            }
            if (fencedCode) {
                output.append(lines[i]);
                if (i + 1 < lines.length) output.append('\n');
                continue;
            }
            if (!isMarkdownTableRow(lines[i]) || i + 1 >= lines.length
                    || !isMarkdownTableSeparator(lines[i + 1])) {
                output.append(lines[i]);
                if (i + 1 < lines.length) output.append('\n');
                continue;
            }
            String[] headers = markdownTableCells(lines[i]);
            i += 2;
            boolean wroteRow = false;
            while (i < lines.length && isMarkdownTableRow(lines[i])) {
                String[] cells = markdownTableCells(lines[i]);
                if (wroteRow) output.append("\n   ─────────\n");
                output.append("• ");
                int count = Math.max(headers.length, cells.length);
                for (int column = 0; column < count; column++) {
                    if (column > 0) output.append("  ·  ");
                    String header = column < headers.length && !headers[column].isEmpty()
                            ? headers[column] : "—";
                    String cell = column < cells.length ? cells[column] : "";
                    output.append("**").append(header).append("**: ").append(cell);
                }
                wroteRow = true;
                i++;
            }
            i--;
            if (i + 1 < lines.length) output.append('\n');
        }
        return output.toString();
    }

    /** Normalizes list and quote markers without changing literal fenced code. */
    private String normalizeMarkdownBlocks(String value) {
        String[] lines = value.split("\\n", -1);
        StringBuilder output = new StringBuilder(value.length());
        boolean fencedCode = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (!fencedCode && line.matches("^([ \\t]*)[-*+]\\s+.*")) {
                line = line.replaceFirst("^([ \\t]*)[-*+]\\s+", "$1• ");
            } else if (!fencedCode && line.matches("^>\\s?.*")) {
                line = line.replaceFirst("^>\\s?", "│ ");
            }
            output.append(line);
            if (i + 1 < lines.length) output.append('\n');
            if (isMarkdownFence(lines[i])) fencedCode = !fencedCode;
        }
        return output.toString();
    }

    private boolean isMarkdownFence(String line) {
        return line != null && line.trim().startsWith("```");
    }

    private boolean isMarkdownTableRow(String line) {
        return line != null && line.indexOf('|') >= 0;
    }

    private boolean isMarkdownTableSeparator(String line) {
        if (!isMarkdownTableRow(line)) return false;
        String[] cells = markdownTableCells(line);
        if (cells.length == 0) return false;
        for (String cell : cells) if (!cell.matches(":?-{3,}:?")) return false;
        return true;
    }

    private String[] markdownTableCells(String line) {
        String normalized = line.trim();
        if (normalized.startsWith("|")) normalized = normalized.substring(1);
        if (normalized.endsWith("|")) normalized = normalized.substring(0, normalized.length() - 1);
        String[] cells = normalized.split("\\|", -1);
        for (int i = 0; i < cells.length; i++) cells[i] = cells[i].trim();
        return cells;
    }

    private void replaceMarkdown(SpannableStringBuilder text, Pattern pattern, boolean code) {
        Matcher matcher = pattern.matcher(text);
        ArrayList<int[]> ranges = new ArrayList<>();
        ArrayList<String> values = new ArrayList<>();
        while (matcher.find()) {
            if (text.getSpans(matcher.start(), matcher.end(), TypefaceSpan.class).length > 0) continue;
            ranges.add(new int[]{matcher.start(), matcher.end()});
            values.add(matcher.group(1));
        }
        for (int i = ranges.size() - 1; i >= 0; i--) {
            int start = ranges.get(i)[0];
            int end = ranges.get(i)[1];
            String inner = values.get(i);
            text.replace(start, end, inner);
            text.setSpan(code ? new TypefaceSpan("monospace") : new StyleSpan(android.graphics.Typeface.BOLD),
                    start, start + inner.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (code) text.setSpan(new BackgroundColorSpan(org.telegram.ui.ActionBar.Theme.multAlpha(YumiAgentTheme.colors().accent, 0.12f)), start, start + inner.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void replaceMarkdownStyle(SpannableStringBuilder text, Pattern pattern, boolean italic) {
        Matcher matcher = pattern.matcher(text);
        ArrayList<int[]> ranges = new ArrayList<>();
        ArrayList<String> values = new ArrayList<>();
        while (matcher.find()) {
            if (text.getSpans(matcher.start(), matcher.end(), TypefaceSpan.class).length > 0) continue;
            ranges.add(new int[]{matcher.start(), matcher.end()});
            values.add(matcher.group(1));
        }
        for (int i = ranges.size() - 1; i >= 0; i--) {
            int start = ranges.get(i)[0];
            int end = ranges.get(i)[1];
            String inner = values.get(i);
            text.replace(start, end, inner);
            text.setSpan(italic ? new StyleSpan(android.graphics.Typeface.ITALIC) : new StrikethroughSpan(),
                    start, start + inner.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private class ChatAdapter extends RecyclerView.Adapter<ChatViewHolder> {
        @NonNull
        @Override
        public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            FrameLayout frame = new FrameLayout(parent.getContext());
            frame.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            frame.setPadding(dp(18), dp(5), dp(18), dp(5));
            LinearLayout column = new LinearLayout(parent.getContext());
            column.setOrientation(LinearLayout.VERTICAL);
            LinearLayout labelRow = new LinearLayout(parent.getContext());
            labelRow.setOrientation(LinearLayout.HORIZONTAL);
            labelRow.setGravity(Gravity.CENTER_VERTICAL);
            labelRow.setPadding(dp(2), 0, 0, dp(5));
            TextView textView = new TextView(parent.getContext());
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setLineSpacing(dp(3), 1.02f);
            textView.setPadding(dp(15), dp(11), dp(15), dp(11));
            TextView label = new TextView(parent.getContext());
            label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            label.setTextColor(YumiAgentTheme.colors().accent);
            label.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            TextView avatar = new TextView(parent.getContext());
            avatar.setText("✦");
            avatar.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
            avatar.setTextColor(Color.WHITE);
            avatar.setGravity(Gravity.CENTER);
            GradientDrawable avatarBackground = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{YumiAgentTheme.colors().accent, YumiAgentTheme.colors().accentSoft});
            avatarBackground.setShape(GradientDrawable.OVAL);
            avatar.setBackground(avatarBackground);
            ProgressBar progress = new ProgressBar(parent.getContext(), null, android.R.attr.progressBarStyleSmall);
            progress.setIndeterminate(true);
            progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(YumiAgentTheme.colors().accent));
            labelRow.addView(avatar, LayoutHelper.createLinear(22, 22, Gravity.CENTER_VERTICAL, 0, 0, 7, 0));
            labelRow.addView(progress, LayoutHelper.createLinear(16, 16, Gravity.CENTER_VERTICAL, 0, 0, 7, 0));
            labelRow.addView(label, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
            column.addView(labelRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            column.addView(textView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            frame.addView(column, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            return new ChatViewHolder(frame, textView, label, progress, column, avatar);
        }

        @Override
        public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
            ChatEntry entry = messages.get(position);
            String displayText = !TextUtils.isEmpty(entry.attachmentName)
                    ? "📎  " + entry.attachmentName + "\n" + entry.text
                    : entry.text;
            holder.textView.setText(entry.isAi ? withSources(entry, displayText) : displayText, TextView.BufferType.SPANNABLE);
            holder.textView.setMovementMethod(entry.isAi ? LinkMovementMethod.getInstance() : null);
            holder.textView.setLinksClickable(entry.isAi);
            YumiAgentTheme.Colors colors = YumiAgentTheme.colors();
            boolean reducedMotion = org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled();
            LinearLayout.LayoutParams textLp = (LinearLayout.LayoutParams) holder.textView.getLayoutParams();
            FrameLayout.LayoutParams columnLp = (FrameLayout.LayoutParams) holder.column.getLayoutParams();
            if (holder.pulse != null) {
                holder.pulse.cancel();
                holder.pulse = null;
            }
            holder.avatar.setScaleX(1f);
            holder.avatar.setScaleY(1f);
            if (entry.isAi) {
                columnLp.gravity = Gravity.LEFT;
                holder.avatar.setVisibility(View.VISIBLE);
                holder.label.setVisibility(View.VISIBLE);
                holder.progress.setVisibility(entry.isThinking && !reducedMotion ? View.VISIBLE : View.GONE);
                holder.label.setText("✦  " + YumiLocale.getString(entry.isThinking ? R.string.YumiAiAssistantWorking : R.string.YumiAiAssistantLabel));
                holder.textView.setTextColor(colors.primaryText);
                holder.textView.setBackground(agentBubble(colors.surface, entry.isThinking ? colors.accentSoft : colors.outline, true));
                holder.textView.setPadding(dp(14), dp(12), dp(14), dp(12));
                Context context = getParentActivity() != null ? getParentActivity() : ApplicationLoader.applicationContext;
                int screenWidth = context != null ? context.getResources().getDisplayMetrics().widthPixels : dp(420);
                textLp.width = Math.min((int) (screenWidth * .88f), dp(480));
                holder.column.setPadding(dp(2), dp(2), dp(20), dp(2));
                if (entry.isThinking && !reducedMotion) {
                    holder.pulse = ObjectAnimator.ofPropertyValuesHolder(holder.avatar,
                            PropertyValuesHolder.ofFloat("scaleX", 1f, 0.86f),
                            PropertyValuesHolder.ofFloat("scaleY", 1f, 0.86f));
                    holder.pulse.setDuration(700);
                    holder.pulse.setRepeatCount(ObjectAnimator.INFINITE);
                    holder.pulse.setRepeatMode(ObjectAnimator.REVERSE);
                    holder.pulse.start();
                }
            } else {
                columnLp.gravity = Gravity.RIGHT;
                holder.avatar.setVisibility(View.GONE);
                holder.label.setVisibility(View.GONE);
                holder.progress.setVisibility(View.GONE);
                holder.textView.setTextColor(colors.userText);
                holder.textView.setBackground(agentBubble(colors.userBubble, Color.TRANSPARENT, false));
                holder.textView.setPadding(dp(15), dp(10), dp(15), dp(10));
                Context context = getParentActivity() != null ? getParentActivity() : ApplicationLoader.applicationContext;
                int screenWidth = context != null ? context.getResources().getDisplayMetrics().widthPixels : dp(420);
                textLp.width = Math.min((int) (screenWidth * .82f), dp(420));
                holder.column.setPadding(dp(30), dp(2), dp(2), dp(2));
            }
            holder.column.setLayoutParams(columnLp);
            holder.textView.setLayoutParams(textLp);

            // Copy on long-click
            holder.textView.setOnLongClickListener(v -> {
                Context ctx = getParentActivity() != null ? getParentActivity() : ApplicationLoader.applicationContext;
                if (ctx != null) {
                    ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Yumi AI", entry.text));
                        BulletinFactory.of(YumiAiCopilotActivity.this).createSimpleBulletin(R.raw.chats_infotip,
                                YumiLocale.getString(R.string.YumiAiCopied)).show();
                    }
                }
                return true;
            });
        }

        @Override
        public void onViewRecycled(@NonNull ChatViewHolder holder) {
            if (holder.pulse != null) {
                holder.pulse.cancel();
                holder.pulse = null;
            }
            super.onViewRecycled(holder);
        }

        @Override
        public int getItemCount() {
            return messages.size();
        }
    }

    private class ConversationAdapter extends RecyclerView.Adapter<ConversationViewHolder> {
        private final ArrayList<YumiAgentConversationStore.Conversation> filtered = new ArrayList<>();

        void showRows(List<YumiAgentConversationStore.Conversation> rows, String query) {
            filtered.clear();
            String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            if (rows != null) filtered.addAll(rows);
            notifyDataSetChanged();
            if (historyEmptyView != null) {
                historyEmptyView.setText(YumiLocale.getString(needle.isEmpty() ? R.string.YumiAiHistoryEmpty : R.string.YumiAiHistoryNoResults));
                historyEmptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
            }
        }

        @NonNull
        @Override
        public ConversationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(13), dp(9), dp(13), dp(9));
            row.setGravity(Gravity.CENTER_VERTICAL);

            ImageView icon = new ImageView(parent.getContext());
            icon.setImageResource(R.drawable.msg_bot);
            icon.setColorFilter(YumiAgentTheme.colors().accent);
            icon.setScaleType(ImageView.ScaleType.CENTER);
            icon.setBackground(agentSurface(YumiAgentTheme.colors().accentSoft, dp(16), YumiAgentTheme.colors().outline));
            row.addView(icon, LayoutHelper.createLinear(36, 36, Gravity.CENTER_VERTICAL, 0, 0, 11, 0));

            LinearLayout texts = new LinearLayout(parent.getContext());
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView title = new TextView(parent.getContext());
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            title.setTextColor(YumiAgentTheme.colors().primaryText);
            title.setMaxLines(1);
            title.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            TextView preview = new TextView(parent.getContext());
            preview.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            preview.setTextColor(YumiAgentTheme.colors().secondaryText);
            preview.setMaxLines(1);
            preview.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(preview, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 3, 0, 0));
            row.addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL));
            return new ConversationViewHolder(row, icon, title, preview);
        }

        @Override
        public void onBindViewHolder(@NonNull ConversationViewHolder holder, int position) {
            YumiAgentConversationStore.Conversation item = filtered.get(position);
            holder.icon.setImageResource(item.pinned ? R.drawable.msg_pin : R.drawable.msg_bot);
            holder.title.setText(getConversationTitle(item));
            holder.preview.setText(TextUtils.isEmpty(item.preview) ? YumiLocale.getString(R.string.YumiAiNewChat) : item.preview);
            boolean selected = TextUtils.equals(item.id, conversationId);
            holder.itemView.setBackground(agentSurface(selected ? YumiAgentTheme.colors().accentSoft : Color.TRANSPARENT, dp(14), Color.TRANSPARENT));
            holder.itemView.setOnClickListener(v -> {
                if (conversationAccount == org.telegram.messenger.UserConfig.selectedAccount) {
                    if (isAgentWorking && !TextUtils.equals(item.id, conversationId)) {
                        BulletinFactory.of(YumiAiCopilotActivity.this).createSimpleBulletin(R.raw.chats_infotip,
                                YumiLocale.getString(R.string.YumiAiWaitForAgent)).show();
                        return;
                    }
                    hideConversationDrawer();
                    openConversation(conversationAccount, item.id);
                }
            });
            holder.itemView.setOnLongClickListener(v -> {
                showConversationActions(item);
                return true;
            });
        }

        @Override public int getItemCount() { return filtered.size(); }
    }

    private static class ConversationViewHolder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView preview;
        ConversationViewHolder(View itemView, ImageView icon, TextView title, TextView preview) {
            super(itemView);
            this.icon = icon;
            this.title = title;
            this.preview = preview;
        }
    }

    private static class ChatViewHolder extends RecyclerView.ViewHolder {
        public final TextView textView;
        public final TextView label;
        public final TextView avatar;
        public final ProgressBar progress;
        public final LinearLayout column;
        public ObjectAnimator pulse;
        public ChatViewHolder(View itemView, TextView textView, TextView label, ProgressBar progress, LinearLayout column, TextView avatar) {
            super(itemView);
            this.textView = textView;
            this.label = label;
            this.progress = progress;
            this.column = column;
            this.avatar = avatar;
        }
    }
}
