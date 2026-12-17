package org.telegram.ui;

final class YumiDockOrder {
    private YumiDockOrder() {}

    /** Translate a drop above or below the target midpoint into the post-removal slot. */
    static int insertionIndex(int source, int target, float dropY, int rowHeight) {
        int slot = target + (dropY >= rowHeight / 2f ? 1 : 0);
        return source < slot ? slot - 1 : slot;
    }
}
