import org.telegram.ui.Components.yumior.YumiorOrbitPhysics;

/** Exact Stage update-transform math and actual contour envelope, no Android raster claim. */
public final class YumiorOrbitGeometryCheck {
    private static int assertions;
    private static void check(boolean ok, String label) {
        assertions++;
        if (!ok) throw new AssertionError(label);
    }
    public static void main(String[] args) {
        float[] points = new float[YumiorOrbitPhysics.CONTOUR_POINTS * 2];
        YumiorOrbitPhysics.Envelope envelope = new YumiorOrbitPhysics.Envelope();
        for (int width : new int[]{140,160,176,196,216,256,296,326,386,446}) {
            int stageHeight=Math.min(342,Math.max(296,width+32)), bottom=stageHeight-52;
            for (int count : new int[]{3,5,6}) for (int phase=0;phase<360;phase++) {
                YumiorOrbitPhysics p = new YumiorOrbitPhysics(count,0);
                p.resize(width,stageHeight-112,-52,bottom);
                p.beginSpin(); p.spinBy(phase*(float)(2*Math.PI/360)*138f); p.endSpin(0f,true);
                for (int i=0;i<count;i++) {
                    YumiorOrbitPhysics.Pose q=p.pose(i);
                    p.contour(i,.10f,points);
                    float tangent=(float)(Math.atan2(p.radiusY()*Math.cos(q.angle),-p.radiusX()*Math.sin(q.angle))-.04);
                    float c=(float)Math.cos(tangent),s=(float)Math.sin(tangent);
                    for(float ring:new float[]{.2f,.5f,.8f,1f}) {
                        float along=1f+1.30f*ring, across=1f-.42f*ring;
                        envelope.setTransformed(points,tangent,along,across);
                        float original=q.size*q.zoom*.5f;
                        float radius=envelope.radiusAtCenter(original,q.x,q.y,0,p.viewTop(),p.viewWidth(),p.viewBottom());
                        check(Float.isFinite(radius)&&radius>0f&&radius<=original+.001f,"fit radius");
                        for(int j=0;j<points.length;j+=2) {
                            float x=points[j], y=points[j+1];
                            float a=(c*x+s*y)*along,b=(-s*x+c*y)*across;
                            float px=q.x+radius*(c*a-s*b), py=q.y+radius*(s*a+c*b);
                            assertions++;
                            if (!(px>=1.8f && px<=width-1.8f && py>=-52+1.8f && py<=bottom-1.8f))
                                throw new AssertionError("ring clipped width="+width+" count="+count+" phase="+phase+" ring="+ring);
                        }
                    }
                }
            }
        }
        System.out.println("PASS "+assertions+" actual ring envelope fit assertions");
    }
}
