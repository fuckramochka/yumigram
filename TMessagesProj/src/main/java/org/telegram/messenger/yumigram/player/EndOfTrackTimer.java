package org.telegram.messenger.yumigram.player;

import java.util.function.Supplier;

/** In-memory one-shot tied to one local decoder session, never to the next song in the queue. */
final class EndOfTrackTimer {
    record Track(int account, long owner, long dialog, int message, long event, long decoder) {}

    private Track armed;

    boolean arm(Track current) {
        if (current == null || current.account() < 0 || current.owner() == 0 || current.decoder() == 0) {
            return false;
        }
        armed = current;
        return true;
    }

    boolean isArmed() {
        return armed != null;
    }

    boolean matches(Track current) {
        return armed != null && armed.equals(current);
    }

    boolean complete(Track ended) {
        if (!matches(ended)) return false;
        return clear();
    }

    static Track readLocalSource(Supplier<Track> lookup) {
        try {
            return lookup.get();
        } catch (RuntimeException | LinkageError unavailable) {
            // Optional Cast initialization can fail. Unknown is not a
            // confirmed local decoder, so do not pause it.
            return null;
        }
    }

    boolean completeLiveSource(Supplier<Track> lookup) {
        if (!isArmed()) return false;
        Track ended = readLocalSource(lookup);
        if (ended == null) {
            clear();
            return false;
        }
        return complete(ended);
    }

    boolean clear() {
        if (armed == null) return false;
        armed = null;
        return true;
    }
}
