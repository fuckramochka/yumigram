package org.telegram.ui.Components;

public final class ProfileV2ActionGeometryCheck {
    private static int checks;
    private static void require(boolean ok, String label) {
        checks++;
        if (!ok) throw new AssertionError(label);
    }
    private static void equal(float expected, float actual, String label) {
        require(Math.abs(expected - actual) < .001f, label + " expected=" + expected + " actual=" + actual);
    }
    private static float dp(float value, float density) {
        return (float) Math.ceil(value * density);
    }
    public static void main(String[] args) {
        for (float density : new float[]{1f, 1.5f, 2.625f, 3.5f}) {
            float single = dp(74, density), minPitch = dp(54, density), margin = dp(32, density);
            for (int widthDp : new int[]{180, 240, 280, 320, 360, 412, 600}) {
                float width = dp(widthDp, density);
                for (int count = 1; count <= 5; count++) {
                    float gap = dp(count <= 3 ? 42 : count == 4 ? 30 : 21, density);
                    float pitch = ProfileV2ActionGeometry.pitch(count, width, single, minPitch, margin, gap);
                    float item = Math.min(single, pitch), between = pitch - item;
                    float left = (width - item * count - between * (count - 1)) / 2f;
                    float right = left + item + (count - 1) * pitch;
                    require(left >= -.001f && right <= width + .001f,
                            "profile action row exceeds viewport: density " + density + ", width " + widthDp + ", count " + count);
                    require(item <= pitch + .001f, "adjacent action columns overlap");
                    require(item > 0f, "no actionable width");
                    // Reference geometry must survive usual phone sizes unchanged.
                    if (widthDp >= 320) {
                        float oldPitch = count == 1 ? single : Math.min(minPitch + gap,
                                Math.max(minPitch, (width - margin - minPitch) / (count - 1)));
                        equal(oldPitch, pitch, "regular-width profile reference pitch changed");
                    }
                }
            }
            equal(0, ProfileV2ActionGeometry.pitch(0, 320, single, minPitch, margin, 0), "no actions");
            equal(0, ProfileV2ActionGeometry.pitch(5, 0, single, minPitch, margin, 0), "unmeasured");
            float top = dp(8, density), pad = dp(12, density), target = dp(87, density);
            float total = top + pad + target, cached = top + target;
            float inf = Float.POSITIVE_INFINITY;
            equal(cached, ProfileV2ActionGeometry.visibleBottom(top, pad, total, target, cached, total, inf, 1),
                    "open actions");
            equal(top, ProfileV2ActionGeometry.visibleBottom(top, pad, top + pad, target, cached, total, inf, 1),
                    "collapsed row must not preserve stale action coordinates");
            equal(top, ProfileV2ActionGeometry.visibleBottom(top, pad, top + pad + target * .399f, target, cached, total, inf, 1),
                    "hidden glyph fade phase");
            equal(top + target * .41f, ProfileV2ActionGeometry.visibleBottom(top, pad, top + pad + target * .41f, target, cached, total, inf, 1),
                    "partially expanded row is limited by its current visible height");
            equal(top, ProfileV2ActionGeometry.visibleBottom(top, pad, total, target, cached, total, top - 1, 1),
                    "fully clipped row");
            equal(top + dp(30, density), ProfileV2ActionGeometry.visibleBottom(top, pad, total, target, cached, total, top + dp(30, density), 1),
                    "partial clip");
            equal(top, ProfileV2ActionGeometry.visibleBottom(top, pad, total, target, cached, total, inf, 0),
                    "zero row alpha");
            equal(top + dp(15, density), ProfileV2ActionGeometry.visibleBottom(top, pad, total, target, cached, top + dp(15, density), inf, 1),
                    "view resized shorter than cached rect");
            equal(top + dp(10, density), ProfileV2ActionGeometry.visibleBottom(top, pad, total, target, top + dp(10, density), total, inf, 1),
                    "retain actual shorter drawn rectangle");
        }
        System.out.println(checks + " profile V2 action geometry cases passed (real helper; no Android rendering).");
    }
}
