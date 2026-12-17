package org.telegram.messenger.yumigram.style;

import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/** Selection by Telegram folder identity, never by a position left over from another snapshot. */
public final class YumiSpaceNavigation {
    private YumiSpaceNavigation() {}

    public record Owner(int account, long userId) {
        public boolean stillOwns(int currentAccount, long currentOwner) {
            return account == currentAccount && userId > 0 && userId == currentOwner;
        }
    }

    public static boolean showTabs(int visible, boolean hasDefault, boolean hasUsableSpace) {
        return visible > 1 && (hasDefault || hasUsableSpace)
                || visible == 1 && !hasDefault && hasUsableSpace;
    }

    /** A stale explicit request must not select an unrelated space. */
    public static int requested(int size, int folderId, IntUnaryOperator idAt, IntPredicate selectable) {
        if (folderId < 0) return -1;
        for (int i = 0; i < size; i++) {
            if (idAt.applyAsInt(i) == folderId && selectable.test(i)) return i;
        }
        return -1;
    }

    /** Preserve the displayed folder, then All Chats, then the first available space. */
    public static int restore(int[] displayOrder, int folderId, IntUnaryOperator idAt, IntPredicate selectable) {
        int first = -1;
        int all = -1;
        for (int index : displayOrder) {
            if (!selectable.test(index)) continue;
            int id = idAt.applyAsInt(index);
            if (id == folderId) return index;
            if (first < 0) first = index;
            if (id == 0) all = index;
        }
        return all >= 0 ? all : first;
    }
}
