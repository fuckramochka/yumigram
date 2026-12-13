package org.telegram.messenger.yumigram.storage;

import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.DialogObject;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Storage manager for Yumigram (Юмиграм) persistent features like Anti-Delete.
 */
public class YumiStorage {

    public static final class DeletedMessage {
        public final long dialogId;
        public final int messageId;
        public final int deletedDate;
        public final String text;
        public final String fileName;
        public final boolean hasMedia;
        public final long sender, bytes;
        public final int kind;

        public DeletedMessage(long dialogId, int messageId, int deletedDate, String text, String fileName,
                              boolean hasMedia, long sender, long bytes, int kind) {
            this.sender = sender;
            this.bytes = bytes;
            this.kind = kind;
            this.dialogId = dialogId;
            this.messageId = messageId;
            this.deletedDate = deletedDate;
            this.text = text;
            this.fileName = fileName;
            this.hasMedia = hasMedia;
        }
    }

    private static final String TAG = "YumiStorage";
    private static final java.util.Map<Integer, Set<String>> deletedCache = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Initializes Yumigram custom tables inside the existing SQLite database.
     */
    public static void initDatabase(SQLiteDatabase database, int account) {
        if (database == null) return;
        try {
            database.executeFast("CREATE TABLE IF NOT EXISTS yumi_deleted_messages(mid INTEGER, uid INTEGER, deleted_date INTEGER, PRIMARY KEY(mid, uid))").stepThis().dispose();
            database.executeFast("CREATE TABLE IF NOT EXISTS yumi_ai_conversations(id TEXT PRIMARY KEY, title TEXT NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, preview TEXT NOT NULL DEFAULT '')").stepThis().dispose();
            database.executeFast("CREATE INDEX IF NOT EXISTS yumi_ai_conversations_updated ON yumi_ai_conversations(updated_at DESC)").stepThis().dispose();
            database.executeFast("CREATE TABLE IF NOT EXISTS yumi_ai_messages(id TEXT PRIMARY KEY, conversation_id TEXT NOT NULL, role INTEGER NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL, attachment_name TEXT, attachment_mime TEXT)").stepThis().dispose();
            database.executeFast("CREATE INDEX IF NOT EXISTS yumi_ai_messages_conversation ON yumi_ai_messages(conversation_id, created_at)").stepThis().dispose();
            database.executeFast("CREATE TABLE IF NOT EXISTS yumi_ai_meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)").stepThis().dispose();
            database.executeFast("DELETE FROM yumi_deleted_messages WHERE NOT EXISTS (SELECT 1 FROM messages_v2 m WHERE m.uid = yumi_deleted_messages.uid AND m.mid = yumi_deleted_messages.mid)").stepThis().dispose();
            reloadCache(database, account);
        } catch (Exception e) {
            FileLog.e(TAG, e);
        }
    }

    /**
     * Marks a message as deleted by the other party without purging its contents.
     */
    public static void saveDeletedMessage(SQLiteDatabase database, int account, long uid, int mid) {
        if (database == null) return;
        try {
            long now = System.currentTimeMillis() / 1000;
            database.executeFast(String.format(Locale.US, "INSERT OR REPLACE INTO yumi_deleted_messages VALUES(%d, %d, %d)", mid, uid, now)).stepThis().dispose();
            cacheForAccount(account).add(buildKey(uid, mid));
        } catch (Exception e) {
            FileLog.e(TAG, e);
        }
    }

    /**
     * Checks whether a message was flagged as deleted.
     */
    public static boolean isDeleted(int account, long uid, int mid) {
        return cacheForAccount(account).contains(buildKey(uid, mid));
    }

    /** Removes the local deletion marker when a message is no longer retained. */
    public static void removeDeletedMessage(SQLiteDatabase database, int account, long uid, int mid) {
        if (database == null) return;
        try {
            database.executeFast(String.format(Locale.US, "DELETE FROM yumi_deleted_messages WHERE mid = %d AND uid = %d", mid, uid)).stepThis().dispose();
            cacheForAccount(account).remove(buildKey(uid, mid));
        } catch (Exception e) {
            FileLog.e(TAG, e);
        }
    }

    public static java.util.ArrayList<DeletedMessage> loadDeletedMessages(SQLiteDatabase database) {
        java.util.ArrayList<DeletedMessage> result = new java.util.ArrayList<>();
        if (database == null) return result;
        org.telegram.SQLite.SQLiteCursor cursor = null;
        try {
            cursor = database.queryFinalized("SELECT d.uid, d.mid, d.deleted_date, m.data, length(m.data) FROM yumi_deleted_messages d JOIN messages_v2 m ON m.uid = d.uid AND m.mid = d.mid ORDER BY d.deleted_date DESC");
            while (cursor.next()) {
                long uid = cursor.longValue(0);
                int mid = cursor.intValue(1);
                int date = cursor.intValue(2);
                NativeByteBuffer data = cursor.byteBufferValue(3);
                String text = "";
                String fileName = "";
                boolean hasMedia = false;
                int kind = 0;
                long sender = 0;
                if (data != null) {
                    try {
                        TLRPC.Message message = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                        if (message != null) {
                            if (message.from_id != null) sender = DialogObject.getPeerDialogId(message.from_id);
                            TLRPC.Document document = MessageObject.getDocument(message);
                            if (document != null) {
                                fileName = org.telegram.messenger.FileLoader.getDocumentFileName(document);
                                if (fileName == null) fileName = "";
                            }
                            kind = MessageObject.isPhoto(message) ? 1 : MessageObject.isVideoMessage(message) ? 2 :
                                    MessageObject.isVoiceMessage(message) ? 3 : MessageObject.getDocument(message) != null ? 4 : 0;
                            text = message.message == null ? "" : message.message;
                            hasMedia = message.media != null && !(message.media instanceof TLRPC.TL_messageMediaEmpty);
                        }
                    } finally {
                        data.reuse();
                    }
                }
                result.add(new DeletedMessage(uid, mid, date, text, fileName, hasMedia, sender, cursor.longValue(4), kind));
            }
        } catch (Exception e) {
            FileLog.e(TAG, e);
        } finally {
            if (cursor != null) cursor.dispose();
        }
        return result;
    }

    public static void removeExpired(SQLiteDatabase database, int account, int retentionDays) {
        if (database == null) return;
        long cutoff = System.currentTimeMillis() / 1000L - Math.max(1, retentionDays) * 86400L;
        try {
            String affected = "SELECT uid FROM yumi_deleted_messages WHERE deleted_date < " + cutoff;
            deleteRelatedRows(database, " AND d.deleted_date < " + cutoff);
            database.executeFast("UPDATE media_counts_v2 SET old = 1 WHERE uid IN (" + affected + ")").stepThis().dispose();
            database.executeFast("UPDATE media_counts_topics SET old = 1 WHERE uid IN (" + affected + ")").stepThis().dispose();
            database.executeFast("DELETE FROM messages_v2 WHERE EXISTS (SELECT 1 FROM yumi_deleted_messages d WHERE d.uid = messages_v2.uid AND d.mid = messages_v2.mid AND d.deleted_date < " + cutoff + ")").stepThis().dispose();
            StringBuilder update = new StringBuilder("UPDATE dialogs SET ");
            for (String[] column : new String[][]{{"last_mid","mid"},{"last_mid_group","group_id"},{"date","date"}}) {
                if (!column[0].equals("last_mid")) update.append(", ");
                update.append(column[0]).append(" = COALESCE((SELECT ").append(column[1])
                        .append(" FROM messages_v2 m WHERE m.uid = dialogs.did ORDER BY m.date DESC, m.mid DESC LIMIT 1), 0)");
            }
            database.executeFast(update + " WHERE did IN (" + affected + ")").stepThis().dispose();
            database.executeFast("DELETE FROM yumi_deleted_messages WHERE deleted_date < " + cutoff).stepThis().dispose();
            reloadCache(database, account);
        } catch (Exception e) {
            FileLog.e(TAG, e);
        }
    }

    public static void clearArchive(SQLiteDatabase database, int account) {
        clearArchive(database, account, null);
    }

    public static void clearArchive(SQLiteDatabase database, int account, DeletedMessage selected) {
        if (database == null) return;
        String where = selected == null ? "" : " AND d.uid = " + selected.dialogId + " AND d.mid = " +
                selected.messageId + " AND d.deleted_date = " + selected.deletedDate;
        String affected = "SELECT d.uid FROM yumi_deleted_messages d WHERE 1=1" + where;
        try {
            deleteRelatedRows(database, where);
            for (String table : new String[]{"media_counts_v2", "media_counts_topics"}) {
                database.executeFast("UPDATE " + table + " SET old = 1 WHERE uid IN (" + affected + ")").stepThis().dispose();
            }
            database.executeFast("DELETE FROM messages_v2 WHERE EXISTS (SELECT 1 FROM yumi_deleted_messages d WHERE d.uid = messages_v2.uid AND d.mid = messages_v2.mid" + where + ")").stepThis().dispose();
            StringBuilder update = new StringBuilder("UPDATE dialogs SET ");
            for (String[] column : new String[][]{{"last_mid","mid"},{"last_mid_group","group_id"},{"date","date"}}) {
                if (!column[0].equals("last_mid")) update.append(", ");
                update.append(column[0]).append(" = COALESCE((SELECT ").append(column[1])
                        .append(" FROM messages_v2 m WHERE m.uid = dialogs.did ORDER BY m.date DESC, m.mid DESC LIMIT 1), 0)");
            }
            database.executeFast(update + " WHERE did IN (" + affected + ")").stepThis().dispose();
            database.executeFast("DELETE FROM yumi_deleted_messages WHERE 1=1" + where.replace("d.", "")).stepThis().dispose();
            if (selected == null) cacheForAccount(account).clear();
            else reloadCache(database, account);
        } catch (Exception e) {
            FileLog.e(TAG, e);
        }
    }

    public static void clearDialog(SQLiteDatabase database, int account, long uid) {
        if (database == null) return;
        try {
            database.executeFast("DELETE FROM yumi_deleted_messages WHERE uid = " + uid).stepThis().dispose();
            Set<String> cache = cacheForAccount(account);
            synchronized (cache) {
                cache.removeIf(key -> key.startsWith(uid + "_"));
            }
        } catch (Exception e) {
            FileLog.e(TAG, e);
        }
    }

    private static String buildKey(long uid, int mid) {
        return uid + "_" + mid;
    }

    private static Set<String> cacheForAccount(int account) {
        return deletedCache.computeIfAbsent(account, key -> Collections.synchronizedSet(new HashSet<>()));
    }

    public static void reloadCache(SQLiteDatabase database, int account) {
        if (database == null) return;
        Set<String> accountCache = Collections.synchronizedSet(new HashSet<>());
        org.telegram.SQLite.SQLiteCursor cursor = null;
        try {
            cursor = database.queryFinalized("SELECT uid, mid FROM yumi_deleted_messages");
            while (cursor.next()) accountCache.add(buildKey(cursor.longValue(0), cursor.intValue(1)));
            deletedCache.put(account, accountCache);
        } catch (Exception e) {
            FileLog.e(TAG, e);
        } finally {
            if (cursor != null) cursor.dispose();
        }
    }

    private static void deleteRelatedRows(SQLiteDatabase database, String markerCondition) {
        String match = "EXISTS (SELECT 1 FROM yumi_deleted_messages d WHERE d.uid = {table}.uid AND d.mid = {table}.mid" + markerCondition + ")";
        String[] tables = {"messages_topics", "media_v4", "polls_v2", "widget_state", "widget_heights", "bot_keyboard", "bot_keyboard_topics"};
        for (String table : tables) {
            try {
                database.executeFast("DELETE FROM " + table + " WHERE " + match.replace("{table}", table)).stepThis().dispose();
            } catch (Exception e) {
                FileLog.e(TAG, e);
            }
        }
    }
}
