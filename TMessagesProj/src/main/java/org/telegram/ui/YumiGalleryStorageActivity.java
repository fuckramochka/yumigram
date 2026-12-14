package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.view.View;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiGallery;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Manage Yumigram's verified, account-owned copies of view-once media. */
public final class YumiGalleryStorageActivity extends UniversalFragment {
    private static final int ID_FILTER = -1;
    private static final int ID_DELETE_SELECTED = -2;
    private static final int ID_CANCEL_SELECTION = -3;
    private static final int ID_MEDIA_BASE = 100;
    private final ArrayList<YumiGallery.SavedMedia> media = new ArrayList<>();
    private final Set<String> selectedKeys = new HashSet<>();
    private String query = "";
    private int filter;
    private int generation;
    private long owner;
    private boolean loading;
    private boolean selectionMode;
    private boolean deletingSelection;
    private int deleteCompleted, deleteTotal;

    private String[] filters() {
        return new String[]{YumiLocale.getString(R.string.YumiLogAll),
                YumiLocale.getString(R.string.YumiArchivePhotos),
                YumiLocale.getString(R.string.YumiArchiveVideo)};
    }

    @Override protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiGalleryStorage);
    }

    @Override protected boolean useSimpleActionBar() { return true; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.adapter.setSettingsRowSurfacesEnabled(true);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        SimpleActionBarMenu menu = simpleActionBar.createMenu();
        ActionBarMenuItem search = menu.addItem(0, R.drawable.outline_header_search, resourceProvider)
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override public void onSearchCollapse() { query = ""; updateList(); }
                    @Override public void onSearchExpand() { query = ""; updateList(); }
                    @Override public void onTextChanged(android.widget.EditText editText) {
                        query = editText.getText().toString().trim().toLowerCase(Locale.ROOT);
                        updateList();
                    }
                });
        search.setSearchFieldHint(YumiLocale.getString(R.string.Search));
        return fragmentView;
    }

    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }

    @Override public void onResume() {
        super.onResume();
        reload();
    }

    @Override public void onFragmentDestroy() {
        generation++;
        super.onFragmentDestroy();
    }

    private boolean ownerCurrent(long expected) {
        return expected != 0 && currentAccount == org.telegram.messenger.UserConfig.selectedAccount
                && currentAccount >= 0 && currentAccount < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId() == expected;
    }

    private void reload() {
        final int requestedGeneration = ++generation;
        final int account = currentAccount;
        owner = account >= 0 && account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                ? org.telegram.messenger.UserConfig.getInstance(account).getClientUserId() : 0;
        media.clear();
        loading = ownerCurrent(owner);
        updateList();
        if (!loading) return;
        new YumiGallery(account).loadSavedMedia(result -> {
            if (requestedGeneration != generation || account != currentAccount || !ownerCurrent(owner)) return;
            media.clear();
            media.addAll(result);
            HashSet<String> availableKeys = new HashSet<>();
            for (YumiGallery.SavedMedia item : media) availableKeys.add(item.key);
            selectedKeys.retainAll(availableKeys);
            if (selectedKeys.isEmpty()) selectionMode = false;
            loading = false;
            updateList();
        });
    }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (!ownerCurrent(owner)) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSettingsAccountChanged)));
            return;
        }
        if (loading) {
            String status = deletingSelection
                    ? YumiLocale.formatString("YumiGalleryDeletingProgress", R.string.YumiGalleryDeletingProgress,
                            deleteCompleted, deleteTotal)
                    : YumiLocale.getString(R.string.Loading);
            items.add(UItem.asShadow(status));
            return;
        }
        if (media.isEmpty()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiGalleryStorageEmpty)));
            return;
        }
        if (selectionMode) {
            items.add(UItem.asButton(ID_DELETE_SELECTED, R.drawable.msg_delete,
                    YumiLocale.formatString("YumiGalleryDeleteSelected", R.string.YumiGalleryDeleteSelected,
                            selectedKeys.size())).setEnabled(!selectedKeys.isEmpty()));
            items.add(UItem.asButton(ID_CANCEL_SELECTION, R.drawable.msg_close,
                    YumiLocale.getString(R.string.Cancel)));
        }
        String[] options = filters();
        items.add(UItem.asButton(ID_FILTER, R.drawable.msg_filter, YumiLocale.getString(R.string.SharedMedia), options[filter]));
        int count = 0;
        long bytes = 0;
        ArrayList<Integer> visible = new ArrayList<>();
        for (int i = 0; i < media.size(); i++) {
            YumiGallery.SavedMedia saved = media.get(i);
            if (filter == 1 && saved.video || filter == 2 && !saved.video) continue;
            if (!query.isEmpty() && !saved.name.toLowerCase(Locale.ROOT).contains(query)) continue;
            visible.add(i);
            count++;
            bytes += saved.bytes;
        }
        items.add(UItem.asShadow(YumiLocale.formatString("YumiGalleryStorageValue",
                R.string.YumiGalleryStorageValue, count,
                android.text.format.Formatter.formatFileSize(getContext(), bytes))));
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiGalleryManageHint)));
        if (visible.isEmpty()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.NoResult)));
            return;
        }
        DateFormat date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        for (int index : visible) {
            YumiGallery.SavedMedia saved = media.get(index);
            String detail = AndroidUtilities.formatFileSize(saved.bytes);
            if (saved.dateAdded > 0) detail += " · " + date.format(new java.util.Date(saved.dateAdded * 1000L));
            UItem row = selectionMode
                    ? UItem.asCheck(ID_MEDIA_BASE + index, saved.name).setChecked(selectedKeys.contains(saved.key))
                    : UItem.asButton(ID_MEDIA_BASE + index,
                            saved.video ? R.drawable.msg_video : R.drawable.msg_gallery,
                            saved.name, detail);
            if (selectionMode) row.setValue(detail);
            row.object = saved;
            items.add(row);
        }
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_CANCEL_SELECTION) {
            selectedKeys.clear();
            selectionMode = false;
            updateList();
            return;
        }
        if (item.id == ID_DELETE_SELECTED) {
            confirmDeleteSelected();
            return;
        }
        if (item.id == ID_FILTER) {
            if (!ownerCurrent(owner)) { reload(); return; }
            showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                    .setItems(filters(), (dialog, index) -> {
                        if (!ownerCurrent(owner)) { reload(); return; }
                        filter = index;
                        updateList();
                    }).create());
            return;
        }
        if (!(item.object instanceof YumiGallery.SavedMedia)) return;
        if (!ownerCurrent(owner)) { reload(); return; }
        YumiGallery.SavedMedia saved = (YumiGallery.SavedMedia) item.object;
        if (selectionMode) {
            if (!selectedKeys.add(saved.key)) selectedKeys.remove(saved.key);
            updateList();
            return;
        }
        try {
            Uri openUri = saved.uri;
            if ("file".equals(openUri.getScheme())) {
                if (openUri.getPath() == null) throw new IllegalArgumentException("Missing saved media path");
                openUri = FileProvider.getUriForFile(getParentActivity(),
                        ApplicationLoader.getApplicationId() + ".provider", new java.io.File(openUri.getPath()));
            }
            Intent intent = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(openUri, saved.video ? "video/*" : "image/*")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (Build.VERSION.SDK_INT >= 21) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT);
            getParentActivity().startActivity(intent);
        } catch (Exception ignored) {
            showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                    .setMessage(YumiLocale.getString(R.string.YumiGalleryOpenFailed))
                    .setPositiveButton(YumiLocale.getString(R.string.OK), null).create());
        }
    }

    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (!(item.object instanceof YumiGallery.SavedMedia)) return false;
        if (!ownerCurrent(owner)) { reload(); return true; }
        YumiGallery.SavedMedia saved = (YumiGallery.SavedMedia) item.object;
        selectionMode = true;
        selectedKeys.add(saved.key);
        updateList();
        return true;
    }

    private void confirmDeleteSelected() {
        if (!ownerCurrent(owner)) { reload(); return; }
        ArrayList<YumiGallery.SavedMedia> selected = new ArrayList<>();
        for (YumiGallery.SavedMedia item : media) if (selectedKeys.contains(item.key)) selected.add(item);
        if (selected.isEmpty()) return;
        StringBuilder preview = new StringBuilder(YumiLocale.formatString("YumiGalleryDeleteSelectedConfirm",
                R.string.YumiGalleryDeleteSelectedConfirm, selected.size()));
        int visibleNames = Math.min(5, selected.size());
        for (int i = 0; i < visibleNames; i++) {
            preview.append("\n• ").append(cleanPreviewName(selected.get(i).name));
        }
        if (selected.size() > visibleNames) {
            preview.append("\n").append(YumiLocale.formatString("YumiGalleryAndMore",
                    R.string.YumiGalleryAndMore, selected.size() - visibleNames));
        }
        long expectedOwner = owner;
        int expectedAccount = currentAccount;
        showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(YumiLocale.getString(R.string.Delete))
                .setMessage(preview.toString())
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Delete), (dialog, which) -> {
                    if (!ownerCurrent(expectedOwner) || currentAccount != expectedAccount) { reload(); return; }
                    deletingSelection = true;
                    deleteTotal = selected.size();
                    deleteCompleted = 0;
                    loading = true;
                    updateList();
                    int requestedGeneration = ++generation;
                    deleteSelectedAt(selected, 0, expectedAccount, expectedOwner, requestedGeneration, 0);
                }).create());
    }

    private void deleteSelectedAt(ArrayList<YumiGallery.SavedMedia> selected, int index,
                                  int expectedAccount, long expectedOwner, int expectedGeneration, int failures) {
        if (expectedGeneration != generation) return;
        if (!ownerCurrent(expectedOwner) || currentAccount != expectedAccount) { reload(); return; }
        if (index >= selected.size()) {
            loading = false;
            deletingSelection = false;
            deleteCompleted = deleteTotal = 0;
            selectionMode = !selectedKeys.isEmpty();
            reload();
            if (failures > 0 && getParentActivity() != null) {
                showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setMessage(YumiLocale.formatString("YumiGalleryDeleteFailures",
                                R.string.YumiGalleryDeleteFailures, failures))
                        .setPositiveButton(YumiLocale.getString(R.string.OK), null).create());
            }
            return;
        }
        YumiGallery.SavedMedia item = selected.get(index);
        new YumiGallery(expectedAccount).deleteSavedMedia(item, deleted -> {
            if (expectedGeneration != generation) return;
            if (!ownerCurrent(expectedOwner) || currentAccount != expectedAccount) { reload(); return; }
            if (deleted) selectedKeys.remove(item.key);
            deleteCompleted = index + 1;
            updateList();
            deleteSelectedAt(selected, index + 1, expectedAccount, expectedOwner,
                    expectedGeneration, failures + (deleted ? 0 : 1));
        });
    }

    private static String cleanPreviewName(String name) {
        if (name == null) return "";
        StringBuilder clean = new StringBuilder();
        int points = 0;
        for (int offset = 0; offset < name.length() && points < 64;) {
            int point = name.codePointAt(offset);
            offset += Character.charCount(point);
            if (Character.isISOControl(point)) continue;
            clean.appendCodePoint(point);
            points++;
        }
        if (name.codePointCount(0, name.length()) > points && points > 0) clean.append('…');
        return clean.toString();
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) listView.adapter.update(true);
    }
}
