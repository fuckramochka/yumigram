import org.telegram.messenger.yumigram.style.ProfileV2PhotoFit;

/** Official iOS ProfilePhotoMetrics (119pt + 44pt) expressed in Android pixels. */
public final class ProfileV2PhotoFitCheck {
    private static int checked;
    private static void equal(boolean expected, boolean actual, String what) {
        checked++;
        if (expected != actual) throw new AssertionError(what + " expected " + expected + ", got " + actual);
    }
    private static int dp(int n, float d) { return (int) Math.ceil(n * d); }
    public static void main(String[] args) {
        equal(true, ProfileV2PhotoFit.fits(402, 874, 402, 163), "iPhone reference portrait");
        equal(false, ProfileV2PhotoFit.fits(874, 402, 674, 163), "landscape");
        equal(false, ProfileV2PhotoFit.fits(390, 500, 390, 163), "short Android portrait");
        equal(true, ProfileV2PhotoFit.fits(390, 553, 390, 163), "exact minimum room");
        equal(false, ProfileV2PhotoFit.fits(390, 552, 390, 163), "one point too short");
        equal(false, ProfileV2PhotoFit.fits(0, 874, 0, 163), "unmeasured viewport");
        equal(false, ProfileV2PhotoFit.fits(874, 0, 874, 163), "unmeasured height");
        equal(false, ProfileV2PhotoFit.fits(390, 553, 0, 163), "unmeasured photo");
        for (float density: new float[]{1f, 1.5f, 2f, 2.625f, 3.5f}) {
            for (boolean pill : new boolean[]{false,true}) {
            int reserve = dp(119,density) + dp(44,density) + (pill ? dp(40,density) : 0);
            for (int widthDp: new int[]{240,320,375,390,402,480,600,706,834,1024}) {
                int width = dp(widthDp,density);
                for (int delta=-8; delta<=8; delta++) {
                    int height=width+reserve+delta;
                    equal(delta>=0,ProfileV2PhotoFit.fits(width,height,width,reserve),"pixel boundary at density "+density);
                }
                equal(false,ProfileV2PhotoFit.fits(width+1,width,width-1,reserve),"landscape even when smaller content band");
                // Width may differ if a host places the photo in a narrower content band.
                int band = Math.max(1,width-reserve);
                equal(true,ProfileV2PhotoFit.fits(width,width,band,reserve),"square viewport with narrower fitting photo");
            }
        }
        }
        System.out.println(checked + " profile photo-fit assertions passed.");
    }
}
