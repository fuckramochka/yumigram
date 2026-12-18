package org.telegram.ui;

/** Map a physical fling to the logical page order of the Studio tabs. */
final class StudioSwipeDirection {
    private StudioSwipeDirection() {}

    static int nextPage(int selected, int count, float distanceX, boolean rtl) {
        if (selected < 0 || selected >= count || distanceX == 0 || !Float.isFinite(distanceX)) {
            return -1;
        }
        int next = selected + ((distanceX < 0) != rtl ? 1 : -1);
        return next < 0 || next >= count ? -1 : next;
    }
}
