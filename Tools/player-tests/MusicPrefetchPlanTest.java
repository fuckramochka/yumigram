package org.telegram.messenger;

public final class MusicPrefetchPlanTest {
    public static void main(String[] args) {
        expect(-1, 0, 0, true, 0, false, "empty queue");
        expect(-1, 1, 0, true, 1, false, "no extra work for a single track");
        expect(-1, 4, -1, true, 0, false, "no active track");
        expect(2, 4, 1, true, 0, false, "saved queue default is top to bottom");
        expect(0, 4, 1, false, 0, false, "usual chat queue traverses the opposite direction");
        expect(-1, 4, 3, true, 0, false, "disabled repeat stops at ascending end");
        expect(-1, 4, 0, false, 0, false, "disabled repeat stops at descending end");
        expect(0, 4, 3, true, 1, false, "repeat all wraps ascending");
        expect(3, 4, 0, false, 1, false, "repeat all wraps descending");
        expect(-1, 4, 0, true, 2, false, "repeat one never prefetches a sibling");
        expect(0, 4, 3, true, 0, true, "owner-managed forced loop still prefetches next");
        expect(3, 4, 0, false, 2, true, "forced loop overrides repeat-one fallback like playback");
        System.out.println("MusicPrefetchPlanTest: 12 checks passed");
    }
    private static void expect(int index, int size, int current, boolean ascending, int repeat, boolean forceLoop, String note) {
        int actual = MusicPrefetchPlan.nextIndex(size, current, ascending, repeat, forceLoop);
        if (actual != index) throw new AssertionError(note + ": " + actual + " != " + index);
    }
}
