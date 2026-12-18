package org.telegram.ui;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.IntToLongFunction;

/** No callbacks into Android UI; the screen asks once at initial tab construction. */
final class ProfileTabPersistence {
    private static final int CAPACITY = 32;
    private final ProfileTabDiskStore disk;
    private final Executor worker;
    private final IntToLongFunction ownerForSlot;
    private final Map<Integer, Session> sessions = new HashMap<>();

    private static final class Session {
        final long owner;
        final LinkedHashMap<Long, Integer> tabs = new LinkedHashMap<>(CAPACITY, .75f, true);
        long revision;

        Session(long owner) {
            this.owner = owner;
        }
    }

    /** Supply a non-inline serialized background executor. */
    ProfileTabPersistence(ProfileTabDiskStore disk, Executor worker) {
        this(disk, worker, null);
    }

    ProfileTabPersistence(ProfileTabDiskStore disk, Executor worker, IntToLongFunction ownerForSlot) {
        this.disk = disk;
        this.worker = worker;
        this.ownerForSlot = ownerForSlot;
    }

    private boolean ownerMatches(int slot, long owner) {
        return owner > 0 && (ownerForSlot == null || ownerForSlot.applyAsLong(slot) == owner);
    }

    void activate(int slot, long owner) {
        if (slot < 0 || !ownerMatches(slot, owner)) return;
        final Session session;
        synchronized (this) {
            final Session previous = sessions.get(slot);
            if (previous != null && previous.owner == owner) return;
            session = new Session(owner);
            sessions.put(slot, session);
        }
        worker.execute(() -> load(slot, session));
    }

    synchronized void invalidate(int slot, long owner) {
        final Session current = sessions.get(slot);
        if (current != null && current.owner == owner) sessions.remove(slot);
    }

    int initialTab(int slot, long owner, long peer) {
        if (slot < 0 || !ownerMatches(slot, owner)) return -1;
        synchronized (this) {
            final Session current = sessions.get(slot);
            if (current == null || current.owner != owner) return -1;
            final Integer tab = current.tabs.get(peer);
            return tab == null ? -1 : tab;
        }
    }

    /** Call only from the existing confirmed click/swipe hooks. */
    void choose(int slot, long owner, long peer, int tab) {
        if (slot < 0 || !ownerMatches(slot, owner)) return;
        final Session session;
        final long revision;
        synchronized (this) {
            session = sessions.get(slot);
            if (session == null || session.owner != owner || !ProfileTabDiskStore.valid(peer, tab)) return;
            session.tabs.put(peer, tab);
            trim(session.tabs);
            revision = ++session.revision;
        }
        worker.execute(() -> persist(slot, session, revision));
    }

    private void load(int slot, Session session) {
        if (!ownerMatches(slot, session.owner)) return;
        synchronized (this) {
            if (sessions.get(slot) != session) return;
        }
        final Map<Long, Integer> snapshot = disk.read(slot, session.owner);
        if (!ownerMatches(slot, session.owner)) return;
        synchronized (this) {
            if (sessions.get(slot) != session) return;
            final Map<Long, Integer> choices = new LinkedHashMap<>(session.tabs);
            session.tabs.clear();
            session.tabs.putAll(snapshot);
            session.tabs.putAll(choices);
            trim(session.tabs);
        }
    }

    private void persist(int slot, Session session, long revision) {
        if (!ownerMatches(slot, session.owner)) return;
        final Map<Long, Integer> snapshot;
        synchronized (this) {
            if (!canPersist(slot, session, revision)) return;
            snapshot = new LinkedHashMap<>(session.tabs);
        }
        try {
            disk.replace(slot, session.owner, snapshot, (staging, target) -> {
                if (!ownerMatches(slot, session.owner)) return;
                synchronized (ProfileTabPersistence.this) {
                    // Serialize the commit point against replacement of the account generation.
                    if (canPersist(slot, session, revision)) ProfileTabDiskStore.publish(staging, target);
                }
            });
        } catch (IOException ignored) {
            // Keep the current in-memory choice; retry only on a subsequent explicit choice.
        }
    }

    private boolean canPersist(int slot, Session session, long revision) {
        return sessions.get(slot) == session && session.revision == revision;
    }

    private static void trim(LinkedHashMap<Long, Integer> tabs) {
        while (tabs.size() > CAPACITY) {
            tabs.remove(tabs.keySet().iterator().next());
        }
    }
}
