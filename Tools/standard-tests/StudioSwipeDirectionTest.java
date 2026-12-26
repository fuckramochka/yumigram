package org.telegram.ui;

final class StudioSwipeDirectionTest {
    private static void check(int current, float delta, boolean rtl, int expected) {
        int next = StudioSwipeDirection.nextPage(current, 5, delta, rtl);
        if (next != expected) {
            throw new AssertionError("selected=" + current + ", delta=" + delta
                    + ", rtl=" + rtl + ": expected " + expected + ", got " + next);
        }
    }

    public static void main(String[] args) {
        check(0, -80, false, 1);
        check(1, 80, false, 0);
        check(0, 80, true, 1);
        check(1, -80, true, 0);
        check(0, -80, true, -1);
        check(4, 80, true, -1);
        check(4, -80, false, -1);
        check(0, 0, false, -1);
        check(0, Float.NaN, false, -1);
        check(-1, 80, true, -1);
        int checks = 10;
        for (boolean rtl : new boolean[]{false, true}) {
            for (int extent : new int[]{0, 1, 40, 137, 900, Integer.MAX_VALUE}) {
                for (int fromStart : new int[]{Integer.MIN_VALUE, -1, 0, 1, 20, 40, 200, 900, Integer.MAX_VALUE}) {
                    int expected = Math.max(0, Math.min(extent, fromStart));
                    int x = StudioSwipeDirection.physicalScroll(fromStart, extent, rtl);
                    if (x < 0 || x > extent || x != (rtl ? extent - expected : expected)
                            || StudioSwipeDirection.logicalScroll(x, extent, rtl) != expected) {
                        throw new AssertionError("logical/physical mapping: " + fromStart + "/" + extent + " rtl=" + rtl);
                    }
                    for (int nextExtent : new int[]{0, 30, 100, 900}) {
                        int moved = StudioSwipeDirection.physicalScroll(
                                StudioSwipeDirection.logicalScroll(x, extent, rtl), nextExtent, !rtl);
                        if (StudioSwipeDirection.logicalScroll(moved, nextExtent, !rtl) != Math.min(expected, nextExtent)) {
                            throw new AssertionError("resize/rebuild loses logical offset");
                        }
                        checks++;
                    }
                    checks++;
                }
            }
        }
        for (int width = 1; width <= 1000; width += 7) {
            for (int left = 0; left < width; left += 13) {
                int right = Math.min(width, left + 30);
                int rtlLeft = StudioSwipeDirection.childLeft(width, left, right, true);
                if (rtlLeft < 0 || rtlLeft + (right - left) != width - left
                        || StudioSwipeDirection.childLeft(width, left, right, false) != left) {
                    throw new AssertionError("mirror changed measured child width");
                }
                int viewport = Math.min(320, width);
                int extent = width - viewport;
                int center = StudioSwipeDirection.centeredScroll(rtlLeft, right - left, viewport, extent);
                int expectedCenter = Math.max(0, Math.min(extent, rtlLeft - (viewport - (right - left)) / 2));
                if (center != expectedCenter) throw new AssertionError("center not bounded");
                checks += 2;
            }
        }
        System.out.println("Studio/preview strip: " + checks + " direction, scroll, resize and mirror cases passed");
    }
}
