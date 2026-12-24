package org.telegram.ui;

/** Pixel-stable settling for the two Profile V2 header resting points. */
final class ProfileV2HeaderMotion {
    private ProfileV2HeaderMotion() {
    }

    static int settleDistance(int headerHeight, int firstRowTop, float collapsedScroll,
            float hiddenScroll, float velocityY) {
        final int offset = Math.max(0, headerHeight - firstRowTop);
        final int hiddenOffset = Math.round(hiddenScroll);

        // The first row can scroll above the list's origin; extraHeight is clamped to zero there.
        // Once the header is hidden, let content scrolling/flinging run undisturbed.
        // Round the resting point before comparing it to the actual pixel offset.
        if (offset >= hiddenOffset) {
            return 0;
        }

        // VelocityTracker measures finger movement: downward is positive, scroll is opposite.
        final float projectedOffset = Math.max(0f, offset - .2f * velocityY);
        final int target = projectedOffset < collapsedScroll * .5f ? 0 : hiddenOffset;
        return target - offset;
    }
}
