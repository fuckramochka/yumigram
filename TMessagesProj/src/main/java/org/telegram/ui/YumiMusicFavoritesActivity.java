package org.telegram.ui;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.player.YumiMusicLibrary;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Locale;

/** Private, account-local list of saved audio documents. */
public final class YumiMusicFavoritesActivity extends UniversalFragment {
    private static final int TRACK = 1;
    private final ArrayList<MessageObject> tracks = new ArrayList<>();
    private String query = "";
    private long owner;

    @Override protected CharSequence getTitle() { return YumiLocale.getString(R.string.YumiMusicFavorites); }
    @Override protected boolean useSimpleActionBar() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        simpleActionBar.createMenu().addItem(0, R.drawable.outline_header_search, resourceProvider)
                .setIsSearchField(true).setActionBarMenuItemSearchListener(
                        new org.telegram.ui.ActionBar.ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                            @Override public void onSearchCollapse() { query = ""; refresh(); }
                            @Override public void onTextChanged(android.widget.EditText input) {
                                query = input.getText().toString().trim().toLowerCase(Locale.ROOT);
                                refresh();
                            }
                        }).setSearchFieldHint(YumiLocale.getString(R.string.Search));
        return fragmentView;
    }

    @Override public void onResume() {
        super.onResume();
        YumiMusicLibrary.listen(libraryChanged);
        reload();
    }

    @Override public void onFragmentDestroy() {
        YumiMusicLibrary.unlisten(libraryChanged);
        super.onFragmentDestroy();
    }

    private final Runnable libraryChanged = this::reload;

    private void reload() {
        owner = currentAccount >= 0 && currentAccount < UserConfig.MAX_ACCOUNT_COUNT
                ? UserConfig.getInstance(currentAccount).getClientUserId() : 0;
        tracks.clear();
        if (owner != 0 && currentAccount == UserConfig.selectedAccount)
            tracks.addAll(YumiMusicLibrary.messages(currentAccount, owner));
        refresh();
    }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (owner == 0 || currentAccount != UserConfig.selectedAccount
                || owner != UserConfig.getInstance(currentAccount).getClientUserId()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSettingsAccountChanged)));
            return;
        }
        items.add(UItem.asShadow(YumiLocale.formatString("YumiMusicFavoritesCount",
                R.string.YumiMusicFavoritesCount, tracks.size())));
        if (tracks.isEmpty()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiMusicFavoritesEmpty)));
            return;
        }
        int shown = 0;
        for (MessageObject track : tracks) {
            String title = track.getMusicTitle();
            String author = track.getMusicAuthor();
            if (!query.isEmpty() && !(title + " " + author).toLowerCase(Locale.ROOT).contains(query)) continue;
            UItem row = UItem.asButton(TRACK, R.drawable.msg_music, title, author);
            row.object = track;
            items.add(row);
            shown++;
        }
        if (shown == 0) items.add(UItem.asShadow(YumiLocale.getString(R.string.NoResult)));
        else items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiMusicFavoritesManageHint)));
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id != TRACK || !(item.object instanceof MessageObject)) return;
        if (!ownerCurrent()) { reload(); return; }
        MessageObject selected = (MessageObject) item.object;
        ArrayList<MessageObject> queue = new ArrayList<>(tracks);
        if (!MediaController.getInstance().setPlaylist(queue, selected, owner, false, null)) {
            if (getParentActivity() != null) android.widget.Toast.makeText(getParentActivity(),
                    YumiLocale.getString(R.string.YumiMusicFavoritesPlayFailed), android.widget.Toast.LENGTH_LONG).show();
        }
    }

    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id != TRACK || !(item.object instanceof MessageObject)) return false;
        if (!ownerCurrent()) { reload(); return true; }
        MessageObject track = (MessageObject) item.object;
        showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(YumiLocale.getString(R.string.YumiMusicFavoritesRemove))
                .setMessage(track.getMusicTitle())
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Delete), (dialog, which) -> {
                    if (!ownerCurrent()) { reload(); return; }
                    YumiMusicLibrary.remove(currentAccount, owner,
                            track.getDocument() == null ? 0 : track.getDocument().id);
                }).create());
        return true;
    }

    private boolean ownerCurrent() {
        return currentAccount >= 0 && currentAccount < UserConfig.MAX_ACCOUNT_COUNT
                && currentAccount == UserConfig.selectedAccount && owner != 0
                && UserConfig.getInstance(currentAccount).getClientUserId() == owner;
    }

    private void refresh() {
        if (listView != null && listView.adapter != null) listView.adapter.update(true);
    }
}
