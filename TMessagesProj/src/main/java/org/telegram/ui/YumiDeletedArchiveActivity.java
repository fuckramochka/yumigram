package org.telegram.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.yumigram.storage.YumiStorage;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarMenuItem;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.LinkedHashSet;

public class YumiDeletedArchiveActivity extends UniversalFragment {
    private static final int ID_CLEAR = -1, ID_FILTER = -2, ID_PERIOD = -3;
    private static final int ID_ALL_RECORDS = -4, ID_FIRST_CHAT = -5;
    private final ArchiveScope archiveScope = new ArchiveScope();
    private SimpleActionBarMenuItem archiveSearch;
    private record ArchiveDestination(int account, long owner, Long dialogId) {}

    static final class ArchiveScope {
        private boolean showingEntries;
        private Long dialogId;

        boolean showingEntries() {
            return showingEntries;
        }

        void openEntries(Long dialogId) {
            this.dialogId = dialogId;
            showingEntries = true;
        }

        void returnToChats() {
            showingEntries = false;
            dialogId = null;
        }

        Long dialogId() {
            return dialogId;
        }

        boolean includes(long dialogId) {
            return showingEntries && (this.dialogId == null || this.dialogId == dialogId);
        }

        boolean canClear(String query, int filter, int period) {
            return showingEntries && dialogId == null && query.isEmpty() && filter == 0 && period == 0;
        }
    }

    private int filter;
    private int period;
    private long customStartSeconds, customEndSeconds;
    private String query = "";
    private String[] filters() {
        return new String[]{YumiLocale.getString(R.string.YumiLogAll), YumiLocale.getString(R.string.YumiArchivePhotos),
                YumiLocale.getString(R.string.YumiArchiveVideo), YumiLocale.getString(R.string.YumiArchiveVoice),
                YumiLocale.getString(R.string.Files)};
    }

    private String[] periods() {
        return new String[]{YumiLocale.getString(R.string.YumiArchivePeriodAll),
                YumiLocale.getString(R.string.YumiArchivePeriodDay),
                YumiLocale.getString(R.string.YumiArchivePeriodWeek),
                YumiLocale.getString(R.string.YumiArchivePeriodMonth),
                YumiLocale.getString(R.string.YumiArchivePeriodCustom)};
    }

    private String periodLabel() {
        if (period != 4 || customStartSeconds <= 0 || customEndSeconds <= customStartSeconds)
            return periods()[Math.max(0, Math.min(period, periods().length - 1))];
        java.text.DateFormat format = android.text.format.DateFormat.getDateFormat(getContext());
        String start = format.format(new java.util.Date(customStartSeconds * 1000L));
        String end = format.format(new java.util.Date((customEndSeconds - 1) * 1000L));
        return start.equals(end) ? start : start + " – " + end;
    }

    private long periodCutoffSeconds() {
        long days = switch (period) {
            case 1 -> 1;
            case 2 -> 7;
            case 3 -> 30;
            default -> 0;
        };
        if (period == 4) return customStartSeconds;
        return days == 0 ? 0 : System.currentTimeMillis() / 1000L - days * 24L * 60L * 60L;
    }

    private long periodEndSeconds() {
        if (period == 4) return customEndSeconds;
        return period == 0 ? 0 : System.currentTimeMillis() / 1000L;
    }

    private void chooseDateRange() {
        if (getParentActivity() == null) return;
        java.util.Calendar start = java.util.Calendar.getInstance();
        if (customStartSeconds > 0) start.setTimeInMillis(customStartSeconds * 1000L);
        DatePickerDialog startDialog = new DatePickerDialog(getParentActivity(), (picker, year, month, day) -> {
            if (listView == null || listView.adapter == null || getParentActivity() == null) return;
            if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return; }
            java.util.Calendar from = java.util.Calendar.getInstance();
            from.set(year, month, day, 0, 0, 0);
            from.set(java.util.Calendar.MILLISECOND, 0);
            DatePickerDialog endDialog = new DatePickerDialog(getParentActivity(), (endPicker, endYear, endMonth, endDay) -> {
                if (listView == null || listView.adapter == null) return;
                if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return; }
                java.util.Calendar until = java.util.Calendar.getInstance();
                until.set(endYear, endMonth, endDay, 0, 0, 0);
                until.set(java.util.Calendar.MILLISECOND, 0);
                until.add(java.util.Calendar.DAY_OF_MONTH, 1);
                customStartSeconds = from.getTimeInMillis() / 1000L;
                customEndSeconds = until.getTimeInMillis() / 1000L;
                period = 4;
                listView.adapter.update(true);
            }, from.get(java.util.Calendar.YEAR), from.get(java.util.Calendar.MONTH), from.get(java.util.Calendar.DAY_OF_MONTH));
            endDialog.setTitle(YumiLocale.getString(R.string.YumiArchiveEndDate));
            endDialog.getDatePicker().setMinDate(from.getTimeInMillis());
            endDialog.getDatePicker().setMaxDate(System.currentTimeMillis());
            endDialog.show();
        }, start.get(java.util.Calendar.YEAR), start.get(java.util.Calendar.MONTH), start.get(java.util.Calendar.DAY_OF_MONTH));
        startDialog.setTitle(YumiLocale.getString(R.string.YumiArchiveStartDate));
        startDialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        startDialog.show();
    }

    private final ArrayList<YumiStorage.DeletedMessage> messages = new ArrayList<>();
    private boolean loading = true;
    private int archiveLoadGeneration;
    private long archiveOwner;

    private static final class ArchiveRow {
        final String title, detail;
        ArchiveRow(String title, String detail) { this.title = title; this.detail = detail; }
    }

    private static final class DeletedArchiveCell extends FrameLayout {
        private final TextView title;
        private final TextView detail;

        DeletedArchiveCell(Context context, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            super(context);
            boolean standard = org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                    == org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM;
            if (!standard) {
                GradientDrawable mask = new GradientDrawable();
                mask.setColor(Color.WHITE);
                mask.setCornerRadius(AndroidUtilities.dp(
                        org.telegram.messenger.yumigram.style.UiStyleManager.shapes().cardRadius));
                setBackground(new android.graphics.drawable.RippleDrawable(
                        android.content.res.ColorStateList.valueOf(org.telegram.ui.ActionBar.Theme.getColor(
                                org.telegram.ui.ActionBar.Theme.key_listSelector, provider)),
                        org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(provider,
                                org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD), mask));
                setClipToOutline(true);
            }
            LinearLayout content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
            int horizontal = standard ? 16 : org.telegram.messenger.yumigram.style.UiStyleManager.spacing().navigationInset + 8;
            content.setPadding(AndroidUtilities.dp(horizontal), AndroidUtilities.dp(12),
                    AndroidUtilities.dp(horizontal), AndroidUtilities.dp(12));
            addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            title = new TextView(context);
            title.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(
                    org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhiteBlackText, provider));
            title.setTextSize(org.telegram.messenger.yumigram.style.UiStyleManager.textSizeUnit(),
                    org.telegram.messenger.yumigram.style.UiStyleManager.scaledTextSize(15));
            title.setMaxLines(3);
            title.setEllipsize(TextUtils.TruncateAt.END);
            content.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            detail = new TextView(context);
            detail.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(
                    org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhiteGrayText, provider));
            detail.setTextSize(org.telegram.messenger.yumigram.style.UiStyleManager.textSizeUnit(),
                    org.telegram.messenger.yumigram.style.UiStyleManager.scaledTextSize(12));
            LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            detailParams.topMargin = AndroidUtilities.dp(4);
            content.addView(detail, detailParams);
            setMinimumHeight(AndroidUtilities.dp(58));
            setFocusable(true);
        }

        void set(ArchiveRow row) {
            title.setText(row.title);
            detail.setText(row.detail);
            setContentDescription(row.title + ", " + row.detail);
        }

        static final class Factory extends UItem.UItemFactory<DeletedArchiveCell> {
            static { setup(new Factory()); }
            @Override public DeletedArchiveCell createView(Context context, RecyclerListView listView, int currentAccount,
                    int classGuid, org.telegram.ui.ActionBar.Theme.ResourcesProvider resourcesProvider) {
                return new DeletedArchiveCell(context, resourcesProvider);
            }
            @Override public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter,
                    org.telegram.ui.Components.UniversalRecyclerView listView) {
                ((DeletedArchiveCell) view).set((ArchiveRow) item.object);
            }
            static UItem of(int id, String title, String detail) {
                UItem item = UItem.ofFactory(Factory.class);
                item.id = id;
                item.object = new ArchiveRow(title, detail);
                item.hideDivider = true;
                return item;
            }
        }
    }

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiDeletedArchive);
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
        archiveSearch = simpleActionBar.createMenu().addItem(0, R.drawable.outline_header_search, resourceProvider);
        archiveSearch.setShown(archiveScope.showingEntries(), false);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1 && onBackPressed(true)) finishFragment();
            }
        });
        archiveSearch.setIsSearchField(true).setActionBarMenuItemSearchListener(
                        new org.telegram.ui.ActionBar.ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override public void onSearchCollapse() { query = ""; listView.adapter.update(true); }
                    @Override public void onTextChanged(android.widget.EditText edit) {
                        query = edit.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
                        listView.adapter.update(true);
                    }
                }).setSearchFieldHint(YumiLocale.getString(R.string.Search));
        loadArchive();
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (!super.onBackPressed(invoked)) return false;
        if (simpleActionBar != null && simpleActionBar.hasBackAction()) {
            if (invoked) simpleActionBar.onBackPressed();
            return false;
        }
        if (!archiveScope.showingEntries()) return true;
        if (invoked) {
            returnToChats();
            if (listView != null && listView.adapter != null) {
                listView.adapter.update(true);
                listView.scrollToPosition(0);
            }
        }
        return false;
    }

    private void returnToChats() {
        archiveScope.returnToChats();
        if (simpleActionBar != null && simpleActionBar.isSearchFieldVisible()) simpleActionBar.closeSearchField();
        if (archiveSearch != null) archiveSearch.setShown(false, false);
        query = "";
        filter = period = 0;
        customStartSeconds = customEndSeconds = 0;
    }

    private void openEntries(Long dialogId) {
        if (archiveSearch == null || listView == null || listView.adapter == null) return;
        archiveScope.openEntries(dialogId);
        archiveSearch.setShown(true, false);
        listView.adapter.update(true);
        listView.scrollToPosition(0);
    }

    private String archiveChatTitle(long dialogId) {
        String title = DialogObject.getName(currentAccount, dialogId);
        return TextUtils.isEmpty(title) ? LocaleController.getString(R.string.YumiArchiveUnnamedChat) : title;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (currentAccount != org.telegram.messenger.UserConfig.selectedAccount) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSettingsAccountChanged)));
            return;
        }
        if (loading) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.Loading)));
            return;
        }
        if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSettingsAccountChanged)));
            return;
        }
        if (!archiveScope.showingEntries()) {
            UItem allRecords = UItem.asButton(ID_ALL_RECORDS, LocaleController.getString(R.string.YumiArchiveAllRecords));
            allRecords.object = new ArchiveDestination(currentAccount, archiveOwner, null);
            items.add(allRecords);
            if (messages.isEmpty()) {
                items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiDeletedArchiveEmpty)));
            } else {
                LinkedHashSet<Long> dialogs = new LinkedHashSet<>();
                for (var message : messages) dialogs.add(message.dialogId);
                int rowId = ID_FIRST_CHAT;
                for (long dialogId : dialogs) {
                    UItem row = UItem.asButton(rowId--, archiveChatTitle(dialogId));
                    row.object = new ArchiveDestination(currentAccount, archiveOwner, dialogId);
                    items.add(row);
                }
            }
            return;
        }
        Long selectedChat = archiveScope.dialogId();
        if (selectedChat != null) items.add(UItem.asHeader(archiveChatTitle(selectedChat)));
        if (messages.isEmpty()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiDeletedArchiveEmpty)));
            return;
        }
        String[] types = filters();
        items.add(UItem.asButton(ID_FILTER,YumiLocale.getString(R.string.SharedMedia),types[filter]));
        items.add(UItem.asButton(ID_PERIOD,YumiLocale.getString(R.string.YumiArchivePeriod),periodLabel()));
        java.util.LinkedHashMap<Long,ArrayList<UItem>> grouped = new java.util.LinkedHashMap<>();
        long bytes = 0;
        long cutoff = periodCutoffSeconds();
        long periodEnd = periodEndSeconds();
        for (int i = 0; i < messages.size(); i++) {
            var message = messages.get(i);
            if (!archiveScope.includes(message.dialogId)) continue;
            bytes += message.bytes;
            if (filter != 0 && filter != message.kind) continue;
            if (cutoff > 0 && message.deletedDate < cutoff) continue;
            if (periodEnd > 0 && message.deletedDate >= periodEnd) continue;
            String peer = DialogObject.getName(currentAccount, message.dialogId);
            String sender = message.sender == 0 ? "" : DialogObject.getName(currentAccount, message.sender);
            String deletedAt = LocaleController.getInstance().getFormatterStats().format(message.deletedDate * 1000L);
            if (!query.isEmpty() && !(peer + " " + sender + " " + deletedAt + " " + message.text + " " + message.fileName)
                    .toLowerCase(java.util.Locale.ROOT).contains(query)) continue;
            String body = message.text;
            if (body.isEmpty()) body = !message.fileName.isEmpty() ? message.fileName
                    : message.kind == 0 ? YumiLocale.getString(R.string.YumiDeletedMediaPlaceholder) : types[message.kind];
            int bodyPoints = body.codePointCount(0, body.length());
            if (bodyPoints > 120) body = body.substring(0, body.offsetByCodePoints(0, 117)) + "…";
            var group = grouped.computeIfAbsent(message.dialogId, k -> new ArrayList<>());
            if (selectedChat == null && group.isEmpty()) group.add(UItem.asHeader(peer));
            String detail = deletedAt;
            if (message.bytes > 0) detail += " · " + AndroidUtilities.formatFileSize(message.bytes);
            if (org.telegram.messenger.yumigram.style.UiStyleManager.getCurrent()
                    == org.telegram.messenger.yumigram.style.InterfaceStyle.STANDARD_TELEGRAM) {
                group.add(UItem.asButton(i+1, body, deletedAt));
            } else {
                group.add(DeletedArchiveCell.Factory.of(i+1, body, detail));
            }
        }
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiArchiveSize) + " · " + AndroidUtilities.formatFileSize(bytes)));
        if (grouped.isEmpty()) items.add(UItem.asShadow(YumiLocale.getString(R.string.NoResult)));
        for (var group : grouped.values()) items.addAll(group);
        if (archiveScope.canClear(query, filter, period))
            items.add(UItem.asButton(ID_CLEAR, R.drawable.msg_delete, YumiLocale.getString(R.string.YumiDeletedClearArchive)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id <= ID_ALL_RECORDS) {
            if (archiveScope.showingEntries() || !(item.object instanceof ArchiveDestination destination)
                    || destination.owner() != archiveOwner
                    || !isArchiveOwnerCurrent(destination.account(), destination.owner())) return;
            Long dialogId = destination.dialogId();
            if (dialogId == null) {
                if (item.id == ID_ALL_RECORDS) openEntries(null);
            } else if (item.id <= ID_FIRST_CHAT) {
                for (var message : messages) {
                    if (message.dialogId == dialogId) {
                        openEntries(dialogId);
                        break;
                    }
                }
            }
            return;
        }
        if (!archiveScope.showingEntries()) return;
        if (item.id == ID_FILTER) {
            if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return; }
            showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getContext()).setItems(filters(), (d,index) -> {
                if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return; }
                filter = index;
                listView.adapter.update(true);
            }).create());
            return;
        }
        if (item.id == ID_PERIOD) {
            if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return; }
            showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getContext())
                    .setItems(periods(), (d, index) -> {
                        if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return; }
                        if (index == 4) { listView.post(this::chooseDateRange); return; }
                        period = index;
                        customStartSeconds = customEndSeconds = 0;
                        listView.adapter.update(true);
                    }).create());
            return;
        }
        if (item.id == ID_CLEAR) {
            if (!archiveScope.canClear(query, filter, period)
                    || !isArchiveOwnerCurrent(currentAccount, archiveOwner)) return;
            final int account = currentAccount;
            final long owner = archiveOwner;
            new org.telegram.ui.ActionBar.AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(YumiLocale.getString(R.string.YumiDeletedClearArchive))
                    .setMessage(YumiLocale.getString(R.string.YumiDeletedClearConfirm))
                    .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                    .setPositiveButton(YumiLocale.getString(R.string.Clear), (dialog, which) -> {
                        if (!isArchiveOwnerCurrent(account, owner)) { loadArchive(); return; }
                        if (!archiveScope.canClear(query, filter, period)) return;
                        getMessagesStorage().clearDeletedMessageArchive(this::loadArchive);
                    }).show();
            return;
        }
        if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return; }
        int index = item.id - 1;
        if (index < 0 || index >= messages.size()) return;
        YumiStorage.DeletedMessage message = messages.get(index);
        if (!archiveScope.includes(message.dialogId)) return;
        Bundle args = new Bundle();
        if (DialogObject.isEncryptedDialog(message.dialogId)) args.putInt("enc_id", DialogObject.getEncryptedChatId(message.dialogId));
        else if (message.dialogId < 0) args.putLong("chat_id", -message.dialogId);
        else args.putLong("user_id", message.dialogId);
        args.putInt("message_id", message.messageId);
        presentFragment(new ChatActivity(args));
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        int index = item.id - 1;
        if (index < 0 || index >= messages.size()) return false;
        if (!isArchiveOwnerCurrent(currentAccount, archiveOwner)) { loadArchive(); return true; }
        var selected = messages.get(index);
        if (!archiveScope.includes(selected.dialogId)) return false;
        final int account = currentAccount;
        final long owner = archiveOwner;
        String preview = !selected.text.isEmpty() ? selected.text
                : !selected.fileName.isEmpty() ? selected.fileName
                : selected.kind >= 0 && selected.kind < filters().length ? filters()[selected.kind]
                : YumiLocale.getString(R.string.YumiDeletedMediaPlaceholder);
        if (selected.bytes > 0) preview += "\n" + AndroidUtilities.formatFileSize(selected.bytes);
        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getContext())
                .setTitle(YumiLocale.getString(R.string.YumiArchiveRemove))
                .setMessage(preview)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Delete), (dialog, which) -> {
                    if (!isArchiveOwnerCurrent(account, owner)) { loadArchive(); return; }
                    getMessagesStorage().clearDeletedMessageArchive(selected, this::loadArchive);
                }).create());
        return true;
    }

    private void loadArchive() {
        final int generation = ++archiveLoadGeneration;
        final int account = currentAccount;
        if (account != org.telegram.messenger.UserConfig.selectedAccount) {
            archiveOwner = 0;
            messages.clear();
            loading = false;
            if (listView != null && listView.adapter != null) listView.adapter.update(true);
            return;
        }
        final long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        if (archiveOwner != owner) returnToChats();
        loading = true;
        messages.clear();
        archiveOwner = owner;
        if (listView != null) listView.adapter.update(true);
        final org.telegram.messenger.MessagesStorage storage = getMessagesStorage();
        storage.cleanupDeletedMessageArchive();
        storage.getStorageQueue().postRunnable(() -> {
            ArrayList<YumiStorage.DeletedMessage> result = YumiStorage.loadDeletedMessages(storage.getDatabase());
            AndroidUtilities.runOnUIThread(() -> {
                if (listView == null || generation != archiveLoadGeneration || account != currentAccount) return;
                if (account != org.telegram.messenger.UserConfig.selectedAccount) {
                    archiveOwner = 0;
                    messages.clear();
                    loading = false;
                    listView.adapter.update(true);
                    return;
                }
                if (owner != org.telegram.messenger.UserConfig.getInstance(account).getClientUserId()) {
                    loadArchive();
                    return;
                }
                messages.clear();
                messages.addAll(result);
                loading = false;
                listView.adapter.update(true);
            });
        });
    }

    private boolean isArchiveOwnerCurrent(int account, long owner) {
        return account >= 0 && account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && account == currentAccount && account == org.telegram.messenger.UserConfig.selectedAccount && owner != 0
                && owner == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (currentAccount != org.telegram.messenger.UserConfig.selectedAccount) {
            archiveLoadGeneration++;
            returnToChats();
            archiveOwner = 0;
            messages.clear();
            loading = false;
            if (listView != null && listView.adapter != null) listView.adapter.update(true);
        } else if (archiveOwner == 0
                || archiveOwner != org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId()) {
            loadArchive();
        }
    }
}
