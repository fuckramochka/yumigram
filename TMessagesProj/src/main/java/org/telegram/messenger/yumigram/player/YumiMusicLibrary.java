package org.telegram.messenger.yumigram.player;

import android.util.AtomicFile;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Account-local favorites. Only audio document metadata is stored, never message text. */
public final class YumiMusicLibrary {
    private static final int MAX_TRACKS = 100;
    private static final int MAX_DOCUMENT_BYTES = 128 * 1024;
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
            for (Runnable listener : snapshot) listener.run();
        });
    }

    private static File directory(int account, long owner) {
        if (ApplicationLoader.applicationContext == null || account < 0
                || account >= UserConfig.MAX_ACCOUNT_COUNT || owner == 0
                || account != UserConfig.selectedAccount
                || UserConfig.getInstance(account).getClientUserId() != owner) return null;
        return new File(new File(ApplicationLoader.applicationContext.getFilesDir(), "yumi_music_favorites"),
                Long.toString(owner));
    }

    private static File file(File directory, long documentId) {
        return new File(directory, documentId + ".tl");
    }

    public static boolean isFavorite(int account, long owner, long documentId) {
        File directory = directory(account, owner);
        return directory != null && documentId > 0 && file(directory, documentId).isFile();
    }

    /** Adds or removes a playable track; protected and secret messages are rejected. */
    public static boolean toggle(MessageObject message) {
        if (message == null || !message.isMusic() || message.messageOwner == null
                || message.messageOwner.noforwards || DialogObject.isEncryptedDialog(message.getDialogId())) return false;
        int account = message.currentAccount;
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || account != UserConfig.selectedAccount) return false;
        long owner = UserConfig.getInstance(account).getClientUserId();
        File directory = directory(account, owner);
        TLRPC.Document document = message.getDocument();
        if (directory == null || document == null || document.id <= 0) return false;
        File target = file(directory, document.id);
        if (target.isFile()) return remove(account, owner, document.id);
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
                notifyChanged();
                return true;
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
        File directory = directory(account, owner);
        if (directory == null || documentId <= 0) return false;
        File target = file(directory, documentId);
        if (!target.exists()) return true;
        try {
            new AtomicFile(target).delete();
            notifyChanged();
            return true;
        } catch (RuntimeException error) {
            org.telegram.messenger.FileLog.e("Yumi music favorite could not be removed", error);
            return false;
        }
    }

    /** Loads valid documents newest-first and prunes malformed metadata files. */
    public static ArrayList<TLRPC.Document> load(int account, long owner) {
        ArrayList<TLRPC.Document> result = new ArrayList<>();
        File directory = directory(account, owner);
        if (directory == null || !directory.isDirectory()) return result;
        File[] files = directory.listFiles((dir, name) -> name.endsWith(".tl"));
        if (files == null) return result;
        Arrays.sort(files, (left, right) -> Long.compare(right.lastModified(), left.lastModified()));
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

    public static ArrayList<MessageObject> messages(int account, long owner) {
        ArrayList<MessageObject> result = new ArrayList<>();
        if (directory(account, owner) == null) return result;
        long dialog = owner;
        for (TLRPC.Document document : load(account, owner)) {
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
