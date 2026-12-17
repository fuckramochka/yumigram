package org.telegram.messenger.yumigram.player;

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

    boolean clear() {
        if (armed == null) return false;
        armed = null;
        return true;
    }
}
