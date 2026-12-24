package org.telegram.messenger.yumigram.style;

/** Pixel geometry for the independent Profile V2 heading; no Android dependencies. */
public final class ProfileV2HeaderGeometry {

    public static final float NAME_BASE_DP = 17.5f;
    public static final float NAME_REST_SCALE = 28f / NAME_BASE_DP;
    public static final float NAME_COLLAPSED_SCALE = 17f / NAME_BASE_DP;

    // iOS header: status centre at +165, circles/24pt island at +192;
    // Android's action view supplies the first 8dp itself.
    public static final int IDENTITY_HEADER_OFFSET_DP = 184;
    public static final int ACTION_TOP_INSET_DP = 8;
    public static final int CONTENT_BAND_MAX_DP = 706;

    private ProfileV2HeaderGeometry() {}

    /** Compact style tokens cannot lift the actions into the fixed V2 identity block. */
    public static int restHeaderOffsetDp(int configuredOffsetDp) {
        return Math.max(IDENTITY_HEADER_OFFSET_DP, configuredOffsetDp);
    }

    /** The iOS profile content band depends on width, never tablet classification. */
    public static int expandedTitleBandWidth(int viewportPx, int maxBandPx) {
        return Math.max(1, Math.min(viewportPx, maxBandPx));
    }

    /** A music/balance island occupies the first 24dp of the existing 40dp extra strip.
     * Anchor it to the same actual header height and scroll as the actions. */
    public static float pillTop(float contentOrigin, float headerOnlyHeight, float scroll, float inset) {
        return contentOrigin + headerOnlyHeight - scroll + inset;
    }

    /** A title centred on the viewport must clear both pills, not just fit between them. */
    public static float centeredRoom(float viewport, float left, float right, float limit) {
        float center = viewport / 2f;
        return Math.max(0f, Math.min(limit, 2f * Math.min(center - left, right - center)));
    }

    /** The physical room between the two independent bar keys, including asymmetric pills. */
    public static float titleRoomWidth(float viewport, float left, float right) {
        if (!Float.isFinite(viewport) || !Float.isFinite(left) || !Float.isFinite(right)) return 0f;
        final float max = Math.max(0f, viewport);
        return Math.max(0f, Math.min(max, right) - Math.max(0f, left));
    }

    /** Keep a painted title centred if it fits there; otherwise slide only as far as needed.
     * Physical edges are intentional: Android's native controls determine left/right in either RTL or LTR. */
    public static float clampTitleCenter(float viewport, float left, float right, float desired, float paintedWidth) {
        if (!Float.isFinite(viewport) || viewport <= 0f) return 0f;
        if (!Float.isFinite(left) || !Float.isFinite(right)) return viewport / 2f;
        left = Math.max(0f, Math.min(viewport, left));
        right = Math.max(0f, Math.min(viewport, right));
        if (right <= left) return (left + right) / 2f;
        final float half = Math.min(right - left, Math.max(0f, Float.isFinite(paintedWidth) ? paintedWidth : 0f)) / 2f;
        final float target = Float.isFinite(desired) ? desired : viewport / 2f;
        return Math.max(left + half, Math.min(right - half, target));
    }

    /** Long/multiline names crossfade to the navigation bar instead of crossing either pill. */
    public static boolean needsNavigationTitle(float exactNameWidth, int nameLines, float centeredRoom) {
        return nameLines > 1 || exactNameWidth * NAME_COLLAPSED_SCALE > centeredRoom;
    }

    /** Convert the available painted width into positive layout pixels before scaling. */
    public static int unscaledWidth(float available, float scale) {
        if (Float.isNaN(available) || Float.isInfinite(available)
                || Float.isNaN(scale) || Float.isInfinite(scale) || scale <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.floor(available / scale));
    }

    /** Name wrapping uses the same full decoration reservation as SimpleTextView. */
    public static int nameLayoutWidth(float paintedWidth, float scale, int sideDrawables, int badgeReserve) {
        return Math.max(1, unscaledWidth(paintedWidth, scale)
                - Math.max(0, sideDrawables) - Math.max(0, badgeReserve));
    }

    /** Initial layout has no reliable old translation. Center the capped width, never
     * the entire intrinsic (possibly many-screen-wide) name. The name's pivot is 0. */
    public static float centeredNameTranslation(float viewport, float exactNameWidth,
                                                int layoutWidth, float scale, int leftMargin) {
        final float width = Math.max(0f, Math.min(exactNameWidth, Math.max(1, layoutWidth)));
        return viewport / 2f - leftMargin - width * scale / 2f;
    }

    /** With left pivot, screenX + layoutWidth * scale must not pass the right edge. */
    public static int remainingWidth(float rightEdge, float screenX, float scale) {
        return unscaledWidth(rightEdge - screenX, scale);
    }
}
