package org.telegram.ui.music;

import android.content.SharedPreferences;
import android.text.TextUtils;
import org.telegram.messenger.*;
import org.telegram.messenger.yumigram.player.YumiMusicLibrary;
import org.telegram.tgnet.TLRPC;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MusicLibraryController {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final MusicLibraryController[] INSTANCES = new MusicLibraryController[UserConfig.MAX_ACCOUNT_COUNT];

    final int account;
    final long user;
    final SharedPreferences prefs;

    private final ConcurrentHashMap<String, ArrayList<String>> idCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, MessageObject> messageCache = new ConcurrentHashMap<>();

    public static synchronized MusicLibraryController getInstance(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            return new MusicLibraryController(Math.max(0, account));
        }
        long clientUserId = UserConfig.getInstance(account).getClientUserId();
        MusicLibraryController existing = INSTANCES[account];
        if (existing != null && existing.user == clientUserId) {
            return existing;
        }
        MusicLibraryController created = new MusicLibraryController(account);
        INSTANCES[account] = created;
        return created;
    }

    public MusicLibraryController(int account) {
        this.account = account;
        this.user = UserConfig.getInstance(account).getClientUserId();
        this.prefs = ApplicationLoader.applicationContext.getSharedPreferences("yumi_music_" + account + "_" + user, 0);
    }

    public static synchronized void clear(int account) {
        MusicLibraryController lib = getInstance(account);
        lib.prefs.edit().clear().apply();
        lib.idCache.clear();
        lib.messageCache.clear();
        if (account >= 0 && account < INSTANCES.length) {
            INSTANCES[account] = null;
        }
        String prefix = "music_" + account + "_" + lib.user + "_";
        IO.execute(() -> {
            java.io.File[] files = ApplicationLoader.applicationContext.getFilesDir().listFiles(
                    (dir, name) -> name.startsWith(prefix));
            if (files != null) for (java.io.File file : files) file.delete();
        });
    }

    public static boolean online(MessageObject m) {
        return !DialogObject.isEncryptedDialog(m.getDialogId()) &&
                getInstance(m.currentAccount).prefs.getBoolean("online", true);
    }

    boolean canRequestOnlineLyrics(MessageObject m) {
        return LyricsRequestPolicy.permits(m.currentAccount == account,
                () -> isCurrent(this),
                () -> !DialogObject.isEncryptedDialog(m.getDialogId()) && prefs.getBoolean("online", true));
    }

    static String key(MessageObject m) {
        return m.getDialogId() + ":" + m.getId() + ":" + m.getDocument().id;
    }

    public static boolean allowed(MessageObject m) {
        return m != null && m.isMusic() && m.getDocument() != null && m.getId() > 0 &&
                !m.scheduled && !DialogObject.isEncryptedDialog(m.getDialogId()) && !m.messageOwner.noforwards
                && !MessagesController.getInstance(m.currentAccount).isPeerNoForwards(m.getDialogId());
    }

    private static synchronized boolean isCurrent(MusicLibraryController library) {
        int account = library.account;
        return account >= 0 && account < INSTANCES.length
                && MusicLibraryOwner.isCurrent(library.user, UserConfig.getInstance(account).getClientUserId(),
                library, INSTANCES[account]);
    }

    public static void played(MessageObject m, String album) {
        if (m == null || m.currentAccount < 0 || m.currentAccount >= INSTANCES.length || !allowed(m)) return;
        // Capture the instance now, not just the reusable account slot. A
        // delayed write for an old user must never load the new user's library.
        final MusicLibraryController library = getInstance(m.currentAccount);
        final String trackKey = key(m);
        IO.execute(() -> {
            synchronized (MusicLibraryController.class) {
                if (!isCurrent(library) || !library.add("recent", m)) return;
                if (!TextUtils.isEmpty(album)) {
                    library.prefs.edit().putString("album/" + trackKey, album).apply();
                }
            }
        });
    }

    long customCoverStamp(String trackKey) {
        return prefs.getLong("cover/" + trackKey, 0L);
    }

    void setCustomCoverStamp(String trackKey, long stamp) {
        prefs.edit().putLong("cover/" + trackKey, stamp).apply();
    }

    long lyricsOffset(String trackKey) {
        return prefs.getLong("lrc_offset/" + trackKey, 0L);
    }

    void setLyricsOffset(String trackKey, long offsetMs) {
        if (offsetMs == 0L) {
            prefs.edit().remove("lrc_offset/" + trackKey).apply();
        } else {
            prefs.edit().putLong("lrc_offset/" + trackKey, offsetMs).apply();
        }
    }

    boolean isFavorite(MessageObject song) {
        return song != null && song.currentAccount == account && song.getDocument() != null
                && YumiMusicLibrary.isFavorite(account, user, song.getDocument().id);
    }

    boolean toggleFavorite(MessageObject song) {
        if (!isCurrent(this) || !allowed(song) || account != song.currentAccount
                || account != UserConfig.selectedAccount || song.getDocument().id <= 0) return false;
        boolean desired = !isFavorite(song);
        if (desired) messageCache.put(key(song), song);
        YumiMusicLibrary.enqueueFavorite(song, user, desired, IO, () -> isCurrent(this));
        return desired;
    }

    ArrayList<String> ids(String name) {
        if ("favorites".equals(name)) return YumiMusicLibrary.favoriteMessageRefs(account, user);
        ArrayList<String> cached = idCache.get(name);
        if (cached != null) {
            return new ArrayList<>(cached);
        }
        ArrayList<String> result = new ArrayList<>();
        String saved = prefs.getString(name, "");
        if (!saved.isEmpty()) Collections.addAll(result, saved.split(","));
        idCache.put(name, new ArrayList<>(result));
        return result;
    }

    void save(String name, List<String> values) {
        ArrayList<String> copy = new ArrayList<>(values);
        idCache.put(name, copy);
        prefs.edit().putString(name, TextUtils.join(",", copy)).apply();
    }

    public boolean add(String name, MessageObject m) {
        if (!allowed(m) || account != m.currentAccount) return false;
        String k = key(m);
        messageCache.put(k, m);
        ArrayList<String> values = ids(name);
        values.remove(k);
        values.add(0, k);
        if ("recent".equals(name) && values.size() > 200) values.remove(values.size() - 1);
        save(name, values);
        return true;
    }

    void remove(String name, MessageObject m) {
        ArrayList<String> values = ids(name);
        values.remove(key(m));
        save(name, values);
    }

    ArrayList<String> playlistNames() {
        ArrayList<String> names = new ArrayList<>();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("list/")) names.add(key.substring(5));
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    boolean renamePlaylist(String oldName, String newName) {
        if (TextUtils.isEmpty(oldName) || TextUtils.isEmpty(newName) || oldName.equals(newName)) return false;
        String oldKey = "list/" + oldName;
        String newKey = "list/" + newName;
        if (prefs.contains(newKey)) return false;
        ArrayList<String> items = ids(oldKey);
        save(newKey, items);
        idCache.remove(oldKey);
        prefs.edit().remove(oldKey).apply();
        return true;
    }

    void deletePlaylist(String name) {
        if (TextUtils.isEmpty(name)) return;
        String k = "list/" + name;
        idCache.remove(k);
        prefs.edit().remove(k).apply();
    }

    interface Callback { void loaded(ArrayList<MessageObject> songs); }

    void load(String name, Callback callback) {
        LinkedHashSet<String> refs = new LinkedHashSet<>();
        if (name == null) {
            refs.addAll(ids("recent"));
            refs.addAll(ids("saved"));
            refs.addAll(ids("favorites"));
            for (String k : prefs.getAll().keySet()) if (k.startsWith("list/")) refs.addAll(ids(k));
        } else {
            refs.addAll(ids(name));
        }

        final ArrayList<String> orderedRefs = new ArrayList<>(refs);
        final HashMap<Long, ArrayList<Integer>> missingByDialog = new HashMap<>();
        final HashMap<String, String> dialogMidToRef = new HashMap<>();

        for (String ref : orderedRefs) {
            if (messageCache.containsKey(ref)) continue;
            String[] parts = ref.split(":");
            if (parts.length < 3) continue;
            try {
                long dialog = Long.parseLong(parts[0]);
                int mid = Integer.parseInt(parts[1]);
                ArrayList<Integer> list = missingByDialog.get(dialog);
                if (list == null) {
                    list = new ArrayList<>();
                    missingByDialog.put(dialog, list);
                }
                list.add(mid);
                dialogMidToRef.put(dialog + ":" + mid, ref);
            } catch (NumberFormatException ignored) {}
        }

        if (!isCurrent(this)) return;
        final boolean favoritesOnly = "favorites".equals(name);
        final boolean readLocalFavorites = (favoritesOnly || name == null)
                && account == UserConfig.selectedAccount;
        if (missingByDialog.isEmpty()) {
            if (readLocalFavorites) {
                // Even a RAM hit can deserialize up to 100 separate local
                // documents. Never do that disk work on the player UI thread.
                MusicLibraryDelivery.collect(IO, AndroidUtilities::runOnUIThread,
                        () -> isCurrent(this), () -> assembleOrdered(orderedRefs, true, favoritesOnly), callback::loaded);
            } else {
                callback.loaded(assembleOrdered(orderedRefs, false, favoritesOnly));
            }
            return;
        }

        // Batch the storage lookup rather than doing an SQLite request per row.
        MessagesStorage.getInstance(account).getMessagesByDialogAndIds(missingByDialog, rawMap ->
                MusicLibraryDelivery.collect(IO, AndroidUtilities::runOnUIThread, () -> isCurrent(this), () -> {
                    FileLoader loader = FileLoader.getInstance(account);
                    for (Map.Entry<String, TLRPC.Message> entry : rawMap.entrySet()) {
                        String expectedRef = dialogMidToRef.get(entry.getKey());
                        TLRPC.Message raw = entry.getValue();
                        if (raw == null || expectedRef == null) continue;
                        MessageObject m = new MessageObject(account, raw, false, false);
                        if (!allowed(m) || !key(m).equals(expectedRef)) continue;
                        m.mediaExists = loader.getPathToMessage(raw).isFile()
                                || (!TextUtils.isEmpty(raw.attachPath) && new java.io.File(raw.attachPath).isFile());
                        messageCache.put(expectedRef, m);
                    }
                    return assembleOrdered(orderedRefs, readLocalFavorites, favoritesOnly);
                }, callback::loaded));
    }

    private ArrayList<MessageObject> assembleOrdered(ArrayList<String> orderedRefs, boolean includeYumiFavorites,
                                                      boolean favoritesOnly) {
        List<String> refs = favoritesOnly ? ids("favorites") : orderedRefs;
        ArrayList<MessageObject> result = new ArrayList<>(refs.size());
        HashSet<Long> seenDocs = new HashSet<>();
        for (String ref : refs) {
            MessageObject m = messageCache.get(ref);
            if (m != null && m.getDocument() != null) {
                if (favoritesOnly && Boolean.FALSE.equals(YumiMusicLibrary.pendingFavorite(account, user, m.getDocument().id))) {
                    continue;
                }
                seenDocs.add(m.getDocument().id);
                result.add(m);
            }
        }
        if (includeYumiFavorites && user != 0 && account == UserConfig.selectedAccount) {
            for (MessageObject fav : YumiMusicLibrary.messages(account, user)) {
                if (fav != null && fav.getDocument() != null && seenDocs.add(fav.getDocument().id)) {
                    result.add(fav);
                }
            }
        }
        return result;
    }
}
