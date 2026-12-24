import org.telegram.messenger.yumigram.style.ProfileV2PhotoTitleGeometry;

public final class ProfileV2PhotoTitleGeometryTest {
    private static int checks;
    private static void check(boolean value, String label) {
        checks++;
        if (!value) throw new AssertionError(label);
    }
    private static void near(float actual, float expected, String label) {
        check(Math.abs(actual - expected) < 0.02f, label + ": " + actual + " vs " + expected);
    }
    public static void main(String[] args) {
        for (int viewport : new int[]{240, 320, 402, 600, 674, 874}) {
            for (int left : new int[]{0, 12, 32}) {
                float right = viewport - 11;
                float inset = 24;
                for (float scale : new float[]{17f/17.5f, 1, 17f/13.5f, 28f/17.5f}) {
                    for (float pivot : new float[]{0, 8}) {
                        for (float offset : new float[]{0, 4}) {
                            for (float ratio : new float[]{0.10f, 0.5f, 1f}) {
                                for (float lead : new float[]{0, 22, 50}) {
                                    float available = right - left - inset * 2 - lead;
                                    final int cap = ProfileV2PhotoTitleGeometry.cappedLayoutWidth(
                                            right - left, inset, lead, scale, 8, Integer.MAX_VALUE);
                                    check((cap - 8) * scale <= available + 0.02f, "layout cap includes leading");
                                    int previousWidth = cap;
                                    int recalculated = ProfileV2PhotoTitleGeometry.cappedLayoutWidth(
                                            right - left, inset, lead, scale, 8, Integer.MAX_VALUE);
                                    check(previousWidth == recalculated, "same measure does not request layout again");
                                    float width = ratio * available / scale;
                                    float x = ProfileV2PhotoTitleGeometry.translation(left, right, inset,
                                            109, pivot, scale, offset, width, lead);
                                    float start = x + 109 + pivot + (offset - pivot) * scale;
                                    near((start - lead + start + width * scale) / 2,
                                            (left + right) / 2f, "visible group center");
                                    check(start - lead >= left + inset - 0.02f, "left inset");
                                    check(start + width * scale <= right - inset + 0.02f, "right inset");
                                    near(ProfileV2PhotoTitleGeometry.interpolate(-10, x, 0), -10, "rest");
                                    near(ProfileV2PhotoTitleGeometry.interpolate(-10, x, 1), x, "expanded");
                                    near(ProfileV2PhotoTitleGeometry.interpolate(-10, x, 0.5f), (x - 10) / 2f, "mid");
                                }
                            }
                        }
                    }
                }
            }
        }
        near(ProfileV2PhotoTitleGeometry.contentWidth(200, 180, 150, 8), 142, "measured clamp padding");
        near(ProfileV2PhotoTitleGeometry.contentWidth(20, -2, 0, 4), 20, "not yet measured");
        near(ProfileV2PhotoTitleGeometry.contentWidth(20, 4, 4, 20), 0, "no negative width");
        System.out.println("Expanded photo title geometry: " + checks + " checks");
    }
}
