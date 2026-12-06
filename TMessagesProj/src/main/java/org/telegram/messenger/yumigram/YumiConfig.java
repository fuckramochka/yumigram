package org.telegram.messenger.yumigram;

import android.content.Context;
import android.content.SharedPreferences;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStylePreset;
import org.telegram.messenger.yumigram.style.UiVariantProfile;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;

/**
 * Yumigram (Юмиграм) central configuration and preferences manager.
 * Stores and manages settings for:
 * 1. Custom UI / Theming
 * 2. Ghost Mode & Anti-Delete
 * 3. View-Once (Secret) Media handling
 * 4. App Icons
 * 5. Built-in AI Assistant
 * 6. Enhanced Media Player
 */
public class YumiConfig {

    private static final String PREFS_NAME = "yumigram_config";
    private static volatile SharedPreferences preferences;

    // --- 1. Custom UI ---
    public static final String KEY_HIDE_SPONSORED = "yumi_hide_sponsored";
    public static final String KEY_CHAT_BUBBLE_RADIUS = "yumi_chat_bubble_radius";
    public static final String KEY_BOTTOM_NAV = "yumi_bottom_nav";
    public static final String KEY_AVATAR_RADIUS = "yumi_avatar_radius";
    public static final String KEY_UI_STYLE = "yumi_ui_style";
    public static final String KEY_UI_STYLE_DEFAULT_MIGRATED = "yumi_ui_style_default_migrated";
    public static final String KEY_UI_VARIANT_PROFILE_PREFIX = "yumi_ui_variant_profile_";
    public static final String KEY_UI_STYLE_SNAPSHOT = "yumi_ui_style_snapshot";
    public static final String KEY_UI_STYLE_SNAPSHOT_MIGRATED = "yumi_ui_style_snapshot_migrated";
    public static final String KEY_UI_STYLE_BASELINE_PREFIX = "yumi_ui_style_baseline_";
    public static final String KEY_UI_STYLE_PRESETS = "yumi_ui_style_presets_v1";

    // --- 2. Ghost Mode ---
    public static final String KEY_GHOST_MODE = "yumi_ghost_mode";
    public static final String KEY_HIDE_READ = "yumi_hide_read";
    public static final String KEY_HIDE_TYPING = "yumi_hide_typing";
    public static final String KEY_HIDE_STORIES_SEEN = "yumi_hide_stories_seen";
    public static final String KEY_HIDE_VOICE_LISTEN = "yumi_hide_voice_listen";
    public static final String KEY_STAY_OFFLINE = "yumi_stay_offline";

    // --- 3. Anti-Delete ---
    public static final String KEY_ANTI_DELETE = "yumi_anti_delete";
    public static final String KEY_SAVE_DELETED_MEDIA = "yumi_save_deleted_media";
    public static final String KEY_DELETED_RETENTION_DAYS = "yumi_deleted_retention_days";
    public static final String KEY_SAVE_DELETED_STORIES = "yumi_save_deleted_stories";

    // --- 4. View-Once (Secret) Media ---
    public static final String KEY_SAVE_SECRET_MEDIA = "yumi_save_secret_media";
    public static final String KEY_SEND_SECRET_MEDIA_READ = "yumi_send_secret_media_read";
    public static final String KEY_ALLOW_SECRET_SCREENSHOTS = "yumi_allow_secret_screenshots";

    // --- 5. App Icons ---
    public static final String KEY_SELECTED_ICON = "yumi_selected_icon";

    // --- 6. Built-in AI Assistant ---
    public static final String KEY_AI_ENABLED = "yumi_ai_enabled";
    public static final String KEY_AI_AGENT_READ_CHAT = "yumi_ai_agent_read_chat";
    public static final String KEY_AI_AGENT_SEND_MESSAGES = "yumi_ai_agent_send_messages";
    public static final String KEY_AI_AGENT_SMART_REPLIES = "yumi_ai_agent_smart_replies";
    public static final String KEY_AI_VOICE_TRANSCRIPTION = "yumi_ai_voice_transcription";
    public static final String KEY_AI_MODE = "yumi_ai_mode"; // "cloud", "local"
    public static final String KEY_AI_PROVIDER = "yumi_ai_provider"; // "gemini", "openai", "custom"
    public static final String KEY_AI_API_KEY = "yumi_ai_api_key";
    public static final String KEY_AI_PRIMARY_MODEL = "yumi_ai_primary_model";
    public static final String KEY_AI_FALLBACK_MODEL = "yumi_ai_fallback_model";
    public static final String KEY_AI_LOCAL_MODEL_ID = "yumi_ai_local_model_id";
    public static final String KEY_AI_SUMMARIZE_LIMIT = "yumi_ai_summarize_limit";
    public static final int DEFAULT_AI_SUMMARIZE_LIMIT = 35;

    public static final String DEFAULT_PRIMARY_MODEL = "gemini-3.5-flash-lite";
    public static final String DEFAULT_FALLBACK_MODEL = "gemini-3.6-flash";

    public static final String[] CLOUD_MODELS = new String[] {
            "gemini-3.8-flash",
            "gemini-3.6-flash",
            "gemini-3.5-flash",
            "gemini-3.5-flash-lite",
            "gemini-3.1-flash-lite",
            "gemini-3.1-pro-preview",
            "gemini-3-flash-preview"
    };

    // --- 7. Enhanced Media Player & Spotify Style ---
    public static final String KEY_ENHANCED_PLAYER = "yumi_enhanced_player";
    public static final String KEY_SPOTIFY_PLAYER = "yumi_spotify_player";
    public static final String KEY_SPOTIFY_DYNAMIC_COLOR = "yumi_spotify_dynamic_color";
    public static final String KEY_EQUALIZER_ENABLED = "yumi_equalizer_enabled";
    public static final String KEY_CUSTOM_AUDIO_SPEED = "yumi_custom_audio_speed";
    public static final String KEY_VIDEO_SWIPE_GESTURES = "yumi_video_swipe_gestures";
    public static final String KEY_HIDE_STORIES = "yumi_hide_stories";
    public static final String KEY_CONFIRM_VOICE_CALL = "yumi_confirm_voice_call";
    public static final String KEY_PROFILE_V2 = "yumi_profile_v2";

    // --- 8. Auto Updates ---
    public static final String KEY_AUTO_CHECK_UPDATES = "yumi_auto_check_updates";

    private static SharedPreferences getPrefs() {
        if (preferences == null) {
            synchronized (YumiConfig.class) {
                if (preferences == null && ApplicationLoader.applicationContext != null) {
                    preferences = ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                }
            }
        }
        return preferences;
    }

    // --- Ghost Mode Getters & Setters ---

    public static boolean isGhostModeEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_GHOST_MODE, false);
    }

    public static void setGhostModeEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            SharedPreferences.Editor editor = p.edit().putBoolean(KEY_GHOST_MODE, enabled);
            if (!enabled) {
                // Ghost off must really turn everything off, not just the master flag.
                editor.putBoolean(KEY_HIDE_READ, false)
                        .putBoolean(KEY_HIDE_TYPING, false)
                        .putBoolean(KEY_HIDE_STORIES_SEEN, false)
                        .putBoolean(KEY_HIDE_VOICE_LISTEN, false)
                        .putBoolean(KEY_STAY_OFFLINE, false);
            }
            editor.apply();
        }
    }

    public static boolean isHideReadEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && (isGhostModeEnabled() || p.getBoolean(KEY_HIDE_READ, false));
    }

    public static void setHideReadEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_HIDE_READ, enabled).apply();
        }
    }

    public static boolean isHideTypingEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && (isGhostModeEnabled() || p.getBoolean(KEY_HIDE_TYPING, false));
    }

    public static void setHideTypingEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_HIDE_TYPING, enabled).apply();
        }
    }

    public static boolean isHideStoriesSeenEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && (isGhostModeEnabled() || p.getBoolean(KEY_HIDE_STORIES_SEEN, false));
    }

    public static void setHideStoriesSeenEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_HIDE_STORIES_SEEN, enabled).apply();
        }
    }

    public static boolean isHideVoiceListenEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && (isGhostModeEnabled() || p.getBoolean(KEY_HIDE_VOICE_LISTEN, false));
    }

    public static void setHideVoiceListenEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_HIDE_VOICE_LISTEN, enabled).apply();
        }
    }

    public static boolean isStayOfflineEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_STAY_OFFLINE, false);
    }

    public static void setStayOfflineEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_STAY_OFFLINE, enabled).apply();
        }
    }

    // --- Anti-Delete Getters & Setters ---

    public static boolean isAntiDeleteEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_ANTI_DELETE, false);
    }

    public static void setAntiDeleteEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_ANTI_DELETE, enabled).apply();
        }
    }

    public static boolean isSaveDeletedMediaEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_SAVE_DELETED_MEDIA, false);
    }

    public static void setSaveDeletedMediaEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_SAVE_DELETED_MEDIA, enabled).apply();
        }
    }

    public static int getDeletedRetentionDays() {
        SharedPreferences p = getPrefs();
        return p == null ? 30 : p.getInt(KEY_DELETED_RETENTION_DAYS, 30);
    }

    public static void setDeletedRetentionDays(int days) {
        SharedPreferences p = getPrefs();
        if (p != null) p.edit().putInt(KEY_DELETED_RETENTION_DAYS, Math.max(1, Math.min(days, 365))).apply();
    }

    // --- View-Once (Secret) Media Getters & Setters ---

    public static boolean isSaveSecretMediaEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_SAVE_SECRET_MEDIA, true);
    }

    public static void setSaveSecretMediaEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_SAVE_SECRET_MEDIA, enabled).apply();
        }
    }

    public static boolean shouldSendSecretMediaRead() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_SEND_SECRET_MEDIA_READ, true);
    }

    public static void setSendSecretMediaRead(boolean sendRead) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_SEND_SECRET_MEDIA_READ, sendRead).apply();
        }
    }

    public static boolean isAllowScreenshotsInSecretMedia() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_ALLOW_SECRET_SCREENSHOTS, true);
    }

    public static void setAllowScreenshotsInSecretMedia(boolean allow) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_ALLOW_SECRET_SCREENSHOTS, allow).apply();
        }
    }

    // --- UI Getters & Setters ---

    public static boolean isHideSponsoredEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_HIDE_SPONSORED, true);
    }

    public static void setHideSponsoredEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_HIDE_SPONSORED, enabled).apply();
        }
    }

    // --- Interface style ---

    public static InterfaceStyle getInterfaceStyle() {
        SharedPreferences p = getPrefs();
        return InterfaceStyle.fromKey(p == null ? null : p.getString(KEY_UI_STYLE, null), InterfaceStyle.YUMI);
    }

    /**
     * Assigns a default only after account preferences have loaded. Existing installs that never
     * chose a style keep the old baseline; a fresh install starts in Yumi. This is idempotent and
     * does not touch theme, account, or conversation preferences.
     */
    public static InterfaceStyle migrateMissingInterfaceStyle(boolean hasExistingAccount) {
        SharedPreferences p = getPrefs();
        if (p == null) {
            return InterfaceStyle.YUMI;
        }
        if (p.contains(KEY_UI_STYLE)) {
            return InterfaceStyle.fromKey(p.getString(KEY_UI_STYLE, null), InterfaceStyle.YUMI);
        }
        boolean hasLegacyYumiSettings = false;
        for (String key : p.getAll().keySet()) {
            if (!KEY_UI_STYLE_DEFAULT_MIGRATED.equals(key)
                    && !key.startsWith(KEY_UI_VARIANT_PROFILE_PREFIX)
                    && !key.startsWith(KEY_UI_STYLE_BASELINE_PREFIX)
                    && !KEY_UI_STYLE_SNAPSHOT_MIGRATED.equals(key)) {
                hasLegacyYumiSettings = true;
                break;
            }
        }
        InterfaceStyle initialStyle = hasExistingAccount || hasLegacyYumiSettings
                ? InterfaceStyle.STANDARD_TELEGRAM : InterfaceStyle.YUMI;
        p.edit()
                .putString(KEY_UI_STYLE, initialStyle.key)
                .putBoolean(KEY_UI_STYLE_DEFAULT_MIGRATED, true)
                .apply();
        return initialStyle;
    }

    public static void setInterfaceStyle(InterfaceStyle style) {
        SharedPreferences p = getPrefs();
        if (p != null && style != null) {
            p.edit().putString(KEY_UI_STYLE, style.key).apply();
        }
    }

    /** Returns the saved theme-independent customization for one interface variant. */
    public static org.telegram.messenger.yumigram.style.UiVariantProfile getUiVariantProfile(InterfaceStyle style) {
        InterfaceStyle variant = style == null ? InterfaceStyle.YUMI : style;
        SharedPreferences p = getPrefs();
        String json = p == null ? null : p.getString(KEY_UI_VARIANT_PROFILE_PREFIX + variant.key, null);
        return org.telegram.messenger.yumigram.style.UiVariantProfile.fromJson(variant, json);
    }

    public static void setUiVariantProfile(org.telegram.messenger.yumigram.style.UiVariantProfile profile) {
        SharedPreferences p = getPrefs();
        if (p != null && profile != null) {
            p.edit().putString(KEY_UI_VARIANT_PROFILE_PREFIX + profile.variant.key, profile.toJson()).apply();
        }
    }

    public static ArrayList<UiStylePreset> getUiStylePresets(InterfaceStyle style) {
        ArrayList<UiStylePreset> result = new ArrayList<>();
        SharedPreferences p = getPrefs();
        if (p == null || style == null) return result;
        try {
            JSONArray presets = new JSONArray(p.getString(KEY_UI_STYLE_PRESETS, "[]"));
            for (int i = 0; i < presets.length(); i++) {
                UiStylePreset preset = UiStylePreset.fromJson(presets.optJSONObject(i));
                if (preset != null && preset.variant == style) result.add(preset);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    public static boolean saveUiStylePreset(InterfaceStyle style, String name, UiVariantProfile profile) {
        SharedPreferences p = getPrefs();
        if (p == null || style == null || profile == null || profile.variant != style || name == null) return false;
        String normalizedName = name.trim();
        if (normalizedName.isEmpty() || normalizedName.length() > 32) return false;
        try {
            JSONArray presets = new JSONArray(p.getString(KEY_UI_STYLE_PRESETS, "[]"));
            int count = 0;
            for (int i = 0; i < presets.length(); i++) {
                UiStylePreset saved = UiStylePreset.fromJson(presets.optJSONObject(i));
                if (saved != null && saved.variant == style) {
                    count++;
                    if (saved.name.toLowerCase(Locale.ROOT).equals(normalizedName.toLowerCase(Locale.ROOT))) return false;
                }
            }
            if (count >= 20) return false;
            String id = UUID.randomUUID().toString();
            presets.put(new UiStylePreset(id, normalizedName, style, profile).toJson());
            p.edit().putString(KEY_UI_STYLE_PRESETS, presets.toString()).apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void deleteUiStylePreset(String id) {
        SharedPreferences p = getPrefs();
        if (p == null || id == null) return;
        try {
            JSONArray oldPresets = new JSONArray(p.getString(KEY_UI_STYLE_PRESETS, "[]"));
            JSONArray newPresets = new JSONArray();
            for (int i = 0; i < oldPresets.length(); i++) {
                JSONObject json = oldPresets.optJSONObject(i);
                if (json != null && !id.equals(json.optString("id"))) newPresets.put(json);
            }
            p.edit().putString(KEY_UI_STYLE_PRESETS, newPresets.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static boolean renameUiStylePreset(String id, String name) {
        SharedPreferences p = getPrefs();
        if (p == null || id == null || name == null) return false;
        String normalizedName = name.trim();
        if (normalizedName.isEmpty() || normalizedName.length() > 32) return false;
        try {
            JSONArray oldPresets = new JSONArray(p.getString(KEY_UI_STYLE_PRESETS, "[]"));
            UiStylePreset target = null;
            for (int i = 0; i < oldPresets.length(); i++) {
                UiStylePreset saved = UiStylePreset.fromJson(oldPresets.optJSONObject(i));
                if (saved != null && id.equals(saved.id)) target = saved;
            }
            if (target == null) return false;
            for (int i = 0; i < oldPresets.length(); i++) {
                UiStylePreset saved = UiStylePreset.fromJson(oldPresets.optJSONObject(i));
                if (saved != null && !id.equals(saved.id) && saved.variant == target.variant
                        && saved.name.equalsIgnoreCase(normalizedName)) return false;
            }
            JSONArray renamed = new JSONArray();
            for (int i = 0; i < oldPresets.length(); i++) {
                JSONObject json = oldPresets.optJSONObject(i);
                UiStylePreset saved = UiStylePreset.fromJson(json);
                renamed.put(saved != null && id.equals(saved.id)
                        ? new UiStylePreset(saved.id, normalizedName, saved.variant, saved.profile).toJson()
                        : json);
            }
            p.edit().putString(KEY_UI_STYLE_PRESETS, renamed.toString()).apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Whether the one-time baseline theme for a style has already been applied. */
    public static boolean isUiStyleBaselineApplied(InterfaceStyle style) {
        SharedPreferences p = getPrefs();
        return p != null && style != null && p.getBoolean(KEY_UI_STYLE_BASELINE_PREFIX + style.key, false);
    }

    public static void setUiStyleBaselineApplied(InterfaceStyle style, boolean applied) {
        SharedPreferences p = getPrefs();
        if (p != null && style != null) {
            p.edit().putBoolean(KEY_UI_STYLE_BASELINE_PREFIX + style.key, applied).apply();
        }
    }

    public static boolean hasUiStyleSnapshot() {
        SharedPreferences p = getPrefs();
        return p != null && p.contains(KEY_UI_STYLE_SNAPSHOT);
    }

    public static boolean isUiStyleSnapshotMigrated() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_UI_STYLE_SNAPSHOT_MIGRATED, false);
    }

    public static void markUiStyleSnapshotMigrated() {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_UI_STYLE_SNAPSHOT_MIGRATED, true).apply();
        }
    }

    /** Snapshot of the user's settings before the first non-standard style was applied. */
    public static void saveUiStyleSnapshot(int bubbleRadius, boolean liquidGlass, boolean chatBlur) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(KEY_UI_STYLE_SNAPSHOT,
                    bubbleRadius + "," + (liquidGlass ? 1 : 0) + "," + (chatBlur ? 1 : 0)).apply();
        }
    }

    /** Returns {bubbleRadius, liquidGlass(0/1), chatBlur(0/1)} or null. */
    public static int[] getUiStyleSnapshot() {
        SharedPreferences p = getPrefs();
        if (p == null) {
            return null;
        }
        String value = p.getString(KEY_UI_STYLE_SNAPSHOT, null);
        if (value == null) {
            return null;
        }
        try {
            String[] parts = value.split(",");
            if (parts.length == 3) {
                return new int[] { Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]) };
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    // --- AI Assistant Getters & Setters ---

    public static boolean isAiEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_AI_ENABLED, true);
    }

    public static void setAiEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_AI_ENABLED, enabled).apply();
        }
    }

    public static String getAiProvider() {
        SharedPreferences p = getPrefs();
        return p != null ? p.getString(KEY_AI_PROVIDER, "gemini") : "gemini";
    }

    public static void setAiProvider(String provider) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(KEY_AI_PROVIDER, provider).apply();
        }
    }

    public static String getAiApiKey() {
        SharedPreferences p = getPrefs();
        return p != null ? p.getString(KEY_AI_API_KEY, "") : "";
    }

    public static void setAiApiKey(String apiKey) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(KEY_AI_API_KEY, apiKey).apply();
        }
    }

    public static String getAiMode() {
        SharedPreferences p = getPrefs();
        return p != null ? p.getString(KEY_AI_MODE, "cloud") : "cloud";
    }

    public static void setAiMode(String mode) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(KEY_AI_MODE, mode).apply();
        }
    }

    public static boolean isLocalAi() {
        return "local".equalsIgnoreCase(getAiMode());
    }

    public static String getAiPrimaryModel() {
        SharedPreferences p = getPrefs();
        return getSupportedCloudModel(p == null ? null : p.getString(KEY_AI_PRIMARY_MODEL, DEFAULT_PRIMARY_MODEL), DEFAULT_PRIMARY_MODEL);
    }

    public static void setAiPrimaryModel(String model) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(KEY_AI_PRIMARY_MODEL, getSupportedCloudModel(model, DEFAULT_PRIMARY_MODEL)).apply();
        }
    }

    public static String getAiFallbackModel() {
        SharedPreferences p = getPrefs();
        return getSupportedCloudModel(p == null ? null : p.getString(KEY_AI_FALLBACK_MODEL, DEFAULT_FALLBACK_MODEL), DEFAULT_FALLBACK_MODEL);
    }

    public static void setAiFallbackModel(String model) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putString(KEY_AI_FALLBACK_MODEL, getSupportedCloudModel(model, DEFAULT_FALLBACK_MODEL)).apply();
        }
    }

    private static String getSupportedCloudModel(String model, String fallback) {
        if (model != null) {
            for (String supported : CLOUD_MODELS) {
                if (supported.equals(model)) return model;
            }
        }
        return fallback;
    }

    public static final String[] LOCAL_MODEL_IDS = new String[] {
            "qwen2.5-0.5b", "qwen2.5-1.5b", "llama3.2-1b", "gemma2-2b"
    };

    public static int getAiSummarizeLimit() {
        SharedPreferences p = getPrefs();
        int limit = p == null ? DEFAULT_AI_SUMMARIZE_LIMIT : p.getInt(KEY_AI_SUMMARIZE_LIMIT, DEFAULT_AI_SUMMARIZE_LIMIT);
        return limit < 5 ? 5 : Math.min(limit, 200);
    }

    public static void setAiSummarizeLimit(int limit) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            int clamped = limit < 5 ? 5 : Math.min(limit, 200);
            p.edit().putInt(KEY_AI_SUMMARIZE_LIMIT, clamped).apply();
        }
    }

    public static String getAiLocalModelId() {
        SharedPreferences p = getPrefs();
        return isValidLocalModelId(p == null ? null : p.getString(KEY_AI_LOCAL_MODEL_ID, null))
                ? p.getString(KEY_AI_LOCAL_MODEL_ID, LOCAL_MODEL_IDS[0])
                : LOCAL_MODEL_IDS[0];
    }

    public static void setAiLocalModelId(String modelId) {
        SharedPreferences p = getPrefs();
        if (p != null && isValidLocalModelId(modelId)) {
            p.edit().putString(KEY_AI_LOCAL_MODEL_ID, modelId).apply();
        }
    }

    private static boolean isValidLocalModelId(String modelId) {
        if (modelId == null) return false;
        for (String id : LOCAL_MODEL_IDS) {
            if (id.equalsIgnoreCase(modelId)) return true;
        }
        return false;
    }

    // --- Player Getters & Setters ---

    public static boolean isEnhancedPlayerEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_ENHANCED_PLAYER, true);
    }

    public static void setEnhancedPlayerEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_ENHANCED_PLAYER, enabled).apply();
        }
    }

    public static boolean isEqualizerEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_EQUALIZER_ENABLED, false);
    }

    public static void setEqualizerEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_EQUALIZER_ENABLED, enabled).apply();
        }
    }

    // --- AI Agent Capabilities Getters & Setters ---

    public static boolean isAiAgentReadChatEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_AI_AGENT_READ_CHAT, true);
    }

    public static void setAiAgentReadChatEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_AI_AGENT_READ_CHAT, enabled).apply();
        }
    }

    public static boolean isAiAgentSendMessagesEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_AI_AGENT_SEND_MESSAGES, true);
    }

    public static void setAiAgentSendMessagesEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_AI_AGENT_SEND_MESSAGES, enabled).apply();
        }
    }

    public static boolean isAiAgentSmartRepliesEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_AI_AGENT_SMART_REPLIES, true);
    }

    public static void setAiAgentSmartRepliesEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_AI_AGENT_SMART_REPLIES, enabled).apply();
        }
    }

    public static boolean isAiVoiceTranscriptionEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_AI_VOICE_TRANSCRIPTION, true);
    }

    public static void setAiVoiceTranscriptionEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_AI_VOICE_TRANSCRIPTION, enabled).apply();
        }
    }

    // --- Spotify & Interface Getters & Setters ---

    public static boolean isSpotifyPlayerEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_SPOTIFY_PLAYER, true);
    }

    public static void setSpotifyPlayerEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_SPOTIFY_PLAYER, enabled).apply();
        }
    }

    public static boolean isProfileV2Enabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_PROFILE_V2, true);
    }

    public static void setProfileV2Enabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_PROFILE_V2, enabled).apply();
        }
    }

    public static boolean isSpotifyDynamicColorEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_SPOTIFY_DYNAMIC_COLOR, true);
    }

    public static void setSpotifyDynamicColorEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_SPOTIFY_DYNAMIC_COLOR, enabled).apply();
        }
    }

    public static boolean isHideStoriesEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_HIDE_STORIES, false);
    }

    public static void setHideStoriesEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_HIDE_STORIES, enabled).apply();
        }
    }

    public static boolean isConfirmVoiceCallEnabled() {
        SharedPreferences p = getPrefs();
        return p != null && p.getBoolean(KEY_CONFIRM_VOICE_CALL, false);
    }

    public static void setConfirmVoiceCallEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_CONFIRM_VOICE_CALL, enabled).apply();
        }
    }

    public static boolean isAutoCheckUpdatesEnabled() {
        SharedPreferences p = getPrefs();
        return p == null || p.getBoolean(KEY_AUTO_CHECK_UPDATES, true);
    }

    public static void setAutoCheckUpdatesEnabled(boolean enabled) {
        SharedPreferences p = getPrefs();
        if (p != null) {
            p.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, enabled).apply();
        }
    }

    /** Reads an explicitly supported Yumigram toggle; null means the name is unknown. */
    public static Boolean getAiManagedToggle(String name) {
        if (name == null) return null;
        switch (name.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "ghost_mode": return isGhostModeEnabled();
            case "hide_read": return isHideReadEnabled();
            case "hide_typing": return isHideTypingEnabled();
            case "hide_story_views": return isHideStoriesSeenEnabled();
            case "hide_voice_listen": return isHideVoiceListenEnabled();
            case "stay_offline": return isStayOfflineEnabled();
            case "anti_delete": return isAntiDeleteEnabled();
            case "save_deleted_media": return isSaveDeletedMediaEnabled();
            case "save_secret_media": return isSaveSecretMediaEnabled();
            case "allow_secret_screenshots": return isAllowScreenshotsInSecretMedia();
            case "hide_sponsored": return isHideSponsoredEnabled();
            case "ai_enabled": return isAiEnabled();
            case "ai_read_chat": return isAiAgentReadChatEnabled();
            case "ai_send_messages": return isAiAgentSendMessagesEnabled();
            case "ai_smart_replies": return isAiAgentSmartRepliesEnabled();
            case "ai_voice_transcription": return isAiVoiceTranscriptionEnabled();
            case "enhanced_player": return isEnhancedPlayerEnabled();
            case "equalizer": return isEqualizerEnabled();
            case "spotify_player": return isSpotifyPlayerEnabled();
            case "spotify_dynamic_color": return isSpotifyDynamicColorEnabled();
            case "profile_v2": return isProfileV2Enabled();
            case "hide_stories": return isHideStoriesEnabled();
            case "confirm_voice_call": return isConfirmVoiceCallEnabled();
            case "auto_check_updates": return isAutoCheckUpdatesEnabled();
            default: return null;
        }
    }

    /** Applies only an explicitly supported Yumigram toggle; unknown names are rejected. */
    public static boolean setAiManagedToggle(String name, boolean enabled) {
        if (name == null) return false;
        switch (name.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "ghost_mode": setGhostModeEnabled(enabled); return true;
            case "hide_read": setHideReadEnabled(enabled); return true;
            case "hide_typing": setHideTypingEnabled(enabled); return true;
            case "hide_story_views": setHideStoriesSeenEnabled(enabled); return true;
            case "hide_voice_listen": setHideVoiceListenEnabled(enabled); return true;
            case "stay_offline": setStayOfflineEnabled(enabled); return true;
            case "anti_delete": setAntiDeleteEnabled(enabled); return true;
            case "save_deleted_media": setSaveDeletedMediaEnabled(enabled); return true;
            case "save_secret_media": setSaveSecretMediaEnabled(enabled); return true;
            case "allow_secret_screenshots": setAllowScreenshotsInSecretMedia(enabled); return true;
            case "hide_sponsored": setHideSponsoredEnabled(enabled); return true;
            case "ai_enabled": setAiEnabled(enabled); return true;
            case "ai_read_chat": setAiAgentReadChatEnabled(enabled); return true;
            case "ai_send_messages": setAiAgentSendMessagesEnabled(enabled); return true;
            case "ai_smart_replies": setAiAgentSmartRepliesEnabled(enabled); return true;
            case "ai_voice_transcription": setAiVoiceTranscriptionEnabled(enabled); return true;
            case "enhanced_player": setEnhancedPlayerEnabled(enabled); return true;
            case "equalizer": setEqualizerEnabled(enabled); return true;
            case "spotify_player": setSpotifyPlayerEnabled(enabled); return true;
            case "spotify_dynamic_color": setSpotifyDynamicColorEnabled(enabled); return true;
            case "profile_v2": setProfileV2Enabled(enabled); return true;
            case "hide_stories": setHideStoriesEnabled(enabled); return true;
            case "confirm_voice_call": setConfirmVoiceCallEnabled(enabled); return true;
            case "auto_check_updates": setAutoCheckUpdatesEnabled(enabled); return true;
            default: return false;
        }
    }
}
