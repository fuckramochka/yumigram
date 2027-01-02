import org.telegram.ui.Components.yumior.YumiorOrbitPhysics;

/** Regression against Y1's actual source too: no new helper APIs required. */
public final class YumiorOrbitBoundsRegression {
    private static int assertions;
    private static final float[] CONTOUR = new float[YumiorOrbitPhysics.CONTOUR_POINTS * 2];
    private static final float TOP = -52f;

    private static void check(boolean ok, String label) {
        assertions++;
        if (!ok) throw new AssertionError(label);
    }

    private static void within(YumiorOrbitPhysics p, int width, int bottom, String label) {
        for (int i = 0; i < p.count(); i++) {
            YumiorOrbitPhysics.Pose q = p.pose(i);
            float radius = q.size * q.zoom / 2f;
            check(Float.isFinite(radius) && radius > 0f, label + " finite radius");
            // Includes the real selected outline rather than an idle circle.
            p.contour(i, .09f, CONTOUR);
            for (int j = 0; j < CONTOUR.length; j += 2) {
                float x = q.x + radius * CONTOUR[j], y = q.y + radius * CONTOUR[j + 1];
                assertions++;
                if (!(x >= .9f && x <= width - .9f && y >= TOP + .9f && y <= bottom - .9f))
                    throw new AssertionError(label + " offstage contour " + i + " x=" + x + " y=" + y);
            }
        }
    }

    private static YumiorOrbitPhysics phase(int width, int stageHeight, int count, int angularStep, int samples) {
        YumiorOrbitPhysics p = new YumiorOrbitPhysics(count, 0);
        p.resize(width, stageHeight - 112, stageHeight - 52);
        p.beginSpin();
        p.spinBy(angularStep * (float)(2 * Math.PI / samples) * 138f);
        p.endSpin(0f, true);
        return p;
    }

    public static void main(String[] args) {
        for (int width : new int[]{140, 160, 176, 196, 216, 256, 296, 326, 386, 446}) {
            int height = Math.min(342, Math.max(296, width + 32)), bottom = height - 52;
            for (int count : new int[]{3, 5, 6}) for (int step = 0; step < 360; step++) {
                YumiorOrbitPhysics p = phase(width, height, count, step, 360);
                for (int i = 0; i < count; i++) {
                    YumiorOrbitPhysics.Pose q = p.pose(i);
                    check(p.hit(q.x, q.y) == i, "center occluded width=" + width + " count=" + count + " phase=" + step + " i=" + i);
                }
                within(p, width, bottom, "rest width=" + width + " count=" + count + " phase=" + step);
            }
        }
        for (int width : new int[]{160, 196, 256, 326, 386}) {
            int height = Math.min(342, Math.max(296, width + 32)), bottom = height - 52;
            for (int step = 0; step < 36; step++) for (int index = 0; index < 6; index++)
                for (int dy : new int[]{-150, -96, -64, 64, 96, 150}) for (int dx : new int[]{-32, 0, 32}) {
                    YumiorOrbitPhysics p = phase(width, height, 6, step, 36);
                    p.begin(index);
                    p.drag(dx,dy);
                    for (int i=0; i<12; i++) p.step(1f/60f);
                    within(p,width,bottom,"held width=" + width + " phase=" + step + " dx=" + dx + " dy=" + dy);
                    p.release(3f*dx, 4f*dy, false);
                    for (int frame=0; frame<30; frame++) {
                        p.step(1f/60f);
                        if (frame % 5 == 0) within(p,width,bottom,"return width=" + width + " frame=" + frame);
                    }
                }
        }
        System.out.println("PASS "+assertions+" exact contour/hit/drag/return bounds assertions");
    }
}
