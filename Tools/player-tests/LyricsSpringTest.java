package org.telegram.ui.music;

public final class LyricsSpringTest {
    private static int checks;
    private static void check(boolean pass, String message) {
        checks++;
        if (!pass) throw new AssertionError(message);
    }
    private static void close(double a, double b, double tolerance, String message) {
        check(Math.abs(a-b) <= tolerance, message + ": " + a + " vs " + b);
    }

    public static void main(String[] args) {
        // Exact analytic integration is frame-rate independent, including irregular ticks.
        for (int hz : new int[]{30, 60, 90, 120, 144}) {
            LyricsSpring spring = new LyricsSpring(14, .45, 2);
            spring.reset(-240);
            spring.retarget(0);
            double last = spring.value();
            for (int i=1; i<=hz; i++) {
                spring.advance(1.0/hz);
                double elapsed = i/(double)hz;
                double exact = -240 * (1 + 14 * elapsed) * Math.exp(-14 * elapsed);
                close(spring.value(), exact, .45, "critical response " + hz);
                check(spring.value() >= last && spring.value() <= 0, "no overshoot from rest");
                last = spring.value();
            }
            check(!spring.moving() && spring.value()==0 && spring.velocity()==0, "settles " + hz);
        }
        LyricsSpring a = new LyricsSpring(18, .001, .01);
        LyricsSpring b = new LyricsSpring(18, .001, .01);
        a.reset(.34); b.reset(.34); a.retarget(1); b.retarget(1);
        for (double dt : new double[]{.010, .016, .013, .078, .023}) a.advance(dt);
        b.advance(.140);
        close(a.value(), b.value(), 1e-10, "irregular frames position");
        close(a.velocity(), b.velocity(), 1e-10, "irregular frames velocity");
        double old = a.value(), velocity = a.velocity();
        a.retarget(.34);
        close(a.value(), old, 0, "retarget position continuous");
        close(a.velocity(), velocity, 0, "retarget velocity continuous");
        a.retarget(.34);
        close(a.velocity(), velocity, 0, "same target never restarts");
        a.advance(0);
        close(a.value(), old, 0, "zero time no movement");
        for (int i=0; i<120; i++) a.advance(1.0/120);
        check(!a.moving() && a.value()==.34, "reversed target settled");
        a.retarget(1);
        a.advance(.151);
        check(!a.moving() && a.value()==1 && a.velocity()==0, "long stall snaps once");
        a.reset(.94); a.retarget(1); a.advance(.016);
        a.reset(.94);
        check(a.value()==.94 && a.velocity()==0 && !a.moving(), "reset recycled holder cancels history");
        LyricsSpring scroll = new LyricsSpring(14,.45,2);
        scroll.reset(-180); scroll.retarget(0); scroll.advance(.016);
        double v = scroll.velocity();
        scroll.rebase(-342.25);
        close(scroll.velocity(),v,0,"measured changing anchor preserves momentum");
        close(scroll.value(),-342.25,0,"measured position reconciled");
        System.out.println("LyricsSpring: " + checks + " analytic frame-rate, continuity, reversal, stall & reset assertions passed");
    }
}
