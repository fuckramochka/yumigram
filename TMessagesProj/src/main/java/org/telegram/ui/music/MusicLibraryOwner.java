package org.telegram.ui.music;

/** Deferred library work must retain the live instance as well as its account owner. */
final class MusicLibraryOwner {
    private MusicLibraryOwner() {}

    static boolean isCurrent(long expectedOwner, long actualOwner, Object captured, Object registered) {
        return expectedOwner != 0 && expectedOwner == actualOwner
                && captured != null && captured == registered;
    }
}
