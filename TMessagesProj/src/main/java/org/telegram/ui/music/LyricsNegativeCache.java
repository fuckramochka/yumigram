package org.telegram.ui.music;

import java.util.Iterator;
import java.util.LinkedHashMap;

/** Small process-local cache of failed optional lyrics lookups. */
final class LyricsNegativeCache {
    static final int MAX_ENTRIES = 256;
    private final LinkedHashMap<String, Long> entries = new LinkedHashMap<>(16, 0.75f, true);

    synchronized boolean isLive(String key, long now) {
        Long until = entries.get(key);
        if (until == null) return false;
        if (now >= until) {
            entries.remove(key);
            return false;
        }
        return true;
    }

    synchronized void remember(String key, long now, long ttlMs) {
        // Prune expired entries even when the user never revisits those tracks.
        Iterator<Long> expired = entries.values().iterator();
        while (expired.hasNext()) {
            if (expired.next() <= now) expired.remove();
        }
        entries.put(key, now + ttlMs);
        if (entries.size() > MAX_ENTRIES) {
            entries.remove(entries.keySet().iterator().next());
        }
    }

    synchronized void remove(String key) {
        entries.remove(key);
    }

    synchronized int size() {
        return entries.size();
    }
}
