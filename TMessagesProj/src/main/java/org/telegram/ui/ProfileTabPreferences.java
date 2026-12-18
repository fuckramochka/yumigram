package org.telegram.ui;

import android.content.Context;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;

/** Restores only an already loaded snapshot; background storage never calls or moves a UI. */
public final class ProfileTabPreferences {
    private static final ProfileTabPersistence persistence = new ProfileTabPersistence(
            new ProfileTabDiskStore(() -> {
                Context context = ApplicationLoader.applicationContext;
                return context == null ? null : context.getNoBackupFilesDir();
            }),
            runnable -> Utilities.globalQueue.postRunnable(runnable),
            ProfileTabPreferences::owner);

    private ProfileTabPreferences() {}

    private static long owner(int slot) {
        return slot >= 0 && slot < UserConfig.MAX_ACCOUNT_COUNT
                ? UserConfig.getInstance(slot).getClientUserId() : 0;
    }

    static void prewarm(int slot) {
        long owner = owner(slot);
        if (owner > 0) persistence.activate(slot, owner);
    }

    static int initialTab(int slot, long owner, long peer) {
        if (owner <= 0 || owner(slot) != owner) return -1;
        persistence.activate(slot, owner);
        return persistence.initialTab(slot, owner, peer);
    }

    static void choose(int slot, long owner, long peer, int tab) {
        if (owner <= 0 || owner(slot) != owner) return;
        persistence.activate(slot, owner);
        persistence.choose(slot, owner, peer, tab);
    }

    public static void invalidate(int slot, long owner) {
        if (owner > 0) persistence.invalidate(slot, owner);
    }
}
