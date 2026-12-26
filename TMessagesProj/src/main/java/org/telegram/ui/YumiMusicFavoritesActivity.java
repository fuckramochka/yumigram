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
    private enum PlaybackAction { PLAY, RESUME, PAUSE }
    private final ArrayList<MessageObject> tracks = new ArrayList<>();
    private String query = "";
    private long owner;
    private boolean ownerBound;
    private int reorderSectionId = -1;
    private boolean reorderMode;
    private org.telegram.ui.ActionBar.ActionBarMenuItem reorderAction;

    @Override protected CharSequence getTitle() { return YumiLocale.getString(R.string.YumiMusicFavorites); }
    @Override protected boolean useSimpleActionBar() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        // Native view rebuilds replace the closed search field. Clear its
        // transient query before adapter fill; preserve the owner's tracks
        // and the existing reorder-mode preference.
        query = "";
        if (!ownerBound) {
            owner = currentAccount >= 0 && currentAccount < UserConfig.MAX_ACCOUNT_COUNT
                    ? UserConfig.getInstance(currentAccount).getClientUserId() : 0;
            ownerBound = true;
        }
        fragmentView = super.createView(context);
        if (listView.adapter != null) {
            listView.adapter.setYumiTideControlsEnabled(true);
            listView.adapter.setYumiTideGroupedRowsEnabled(true);
            listView.adapter.setYumiTideNavigationIds(TRACK);
            listView.adapter.setYumiTideNativeActionIds(TRACK);
        }
        listView.setSections();
        YumiorPageDecoration.flatten(listView);
        final View searchHost = fragmentView;
        final org.telegram.ui.Components.UniversalRecyclerView accessibilityList = listView;
        // Screen-reader users can invoke the existing removal confirmation
        // without discovering a touch-only long press or adding a visible row.
        accessibilityList.setOnItemAccessibilityLongClickListener(new RecyclerListView.OnItemAccessibilityLongClickListener() {
            @Override public CharSequence getActionLabel(View view, int position) {
                if (accessibilityList != listView || searchHost != fragmentView
                        || !removalOriginCurrent(searchHost, getParentActivity(), currentAccount, owner)
                        || getVisibleDialog() != null || (reorderMode && query.isEmpty())) return null;
                UItem item = accessibilityList.adapter.getItem(position);
                return item != null && item.id == TRACK && item.enabled && item.object instanceof MessageObject
                        ? YumiLocale.getString(R.string.Remove) : null;
            }
            @Override public boolean onItemAccessibilityLongClick(View view, int position) {
                return getActionLabel(view, position) != null && accessibilityList.longClickItem(view, position);
            }
        });
        reorderAction = simpleActionBar.createMenu().addItem(1, R.drawable.list_reorder, resourceProvider);
        reorderAction.setOnClickListener(v -> {
            if (searchHost != fragmentView || isFinished || !ownerCurrent() || !query.isEmpty() || tracks.size() < 2) return;
            reorderMode = !reorderMode;
            updateReorderAction();
            refresh();
        });
        updateReorderAction();
        simpleActionBar.createMenu().addItem(0, R.drawable.outline_header_search, resourceProvider)
                .setIsSearchField(true).setActionBarMenuItemSearchListener(
                        new org.telegram.ui.ActionBar.ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                            @Override public void onSearchCollapse() {
                                if (searchHost != fragmentView || isFinished || !ownerCurrent() || query.isEmpty()) return;
                                query = "";
                                updateReorderAction();
                                refresh();
                            }
                            @Override public void onTextChanged(android.widget.EditText input) {
                                if (searchHost != fragmentView || isFinished || !ownerCurrent() || simpleActionBar == null
                                        || !simpleActionBar.isSearchFieldVisible() || simpleActionBar.getSearchField() != input) return;
                                String next = input.getText().toString().trim().toLowerCase(Locale.ROOT);
                                if (query.equals(next)) return;
                                query = next;
                                updateReorderAction();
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
        org.telegram.ui.Components.yumior.YumiorHeaderContinuity.applyDetailTopViewport(simpleActionBar, listView, mSystemInsets.top);
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        org.telegram.ui.Components.yumior.YumiorHeaderContinuity.applyDetailTopViewport(simpleActionBar, listView, top);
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
        YumiMusicLibrary.unlisten(libraryChanged);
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

    private long documentId(MessageObject track) {
        return track != null && track.currentAccount == currentAccount && track.getDocument() != null
                ? track.getDocument().id : 0;
    }

    private MessageObject currentFavorite(MessageObject expected) {
        long id = documentId(expected);
        if (id <= 0 || !ownerCurrent()) return null;
        for (MessageObject track : tracks) {
            if (documentId(track) == id) return track;
        }
        return null;
    }

    private PlaybackAction playbackAction(MessageObject track, MessageObject playing, boolean paused) {
        boolean current = playing != null && playing.currentAccount == track.currentAccount
                && playing.getDialogId() == track.getDialogId() && playing.getId() == track.getId()
                && documentId(playing) == documentId(track);
        return current ? (paused ? PlaybackAction.RESUME : PlaybackAction.PAUSE) : PlaybackAction.PLAY;
    }

    private void updateReorderAction() {
        boolean available = ownerCurrent() && query.isEmpty() && tracks.size() >= 2;
        if (tracks.size() < 2 || !ownerCurrent()) reorderMode = false;
        if (listView != null) listView.allowReorder(available && reorderMode);
        if (reorderAction != null) {
            reorderAction.setEnabled(available);
            reorderAction.setAlpha(available ? 1f : .5f);
            reorderAction.setIcon(reorderMode ? R.drawable.msg_check_s : R.drawable.list_reorder, false);
            reorderAction.setContentDescription(YumiLocale.getString(reorderMode
                    ? R.string.YumiSpaceReorderDone : R.string.YumiMusicFavoritesReorder));
        }
    }

    private void reload() {
        // The owner is captured at screen creation, not silently replaced
        // if a different account user occupies this slot during a callback.
        if (!ownerCurrent()) {
            tracks.clear();
        } else {
            java.util.HashMap<Long, MessageObject> queued = new java.util.HashMap<>();
            ArrayList<MessageObject> activeQueue = MediaController.getInstance()
                    .getActiveYumiFavoritesPlaylist(currentAccount, owner);
            // The private library creates fresh synthetic IDs on every read.
            // A newly opened fragment has no previous track wrappers. Reuse
            // the controller's exact owner-scoped favorites queue, but only for
            // entries still present in the freshly read library below.
            for (MessageObject active : activeQueue) {
                if (documentId(active) > 0) queued.put(documentId(active), active);
            }
            ArrayList<MessageObject> fresh = YumiMusicLibrary.messages(currentAccount, owner);
            tracks.clear();
            for (MessageObject track : fresh) {
                MessageObject current = queued.get(documentId(track));
                tracks.add(current == null ? track : current);
            }
        }
        updateReorderAction();
        refresh();
    }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        reorderSectionId = -1;
        if (owner == 0 || currentAccount != UserConfig.selectedAccount
                || owner != UserConfig.getInstance(currentAccount).getClientUserId()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSettingsAccountChanged)));
            return;
        }
        if (tracks.isEmpty()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiMusicFavoritesEmpty)));
            return;
        }
        if (reorderMode && query.isEmpty() && tracks.size() >= 2) reorderSectionId = adapter.reorderSectionStart();
        MediaController controller = MediaController.getInstance();
        MessageObject playing = controller.getPlayingMessageObject();
        boolean paused = controller.isMessagePaused();
        int shown = 0;
        for (MessageObject track : tracks) {
            String title = track.getMusicTitle();
            String author = track.getMusicAuthor();
            if (android.text.TextUtils.isEmpty(title)) title = YumiLocale.getString(R.string.AudioUnknownTitle);
            if (android.text.TextUtils.isEmpty(author)) author = YumiLocale.getString(R.string.AudioUnknownArtist);
            if (!query.isEmpty() && !(title + " " + author).toLowerCase(Locale.ROOT).contains(query)) continue;
            PlaybackAction action = playbackAction(track, playing, paused);
            boolean current = action != PlaybackAction.PLAY;
            String playbackState = current ? YumiLocale.getString(action == PlaybackAction.RESUME
                    ? R.string.YumiMusicTrackPaused : R.string.YumiMusicTrackPlaying) : null;
            int icon = current ? action == PlaybackAction.RESUME
                    ? R.drawable.filled_gift_play_24 : R.drawable.filled_gift_pause_24 : R.drawable.yumi_category_player;
            UItem row = UItem.asButton(TRACK, icon, title, author);
            if (current) row.accent();
            // The status is a real playback state, not an extra line that
            // changes the row's height or author copy as audio starts/stops.
            row.onBind(v -> androidx.core.view.ViewCompat.setStateDescription(v, current ? playbackState : null));
            row.object = track;
            row.object2 = action;
            items.add(row);
            shown++;
        }
        if (reorderSectionId >= 0) adapter.reorderSectionEnd();
        if (shown == 0) items.add(UItem.asShadow(YumiLocale.getString(R.string.NoResult)));
        else if (reorderMode && query.isEmpty()) items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiMusicFavoritesReorderHint)));
        else items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiMusicFavoritesManageHint)));
    }

    private void whenReordered(int sectionId, ArrayList<UItem> items) {
        if (sectionId != reorderSectionId || !ownerCurrent() || !query.isEmpty() || !reorderMode) return;
        ArrayList<MessageObject> ordered = new ArrayList<>();
        java.util.HashSet<Long> seen = new java.util.HashSet<>();
        for (UItem item : items) {
            if (!(item.object instanceof MessageObject)) continue;
            MessageObject current = currentFavorite((MessageObject) item.object);
            if (current == null || !seen.add(documentId(current))) { reload(); return; }
            ordered.add(current);
        }
        if (ordered.size() != tracks.size()) { reload(); return; }
        if (YumiMusicLibrary.saveOrder(currentAccount, owner, ordered)) {
            tracks.clear();
            tracks.addAll(ordered);
        } else {
            if (getParentActivity() != null) android.widget.Toast.makeText(getParentActivity(),
                    YumiLocale.getString(R.string.YumiMusicFavoritesOrderFailed),
                    android.widget.Toast.LENGTH_LONG).show();
            reload();
        }
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id != TRACK || !(item.object instanceof MessageObject)) return;
        if (!ownerCurrent()) { reload(); return; }
        MessageObject selected = currentFavorite((MessageObject) item.object);
        if (selected == null) { reload(); return; }
        MediaController controller = MediaController.getInstance();
        MessageObject playing = controller.getPlayingMessageObject();
        PlaybackAction action = playbackAction(selected, playing, controller.isMessagePaused());
        // A delayed tap must not perform the opposite of the icon that was
        // actually rendered. Update the row instead of restarting playback
        // or turning a rendered pause action into resume.
        if (item.object2 != action) { refresh(); return; }
        if (action != PlaybackAction.PLAY) {
            boolean resume = action == PlaybackAction.RESUME;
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

    private boolean removalOriginCurrent(View page, Context context, int account, long removalOwner) {
        return page != null && page == fragmentView && page.isAttachedToWindow()
                && context != null && context == getParentActivity()
                && account == currentAccount && removalOwner == owner && ownerCurrent()
                && !isFinished && !isFinishing() && !isPaused();
    }

    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id != TRACK || !(item.object instanceof MessageObject)) return false;
        if (!ownerCurrent()) { reload(); return true; }
        final View page = fragmentView;
        final Context context = getParentActivity();
        final int account = currentAccount;
        final long removalOwner = owner;
        if (!removalOriginCurrent(page, context, account, removalOwner) || view == null
                || !view.isAttachedToWindow() || getVisibleDialog() != null) return true;
        MessageObject track = currentFavorite((MessageObject) item.object);
        if (track == null) { reload(); return true; }
        showDialog(new AlertDialog.Builder(context, YumiorPageDecoration.providerFor(listView, getResourceProvider()))
                .setTitle(YumiLocale.getString(R.string.YumiMusicFavoritesRemove))
                .setMessage(android.text.TextUtils.isEmpty(track.getMusicTitle())
                        ? YumiLocale.getString(R.string.AudioUnknownTitle) : track.getMusicTitle())
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Remove), (dialog, which) -> {
                    // Confirmation belongs to this exact attached page and visible
                    // dialog. A dismissed/replaced window or account slot cannot
                    // remove a favorite, and a fresh library wrapper is fine
                    // only for the same currently present document key.
                    if (!removalOriginCurrent(page, context, account, removalOwner)
                            || dialog != getVisibleDialog() || dialog.isDismissed() || !dialog.isShowing()) return;
                    dialog.dismiss();
                    if (!removalOriginCurrent(page, context, account, removalOwner)) return;
                    MessageObject current = currentFavorite(track);
                    if (current == null) { reload(); return; }
                    YumiMusicLibrary.remove(currentAccount, owner, documentId(current));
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
