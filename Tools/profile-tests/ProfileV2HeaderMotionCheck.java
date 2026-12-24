package org.telegram.ui;

public final class ProfileV2HeaderMotionCheck {
    private static int checks;

    private static void expect(int expected, int height, int top, float collapsed, float hidden,
            float velocity, String scenario) {
        final int actual = ProfileV2HeaderMotion.settleDistance(height, top, collapsed, hidden, velocity);
        if (actual != expected) {
            throw new AssertionError(scenario + ": expected " + expected + " but got " + actual);
        }
        checks++;
    }

    private static void matrix() {
        final float[] densities = {1f, 1.25f, 1.5f, 2f, 2.625f, 3f, 3.5f};
        final int[] headerOffsets = {176, 184, 188, 204};
        final int[] actionHeights = {102, 107, 116};
        for (float density : densities) {
            for (int headerOffset : headerOffsets) {
                for (int actionHeight : actionHeights) {
                    for (boolean twoLines : new boolean[] {false, true}) {
                        for (boolean music : new boolean[] {false, true}) {
                            for (boolean hasButtons : new boolean[] {false, true}) {
                                final int nameExtra = twoLines ? 34 : 0;
                                final int musicExtra = music ? 40 : 0;
                                final int headerHeight = Math.round(
                                        (headerOffset - 28 + actionHeight - (hasButtons ? 0 : 79)
                                                + nameExtra + musicExtra) * density);
                                final float collapsed = Math.max(141.8f + nameExtra * .5f,
                                        166f + nameExtra + musicExtra) * density;
                                final float hidden = collapsed + (hasButtons ? 99f * density : 0f);
                                final int hiddenOffset = Math.round(hidden);
                                final int partial = Math.round(collapsed * .75f);
                                final int nearTop = Math.round(collapsed * .25f);

                                expect(0, headerHeight, headerHeight, collapsed, hidden, 0f,
                                        "expanded resting point");
                                expect(-nearTop, headerHeight, headerHeight - nearTop, collapsed,
                                        hidden, 0f, "short drag returns up");
                                expect(hiddenOffset - partial, headerHeight,
                                        headerHeight - partial, collapsed, hidden, 0f,
                                        "long drag settles down");
                                expect(hiddenOffset - nearTop, headerHeight,
                                        headerHeight - nearTop, collapsed, hidden, -1200f * density,
                                        "upward flick hides header");
                                expect(-partial, headerHeight, headerHeight - partial, collapsed,
                                        hidden, 1200f * density, "downward flick reveals header");

                                expect(0, headerHeight, headerHeight - hiddenOffset, collapsed,
                                        hidden, 0f, "collapsed resting point does not restart settling");
                                expect(0, headerHeight, headerHeight - hiddenOffset, collapsed,
                                        hidden, 3000f * density, "collapsed header preserves downward fling");
                                expect(0, headerHeight, headerHeight - hiddenOffset - 100, collapsed,
                                        hidden, 3000f * density, "deep content never snaps back");
                            }
                        }
                    }
                }
            }
        }
    }

    public static void main(String[] args) {
        // Telegram's actual standard geometry allows the row to go 2 px above the
        // origin: the old extraHeight-based math saw offset 263 and requested 2 again.
        expect(2, 263, 0, 166f, 265f, 0f, "finish collapsed stop");
        expect(0, 263, -2, 166f, 265f, 0f, "negative row top is a valid stop");
        expect(0, 263, -150, 166f, 265f, 2000f, "negative row top preserves fling");
        expect(0, 263, -1, 166f, 264.4f, 0f, "fractional hidden target rounds once");
        expect(1, 263, 0, 166f, 264.4f, 0f, "fractional hidden target reached exactly");
        matrix();
        System.out.println(checks + " Profile V2 header motion regression cases passed.");
    }
}
