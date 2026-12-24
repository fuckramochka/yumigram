package org.telegram.messenger.yumigram.style;

/** Horizontal text geometry inside Profile V2's expanded photo. All values are pixels. */
public final class ProfileV2PhotoTitleGeometry {
    private ProfileV2PhotoTitleGeometry() {}

    public static float translation(float bandLeft, float bandRight, float inset,
                                    float left, float pivot, float scale, float contentOffset,
                                    float contentWidth, float groupLeading) {
        final float center = (bandLeft + bandRight) / 2f;
        final float width = Math.max(0, contentWidth) * scale;
        // A star rating or fallback-photo marker precedes the subtitle; center the group.
        final float leading = Math.max(0, groupLeading);
        final float min = bandLeft + inset + leading;
        final float max = bandRight - inset - width;
        final float ideal = center + (leading - width) / 2f;
        final float start = max >= min ? Math.max(min, Math.min(max, ideal)) : ideal;
        return start - left - pivot - (contentOffset - pivot) * scale;
    }

    public static int cappedLayoutWidth(float bandWidth, float inset, float leading, float scale,
                                        int padding, int requested) {
        int safe = Math.max(1, (int) Math.floor((bandWidth - inset * 2 - leading) / Math.max(0.01f, scale)) + padding);
        return requested > 0 ? Math.min(requested, safe) : safe;
    }

    public static float contentWidth(float exact, int requested, int measured, int padding) {
        int cap = requested > 0 ? requested : Integer.MAX_VALUE;
        if (measured > 0) cap = Math.min(cap, measured);
        return Math.max(0, Math.min(exact, Math.max(0, cap - padding)));
    }

    public static float interpolate(float rest, float expanded, float fraction) {
        return rest + (expanded - rest) * Math.max(0, Math.min(1, fraction));
    }
}
