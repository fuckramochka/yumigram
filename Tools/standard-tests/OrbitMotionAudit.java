package org.telegram.ui.Components.yumior;

/** Exercise the production transition/update clock under irregular frame cadence. */
public final class OrbitMotionAudit {
    private static int checks;
    private static void yes(boolean ok, String why) { checks++; if (!ok) throw new AssertionError(why); }
    private static void finite(YumiorOrbitMotion m) {
        yes(Float.isFinite(m.layerProgress()) && m.layerProgress() >= 0f && m.layerProgress() <= 1f, "bounded layer progress");
        yes(Float.isFinite(m.spinSpeed()) && m.spinSpeed() >= 0f && m.spinSpeed() <= 6f, "bounded spin speed");
        yes(Float.isFinite(m.ringAmount()) && m.ringAmount() >= 0f && m.ringAmount() <= 1f, "bounded ring deformation");
        yes(Float.isFinite(m.burstAmount()) && m.burstAmount() >= 0f && m.burstAmount() <= 1f, "bounded burst");
        yes(Float.isFinite(m.spinAngle()) && m.spinAngle() >= 0f && m.spinAngle() <= 2 * Math.PI, "bounded phase");
    }
    private static void advance(YumiorOrbitMotion m, float[] cadence, float seconds) {
        int i = 0;
        float elapsed = 0;
        while (elapsed < seconds) {
            float step = cadence[i++ % cadence.length];
            elapsed += step;
            m.step(step);
            finite(m);
        }
    }
    public static void main(String... ignored) {
        float[][] schedules = {{1f/60f}, {1f/120f}, {1f/90f}, {.006f,.020f,.011f,.032f}};
        for (float[] cadence : schedules) {
            YumiorOrbitMotion m = new YumiorOrbitMotion();
            yes(!m.isTransitioning() && !m.isChecking() && !m.hasUpdateMotion(), "initial idle");
            m.beginLayer(true);
            yes(m.layerDirection()==1 && m.isTransitioning() && m.layerProgress()==0f, "forward starts at zero");
            advance(m,cadence,.08f);
            yes(m.layerProgress()>0f && m.layerProgress()<1f, "spring progresses rather than snapping");
            float before=m.layerProgress(); m.step(Float.NaN); m.step(Float.POSITIVE_INFINITY); m.step(-1f); m.step(0f);
            yes(m.layerProgress()==before, "invalid elapsed does not change state");
            m.beginLayer(false);
            yes(m.layerDirection()==-1 && m.layerProgress()==0f && m.isTransitioning(), "back interrupts prior transition");
            advance(m,cadence,1.5f);
            yes(!m.isTransitioning() && m.layerProgress()==1f, "transition settles");
            m.beginLayer(true); m.stopVisuals();
            yes(m.layerProgress()==1f && !m.isTransitioning(), "hidden/reduced motion retires layer visuals");
            m.beginUpdate();
            advance(m,cadence,.25f);
            float speed=m.spinSpeed(), ring=m.ringAmount();
            yes(m.isChecking() && speed>1f && ring>.3f && m.burstAmount()==0f, "real request ramps up without fake success");
            m.beginUpdate(); yes(m.spinSpeed()==speed && m.ringAmount()==ring, "duplicate begin preserves ramp");
            advance(m,cadence,.6f);
            yes(m.spinSpeed()>speed && m.ringAmount()>ring && m.burstAmount()==0f, "continued checking accelerates");
            m.finishUpdate(false);
            yes(!m.isChecking() && m.burstAmount()==0f, "no update does not burst");
            float fast=m.spinSpeed();
            advance(m,cadence,.12f);
            yes(m.spinSpeed()<fast && m.spinSpeed()>0f && m.ringAmount()>0f, "no update decelerates continuously");
            advance(m,cadence,1.8f);
            yes(!m.hasUpdateMotion(), "no update settles");
            m.finishUpdate(true);
            yes(m.burstAmount()==0f && !m.hasUpdateMotion(), "stale success cannot create animation");
            m.beginUpdate(); m.finishUpdate(true);
            yes(m.burstAmount()==1f && !m.isChecking() && m.ringAmount()>0f, "fast true result has short real-result expansion");
            advance(m,cadence,.20f);
            yes(m.burstAmount()>0f && m.burstAmount()<1f, "success decays");
            float burst=m.burstAmount();
            m.finishUpdate(true); yes(m.burstAmount()==burst, "duplicate finish no second burst");
            advance(m,cadence,1.8f);
            yes(!m.hasUpdateMotion(), "successful result settles");
            m.beginUpdate(); advance(m,cadence,.4f); m.cancelUpdate();
            yes(!m.isChecking() && m.burstAmount()==0f, "failure/cancel not success");
            advance(m,cadence,1.8f);
            yes(!m.hasUpdateMotion(), "failed check settles");
            m.beginUpdate(); advance(m,cadence,.2f); m.stopVisuals();
            yes(m.isChecking() && !m.hasUpdateMotion() && m.spinAngle()==0f, "view motion retires independently from live request");
            m.finishUpdate(false); yes(!m.isChecking() && !m.hasUpdateMotion(), "hidden result no false burst");
            for (int i=0;i<400;i++) {
                m.beginLayer((i&1)==0); advance(m,cadence,.03f);
                if(i%10==0) { m.beginUpdate(); m.step(10_000f); finite(m); }
                if(i%10==1) m.finishUpdate(true);
                if(i%10==2) m.cancelUpdate();
            }
            m.reset();
            yes(!m.isChecking() && !m.isTransitioning() && !m.hasUpdateMotion() && m.spinAngle()==0f, "rapid switch retirement leaves clean state");
        }
        System.out.println("PASS "+checks+" actual orbit spring and update animation state assertions (no Android renderer)");
    }
}
