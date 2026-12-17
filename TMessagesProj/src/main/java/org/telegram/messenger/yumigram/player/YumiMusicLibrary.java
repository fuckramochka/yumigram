package org.telegram.messenger.yumigram.player;

import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.AtomicFile;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Account-local favorites. Only audio document metadata is stored, never message text. */
public final class YumiMusicLibrary {
    private static final String REFERENCES = "favorites";
    private static final int MAX_TRACKS = 100;
    private static final int MAX_DOCUMENT_BYTES = 128 * 1024;
    private static final FavoriteWriteQueue favoriteWrites = new FavoriteWriteQueue();
    private static final Set<Runnable> listeners = new HashSet<>();

    private YumiMusicLibrary() {}

    public static synchronized void listen(Runnable listener) {
        if (listener != null) listeners.add(listener);
    }

    public static synchronized void unlisten(Runnable listener) {
        listeners.remove(listener);
    }

    private static void notifyChanged() {
        final Runnable[] snapshot;
        synchronized (YumiMusicLibrary.class) { snapshot = listeners.toArray(new Runnable[0]); }
        AndroidUtilities.runOnUIThread(() -> {
            for (Runnable listener : snapshot) {
                synchronized (YumiMusicLibrary.class) {
                    if (!listeners.contains(listener)) continue;
                }
                try {
                    listener.run();
                } catch (RuntimeException | LinkageError error) {
                    org.telegram.messenger.FileLog.e("Yumi music listener failed", error);
                }
            }
        });
    }

    private static File directory(int account, long owner) {
        return account == UserConfig.selectedAccount ? ownerDirectory(account, owner) : null;
    }

    // Previously accepted writes may finish for the same owner after switching
    // the foreground account, but cannot touch a reused account slot.
    private static File ownerDirectory(int account, long owner) {
        if (ApplicationLoader.applicationContext == null || account < 0
                || account >= UserConfig.MAX_ACCOUNT_COUNT || owner == 0
                || UserConfig.getInstance(account).getClientUserId() != owner) return null;
        return new File(new File(ApplicationLoader.applicationContext.getFilesDir(), "yumi_music_favorites"),
                Long.toString(owner));
    }

    private static File file(File directory, long documentId) {
        return new File(directory, documentId + ".tl");
    }

    private static File orderFile(File directory) {
        return new File(directory, "order.txt");
    }

    private static SharedPreferences referencePrefs(int account, long owner) {
        return ApplicationLoader.applicationContext.getSharedPreferences("yumi_music_" + account + "_" + owner, 0);
    }

    private static ArrayList<String> readReferences(SharedPreferences prefs) {
        String saved = prefs.getString(REFERENCES, "");
        ArrayList<String> refs = new ArrayList<>();
        if (saved != null && !saved.isEmpty()) refs.addAll(Arrays.asList(saved.split(",")));
        return refs;
    }

    /** The message-reference index is shared with both players; there is no per-player favorite cache. */
    public static ArrayList<String> favoriteMessageRefs(int account, long owner) {
        if (ownerDirectory(account, owner) == null) return new ArrayList<>();
        return readReferences(referencePrefs(account, owner));
    }

    public static Boolean pendingFavorite(int account, long owner, long documentId) {
        return directory(account, owner) == null || documentId <= 0 ? null
                : favoriteWrites.pending(new FavoriteWriteQueue.Key(owner, documentId));
    }

    public static boolean isFavorite(int account, long owner, long documentId) {
        File directory = directory(account, owner);
        if (directory == null || documentId <= 0) return false;
        Boolean pending = favoriteWrites.pending(new FavoriteWriteQueue.Key(owner, documentId));
        if (pending != null) return pending;
        return file(directory, documentId).isFile()
                || FavoriteReferences.contains(favoriteMessageRefs(account, owner), documentId);
    }

    /** The stock audio sheet applies the displayed intent off the UI thread. */
    public static void setFavorite(MessageObject message, long owner, boolean desired, Consumer<Boolean> completion) {
        enqueueFavorite(message, owner, desired, YumiMusicLibrary::postLibraryIo, () -> true, completion);
    }

    private static void postLibraryIo(Runnable job) {
        if (!Utilities.globalQueue.postRunnable(job)) {
            throw new RejectedExecutionException("Yumi favorites IO queue did not accept the write");
        }
    }

    /** Registers the intent before queuing disk I/O so another tap sees the latest request. */
    public static void enqueueFavorite(MessageObject message, long owner, boolean desired,
                                       Executor executor, BooleanSupplier currentLibrary) {
        enqueueFavorite(message, owner, desired, executor, currentLibrary, null);
    }

    private static void enqueueFavorite(MessageObject message, long owner, boolean desired, Executor executor,
                                        BooleanSupplier currentLibrary, Consumer<Boolean> completion) {
        TLRPC.Document document = eligibleDocument(message);
        if (document == null || directory(message.currentAccount, owner) == null) {
            if (completion != null) AndroidUtilities.runOnUIThread(() -> completion.accept(false));
            return;
        }
        int account = message.currentAccount;
        String reference = referenceFor(message, document.id);
        favoriteWrites.enqueue(executor, new FavoriteWriteQueue.Key(owner, document.id), desired,
                () -> currentLibrary.getAsBoolean() && ownerDirectory(account, owner) != null,
                () -> {
                    if (desired) {
                        TLRPC.Document latest = eligibleDocument(message);
                        if (latest == null || latest.id != document.id) return false;
                    }
                    return persistFavorite(account, owner, document.id, document, reference, desired);
                }, result -> deliverResult(account, owner, document.id, desired, result, completion));
    }

    private static void deliverResult(int account, long owner, long documentId, boolean desired,
                                      FavoriteWriteQueue.Result result, Consumer<Boolean> completion) {
        if (result == FavoriteWriteQueue.Result.SUPERSEDED) return;
        notifyChanged();
        if (completion == null) return;
        AndroidUtilities.runOnUIThread(() -> {
            if (directory(account, owner) == null) return;
            Boolean pending = pendingFavorite(account, owner, documentId);
            if (pending != null && pending != desired) return;
            completion.accept(result == FavoriteWriteQueue.Result.APPLIED);
        });
    }

    private static TLRPC.Document eligibleDocument(MessageObject message) {
        if (message == null || !message.isMusic() || message.messageOwner == null
                || message.messageOwner.noforwards || DialogObject.isEncryptedDialog(message.getDialogId())) return null;
        int account = message.currentAccount;
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return null;
        if (MessagesController.getInstance(account).isPeerNoForwards(message.getDialogId())) return null;
        TLRPC.Document document = message.getDocument();
        return document != null && document.id > 0 ? document : null;
    }

    private static String referenceFor(MessageObject message, long documentId) {
        return message.getId() > 0 && !message.scheduled
                ? message.getDialogId() + ":" + message.getId() + ":" + documentId : null;
    }

    private static boolean persistFavorite(int account, long owner, long documentId, TLRPC.Document document,
                                           String reference, boolean desired) {
        try {
            File directory = ownerDirectory(account, owner);
            if (directory == null) return false;
            boolean persisted = desired ? document != null && addFile(directory, document) : removeFile(directory, documentId);
            if (!persisted || ownerDirectory(account, owner) == null) return false;
            SharedPreferences prefs = referencePrefs(account, owner);
            ArrayList<String> before = readReferences(prefs);
            ArrayList<String> next = FavoriteReferences.withDesired(before, documentId, desired, reference);
            return next.equals(before) || prefs.edit().putString(REFERENCES, TextUtils.join(",", next)).commit();
        } catch (RuntimeException error) {
            org.telegram.messenger.FileLog.e("Yumi music favorite state could not be stored", error);
            return false;
        }
    }

    private static boolean addFile(File directory, TLRPC.Document document) {
        File target = file(directory, document.id);
        if (target.isFile()) return true;
        File[] current = directory.listFiles((dir, name) -> name.endsWith(".tl"));
        if ((current == null ? 0 : current.length) >= MAX_TRACKS) return false;
        SerializedData data = new SerializedData(document.getObjectSize());
        try {
            document.serializeToStream(data);
            byte[] bytes = data.toByteArray();
            if (bytes.length <= 4 || bytes.length > MAX_DOCUMENT_BYTES) return false;
            if (!directory.mkdirs() && !directory.isDirectory()) return false;
            AtomicFile atomic = new AtomicFile(target);
            FileOutputStream output = null;
            try {
                output = atomic.startWrite();
                output.write(bytes);
                atomic.finishWrite(output);
                return target.isFile() && target.length() == bytes.length;
            } catch (Exception error) {
                if (output != null) atomic.failWrite(output);
                org.telegram.messenger.FileLog.e("Yumi music favorite could not be saved", error);
                return false;
            }
        } catch (RuntimeException error) {
            org.telegram.messenger.FileLog.e("Yumi music favorite could not be serialized", error);
            return false;
        } finally {
            data.cleanup();
        }
    }

    public static boolean remove(int account, long owner, long documentId) {
        if (directory(account, owner) == null || documentId <= 0) return false;
        favoriteWrites.enqueue(YumiMusicLibrary::postLibraryIo, new FavoriteWriteQueue.Key(owner, documentId), false,
                () -> ownerDirectory(account, owner) != null,
                () -> persistFavorite(account, owner, documentId, null, null, false),
                result -> deliverResult(account, owner, documentId, false, result, null));
        return true;
    }

    private static boolean removeFile(File directory, long documentId) {
        File target = file(directory, documentId);
        try {
            new AtomicFile(target).delete();
            if (target.exists()) return false;
            if (orderFile(directory).isFile()) {
                ArrayList<Long> ids = new ArrayList<>(readSavedOrder(directory).keySet());
                ids.remove(Long.valueOf(documentId));
                saveIds(directory, ids);
            }
            return true;
        } catch (RuntimeException error) {
            org.telegram.messenger.FileLog.e("Yumi music favorite could not be removed", error);
            return false;
        }
    }

    /** Stores the visible drag order, scoped to the signed-in account owner. */
    public static boolean saveOrder(int account, long owner, List<MessageObject> messages) {
        ArrayList<Long> ids = new ArrayList<>();
        HashSet<Long> seen = new HashSet<>();
        if (messages != null) for (MessageObject message : messages) {
            TLRPC.Document document = message == null ? null : message.getDocument();
            if (document != null && document.id > 0 && seen.add(document.id)) ids.add(document.id);
        }
        return saveIds(account, owner, ids);
    }

    private static boolean saveIds(int account, long owner, ArrayList<Long> ids) {
        return favoriteWrites.withDisk(() -> {
            File directory = directory(account, owner);
            return directory != null && saveIds(directory, ids);
        });
    }

    private static boolean saveIds(File directory, ArrayList<Long> ids) {
        ids.removeIf(id -> id == null || id <= 0 || !file(directory, id).isFile());
        File target = orderFile(directory);
        AtomicFile atomic = new AtomicFile(target);
        FileOutputStream output = null;
        try {
            if (!directory.mkdirs() && !directory.isDirectory()) return false;
            output = atomic.startWrite();
            for (Long id : ids) {
                output.write(Long.toString(id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                output.write('\n');
            }
            atomic.finishWrite(output);
            return true;
        } catch (Exception error) {
            if (output != null) atomic.failWrite(output);
            org.telegram.messenger.FileLog.e("Yumi music favorite order could not be saved", error);
            return false;
        }
    }

    public static boolean saveDocumentOrder(int account, long owner, List<TLRPC.Document> documents) {
        ArrayList<Long> ids = new ArrayList<>();
        HashSet<Long> seen = new HashSet<>();
        if (documents != null) for (TLRPC.Document document : documents)
            if (document != null && document.id > 0 && seen.add(document.id)) ids.add(document.id);
        return saveIds(account, owner, ids);
    }

    private static java.util.LinkedHashMap<Long, Integer> readSavedOrder(File directory) {
        java.util.LinkedHashMap<Long, Integer> savedOrder = new java.util.LinkedHashMap<>();
        File savedOrderFile = orderFile(directory);
        if (savedOrderFile.isFile() && savedOrderFile.length() <= MAX_TRACKS * 24L) {
            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new AtomicFile(savedOrderFile).openRead(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                int index = 0;
                while ((line = reader.readLine()) != null && index < MAX_TRACKS) {
                    try {
                        long id = Long.parseLong(line.trim());
                        if (id > 0 && !savedOrder.containsKey(id)) savedOrder.put(id, index++);
                    } catch (NumberFormatException ignore) {}
                }
            } catch (Exception error) {
                org.telegram.messenger.FileLog.e("Yumi music favorite order could not be read", error);
            }
        }
        return savedOrder;
    }

    /** Loads valid documents newest-first and prunes malformed metadata files. */
    public static ArrayList<TLRPC.Document> load(int account, long owner) {
        return favoriteWrites.withDisk(() -> loadFromDisk(account, owner));
    }

    private static ArrayList<TLRPC.Document> loadFromDisk(int account, long owner) {
        ArrayList<TLRPC.Document> result = new ArrayList<>();
        File directory = directory(account, owner);
        if (directory == null || !directory.isDirectory()) return result;
        File[] files = directory.listFiles((dir, name) -> name.endsWith(".tl"));
        if (files == null) return result;
        HashMap<Long, Integer> savedOrder = readSavedOrder(directory);
        Arrays.sort(files, (left, right) -> {
            long leftId = parseDocumentId(left.getName()), rightId = parseDocumentId(right.getName());
            Integer leftOrder = savedOrder.get(leftId), rightOrder = savedOrder.get(rightId);
            if (leftOrder == null && rightOrder != null) return -1;
            if (leftOrder != null && rightOrder == null) return 1;
            if (leftOrder != null) return Integer.compare(leftOrder, rightOrder);
            return Long.compare(right.lastModified(), left.lastModified());
        });
        for (File file : files) {
            if (result.size() >= MAX_TRACKS) { file.delete(); continue; }
            if (!file.isFile() || file.length() <= 4 || file.length() > MAX_DOCUMENT_BYTES) {
                file.delete();
                continue;
            }
            AtomicFile atomic = new AtomicFile(file);
            try (FileInputStream input = atomic.openRead()) {
                byte[] bytes = new byte[(int) file.length()];
                int offset = 0;
                while (offset < bytes.length) {
                    int count = input.read(bytes, offset, bytes.length - offset);
                    if (count < 0) break;
                    offset += count;
                }
                if (offset != bytes.length) throw new java.io.IOException("Incomplete favorite metadata");
                SerializedData data = new SerializedData(bytes);
                try {
                    TLRPC.Document document = TLRPC.Document.TLdeserialize(data, data.readInt32(true), true);
                    if (document == null || document.id <= 0 || !hasAudioAttribute(document)) {
                        file.delete();
                    } else {
                        result.add(document);
                    }
                } finally {
                    data.cleanup();
                }
            } catch (Exception error) {
                file.delete();
                org.telegram.messenger.FileLog.e("Yumi music favorite metadata was discarded", error);
            }
        }
        return result;
    }

    private static long parseDocumentId(String name) {
        try { return Long.parseLong(name.substring(0, name.length() - 3)); }
        catch (Exception ignore) { return 0; }
    }

    public static ArrayList<MessageObject> messages(int account, long owner) {
        ArrayList<MessageObject> result = new ArrayList<>();
        if (directory(account, owner) == null) return result;
        long dialog = owner;
        for (TLRPC.Document document : load(account, owner)) {
            if (!isFavorite(account, owner, document.id)) continue;
            TLRPC.TL_message message = new TLRPC.TL_message();
            message.id = SharedConfig.getLastLocalId();
            message.date = (int) (System.currentTimeMillis() / 1000L);
            message.out = true;
            message.peer_id = MessagesController.getInstance(account).getPeer(dialog);
            message.from_id = MessagesController.getInstance(account).getPeer(dialog);
            message.media = new TLRPC.TL_messageMediaDocument();
            message.media.document = document;
            MessageObject object = new MessageObject(account, message, false, false);
            object.checkMediaExistance();
            result.add(object);
        }
        return result;
    }

    private static boolean hasAudioAttribute(TLRPC.Document document) {
        if (document.attributes == null) return false;
        for (TLRPC.DocumentAttribute attribute : document.attributes)
            if (attribute instanceof TLRPC.TL_documentAttributeAudio
                    && !((TLRPC.TL_documentAttributeAudio) attribute).voice) return true;
        return false;
    }
}
