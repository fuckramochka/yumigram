package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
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
import java.util.Locale;

/** Manage Yumigram's verified, account-owned copies of view-once media. */
public final class YumiGalleryStorageActivity extends UniversalFragment {
    private static final int ID_FILTER = -1;
    private static final int ID_MEDIA_BASE = 100;
    private final ArrayList<YumiGallery.SavedMedia> media = new ArrayList<>();
    private String query = "";
    private int filter;
    private int generation;
    private long owner;
    private boolean loading;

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
        reload();
        return fragmentView;
    }

    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }

    @Override public void onResume() {
        super.onResume();
        reload();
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
            items.add(UItem.asShadow(YumiLocale.getString(R.string.Loading)));
            return;
        }
        if (media.isEmpty()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiGalleryStorageEmpty)));
            return;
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
            UItem row = UItem.asButton(ID_MEDIA_BASE + index,
                    saved.video ? R.drawable.msg_video : R.drawable.msg_gallery,
                    saved.name, detail);
            row.object = saved;
            items.add(row);
        }
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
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
        long expectedOwner = owner;
        showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(YumiLocale.getString(R.string.Delete))
                .setMessage(YumiLocale.getString(R.string.YumiGalleryDeleteConfirm) + "\n\n" + saved.name)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Delete), (dialog, which) -> {
                    if (!ownerCurrent(expectedOwner)) { reload(); return; }
                    new YumiGallery(currentAccount).deleteSavedMedia(saved, deleted -> {
                        if (!ownerCurrent(expectedOwner)) { reload(); return; }
                        if (deleted) reload();
                        else showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                                .setMessage(YumiLocale.getString(R.string.YumiExportFailed))
                                .setPositiveButton(YumiLocale.getString(R.string.OK), null).create());
                    });
                }).create());
        return true;
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) listView.adapter.update(true);
    }
}
