package org.telegram.ui.music;

import android.content.SharedPreferences;
import android.text.TextUtils;
import org.telegram.messenger.*;
import org.telegram.tgnet.TLRPC;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MusicLibraryController {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    final int account;
    final long user;
    final SharedPreferences prefs;

    public MusicLibraryController(int account) {
        this.account = account;
        user = UserConfig.getInstance(account).getClientUserId();
        prefs = ApplicationLoader.applicationContext.getSharedPreferences("yumi_music_" + account + "_" + user, 0);
    }

    public static void clear(int account) {
        MusicLibraryController lib = new MusicLibraryController(account);
        lib.prefs.edit().clear().apply();
        String prefix = "music_" + account + "_" + lib.user + "_";
        IO.execute(() -> {
            java.io.File[] files = ApplicationLoader.applicationContext.getFilesDir().listFiles(
                    (dir, name) -> name.startsWith(prefix));
            if (files != null) for (java.io.File file : files) file.delete();
        });
    }

    public static boolean online(MessageObject m) {
        return !DialogObject.isEncryptedDialog(m.getDialogId()) &&
            new MusicLibraryController(m.currentAccount).prefs.getBoolean("online", true);
    }

    static String key(MessageObject m) {
        return m.getDialogId() + ":" + m.getId() + ":" + m.getDocument().id;
    }

    public static boolean allowed(MessageObject m) {
        return m != null && m.isMusic() && m.getDocument() != null && m.getId() > 0 &&
            !m.scheduled && !DialogObject.isEncryptedDialog(m.getDialogId()) && !m.messageOwner.noforwards
            && !MessagesController.getInstance(m.currentAccount).isPeerNoForwards(m.getDialogId());
    }

    public static void played(MessageObject m, String album) {
        if (!allowed(m)) return;
        MusicLibraryController library = new MusicLibraryController(m.currentAccount);
        library.add("recent", m);
        if (!TextUtils.isEmpty(album)) library.prefs.edit().putString("album/" + key(m), album).apply();
    }

    ArrayList<String> ids(String name) {
        ArrayList<String> result = new ArrayList<>();
        String saved = prefs.getString(name, "");
        if (!saved.isEmpty()) Collections.addAll(result, saved.split(","));
        return result;
    }

    void save(String name, List<String> values) {
        prefs.edit().putString(name, TextUtils.join(",", values)).apply();
    }

    public boolean add(String name, MessageObject m) {
        if (!allowed(m) || account != m.currentAccount) return false;
        ArrayList<String> values = ids(name);
        values.remove(key(m));
        values.add(0, key(m));
        if ("recent".equals(name) && values.size() > 200) values.remove(values.size()-1);
        save(name, values);
        return true;
    }

    void remove(String name, MessageObject m) {
        ArrayList<String> values = ids(name);
        values.remove(key(m));
        save(name, values);
    }

    interface Callback { void loaded(ArrayList<MessageObject> songs); }

    void load(String name, Callback callback) {
        LinkedHashSet<String> refs = new LinkedHashSet<>();
        if (name == null) {
            refs.addAll(ids("recent"));
            refs.addAll(ids("saved"));
            refs.addAll(ids("favorites"));
            for (String k : prefs.getAll().keySet()) if (k.startsWith("list/")) refs.addAll(ids(k));
        } else refs.addAll(ids(name));
        // getMessage posts to Telegram's storage queue and blocks its caller.
        IO.execute(() -> {
            ArrayList<MessageObject> result = new ArrayList<>();
            for (String ref : refs) {
                if (user != UserConfig.getInstance(account).getClientUserId()) return;
                String[] parts = ref.split(":");
                long dialog = Long.parseLong(parts[0]);
                TLRPC.Message raw = MessagesStorage.getInstance(account).getMessage(dialog, Integer.parseInt(parts[1]));
                if (raw == null) continue;
                raw.dialog_id = dialog;
                MessageObject m = new MessageObject(account, raw, false, false);
                if (!allowed(m) || !key(m).equals(ref)) continue;
                m.mediaExists = FileLoader.getInstance(account).getPathToMessage(raw).isFile()
                        || !TextUtils.isEmpty(raw.attachPath) && new java.io.File(raw.attachPath).isFile();
                result.add(m);
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (user == UserConfig.getInstance(account).getClientUserId()) callback.loaded(result);
            });
        });
    }
}
