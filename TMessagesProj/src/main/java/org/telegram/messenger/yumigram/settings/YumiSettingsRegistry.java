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
        public final boolean hasRetention;
        public final int deletedRetentionDays;
        public final boolean hasGhostProfile;
        public final int ghostMask, ghostDays, ghostStart, ghostEnd;
        public final boolean hasBadgeMotion;
        public final int badgeMotion;
        public final boolean hasEqualizerCurve;
        public final Map<Integer, Integer> equalizerCurve;

        private BackupData(Map<String, Boolean> toggles, Map<InterfaceStyle, UiVariantProfile> profiles,
                           List<Integer> shortcuts, Set<String> favorites, boolean hasDashboard,
                           Map<Integer, Space> spaces, String spaceOwnerFingerprint,
                           List<Integer> spaceOrder, boolean hasSpaces,
                           List<String> dockModules, boolean hasDock,
                           boolean hasRetention, int deletedRetentionDays,
                           boolean hasGhostProfile, int ghostMask, int ghostDays, int ghostStart, int ghostEnd,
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
            this.hasRetention = hasRetention;
            this.deletedRetentionDays = deletedRetentionDays;
            this.hasGhostProfile = hasGhostProfile;
            this.ghostMask = ghostMask;
            this.ghostDays = ghostDays;
            this.ghostStart = ghostStart;
            this.ghostEnd = ghostEnd;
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
        add(entries, R.string.YumiGhostMode, "ghost_mode", "privacy", "ghost mode stealth invisible incognito невидимка невидимкой невидимку невидимке невидимости режим невидимости инкогнито режим призрака режим привида режиму привида тихий режим невидимий",
                () -> currentGhost().active(), value -> currentGhost().enable(value, 0), false);
        add(entries, R.string.YumiHideRead, "hide_read", "privacy", "read receipts галочка галочки галочкой галочки прочтение прочитать прочитано скрыть галочки скрытие прочтения отметка отметки о прочтении синие галочки не показывать прочитано не отправлять уведомление о прочтении повідомлення прочитання читання позначати прочитаним позначка приховати прочитане позначки про прочитання сині галочки",
                () -> currentGhost().has(org.telegram.messenger.yumigram.YumiGhostController.READ), value -> currentGhost().set(org.telegram.messenger.yumigram.YumiGhostController.READ, value), true);
        add(entries, R.string.YumiHideTyping, "hide_typing", "privacy", "typing typing status печатает печатает ли набор набирает текст пишет сообщение друкує набір тексту пише повідомлення",
                () -> currentGhost().has(org.telegram.messenger.yumigram.YumiGhostController.TYPING), value -> currentGhost().set(org.telegram.messenger.yumigram.YumiGhostController.TYPING, value), true);
        add(entries, R.string.YumiHideStoriesSeen, "hide_story_views", "privacy", "stories история просмотр историй історії перегляд історій",
                () -> currentGhost().has(org.telegram.messenger.yumigram.YumiGhostController.STORY), value -> currentGhost().set(org.telegram.messenger.yumigram.YumiGhostController.STORY, value), true);
        add(entries, R.string.YumiHideVoiceListen, "hide_voice_listen", "privacy", "voice audio video голосовые прослушивание голосові прослуховування",
                () -> currentGhost().has(org.telegram.messenger.yumigram.YumiGhostController.VOICE), value -> currentGhost().set(org.telegram.messenger.yumigram.YumiGhostController.VOICE, value), true);
        add(entries, R.string.YumiStayOffline, "stay_offline", "privacy", "offline online status activity активность статус активности в сети не в сети скрыть онлайн офлайн онлайн видимость невидимый активність статус активності приховати онлайн у мережі не в мережі",
                () -> currentGhost().has(org.telegram.messenger.yumigram.YumiGhostController.ONLINE), value -> currentGhost().set(org.telegram.messenger.yumigram.YumiGhostController.ONLINE, value), false);
        add(entries, R.string.YumiAntiDelete, "anti_delete", "privacy", "anti delete deleted messages антиудаление удаленные сообщения видалені повідомлення", YumiConfig::isAntiDeleteEnabled, YumiConfig::setAntiDeleteEnabled, false);
        add(entries, R.string.YumiSaveDeletedMedia, "save_deleted_media", "privacy", "deleted media архив удаленные фото видео видалені медіа", YumiConfig::isSaveDeletedMediaEnabled, YumiConfig::setSaveDeletedMediaEnabled, false);
        add(entries, R.string.YumiSaveSecretMedia, "save_secret_media", "privacy", "view once secret media одноразовые медиа фото видео галерея одноразові медіа фото відео галерея исчезающие сообщения зникаючі повідомлення самоуничтожающиеся самознищувані", YumiConfig::isSaveSecretMediaEnabled, YumiConfig::setSaveSecretMediaEnabled, true);
        add(entries, R.string.YumiArchivePhotos, "gallery_photos", "privacy", "view once media photo photos images picture одноразовые медиа фото фотографии галерея зображення збереження", () -> galleryType(false), value -> setGalleryType(false, value), true);
        add(entries, R.string.YumiArchiveVideo, "gallery_videos", "privacy", "view once media video videos movie одноразовые медиа видео ролик галерея відео збереження", () -> galleryType(true), value -> setGalleryType(true, value), true);
        add(entries, R.string.YumiSendSecretMediaRead, "send_secret_media_read", "privacy", "view once read receipt opened notify просмотр одноразовых медиа уведомление прочитано повідомляти про перегляд одноразових медіа", YumiConfig::shouldSendSecretMediaRead, YumiConfig::setSendSecretMediaRead, true);
        add(entries, R.string.YumiAllowSecretScreenshots, "allow_secret_screenshots", "privacy", "screenshot скриншоты скриншот знімок екрана знімки екрана", YumiConfig::isAllowScreenshotsInSecretMedia, YumiConfig::setAllowScreenshotsInSecretMedia, true);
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

    private static org.telegram.messenger.yumigram.YumiGhostController currentGhost() {
        return org.telegram.messenger.yumigram.YumiGhostController.selected();
    }

    private static boolean galleryType(boolean video) {
        return new org.telegram.messenger.yumigram.YumiGallery(org.telegram.messenger.UserConfig.selectedAccount).type(video);
    }

    private static void setGalleryType(boolean video, boolean enabled) {
        var gallery = new org.telegram.messenger.yumigram.YumiGallery(org.telegram.messenger.UserConfig.selectedAccount);
        if (gallery.type(video) != enabled) gallery.toggle(video);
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
            java.util.Arrays.asList("AI", "SAVED", "SEARCH", "MUSIC", "COMPOSE", "PRIVACY", "UPDATES", "SETTINGS"));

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

    /** Search-result category shared by Yumigram settings search and Telegram's global settings search. */
    public static int searchPathTitle(Entry entry) {
        if (entry == null) return R.string.YumiPrivacyGroup;
        switch (entry.key) {
            case "ghost_mode": case "hide_read": case "hide_typing": case "hide_story_views":
            case "hide_voice_listen": case "stay_offline":
                return R.string.YumiMenuGhost;
            case "anti_delete": case "save_deleted_media":
                return R.string.YumiDeletedArchive;
            case "save_secret_media": case "gallery_photos": case "gallery_videos":
            case "send_secret_media_read": case "allow_secret_screenshots":
                return R.string.YumiSectionSecretMedia;
            default:
                return switch (entry.section) {
                    case "interface" -> R.string.YumiMenuInterface;
                    case "player" -> R.string.YumiMusicShort;
                    case "ai" -> R.string.YumiMenuAI;
                    case "updates" -> R.string.YumiMenuUpdate;
                    default -> R.string.YumiPrivacyGroup;
                };
        }
    }

    public static int searchPathIcon(Entry entry) {
        if (entry == null) return R.drawable.yumi_category_ghost;
        int title = searchPathTitle(entry);
        if (title == R.string.YumiSectionSecretMedia) return R.drawable.msg_gallery;
        if (title == R.string.YumiDeletedArchive) return R.drawable.msg_delete;
        if (title == R.string.YumiMenuInterface) return R.drawable.yumi_category_interface;
        if (title == R.string.YumiMusicShort) return R.drawable.yumi_category_player;
        if (title == R.string.YumiMenuAI) return R.drawable.yumi_category_ai;
        if (title == R.string.YumiMenuUpdate) return R.drawable.yumi_category_update;
        return R.drawable.yumi_category_ghost;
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
        ArrayList<Entry> found = new ArrayList<>();
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (Entry entry : ENTRIES) {
            if (entry.key.equals(normalized) || matches(query, entry.keywords)
                    || matches(query, YumiLocale.getString(entry.title))) found.add(entry);
        }
        if (found.size() > 1 && !normalized.isEmpty()) {
            found.sort((left, right) -> Integer.compare(searchScore(normalized, right), searchScore(normalized, left)));
        }
        return found;
    }

    private static int searchScore(String query, Entry entry) {
        if (entry.key.equals(query)) return 100;
        String title = YumiLocale.getString(entry.title).trim().toLowerCase(Locale.ROOT);
        if (title.equals(query)) return 95;
        if (entry.key.startsWith(query)) return 90;
        if (title.startsWith(query)) return 85;
        if (title.contains(query)) return 80;
        String searchableTerms = (entry.keywords + " " + title).toLowerCase(Locale.ROOT);
        String russianKeyboardQuery = swapKeyboardLayout(query, RUSSIAN_KEYBOARD);
        String ukrainianKeyboardQuery = swapKeyboardLayout(query, UKRAINIAN_KEYBOARD);
        String englishFromRussianQuery = swapCyrillicToEnglishLayout(query, RUSSIAN_KEYBOARD);
        String englishFromUkrainianQuery = swapCyrillicToEnglishLayout(query, UKRAINIAN_KEYBOARD);
        if (matchesKeyboardQuery(query, russianKeyboardQuery, searchableTerms, title)
                || matchesKeyboardQuery(query, ukrainianKeyboardQuery, searchableTerms, title)
                || matchesKeyboardQuery(query, englishFromRussianQuery, searchableTerms, title)
                || matchesKeyboardQuery(query, englishFromUkrainianQuery, searchableTerms, title)) return 78;
        String transliteratedQuery = transliterate(query);
        String transliteratedTitle = transliterate(title);
        if (!transliteratedQuery.isEmpty() && transliteratedTitle.startsWith(transliteratedQuery)) return 75;
        if (!transliteratedQuery.isEmpty() && transliteratedTitle.contains(transliteratedQuery)) return 70;
        String[] queryWords = query.split("[^\\p{L}\\p{N}]+");
        String[] words = (entry.keywords + " " + title).toLowerCase(Locale.ROOT)
                .split("[^\\p{L}\\p{N}]+");
        int total = 0;
        int count = 0;
        for (String queryWord : queryWords) {
            if (queryWord.length() <= 2 || isSearchStopWord(queryWord)) continue;
            String transliteratedWord = transliterate(queryWord);
            int best = 0;
            for (String word : words) {
                if (word.isEmpty()) continue;
                if (word.equals(queryWord)) best = Math.max(best, 90);
                else if (word.startsWith(queryWord) || queryWord.startsWith(word)) best = Math.max(best, 80);
                else if (word.contains(queryWord)) best = Math.max(best, 70);
                String transliteratedTerm = transliterate(word);
                if (!transliteratedWord.isEmpty() && transliteratedTerm.equals(transliteratedWord)) best = Math.max(best, 68);
                else if (!transliteratedWord.isEmpty() && transliteratedTerm.contains(transliteratedWord)) best = Math.max(best, 62);
                if (queryWord.length() >= 4 && word.length() >= 4
                        && editDistanceAtMostOne(queryWord, word)) best = Math.max(best, 55);
                if (transliteratedWord.length() >= 4 && transliteratedTerm.length() >= 4
                        && editDistanceAtMostOne(transliteratedWord, transliteratedTerm)) best = Math.max(best, 52);
            }
            if (best > 0) {
                total += best;
                count++;
            }
        }
        return count == 0 ? 0 : total / count;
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
            case YumiConfig.KEY_GHOST_MODE -> "ghost_mode";
            case YumiConfig.KEY_HIDE_READ -> "hide_read";
            case YumiConfig.KEY_HIDE_TYPING -> "hide_typing";
            case YumiConfig.KEY_HIDE_STORIES_SEEN -> "hide_story_views";
            case YumiConfig.KEY_HIDE_VOICE_LISTEN -> "hide_voice_listen";
            case YumiConfig.KEY_STAY_OFFLINE -> "stay_offline";
            case YumiConfig.KEY_ANTI_DELETE -> "anti_delete";
            case YumiConfig.KEY_SAVE_DELETED_MEDIA -> "save_deleted_media";
            case YumiConfig.KEY_SAVE_SECRET_MEDIA -> "save_secret_media";
            case YumiConfig.KEY_SEND_SECRET_MEDIA_READ -> "send_secret_media_read";
            case YumiConfig.KEY_ALLOW_SECRET_SCREENSHOTS -> "allow_secret_screenshots";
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
        boolean gallerySetting = entry.key.equals("gallery_photos") || entry.key.equals("gallery_videos");
        // Gallery changes are recorded by YumiGallery.toggle(), and Ghost
        // profile fields by YumiGhostController. Recording them again here
        // would create duplicate history rows. Other settings rely on the
        // shared preferences listener while the settings hub is open.
        if (!gallerySetting && tracked == null && !isGhostKey(entry.key))
            recordChange(entry.key, before, after);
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

    private static boolean isGhostKey(String key) {
        return key.equals("ghost_mode") || key.equals("hide_read") || key.equals("hide_typing")
                || key.equals("hide_story_views") || key.equals("hide_voice_listen") || key.equals("stay_offline");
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
        org.telegram.messenger.yumigram.YumiGhostController.selected().resetConfiguration();
        new org.telegram.messenger.yumigram.YumiGallery(org.telegram.messenger.UserConfig.selectedAccount)
                .resetAutoSaveChats();
        if (!changedInterfaceProfiles().isEmpty()) resetInterfaceProfiles();
        resetCurrentSpaces();
        resetDeletedRetentionDays();
        org.telegram.messenger.yumigram.player.YumiPlayerController.resetSavedCurve();
        resetBadgeMotion();
    }

    public static boolean hasDeletedRetentionOverride() {
        if (ApplicationLoader.applicationContext == null) return false;
        return ApplicationLoader.applicationContext.getSharedPreferences("yumigram_config", Context.MODE_PRIVATE)
                .contains(YumiConfig.KEY_DELETED_RETENTION_DAYS);
    }

    public static void resetDeletedRetentionDays() {
        int before = YumiConfig.getDeletedRetentionDays();
        YumiConfig.resetDeletedRetentionDays();
        int after = YumiConfig.getDeletedRetentionDays();
        recordRetentionChange(before, after);
    }

    public static synchronized void setDeletedRetentionDays(int days) {
        int before = YumiConfig.getDeletedRetentionDays();
        YumiConfig.setDeletedRetentionDays(days);
        int after = YumiConfig.getDeletedRetentionDays();
        recordRetentionChange(before, after);
    }

    private static void recordRetentionChange(int before, int after) {
        if (before != after) recordNamedChange(R.string.YumiDeletedRetention,
                YumiLocale.formatString("YumiRetentionDaysValue", R.string.YumiRetentionDaysValue, before),
                YumiLocale.formatString("YumiRetentionDaysValue", R.string.YumiRetentionDaysValue, after));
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
        boolean[] used = new boolean[6];
        for (int i = 0; i < 3; i++) {
            int action = home == null ? i : home.getInt("shortcut" + i, i);
            if (action < 0 || action >= used.length || used[action]) {
                action = -1;
                for (int candidate = 0; candidate < used.length; candidate++) {
                    if (!used[candidate]) { action = candidate; break; }
                }
            }
            if (action < 0) throw new org.json.JSONException("No unique dashboard shortcut available");
            used[action] = true;
            shortcuts.put(action);
        }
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
        root.put("schema", 10);
        root.put("dashboard", dashboard);
        root.put("spaces", spaces);
        root.put("space_owner", currentSpaceOwnerFingerprint());
        root.put("space_order", spaceOrder);
        root.put("deleted_retention_days", YumiConfig.getDeletedRetentionDays());
        org.telegram.messenger.yumigram.YumiGhostController ghost =
                org.telegram.messenger.yumigram.YumiGhostController.selected();
        org.json.JSONObject ghostProfile = new org.json.JSONObject();
        ghostProfile.put("mask", ghost.mask());
        ghostProfile.put("days", ghost.days());
        ghostProfile.put("start", ghost.start());
        ghostProfile.put("end", ghost.end());
        // Exception dialog IDs are account-local and deliberately not portable.
        root.put("ghost_profile", ghostProfile);
        android.content.SharedPreferences dock = currentDockPreferences();
        String[] savedModules = dock == null ? new String[0] : dock.getString("order", "").split(",");
        org.json.JSONArray dockModules = new org.json.JSONArray();
        if (savedModules.length == 1 && savedModules[0].isEmpty()) {
            for (String module : DEFAULT_DOCK_MODULES) dockModules.put(module);
        } else {
            LinkedHashSet<String> uniqueModules = new LinkedHashSet<>();
            for (String module : savedModules)
                if (DEFAULT_DOCK_MODULES.contains(module)) uniqueModules.add(module);
            for (String module : uniqueModules) dockModules.put(module);
            if (dockModules.length() == 0) for (String module : DEFAULT_DOCK_MODULES) dockModules.put(module);
        }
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
        if (!"yumigram-settings".equals(root.optString("format")) || schema < 1 || schema > 10)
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
                    || savedFavorites.length() > ENTRIES.size())
                throw new org.json.JSONException("Invalid dashboard settings");
            boolean[] used = new boolean[6];
            for (int i = 0; i < shortcuts.length(); i++) {
                Object value = shortcuts.get(i);
                if (!(value instanceof Number)) throw new org.json.JSONException("Invalid dashboard shortcut");
                Number number = (Number) value;
                int action = number.intValue();
                if (number.doubleValue() != action) throw new org.json.JSONException("Invalid dashboard shortcut");
                if (action < 0 || action >= used.length || used[action])
                    throw new org.json.JSONException("Invalid dashboard shortcut");
                used[action] = true;
                dashboardShortcuts.add(action);
            }
            for (int i = 0; i < savedFavorites.length(); i++) {
                String key = savedFavorites.getString(i);
                if (findByKey(key) == null || !favorites.add(key))
                    throw new org.json.JSONException("Invalid pinned setting");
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
        boolean hasRetention = schema >= 5;
        int retentionDays = 30;
        if (hasRetention) {
            Object rawRetention = root.opt("deleted_retention_days");
            if (!(rawRetention instanceof Number)) throw new org.json.JSONException("Invalid deleted archive retention");
            Number number = (Number) rawRetention;
            retentionDays = number.intValue();
            if (number.doubleValue() != retentionDays || retentionDays < 1 || retentionDays > 365)
                throw new org.json.JSONException("Invalid deleted archive retention");
        }
        ArrayList<String> dockModules = new ArrayList<>();
        boolean hasDock = schema >= 6;
        if (hasDock) {
            org.json.JSONArray savedDock = root.optJSONArray("action_dock");
            if (savedDock == null || savedDock.length() == 0 || savedDock.length() > DEFAULT_DOCK_MODULES.size())
                throw new org.json.JSONException("Invalid Yumigram action dock");
            LinkedHashSet<String> uniqueModules = new LinkedHashSet<>();
            for (int i = 0; i < savedDock.length(); i++) {
                Object value = savedDock.get(i);
                if (!(value instanceof String) || !DEFAULT_DOCK_MODULES.contains(value) || !uniqueModules.add((String) value))
                    throw new org.json.JSONException("Invalid Yumigram action dock module");
                dockModules.add((String) value);
            }
        }
        boolean hasGhostProfile = schema >= 7;
        int ghostMask = 0, ghostDays = 0, ghostStart = 1320, ghostEnd = 480;
        if (hasGhostProfile) {
            org.json.JSONObject ghost = root.optJSONObject("ghost_profile");
            if (ghost == null) throw new org.json.JSONException("Invalid Ghost Mode profile");
            ghostMask = requireInteger(ghost, "mask");
            ghostDays = requireInteger(ghost, "days");
            ghostStart = requireInteger(ghost, "start");
            ghostEnd = requireInteger(ghost, "end");
            if (ghostMask < 0 || (ghostMask & ~org.telegram.messenger.yumigram.YumiGhostController.FULL) != 0
                    || ghostDays < 0 || (ghostDays & ~127) != 0
                    || ghostStart < 0 || ghostStart > 1439 || ghostEnd < 0 || ghostEnd > 1439)
                throw new org.json.JSONException("Invalid Ghost Mode profile");
        }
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
                spaces, spaceOwnerFingerprint, spaceOrder, schema >= 4, dockModules, hasDock, hasRetention, retentionDays,
                hasGhostProfile, ghostMask, ghostDays, ghostStart, ghostEnd, hasBadgeMotion, badgeMotion,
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
        Boolean restoredGhostActive = null;
        if (backup.hasGhostProfile && backup.toggles.containsKey("ghost_mode")) {
            LinkedHashMap<String, Boolean> nonMasterToggles = new LinkedHashMap<>(backup.toggles);
            restoredGhostActive = nonMasterToggles.remove("ghost_mode");
            applyBackup(nonMasterToggles);
        } else {
            applyBackup(backup.toggles);
        }
        if (backup.hasRetention) setDeletedRetentionDays(backup.deletedRetentionDays);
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
        if (backup.hasGhostProfile) {
            org.telegram.messenger.yumigram.YumiGhostController ghost =
                    org.telegram.messenger.yumigram.YumiGhostController.selected();
            ghost.profile(backup.ghostMask);
            ghost.schedule(backup.ghostDays, backup.ghostStart, backup.ghostEnd);
            // Set the master last so its deadline is calculated from the imported
            // schedule, not from the profile that was active before the restore.
            if (restoredGhostActive != null) ghost.enable(restoredGhostActive, 0);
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
        List<String> current = saved.isEmpty() ? DEFAULT_DOCK_MODULES
                : java.util.Arrays.asList(saved.split(",", -1));
        return backup.dockModules.equals(current);
    }

    public static boolean equalizerCurveMatches(BackupData backup) {
        if (backup == null || !backup.hasEqualizerCurve) return true;
        return backup.equalizerCurve.equals(
                org.telegram.messenger.yumigram.player.YumiPlayerController.savedCurve());
    }

    public static boolean ghostProfileMatches(BackupData backup) {
        if (backup == null || !backup.hasGhostProfile) return true;
        org.telegram.messenger.yumigram.YumiGhostController ghost =
                org.telegram.messenger.yumigram.YumiGhostController.selected();
        return ghost.mask() == backup.ghostMask && ghost.days() == backup.ghostDays
                && (backup.ghostDays == 0 || ghost.start() == backup.ghostStart && ghost.end() == backup.ghostEnd);
    }

    public static boolean matches(String query, String terms) {
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (normalizedQuery.isEmpty()) return true;
        if (!normalizedQuery.contains(" ") && isSearchStopWord(normalizedQuery)) return isGenericSettingsWord(normalizedQuery);
        String normalizedTerms = terms == null ? "" : terms.toLowerCase(Locale.ROOT);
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
                if (normalizedQuery.length() == 2
                        && transliterate(word).startsWith(transliterate(normalizedQuery))) return true;
            }
            return false;
        }
        if (normalizedTerms.contains(normalizedQuery)
                || transliterate(normalizedTerms).contains(transliterate(normalizedQuery))) return true;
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
                        || transliteratedWord.contains(transliteratedQuery)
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

    private static boolean matchesKeyboardQuery(String original, String converted, String terms, String title) {
        return !converted.equals(original) && (title.equals(converted) || title.startsWith(converted)
                || terms.contains(converted)
                || transliterate(terms).contains(transliterate(converted)));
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
