package org.telegram.ui.Components.yumior;

public final class OrbitGestureAudit {
    private static int checks;
    private static void yes(boolean pass, String msg) {
        checks++;
        if (!pass) throw new AssertionError(msg);
    }
    private static final int POINTER = 17, ITEM = 3;
    private static YumiorOrbitGesture.Result finish(float x, float y) {
        YumiorOrbitGesture g = new YumiorOrbitGesture();
        g.begin(POINTER, ITEM, 100f, 100f, 1000L);
        g.move(POINTER, 100f + x, 100f + y, 1060L);
        YumiorOrbitGesture.Result result = g.finish(POINTER, 100f + x, 100f + y, 1080L);
        yes(!g.isActive(), "finish retires owner");
        yes(g.finish(POINTER,100f+x,100f+y,1090L) == YumiorOrbitGesture.Result.NONE, "duplicate release not dispatched");
        return result;
    }
    public static void main(String[] args) {
        YumiorOrbitGesture.Result R;
        // Multiple frame counts, release-only thresholds, axis ratios, no action from ambiguous diagonal.
        for (float y : new float[]{64f, 75f, 120f}) {
            for (float x : new float[]{-12f,0f,12f}) {
                yes(finish(x,y)==YumiorOrbitGesture.Result.TOGGLE, "positive committed pull");
                yes(finish(x,-y)==YumiorOrbitGesture.Result.DETAILS, "negative committed pull");
            }
        }
        for (float y : new float[]{-63f,-44f,-16f,16f,44f,63f}) {
            yes(finish(1,y)==YumiorOrbitGesture.Result.NONE, "subthreshold release cannot mutate");
        }
        for (float x : new float[]{-500f,-75f,75f,500f}) {
            yes(finish(x,10)==YumiorOrbitGesture.Result.ROTATE, "horizontal rotates only");
        }
        yes(finish(0,0)==YumiorOrbitGesture.Result.SELECT, "tap selects only");
        yes(finish(80,80)==YumiorOrbitGesture.Result.NONE, "ambiguous diagonal no action");
        YumiorOrbitGesture g = new YumiorOrbitGesture();
        for (int i=0;i<20;i++) {
            g.begin(POINTER, ITEM, 100f,100f,1000L);
            g.move(POINTER,100f,188f,1020L);
            g.move(POINTER,100f,130f,1060L);
            R=g.finish(POINTER,100f,130f,1080L);
            yes(R==YumiorOrbitGesture.Result.NONE, "retreat below threshold");
            g.begin(POINTER, ITEM, 100f,100f,1000L);
            g.move(POINTER,100f,188f,1020L);
            g.cancel();
            yes(!g.isActive(), "cancel retires owner");
            yes(g.finish(POINTER,100f,188f,1080L)==YumiorOrbitGesture.Result.NONE,"cancel no mutation");
            g.begin(POINTER, -1,100f,100f,1000L);
            g.move(POINTER,100f,188f,1020L);
            yes(g.finish(POINTER,100f,188f,1080L)==YumiorOrbitGesture.Result.NONE,"blank pull no mutation");
        }
        // Owner mismatch, no fabricated velocity.
        g.begin(POINTER, ITEM,100f,100f,1000L);
        g.move(POINTER, 100f,188f,1020L);
        yes(g.finish(7,100f,188f,1040L)==YumiorOrbitGesture.Result.NONE,"foreign pointer cannot commit");
        g.cancel();
        // A real final UP may carry threshold crossing without a prior MOVE at that coordinate.
        g.begin(POINTER, ITEM,100f,100f,1000L);
        g.move(POINTER,100f,153f,1020L);
        yes(g.finish(POINTER,100f,175f,1040L)==YumiorOrbitGesture.Result.TOGGLE,"final release coordinate evaluated");
        System.out.println("PASS "+checks+" actual native gesture checks");
    }
}
