package org.telegram.ui;

import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.yumior.YumiorPageDecoration;

import java.util.ArrayList;

/** Resolve after the adapter has applied conditional rows and headers. */
abstract class YumiSettingsPage extends UniversalFragment {
    private final YumiorPageDecoration tideDecoration = new YumiorPageDecoration();
    int searchTitle;
    int searchItemId;

    @Override
    public android.view.View createView(android.content.Context context) {
        android.view.View result = super.createView(context);
        if (listView != null && listView.adapter != null) {
            listView.adapter.setSettingsRowSurfacesEnabled(true);
            listView.adapter.setYumiTideControlsEnabled(true);
        }
        return result;
    }

    @Override protected boolean useFadeDrawableForActionBar() { return false; }

    @Override protected void onViewCreated(android.view.View view) {
        super.onViewCreated(view);
        org.telegram.ui.Components.yumior.YumiorHeaderContinuity.install(simpleActionBar, listView, getResourceProvider());
    }

    final org.telegram.ui.ActionBar.Theme.ResourcesProvider tideDialogProvider() {
        return YumiorPageDecoration.providerFor(listView, getResourceProvider());
    }

    final void addTideSeam(ArrayList<UItem> items) {
        tideDecoration.addTo(items, getParentActivity(), getResourceProvider());
    }

    final void revealSearchTarget() {
        if (searchTitle == 0 && searchItemId == 0) return;
        listView.post(() -> {
            if (listView == null || listView.adapter == null || listView.layoutManager == null) return;
            int position = searchItemId == 0 ? -1 : locateId(searchItemId);
            if (position < 0 && searchTitle != 0) position = locate(searchTitle);
            if (position < 0 && searchTitle == R.string.YumiSpotifyDynamicColor)
                position = locate(R.string.YumiSpotifyPlayer);
            if (position < 0 && this instanceof YumiInterfaceSettingsActivity)
                position = locateId(YumiInterfaceSettingsActivity.searchFallbackItemId(searchItemId));
            if (position < 0 && this instanceof YumiAiSettingsActivity)
                position = locateId(YumiAiSettingsActivity.searchFallbackItemId());
            if (position < 0 && this instanceof YumiPlayerSettingsActivity)
                position = locateId(YumiPlayerSettingsActivity.searchFallbackItemId(searchItemId));
            if (position < 0 && this instanceof YumiUpdateActivity)
                position = locateId(YumiUpdateActivity.searchFallbackItemId());
            if (position < 0) return;
            final int row = position;
            listView.layoutManager.scrollToPositionWithOffset(row, AndroidUtilities.dp(72));
            listView.highlightRow(() -> row, 1400);
        });
    }

    private int locate(int title) {
        String label = YumiLocale.getString(title);
        for (int i = 0; i < listView.adapter.getItemCount(); i++) {
            UItem item = listView.adapter.getItem(i);
            if (item != null && item.id != 0 && TextUtils.equals(item.text, label)) return i;
        }
        return -1;
    }

    private int locateId(int id) {
        if (id == 0) return -1;
        for (int i = 0; i < listView.adapter.getItemCount(); i++) {
            UItem item = listView.adapter.getItem(i);
            if (item != null && item.id == id) return i;
        }
        return -1;
    }
}
