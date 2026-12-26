package org.telegram.ui;

/** Logical order and bounded physical coordinates for native appearance-preview strips. */
final class StudioSwipeDirection {
    private StudioSwipeDirection() {}

    static int physicalScroll(int fromStart, int extent, boolean rtl) {
        int limit = Math.max(0, extent);
        int bounded = Math.max(0, Math.min(limit, fromStart));
        return rtl ? limit - bounded : bounded;
    }

    static int logicalScroll(int physical, int extent, boolean rtl) {
        return physicalScroll(physical, extent, rtl);
    }

    static int childLeft(int width, int left, int right, boolean rtl) {
        return rtl ? width - right : left;
    }

    static int centeredScroll(int physicalLeft, int childWidth, int viewportWidth, int extent) {
        long centered = (long) physicalLeft - ((long) viewportWidth - childWidth) / 2;
        return (int) Math.max(0, Math.min(Math.max(0, extent), centered));
    }

    static int nextPage(int selected, int count, float distanceX, boolean rtl) {
        if (selected < 0 || selected >= count || distanceX == 0 || !Float.isFinite(distanceX)) {
            return -1;
        }
        int next = selected + ((distanceX < 0) != rtl ? 1 : -1);
        return next < 0 || next >= count ? -1 : next;
    }
}
