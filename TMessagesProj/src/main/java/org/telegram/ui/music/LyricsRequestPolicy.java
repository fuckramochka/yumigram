package org.telegram.ui.music;

import java.util.function.BooleanSupplier;

/** Evaluated immediately before each request; account indices alone are reusable. */
final class LyricsRequestPolicy {
    private LyricsRequestPolicy() {}

    static boolean permits(boolean sameAccountSlot, BooleanSupplier currentOwner, BooleanSupplier onlineAllowed) {
        return sameAccountSlot && currentOwner.getAsBoolean() && onlineAllowed.getAsBoolean();
    }
}
