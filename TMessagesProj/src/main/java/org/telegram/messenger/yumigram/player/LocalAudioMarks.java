package org.telegram.messenger.yumigram.player;

import android.content.Context;
import android.util.AtomicFile;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;

/** Bounded device-only timestamps per message. Excluded from OS app backups. */
public final class LocalAudioMarks {
    private static final int LIMIT = 192, MARK_LIMIT = 8;
    private static volatile long revision;
    // Do not open and parse the same account file on every recycled voice row.
    // Maps are immutable by convention once published under the class monitor.
    private static final AccountMarks[] cache = new AccountMarks[UserConfig.MAX_ACCOUNT_COUNT];

    private record AccountMarks(long owner, LinkedHashMap<String, long[]> marks) {}
    public static long revision() { return revision; }
    private LocalAudioMarks() {}

    public static synchronized long[] get(int account, long expectedOwner, long dialogId, int messageId, long documentId) {
        long owner = owner(account);
        Context context = ApplicationLoader.applicationContext;
        if (context == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return new long[0];
        AccountMarks loaded = cache[account];
        boolean warm = loaded != null && loaded.owner() == owner;
        AtomicFile file = null;
        if (warm) {
            // Preserve the existing directory check, without allocating file wrappers for RAM reads.
            context.getNoBackupFilesDir();
        } else {
            file = file(account);
        }
        if (owner <= 0 || owner != expectedOwner || (!warm && file == null) || dialogId == 0 || messageId <= 0 || documentId <= 0) return new long[0];
        LinkedHashMap<String, long[]> marks = warm ? loaded.marks() : readCached(file, account, owner);
        long[] saved = marks.get(key(dialogId, messageId, documentId));
        // Every read returns a distinct array, including empty results.
        long[] values = saved == null ? new long[0] : saved.clone();
        if (owner(account) != expectedOwner) return new long[0];
        java.util.Arrays.sort(values);
        return values;
    }

    public static synchronized boolean put(int account, long expectedOwner, long dialogId, int messageId, long documentId, long millis) {
        long owner = owner(account);
        AtomicFile file = file(account);
        if (owner <= 0 || owner != expectedOwner || file == null || dialogId == 0 || messageId <= 0 || documentId <= 0 || millis < 0) return false;
        LinkedHashMap<String, long[]> marks = new LinkedHashMap<>(readCached(file, account, owner));
        String key = key(dialogId, messageId, documentId);
        long[] old = marks.remove(key);
        long[] values = new long[MARK_LIMIT];
        values[0] = millis;
        int count = 1;
        if (old != null) for (long value : old) {
            if (count == MARK_LIMIT) break;
            if (Math.abs(value - millis) > 1000L) values[count++] = value;
        }
        marks.put(key, java.util.Arrays.copyOf(values, count));
        if (marks.size() > LIMIT) marks.remove(marks.keySet().iterator().next());
        StringBuilder content = new StringBuilder().append(owner).append('\n');
        marks.forEach((id, positions) -> {
            content.append(id).append('=');
            for (long position : positions) content.append(position).append(',');
            content.append('\n');
        });
        if (owner(account) != expectedOwner) return false;
        FileOutputStream out = null;
        try {
            out = file.startWrite();
            out.write(content.toString().getBytes(StandardCharsets.UTF_8));
            if (owner(account) != expectedOwner) {
                file.failWrite(out);
                return false;
            }
            file.finishWrite(out);
            cache[account] = new AccountMarks(owner, marks);
            revision++;
            return true;
        } catch (IOException e) {
            file.failWrite(out);
            return false;
        }
    }

    private static LinkedHashMap<String, long[]> readCached(AtomicFile file, int account, long owner) {
        AccountMarks loaded = cache[account];
        if (loaded == null || loaded.owner() != owner) {
            loaded = new AccountMarks(owner, read(file, owner));
            cache[account] = loaded;
        }
        return loaded.marks();
    }

    private static LinkedHashMap<String, long[]> read(AtomicFile file, long owner) {
        LinkedHashMap<String, long[]> marks = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.openRead(), StandardCharsets.UTF_8))) {
            if (!Long.toString(owner).equals(reader.readLine())) return marks;
            for (int i = 0; i < LIMIT; i++) {
                String row = reader.readLine();
                if (row == null) break;
                int split = row.indexOf('=');
                if (split < 1) continue;
                try {
                    String[] tokens = row.substring(split + 1).split(",", MARK_LIMIT + 1);
                    long[] values = new long[Math.min(MARK_LIMIT, tokens.length)];
                    int count = 0;
                    for (int j = 0; j < values.length; j++) {
                        if (tokens[j].isEmpty()) break;
                        long value = Long.parseLong(tokens[j]);
                        if (value >= 0) values[count++] = value;
                    }
                    if (count > 0) marks.put(row.substring(0, split), java.util.Arrays.copyOf(values, count));
                } catch (NumberFormatException ignored) {}
            }
        } catch (FileNotFoundException ignored) {
            // Normal before the first mark on this account.
        } catch (IOException ignored) {
            marks.clear();
        }
        return marks;
    }

    private static long owner(int account) {
        return account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT ? UserConfig.getInstance(account).getClientUserId() : 0;
    }

    private static AtomicFile file(int account) {
        Context context = ApplicationLoader.applicationContext;
        return context != null && account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT
                ? new AtomicFile(new File(context.getNoBackupFilesDir(), "local_audio_marks_" + account)) : null;
    }

    private static String key(long dialogId, int messageId, long documentId) {
        return dialogId + ":" + messageId + ":" + documentId;
    }
}
