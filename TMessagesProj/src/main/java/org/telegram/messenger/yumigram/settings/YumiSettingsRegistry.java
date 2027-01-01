package org.telegram.messenger.yumigram.settings;

import org.telegram.messenger.yumigram.player.EqualizerCurvePlan;
import android.content.Context;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.style.UiVariantProfile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Shared index for discoverable Yumigram switches. */
public final class YumiSettingsRegistry {

    public static final class BackupData {
        public static final class Space {
            public final String name, icon;
            public final boolean visible;
            private Space(String name, String icon, boolean visible) {
                this.name = name; this.icon = icon; this.visible = visible;
            }
        }
        public final Map<String, Boolean> toggles;
        public final Map<InterfaceStyle, UiVariantProfile> interfaceProfiles;
        public final List<Integer> dashboardShortcuts;
        public final Set<String> favoriteSettings;
        public final Map<Integer, Space> spaces;
        public final String spaceOwnerFingerprint;
        public final List<Integer> spaceOrder;
        public final List<String> dockModules;
        public final boolean hasDashboard, hasSpaces;
        public final boolean hasDock;
        public final boolean hasBadgeMotion;
        public final int badgeMotion;
        public final boolean hasEqualizerCurve;
        public final Map<Integer, Integer> equalizerCurve;

        private BackupData(Map<String, Boolean> toggles, Map<InterfaceStyle, UiVariantProfile> profiles,
                           List<Integer> shortcuts, Set<String> favorites, boolean hasDashboard,
                           Map<Integer, Space> spaces, String spaceOwnerFingerprint,
                           List<Integer> spaceOrder, boolean hasSpaces,
                           List<String> dockModules, boolean hasDock,
                           boolean hasBadgeMotion, int badgeMotion, boolean hasEqualizerCurve,
                           Map<Integer, Integer> equalizerCurve) {
            this.toggles = Collections.unmodifiableMap(new LinkedHashMap<>(toggles));
            this.interfaceProfiles = Collections.unmodifiableMap(new LinkedHashMap<>(profiles));
            this.dashboardShortcuts = Collections.unmodifiableList(new ArrayList<>(shortcuts));
            this.favoriteSettings = Collections.unmodifiableSet(new LinkedHashSet<>(favorites));
            this.hasDashboard = hasDashboard;
            this.spaces = Collections.unmodifiableMap(new LinkedHashMap<>(spaces));
            this.spaceOwnerFingerprint = spaceOwnerFingerprint;
            this.spaceOrder = Collections.unmodifiableList(new ArrayList<>(spaceOrder));
            this.hasSpaces = hasSpaces;
            this.dockModules = Collections.unmodifiableList(new ArrayList<>(dockModules));
            this.hasDock = hasDock;
            this.hasBadgeMotion = hasBadgeMotion;
            this.badgeMotion = badgeMotion;
            this.hasEqualizerCurve = hasEqualizerCurve;
            this.equalizerCurve = Collections.unmodifiableMap(new LinkedHashMap<>(equalizerCurve));
        }
    }

    public static final class Entry {
        public final int title;
        public final String key;
        public final String section;
        public final String keywords;
        public final boolean defaultValue;
        private final BooleanSupplier getter;
        private final Consumer<Boolean> setter;

        private Entry(int title, String key, String section, String keywords, BooleanSupplier getter,
                      Consumer<Boolean> setter, boolean defaultValue) {
            this.title = title;
            this.key = key;
            this.section = section;
            this.keywords = keywords;
            this.getter = getter;
            this.setter = setter;
            this.defaultValue = defaultValue;
        }
    }

    private static final String ENGLISH_KEYBOARD = "`qwertyuiop[]asdfghjkl;'zxcvbnm,./";
    private static final String RUSSIAN_KEYBOARD = "ёйцукенгшщзхъфывапролджэячсмитьбю.";
    private static final String UKRAINIAN_KEYBOARD = "ґйцукенгшщзхїфівапролджєячсмитьбю.";
    private static final List<Entry> ENTRIES;

    static {
        ArrayList<Entry> entries = new ArrayList<>();
        add(entries, R.string.YumiAiEnabled, "ai_enabled", "ai", "ai agent copilot gemini chatgpt искусственный интеллект ии агент штучний інтелект помічник нейросеть нейромережа", YumiConfig::isAiEnabled, YumiConfig::setAiEnabled, true);
        add(entries, R.string.YumiAiAgentReadChat, "ai_read_chat", "ai", "read chat context читать чат контекст читати чат контекст", YumiConfig::isAiAgentReadChatEnabled, YumiConfig::setAiAgentReadChatEnabled, true);
        add(entries, R.string.YumiAiAgentReadSettings, "ai_read_settings", "ai", "read settings inspect configuration просмотр настроек чтение параметров читати налаштування перегляд параметрів", YumiConfig::isAiAgentReadSettingsEnabled, YumiConfig::setAiAgentReadSettingsEnabled, true);
        add(entries, R.string.YumiAiAgentSendMessages, "ai_send_messages", "ai", "send message отправка сообщения надсилання повідомлень", YumiConfig::isAiAgentSendMessagesEnabled, YumiConfig::setAiAgentSendMessagesEnabled, true);
        add(entries, R.string.YumiAiAgentChangeSettings, "ai_change_settings", "ai", "change settings modify настройки изменение параметров змінити налаштування", YumiConfig::isAiAgentChangeSettingsEnabled, YumiConfig::setAiAgentChangeSettingsEnabled, true);
        add(entries, R.string.YumiAiAgentAccessFiles, "ai_access_files", "ai", "access files attachments upload documents доступ файлов вложения файлы доступ до файлів вкладення документи", YumiConfig::isAiAgentAccessFilesEnabled, YumiConfig::setAiAgentAccessFilesEnabled, true);
        add(entries, R.string.YumiAiAgentSmartReplies, "ai_smart_replies", "ai", "smart replies умные ответы розумні відповіді", YumiConfig::isAiAgentSmartRepliesEnabled, YumiConfig::setAiAgentSmartRepliesEnabled, true);
        add(entries, R.string.YumiAiVoiceTranscription, "ai_voice_transcription", "ai", "voice transcription расшифровка голоса транскрипція голосу", YumiConfig::isAiVoiceTranscriptionEnabled, YumiConfig::setAiVoiceTranscriptionEnabled, true);
        add(entries, R.string.YumiSpotifyPlayer, "spotify_player", "player", "spotify music player музыка музыке плеер музика музиці плеєр песня песни трек композиция альбом очередь відтворення пісня пісні трек композиція черга", YumiConfig::isSpotifyPlayerEnabled, YumiConfig::setSpotifyPlayerEnabled, true);
        add(entries, R.string.YumiSpotifyDynamicColor, "spotify_dynamic_color", "player", "dynamic color цвет обложки динамічний колір обкладинки", YumiConfig::isSpotifyDynamicColorEnabled, YumiConfig::setSpotifyDynamicColorEnabled, true);
        add(entries, R.string.YumiEnhancedPlayer, "enhanced_player", "player", "enhanced player расширенный плеер розширений плеєр", YumiConfig::isEnhancedPlayerEnabled, YumiConfig::setEnhancedPlayerEnabled, true);
        add(entries, R.string.YumiEqualizer, "equalizer", "player", "equalizer эквалайзер sound звук еквалайзер звук", YumiConfig::isEqualizerEnabled, YumiConfig::setEqualizerEnabled, false);
        add(entries, R.string.YumiProfileV2, "profile_v2", "interface", "profile profile card профиль профіль", YumiConfig::isProfileV2Enabled, YumiConfig::setProfileV2Enabled, true);
        add(entries, R.string.YumiHideStories, "hide_stories", "interface", "hide stories скрыть истории приховати історії", YumiConfig::isHideStoriesEnabled, YumiConfig::setHideStoriesEnabled, false);
        add(entries, R.string.YumiHideSponsored, "hide_sponsored", "interface", "sponsored ads реклама спонсорские реклама", YumiConfig::isHideSponsoredEnabled, YumiConfig::setHideSponsoredEnabled, true);
        add(entries, R.string.YumiConfirmVoiceCall, "confirm_voice_call", "interface", "confirm call звонок подтверждение дзвінок підтвердження", YumiConfig::isConfirmVoiceCallEnabled, YumiConfig::setConfirmVoiceCallEnabled, false);
        add(entries, R.string.YumiTikTokMedia, "tiktok_media", "interface", "tiktok tt video photo carousel media native link тикток тт відео фото карусель медіа ссылка посилання", YumiConfig::isTikTokMediaEnabled, YumiConfig::setTikTokMediaEnabled, true);
        add(entries, R.string.YumiTikTokAutoCaption, "tiktok_auto_caption", "interface", "tiktok caption author description тикток підпис автор опис подпись описание", YumiConfig::isTikTokAutoCaptionEnabled, YumiConfig::setTikTokAutoCaptionEnabled, false);
        add(entries, R.string.YumiTikTokCarouselAudio, "tiktok_carousel_audio", "interface", "tiktok carousel audio music sound тикток карусель музика звук музыка", YumiConfig::isTikTokCarouselAudioEnabled, YumiConfig::setTikTokCarouselAudioEnabled, true);
        add(entries, R.string.YumiUpdateAutoCheck, "auto_check_updates", "updates", "update release download apk апк apk-file github actions automatic auto check automatically background scheduled обновление обновления обновить апдейт апдейты обновы проверка обновлений автоматическая проверка автоматически фоновые скачать скачивание загрузить загрузка установка установить версия релиз сборка сборки разработчиков github actions обновлення оновити перевірка оновлень завантажити завантаження скачати встановити версія реліз збірка збірки розробників", YumiConfig::isAutoCheckUpdatesEnabled, YumiConfig::setAutoCheckUpdatesEnabled, true);
        ENTRIES = Collections.unmodifiableList(entries);
    }

    private YumiSettingsRegistry() {}

    private static void add(List<Entry> entries, int title, String key, String section, String keywords,
                            BooleanSupplier getter, Consumer<Boolean> setter, boolean defaultValue) {
        entries.add(new Entry(title, key, section, key.replace('_', ' ') + " " + keywords,
                getter, setter, defaultValue));
    }

    private static android.content.SharedPreferences currentDashboardPreferences() {
        if (ApplicationLoader.applicationContext == null) return null;
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT) return null;
        long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        String preferenceOwner = owner != 0 ? Long.toString(owner) : "slot" + account;
        return ApplicationLoader.applicationContext
                .getSharedPreferences("yumi_home_" + preferenceOwner, Context.MODE_PRIVATE);
    }

    private static final List<String> DEFAULT_DOCK_MODULES = Collections.unmodifiableList(
            java.util.Arrays.asList("AI", "SAVED", "SEARCH", "MUSIC", "COMPOSE", "UPDATES", "SETTINGS"));

    // Backups before schema 11 can contain retired settings. They are never restored.
    private static final Set<String> REMOVED_PRIVACY_KEYS = Set.of(
            "ghost_mode", "hide_read", "hide_typing", "hide_story_views", "hide_voice_listen",
            "stay_offline", "anti_delete", "save_deleted_media", "save_secret_media",
            "gallery_photos", "gallery_videos", "send_secret_media_read", "allow_secret_screenshots");

    /** Keep the persisted non-retired IDs; 0 is no longer an available shortcut. */
    public static int[] normalizeDashboardSlots(int[] requested) {
        int[] result = new int[3];
        boolean[] used = new boolean[6];
        for (int i = 0; i < result.length; i++) {
            int action = requested[i];
            if (action > 0 && action < used.length && !used[action]) {
                result[i] = action;
                used[action] = true;
            }
        }
        for (int i = 0; i < result.length; i++) {
            if (result[i] != 0) continue;
            for (int action = 1; action < used.length; action++) {
                if (used[action]) continue;
                result[i] = action;
                used[action] = true;
                break;
            }
        }
        return result;
    }

    public static int[] dashboardSlots(android.content.SharedPreferences prefs) {
        int[] requested = new int[3];
        for (int i = 0; i < requested.length; i++)
            requested[i] = prefs == null ? i + 1 : prefs.getInt("shortcut" + i, i + 1);
        return normalizeDashboardSlots(requested);
    }

    public static Set<String> activeDashboardFavorites(Set<String> saved) {
        Set<String> result = new LinkedHashSet<>();
        for (Entry entry : ENTRIES) if (saved.contains(entry.key)) result.add(entry.key);
        return result;
    }

    private static List<String> activeDockModules(String saved) {
        LinkedHashSet<String> active = new LinkedHashSet<>();
        for (String module : saved.split(",", -1))
            if (DEFAULT_DOCK_MODULES.contains(module)) active.add(module);
        return active.isEmpty() ? DEFAULT_DOCK_MODULES : new ArrayList<>(active);
    }

    private static android.content.SharedPreferences currentDockPreferences() {
        if (ApplicationLoader.applicationContext == null) return null;
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT) return null;
        long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        String preferenceOwner = owner != 0 ? Long.toString(owner) : "slot" + account;
        return ApplicationLoader.applicationContext
                .getSharedPreferences("yumi_dock_" + preferenceOwner, Context.MODE_PRIVATE);
    }

    public static List<Entry> entries() {
        return ENTRIES;
    }

    /** Search-result category shared by Yumigram and Telegram settings search. */
    public static int searchPathTitle(Entry entry) {
        if (entry == null) return R.string.YumiMenuInterface;
        return switch (entry.section) {
            case "player" -> R.string.YumiMusicShort;
            case "ai" -> R.string.YumiMenuAI;
            case "updates" -> R.string.YumiMenuUpdate;
            default -> R.string.YumiMenuInterface;
        };
    }

    public static int searchPathIcon(Entry entry) {
        int title = searchPathTitle(entry);
        if (title == R.string.YumiMusicShort) return R.drawable.yumi_category_player;
        if (title == R.string.YumiMenuAI) return R.drawable.yumi_category_ai;
        if (title == R.string.YumiMenuUpdate) return R.drawable.yumi_category_update;
        return R.drawable.yumi_category_interface;
    }

    /** Stable exact setting keys for AI tool descriptions and other clients. */
    public static String keysForAgent() {
        StringBuilder keys = new StringBuilder();
        for (Entry entry : ENTRIES) {
            if (keys.length() > 0) keys.append(", ");
            keys.append(entry.key);
        }
        return keys.toString();
    }

    public static List<Entry> search(String query) {
        return PreparedSearch.search(query);
    }

    /**
     * The per-search query and row preparation avoids repeated normalization,
     * transliteration/tokenization and expensive comparator scoring. Nothing
     * survives a search: titles and plugin/account state are never cached.
     */
    private static final class PreparedSearch {
        private static final java.util.regex.Pattern WORDS =
                java.util.regex.Pattern.compile("[^\\p{L}\\p{N}]+");

        private static final class Word {
            final String raw;
            private String trans;

            Word(String raw) { this.raw = raw; }

            String trans() {
                if (trans == null) trans = transliterate(raw);
                return trans;
            }
        }

        private static final class Text {
            final String raw;
            private String trans;
            private Word[] words;

            Text(String value) {
                raw = value == null ? "" : value.toLowerCase(Locale.ROOT);
            }

            String trans() {
                if (trans == null) trans = transliterate(raw);
                return trans;
            }

            Word[] words() {
                if (words == null) {
                    String[] parts = WORDS.split(raw);
                    words = new Word[parts.length];
                    for (int i = 0; i < parts.length; i++) words[i] = new Word(parts[i]);
                }
                return words;
            }
        }

        private static final class Layout {
            final String raw, trans;
            final boolean different, nonEmpty;
            private int valid;

            Layout(String original, String converted) {
                raw = converted;
                different = !raw.equals(original);
                trans = different ? transliterate(raw) : "";
                nonEmpty = !trans.trim().isEmpty();
            }

            boolean valid() {
                if (valid == 0) valid = nonEmptyTransliteration(raw, trans) ? 1 : -1;
                return valid > 0;
            }
        }

        private static final class Query {
            final String raw;
            final int shortcut;
            private String trans;
            private Layout[] layouts;
            private Word[] words;
            private int valid;

            Query(String input) {
                raw = input == null ? "" : input.trim().toLowerCase(Locale.ROOT);
                shortcut = raw.isEmpty() ? 1 :
                        !raw.contains(" ") && isSearchStopWord(raw) ?
                                (isGenericSettingsWord(raw) ? 1 : -1) : 0;
            }

            String trans() {
                if (trans == null) trans = transliterate(raw);
                return trans;
            }

            boolean valid() {
                if (valid == 0) valid = nonEmptyTransliteration(raw, trans()) ? 1 : -1;
                return valid > 0;
            }

            Layout[] layouts() {
                if (layouts == null) {
                    layouts = new Layout[]{
                            new Layout(raw, swapKeyboardLayout(raw, RUSSIAN_KEYBOARD)),
                            new Layout(raw, swapKeyboardLayout(raw, UKRAINIAN_KEYBOARD)),
                            new Layout(raw, swapCyrillicToEnglishLayout(raw, RUSSIAN_KEYBOARD)),
                            new Layout(raw, swapCyrillicToEnglishLayout(raw, UKRAINIAN_KEYBOARD))
                    };
                }
                return layouts;
            }

            Word[] words() {
                if (words == null) {
                    String[] parts = WORDS.split(raw);
                    int n = 0;
                    for (String part : parts) {
                        if (part.length() > 2 && !isSearchStopWord(part)) {
                            parts[n++] = part;
                        }
                    }
                    words = new Word[n];
                    for (int i = 0; i < n; i++) words[i] = new Word(parts[i]);
                }
                return words;
            }
        }

        private static boolean keyboard(Query query, Text terms, String title) {
            for (Layout layout : query.layouts()) {
                if (layout.different && layout.nonEmpty &&
                        (title.equals(layout.raw) || title.startsWith(layout.raw) ||
                         terms.raw.contains(layout.raw) ||
                         layout.valid() && terms.trans().contains(layout.trans))) return true;
            }
            return false;
        }

        private static boolean matches(Query query, String value) {
            if (query.shortcut != 0) return query.shortcut > 0;
            Text terms = new Text(value);
            if (keyboard(query, terms, terms.raw)) return true;
            if (query.raw.length() <= 2) {
                for (Word word : terms.words()) {
                    if (word.raw.equals(query.raw)) return true;
                    for (Layout layout : query.layouts()) {
                        if (layout.different && word.raw.equals(layout.raw)) return true;
                    }
                    if (query.raw.length() == 2 && !query.trans().isEmpty() &&
                            word.trans().startsWith(query.trans())) return true;
                }
                return false;
            }
            if (terms.raw.contains(query.raw) ||
                    query.valid() && terms.trans().contains(query.trans())) return true;
            for (Word queryWord : query.words()) {
                boolean found = false;
                for (Word word : terms.words()) {
                    String a = queryWord.raw, b = word.raw;
                    if (b.contains(a) ||
                            Math.min(a.length(), b.length()) >= 4 &&
                            (b.startsWith(a) || a.startsWith(b))) {
                        found = true;
                        break;
                    }
                    String at = queryWord.trans(), bt = word.trans();
                    if (!at.isEmpty() && bt.contains(at) ||
                            Math.min(at.length(), bt.length()) >= 4 &&
                            (bt.startsWith(at) || at.startsWith(bt)) ||
                            a.length() >= 4 && b.length() >= 4 && editDistanceAtMostOne(a, b) ||
                            at.length() >= 4 && bt.length() >= 4 && editDistanceAtMostOne(at, bt)) {
                        found = true;
                        break;
                    }
                }
                if (!found) return false;
            }
            return query.words().length != 0;
        }

        private static int score(Query query, Entry entry) {
            if (entry.key.equals(query.raw)) return 100;
            String title = YumiLocale.getString(entry.title).trim().toLowerCase(Locale.ROOT);
            if (title.equals(query.raw)) return 95;
            if (entry.key.startsWith(query.raw)) return 90;
            if (title.startsWith(query.raw)) return 85;
            if (title.contains(query.raw)) return 80;
            Text terms = new Text(entry.keywords + " " + title);
            if (keyboard(query, terms, title)) return 78;
            String transQuery = query.trans(), transTitle = transliterate(title);
            if (!transQuery.isEmpty() && transTitle.startsWith(transQuery)) return 75;
            if (!transQuery.isEmpty() && transTitle.contains(transQuery)) return 70;
            int total = 0, count = 0;
            for (Word queryWord : query.words()) {
                int best = 0;
                String a = queryWord.raw, at = queryWord.trans();
                for (Word word : terms.words()) {
                    String b = word.raw;
                    if (b.isEmpty()) continue;
                    if (b.equals(a)) best = Math.max(best, 90);
                    else if (b.startsWith(a) || a.startsWith(b)) best = Math.max(best, 80);
                    else if (b.contains(a)) best = Math.max(best, 70);
                    String bt = word.trans();
                    if (!at.isEmpty() && bt.equals(at)) best = Math.max(best, 68);
                    else if (!at.isEmpty() && bt.contains(at)) best = Math.max(best, 62);
                    if (a.length() >= 4 && b.length() >= 4 &&
                            editDistanceAtMostOne(a, b)) best = Math.max(best, 55);
                    if (at.length() >= 4 && bt.length() >= 4 &&
                            editDistanceAtMostOne(at, bt)) best = Math.max(best, 52);
                }
                if (best > 0) {
                    total += best;
                    count++;
                }
            }
            return count == 0 ? 0 : total / count;
        }

        private record Scored(Entry entry, int score) {}

        static List<Entry> search(String input) {
            Query query = new Query(input);
            ArrayList<Entry> found = new ArrayList<>();
            for (Entry entry : ENTRIES) {
                if (entry.key.equals(query.raw) || matches(query, entry.keywords) ||
                        matches(query, YumiLocale.getString(entry.title))) found.add(entry);
            }
            if (found.size() > 1 && !query.raw.isEmpty()) {
                ArrayList<Scored> ranked = new ArrayList<>(found.size());
                for (Entry entry : found) ranked.add(new Scored(entry, score(query, entry)));
                // List.sort is stable; equal scores keep registry declaration order.
                ranked.sort((left, right) -> Integer.compare(right.score, left.score));
                for (int i = 0; i < ranked.size(); i++) found.set(i, ranked.get(i).entry);
            }
            return found;
        }
    }

    public static Boolean getBoolean(String key) {
        Entry entry = findByKey(key);
        return entry == null ? null : entry.getter.getAsBoolean();
    }

    public static String title(String key) {
        Entry entry = findByKey(key);
        return entry == null ? null : YumiLocale.getString(entry.title);
    }

    private static final String HISTORY = "yumi_settings_history";
    private static final String NAMED_HISTORY = "named_items";
    private static final Map<String, Boolean> previous = new HashMap<>();
    private static final Set<Object> trackingOwners = Collections.newSetFromMap(new IdentityHashMap<>());
    private static android.content.SharedPreferences tracked;
    private static volatile boolean applyingBatch;
    private static final android.content.SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, changed) -> {
        Entry entry = findByPreference(changed);
        if (entry == null) return;
        boolean before = previous.getOrDefault(entry.key, entry.getter.getAsBoolean());
        boolean after = entry.getter.getAsBoolean();
        previous.put(entry.key, after);
        if (applyingBatch) return;
        recordChange(entry.key, before, after);
    };

    /** Track direct changes made by legacy settings screens while the settings hub is open. */
    public static synchronized void beginTracking(Object owner) {
        if (owner == null || !trackingOwners.add(owner)) return;
        if (ApplicationLoader.applicationContext == null) {
            trackingOwners.remove(owner);
            return;
        }
        android.content.SharedPreferences current = ApplicationLoader.applicationContext
                .getSharedPreferences("yumigram_config", Context.MODE_PRIVATE);
        if (tracked == current) return;
        if (tracked != null) tracked.unregisterOnSharedPreferenceChangeListener(listener);
        tracked = current;
        previous.clear();
        for (Entry entry : ENTRIES) previous.put(entry.key, entry.getter.getAsBoolean());
        tracked.registerOnSharedPreferenceChangeListener(listener);
    }

    public static synchronized void endTracking(Object owner) {
        if (owner == null || !trackingOwners.remove(owner) || !trackingOwners.isEmpty() || tracked == null) return;
        tracked.unregisterOnSharedPreferenceChangeListener(listener);
        tracked = null;
        previous.clear();
    }

    private static Entry findByPreference(String key) {
        if (key == null) return null;
        String configKey = switch (key) {
            case YumiConfig.KEY_AI_ENABLED -> "ai_enabled";
            case YumiConfig.KEY_AI_AGENT_READ_CHAT -> "ai_read_chat";
            case YumiConfig.KEY_AI_AGENT_READ_SETTINGS -> "ai_read_settings";
            case YumiConfig.KEY_AI_AGENT_SEND_MESSAGES -> "ai_send_messages";
            case YumiConfig.KEY_AI_AGENT_CHANGE_SETTINGS -> "ai_change_settings";
            case YumiConfig.KEY_AI_AGENT_ACCESS_FILES -> "ai_access_files";
            case YumiConfig.KEY_AI_AGENT_SMART_REPLIES -> "ai_smart_replies";
            case YumiConfig.KEY_AI_VOICE_TRANSCRIPTION -> "ai_voice_transcription";
            case YumiConfig.KEY_SPOTIFY_PLAYER -> "spotify_player";
            case YumiConfig.KEY_SPOTIFY_DYNAMIC_COLOR -> "spotify_dynamic_color";
            case YumiConfig.KEY_ENHANCED_PLAYER -> "enhanced_player";
            case YumiConfig.KEY_EQUALIZER_ENABLED -> "equalizer";
            case YumiConfig.KEY_PROFILE_V2 -> "profile_v2";
            case YumiConfig.KEY_HIDE_STORIES -> "hide_stories";
            case YumiConfig.KEY_HIDE_SPONSORED -> "hide_sponsored";
            case YumiConfig.KEY_CONFIRM_VOICE_CALL -> "confirm_voice_call";
            case YumiConfig.KEY_AUTO_CHECK_UPDATES -> "auto_check_updates";
            default -> null;
        };
        return findByKey(configKey);
    }

    public static synchronized void recordChange(String key, boolean before, boolean after) {
        if (applyingBatch || before == after || ApplicationLoader.applicationContext == null) return;
        var prefs = ApplicationLoader.applicationContext.getSharedPreferences(HISTORY, Context.MODE_PRIVATE);
        String old = prefs.getString("items", "");
        String row = System.currentTimeMillis() + "|" + key + "|" + after;
        String[] rows = old.isEmpty() ? new String[0] : old.split("\\n");
        StringBuilder next = new StringBuilder(row);
        for (int i = 0; i < rows.length && i < 19; i++) if (next.length() < 6000) next.append('\n').append(rows[i]);
        prefs.edit().putString("items", next.toString()).apply();
    }

    public static synchronized List<String> recentChanges() {
        if (ApplicationLoader.applicationContext == null) return Collections.emptyList();
        String data = ApplicationLoader.applicationContext.getSharedPreferences(HISTORY, Context.MODE_PRIVATE).getString("items", "");
        ArrayList<String> result = new ArrayList<>();
        if (data.isEmpty()) return result;
        for (String row : data.split("\\n")) {
            String[] part = row.split("\\|", 3);
            if (part.length != 3) continue;
            Entry entry = findByKey(part[1]);
            try {
                long timestamp = Long.parseLong(part[0]);
                if (timestamp >= 0 && entry != null
                        && ("true".equalsIgnoreCase(part[2]) || "false".equalsIgnoreCase(part[2])))
                    result.add(part[0] + "|" + entry.title + "|" + Boolean.parseBoolean(part[2]));
            } catch (NumberFormatException ignored) {}
            if (result.size() == 20) break;
        }
        return result;
    }

    /** Records changes whose value is not a boolean, such as a profile or a shortcut order. */
    public static synchronized void recordNamedChange(int title, String before, String after) {
        if (title == 0 || before == null || after == null || before.equals(after)
                || ApplicationLoader.applicationContext == null) return;
        try { ApplicationLoader.applicationContext.getResources().getResourceName(title); }
        catch (android.content.res.Resources.NotFoundException ignored) { return; }
        String oldValue = historyValue(before), newValue = historyValue(after);
        var prefs = ApplicationLoader.applicationContext.getSharedPreferences(HISTORY, Context.MODE_PRIVATE);
        String old = prefs.getString(NAMED_HISTORY, "");
        String row = System.currentTimeMillis() + "|" + title + "|" + oldValue + "|" + newValue;
        String[] rows = old.isEmpty() ? new String[0] : old.split("\\n");
        StringBuilder next = new StringBuilder(row);
        for (int i = 0; i < rows.length && i < 19; i++) if (next.length() < 6000) next.append('\n').append(rows[i]);
        prefs.edit().putString(NAMED_HISTORY, next.toString()).apply();
    }

    private static String historyValue(String value) {
        StringBuilder cleaned = new StringBuilder(value.length());
        for (int offset = 0; offset < value.length();) {
            int point = value.codePointAt(offset);
            offset += Character.charCount(point);
            if (point == '|' || Character.isISOControl(point)) cleaned.append(' ');
            else cleaned.appendCodePoint(point);
        }
        String text = cleaned.toString().trim();
        int points = text.codePointCount(0, text.length());
        return points <= 80 ? text : text.substring(0, text.offsetByCodePoints(0, 79)) + "…";
    }

    public static synchronized List<String> recentNamedChanges() {
        if (ApplicationLoader.applicationContext == null) return Collections.emptyList();
        String data = ApplicationLoader.applicationContext.getSharedPreferences(HISTORY, Context.MODE_PRIVATE)
                .getString(NAMED_HISTORY, "");
        ArrayList<String> result = new ArrayList<>();
        if (data.isEmpty()) return result;
        for (String row : data.split("\\n")) {
            String[] part = row.split("\\|", 4);
            if (part.length != 4) continue;
            try {
                Long.parseLong(part[0]);
                int title = Integer.parseInt(part[1]);
                if (title == R.string.YumiMenuGhost || title == R.string.YumiGhostExceptions
                        || title == R.string.YumiSectionSecretMedia || title == R.string.YumiDeletedRetention) continue;
                ApplicationLoader.applicationContext.getResources().getResourceName(title);
            }
            catch (NumberFormatException | android.content.res.Resources.NotFoundException ignored) { continue; }
            result.add(row);
            if (result.size() == 20) break;
        }
        return result;
    }

    public static synchronized void clearHistory() {
        if (ApplicationLoader.applicationContext != null) ApplicationLoader.applicationContext
                .getSharedPreferences(HISTORY, Context.MODE_PRIVATE).edit().remove("items").remove(NAMED_HISTORY).apply();
    }

    public static synchronized boolean setBoolean(String key, boolean value) {
        Entry entry = findByKey(key);
        if (entry == null) return false;
        boolean before = entry.getter.getAsBoolean();
        entry.setter.accept(value);
        boolean after = entry.getter.getAsBoolean();
        recordSettingChange(entry, before, after);
        return true;
    }

    private static void recordSettingChange(Entry entry, boolean before, boolean after) {
        if (tracked == null) recordChange(entry.key, before, after);
    }

    /** Validate and apply a reviewed settings batch as one in-memory transaction. */
    public static synchronized boolean applyBooleanChanges(Map<String, Boolean> expected,
                                                            Map<String, Boolean> target) {
        if (expected == null || target == null || target.isEmpty() || target.size() > 8
                || expected.size() != target.size()) return false;
        LinkedHashMap<Entry, Boolean> originals = new LinkedHashMap<>();
        for (Map.Entry<String, Boolean> change : target.entrySet()) {
            if (change.getKey() == null || change.getValue() == null || !expected.containsKey(change.getKey())) return false;
            Entry entry = findByKey(change.getKey());
            Boolean old = expected.get(change.getKey());
            if (entry == null || old == null || entry.getter.getAsBoolean() != old) return false;
            originals.put(entry, old);
        }

        ArrayList<Entry> rollbackOrder = new ArrayList<>(originals.keySet());
        applyingBatch = true;
        try {
            try {
                for (Map.Entry<Entry, Boolean> original : originals.entrySet()) {
                    Entry entry = original.getKey();
                    boolean next = target.get(entry.key);
                    if (original.getValue() == next) continue;
                    entry.setter.accept(next);
                    if (entry.getter.getAsBoolean() != next) throw new IllegalStateException("Setting did not retain its requested value: " + entry.key);
                }
                for (Entry entry : originals.keySet()) {
                    if (entry.getter.getAsBoolean() != target.get(entry.key))
                        throw new IllegalStateException("A setting dependency changed the reviewed value: " + entry.key);
                }
            } catch (RuntimeException error) {
                for (int i = rollbackOrder.size() - 1; i >= 0; i--) {
                    Entry entry = rollbackOrder.get(i);
                    try { entry.setter.accept(originals.get(entry)); }
                    catch (RuntimeException rollbackError) { org.telegram.messenger.FileLog.e("Yumi settings batch rollback failed: " + entry.key, rollbackError); }
                }
                org.telegram.messenger.FileLog.e("Yumi settings batch could not be applied", error);
                return false;
            }
        } finally {
            if (tracked != null) {
                for (Entry entry : originals.keySet()) previous.put(entry.key, entry.getter.getAsBoolean());
            }
            applyingBatch = false;
        }

        for (Map.Entry<Entry, Boolean> original : originals.entrySet()) {
            Entry entry = original.getKey();
            boolean next = target.get(entry.key);
            if (original.getValue() != next) recordChange(entry.key, original.getValue(), next);
        }
        return true;
    }

    private static String badgeMotionLabel(int value) {
        int resource = switch (Math.max(0, Math.min(2, value))) {
            case 0 -> R.string.YumiBadgeStill;
            case 1 -> R.string.YumiBadgeSoft;
            default -> R.string.YumiBadgeFull;
        };
        return YumiLocale.getString(resource);
    }

    public static int getBadgeMotion() {
        if (ApplicationLoader.applicationContext == null) return 2;
        return Math.max(0, Math.min(2, ApplicationLoader.applicationContext
                .getSharedPreferences("yumigram_config", Context.MODE_PRIVATE).getInt("badgeMotion", 2)));
    }

    /** Restore the default badge animation and record a user-visible history entry. */
    public static boolean resetBadgeMotion() {
        if (ApplicationLoader.applicationContext == null) return false;
        android.content.SharedPreferences config = ApplicationLoader.applicationContext
                .getSharedPreferences("yumigram_config", Context.MODE_PRIVATE);
        int before = Math.max(0, Math.min(2, config.getInt("badgeMotion", 2)));
        config.edit().remove("badgeMotion").apply();
        if (before == 2) return false;
        recordNamedChange(R.string.YumigramBadgeTitle, badgeMotionLabel(before), badgeMotionLabel(2));
        return true;
    }

    /** Reset Yumigram switches and interface profiles, retaining themes, accounts, plugins and chat data. */
    public static void resetAll() {
        for (Entry entry : ENTRIES) {
            setBoolean(entry.key, defaultValue(entry.key));
        }
        if (!changedInterfaceProfiles().isEmpty()) resetInterfaceProfiles();
        resetCurrentSpaces();
        org.telegram.messenger.yumigram.player.YumiPlayerController.resetSavedCurve();
        resetBadgeMotion();
    }

    public static boolean hasCurrentSpaceOverrides() {
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT) return false;
        ArrayList<org.telegram.messenger.MessagesController.DialogFilter> filters =
                org.telegram.messenger.MessagesController.getInstance(account).getDialogFilters();
        if (org.telegram.messenger.yumigram.style.YumiSpaceOrder.hasCustomOrder(account, filters)) return true;
        for (org.telegram.messenger.MessagesController.DialogFilter filter : filters) {
            if (filter.id <= 0) continue;
            if (org.telegram.messenger.yumigram.style.YumiSpaceLabels.hasOverride(account, filter.id)
                    || !org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(account, filter.id)
                    || !org.telegram.messenger.yumigram.style.YumiSpaceIcons.get(account, filter.id).isEmpty()) return true;
        }
        return false;
    }

    public static void resetCurrentSpaces() {
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT) return;
        if (!hasCurrentSpaceOverrides()) return;
        for (org.telegram.messenger.MessagesController.DialogFilter filter :
                org.telegram.messenger.MessagesController.getInstance(account).getDialogFilters()) {
            if (filter.id <= 0) continue;
            org.telegram.messenger.yumigram.style.YumiSpaceLabels.set(account, filter.id, "");
            org.telegram.messenger.yumigram.style.YumiSpaceLabels.setVisible(account, filter.id, true);
            org.telegram.messenger.yumigram.style.YumiSpaceIcons.set(account, filter.id, "");
        }
        org.telegram.messenger.yumigram.style.YumiSpaceOrder.reset(account);
        org.telegram.messenger.yumigram.style.UiStyleManager.applyProfileChanges();
    }

    public static List<InterfaceStyle> changedInterfaceProfiles() {
        ArrayList<InterfaceStyle> result = new ArrayList<>();
        for (InterfaceStyle style : InterfaceStyle.values()) {
            if (!YumiConfig.getUiVariantProfile(style).toJson().equals(UiVariantProfile.defaults(style).toJson())) {
                result.add(style);
            }
        }
        return result;
    }

    public static void resetInterfaceProfiles() {
        InterfaceStyle activeStyle = UiStyleManager.getCurrent();
        String activeBefore = YumiConfig.getUiVariantProfile(activeStyle).toJson();
        for (InterfaceStyle style : InterfaceStyle.values()) {
            YumiConfig.setUiVariantProfile(UiVariantProfile.defaults(style));
        }
        if (!activeBefore.equals(YumiConfig.getUiVariantProfile(activeStyle).toJson()))
            UiStyleManager.applyProfileChanges();
    }

    public static boolean defaultValue(String key) {
        Entry entry = findByKey(key);
        return entry != null && entry.defaultValue;
    }

    private static Entry findByKey(String key) {
        if (key == null) return null;
        String normalized = key.trim().toLowerCase(Locale.ROOT);
        for (Entry entry : ENTRIES) if (entry.key.equals(normalized)) return entry;
        return null;
    }

    private static int requireInteger(org.json.JSONObject object, String key) throws org.json.JSONException {
        Object value = object.get(key);
        if (!(value instanceof Number)) throw new org.json.JSONException("Invalid integer: " + key);
        Number number = (Number) value;
        int result = number.intValue();
        if (number.doubleValue() != result) throw new org.json.JSONException("Invalid integer: " + key);
        return result;
    }

    /** Returns a stable snapshot suitable for backup/export previews. */
    public static Map<String, Boolean> snapshotBooleans() {
        LinkedHashMap<String, Boolean> values = new LinkedHashMap<>();
        for (Entry entry : ENTRIES) {
            Boolean value = getBoolean(entry.key);
            if (value != null) values.put(entry.key, value);
        }
        return Collections.unmodifiableMap(values);
    }

    /** Portable Yumigram settings backup; account-local chat IDs and saved media are excluded. */
    public static String exportBackup() throws org.json.JSONException {
        org.json.JSONObject toggles = new org.json.JSONObject();
        for (Map.Entry<String, Boolean> entry : snapshotBooleans().entrySet()) toggles.put(entry.getKey(), entry.getValue());
        org.json.JSONObject profiles = new org.json.JSONObject();
        for (InterfaceStyle style : InterfaceStyle.values()) {
            profiles.put(style.key, new org.json.JSONObject(YumiConfig.getUiVariantProfile(style).toJson()));
        }
        org.json.JSONObject root = new org.json.JSONObject();
        root.put("format", "yumigram-settings");
        root.put("exported_at", System.currentTimeMillis());
        root.put("toggles", toggles);
        root.put("interface_profiles", profiles);
        org.json.JSONObject dashboard = new org.json.JSONObject();
        android.content.SharedPreferences home = currentDashboardPreferences();
        org.json.JSONArray shortcuts = new org.json.JSONArray();
        for (int action : dashboardSlots(home)) shortcuts.put(action);
        org.json.JSONArray favorites = new org.json.JSONArray();
        Set<String> savedFavorites = home == null ? Collections.emptySet()
                : home.getStringSet("favoriteSettings", Collections.emptySet());
        for (Entry entry : ENTRIES) if (savedFavorites.contains(entry.key)) favorites.put(entry.key);
        dashboard.put("shortcuts", shortcuts);
        dashboard.put("favorites", favorites);
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        ArrayList<org.telegram.messenger.MessagesController.DialogFilter> filters = account >= 0
                && account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                ? org.telegram.messenger.MessagesController.getInstance(account).getDialogFilters() : new ArrayList<>();
        org.json.JSONObject spaces = new org.json.JSONObject();
        for (org.telegram.messenger.MessagesController.DialogFilter filter : filters) {
            if (filter.id <= 0 || filter.isDefault()) continue;
            org.json.JSONObject space = new org.json.JSONObject();
            space.put("name", org.telegram.messenger.yumigram.style.YumiSpaceLabels.hasOverride(account, filter.id)
                    ? org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(account, filter.id, "") : "");
            space.put("icon", org.telegram.messenger.yumigram.style.YumiSpaceIcons.get(account, filter.id));
            space.put("visible", org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(account, filter.id));
            spaces.put(Integer.toString(filter.id), space);
        }
        org.json.JSONArray spaceOrder = new org.json.JSONArray();
        for (Integer id : org.telegram.messenger.yumigram.style.YumiSpaceOrder.orderedCustomIds(account, filters))
            spaceOrder.put(id);
        org.json.JSONObject equalizerCurve = new org.json.JSONObject();
        for (Map.Entry<Integer, Integer> band : org.telegram.messenger.yumigram.player.YumiPlayerController.savedCurve().entrySet())
            equalizerCurve.put(Integer.toString(band.getKey()), band.getValue());
        root.put("equalizer_curve", equalizerCurve);
        root.put("schema", 11);
        root.put("dashboard", dashboard);
        root.put("spaces", spaces);
        root.put("space_owner", currentSpaceOwnerFingerprint());
        root.put("space_order", spaceOrder);
        android.content.SharedPreferences dock = currentDockPreferences();
        org.json.JSONArray dockModules = new org.json.JSONArray();
        for (String module : activeDockModules(dock == null ? "" : dock.getString("order", ""))) dockModules.put(module);
        root.put("action_dock", dockModules);
        android.content.SharedPreferences config = ApplicationLoader.applicationContext == null ? null
                : ApplicationLoader.applicationContext.getSharedPreferences("yumigram_config", Context.MODE_PRIVATE);
        root.put("badge_motion", config == null ? 2 : Math.max(0, Math.min(2, config.getInt("badgeMotion", 2))));
        return root.toString(2);
    }

    /** Parse and validate completely before callers preview or apply any changes. */
    public static BackupData parseBackupData(String json) throws org.json.JSONException {
        if (json == null || json.length() > 65536) throw new org.json.JSONException("Invalid backup size");
        org.json.JSONObject root = new org.json.JSONObject(json);
        int schema = requireInteger(root, "schema");
        if (!"yumigram-settings".equals(root.optString("format")) || schema < 1 || schema > 11)
            throw new org.json.JSONException("Unsupported backup format");
        org.json.JSONObject toggles = root.optJSONObject("toggles");
        if (toggles == null || toggles.length() == 0 || toggles.length() > 64)
            throw new org.json.JSONException("No settings found in backup");
        LinkedHashMap<String, Boolean> values = new LinkedHashMap<>();
        java.util.Iterator<String> keys = toggles.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Entry entry = findByKey(key);
            if (entry == null) continue;
            Object value = toggles.get(key);
            if (!(value instanceof Boolean)) throw new org.json.JSONException("Invalid setting value: " + key);
            values.put(key, (Boolean) value);
        }
        if (values.isEmpty()) throw new org.json.JSONException("Backup has no compatible settings");
        LinkedHashMap<InterfaceStyle, UiVariantProfile> profiles = new LinkedHashMap<>();
        if (schema >= 2) {
            org.json.JSONObject savedProfiles = root.optJSONObject("interface_profiles");
            if (savedProfiles == null || savedProfiles.length() == 0
                    || savedProfiles.length() > InterfaceStyle.values().length)
                throw new org.json.JSONException("Invalid interface profiles");
            java.util.Iterator<String> profileKeys = savedProfiles.keys();
            while (profileKeys.hasNext()) {
                String key = profileKeys.next();
                InterfaceStyle style = null;
                for (InterfaceStyle candidate : InterfaceStyle.values()) {
                    if (candidate.key.equals(key)) { style = candidate; break; }
                }
                org.json.JSONObject profileJson = savedProfiles.optJSONObject(key);
                if (style == null || profileJson == null
                        || !UiVariantProfile.isCompatibleJson(style, profileJson.toString()))
                    throw new org.json.JSONException("Invalid interface profile: " + key);
                profiles.put(style, UiVariantProfile.fromJson(style, profileJson.toString()));
            }
        }
        ArrayList<Integer> dashboardShortcuts = new ArrayList<>();
        LinkedHashSet<String> favorites = new LinkedHashSet<>();
        if (schema >= 3) {
            org.json.JSONObject dashboard = root.optJSONObject("dashboard");
            org.json.JSONArray shortcuts = dashboard == null ? null : dashboard.optJSONArray("shortcuts");
            org.json.JSONArray savedFavorites = dashboard == null ? null : dashboard.optJSONArray("favorites");
            if (shortcuts == null || shortcuts.length() != 3 || savedFavorites == null
                    || savedFavorites.length() > ENTRIES.size() + (schema < 11 ? REMOVED_PRIVACY_KEYS.size() : 0))
                throw new org.json.JSONException("Invalid dashboard settings");
            boolean[] used = new boolean[6];
            for (int i = 0; i < shortcuts.length(); i++) {
                Object value = shortcuts.get(i);
                if (!(value instanceof Number)) throw new org.json.JSONException("Invalid dashboard shortcut");
                Number number = (Number) value;
                int action = number.intValue();
                if (number.doubleValue() != action) throw new org.json.JSONException("Invalid dashboard shortcut");
                if (action < (schema >= 11 ? 1 : 0) || action >= used.length || used[action])
                    throw new org.json.JSONException("Invalid dashboard shortcut");
                used[action] = true;
                dashboardShortcuts.add(action);
            }
            int[] migrated = normalizeDashboardSlots(new int[]{dashboardShortcuts.get(0), dashboardShortcuts.get(1), dashboardShortcuts.get(2)});
            dashboardShortcuts.clear();
            for (int action : migrated) dashboardShortcuts.add(action);
            LinkedHashSet<String> allFavorites = new LinkedHashSet<>();
            for (int i = 0; i < savedFavorites.length(); i++) {
                String key = savedFavorites.getString(i);
                if (!allFavorites.add(key) || (findByKey(key) == null && !(schema < 11 && REMOVED_PRIVACY_KEYS.contains(key))))
                    throw new org.json.JSONException("Invalid pinned setting");
                if (findByKey(key) != null) favorites.add(key);
            }
        }
        LinkedHashMap<Integer, BackupData.Space> spaces = new LinkedHashMap<>();
        ArrayList<Integer> spaceOrder = new ArrayList<>();
        // Older backups cannot prove which account owns their folder IDs.
        String spaceOwnerFingerprint = null;
        if (schema >= 4) {
            org.json.JSONObject savedSpaces = root.optJSONObject("spaces");
            org.json.JSONArray savedOrder = root.optJSONArray("space_order");
            if (savedSpaces == null || savedOrder == null || savedSpaces.length() > 100
                    || savedOrder.length() != savedSpaces.length())
                throw new org.json.JSONException("Invalid Yumi spaces");
            if (schema >= 8) {
                spaceOwnerFingerprint = root.optString("space_owner", "");
                if (!spaceOwnerFingerprint.isEmpty() && !spaceOwnerFingerprint.matches("[a-fA-F0-9]{24}"))
                    throw new org.json.JSONException("Invalid Yumi space account scope");
                if (savedSpaces.length() != 0 && spaceOwnerFingerprint.isEmpty())
                    throw new org.json.JSONException("Missing Yumi space account scope");
            }
            java.util.Iterator<String> spaceKeys = savedSpaces.keys();
            Set<String> icons = new HashSet<>(java.util.Arrays.asList(
                    org.telegram.messenger.yumigram.style.YumiSpaceIcons.choices()));
            while (spaceKeys.hasNext()) {
                String rawId = spaceKeys.next();
                int id;
                try { id = Integer.parseInt(rawId); }
                catch (NumberFormatException error) { throw new org.json.JSONException("Invalid Yumi space id"); }
                if (id <= 0 || !Integer.toString(id).equals(rawId)) throw new org.json.JSONException("Invalid Yumi space id");
                org.json.JSONObject space = savedSpaces.optJSONObject(rawId);
                if (space == null) throw new org.json.JSONException("Invalid Yumi space");
                if (!(space.opt("name") instanceof String) || !(space.opt("icon") instanceof String))
                    throw new org.json.JSONException("Invalid Yumi space values");
                String name = space.optString("name", ""), icon = space.optString("icon", "");
                if (!name.equals(org.telegram.messenger.yumigram.style.YumiSpaceLabels.sanitize(name))
                        || !icons.contains(icon) || !(space.opt("visible") instanceof Boolean))
                    throw new org.json.JSONException("Invalid Yumi space values");
                spaces.put(id, new BackupData.Space(name, icon, space.getBoolean("visible")));
            }
            LinkedHashSet<Integer> ordered = new LinkedHashSet<>();
            for (int i = 0; i < savedOrder.length(); i++) {
                Object value = savedOrder.get(i);
                if (!(value instanceof Number)) throw new org.json.JSONException("Invalid Yumi space order");
                Number number = (Number) value;
                int id = number.intValue();
                if (number.doubleValue() != id || !spaces.containsKey(id) || !ordered.add(id))
                    throw new org.json.JSONException("Invalid Yumi space order");
                spaceOrder.add(id);
            }
            if (ordered.size() != spaces.size()) throw new org.json.JSONException("Incomplete Yumi space order");
        }
        ArrayList<String> dockModules = new ArrayList<>();
        boolean hasDock = schema >= 6;
        if (hasDock) {
            org.json.JSONArray savedDock = root.optJSONArray("action_dock");
            if (savedDock == null || savedDock.length() == 0 || savedDock.length() > DEFAULT_DOCK_MODULES.size() + (schema < 11 ? 1 : 0))
                throw new org.json.JSONException("Invalid Yumigram action dock");
            LinkedHashSet<String> uniqueModules = new LinkedHashSet<>();
            for (int i = 0; i < savedDock.length(); i++) {
                Object value = savedDock.get(i);
                if (!(value instanceof String) || (!DEFAULT_DOCK_MODULES.contains(value) && !(schema < 11 && "PRIVACY".equals(value))) || !uniqueModules.add((String) value))
                    throw new org.json.JSONException("Invalid Yumigram action dock module");
                if (DEFAULT_DOCK_MODULES.contains(value)) dockModules.add((String) value);
            }
        }
        if (hasDock && dockModules.isEmpty()) dockModules.addAll(DEFAULT_DOCK_MODULES);
        // Legacy retention and ghost-profile payloads are deliberately ignored.
        boolean hasBadgeMotion = schema >= 9;
        int badgeMotion = 2;
        if (hasBadgeMotion) {
            Object rawMotion = root.opt("badge_motion");
            if (!(rawMotion instanceof Number)) throw new org.json.JSONException("Invalid badge animation setting");
            Number number = (Number) rawMotion;
            badgeMotion = number.intValue();
            if (number.doubleValue() != badgeMotion || badgeMotion < 0 || badgeMotion > 2)
                throw new org.json.JSONException("Invalid badge animation setting");
        }
        boolean hasEqualizerCurve = schema >= 10;
        LinkedHashMap<Integer, Integer> equalizerCurve = new LinkedHashMap<>();
        if (hasEqualizerCurve) {
            org.json.JSONObject savedCurve = root.optJSONObject("equalizer_curve");
            if (savedCurve == null || savedCurve.length() > 64)
                throw new org.json.JSONException("Invalid equalizer curve");
            java.util.Iterator<String> frequencies = savedCurve.keys();
            while (frequencies.hasNext()) {
                String rawFrequency = frequencies.next();
                int frequency;
                try { frequency = Integer.parseInt(rawFrequency); }
                catch (NumberFormatException error) { throw new org.json.JSONException("Invalid equalizer frequency"); }
                Object rawGain = savedCurve.get(rawFrequency);
                if (!EqualizerCurvePlan.validFrequency(frequency) || !(rawGain instanceof Number))
                    throw new org.json.JSONException("Invalid equalizer band");
                Number number = (Number) rawGain;
                int gain = number.intValue();
                if (number.doubleValue() != gain || !EqualizerCurvePlan.validGain(gain))
                    throw new org.json.JSONException("Invalid equalizer gain");
                if (equalizerCurve.put(frequency, gain) != null)
                    throw new org.json.JSONException("Duplicate equalizer frequency");
            }
        }
        return new BackupData(values, profiles, dashboardShortcuts, favorites, schema >= 3,
                spaces, spaceOwnerFingerprint, spaceOrder, schema >= 4, dockModules, hasDock, hasBadgeMotion, badgeMotion,
                hasEqualizerCurve, equalizerCurve);
    }

    /** Version 1 compatibility for callers that only need the toggle map. */
    public static Map<String, Boolean> parseBackup(String json) throws org.json.JSONException {
        return parseBackupData(json).toggles;
    }

    public static void applyBackup(Map<String, Boolean> values) {
        if (values == null) return;
        for (Map.Entry<String, Boolean> value : values.entrySet()) setBoolean(value.getKey(), value.getValue());
    }

    public static void applyBackup(BackupData backup) {
        if (backup == null) return;
        applyBackup(backup.toggles);
        if (backup.hasBadgeMotion && ApplicationLoader.applicationContext != null) {
            android.content.SharedPreferences config = ApplicationLoader.applicationContext
                    .getSharedPreferences("yumigram_config", Context.MODE_PRIVATE);
            int before = Math.max(0, Math.min(2, config.getInt("badgeMotion", 2)));
            android.content.SharedPreferences.Editor editor = config.edit();
            if (backup.badgeMotion == 2) editor.remove("badgeMotion");
            else editor.putInt("badgeMotion", backup.badgeMotion);
            editor.apply();
            if (before != backup.badgeMotion) recordNamedChange(R.string.YumigramBadgeTitle,
                    badgeMotionLabel(before), badgeMotionLabel(backup.badgeMotion));
        }
        if (backup.hasEqualizerCurve && !backup.equalizerCurve.equals(
                org.telegram.messenger.yumigram.player.YumiPlayerController.savedCurve())) {
            Map<Integer, Integer> before = org.telegram.messenger.yumigram.player.YumiPlayerController.savedCurve();
            org.telegram.messenger.yumigram.player.YumiPlayerController.restoreSavedCurve(backup.equalizerCurve);
            String defaultLabel = YumiLocale.getString(R.string.YumiEqDefault);
            String customLabel = YumiLocale.getString(R.string.YumiEqCustom);
            recordNamedChange(R.string.YumiMusicShort, before.isEmpty() ? defaultLabel : customLabel,
                    backup.equalizerCurve.isEmpty() ? defaultLabel : customLabel);
        }
        InterfaceStyle activeStyle = UiStyleManager.getCurrent();
        String activeBefore = YumiConfig.getUiVariantProfile(activeStyle).toJson();
        for (Map.Entry<InterfaceStyle, UiVariantProfile> profile : backup.interfaceProfiles.entrySet())
            YumiConfig.setUiVariantProfile(profile.getValue());
        if (!activeBefore.equals(YumiConfig.getUiVariantProfile(activeStyle).toJson()))
            UiStyleManager.applyProfileChanges();
        if (backup.hasDashboard) {
            android.content.SharedPreferences home = currentDashboardPreferences();
            if (home != null) {
                android.content.SharedPreferences.Editor editor = home.edit()
                        .putStringSet("favoriteSettings", new HashSet<>(backup.favoriteSettings));
                for (int i = 0; i < backup.dashboardShortcuts.size(); i++)
                    editor.putInt("shortcut" + i, backup.dashboardShortcuts.get(i));
                editor.apply();
            }
        }
        if (backup.hasDock) {
            android.content.SharedPreferences dock = currentDockPreferences();
            if (dock != null) {
                android.content.SharedPreferences.Editor editor = dock.edit();
                if (backup.dockModules.equals(DEFAULT_DOCK_MODULES)) editor.remove("order");
                else editor.putString("order", android.text.TextUtils.join(",", backup.dockModules));
                editor.apply();
            }
        }
        if (backup.hasSpaces && spaceOwnerMatchesCurrent(backup) && !spacesMatch(backup)) {
            int account = org.telegram.messenger.UserConfig.selectedAccount;
            ArrayList<org.telegram.messenger.MessagesController.DialogFilter> filters =
                    org.telegram.messenger.MessagesController.getInstance(account).getDialogFilters();
            Set<Integer> available = new HashSet<>();
            for (org.telegram.messenger.MessagesController.DialogFilter filter : filters)
                if (filter.id > 0 && !filter.isDefault()) available.add(filter.id);
            for (Map.Entry<Integer, BackupData.Space> entry : backup.spaces.entrySet()) {
                if (!available.contains(entry.getKey())) continue;
                BackupData.Space space = entry.getValue();
                org.telegram.messenger.yumigram.style.YumiSpaceLabels.set(account, entry.getKey(), space.name);
                org.telegram.messenger.yumigram.style.YumiSpaceLabels.setVisible(account, entry.getKey(), space.visible);
                org.telegram.messenger.yumigram.style.YumiSpaceIcons.set(account, entry.getKey(), space.icon);
            }
            org.telegram.messenger.yumigram.style.YumiSpaceOrder.setCustomOrder(account, backup.spaceOrder, filters);
            UiStyleManager.applyProfileChanges();
        }
    }

    public static boolean spacesMatch(BackupData backup) {
        if (backup == null || !backup.hasSpaces) return true;
        if (!spaceOwnerMatchesCurrent(backup)) return true;
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT) return false;
        ArrayList<org.telegram.messenger.MessagesController.DialogFilter> filters =
                org.telegram.messenger.MessagesController.getInstance(account).getDialogFilters();
        Set<Integer> available = new HashSet<>();
        for (org.telegram.messenger.MessagesController.DialogFilter filter : filters)
            if (filter.id > 0 && !filter.isDefault()) available.add(filter.id);
        for (Map.Entry<Integer, BackupData.Space> entry : backup.spaces.entrySet()) {
            if (!available.contains(entry.getKey())) continue;
            BackupData.Space saved = entry.getValue();
            boolean hasName = org.telegram.messenger.yumigram.style.YumiSpaceLabels.hasOverride(account, entry.getKey());
            String name = hasName ? org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(account, entry.getKey(), "") : "";
            if (!saved.name.equals(name)
                    || !saved.icon.equals(org.telegram.messenger.yumigram.style.YumiSpaceIcons.get(account, entry.getKey()))
                    || saved.visible != org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(account, entry.getKey())) return false;
        }
        ArrayList<Integer> expectedOrder = new ArrayList<>();
        for (Integer id : backup.spaceOrder) if (available.contains(id)) expectedOrder.add(id);
        for (Integer id : org.telegram.messenger.yumigram.style.YumiSpaceOrder.orderedCustomIds(account, filters))
            if (!expectedOrder.contains(id)) expectedOrder.add(id);
        return expectedOrder.equals(org.telegram.messenger.yumigram.style.YumiSpaceOrder.orderedCustomIds(account, filters));
    }

    /** Folder IDs can collide across Telegram accounts; only restore these mappings to their owner. */
    public static boolean spaceOwnerMatchesCurrent(BackupData backup) {
        if (backup == null || !backup.hasSpaces) return true;
        if (backup.spaceOwnerFingerprint == null) return false;
        if (backup.spaceOwnerFingerprint.isEmpty()) return true;
        return backup.spaceOwnerFingerprint.equalsIgnoreCase(currentSpaceOwnerFingerprint());
    }

    private static String currentSpaceOwnerFingerprint() {
        int account = org.telegram.messenger.UserConfig.selectedAccount;
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT) return "";
        long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        if (owner == 0) return "";
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(("yumigram-space-owner:" + owner).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(24);
            for (int i = 0; i < 12; i++) result.append(String.format(Locale.ROOT, "%02x", digest[i] & 0xff));
            return result.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) {
            return "";
        }
    }

    public static boolean dockMatches(BackupData backup) {
        if (backup == null || !backup.hasDock) return true;
        android.content.SharedPreferences dock = currentDockPreferences();
        if (dock == null) return false;
        String saved = dock.getString("order", "");
        List<String> current = activeDockModules(saved);
        return backup.dockModules.equals(current);
    }

    public static boolean equalizerCurveMatches(BackupData backup) {
        if (backup == null || !backup.hasEqualizerCurve) return true;
        return backup.equalizerCurve.equals(
                org.telegram.messenger.yumigram.player.YumiPlayerController.savedCurve());
    }

    public static boolean matches(String query, String terms) {
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (normalizedQuery.isEmpty()) return true;
        if (!normalizedQuery.contains(" ") && isSearchStopWord(normalizedQuery)) return isGenericSettingsWord(normalizedQuery);
        String normalizedTerms = terms == null ? "" : terms.toLowerCase(Locale.ROOT);
        String normalizedTransliteration = transliterate(normalizedQuery);
        String russianKeyboardQuery = swapKeyboardLayout(normalizedQuery, RUSSIAN_KEYBOARD);
        String ukrainianKeyboardQuery = swapKeyboardLayout(normalizedQuery, UKRAINIAN_KEYBOARD);
        String englishFromRussianQuery = swapCyrillicToEnglishLayout(normalizedQuery, RUSSIAN_KEYBOARD);
        String englishFromUkrainianQuery = swapCyrillicToEnglishLayout(normalizedQuery, UKRAINIAN_KEYBOARD);
        if (matchesKeyboardQuery(normalizedQuery, russianKeyboardQuery, normalizedTerms, normalizedTerms)
                || matchesKeyboardQuery(normalizedQuery, ukrainianKeyboardQuery, normalizedTerms, normalizedTerms)
                || matchesKeyboardQuery(normalizedQuery, englishFromRussianQuery, normalizedTerms, normalizedTerms)
                || matchesKeyboardQuery(normalizedQuery, englishFromUkrainianQuery, normalizedTerms, normalizedTerms)) return true;
        if (normalizedQuery.length() <= 2) {
            for (String word : normalizedTerms.split("[^\\p{L}\\p{N}]+")) {
                if (word.equals(normalizedQuery)) return true;
                if (!russianKeyboardQuery.equals(normalizedQuery) && word.equals(russianKeyboardQuery)
                        || !ukrainianKeyboardQuery.equals(normalizedQuery) && word.equals(ukrainianKeyboardQuery)
                        || !englishFromRussianQuery.equals(normalizedQuery) && word.equals(englishFromRussianQuery)
                        || !englishFromUkrainianQuery.equals(normalizedQuery) && word.equals(englishFromUkrainianQuery)) return true;
                // Keep one-character searches exact to avoid matching nearly
                // every setting, but accept a two-character transliterated
                // prefix (for example, "mu" for "музыка" / "music").
                if (normalizedQuery.length() == 2 && !normalizedTransliteration.isEmpty()
                        && transliterate(word).startsWith(normalizedTransliteration)) return true;
            }
            return false;
        }
        if (normalizedTerms.contains(normalizedQuery)
                || nonEmptyTransliteration(normalizedQuery, normalizedTransliteration)
                && transliterate(normalizedTerms).contains(normalizedTransliteration)) return true;
        String[] words = normalizedTerms.split("[^\\p{L}\\p{N}]+");
        String[] queryWords = normalizedQuery.split("[^\\p{L}\\p{N}]+");
        boolean foundMeaningfulWord = false;
        for (String queryWord : queryWords) {
            if (queryWord.length() <= 2 || isSearchStopWord(queryWord)) continue;
            foundMeaningfulWord = true;
            String transliteratedQuery = transliterate(queryWord);
            boolean found = false;
            for (String word : words) {
                String transliteratedWord = transliterate(word);
                if (word.contains(queryWord) || Math.min(word.length(), queryWord.length()) >= 4
                        && (word.startsWith(queryWord) || queryWord.startsWith(word))
                        || !transliteratedQuery.isEmpty() && transliteratedWord.contains(transliteratedQuery)
                        || Math.min(transliteratedWord.length(), transliteratedQuery.length()) >= 4
                        && (transliteratedWord.startsWith(transliteratedQuery) || transliteratedQuery.startsWith(transliteratedWord))
                        || queryWord.length() >= 4 && word.length() >= 4 && editDistanceAtMostOne(queryWord, word)
                        || transliteratedQuery.length() >= 4 && transliteratedWord.length() >= 4
                        && editDistanceAtMostOne(transliteratedQuery, transliteratedWord)) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return foundMeaningfulWord;
    }

    private static boolean isSearchStopWord(String word) {
        return word.equals("the") || word.equals("and") || word.equals("with")
                || word.equals("settings") || word.equals("setting") || word.equals("configure")
                || word.equals("для") || word.equals("как") || word.equals("что") || word.equals("это")
                || word.equals("или") || word.equals("при") || word.equals("про") || word.equals("не")
                || word.equals("настройки") || word.equals("настройка") || word.equals("настройках")
                || word.equals("настройками") || word.equals("параметры") || word.equals("параметр")
                || word.equals("поиск") || word.equals("поищи") || word.equals("найди") || word.equals("покажите")
                || word.equals("та") || word.equals("або") || word.equals("щоб")
                || word.equals("налаштування") || word.equals("налаштувань") || word.equals("параметри")
                || word.equals("пошук") || word.equals("пошукай") || word.equals("знайди") || word.equals("покажи")
                || word.equals("включить") || word.equals("включи") || word.equals("выключить")
                || word.equals("отключить") || word.equals("найти")
                || word.equals("открыть") || word.equals("сделать") || word.equals("показать")
                || word.equals("показывать") || word.equals("показывай") || word.equals("ввімкнути")
                || word.equals("увімкнути") || word.equals("вимкнути") || word.equals("знайти")
                || word.equals("показати") || word.equals("показувати") || word.equals("відкрити")
                || word.equals("enable") || word.equals("disable") || word.equals("show")
                || word.equals("find") || word.equals("open") || word.equals("please")
                || word.equals("me") || word.equals("my");
    }

    private static boolean isGenericSettingsWord(String word) {
        return word.equals("settings") || word.equals("setting") || word.equals("configure")
                || word.equals("настройки") || word.equals("настройка") || word.equals("настройках")
                || word.equals("настройками") || word.equals("параметры") || word.equals("параметр")
                || word.equals("налаштування") || word.equals("налаштувань") || word.equals("параметри");
    }

    private static boolean editDistanceAtMostOne(String first, String second) {
        if (Math.abs(first.length() - second.length()) > 1) return false;
        int i = 0, j = 0, edits = 0;
        while (i < first.length() && j < second.length()) {
            if (first.charAt(i) == second.charAt(j)) {
                i++;
                j++;
            } else if (first.length() == second.length() && i + 1 < first.length()
                    && first.charAt(i) == second.charAt(j + 1)
                    && first.charAt(i + 1) == second.charAt(j)) {
                if (edits != 0) return false;
                edits++;
                i += 2;
                j += 2;
            } else if (++edits > 1) {
                return false;
            } else if (first.length() > second.length()) {
                i++;
            } else if (second.length() > first.length()) {
                j++;
            } else {
                i++;
                j++;
            }
        }
        return edits + ((i < first.length() || j < second.length()) ? 1 : 0) <= 1;
    }

    private static String transliterate(String value) {
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case 'а': result.append("a"); break; case 'б': result.append("b"); break;
                case 'в': result.append("v"); break; case 'г': case 'ґ': result.append("g"); break;
                case 'д': result.append("d"); break; case 'е': case 'є': case 'э': result.append("e"); break;
                case 'ё': result.append("yo"); break; case 'ж': result.append("zh"); break;
                case 'з': result.append("z"); break; case 'и': case 'і': result.append("i"); break;
                case 'ї': result.append("yi"); break; case 'й': result.append("y"); break;
                case 'к': result.append("k"); break; case 'л': result.append("l"); break;
                case 'м': result.append("m"); break; case 'н': result.append("n"); break;
                case 'о': result.append("o"); break; case 'п': result.append("p"); break;
                case 'р': result.append("r"); break; case 'с': result.append("s"); break;
                case 'т': result.append("t"); break; case 'у': result.append("u"); break;
                case 'ф': result.append("f"); break; case 'х': result.append("kh"); break;
                case 'ц': result.append("ts"); break; case 'ч': result.append("ch"); break;
                case 'ш': result.append("sh"); break; case 'щ': result.append("shch"); break;
                case 'ы': result.append("y"); break; case 'ю': result.append("yu"); break;
                case 'я': result.append("ya"); break; case 'ь': case 'ъ': case '’': break;
                default: result.append(c);
            }
        }
        return result.toString();
    }

    private static boolean nonEmptyTransliteration(String original, String transliterated) {
        if (transliterated.trim().isEmpty()) return false;
        // A meaningful query token must not disappear and turn a multi-word
        // search into an unrelated substring match. Keep normal soft signs
        // inside words (e.g. профіль) and literal matches unchanged.
        for (String word : original.split("[^\\p{L}\\p{N}]+")) {
            if (!word.isEmpty() && transliterate(word).isEmpty()) return false;
        }
        return true;
    }

    private static boolean matchesKeyboardQuery(String original, String converted, String terms, String title) {
        if (converted.equals(original)) return false;
        // A layout conversion can turn Latin m or ] into only soft/hard
        // signs. The transliterator removes them; contains("") would match
        // every unrelated settings row before the short-query exact checks.
        String transliterated = transliterate(converted);
        return !transliterated.trim().isEmpty() && (title.equals(converted) || title.startsWith(converted)
                || terms.contains(converted) || nonEmptyTransliteration(converted, transliterated)
                && transliterate(terms).contains(transliterated));
    }

    /** Converts an accidentally typed English query to a Cyrillic keyboard layout. */
    private static String swapKeyboardLayout(String value, String target) {
        StringBuilder result = new StringBuilder(value.length());
        boolean changed = false;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            int index = ENGLISH_KEYBOARD.indexOf(character);
            if (index >= 0 && index < target.length()) {
                result.append(target.charAt(index));
                changed = true;
            } else {
                result.append(character);
            }
        }
        return changed ? result.toString() : value;
    }

    /** Converts Cyrillic text typed with an English layout selected back to Latin keys. */
    private static String swapCyrillicToEnglishLayout(String value, String source) {
        StringBuilder result = new StringBuilder(value.length());
        boolean changed = false;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            int index = source.indexOf(character);
            if (index >= 0 && index < ENGLISH_KEYBOARD.length()) {
                result.append(ENGLISH_KEYBOARD.charAt(index));
                changed = true;
            } else {
                result.append(character);
            }
        }
        return changed ? result.toString() : value;
    }
}
