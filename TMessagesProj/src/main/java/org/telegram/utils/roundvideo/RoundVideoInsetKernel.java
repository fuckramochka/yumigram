package org.telegram.utils.roundvideo;

/** Fixed-shape, optional pure offset geometry. The renderer owns every buffer
 * and retains its exact Java fallback and path/cache lifecycle. */
final class RoundVideoInsetKernel {
    private static final int N = 512;
    private float[] rays;
    private boolean unavailable;

    boolean tryOffset(float[] edge,float cx,float cy,float inset,float[] scratch,float[] out) {
        if(unavailable||edge==null||scratch==null||out==null||edge==scratch||edge==out||scratch==out
                ||edge.length!=N*2||scratch.length!=N*2||out.length!=N*2
                ||!Float.isFinite(cx)||!Float.isFinite(cy)||!Float.isFinite(inset)||inset<=0)return false;
        if(rays==null)rays=new float[N*3];
        prepare(edge,cx,cy,inset,scratch,rays);
        try {
            if(nativeProject(edge,scratch,rays,cx,cy,inset,out))return true;
        } catch(UnsatisfiedLinkError missing) {
            // Older app binary or optional Rust capability.
        }
        unavailable=true; // don't retry JNI/prepare on each morph frame
        return false;
    }

    /** Java owns the original Math.hypot rounding of normals and rays. */
    static void prepare(float[] edge,float cx,float cy,float inset,float[] scratch,float[] rays) {
        final int n = edge.length / 2;
        for (int i = 0; i < n; i++) {
            final int prev = (i + n - 1) % n, next = (i + 1) % n;
            float nx = -(edge[next * 2 + 1] - edge[prev * 2 + 1]);
            float ny = edge[next * 2] - edge[prev * 2];
            final float length = (float) Math.hypot(nx, ny);
            if (length > 0) {
                nx /= length;
                ny /= length;
            }
            if (nx * (cx - edge[i * 2]) + ny * (cy - edge[i * 2 + 1]) < 0) {
                nx = -nx;
                ny = -ny;
            }
            scratch[i * 2] = edge[i * 2] + nx * inset;
            scratch[i * 2 + 1] = edge[i * 2 + 1] + ny * inset;
        }
        for (int i=0;i<n;i++){
            final float dx=edge[i*2]-cx,dy=edge[i*2+1]-cy;
            final float radius=(float)Math.hypot(dx,dy);
            rays[i*3]=radius;
            rays[i*3+1]=radius<=inset?0:dx/radius;
            rays[i*3+2]=radius<=inset?0:dy/radius;
        }
    }

    static native boolean nativeProject(float[] edge,float[] scratch,float[] rays,
                                        float cx,float cy,float inset,float[] out);
}
