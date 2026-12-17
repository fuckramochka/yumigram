package org.telegram.messenger.yumigram.player;

import java.util.ArrayList;
import java.util.List;

/** Reconciles the existing message-reference index, one document at a time. */
final class FavoriteReferences {
    private FavoriteReferences() {}

    static boolean contains(List<String> refs, long documentId) {
        String suffix = ":" + documentId;
        for (String ref : refs) {
            if (ref.endsWith(suffix)) return true;
        }
        return false;
    }

    static ArrayList<String> withDesired(List<String> refs, long documentId, boolean favorite, String refToAdd) {
        String suffix = ":" + documentId;
        ArrayList<String> result = new ArrayList<>(refs.size());
        boolean kept = false;
        for (String ref : refs) {
            if (!ref.endsWith(suffix)) {
                result.add(ref);
            } else if (favorite && !kept) {
                result.add(ref);
                kept = true;
            }
        }
        if (favorite && !kept && refToAdd != null && refToAdd.endsWith(suffix)) {
            result.add(0, refToAdd);
        }
        return result;
    }
}
