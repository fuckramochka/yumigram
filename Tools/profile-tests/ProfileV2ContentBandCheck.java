package org.telegram.ui;

/** Golden widths from Telegram iOS ProfileModel/ProfileContentBandTests plus Android pixel matrices. */
public final class ProfileV2ContentBandCheck {
    private static int checks;
    private static void equal(int expected, int actual, String what) {
        checks++;
        if (expected != actual) throw new AssertionError(what + " expected=" + expected + " actual=" + actual);
    }
    private static void require(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }
    private static int dp(float size, float density) { return (int) Math.ceil(size * density); }

    public static void main(String[] args) {
        int[][] reference = {{300,16},{375,16},{402,16},{669,16},{834,80},{874,100},{951,138},{1024,175},{1366,346}};
        for (int[] sample: reference) {
            equal(sample[1], ProfileV2ContentBand.horizontalInset(sample[0], 16, 674), "official reference " + sample[0]);
        }
        equal(328, ProfileV2ContentBand.sectionWidth(360, 16), "phone width excludes both card insets");
        equal(268, ProfileV2ContentBand.sectionWidth(300, 16), "narrow phone width");
        equal(674, ProfileV2ContentBand.sectionWidth(834, 80), "tablet capped width");
        // A 310px inline detail-label pair fits the previously measured full
        // 360px row body (328px) but not its actual card body (296px).
        require(310 <= 360 - 32 && 310 > ProfileV2ContentBand.sectionWidth(360,16) - 32,
                "real narrow-card label wrapping difference");
        for (float density: new float[]{1f, 1.25f, 1.5f, 2f, 2.625f, 3f, 3.5f}) {
            int margin = dp(16, density), cap = dp(674, density);
            for (int widthDp = 240; widthDp <= 1600; widthDp++) {
                int width = dp(widthDp, density);
                int inset = ProfileV2ContentBand.horizontalInset(width, margin, cap);
                require(inset >= margin, "left/right minimum margin");
                int cardWidth = ProfileV2ContentBand.sectionWidth(width, inset);
                equal(width - 2 * inset, cardWidth, "offscreen width equals actual decoration width");
                require(cardWidth > 0, "wide card never becomes empty");
                require(cardWidth <= cap + 1, "wide card max width within odd pixel allowance");
                if (width <= cap + 2 * margin) equal(margin, inset, "unchanged phone/narrow behavior");
                // Re-measure the same policy as window shrinks back to a phone.
                equal(margin, ProfileV2ContentBand.horizontalInset(dp(320,density), margin, cap), "portrait restore");
            }
        }
        System.out.println(checks + " source-bound profile card-width assertions passed.");
    }
}
