package org.telegram.messenger.yumigram.ai;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.SQLite.SQLiteException;
import org.telegram.SQLite.SQLitePreparedStatement;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.util.YumiLocale;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Account-scoped local persistence for the AI conversation list and transcript. */
public final class YumiAgentConversationStore {
    public static final int ROLE_USER = 0;
    public static final int ROLE_ASSISTANT = 1;
    private static final String TAG = "YumiAgentConversationStore";
    public static final String DEFAULT_TITLE = "__yumi_ai_new_chat__";
    private static final String LEGACY_CONVERSATION_ID = "legacy-import-v1";
    private static final String LEGACY_MIGRATION_KEY = "legacy_history_v1";
    private static final int MAX_INDEXED_SEARCH_IDS = 64;

    public static final class Conversation {
        public final String id;
        public final String title;
        public final long createdAt;
        public final long updatedAt;
        public final String preview;
        public final boolean pinned;

        public Conversation(String id, String title, long createdAt, long updatedAt, String preview, boolean pinned) {
            this.id = id;
            this.title = title;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
            this.preview = preview;
            this.pinned = pinned;
        }
    }

    public static final class AgentMessage {
        public final String id;
        public final String conversationId;
        public final int role;
        public final String content;
        public final long createdAt;
        public final String attachmentName;
        public final String attachmentMime;
        public final String sourceRefs;

        public AgentMessage(String id, String conversationId, int role, String content, long createdAt, String attachmentName, String attachmentMime, String sourceRefs) {
            this.id = id;
            this.conversationId = conversationId;
            this.role = role;
            this.content = content;
            this.createdAt = createdAt;
            this.attachmentName = attachmentName;
            this.attachmentMime = attachmentMime;
            this.sourceRefs = sourceRefs;
        }
    }

    public interface Callback<T> {
        void onResult(T value);
        void onError(String error);
    }

    private interface DatabaseAction<T> {
        T run(SQLiteDatabase database) throws Exception;
    }

    private YumiAgentConversationStore() {}

    public static void createConversation(int account, Callback<Conversation> callback) {
        String id = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        run(account, callback, database -> {
            execute(database, "INSERT INTO yumi_ai_conversations(id,title,created_at,updated_at,preview,pinned) VALUES(?,?,?,?,?,0)",
                    id, DEFAULT_TITLE, now, now, "");
            return new Conversation(id, DEFAULT_TITLE, now, now, "", false);
        });
    }

    public static void listConversations(int account, Callback<List<Conversation>> callback) {
        run(account, callback, database -> {
            ArrayList<Conversation> rows = new ArrayList<>();
            SQLiteCursor cursor = database.queryFinalized("SELECT id,title,created_at,updated_at,preview,pinned FROM yumi_ai_conversations ORDER BY pinned DESC,updated_at DESC");
            try {
                while (cursor.next()) rows.add(new Conversation(cursor.stringValue(0), cursor.stringValue(1), cursor.longValue(2), cursor.longValue(3), cursor.stringValue(4), cursor.intValue(5) != 0));
            } finally {
                cursor.dispose();
            }
            return rows;
        });
    }

    public static void searchConversations(int account, String query, Callback<List<Conversation>> callback) {
        String needle = query == null ? "" : query.trim();
        run(account, callback, database -> {
            ArrayList<Conversation> rows = new ArrayList<>();
            if (needle.isEmpty()) {
                SQLiteCursor cursor = database.queryFinalized(
                        "SELECT id,title,created_at,updated_at,preview,pinned FROM yumi_ai_conversations ORDER BY pinned DESC,updated_at DESC");
                try {
                    while (cursor.next()) rows.add(new Conversation(cursor.stringValue(0), cursor.stringValue(1),
                            cursor.longValue(2), cursor.longValue(3), cursor.stringValue(4), cursor.intValue(5) != 0));
                } finally {
                    cursor.dispose();
                }
                return rows;
            }

            String foldedNeedle = needle.toLowerCase(Locale.ROOT);
            HashSet<String> matches = new HashSet<>();
            HashSet<String> pending = new HashSet<>();
            SQLiteCursor cursor = database.queryFinalized(
                    "SELECT id,title,created_at,updated_at,preview,pinned FROM yumi_ai_conversations ORDER BY pinned DESC,updated_at DESC");
            try {
                while (cursor.next()) {
                    String id = cursor.stringValue(0);
                    String title = cursor.stringValue(1);
                    String preview = cursor.stringValue(4);
                    rows.add(new Conversation(id, title, cursor.longValue(2), cursor.longValue(3), preview, cursor.intValue(5) != 0));
                    if (containsFolded(title, foldedNeedle) || containsFolded(preview, foldedNeedle)) matches.add(id);
                    else pending.add(id);
                }
            } finally {
                cursor.dispose();
            }
            if (!pending.isEmpty()) {
                cursor = queryPendingConversationMessages(database, pending, rows.size());
                try {
                    while (cursor.next() && !pending.isEmpty()) {
                        String id = cursor.stringValue(0);
                        if (pending.contains(id) && containsFolded(cursor.stringValue(1), foldedNeedle)) {
                            matches.add(id);
                            pending.remove(id);
                        }
                    }
                } finally {
                    cursor.dispose();
                }
            }
            rows.removeIf(conversation -> !matches.contains(conversation.id));
            return rows;
        });
    }

    private static SQLiteCursor queryPendingConversationMessages(SQLiteDatabase database, HashSet<String> pending,
                                                                 int conversationCount) throws SQLiteException {
        String sql = "SELECT conversation_id,content FROM yumi_ai_messages";
        // The existing conversation_id index avoids scanning unrelated message rows when
        // only a small subset of conversations still needs a content search. Keep the
        // old scan for large/dense sets or malformed legacy null IDs. Match text only
        // in Java, so SQLite collation and LIKE escaping cannot change search semantics.
        int count = pending.size();
        if (count > 0 && count <= MAX_INDEXED_SEARCH_IDS && count <= conversationCount / 4 && !pending.contains(null)) {
            StringBuilder bounded = new StringBuilder(sql).append(" WHERE conversation_id IN (");
            for (int i = 0; i < count; i++) {
                if (i != 0) bounded.append(',');
                bounded.append('?');
            }
            bounded.append(')');
            try {
                return database.queryFinalized(bounded.toString(), pending.toArray(new Object[0]));
            } catch (SQLiteException e) {
                // Only an unusually low SQLite variable limit justifies the old query.
                // Preserve all other database errors and the existing callback path.
                if (e.getMessage() == null || !e.getMessage().contains("too many SQL variables")) throw e;
            }
        }
        return database.queryFinalized(sql);
    }

    private static boolean containsFolded(String value, String foldedNeedle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(foldedNeedle);
    }

    public static void loadMessages(int account, String conversationId, Callback<List<AgentMessage>> callback) {
        run(account, callback, database -> {
            ArrayList<AgentMessage> rows = new ArrayList<>();
            SQLiteCursor cursor = database.queryFinalized(
                    "SELECT id,conversation_id,role,content,created_at,attachment_name,attachment_mime,source_refs FROM yumi_ai_messages WHERE conversation_id=? ORDER BY created_at,id",
                    new Object[]{conversationId});
            try {
                while (cursor.next()) rows.add(new AgentMessage(cursor.stringValue(0), cursor.stringValue(1), cursor.intValue(2), cursor.stringValue(3), cursor.longValue(4), cursor.stringValue(5), cursor.stringValue(6), cursor.stringValue(7)));
            } finally {
                cursor.dispose();
            }
            return rows;
        });
    }

    public static void saveMessage(int account, String conversationId, String messageId, int role, String content, String attachmentName, String attachmentMime, String sourceRefs, Callback<Boolean> callback) {
        if (TextUtils.isEmpty(conversationId) || TextUtils.isEmpty(messageId) || TextUtils.isEmpty(content) || (role != ROLE_USER && role != ROLE_ASSISTANT)) {
            if (callback != null) callback.onError(YumiLocale.getString(R.string.YumiAiStoreMessageSaveFailed));
            return;
        }
        long now = System.currentTimeMillis();
        String id = messageId;
        String preview = truncateCodePoints(content.replace('\n', ' ').trim(), 96, 95);
        String titleCandidate = truncateCodePoints(content.replace('\n', ' ').trim(), 42, 41);
        final String shortPreview = preview;
        final String title = titleCandidate;
        run(account, callback, database -> {
            if (database.executeInt("SELECT 1 FROM yumi_ai_conversations WHERE id=?", conversationId) == null) {
                throw new IllegalStateException("Conversation no longer exists");
            }
            execute(database, "INSERT OR REPLACE INTO yumi_ai_messages(id,conversation_id,role,content,created_at,attachment_name,attachment_mime,source_refs) VALUES(?,?,?,?,?,?,?,?)",
                    id, conversationId, role, content, now, attachmentName, attachmentMime, sourceRefs);
            execute(database, "UPDATE yumi_ai_conversations SET title=CASE WHEN title=? AND ?=? THEN ? ELSE title END, updated_at=?, preview=? WHERE id=?",
                    DEFAULT_TITLE, role, ROLE_USER, title, now, shortPreview, conversationId);
            return true;
        });
    }

    public static void renameConversation(int account, String conversationId, String title, Callback<Boolean> callback) {
        if (TextUtils.isEmpty(conversationId) || TextUtils.isEmpty(title) || TextUtils.isEmpty(title.trim())) {
            if (callback != null) callback.onError(YumiLocale.getString(R.string.YumiAiConversationNameRequired));
            return;
        }
        String safeTitle = title.trim();
        safeTitle = truncateCodePoints(safeTitle, 80, 80);
        final String finalTitle = safeTitle;
        run(account, callback, database -> requireChanged(execute(database,
                "UPDATE yumi_ai_conversations SET title=?, updated_at=? WHERE id=?", finalTitle, System.currentTimeMillis(), conversationId)));
    }

    public static void setConversationPinned(int account, String conversationId, boolean pinned, Callback<Boolean> callback) {
        if (TextUtils.isEmpty(conversationId)) {
            if (callback != null) callback.onError(YumiLocale.getString(R.string.YumiAiPinChangeFailed));
            return;
        }
        run(account, callback, database -> requireChanged(execute(database,
                "UPDATE yumi_ai_conversations SET pinned=? WHERE id=?", pinned ? 1 : 0, conversationId)));
    }

    public static void deleteConversation(int account, String conversationId, Callback<Boolean> callback) {
        if (TextUtils.isEmpty(conversationId)) {
            if (callback != null) callback.onError(YumiLocale.getString(R.string.YumiAiStoreError));
            return;
        }
        run(account, callback, database -> {
            execute(database, "DELETE FROM yumi_ai_messages WHERE conversation_id=?", conversationId);
            return requireChanged(execute(database, "DELETE FROM yumi_ai_conversations WHERE id=?", conversationId));
        });
    }

    public static void clearConversation(int account, String conversationId, Callback<Boolean> callback) {
        if (TextUtils.isEmpty(conversationId)) {
            if (callback != null) callback.onError(YumiLocale.getString(R.string.YumiAiStoreError));
            return;
        }
        long now = System.currentTimeMillis();
        run(account, callback, database -> {
            execute(database, "DELETE FROM yumi_ai_messages WHERE conversation_id=?", conversationId);
            return requireChanged(execute(database,
                    "UPDATE yumi_ai_conversations SET preview='',updated_at=? WHERE id=?", now, conversationId));
        });
    }

    private static boolean requireChanged(int rows) {
        if (rows <= 0) throw new IllegalStateException("Conversation no longer exists");
        return true;
    }

    private static String truncateCodePoints(String value, int max, int contentLimit) {
        int count = value.codePointCount(0, value.length());
        if (count <= max) return value;
        return value.substring(0, value.offsetByCodePoints(0, contentLimit)) + "…";
    }

    /** Imports the previous single JSON transcript once, into the currently selected account's DB. */
    public static void importLegacyHistory(int account, String serializedHistory, Callback<String> callback) {
        run(account, callback, database -> {
            Integer migrated = database.executeInt("SELECT 1 FROM yumi_ai_meta WHERE key=?", LEGACY_MIGRATION_KEY);
            if (migrated != null) return null;
            JSONArray legacy;
            try {
                legacy = new JSONArray(serializedHistory == null ? "[]" : serializedHistory);
            } catch (Exception malformedHistory) {
                // Keep the original legacy file intact, but let the app move on with a clean local history.
                FileLog.e(TAG, malformedHistory);
                legacy = new JSONArray();
            }
            long now = System.currentTimeMillis();
            String preview = "";
            String title = DEFAULT_TITLE;
            for (int i = 0; i < legacy.length(); i++) {
                JSONObject row = legacy.optJSONObject(i);
                if (row == null) continue;
                String text = row.optString("text", "");
                if (TextUtils.isEmpty(text)) continue;
                int role = row.optBoolean("isAi") ? ROLE_ASSISTANT : ROLE_USER;
                if (title.equals(DEFAULT_TITLE) && role == ROLE_USER) {
                    title = truncateCodePoints(text.replace('\n', ' ').trim(), 42, 41);
                }
                preview = truncateCodePoints(text.replace('\n', ' ').trim(), 96, 95);
            }
            if (!TextUtils.isEmpty(preview)) {
                execute(database, "INSERT OR IGNORE INTO yumi_ai_conversations(id,title,created_at,updated_at,preview) VALUES(?,?,?,?,?)",
                        LEGACY_CONVERSATION_ID, title, now, now, preview);
                for (int i = 0; i < legacy.length(); i++) {
                    JSONObject row = legacy.optJSONObject(i);
                    if (row == null) continue;
                    String text = row.optString("text", "");
                    if (TextUtils.isEmpty(text)) continue;
                    int role = row.optBoolean("isAi") ? ROLE_ASSISTANT : ROLE_USER;
                    execute(database, "INSERT OR IGNORE INTO yumi_ai_messages(id,conversation_id,role,content,created_at) VALUES(?,?,?,?,?)",
                            "legacy-" + i, LEGACY_CONVERSATION_ID, role, text, now + i);
                }
            }
            execute(database, "INSERT OR REPLACE INTO yumi_ai_meta(key,value) VALUES(?,?)", LEGACY_MIGRATION_KEY, "1");
            return TextUtils.isEmpty(preview) ? null : LEGACY_CONVERSATION_ID;
        });
    }

    private static <T> void run(int account, Callback<T> callback, DatabaseAction<T> action) {
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                || account != org.telegram.messenger.UserConfig.selectedAccount) {
            if (callback != null) callback.onError(YumiLocale.getString(R.string.YumiAiStoreAccountUnavailable));
            return;
        }
        final long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        if (owner == 0) {
            if (callback != null) callback.onError(YumiLocale.getString(R.string.YumiAiStoreAccountUnavailable));
            return;
        }
        MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            if (!isCurrentOwner(account, owner)) return;
            T result = null;
            String error = null;
            try {
                SQLiteDatabase database = storage.getDatabase();
                if (database == null) throw new IllegalStateException("Local database is not open");
                if (!isCurrentOwner(account, owner)) return;
                ensureSchema(database);
                result = action.run(database);
            } catch (Throwable e) {
                FileLog.e(TAG, e);
                error = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : e.toString();
            }
            T callbackResult = result;
            String callbackError = error;
            AndroidUtilities.runOnUIThread(() -> {
                if (callback == null || !isCurrentOwner(account, owner)) return;
                if (callbackError != null) callback.onError(YumiLocale.getString(R.string.YumiAiStoreError));
                else callback.onResult(callbackResult);
            });
        });
    }

    private static boolean isCurrentOwner(int account, long owner) {
        return account >= 0 && account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && account == org.telegram.messenger.UserConfig.selectedAccount
                && owner != 0 && owner == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
    }

    private static void ensureSchema(SQLiteDatabase database) throws Exception {
        execute(database, "CREATE TABLE IF NOT EXISTS yumi_ai_conversations(id TEXT PRIMARY KEY, title TEXT NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, preview TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0)");
        SQLiteCursor conversationColumns = database.queryFinalized("PRAGMA table_info(yumi_ai_conversations)");
        boolean hasPinned = false;
        try {
            while (conversationColumns.next()) {
                if ("pinned".equals(conversationColumns.stringValue(1))) {
                    hasPinned = true;
                    break;
                }
            }
        } finally {
            conversationColumns.dispose();
        }
        if (!hasPinned) execute(database, "ALTER TABLE yumi_ai_conversations ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0");
        execute(database, "CREATE INDEX IF NOT EXISTS yumi_ai_conversations_updated ON yumi_ai_conversations(updated_at DESC)");
        execute(database, "CREATE TABLE IF NOT EXISTS yumi_ai_messages(id TEXT PRIMARY KEY, conversation_id TEXT NOT NULL, role INTEGER NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL, attachment_name TEXT, attachment_mime TEXT)");
        SQLiteCursor columns = database.queryFinalized("PRAGMA table_info(yumi_ai_messages)");
        boolean hasRefs = false;
        try {
            while (columns.next()) {
                if ("source_refs".equals(columns.stringValue(1))) {
                    hasRefs = true;
                    break;
                }
            }
        } finally {
            columns.dispose();
        }
        if (!hasRefs) execute(database, "ALTER TABLE yumi_ai_messages ADD COLUMN source_refs TEXT");
        execute(database, "CREATE INDEX IF NOT EXISTS yumi_ai_messages_conversation ON yumi_ai_messages(conversation_id, created_at)");
        execute(database, "CREATE TABLE IF NOT EXISTS yumi_ai_meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)");
    }

    private static int execute(SQLiteDatabase database, String sql, Object... values) throws Exception {
        SQLitePreparedStatement statement = database.executeFast(sql);
        try {
            for (int i = 0; i < values.length; i++) {
                Object value = values[i];
                if (value == null) statement.bindNull(i + 1);
                else if (value instanceof String) statement.bindString(i + 1, (String) value);
                else if (value instanceof Integer) statement.bindInteger(i + 1, (Integer) value);
                else if (value instanceof Long) statement.bindLong(i + 1, (Long) value);
                else throw new IllegalArgumentException("Unsupported SQLite value type");
            }
            return statement.step();
        } finally {
            statement.dispose();
        }
    }
}
