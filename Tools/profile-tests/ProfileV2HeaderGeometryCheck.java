import org.telegram.messenger.yumigram.style.ProfileV2HeaderGeometry;

public final class ProfileV2HeaderGeometryCheck {
    private static int assertions;

    private static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }

    private static void near(float expected, float actual, String message) {
        check(Math.abs(expected - actual) < 0.001f, message + ": " + actual);
    }

    public static void main(String[] args) {
        near(28f, ProfileV2HeaderGeometry.NAME_BASE_DP * ProfileV2HeaderGeometry.NAME_REST_SCALE, "iOS rest title");
        near(17f, ProfileV2HeaderGeometry.NAME_BASE_DP * ProfileV2HeaderGeometry.NAME_COLLAPSED_SCALE, "iOS nav title");
        near(80f, ProfileV2HeaderGeometry.centeredRoom(320, 64, 200, 180), "wide right pill");
        near(80f, ProfileV2HeaderGeometry.centeredRoom(320, 120, 256, 180), "wide left pill");
        near(0f, ProfileV2HeaderGeometry.centeredRoom(220, 120, 200, 180), "no centered title room");
        near(180f, ProfileV2HeaderGeometry.centeredRoom(500, 64, 420, 180), "title cap");
        near(170f, ProfileV2HeaderGeometry.remainingWidth(296, 24, 1.6f), "scale applies after subtracting X");
        near(1f, ProfileV2HeaderGeometry.remainingWidth(296, 298, 1.6f), "offscreen remains positive");
        near(1f, ProfileV2HeaderGeometry.unscaledWidth(100, 0f), "zero-scale transition");
        near(1f, ProfileV2HeaderGeometry.unscaledWidth(Float.NaN, 1f), "unmeasured transition");
        check(!ProfileV2HeaderGeometry.needsNavigationTitle(75f, 1, 80f), "short name keeps centered title");
        check(ProfileV2HeaderGeometry.needsNavigationTitle(200f, 1, 80f), "long unbroken name crossfades");
        check(ProfileV2HeaderGeometry.needsNavigationTitle(75f, 2, 160f), "multiline name crossfades");
        check(ProfileV2HeaderGeometry.needsNavigationTitle(95f, 1, 80f), "badge width included in collision");
        check(ProfileV2HeaderGeometry.needsNavigationTitle(1f, 1, 0f), "no title room");
        for (float density : new float[]{1f,1.5f,2f,3f}) {
            for (int width : new int[]{240,280,320,360,390,430,600,706,900}) {
                float viewport = width * density;
                for (int left : new int[]{46,64,112,148}) {
                    for (int right : new int[]{46,64,112,148}) {
                        float x0 = left * density, x1 = viewport - right * density;
                        float room = ProfileV2HeaderGeometry.centeredRoom(viewport, x0, x1, 180 * density);
                        check(room >= 0 && room <= 180*density + .01f, "bounded toolbar room");
                        if (room > 0) {
                            check((viewport - room) / 2f >= x0 - .01f, "left pill clearance");
                            check((viewport + room) / 2f <= x1 + .01f, "right pill clearance");
                        }
                        for (float scale : new float[]{17f/17.5f, 1f, 17f/13.5f, 28f/17.5f}) {
                            int measured = ProfileV2HeaderGeometry.unscaledWidth(room, scale);
                            check(measured > 0, "non-negative measure spec");
                            if (room >= scale) check(measured * scale <= room + .01f, "painted content fits");
                        }
                    }
                }
                float x = 24*density;
                float rightEdge = viewport - 24*density;
                int available = ProfileV2HeaderGeometry.remainingWidth(rightEdge, x, 1.6f);
                check(available > 0 && x + available * 1.6f <= rightEdge + .01f, "expanded bounds");
            }
        }
        // Compare a 402pt iPhone reference at row center 86: status 251, button top 278, first card 377.
        int referenceStatusCenter = 86 + 165;
        int effectiveOffset = ProfileV2HeaderGeometry.restHeaderOffsetDp(184);
        int referenceActionTop = 86 + effectiveOffset + ProfileV2HeaderGeometry.ACTION_TOP_INSET_DP;
        near(251, referenceStatusCenter, "reference status center");
        near(278, referenceActionTop, "reference action top");
        near(377, referenceActionTop + 99, "reference card top");
        near(278, ProfileV2HeaderGeometry.pillTop(86, effectiveOffset, 0, 8), "reference island top");
        near(312, ProfileV2HeaderGeometry.pillTop(86, effectiveOffset + 34, 0, 8), "reference two-line island top");
        for (int configured : new int[]{148,176,184,188,204,220}) {
            int actual = ProfileV2HeaderGeometry.restHeaderOffsetDp(configured);
            check(actual >= 184 && actual >= configured, "identity-safe variant floor");
            if (configured >= 184) near(configured, actual, "larger variant offsets preserved");
            for (float density : new float[]{1f,1.25f,1.5f,2f,3f,4f}) {
                int actionBarHeight = (int) Math.ceil(56 * density);
                int statusBar = (int) Math.ceil(24 * density);
                int contentOrigin = statusBar + actionBarHeight;
                float rowCenter = statusBar + actionBarHeight / 2f;
                for (int lines : new int[]{1,2}) {
                    int nameExtra = (int) Math.ceil((lines - 1) * 34 * density);
                    int identityHeight = (int) Math.ceil(actual * density) - actionBarHeight / 2 + nameExtra;
                    int inset = (int) Math.ceil(ProfileV2HeaderGeometry.ACTION_TOP_INSET_DP * density);
                    float statusCenter = rowCenter + (int) Math.ceil(165*density) + nameExtra;
                    float atRest = ProfileV2HeaderGeometry.pillTop(contentOrigin, identityHeight, 0, inset);
                    check(atRest >= statusCenter + 27*density - 1f, "status-to-action/pill separation");
                    int pillStrip = (int) Math.ceil(40 * density);
                    int pillHeight = (int) Math.ceil(24 * density);
                    check(atRest + pillHeight <= atRest + pillStrip - 15*density + 1f, "island clears actions");
                    for (float scrollDp : new float[]{0,0.5f,30,102,135,170}) {
                        float scroll = scrollDp * density;
                        float y = ProfileV2HeaderGeometry.pillTop(contentOrigin, identityHeight, scroll, inset);
                        near(atRest - scroll, y, "pill follows same scroll without an offset snap");
                    }
                }
                for (int width : new int[]{280,320,402,706,874,1024}) {
                    int available = (int) Math.ceil(width*density);
                    int cap = (int) Math.ceil(ProfileV2HeaderGeometry.CONTENT_BAND_MAX_DP*density);
                    near(Math.min(available,cap), ProfileV2HeaderGeometry.expandedTitleBandWidth(available,cap),
                            "width-only cap, including unfolded/vast phone");
                }
            }
        }
        // At 320dp, the real SimpleTextView subtracts a 20px badge after the
        // 272px painted band is converted to its unscaled 170px width.
        int oldWidth = ProfileV2HeaderGeometry.unscaledWidth(272, 1.6f);
        near(170, oldWidth, "old wrap allowance");
        near(150, ProfileV2HeaderGeometry.nameLayoutWidth(272, 1.6f, 0, 20), "actual badge reservation");
        check(160 <= oldWidth && 160 > ProfileV2HeaderGeometry.nameLayoutWidth(272, 1.6f, 0, 20),
                "badge can trigger second row; reserve 34dp in header");
        // Initial chat-header offset must not shrink the title or center its
        // entire intrinsic width outside the viewport.
        float init = ProfileV2HeaderGeometry.centeredNameTranslation(320, 500, 170, 1.6f, 109);
        near(24, init + 109, "first-load long title left");
        near(296, init + 109 + 170*1.6f, "first-load long title right");
        for (float density : new float[]{1,1.5f,2,2.625f,3.5f}) {
            for (int viewportDp : new int[]{240,280,320,402,480,674,706,874,1024}) {
                int viewport=(int)Math.ceil(viewportDp*density);
                int band=ProfileV2HeaderGeometry.expandedTitleBandWidth(viewport,(int)Math.ceil(706*density));
                float painted=band-(int)Math.ceil(48*density);
                for (float scale : new float[]{17f/17.5f,1.2f,28f/17.5f}) {
                    int capped=ProfileV2HeaderGeometry.unscaledWidth(painted,scale);
                    for(int sideDp : new int[]{0,12,26,44}) for(int badgeDp : new int[]{0,12,20,32}) {
                        int side=(int)Math.ceil(sideDp*density), badge=(int)Math.ceil(badgeDp*density);
                        int actual=ProfileV2HeaderGeometry.nameLayoutWidth(painted,scale,side,badge);
                        near(Math.max(1,capped-side-badge),actual,"wrap reserve matches actual view");
                        for(float intrinsic:new float[]{0.5f*capped,capped,2*capped,10*capped}) {
                            int margin=(int)Math.ceil(109*density);
                            float translation=ProfileV2HeaderGeometry.centeredNameTranslation(viewport,intrinsic,capped,scale,margin);
                            float width=Math.min(intrinsic,capped)*scale;
                            near(viewport/2f,margin+translation+width/2f,"center preserved across all geometry variants");
                            check(margin+translation>= (viewport-painted)/2f-.02f,"first-load left band");
                            check(margin+translation+width <= (viewport+painted)/2f+.02f,"first-load right band");
                        }
                    }
                }
            }
        }
        System.out.println(assertions + " Profile V2 header geometry assertions passed.");
    }
}
