package org.telegram.messenger.yumigram.storage;

import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.messenger.FileLog;

/** Initializes Yumigram AI storage in the existing SQLite database. */
public class YumiStorage {

    private static final String TAG = "YumiStorage";

    public static void initDatabase(SQLiteDatabase database, int account) {
        if (database == null) return;
        try {
            database.executeFast("CREATE TABLE IF NOT EXISTS yumi_ai_conversations(id TEXT PRIMARY KEY, title TEXT NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, preview TEXT NOT NULL DEFAULT '')").stepThis().dispose();
            database.executeFast("CREATE INDEX IF NOT EXISTS yumi_ai_conversations_updated ON yumi_ai_conversations(updated_at DESC)").stepThis().dispose();
            database.executeFast("CREATE TABLE IF NOT EXISTS yumi_ai_messages(id TEXT PRIMARY KEY, conversation_id TEXT NOT NULL, role INTEGER NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL, attachment_name TEXT, attachment_mime TEXT)").stepThis().dispose();
            database.executeFast("CREATE INDEX IF NOT EXISTS yumi_ai_messages_conversation ON yumi_ai_messages(conversation_id, created_at)").stepThis().dispose();
            database.executeFast("CREATE TABLE IF NOT EXISTS yumi_ai_meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)").stepThis().dispose();
        } catch (Exception e) {
            FileLog.e(TAG, e);
        }
    }
}
