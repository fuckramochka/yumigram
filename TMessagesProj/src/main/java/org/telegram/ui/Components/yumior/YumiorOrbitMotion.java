package org.telegram.ui.Components.yumior;

/**
 * View-thread visual state for transitions between orbit layers and real update requests.
 * It does not own requests, navigation, settings, or touches. The caller advances time
 * only while its view is visible; an interrupted transition can be retired without
 * changing the current logical layer. No callbacks or allocations are made per frame.
 */
public final class YumiorOrbitMotion {
    private static final float TAU = (float) (Math.PI * 2);
    private float layer = 1f, layerVelocity;
    private int direction = 1;
    private boolean checking;
    private float speed, ring, angle, burst;

    public void beginLayer(boolean forward) {
        direction = forward ? 1 : -1;
        layer = layerVelocity = 0f;
    }

    public float layerProgress() { return clamp(layer, 0f, 1f); }
    public boolean isTransitioning() { return layer != 1f || layerVelocity != 0f; }
    public int layerDirection() { return direction; }

    public void finishLayer() { layer = 1f; layerVelocity = 0f; }

    public boolean isChecking() { return checking; }
    public float spinSpeed() { return speed; }
    public float spinAngle() { return angle; }
    public float ringAmount() { return ring; }
    public float burstAmount() { return burst; }

    /** Only a newly begun request enters the checking state. */
    public void beginUpdate() {
        if (checking) return;
        checking = true;
        burst = 0f;
    }

    /** A stale/duplicate completion cannot trigger another success burst. */
    public void finishUpdate(boolean available) {
        if (!checking) return;
        checking = false;
        if (available) {
            // A fast real response still has a short, legible expansion, not a fake wait.
            speed = Math.max(speed, 2.6f);
            ring = Math.max(ring, .72f);
            burst = 1f;
        }
    }

    public void cancelUpdate() {
        checking = false;
        burst = 0f;
    }

    public boolean hasUpdateMotion() {
        return speed != 0f || ring != 0f || burst != 0f;
    }

    /** Retire visual work on visibility/reduced-motion changes; request state stays owned. */
    public void stopVisuals() {
        finishLayer();
        clearUpdateVisuals();
    }

    public void clearUpdateVisuals() { speed = ring = angle = burst = 0f; }

    /** Hard cancellation on a different logical layer, not on every content refresh. */
    public void reset() {
        checking = false;
        stopVisuals();
    }

    public void step(float elapsed) {
        if (!Float.isFinite(elapsed) || elapsed <= 0f) return;
        final float dt = Math.min(elapsed, 1f / 30f);
        if (isTransitioning()) {
            // Small bounded integration steps keep a slightly underdamped spring stable
            // on 60Hz, 120Hz and irregular rendering schedules.
            int steps = Math.max(1, (int) Math.ceil(dt * 120f));
            float h = dt / steps;
            for (int i = 0; i < steps; i++) {
                layerVelocity += (260f * (1f - layer) - 27f * layerVelocity) * h;
                layer += layerVelocity * h;
            }
            if (layer >= .999f && Math.abs(layerVelocity) < .05f) finishLayer();
        }
        if (checking || hasUpdateMotion()) {
            float target = checking ? 5.8f : 0f;
            speed += (target - speed) * response(dt, checking ? .19f : .16f);
            ring += ((checking ? 1f : 0f) - ring) * response(dt, checking ? .26f : .17f);
            if (!checking && speed < .035f) speed = 0f;
            if (!checking && ring < .005f) ring = 0f;
            angle = (angle + speed * dt) % TAU;
            burst = Math.max(0f, burst - dt / .40f);
        }
    }

    private static float response(float dt, float tau) { return (float) -Math.expm1(-dt / tau); }
    private static float clamp(float x, float min, float max) { return Math.max(min, Math.min(max, x)); }
}
