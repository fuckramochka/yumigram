package org.telegram.ui.Components.yumior;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.UniversalRecyclerView;

/** Settings-local native list surfaces and dialog colors. No ornamental adapter rows. */
public final class YumiorPageDecoration {
    private YumiorPageDecoration() {}

    /** Drop only visual card decoration; adapter section/reorder semantics remain independent. */
    public static void flatten(UniversalRecyclerView listView) {
        if (listView == null || listView.adapter == null) return;
        listView.disableSections();
        listView.adapter.setApplyBackground(false);
        Theme.ResourcesProvider scoped = listView.adapter.getYumiTideControlsProvider();
        ThemeBind.backgroundColor(listView, Theme.key_windowBackgroundGray, scoped);
        ThemeBind.listSelectorColor(listView, Theme.key_settings_listSelector, scoped);
    }

    /** Only a caller's explicitly enabled native settings adapter may supply TIDE dialog colors. */
    public static Theme.ResourcesProvider providerFor(UniversalRecyclerView listView, Theme.ResourcesProvider fallback) {
        Theme.ResourcesProvider provider = listView == null || listView.adapter == null
                ? null : listView.adapter.getYumiTideControlsProvider();
        return provider instanceof YumiorControls ? provider : fallback;
    }

}
