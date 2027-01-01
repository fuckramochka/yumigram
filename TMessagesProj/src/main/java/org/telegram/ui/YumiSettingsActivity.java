package org.telegram.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;

import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.hooks.MenuItemRecord;
import com.exteragram.messenger.plugins.ui.PluginsActivity;
import com.exteragram.messenger.plugins.ui.PluginSettingsActivity;
import com.exteragram.messenger.plugins.utils.MenuContextBuilder;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.QrShare.QrShareActivity;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.Components.yumior.YumiorPageDecoration;
import org.telegram.ui.Components.yumior.YumiorHeaderContinuity;
import org.telegram.ui.Components.yumior.YumiorDashboardLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;

import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

public class YumiSettingsActivity extends UniversalFragment implements org.telegram.messenger.NotificationCenter.NotificationCenterDelegate, MainTabsActivity.TabFragmentDelegate {

    private static final int ID_MENU_AI = 2;
    private static final int ID_MENU_INTERFACE = 3;
    private static final int ID_MENU_UPDATE = 4;
    private static final int ID_PLUGINS = 5;
    private static final int ID_EXTERAGRAM_ATTRIBUTION = 6;
    private static final int ID_BADGES = 8;
    private static final int ID_MENU_PLAYER = 7;
    private static final int ID_PLUGIN_MENU_START = 1000;
    private static final int ID_PLUGIN_SETTING_START = 20000;

    private java.util.List<MenuItemRecord> pluginMenuItems = java.util.Collections.emptyList();
    private java.util.List<PluginSettingSearchResult> pluginSettingResults = java.util.Collections.emptyList();
    private YumiDashboard dashboard;
    private final YumiDepthOrbitSession depthOrbitSession = new YumiDepthOrbitSession();
    private final YumiSettingsPresentation presentation = new YumiSettingsPresentation();
    private static final int ID_DIAGNOSTICS = 11;
    private static final int ID_HISTORY = 12, ID_RESET = 13, ID_BACKUPS = 14;
    private static final int ID_MENU_FAVORITES = 15;
    private static final int ID_CHAT_BEHAVIOR = 16, ID_TIKTOK = 17, ID_THEME = 18;
    private static final int ID_NATIVE_PRIVACY = 19, ID_NATIVE_NOTIFICATIONS = 20, ID_DEVELOPER_BUILDS = 21;
    private static final int REQUEST_EXPORT_BACKUP = 5510, REQUEST_IMPORT_BACKUP = 5511;
    private String settingsQuery = "";
    private ActionBarMenuItem settingsSearchItem;
    private String settingsSearchHint;
    // A document picker is fragment-owned, rather than view-owned: a native
    // settings view can be recreated while its external picker is visible.
    private BackupRequest backupRequest;

    private static final class BackupRequest {
        static final int PICKER = 0, WORKING = 1, READY = 2, DELIVERED = 3;
        final int requestCode, account;
        final long owner;
        String exportContent;
        int phase = PICKER;
        boolean saved;
        YumiSettingsRegistry.BackupData imported;
        android.app.Dialog previewDialog;

        BackupRequest(int requestCode, int account, long owner) {
            this.requestCode = requestCode;
            this.account = account;
            this.owner = owner;
        }

        void clearContent() {
            exportContent = null;
            imported = null;
        }
    }
    private long settingsOwner;
    private int mediaNotificationAccount = -1;
    private SettingsDialogOwner settingsDialogOwner;
    private boolean hasMainTabs;

    private static final class SettingsDialogOwner {
        final android.app.Dialog dialog;
        final View host;
        final android.app.Activity activity;
        final int account;
        final long owner;

        SettingsDialogOwner(android.app.Dialog dialog, View host, android.app.Activity activity,
                            int account, long owner) {
            this.dialog = dialog;
            this.host = host;
            this.activity = activity;
            this.account = account;
            this.owner = owner;
        }
    }

    public YumiSettingsActivity() {
        this(null);
    }

    public YumiSettingsActivity(Bundle args) {
        hasMainTabs = args != null && args.getBoolean("hasMainTabs", false);
    }

    private static final class PluginSettingSearchResult {
        final Plugin plugin;
        final String title;
        final String target;
        PluginSettingSearchResult(Plugin plugin, String title, String target) {
            this.plugin = plugin;
            this.title = title;
            this.target = target;
        }
    }

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiSettings);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    protected boolean useFadeDrawableForActionBar() {
        return false;
    }

    @Override
    public View createView(Context context) {
        // A recreated page must not inherit a confirmation issued to its old
        // view or account. The external document picker owns a separate ticket.
        retireSettingsDialog();
        setHasOwnBackground(true);
        // Native view rebuilds retain this fragment but replace its toolbar.
        // A new closed search field must never start with invisible filtering.
        settingsQuery = "";
        settingsSearchItem = null;
        settingsSearchHint = null;
        settingsOwner = org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId();
        presentation.bindOwner(currentAccount, settingsOwner);
        depthOrbitSession.bindOwner(currentAccount, settingsOwner,
                org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent());
        YumiSettingsRegistry.beginTracking(this);
        if (dashboard != null) {
            dashboard.setDepthOrbitActive(false);
            dashboard.stopReleaseStatusPolling();
        }
        dashboard = new YumiDashboard(context, this);
        dashboard.refresh();
        fragmentView = super.createView(context);
        // Keep the native opaque app bar concise and the brand in the
        // dashboard. The full localized fragment title remains the pane name
        // for accessibility/navigation, including when the hero is offscreen.
        simpleActionBar.setTitle(YumiLocale.getString(R.string.Settings));
        androidx.core.view.ViewCompat.setAccessibilityPaneTitle(fragmentView, getTitle());
        if (listView != null) {
            if (listView.adapter != null) {
                listView.adapter.setSettingsRowSurfacesEnabled(true);
                listView.adapter.setYumiTideControlsEnabled(true);
                listView.adapter.setYumiTideNavigationIds(ID_MENU_INTERFACE, ID_MENU_PLAYER,
                        ID_MENU_FAVORITES, ID_MENU_AI, ID_PLUGINS,
                        ID_MENU_UPDATE, ID_DIAGNOSTICS, ID_CHAT_BEHAVIOR, ID_TIKTOK,
                        ID_THEME, ID_NATIVE_PRIVACY, ID_NATIVE_NOTIFICATIONS, ID_DEVELOPER_BUILDS);
                listView.adapter.setYumiTideResetHeadersEnabled(true);
                listView.adapter.setYumiTideGroupedRowsEnabled(true);
            }
            YumiorPageDecoration.flatten(listView);
        }
        if (hasMainTabs) {
            simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
            simpleActionBar.setActionBarMenuOnItemClick(new org.telegram.ui.ActionBar.ActionBar.ActionBarMenuOnItemClick() {
                @Override
                public void onItemClick(int id) {
                    if (id == -1) {
                        Bundle args = new Bundle();
                        args.putLong("user_id", org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId());
                        args.putBoolean(QrShareActivity.ARG_IMMEDIATE, true);
                        presentFragment(new QrShareActivity(args));
                    }
                }
            });
            // BaseFragment owns the top/status insets and sets the list's
            // original overscan after createView. Apply our dock reserve only
            // after that pass, and after each subsequent inset callback.
            contentView.addView(simpleActionBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT,
                    LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP));
        }
        SimpleActionBarMenu menu = simpleActionBar.createMenu();
        final View searchHost = fragmentView;
        ActionBarMenuItem search = menu.addItem(0, R.drawable.outline_header_search, resourceProvider)
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchCollapse() {
                        if (searchHost == fragmentView && !isFinished && isSettingsAccountCurrent()) {
                            setSettingsSearchOpen(false);
                        }
                    }

                    @Override
                    public void onSearchExpand() {
                        if (searchHost == fragmentView && !isFinished && isSettingsAccountCurrent()) {
                            setSettingsSearchOpen(true);
                        }
                    }

                    @Override
                    public void onTextChanged(android.widget.EditText editText) {
                        if (searchHost == fragmentView && simpleActionBar != null && simpleActionBar.isSearchFieldVisible()
                                && settingsSearchItem != null && settingsSearchItem.getSearchField() == editText)
                            applySettingsQuery(editText.getText().toString());
                    }
                });
        settingsSearchItem = search;
        settingsSearchHint = YumiLocale.getString(R.string.Search);
        search.setSearchFieldHint(settingsSearchHint);
        org.telegram.messenger.NotificationCenter.getGlobalInstance().addObserver(this,
                org.telegram.messenger.NotificationCenter.pluginSettingsRegistered);
        org.telegram.messenger.NotificationCenter.getGlobalInstance().addObserver(this,
                org.telegram.messenger.NotificationCenter.pluginSettingsUnregistered);
        bindMediaNotifications();
        loadMissingPluginSettings();
        return fragmentView;
    }

    /** The dashboard and rows already rebind on resume; do the same for
     * localized chrome without touching the current search query/focus. */
    private void refreshHubChrome() {
        if (simpleActionBar == null || fragmentView == null) return;
        String title = YumiLocale.getString(R.string.Settings);
        if (!android.text.TextUtils.equals(simpleActionBar.getTitle(), title)) {
            simpleActionBar.setTitle(title);
        }
        CharSequence paneTitle = getTitle();
        if (!android.text.TextUtils.equals(androidx.core.view.ViewCompat.getAccessibilityPaneTitle(fragmentView), paneTitle)) {
            androidx.core.view.ViewCompat.setAccessibilityPaneTitle(fragmentView, paneTitle);
        }
        String hint = YumiLocale.getString(R.string.Search);
        if (settingsSearchItem != null && !android.text.TextUtils.equals(settingsSearchHint, hint)) {
            settingsSearchHint = hint;
            settingsSearchItem.setSearchFieldHint(hint);
        }
    }

    @Override
    protected void onViewCreated(View view) {
        super.onViewCreated(view);
        YumiorHeaderContinuity.install(simpleActionBar, listView, getResourceProvider());
        applyDockBottomInset(mSystemInsets.bottom);
        YumiorHeaderContinuity.applyHubTopViewport(simpleActionBar, listView, mSystemInsets.top);
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        applyDockBottomInset(bottom);
        // The native glass inset pass above reinstates the negative top
        // overscan. Keep the hub's opaque-toolbar viewport physical instead.
        YumiorHeaderContinuity.applyHubTopViewport(simpleActionBar, listView, top);
    }

    private void applyDockBottomInset(int systemBottom) {
        if (!hasMainTabs || listView == null) return;
        int dock = org.telegram.messenger.AndroidUtilities.isTablet() ? 0
                : org.telegram.messenger.AndroidUtilities.dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS);
        // BaseFragmentSimpleGlass.setListViewParams uses this same overscan
        // and system inset, but zero extra bottom padding. Recompute from the
        // current window inset each time; never accumulate the dock height.
        int bottom = YumiorDashboardLayout.bottomPadding(systemBottom,
                BaseFragmentSimpleGlass.getOverscan(Math.max(0, systemBottom)), dock);
        if (listView.getPaddingBottom() != bottom) {
            listView.setPadding(listView.getPaddingLeft(), listView.getPaddingTop(),
                    listView.getPaddingRight(), bottom);
        }
    }

    Theme.ResourcesProvider tideProvider() {
        return YumiorPageDecoration.providerFor(listView, getResourceProvider());
    }

    @Override
    public void onFragmentDestroy() {
        retireSettingsDialog();
        retireBackupRequest();
        if (dashboard != null) {
            dashboard.setDepthOrbitActive(false);
            dashboard.stopReleaseStatusPolling();
        }
        org.telegram.messenger.NotificationCenter.getGlobalInstance().removeObserver(this,
                org.telegram.messenger.NotificationCenter.pluginSettingsRegistered);
        org.telegram.messenger.NotificationCenter.getGlobalInstance().removeObserver(this,
                org.telegram.messenger.NotificationCenter.pluginSettingsUnregistered);
        retireMediaNotifications();
        YumiSettingsRegistry.endTracking(this);
        super.onFragmentDestroy();
    }

    private void bindMediaNotifications() {
        if (mediaNotificationAccount == currentAccount) return;
        retireMediaNotifications();
        mediaNotificationAccount = currentAccount;
        var center = org.telegram.messenger.NotificationCenter.getInstance(mediaNotificationAccount);
        center.addObserver(this, org.telegram.messenger.NotificationCenter.messagePlayingDidStart);
        center.addObserver(this, org.telegram.messenger.NotificationCenter.messagePlayingPlayStateChanged);
        center.addObserver(this, org.telegram.messenger.NotificationCenter.messagePlayingDidReset);
    }

    private void retireMediaNotifications() {
        if (mediaNotificationAccount < 0) return;
        var center = org.telegram.messenger.NotificationCenter.getInstance(mediaNotificationAccount);
        mediaNotificationAccount = -1;
        center.removeObserver(this, org.telegram.messenger.NotificationCenter.messagePlayingDidStart);
        center.removeObserver(this, org.telegram.messenger.NotificationCenter.messagePlayingPlayStateChanged);
        center.removeObserver(this, org.telegram.messenger.NotificationCenter.messagePlayingDidReset);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == org.telegram.messenger.NotificationCenter.pluginSettingsRegistered
                || id == org.telegram.messenger.NotificationCenter.pluginSettingsUnregistered) {
            updateSettingsList();
        } else if (account == currentAccount && dashboard != null && isDashboardPollingCurrent(dashboard)
                && (id == org.telegram.messenger.NotificationCenter.messagePlayingDidStart
                    || id == org.telegram.messenger.NotificationCenter.messagePlayingPlayStateChanged
                    || id == org.telegram.messenger.NotificationCenter.messagePlayingDidReset)) {
            dashboard.onPlaybackChanged();
        }
    }

    private void loadMissingPluginSettings() {
        try {
            PluginsController controller = PluginsController.getInstance();
            for (Plugin plugin : controller.getPlugins().values()) {
                if (plugin == null || !plugin.isEnabled()) continue;
                try {
                    if (controller.getPluginSettingsList(plugin.getId()) == null)
                        controller.loadPluginSettings(plugin.getId());
                } catch (RuntimeException | LinkageError error) {
                    recordPluginIndexFailure("Yumigram settings could not load optional plugin settings");
                }
            }
        } catch (RuntimeException | LinkageError error) {
            recordPluginIndexFailure("Yumigram settings could not enumerate optional plugins");
        }
    }

    private static void recordPluginIndexFailure(String message) {
        org.telegram.messenger.yumigram.YumiDiagnostics.record(
                org.telegram.messenger.yumigram.YumiDiagnostics.Event.PLUGIN_ERROR);
        org.telegram.messenger.FileLog.e(message);
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public void onParentScrollToTop() {
        if (listView != null) listView.scrollToPosition(0);
    }

    @Override
    public void onParentTabAppear() {
        if (!hasMainTabs) return;
        applyDockBottomInset(mSystemInsets.bottom);
        YumiorHeaderContinuity.applyHubTopViewport(simpleActionBar, listView, mSystemInsets.top);
        refreshHubChrome();
        if (dashboard != null && presentation.showDashboard()) dashboard.refresh();
        updateSettingsList();
        deliverBackupResult();
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        int firstResult = items.size();
        boolean searching = !settingsQuery.trim().isEmpty();
        if (searching) {
            var results = YumiSettingsRegistry.search(settingsQuery);
            for (String section : new String[]{"interface","player","ai","updates"}) {
                int label = switch (section) {
                    case "interface" -> R.string.YumiMenuInterface;
                    case "player" -> R.string.YumiMusicShort;
                    case "ai" -> R.string.YumiMenuAI;
                    default -> R.string.YumiMenuUpdate;
                };
                boolean header = false;
                for (YumiSettingsRegistry.Entry entry : results) {
                    if (!entry.section.equals(section)) continue;
                    // The group name already gives the path. Reset controls
                    // belong to the complete section, not a filtered subset.
                    if (!header) items.add(UItem.asGraySection(getString(label)));
                    header = true;
                    boolean checked = Boolean.TRUE.equals(YumiSettingsRegistry.getBoolean(entry.key));
                    String state = getString(checked ? R.string.YumiOn : R.string.YumiOff);
                    if (dashboard != null && dashboard.isFavorite(entry.key)) state += " · " + getString(R.string.YumiPinnedShort);
                    UItem row = UItem.asButton(100 + YumiSettingsRegistry.entries().indexOf(entry),
                            getString(entry.title), state);
                    row.object = entry;
                    items.add(row);
                }
            }
        } else if (presentation.showDashboard()) {
            items.add(UItem.asCustom(dashboard));
        }
        if (!presentation.showRows() && !searching) {
            // The orbit is the actual home. Ordinary settings remain available
            // by the explicit list switch and by search, never duplicated below it.
            pluginMenuItems = java.util.Collections.emptyList();
            pluginSettingResults = java.util.Collections.emptyList();
            return;
        }
        int routeSectionStart = items.size();
        if (!searching) {
            if (presentation.isSearchOpen()) items.add(UItem.asGraySection(getString(R.string.YumiPersonalGroup)));
            else addResettableHeader(items, getString(R.string.YumiPersonalGroup), "personalization");
        }
        if (matches("interface style glass pixel yumi design theme density text size avatar profile message shape дизайн интерфейс стиль щільність розмір профіль аватар", R.string.YumiMenuInterface))
            items.add(UItem.asButton(ID_MENU_INTERFACE, R.drawable.yumior_tide_interface, getString(R.string.YumiMenuInterface), YumiDashboard.style()));
        if (matches("player music spotify audio sleep timer equalizer presets preset dynamic color enhanced плеер музыка таймер сна таймер сну эквалайзер пресеты пресет динамический цвет расширенный", R.string.YumiMusicShort))
            items.add(UItem.asButton(ID_MENU_PLAYER, R.drawable.yumior_tide_music, getString(R.string.YumiMusicShort)));
        if (matches("favorites favorite saved music избранное избранные обране улюблене улюблені", R.string.YumiMusicFavorites))
            items.add(UItem.asButton(ID_MENU_FAVORITES, R.drawable.yumior_tide_favorite, getString(R.string.YumiMusicFavorites)));
        if (matches("theme accent colors palette тема акцент кольори цвет цвета", R.string.YumiTideAccentTheme))
            items.add(UItem.asButton(ID_THEME, R.drawable.msg_palette, getString(R.string.YumiTideAccentTheme)));
        if (matches("badge badges frame layers pixel animation бейджі бейджики значки анімація анимация", R.string.YumigramBadgeTitle))
            items.add(UItem.asButton(ID_BADGES, R.drawable.yumior_tide_badge, getString(R.string.YumigramBadgeTitle)));
        if (searching) insertSearchSectionHeader(items, routeSectionStart, R.string.YumiPersonalGroup);
        routeSectionStart = items.size();
        if (!searching) {
            if (presentation.isSearchOpen()) items.add(UItem.asGraySection(getString(R.string.YumiToolsGroup)));
            else addResettableHeader(items, getString(R.string.YumiToolsGroup), "ai");
        }
        if (matches("ai agent assistant copilot gemini model models primary fallback local api key token settings artificial intelligence искусственный интеллект ии агент перевод ответ суммаризация модель основная резервная локальная ключ api токен", R.string.YumiMenuAI))
            items.add(UItem.asButton(ID_MENU_AI, R.drawable.yumior_tide_ai, getString(R.string.YumiMenuAI)));

        if (matches("plugin plugins extension плагин плагины расширения", R.string.YumiSectionPlugins))
            items.add(UItem.asButton(ID_PLUGINS, R.drawable.yumior_tide_plugins, getString(R.string.YumiSectionPlugins)));
        if (matches("chat behavior hide stories sponsored calls chat list підтвердження дзвінків приховати історії чати скрыть истории звонки", R.string.YumiOrbitChatBehavior))
            items.add(UItem.asButton(ID_CHAT_BEHAVIOR, R.drawable.msg_contact, getString(R.string.YumiOrbitChatBehavior)));
        if (matches("tiktok media captions carousel audio тікток тикток", R.string.YumiSectionTikTok))
            items.add(UItem.asButton(ID_TIKTOK, R.drawable.yumior_tide_music, getString(R.string.YumiSectionTikTok)));
        if (matches("privacy security last seen online read time приватність конфіденційність безпека конфиденциальность безопасность", R.string.PrivacySettings))
            items.add(UItem.asButton(ID_NATIVE_PRIVACY, R.drawable.msg_secret, getString(R.string.PrivacySettings)));
        if (matches("notifications sounds push сповіщення звуки уведомления", R.string.NotificationsAndSounds))
            items.add(UItem.asButton(ID_NATIVE_NOTIFICATIONS, R.drawable.msg_notifications, getString(R.string.NotificationsAndSounds)));
        if (searching) insertSearchSectionHeader(items, routeSectionStart, R.string.YumiToolsGroup);

        int pluginSectionStart = items.size();
        pluginMenuItems = java.util.Collections.emptyList();
        if (searching) try {
            pluginMenuItems = PluginsController.getInstance().getMenuItemsForLocation(
                    PluginsConstants.MenuItemTypes.MAIN_MENU,
                    MenuContextBuilder.from(this).build());
        } catch (RuntimeException | LinkageError error) {
            pluginMenuItems = java.util.Collections.emptyList();
            recordPluginIndexFailure("Yumigram settings plugin menu search failed");
        }
        for (int i = 0; i < pluginMenuItems.size(); i++) {
            try {
                MenuItemRecord record = pluginMenuItems.get(i);
                if (record.getText() != null && !record.getText().isEmpty()
                        && !settingsQuery.trim().isEmpty()
                        && YumiSettingsRegistry.matches(settingsQuery, record.getText().toString())) {
                    UItem row = UItem.asButton(ID_PLUGIN_MENU_START + i,
                            record.getIconResId() != 0 ? record.getIconResId() : R.drawable.msg_plugins, record.getText());
                    row.object = record;
                    items.add(row);
                }
            } catch (RuntimeException | LinkageError error) {
                recordPluginIndexFailure("Yumigram settings skipped invalid plugin menu metadata");
            }
        }
        pluginSettingResults = new java.util.ArrayList<>();
        if (searching) {
            try {
                PluginsController controller = PluginsController.getInstance();
                for (java.util.Map.Entry<String, java.util.List<com.exteragram.messenger.plugins.models.SettingItem>> pluginEntry
                        : controller.getSettings().entrySet()) {
                    Plugin plugin = controller.getPlugins().get(pluginEntry.getKey());
                    if (plugin == null || !plugin.isEnabled()) continue;
                    for (com.exteragram.messenger.plugins.models.SettingItem setting : pluginEntry.getValue()) {
                        try {
                            String settingTitle = getPluginSettingTitle(setting);
                            if (settingTitle == null || settingTitle.trim().isEmpty()) continue;
                            String terms = plugin.getName() + " " + settingTitle + " " + getPluginSettingDetails(setting);
                            if (!YumiSettingsRegistry.matches(settingsQuery, terms)) continue;
                            String target = getPluginSettingTarget(setting);
                            PluginSettingSearchResult result = new PluginSettingSearchResult(plugin, settingTitle, target);
                            pluginSettingResults.add(result);
                            int resultIndex = pluginSettingResults.size() - 1;
                            String currentValue = getPluginSettingCurrentValue(plugin, setting);
                            String subtitle = plugin.getName();
                            if (currentValue != null && !currentValue.isEmpty()) subtitle += " · " + currentValue;
                            UItem row = UItem.asButton(ID_PLUGIN_SETTING_START + resultIndex,
                                    R.drawable.msg_plugins, settingTitle, subtitle);
                            row.object = result;
                            items.add(row);
                        } catch (RuntimeException | LinkageError error) {
                            recordPluginIndexFailure("Yumigram settings skipped invalid plugin setting metadata");
                        }
                    }
                }
            } catch (RuntimeException | LinkageError error) {
                recordPluginIndexFailure("Yumigram settings plugin setting index failed");
            }
        }
        if (searching) insertSearchSectionHeader(items, pluginSectionStart, R.string.YumiSectionPlugins);

        routeSectionStart = items.size();
        if (!searching) {
            if (presentation.isSearchOpen()) items.add(UItem.asGraySection(getString(R.string.YumiSystemGroup)));
            else addResettableHeader(items, getString(R.string.YumiSystemGroup), "updates");
        }
        if (matches("patch yumpatch патч патчі патчи update release notes version versions history changelog download install stable apk developer builds token github actions automatic auto check automatically background scheduled проверка обновлений автоматическая проверка обновлений автоматически фоновая автоматична перевірка оновлень оновлення", R.string.YumiMenuUpdate))
            // Home already shows the installed version on the release card.
            // Keep the value in search, where that card is not present.
            items.add(UItem.asButton(ID_MENU_UPDATE, R.drawable.yumior_tide_update, getString(R.string.YumiMenuUpdate),
                    searching ? YumiUpdateManager.CURRENT_VERSION : null));
        if (matches("diagnostic diagnostics debug sdk testing test logs log crash crashes crash log crash report fatal exception logcat логи журнал журналы падения падение упало краш крашлог сбой авария помилка помилки збій падіння аварійний звіт", R.string.YumiDiagnosticsTitle))
            items.add(UItem.asButton(ID_DIAGNOSTICS, R.drawable.yumior_tide_diagnostics, getString(R.string.YumiDiagnosticsTitle)));
        if (matches("developer builds github actions розробник збірки разработчик сборки", R.string.YumiActionsTitle))
            items.add(UItem.asButton(ID_DEVELOPER_BUILDS, R.drawable.msg_download_settings, getString(R.string.YumiActionsTitle)));
        if (matches("about version app yumigram exteragram о приложении версия", R.string.YumiAboutApp))
            items.add(UItem.asButton(ID_EXTERAGRAM_ATTRIBUTION, R.drawable.yumior_tide_about, getString(R.string.YumiAboutApp)));
        if (!searching) {
            items.add(UItem.asButton(ID_BACKUPS, R.drawable.yumior_tide_backup, getString(R.string.YumiStorageBackup)));
            items.add(UItem.asButton(ID_HISTORY, R.drawable.yumior_tide_history, getString(R.string.YumiSettingsHistory)));
            if (!presentation.isSearchOpen())
                items.add(UItem.asButton(ID_RESET, R.drawable.yumior_tide_reset, getString(R.string.YumiResetAll)).red());
        } else {
            if (matches("backup export import settings резервная копия экспорт импорт настройки резервна копія експорт імпорт налаштування", R.string.YumiStorageBackup))
                items.add(UItem.asButton(ID_BACKUPS, R.drawable.yumior_tide_backup, getString(R.string.YumiStorageBackup)));
            if (matches("history recent changes settings history история изменений последние изменения історія змін останні зміни", R.string.YumiSettingsHistory))
                items.add(UItem.asButton(ID_HISTORY, R.drawable.yumior_tide_history, getString(R.string.YumiSettingsHistory)));
            if (isResetSearchIntent(settingsQuery) && matches("reset settings restore defaults clear configuration сброс сбросить настройки восстановить значения по умолчанию скинути налаштування відновити типові zurücksetzen wiederherstellen", R.string.YumiResetAll))
                items.add(UItem.asButton(ID_RESET, R.drawable.yumior_tide_reset, getString(R.string.YumiResetAll)).red());
        }
        if (searching) insertSearchSectionHeader(items, routeSectionStart, R.string.YumiSystemGroup);
        if (!settingsQuery.trim().isEmpty() && items.size() == firstResult) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSettingsNoResults)));
        }
    }

    /** Search destinations belong to their real settings categories, never
     * to the preceding matching setting or plugin. Avoid empty/reset headers. */
    private static void insertSearchSectionHeader(ArrayList<UItem> items, int start, int label) {
        if (items.size() > start) items.add(start, UItem.asGraySection(getString(label)));
    }

    private static boolean isResetSearchIntent(String query) {
        if (query == null) return false;
        for (String word : query.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}]+")) {
            if (word.startsWith("reset") || word.startsWith("restore") || word.startsWith("clear")
                    || word.startsWith("сброс") || word.startsWith("восстанов")
                    || word.startsWith("скин") || word.startsWith("віднов")
                    || word.startsWith("zurücksetz") || word.startsWith("zurucksetz")
                    || word.startsWith("wiederherstell")) return true;
        }
        return false;
    }

    private void setSettingsSearchOpen(boolean open) {
        if (!presentation.setSearchOpen(open)) return;
        settingsQuery = "";
        if (dashboard != null) {
            dashboard.setDepthOrbitActive(false);
            dashboard.stopReleaseStatusPolling();
            if (!open) dashboard.refresh();
        }
        updateSettingsList();
        scrollSettingsToTop();
    }

    boolean isOrbitPresentation() { return presentation.showOrbit(); }

    void toggleSettingsPresentation(YumiDashboard candidate) {
        if (!isDashboardPollingCurrent(candidate) || !candidate.isAttachedToWindow()
                || !candidate.isShown() || presentation.isSearchOpen()) return;
        if (!presentation.setListMode(!presentation.isListMode())) return;
        candidate.refresh();
        updateSettingsList();
        scrollSettingsToTop();
    }

    private void scrollSettingsToTop() {
        if (listView == null || listView.layoutManager == null) return;
        final var view = listView;
        if (view.isComputingLayout()) {
            view.post(() -> {
                if (view == listView && view.isAttachedToWindow() && !isFinished
                        && isSettingsAccountCurrent() && view.layoutManager != null)
                    view.layoutManager.scrollToPositionWithOffset(0, 0);
            });
        } else {
            view.layoutManager.scrollToPositionWithOffset(0, 0);
        }
    }

    private void applySettingsQuery(String query) {
        if (isFinished || !isSettingsAccountCurrent() || !presentation.isSearchOpen()
                || android.text.TextUtils.equals(settingsQuery, query)) return;
        settingsQuery = query;
        updateSettingsList();
        // Query edits begin a new result set, not the previous long list's
        // scroll position. Resume/poll callbacks do not reset that position.
        if (listView != null && listView.layoutManager != null) {
            if (listView.isComputingLayout()) {
                final var view = listView;
                view.post(() -> {
                    if (view == listView && view.isAttachedToWindow() && !isFinished
                            && isSettingsAccountCurrent() && android.text.TextUtils.equals(settingsQuery, query)
                            && view.layoutManager != null)
                        view.layoutManager.scrollToPositionWithOffset(0, 0);
                });
            } else {
                listView.layoutManager.scrollToPositionWithOffset(0, 0);
            }
        }
    }

    private boolean matches(String terms, int label) {
        String query = settingsQuery == null ? "" : settingsQuery.trim();
        return query.isEmpty() || YumiSettingsRegistry.matches(query, terms + " " + getString(label));
    }

    private void addResettableHeader(ArrayList<UItem> items, CharSequence title, String scope) {
        UItem header = UItem.asGraySection(title, getString(R.string.YumiResetSection), view -> {
            if (!presentation.isSearchOpen() && presentation.isListMode()
                    && view != null && view.isAttachedToWindow() && isSettingsAccountCurrent())
                confirmResetSection(scope);
        });
        header.object = scope;
        items.add(header);
    }

    private java.util.List<YumiSettingsRegistry.Entry> entriesForScope(String scope) {
        java.util.ArrayList<YumiSettingsRegistry.Entry> result = new java.util.ArrayList<>();
        for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.entries()) {
            boolean include = "personalization".equals(scope)
                    ? "interface".equals(entry.section) || "player".equals(entry.section)
                    : scope.equals(entry.section);
            if (include) result.add(entry);
        }
        return result;
    }

    private int styleTitle(org.telegram.messenger.yumigram.style.InterfaceStyle style) {
        return switch (style) {
            case MD3_PIXEL -> R.string.YumiStyleMd3Pixel;
            case LIQUID_GLASS_IOS -> R.string.YumiStyleLiquidGlass;
            case YUMI -> R.string.YumiStyleYumi;
            default -> R.string.YumiStyleStandard;
        };
    }

    private void appendProfileResetPreview(StringBuilder preview,
            java.util.List<org.telegram.messenger.yumigram.style.InterfaceStyle> profiles) {
        for (var style : profiles) {
            preview.append(YumiLocale.formatString("YumiResetProfileChange",
                    R.string.YumiResetProfileChange, getString(styleTitle(style)))).append('\n');
        }
    }

    private boolean appendDashboardResetPreview(StringBuilder preview) {
        if (dashboard == null || !dashboard.hasCustomPreferences()) return false;
        preview.append(getString(R.string.YumiResetDashboardChange)).append('\n');
        return true;
    }

    private boolean appendDockResetPreview(StringBuilder preview) {
        if (!YumiActionDock.hasCustomPreferences(getParentActivity(), currentAccount)) return false;
        preview.append(getString(R.string.YumiResetDockChange)).append('\n');
        return true;
    }

    private boolean appendSpaceResetPreview(StringBuilder preview) {
        if (!YumiSettingsRegistry.hasCurrentSpaceOverrides()) return false;
        preview.append(getString(R.string.YumiSpacesTitle)).append('\n');
        return true;
    }

    boolean isSettingsAccountCurrent() {
        return settingsOwner != 0 && currentAccount >= 0
                && currentAccount < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && org.telegram.messenger.UserConfig.selectedAccount == currentAccount
                && org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId() == settingsOwner;
    }

    private boolean settingsDialogHostCurrent(SettingsDialogOwner ticket) {
        return ticket != null && ticket.host != null && ticket.host == fragmentView
                && ticket.host.isAttachedToWindow() && ticket.activity != null
                && ticket.activity == getParentActivity() && !isFinished && !isFinishing() && !isPaused()
                && ticket.account == currentAccount && ticket.owner == settingsOwner
                && isSettingsAccountCurrent();
    }

    private android.app.Dialog showSettingsDialog(android.app.Dialog dialog) {
        final SettingsDialogOwner candidate = new SettingsDialogOwner(
                dialog, fragmentView, getParentActivity(), currentAccount, settingsOwner);
        if (dialog == null || !settingsDialogHostCurrent(candidate)) return null;
        if ((settingsDialogOwner != null && settingsDialogOwner.dialog.isShowing())
                || (getVisibleDialog() != null && getVisibleDialog().isShowing())) return null;
        settingsDialogOwner = null;
        android.app.Dialog shown = showDialog(dialog);
        if (shown != dialog) return null;
        if (settingsDialogOwner != null || !settingsDialogHostCurrent(candidate)) {
            if (shown.isShowing()) shown.dismiss();
            return null;
        }
        // Also works for BaseFragment's attached-sheet route, which returns
        // the real dialog without necessarily assigning visibleDialog.
        settingsDialogOwner = candidate;
        return shown;
    }

    private void retireSettingsDialog() {
        SettingsDialogOwner ticket = settingsDialogOwner;
        settingsDialogOwner = null;
        if (ticket != null && ticket.dialog.isShowing()) ticket.dialog.dismiss();
    }

    /**
     * Retire the exact view/account-owned settings dialog before its callback
     * can change the page, open another dialog or start a document picker.
     * Native listeners run before their automatic dismiss.
     */
    private boolean finishSettingsDialog(android.content.DialogInterface source) {
        final SettingsDialogOwner ticket = settingsDialogOwner;
        if (!(source instanceof org.telegram.ui.ActionBar.AlertDialog dialog)
                || ticket == null || ticket.dialog != dialog
                || dialog.isDismissed() || !dialog.isShowing()
                || !settingsDialogHostCurrent(ticket)) return false;
        if (getVisibleDialog() != null && getVisibleDialog() != dialog) return false;
        retireSettingsDialog();
        // Some native sheet dismiss handlers can be asynchronous; don't open
        // another modal or mutate from a page changed during the dismiss.
        return dialog.isDismissed() && !dialog.isShowing() && settingsDialogOwner == null
                && settingsDialogHostCurrent(ticket)
                && (getVisibleDialog() == null || getVisibleDialog() == dialog);
    }

    private void confirmResetSection(String scope) {
        java.util.List<YumiSettingsRegistry.Entry> entries = entriesForScope(scope);
        java.util.List<org.telegram.messenger.yumigram.style.InterfaceStyle> profiles = "personalization".equals(scope)
                ? YumiSettingsRegistry.changedInterfaceProfiles() : java.util.Collections.emptyList();
        boolean dashboardChanged = "personalization".equals(scope) && dashboard != null && dashboard.hasCustomPreferences();
        boolean dockChanged = "personalization".equals(scope)
                && YumiActionDock.hasCustomPreferences(getParentActivity(), currentAccount);
        boolean spacesChanged = "personalization".equals(scope) && YumiSettingsRegistry.hasCurrentSpaceOverrides();
        boolean badgeMotionChanged = "personalization".equals(scope)
                && YumiSettingsRegistry.getBadgeMotion() != 2;
        boolean equalizerCurveChanged = "personalization".equals(scope)
                && org.telegram.messenger.yumigram.player.YumiPlayerController.hasSavedCurve();
        java.util.ArrayList<YumiSettingsRegistry.Entry> changes = new java.util.ArrayList<>();
        StringBuilder preview = new StringBuilder();
        for (YumiSettingsRegistry.Entry entry : entries) {
            boolean before = Boolean.TRUE.equals(YumiSettingsRegistry.getBoolean(entry.key));
            boolean after = YumiSettingsRegistry.defaultValue(entry.key);
            if (before == after) continue;
            changes.add(entry);
            preview.append(getString(entry.title)).append(" · ")
                    .append(getString(before ? R.string.YumiOn : R.string.YumiOff)).append(" → ")
                    .append(getString(after ? R.string.YumiOn : R.string.YumiOff)).append('\n');
        }
        appendProfileResetPreview(preview, profiles);
        if (dashboardChanged) appendDashboardResetPreview(preview);
        if (dockChanged) appendDockResetPreview(preview);
        if (spacesChanged) appendSpaceResetPreview(preview);
        if (badgeMotionChanged) appendBadgeMotionResetPreview(preview);
        if (equalizerCurveChanged) preview.append(getString(R.string.YumiResetEqualizerChange)).append('\n');
        if (changes.isEmpty() && profiles.isEmpty() && !dashboardChanged && !dockChanged && !spacesChanged && !badgeMotionChanged && !equalizerCurveChanged) {
            showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                    .setTitle(getString(R.string.YumiResetSection)).setMessage(getString(R.string.YumiResetNoChanges))
                    .setPositiveButton(getString(R.string.OK), null).create());
            return;
        }
        showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                .setTitle(getString(R.string.YumiResetPreview)).setMessage(preview.toString())
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.Reset), (dialog, which) -> {
                    if (!finishSettingsDialog(dialog)) return;
                    if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                    for (YumiSettingsRegistry.Entry entry : changes)
                        YumiSettingsRegistry.setBoolean(entry.key, YumiSettingsRegistry.defaultValue(entry.key));
                    if (!profiles.isEmpty()) YumiSettingsRegistry.resetInterfaceProfiles();
                    if (dashboardChanged && dashboard != null) dashboard.resetPreferences();
                    if (dockChanged) YumiActionDock.resetPreferences(getParentActivity(), currentAccount);
                    if (spacesChanged) YumiSettingsRegistry.resetCurrentSpaces();
                    if (badgeMotionChanged) YumiSettingsRegistry.resetBadgeMotion();
                    if (equalizerCurveChanged)
                        org.telegram.messenger.yumigram.player.YumiPlayerController.resetSavedCurve();
                    if (dashboard != null) dashboard.refresh();
                    updateSettingsList();
                }).create());
    }

    boolean isDashboardPollingCurrent(YumiDashboard candidate) {
        return candidate != null && dashboard == candidate && presentation.showDashboard()
                && !isPaused() && !isFinished && isSettingsAccountCurrent();
    }

    boolean isDepthOrbitCurrent(YumiDashboard candidate) {
        return isDashboardPollingCurrent(candidate) && presentation.showOrbit() && settingsQuery.trim().isEmpty()
                && (simpleActionBar == null || !simpleActionBar.isSearchFieldVisible());
    }

    @Override public void onPause() {
        retireSettingsDialog();
        if (dashboard != null) {
            dashboard.setDepthOrbitActive(false);
            dashboard.stopReleaseStatusPolling();
        }
        super.onPause();
    }

    @Override public void onResume() {
        super.onResume();
        if (!isSettingsAccountCurrent()) {
            retireBackupRequest();
            if (dashboard != null) {
                dashboard.setDepthOrbitActive(false);
                dashboard.stopReleaseStatusPolling();
            }
            showSettingsAccountChanged();
            return;
        }
        refreshHubChrome();
        if (dashboard != null && presentation.showDashboard()) {
            dashboard.refresh();
            // refresh() already binds both status panels immediately.
            dashboard.updateReleaseStatusPolling(false);
        }
        updateSettingsList();
        deliverBackupResult();
    }

    @Override public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        deliverBackupResult();
    }

    @Override protected void onDialogDismiss(android.app.Dialog dialog) {
        super.onDialogDismiss(dialog);
        if (settingsDialogOwner != null && settingsDialogOwner.dialog == dialog) settingsDialogOwner = null;
        if (backupRequest != null && backupRequest.previewDialog == dialog) backupRequest.previewDialog = null;
        final View host = fragmentView;
        if (host != null && backupRequest != null && backupRequest.phase == BackupRequest.READY) {
            // BaseFragment clears visibleDialog after this callback.
            host.post(() -> {
                if (host == fragmentView) deliverBackupResult();
            });
        }
    }

    YumiDepthOrbitSession getDepthOrbitSession() {
        return depthOrbitSession;
    }

    void openOrbitChatBehavior() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(YumiInterfaceSettingsActivity.forChatBehavior());
    }

    void openOrbitTikTok() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(YumiInterfaceSettingsActivity.forTikTok());
    }

    void openOrbitInterfaceSettings() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new YumiInterfaceSettingsActivity());
    }

    void openOrbitReset() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        if (getParentActivity() == null) return;
        showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                .setTitle(getString(R.string.YumiResetAll))
                .setMessage(getString(R.string.YumiResetConfirm))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.YumiImportProfilePreviewAction), (d, which) -> {
                    if (!finishSettingsDialog(d)) return;
                    if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                    var before = YumiSettingsRegistry.snapshotBooleans();
                    StringBuilder preview = new StringBuilder();
                    for (var entry : YumiSettingsRegistry.entries()) {
                        boolean reset = YumiSettingsRegistry.defaultValue(entry.key);
                        Boolean value = before.get(entry.key);
                        if (value != null && value != reset) preview.append(getString(entry.title)).append(" · ")
                                .append(getString(reset ? R.string.YumiOn : R.string.YumiOff)).append('\n');
                    }
                    appendProfileResetPreview(preview, YumiSettingsRegistry.changedInterfaceProfiles());
                    boolean dashboardChanged = appendDashboardResetPreview(preview);
                    boolean dockChanged = appendDockResetPreview(preview);
                    appendSpaceResetPreview(preview);
                    appendBadgeMotionResetPreview(preview);
                    if (org.telegram.messenger.yumigram.player.YumiPlayerController.hasSavedCurve())
                        preview.append(getString(R.string.YumiResetEqualizerChange)).append('\n');
                    if (preview.length() == 0) {
                        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                                .setTitle(getString(R.string.YumiResetAll))
                                .setMessage(getString(R.string.YumiResetNoChanges))
                                .setPositiveButton(getString(R.string.OK), null).create());
                        return;
                    }
                    showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                            .setTitle(getString(R.string.YumiResetPreview)).setMessage(preview.toString())
                            .setNegativeButton(getString(R.string.Cancel), null)
                            .setPositiveButton(getString(R.string.Reset), (confirm, button) -> {
                                if (!finishSettingsDialog(confirm)) return;
                                if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                                YumiSettingsRegistry.resetAll();
                                if (dashboardChanged && dashboard != null) dashboard.resetPreferences();
                                if (dockChanged) YumiActionDock.resetPreferences(getParentActivity(), currentAccount);
                                if (dashboard != null) dashboard.refresh();
                                updateSettingsList();
                            }).create());
                }).create());
    }

    void openOrbitPrivacy() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new PrivacySettingsActivity());
    }

    void openOrbitNotifications() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new NotificationsSettingsActivity());
    }

    void openOrbitAbout() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new YumiAboutActivity());
    }

    void openOrbitBackup() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                .setTitle(getString(R.string.YumiStorageBackup))
                .setMessage(getString(R.string.YumiBackupDescription))
                .setItems(new String[]{getString(R.string.YumiBackupExport), getString(R.string.YumiBackupImport)}, (d, index) -> {
                    if (index < 0 || index > 1 || !finishSettingsDialog(d)) return;
                    if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                    if (index == 0) beginBackupExport(); else beginBackupImport();
                }).create());
    }

    void openOrbitFavorites() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new YumiMusicFavoritesActivity());
    }

    void openOrbitDiagnostics() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new YumiDiagnosticsActivity());
    }

    void openOrbitDeveloper() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(YumiUpdateActivity.forDeveloperActions());
    }

    void openOrbitHistory() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        showHistory();
    }

    void showOrbitUpdateResult(String message, boolean error) {
        if (dashboard == null || !isDepthOrbitCurrent(dashboard) || getParentActivity() == null) return;
        org.telegram.ui.Components.BulletinFactory.of(this).createSimpleBulletin(
                error ? R.raw.error : R.raw.chats_infotip, message).show();
    }

    @Override public boolean onBackPressed(boolean invoked) {
        if (!super.onBackPressed(invoked)) return false;
        if (dashboard != null && presentation.showOrbit() && settingsQuery.trim().isEmpty()
                && (simpleActionBar == null || !simpleActionBar.isSearchFieldVisible())
                && dashboard.closeDepthScope(invoked)) return false;
        return true;
    }

    void openDashboardUpdate() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new YumiUpdateActivity());
    }

    void openStylePreview(org.telegram.messenger.yumigram.style.InterfaceStyle style) {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(YumiInterfaceSettingsActivity.forStylePreview(style));
    }

    void openThemeSettings() {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC));
    }

    void openShortcut(int action, View host) {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        switch (action) {
            case 1 -> presentFragment(new YumiAiSettingsActivity());
            case 2 -> presentFragment(new YumiInterfaceSettingsActivity());
            case 3 -> presentFragment(new YumiPlayerSettingsActivity());
            case 4 -> com.exteragram.messenger.badges.UserBadgeSpan.showGallery(host, tideProvider());
            case 5 -> presentFragment(new PluginsActivity());
        }
    }

    void openSetting(String section, int title) {
        openSetting(section, title, "");
    }

    void openSetting(String section, int title, String query) {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        openTarget(section, title, query);
    }

    static YumiSettingsPage pageForSearch(String section, int title) {
        return pageForSearch(section, title, "");
    }

    static YumiSettingsPage pageForSearch(String section, int title, String query) {
        String targetQuery = query == null ? "" : query;
        String targetKey = "";
        for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.entries()) {
            if (entry.key.equals(targetQuery)) {
                targetKey = entry.key;
                targetQuery = entry.key.replace('_', ' ');
                break;
            }
        }
        YumiSettingsPage page = switch (section) {
            case "privacy" -> null;
            case "interface" -> new YumiInterfaceSettingsActivity(targetQuery);
            case "ai" -> new YumiAiSettingsActivity();
            case "player" -> new YumiPlayerSettingsActivity();
            default -> new YumiUpdateActivity();
        };
        if (page == null) return null;
        page.searchTitle = title;
        if (targetQuery.isEmpty() && page instanceof YumiInterfaceSettingsActivity)
            page.searchItemId = YumiInterfaceSettingsActivity.searchItemIdForHistoryTitle(title);
        if (!android.text.TextUtils.isEmpty(targetQuery) && page instanceof YumiAiSettingsActivity)
            page.searchItemId = YumiAiSettingsActivity.searchItemIdForQuery(targetKey.isEmpty() ? targetQuery : targetKey);
        else if (!targetKey.isEmpty() && page instanceof YumiInterfaceSettingsActivity)
            page.searchItemId = YumiInterfaceSettingsActivity.searchItemIdForSetting(targetKey);
        else if (!android.text.TextUtils.isEmpty(targetQuery) && page instanceof YumiPlayerSettingsActivity)
            page.searchItemId = YumiPlayerSettingsActivity.searchItemIdForQuery(targetQuery);
        else if (!android.text.TextUtils.isEmpty(targetQuery) && page instanceof YumiUpdateActivity)
            page.searchItemId = YumiUpdateActivity.searchItemIdForQuery(targetQuery);
        return page;
    }

    private void openTarget(String section, int title) {
        openTarget(section, title, settingsQuery);
    }

    private void openTarget(String section, int title, String query) {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        YumiSettingsPage page = pageForSearch(section, title, query);
        if (page != null) presentFragment(page);
    }

    private void updateSettingsList() {
        if (listView != null && listView.adapter != null) listView.adapter.update(true);
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        if (item == null || !presentation.showRows()) return;
        if (item.object instanceof PluginSettingSearchResult result) {
            if (settingsQuery.trim().isEmpty() || !pluginSettingResults.contains(result)
                    || PluginsController.getInstance().getPlugins().get(result.plugin.getId()) != result.plugin
                    || !result.plugin.isEnabled()) return;
            presentFragment(new PluginSettingsActivity(result.plugin, result.target));
            return;
        }
        if (item.object instanceof MenuItemRecord record) {
            if (settingsQuery.trim().isEmpty() || !YumiSettingsRegistry.matches(settingsQuery, record.getText())) return;
            // MenuItemRecord.executeClick also rejects removed/inactive plug-ins.
            // Check identity, not equals(), which intentionally matches plugin/id.
            for (MenuItemRecord current : pluginMenuItems) {
                if (current != record) continue;
                record.executeClick(MenuContextBuilder.from(this).build());
                break;
            }
            return;
        }
        if (item.id >= ID_PLUGIN_MENU_START) return;
        if (item.object instanceof YumiSettingsRegistry.Entry entry) {
            openTarget(entry.section, entry.title, entry.key);
            return;
        }
        switch (item.id) {
            case ID_HISTORY:
                showHistory();
                break;
            case ID_RESET:
                if (!presentation.isSearchOpen() || isResetSearchIntent(settingsQuery)) openOrbitReset();
                break;
            case ID_CHAT_BEHAVIOR:
                openOrbitChatBehavior();
                break;
            case ID_TIKTOK:
                openOrbitTikTok();
                break;
            case ID_THEME:
                openThemeSettings();
                break;
            case ID_NATIVE_PRIVACY:
                openOrbitPrivacy();
                break;
            case ID_NATIVE_NOTIFICATIONS:
                openOrbitNotifications();
                break;
            case ID_DEVELOPER_BUILDS:
                openOrbitDeveloper();
                break;
            case ID_DIAGNOSTICS:
                presentFragment(new YumiDiagnosticsActivity());
                break;
            case ID_BACKUPS:
                openOrbitBackup();
                break;
            case ID_MENU_AI:
            {
                YumiAiSettingsActivity aiSettings = new YumiAiSettingsActivity();
                if (!settingsQuery.trim().isEmpty()) aiSettings.searchItemId = YumiAiSettingsActivity.searchItemIdForQuery(settingsQuery);
                presentFragment(aiSettings);
                break;
            }
            case ID_MENU_INTERFACE:
                presentFragment(new YumiInterfaceSettingsActivity(settingsQuery));
                break;
            case ID_BADGES:
                com.exteragram.messenger.badges.UserBadgeSpan.showGallery(view, tideProvider());
                break;
            case ID_MENU_PLAYER:
            {
                YumiPlayerSettingsActivity playerSettings = new YumiPlayerSettingsActivity();
                if (!settingsQuery.trim().isEmpty()) playerSettings.searchItemId = YumiPlayerSettingsActivity.searchItemIdForQuery(settingsQuery);
                presentFragment(playerSettings);
                break;
            }
            case ID_MENU_FAVORITES:
                presentFragment(new YumiMusicFavoritesActivity());
                break;
            case ID_MENU_UPDATE:
            {
                YumiUpdateActivity updateSettings = new YumiUpdateActivity();
                if (!settingsQuery.trim().isEmpty()) updateSettings.searchItemId = YumiUpdateActivity.searchItemIdForQuery(settingsQuery);
                presentFragment(updateSettings);
                break;
            }
            case ID_PLUGINS:
                presentFragment(new PluginsActivity());
                break;
            case ID_EXTERAGRAM_ATTRIBUTION:
                openOrbitAbout();
                break;
        }
    }

    public static String getPluginSettingTitle(com.exteragram.messenger.plugins.models.SettingItem setting) {
        if (setting instanceof com.exteragram.messenger.plugins.models.SwitchSetting) return ((com.exteragram.messenger.plugins.models.SwitchSetting) setting).getText();
        if (setting instanceof com.exteragram.messenger.plugins.models.InputSetting) return ((com.exteragram.messenger.plugins.models.InputSetting) setting).getText();
        if (setting instanceof com.exteragram.messenger.plugins.models.SelectorSetting) return ((com.exteragram.messenger.plugins.models.SelectorSetting) setting).getText();
        if (setting instanceof com.exteragram.messenger.plugins.models.TextSetting) return ((com.exteragram.messenger.plugins.models.TextSetting) setting).getText();
        if (setting instanceof com.exteragram.messenger.plugins.models.HeaderSetting) return null;
        if (setting instanceof com.exteragram.messenger.plugins.models.EditTextSetting) return ((com.exteragram.messenger.plugins.models.EditTextSetting) setting).getHint();
        return null;
    }

    public static String getPluginSettingTarget(com.exteragram.messenger.plugins.models.SettingItem setting) {
        if (setting.getLinkAlias() != null && !setting.getLinkAlias().isEmpty()) return setting.getLinkAlias();
        String key = null;
        if (setting instanceof com.exteragram.messenger.plugins.models.SwitchSetting) key = ((com.exteragram.messenger.plugins.models.SwitchSetting) setting).getKey();
        else if (setting instanceof com.exteragram.messenger.plugins.models.InputSetting) key = ((com.exteragram.messenger.plugins.models.InputSetting) setting).getKey();
        else if (setting instanceof com.exteragram.messenger.plugins.models.SelectorSetting) key = ((com.exteragram.messenger.plugins.models.SelectorSetting) setting).getKey();
        else if (setting instanceof com.exteragram.messenger.plugins.models.EditTextSetting) key = ((com.exteragram.messenger.plugins.models.EditTextSetting) setting).getKey();
        return key == null || key.isEmpty() ? null : "__yumi_key__" + key;
    }

    public static String getPluginSettingDetails(com.exteragram.messenger.plugins.models.SettingItem setting) {
        if (setting instanceof com.exteragram.messenger.plugins.models.SwitchSetting) return ((com.exteragram.messenger.plugins.models.SwitchSetting) setting).getSubtext();
        if (setting instanceof com.exteragram.messenger.plugins.models.InputSetting) return ((com.exteragram.messenger.plugins.models.InputSetting) setting).getSubtext();
        if (setting instanceof com.exteragram.messenger.plugins.models.SelectorSetting) {
            String[] options = ((com.exteragram.messenger.plugins.models.SelectorSetting) setting).getItems();
            return options == null ? "" : android.text.TextUtils.join(" ", options);
        }
        if (setting instanceof com.exteragram.messenger.plugins.models.TextSetting) return ((com.exteragram.messenger.plugins.models.TextSetting) setting).getSubtext();
        return "";
    }

    public static String getPluginSettingCurrentValue(Plugin plugin,
            com.exteragram.messenger.plugins.models.SettingItem setting) {
        if (setting instanceof com.exteragram.messenger.plugins.models.SwitchSetting) {
            var toggle = (com.exteragram.messenger.plugins.models.SwitchSetting) setting;
            if (toggle.getKey() == null) return null;
            boolean enabled = PluginsController.getInstance().getPluginSettingBoolean(
                    plugin.getId(), toggle.getKey(), toggle.getDefaultValue());
            return getString(enabled ? R.string.YumiOn : R.string.YumiOff);
        }
        if (setting instanceof com.exteragram.messenger.plugins.models.SelectorSetting) {
            var selector = (com.exteragram.messenger.plugins.models.SelectorSetting) setting;
            String[] options = selector.getItems();
            if (selector.getKey() == null || options == null || options.length == 0) return null;
            int selected = PluginsController.getInstance().getPluginSettingInt(
                    plugin.getId(), selector.getKey(), selector.getDefaultValue());
            return selected >= 0 && selected < options.length ? options[selected] : null;
        }
        // Input settings may contain API keys, tokens or private values. They
        // remain searchable by title and description but are never displayed here.
        return null;
    }

    private void showHistory() {
        java.util.List<String> rows = YumiSettingsRegistry.recentChanges();
        java.util.List<String> namedRows = YumiSettingsRegistry.recentNamedChanges();
        if (rows.isEmpty() && namedRows.isEmpty()) {
            showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                    .setTitle(getString(R.string.YumiSettingsHistory)).setMessage(getString(R.string.YumiHistoryEmpty))
                    .setPositiveButton(getString(R.string.OK), null).create());
            return;
        }
        java.util.ArrayList<String[]> displayRows = new java.util.ArrayList<>();
        java.text.DateFormat date = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
        for (String row : rows) {
            String[] parts = row.split("\\|", 3);
            if (parts.length != 3) continue;
            String line = date.format(new java.util.Date(Long.parseLong(parts[0]))) + " · "
                    + getString(Integer.parseInt(parts[1])) + " · "
                    + getString(Boolean.parseBoolean(parts[2]) ? R.string.YumiOn : R.string.YumiOff);
            YumiSettingsRegistry.Entry entry = settingForHistoryTitle(Integer.parseInt(parts[1]));
            displayRows.add(new String[]{parts[0], line, entry == null ? "" : entry.key, parts[1]});
        }
        for (String row : namedRows) {
            String[] parts = row.split("\\|", 4);
            if (parts.length != 4) continue;
            String line = date.format(new java.util.Date(Long.parseLong(parts[0]))) + " · "
                    + getString(Integer.parseInt(parts[1])) + " · " + parts[2] + " → " + parts[3];
            displayRows.add(new String[]{parts[0], line, "", parts[1]});
        }
        displayRows.sort((first, second) -> Long.compare(Long.parseLong(second[0]), Long.parseLong(first[0])));
        String[] labels = new String[displayRows.size()];
        for (int i = 0; i < displayRows.size(); i++) labels[i] = displayRows.get(i)[1];
        showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                .setTitle(getString(R.string.YumiSettingsHistory)).setItems(labels, (d, index) -> {
                    if (index < 0 || index >= displayRows.size() || !finishSettingsDialog(d)) return;
                    if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                    String key = displayRows.get(index)[2];
                    if (!key.isEmpty()) {
                        for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.entries()) {
                            if (entry.key.equals(key)) {
                                openTarget(entry.section, entry.title, entry.key);
                                return;
                            }
                        }
                    }
                    openNamedHistoryTarget(Integer.parseInt(displayRows.get(index)[3]),
                            displayRows.get(index)[1]);
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.YumiHistoryClear), (d, which) -> {
                    if (!finishSettingsDialog(d)) return;
                    if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                    YumiSettingsRegistry.clearHistory();
                    updateSettingsList();
                }).create());
    }

    private YumiSettingsRegistry.Entry settingForHistoryTitle(int title) {
        for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.entries()) {
            if (entry.title == title) return entry;
        }
        return null;
    }

    private void openNamedHistoryTarget(int title, String details) {
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
        if (title == R.string.YumigramBadgeTitle || title == R.string.YumiQuickAccess
                || title == R.string.YumiStyleShort || title == R.string.YumiStyleTitle
                || title == R.string.YumiMenuInterface || title == R.string.YumiSpacesTitle
                || title == R.string.YumiChatListDensity || title == R.string.YumiInterfaceTextSize
                || title == R.string.YumiReducedMotion
                || (title == R.string.YumiAvatarShape
                        && YumiInterfaceSettingsActivity.searchItemIdForHistoryTitle(title) != 0)) {
            openTarget("interface", title, "");
        } else if (title == R.string.YumiMusicShort || title == R.string.YumiEqPresets
                || title == R.string.YumiSleepTimer) {
            openTarget("player", title, "");
        } else if (title == R.string.YumiAiMode || title == R.string.YumiAiSelectLocalModel
                || title == R.string.YumiAiSelectPrimaryModel || title == R.string.YumiAiSelectFallbackModel) {
            openTarget("ai", title, "");
        } else {
            showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                    .setTitle(getString(R.string.YumiSettingsHistory))
                    .setMessage(details)
                    .setPositiveButton(getString(R.string.OK), null).create());
        }
    }

    private BackupRequest startBackupRequest(int requestCode) {
        if (!isSettingsAccountCurrent() || getParentActivity() == null || isFinished) return null;
        // Only one outstanding Android picker may own these request codes.
        // A deliberately started new operation supersedes an older worker or
        // queued preview; its explicit file action already underway is untouched.
        if (backupRequest != null && backupRequest.phase == BackupRequest.PICKER) return null;
        retireBackupRequest();
        return backupRequest = new BackupRequest(requestCode, currentAccount, settingsOwner);
    }

    private void retireBackupRequest() {
        if (backupRequest != null) {
            backupRequest.clearContent();
            backupRequest.previewDialog = null;
        }
        backupRequest = null;
    }

    private void beginBackupExport() {
        BackupRequest operation = startBackupRequest(REQUEST_EXPORT_BACKUP);
        if (operation == null) return;
        try {
            operation.exportContent = YumiSettingsRegistry.exportBackup();
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("application/json")
                    .putExtra(android.content.Intent.EXTRA_TITLE, "yumigram-settings.json");
            startActivityForResult(intent, REQUEST_EXPORT_BACKUP);
        } catch (org.json.JSONException | RuntimeException error) {
            retireBackupRequest();
            showBackupError();
        }
    }

    private void beginBackupImport() {
        BackupRequest operation = startBackupRequest(REQUEST_IMPORT_BACKUP);
        if (operation == null) return;
        try {
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("application/json")
                    .putExtra(android.content.Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain"});
            startActivityForResult(intent, REQUEST_IMPORT_BACKUP);
        } catch (RuntimeException error) {
            retireBackupRequest();
            showBackupError();
        }
    }

    @Override
    public void onActivityResultFragment(int request, int result, android.content.Intent data) {
        super.onActivityResultFragment(request, result, data);
        final BackupRequest operation = backupRequest;
        if (operation == null || operation.phase != BackupRequest.PICKER || request != operation.requestCode) return;
        if (result != android.app.Activity.RESULT_OK || data == null || data.getData() == null
                || !backupAccountIsCurrent(operation)) {
            retireBackupRequest();
            return;
        }
        android.content.Context currentContext = getContext();
        if (currentContext == null) {
            retireBackupRequest();
            return;
        }
        android.content.Context context = currentContext.getApplicationContext();
        android.net.Uri uri = data.getData();
        final String content = operation.exportContent;
        operation.exportContent = null;
        operation.phase = BackupRequest.WORKING;
        try {
            boolean queued = org.telegram.messenger.Utilities.globalQueue.postRunnable(() -> {
                if (request == REQUEST_EXPORT_BACKUP) {
                    boolean saved = false;
                    if (content != null) {
                        try (java.io.OutputStream output = context.getContentResolver().openOutputStream(uri, "wt")) {
                            if (output == null) throw new java.io.IOException();
                            output.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                            saved = true;
                        } catch (Exception ignored) {
                            // A provider can fail when closing/flushing after
                            // write() succeeds. Do not claim a completed export.
                            saved = false;
                        }
                    }
                    final boolean success = saved;
                    org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> completeBackupRequest(operation, success, null));
                    return;
                }
                YumiSettingsRegistry.BackupData values = null;
                try (java.io.InputStream input = context.getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new java.io.IOException();
                    java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                    byte[] chunk = new byte[4096];
                    int count;
                    while ((count = input.read(chunk)) != -1) {
                        if (buffer.size() + count > 65536) throw new java.io.IOException("Backup is too large");
                        buffer.write(chunk, 0, count);
                    }
                    values = YumiSettingsRegistry.parseBackupData(buffer.toString(java.nio.charset.StandardCharsets.UTF_8.name()));
                } catch (Exception ignored) {}
                YumiSettingsRegistry.BackupData imported = values;
                org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> completeBackupRequest(operation, false, imported));
            });
            if (!queued) completeBackupRequest(operation, false, null);
        } catch (RuntimeException error) {
            completeBackupRequest(operation, false, null);
        }
    }

    private void completeBackupRequest(BackupRequest operation, boolean saved, YumiSettingsRegistry.BackupData imported) {
        if (operation != backupRequest || operation.phase != BackupRequest.WORKING) return;
        if (!backupAccountIsCurrent(operation)) {
            retireBackupRequest();
            return;
        }
        operation.saved = saved;
        operation.imported = imported;
        operation.phase = BackupRequest.READY;
        deliverBackupResult();
    }

    private void deliverBackupResult() {
        final BackupRequest operation = backupRequest;
        if (operation == null || operation.phase != BackupRequest.READY) return;
        if (!backupAccountIsCurrent(operation)) {
            retireBackupRequest();
            return;
        }
        // The framework may send onActivityResult before onResume. Keep the
        // completed outcome until the actual owning page can display it.
        if (isPaused() || fragmentView == null || !fragmentView.isAttachedToWindow()
                || getParentActivity() == null || (getVisibleDialog() != null && getVisibleDialog().isShowing())) return;
        operation.phase = BackupRequest.DELIVERED;
        android.app.Dialog shown;
        if (operation.requestCode == REQUEST_EXPORT_BACKUP && operation.saved) {
            shown = showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                    .setMessage(getString(R.string.YumiBackupExported)).setPositiveButton(getString(R.string.OK), null).create());
        } else if (operation.requestCode == REQUEST_IMPORT_BACKUP && operation.imported != null) {
            shown = showBackupPreview(operation, operation.imported);
            operation.previewDialog = shown;
        } else {
            shown = showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                    .setTitle(getString(R.string.YumiBackupInvalid)).setPositiveButton(getString(R.string.OK), null).create());
        }
        if (backupRequest == operation) {
            if (shown == null) operation.phase = BackupRequest.READY;
            else operation.clearContent();
        }
    }

    private void showBackupError() {
        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                .setTitle(getString(R.string.YumiBackupInvalid)).setPositiveButton(getString(R.string.OK), null).create());
    }

    void showSettingsAccountChanged() {
        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                .setMessage(getString(R.string.YumiSettingsAccountChanged))
                .setPositiveButton(getString(R.string.OK), null).create());
    }

    private boolean backupAccountIsCurrent(BackupRequest operation) {
        return operation != null && backupRequest == operation && !isFinished && !isFinishing()
                && isSettingsAccountCurrent() && operation.account == currentAccount
                && operation.owner == settingsOwner;
    }

    private android.app.Dialog showBackupPreview(BackupRequest operation, YumiSettingsRegistry.BackupData backup) {
        if (!backupAccountIsCurrent(operation) || backup == null) return null;
        final View previewHost = fragmentView;
        java.util.Map<String, Boolean> values = backup.toggles;
        var current = YumiSettingsRegistry.snapshotBooleans();
        StringBuilder changes = new StringBuilder();
        for (var value : values.entrySet()) {
            Boolean before = current.get(value.getKey());
            if (before == null || before.equals(value.getValue())) continue;
            for (var setting : YumiSettingsRegistry.entries()) {
                if (!setting.key.equals(value.getKey())) continue;
                changes.append(getString(setting.title)).append(" · ")
                        .append(getString(before ? R.string.YumiOn : R.string.YumiOff)).append(" → ")
                        .append(getString(value.getValue() ? R.string.YumiOn : R.string.YumiOff)).append('\n');
                break;
            }
        }
        for (var profile : backup.interfaceProfiles.entrySet()) {
            var before = org.telegram.messenger.yumigram.YumiConfig.getUiVariantProfile(profile.getKey());
            if (before.toJson().equals(profile.getValue().toJson())) continue;
            int styleName = switch (profile.getKey()) {
                case MD3_PIXEL -> R.string.YumiStyleMd3Pixel;
                case LIQUID_GLASS_IOS -> R.string.YumiStyleLiquidGlass;
                case YUMI -> R.string.YumiStyleYumi;
                case STANDARD_TELEGRAM -> R.string.YumiStyleStandard;
            };
            changes.append(YumiLocale.formatString("YumiBackupProfileWillUpdate",
                    R.string.YumiBackupProfileWillUpdate, getString(styleName))).append('\n');
        }
        if (backup.hasDashboard && dashboard != null
                && !dashboard.matchesPreferences(backup.dashboardShortcuts, backup.favoriteSettings)) {
            changes.append(getString(R.string.YumiBackupDashboardWillUpdate)).append('\n');
        }
        if (backup.hasDock && !YumiSettingsRegistry.dockMatches(backup))
            changes.append(getString(R.string.YumiBackupDockWillUpdate)).append('\n');
        if (backup.hasSpaces && !YumiSettingsRegistry.spacesMatch(backup))
            changes.append(getString(R.string.YumiSpacesTitle)).append('\n');
        final boolean spacesAccountMismatch = backup.hasSpaces && !YumiSettingsRegistry.spaceOwnerMatchesCurrent(backup);
        if (backup.hasBadgeMotion && currentBadgeMotion() != backup.badgeMotion)
            changes.append(YumiLocale.formatString("YumiBackupBadgeMotionWillUpdate",
                    R.string.YumiBackupBadgeMotionWillUpdate,
                    getString(badgeMotionName(currentBadgeMotion())), getString(badgeMotionName(backup.badgeMotion)))).append('\n');
        if (backup.hasEqualizerCurve && !YumiSettingsRegistry.equalizerCurveMatches(backup))
            changes.append(getString(R.string.YumiBackupEqualizerWillUpdate)).append('\n');
        if (changes.length() == 0) {
            String message = getString(R.string.YumiBackupNoChanges);
            if (spacesAccountMismatch)
                message += "\n\n" + getString(R.string.YumiBackupSpacesAccountMismatch);
            return showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                    .setTitle(getString(R.string.YumiBackupPreview)).setMessage(message)
                    .setPositiveButton(getString(R.string.OK), null).create());
        }
        if (spacesAccountMismatch)
            changes.append(getString(R.string.YumiBackupSpacesAccountMismatch)).append('\n');
        return showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                .setTitle(getString(R.string.YumiBackupPreview)).setMessage(changes.toString())
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.YumiBackupApply), (d, which) -> {
                    if (previewHost != fragmentView || previewHost == null || !previewHost.isAttachedToWindow()
                            || !backupAccountIsCurrent(operation) || operation.phase != BackupRequest.DELIVERED
                            || operation.previewDialog != d) return;
                    if (!finishSettingsDialog(d) || !backupAccountIsCurrent(operation)) return;
                    retireBackupRequest();
                    YumiSettingsRegistry.applyBackup(backup);
                    if (dashboard != null) dashboard.refresh();
                    updateSettingsList();
                    showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                            .setMessage(getString(R.string.YumiBackupApplied)).setPositiveButton(getString(R.string.OK), null).create());
                }).create());
    }

    private int currentBadgeMotion() {
        return YumiSettingsRegistry.getBadgeMotion();
    }

    private int badgeMotionName(int motion) {
        return switch (Math.max(0, Math.min(2, motion))) {
            case 0 -> R.string.YumiBadgeStill;
            case 1 -> R.string.YumiBadgeSoft;
            default -> R.string.YumiBadgeFull;
        };
    }

    private void appendBadgeMotionResetPreview(StringBuilder preview) {
        int current = currentBadgeMotion();
        if (current != 2) preview.append(YumiLocale.formatString("YumiBackupBadgeMotionWillUpdate",
                R.string.YumiBackupBadgeMotionWillUpdate, getString(badgeMotionName(current)),
                getString(R.string.YumiBadgeFull))).append('\n');
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item == null || !presentation.showRows()) return false;
        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return true; }
        if (item.object instanceof YumiSettingsRegistry.Entry entry && dashboard != null) {
            boolean favorite = dashboard.isFavorite(entry.key);
            String[] actions = {
                    getString(favorite ? R.string.YumiFavoriteRemoveAction : R.string.YumiFavoriteAddAction),
                    getString(R.string.YumiResetThisSetting)
            };
            showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                    .setTitle(getString(entry.title))
                    .setItems(actions, (dialog, action) -> {
                        if (action < 0 || action > 1 || !finishSettingsDialog(dialog)) return;
                        if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                        if (action == 0) {
                            boolean added = dashboard.toggleFavorite(entry.key);
                            updateSettingsList();
                            // The action has completed; do not make the user
                            // dismiss a second confirmation to continue searching.
                            Context context = getParentActivity();
                            if (context != null) {
                                android.widget.Toast.makeText(context, YumiLocale.formatString(
                                        added ? "YumiFavoriteAdded" : "YumiFavoriteRemoved",
                                        added ? R.string.YumiFavoriteAdded : R.string.YumiFavoriteRemoved,
                                        getString(entry.title)), android.widget.Toast.LENGTH_SHORT).show();
                            }
                            return;
                        }
                        boolean before = Boolean.TRUE.equals(YumiSettingsRegistry.getBoolean(entry.key));
                        boolean after = YumiSettingsRegistry.defaultValue(entry.key);
                        if (before == after) {
                            showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                                    .setTitle(getString(R.string.YumiResetThisSetting))
                                    .setMessage(getString(R.string.YumiResetNoChanges))
                                    .setPositiveButton(getString(R.string.OK), null).create());
                            return;
                        }
                        String preview = getString(entry.title) + "\n" + getString(before ? R.string.YumiOn : R.string.YumiOff)
                                + " → " + getString(after ? R.string.YumiOn : R.string.YumiOff);
                        showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())
                                .setTitle(getString(R.string.YumiResetPreview)).setMessage(preview)
                                .setNegativeButton(getString(R.string.Cancel), null)
                                .setPositiveButton(getString(R.string.Reset), (confirm, which) -> {
                                    if (!finishSettingsDialog(confirm)) return;
                                    if (!isSettingsAccountCurrent()) { showSettingsAccountChanged(); return; }
                                    YumiSettingsRegistry.setBoolean(entry.key, after);
                                    if (dashboard != null) dashboard.refresh();
                                    updateSettingsList();
                                }).create());
                    }).create());
            return true;
        }
        return false;
    }
}
