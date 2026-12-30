package org.telegram.ui.Components.yumior;

/** Pointer-independent recognizer. Semantic actions are committed only on a matching release. */
public final class YumiorOrbitGesture {
    public enum Axis { NONE, HORIZONTAL, VERTICAL }
    public enum Result { NONE, SELECT, ROTATE, TOGGLE, DETAILS }
    public static final float SLOP_DP = 10f, COMMIT_DP = 64f, AXIS_RATIO = 1.25f;
    private int pointerId = -1, item = -1;
    private boolean active;
    private Axis axis = Axis.NONE;
    private float startX, startY, lastX, lastY, dx, dy, vx, vy, maxTravel;
    private long lastWhen;

    public boolean begin(int pointerId, int itemIndex, float xDp, float yDp, long whenMillis) {
        if (active || pointerId < 0 || !Float.isFinite(xDp) || !Float.isFinite(yDp)) return false;
        this.pointerId = pointerId;
        item = itemIndex;
        startX = lastX = xDp;
        startY = lastY = yDp;
        lastWhen = whenMillis;
        dx = dy = vx = vy = maxTravel = 0f;
        axis = Axis.NONE;
        active = true;
        return true;
    }

    public boolean move(int id, float xDp, float yDp, long whenMillis) {
        if (!active || id != pointerId || !Float.isFinite(xDp) || !Float.isFinite(yDp) || whenMillis < lastWhen) return false;
        final long millis = whenMillis - lastWhen;
        if (millis > 1 && millis < 180) {
            final float dt = millis * .001f;
            final float blend = (float) -Math.expm1(-dt / .05f);
            vx += ((xDp - lastX) / dt - vx) * blend;
            vy += ((yDp - lastY) / dt - vy) * blend;
        } else if (millis >= 180) {
            vx = vy = 0f;
        }
        lastX = xDp; lastY = yDp; lastWhen = whenMillis;
        dx = xDp - startX; dy = yDp - startY;
        if (!Float.isFinite(dx) || !Float.isFinite(dy) || !Float.isFinite(vx) || !Float.isFinite(vy)) {
            vx = vy = 0f;
            return false;
        }
        maxTravel = Math.max(maxTravel, (float) Math.hypot(dx, dy));
        if (axis == Axis.NONE && maxTravel >= SLOP_DP) {
            if (Math.abs(dx) >= SLOP_DP && Math.abs(dx) >= AXIS_RATIO * Math.abs(dy)) axis = Axis.HORIZONTAL;
            else if (item >= 0 && Math.abs(dy) >= SLOP_DP && Math.abs(dy) >= AXIS_RATIO * Math.abs(dx)) axis = Axis.VERTICAL;
        }
        return true;
    }

    public Result finish(int id, float xDp, float yDp, long whenMillis) {
        if (!active || id != pointerId) return Result.NONE;
        if (!move(id, xDp, yDp, whenMillis)) {
            cancel();
            return Result.NONE;
        }
        active = false;
        if (axis == Axis.HORIZONTAL) return Result.ROTATE;
        if (axis == Axis.VERTICAL && armed()) return dy > 0 ? Result.TOGGLE : Result.DETAILS;
        if (axis == Axis.NONE && item >= 0 && maxTravel < SLOP_DP) return Result.SELECT;
        return Result.NONE;
    }

    public void cancel() { active = false; vx = vy = 0f; }
    public boolean isActive() { return active; }
    public boolean armed() { return axis == Axis.VERTICAL && Math.abs(dy) >= COMMIT_DP && Math.abs(dy) >= AXIS_RATIO * Math.abs(dx); }
    public Axis axis() { return axis; }
    public int pointerId() { return pointerId; }
    public int item() { return item; }
    public float dx() { return dx; }
    public float dy() { return dy; }
    public float vx() { return vx; }
    public float vy() { return vy; }
}
