import org.telegram.ui.Components.yumior.YumiorOrbitPhysics;

/** Regression: retire or pause a moving orbit without permanently compressing its indexed slots. */
public final class YumiorOrbitLifecycleCheck {
    private static final float TAU = (float)(Math.PI * 2);
    private static int assertions;
    private static void check(boolean ok, String description) {
        assertions++;
        if (!ok) throw new AssertionError(description);
    }
    private static float angle(float a) {
        return (float)Math.atan2(Math.sin(a), Math.cos(a));
    }
    private static void near(float a, float b, float epsilon, String description) {
        check(Math.abs(a-b) <= epsilon, description+": "+a+" != "+b);
    }
    private static void tick(YumiorOrbitPhysics m, int frames) {
        for (int i=0; i<frames; i++) m.step(1f/60);
    }
    private static float minGap(YumiorOrbitPhysics m) {
        float min = Float.POSITIVE_INFINITY;
        for (int i=0; i<m.count(); i++)
            for (int j=i+1; j<m.count(); j++)
                min = Math.min(min, Math.abs(angle(m.pose(i).angle - m.pose(j).angle)));
        return min;
    }
    private static void canonical(YumiorOrbitPhysics m, String description) {
        near(minGap(m), TAU/m.count(), .002f, description+" minimum gap; count="+m.count());
        for (int i=0; i<m.count(); i++) {
            int next=(i+1)%m.count();
            near(angle(m.pose(next).angle-m.pose(i).angle-TAU/m.count()), 0, .002f,
                    description+" indexed slot order");
        }
    }
    private static void fling(YumiorOrbitPhysics m, int i) {
        // Derive actual tangent from the observed orbit pose. High but admitted velocity.
        float c=(float)Math.cos(m.pose(i).angle), s=(float)Math.sin(m.pose(i).angle);
        final float roll=-.04f, rc=(float)Math.cos(roll), rs=(float)Math.sin(roll);
        float tx=-m.radiusX()*s*rc-m.radiusY()*c*rs;
        float ty=-m.radiusX()*s*rs+m.radiusY()*c*rc;
        m.begin(i);
        m.release(tx*8f, ty*8f, false);
        tick(m, 20); // lifecycle interruption before the spring has settled
    }
    private static void stopCases() {
        for (int n=2; n<=8; n++) {
            YumiorOrbitPhysics m=new YumiorOrbitPhysics(n,n/2);
            m.resize(390,228,300);
            canonical(m,"initial slots");
            for (int cycle=0; cycle<16; cycle++) {
                fling(m,cycle%n);
                int selected=m.selected();
                float anchor=m.pose(selected).angle;
                m.stop(); // same lifecycle primitive as stage focus-loss/detach
                canonical(m,"retired fling "+cycle);
                check(m.selected()==selected,"selected identity survives stop");
                near(angle(m.pose(selected).angle-anchor),0,.0001f,"selected anchor remains continuous");
                for (int i=0; i<n; i++) {
                    YumiorOrbitPhysics.Pose p=m.pose(i);
                    check(!p.held&&!p.returning,"retired body has no input/return ownership");
                    near(p.x,p.homeX,.0001f,"settled x");
                    near(p.y,p.homeY,.0001f,"settled y");
                }
                tick(m,4);
                canonical(m,"reopened slots");
            }
            // Stop while a selected body is held: preserve angular anchor, discard pull.
            int selected=m.selected(); m.begin(selected); m.drag(0,95); tick(m,30);
            float heldAngle=m.pose(selected).angle;
            m.stop(); canonical(m,"retired held body");
            near(angle(m.pose(selected).angle-heldAngle),0,.0001f,"held anchor remains continuous");
            m.resize(320,210,280);
            canonical(m,"resized after retirement");
        }
    }
    private static void reducedCases() {
        for (int n=2; n<=8; n++) {
            YumiorOrbitPhysics m=new YumiorOrbitPhysics(n,0);
            m.resize(390,228,300);
            for (int cycle=0; cycle<4; cycle++) {
                fling(m,cycle%n);
                float[] angles=new float[n];
                for (int i=0; i<n; i++) angles[i]=m.pose(i).angle;
                m.setReducedMotion(true);
                for (int i=0; i<n; i++)
                    near(angle(m.pose(i).angle-angles[i]),0,.0001f,"motion policy preserves exact angles");
                tick(m,100);
                for (int i=0; i<n; i++)
                    near(angle(m.pose(i).angle-angles[i]),0,.0001f,"reduced orbit stays stationary");
                m.setReducedMotion(false);
                tick(m,1200);
                canonical(m,"restored motion settles to indexed slots");
            }
            // A reduced-motion stop retires old fling offsets without accidentally restarting motion.
            fling(m,0); m.setReducedMotion(true); m.stop();
            canonical(m,"stopped while reduced");
            float anchor=m.pose(0).angle; tick(m,30);
            near(m.pose(0).angle,anchor,0,"stopped reduced orbit stays still");
        }
    }
    public static void main(String[] args) {
        if (args.length==0 || args[0].equals("stop")) stopCases();
        if (args.length==0 || args[0].equals("reduced")) reducedCases();
        System.out.println("PASS "+assertions+" actual orbit lifecycle assertions");
    }
}
