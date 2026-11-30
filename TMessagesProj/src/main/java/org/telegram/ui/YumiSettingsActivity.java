package org.telegram.ui;

import android.content.Context;
import android.view.View;

import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.hooks.MenuItemRecord;
import com.exteragram.messenger.plugins.ui.PluginsActivity;
import com.exteragram.messenger.plugins.utils.MenuContextBuilder;

import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/**
 * Clean & Minimalist Yumigram Hub.
 * Displays only sleek, clear category buttons without cluttered subtitles:
 * 1. Ghost Mode & Privacy
 * 2. Yumi AI Agent
 * 3. Spotify Music Player & Interface
 * 4. Auto-Updates & Releases
 */
public class YumiSettingsActivity extends UniversalFragment {

    private static final int ID_MENU_GHOST = 1;
    private static final int ID_MENU_AI = 2;
    private static final int ID_MENU_INTERFACE = 3;
    private static final int ID_MENU_UPDATE = 4;
    private static final int ID_PLUGINS = 5;
    private static final int ID_EXTERAGRAM_ATTRIBUTION = 6;
    private static final int ID_PLUGIN_MENU_START = 1000;

    private java.util.List<MenuItemRecord> pluginMenuItems = java.util.Collections.emptyList();

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiSettings);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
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
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSettings)));

        // 1. Ghost Mode & Privacy
        items.add(UItem.asButton(ID_MENU_GHOST, R.drawable.settings_privacy, YumiLocale.getString(R.string.YumiMenuGhost)));

        // 2. Yumi AI Agent
        items.add(UItem.asButton(ID_MENU_AI, R.drawable.msg_bot, YumiLocale.getString(R.string.YumiMenuAI)));

        // 3. Spotify Music Player & Interface
        items.add(UItem.asButton(ID_MENU_INTERFACE, R.drawable.player_new_repeatall, YumiLocale.getString(R.string.YumiMenuInterface)));

        // 4. Auto-Updates & Releases
        items.add(UItem.asButton(ID_MENU_UPDATE, R.drawable.msg_download_settings, YumiLocale.getString(R.string.YumiMenuUpdate)));

        pluginMenuItems = PluginsController.getInstance().getMenuItemsForLocation(
                PluginsConstants.MenuItemTypes.MAIN_MENU,
                MenuContextBuilder.from(this).build());
        if (!pluginMenuItems.isEmpty()) {
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionPlugins)));
            for (int i = 0; i < pluginMenuItems.size(); i++) {
                MenuItemRecord record = pluginMenuItems.get(i);
                if (record.getText() == null || record.getText().isEmpty()) {
                    continue;
                }
                items.add(UItem.asButton(ID_PLUGIN_MENU_START + i,
                        record.getIconResId() != 0 ? record.getIconResId() : R.drawable.msg_plugins,
                        record.getText()));
            }
        }

        items.add(UItem.asShadow("Yumigram " + YumiUpdateManager.CURRENT_VERSION + " (arm64-v8a)"));
        items.add(UItem.asButton(ID_PLUGINS, R.drawable.plugins_filled,
                YumiLocale.getString(R.string.YumiPluginsOpen)));
        items.add(UItem.asButton(ID_EXTERAGRAM_ATTRIBUTION, R.drawable.msg_info,
                YumiLocale.getString(R.string.YumiExteraGramAttribution)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_PLUGIN_MENU_START && item.id < ID_PLUGIN_MENU_START + pluginMenuItems.size()) {
            MenuItemRecord record = pluginMenuItems.get(item.id - ID_PLUGIN_MENU_START);
            record.executeClick(MenuContextBuilder.from(this).build());
            return;
        }
        switch (item.id) {
            case ID_MENU_GHOST:
                presentFragment(new YumiGhostSettingsActivity());
                break;
            case ID_MENU_AI:
                presentFragment(new YumiAiSettingsActivity());
                break;
            case ID_MENU_INTERFACE:
                presentFragment(new YumiInterfaceSettingsActivity());
                break;
            case ID_MENU_UPDATE:
                presentFragment(new YumiUpdateActivity());
                break;
            case ID_PLUGINS:
                presentFragment(new PluginsActivity());
                break;
            case ID_EXTERAGRAM_ATTRIBUTION:
                Browser.openUrl(getParentActivity(), "https://github.com/exteraSquad/exteraGram");
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
