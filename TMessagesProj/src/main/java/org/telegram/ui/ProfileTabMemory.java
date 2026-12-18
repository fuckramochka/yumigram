package org.telegram.ui;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.telegram.ui.Components.SharedMediaLayout;

/** Process-only LRU; no preferences, disk writes, backup or survival across restart. */
final class ProfileTabMemory {
    static final String EXPLICIT_SCROLL = "profile_explicit_media_scroll";
    static final int CAPACITY = 32;
    private static final Map<Key, Integer> tabs = new LinkedHashMap<Key, Integer>(CAPACITY, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Integer> eldest) {
            return size() > CAPACITY;
        }
    };

    static synchronized int read(int slot, long viewer, long dialog) {
        if (viewer <= 0 || dialog == 0) return -1;
        final Integer tab = tabs.get(new Key(slot, viewer, dialog));
        return tab == null ? -1 : tab;
    }

    static synchronized void write(int slot, long viewer, long dialog, int selected) {
        if (viewer <= 0 || dialog == 0 || selected < SharedMediaLayout.TAB_PHOTOVIDEO
                || selected > SharedMediaLayout.TAB_POLL) {
            return;
        }
        tabs.put(new Key(slot, viewer, dialog), selected);
    }

    private static final class Key {
        final int slot;
        final long viewer;
        final long dialog;

        Key(int slot, long viewer, long dialog) {
            this.slot = slot;
            this.viewer = viewer;
            this.dialog = dialog;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key)) return false;
            Key key = (Key) other;
            return slot == key.slot && viewer == key.viewer && dialog == key.dialog;
        }

        @Override
        public int hashCode() {
            return Objects.hash(slot, viewer, dialog);
        }
    }

    private ProfileTabMemory() {}
}
