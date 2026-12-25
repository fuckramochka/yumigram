package org.telegram.ui;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.player.YumiMusicLibrary;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.yumior.YumiorPageDecoration;

import java.util.ArrayList;
import java.util.Locale;

/** Private, account-local list of saved audio documents. */
public final class YumiMusicFavoritesActivity extends UniversalFragment implements NotificationCenter.NotificationCenterDelegate {
    private static final int TRACK = 1;
    private final YumiorPageDecoration tideDecoration = new YumiorPageDecoration();
    private final ArrayList<MessageObject> tracks = new ArrayList<>();
    private String query = "";
    private long owner;
    private int reorderSectionId = -1;
    private boolean reorderMode;

    @Override protected CharSequence getTitle() { return YumiLocale.getString(R.string.YumiMusicFavorites); }
    @Override protected boolean useSimpleActionBar() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        if (listView.adapter != null) listView.adapter.setYumiTideControlsEnabled(true);
        listView.setSections();
        YumiorPageDecoration.flatten(listView);
        org.telegram.ui.ActionBar.ActionBarMenuItem reorder = simpleActionBar.createMenu()
                .addItem(1, R.drawable.list_reorder, resourceProvider);
        reorder.setContentDescription(YumiLocale.getString(R.string.YumiMusicFavoritesReorder));
        reorder.setOnClickListener(v -> {
                    reorderMode = !reorderMode;
                    listView.allowReorder(reorderMode && query.isEmpty());
                    refresh();
                });
        simpleActionBar.createMenu().addItem(0, R.drawable.outline_header_search, resourceProvider)
                .setIsSearchField(true).setActionBarMenuItemSearchListener(
                        new org.telegram.ui.ActionBar.ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                            @Override public void onSearchCollapse() { query = ""; listView.allowReorder(reorderMode); refresh(); }
                            @Override public void onTextChanged(android.widget.EditText input) {
                                query = input.getText().toString().trim().toLowerCase(Locale.ROOT);
                                listView.allowReorder(reorderMode && query.isEmpty());
                                refresh();
                            }
                        }).setSearchFieldHint(YumiLocale.getString(R.string.Search));
        listView.listenReorder(this::whenReordered);
        return fragmentView;
    }

    @Override protected boolean useFadeDrawableForActionBar() { return false; }

    @Override protected void onViewCreated(View view) {
        super.onViewCreated(view);
        org.telegram.ui.Components.yumior.YumiorHeaderContinuity.install(simpleActionBar, listView, getResourceProvider());
    }

    @Override public void onResume() {
        super.onResume();
        YumiMusicLibrary.listen(libraryChanged);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.messagePlayingDidReset);
        reload();
    }

    @Override public void onPause() {
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidReset);
        super.onPause();
    }

    @Override public void onFragmentDestroy() {
        YumiMusicLibrary.unlisten(libraryChanged);
        super.onFragmentDestroy();
    }

    private final Runnable libraryChanged = this::reload;

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.messagePlayingDidStart
                || id == NotificationCenter.messagePlayingPlayStateChanged
                || id == NotificationCenter.messagePlayingDidReset) refresh();
    }

    private void reload() {
        owner = currentAccount >= 0 && currentAccount < UserConfig.MAX_ACCOUNT_COUNT
                ? UserConfig.getInstance(currentAccount).getClientUserId() : 0;
        tracks.clear();
        if (owner != 0 && currentAccount == UserConfig.selectedAccount)
            tracks.addAll(YumiMusicLibrary.messages(currentAccount, owner));
        refresh();
    }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (query.isEmpty()) tideDecoration.addTo(items, getParentActivity(), getResourceProvider());
        reorderSectionId = -1;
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
        if (reorderMode && query.isEmpty()) reorderSectionId = adapter.reorderSectionStart();
        MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        String playbackState = playing == null ? null : YumiLocale.getString(
                MediaController.getInstance().isMessagePaused()
                        ? R.string.YumiMusicTrackPaused : R.string.YumiMusicTrackPlaying);
        int shown = 0;
        for (MessageObject track : tracks) {
            String title = track.getMusicTitle();
            String author = track.getMusicAuthor();
            if (!query.isEmpty() && !(title + " " + author).toLowerCase(Locale.ROOT).contains(query)) continue;
            if (playbackState != null && playing.currentAccount == track.currentAccount
                    && playing.getDialogId() == track.getDialogId() && playing.getId() == track.getId()) {
                author = author == null || author.isEmpty() ? playbackState : author + " · " + playbackState;
            }
            UItem row = UItem.asButton(TRACK, R.drawable.yumi_category_player, title, author);
            row.object = track;
            items.add(row);
            shown++;
        }
        if (reorderSectionId >= 0) adapter.reorderSectionEnd();
        if (shown == 0) items.add(UItem.asShadow(YumiLocale.getString(R.string.NoResult)));
        else if (reorderMode && query.isEmpty()) items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiMusicFavoritesReorderHint)));
        else items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiMusicFavoritesManageHint)));
    }

    private void whenReordered(int sectionId, ArrayList<UItem> items) {
        if (sectionId != reorderSectionId || !ownerCurrent()) return;
        ArrayList<MessageObject> ordered = new ArrayList<>();
        for (UItem item : items) if (item.object instanceof MessageObject) ordered.add((MessageObject) item.object);
        if (ordered.size() != tracks.size()) return;
        tracks.clear();
        tracks.addAll(ordered);
        if (!YumiMusicLibrary.saveOrder(currentAccount, owner, tracks)) {
            if (getParentActivity() != null) android.widget.Toast.makeText(getParentActivity(),
                    YumiLocale.getString(R.string.YumiMusicFavoritesOrderFailed),
                    android.widget.Toast.LENGTH_LONG).show();
            reload();
        }
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id != TRACK || !(item.object instanceof MessageObject)) return;
        if (!ownerCurrent()) { reload(); return; }
        MessageObject selected = (MessageObject) item.object;
        MediaController controller = MediaController.getInstance();
        MessageObject playing = controller.getPlayingMessageObject();
        if (playing != null && playing.currentAccount == currentAccount
                && playing.getDialogId() == selected.getDialogId() && playing.getId() == selected.getId()) {
            boolean resume = controller.isMessagePaused();
            boolean changed = resume ? controller.playMessage(playing) : controller.pauseMessage(playing);
            if (!changed && getParentActivity() != null) android.widget.Toast.makeText(getParentActivity(),
                    YumiLocale.getString(R.string.YumiMusicFavoritesPlayFailed), android.widget.Toast.LENGTH_LONG).show();
            if (getParentActivity() != null)
                org.telegram.ui.music.YumiMusicPlayer.open(getParentActivity(), getResourceProvider()).show();
            return;
        }
        ArrayList<MessageObject> queue = new ArrayList<>(tracks);
        if (!controller.setPlaylistPreservingOrder(queue, selected, owner)) {
            org.telegram.messenger.yumigram.YumiDiagnostics.record(
                    org.telegram.messenger.yumigram.YumiDiagnostics.Event.TRACK_PLAY_FAILED);
            if (getParentActivity() != null) android.widget.Toast.makeText(getParentActivity(),
                    YumiLocale.getString(R.string.YumiMusicFavoritesPlayFailed), android.widget.Toast.LENGTH_LONG).show();
        } else {
            if (getParentActivity() != null)
                org.telegram.ui.music.YumiMusicPlayer.open(getParentActivity(), getResourceProvider()).show();
        }
    }

    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id != TRACK || !(item.object instanceof MessageObject)) return false;
        if (!ownerCurrent()) { reload(); return true; }
        MessageObject track = (MessageObject) item.object;
        showDialog(new AlertDialog.Builder(getParentActivity(), YumiorPageDecoration.providerFor(listView, getResourceProvider()))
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
