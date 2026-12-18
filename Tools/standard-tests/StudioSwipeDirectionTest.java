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
        System.out.println("Studio fling: 10 logical directions, boundaries and invalid inputs passed");
    }
}
