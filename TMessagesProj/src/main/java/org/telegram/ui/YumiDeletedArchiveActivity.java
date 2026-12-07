package org.telegram.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.yumigram.storage.YumiStorage;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class YumiDeletedArchiveActivity extends UniversalFragment {
    private static final int ID_CLEAR = -1;
    private final ArrayList<YumiStorage.DeletedMessage> messages = new ArrayList<>();
    private boolean loading = true;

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
        loadArchive();
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (loading) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.Loading)));
            return;
        }
        if (messages.isEmpty()) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiDeletedArchiveEmpty)));
            return;
        }
        items.add(UItem.asButton(ID_CLEAR, R.drawable.msg_delete, YumiLocale.getString(R.string.YumiDeletedClearArchive)));
        items.add(UItem.asShadow(YumiLocale.formatString("YumiDeletedRetentionInfo", R.string.YumiDeletedRetentionInfo)));
        for (int i = 0; i < messages.size(); i++) {
            YumiStorage.DeletedMessage message = messages.get(i);
            String body = message.text == null || message.text.isEmpty() ? YumiLocale.getString(message.hasMedia ? R.string.YumiDeletedMediaPlaceholder : R.string.Message) : message.text;
            if (body.length() > 120) body = body.substring(0, 117) + "…";
            String peer = "" + message.dialogId;
            if (DialogObject.isChatDialog(message.dialogId)) {
                TLRPC.Chat chat = getMessagesController().getChat(-message.dialogId);
                if (chat != null) peer = chat.title;
            } else {
                TLRPC.User user = getMessagesController().getUser(message.dialogId);
                if (user != null) peer = org.telegram.messenger.UserObject.getUserName(user);
            }
            String deletedAt = LocaleController.getInstance().getFormatterStats().format(message.deletedDate * 1000L);
            items.add(UItem.asButton(i + 1, R.drawable.msg_delete, "🗑 " + body, peer + " · " + deletedAt));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_CLEAR) {
            new org.telegram.ui.ActionBar.AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(YumiLocale.getString(R.string.YumiDeletedClearArchive))
                    .setMessage(YumiLocale.getString(R.string.YumiDeletedClearConfirm))
                    .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                    .setPositiveButton(YumiLocale.getString(R.string.Clear), (dialog, which) -> {
                        getMessagesStorage().clearDeletedMessageArchive(this::loadArchive);
                    }).show();
            return;
        }
        int index = item.id - 1;
        if (index < 0 || index >= messages.size()) return;
        YumiStorage.DeletedMessage message = messages.get(index);
        Bundle args = new Bundle();
        if (message.dialogId < 0) args.putLong("chat_id", -message.dialogId);
        else args.putLong("user_id", message.dialogId);
        args.putInt("message_id", message.messageId);
        presentFragment(new ChatActivity(args));
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void loadArchive() {
        getMessagesStorage().cleanupDeletedMessageArchive();
        getMessagesStorage().getStorageQueue().postRunnable(() -> {
            ArrayList<YumiStorage.DeletedMessage> result = YumiStorage.loadDeletedMessages(getMessagesStorage().getDatabase());
            AndroidUtilities.runOnUIThread(() -> {
                if (listView == null) return;
                messages.clear();
                messages.addAll(result);
                loading = false;
                listView.adapter.update(true);
            });
        });
    }
}
