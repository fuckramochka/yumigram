package org.telegram.ui.Components.glass;

/** Keeps one readable label size across the MD3 phone bar, including the selected bold state. */
final class Md3NavigationLabelSizing {
    private Md3NavigationLabelSizing() {}

    static float fit(float requestedPx, float readableFloorPx, float widthAtRequestedPx,
                     int heightAtRequestedPx, int availableWidthPx, int availableHeightPx) {
        if (requestedPx <= 0f || availableWidthPx <= 0 || availableHeightPx <= 1) return requestedPx;
        float widthFit = requestedPx * Math.min(1f, availableWidthPx / Math.max(1f, widthAtRequestedPx));
        // One pixel remains for rounding the fitted font metrics in TextView.
        float heightFit = requestedPx * Math.min(1f, (availableHeightPx - 1f) / Math.max(1, heightAtRequestedPx));
        return Math.min(heightFit, Math.max(Math.min(requestedPx, readableFloorPx), widthFit));
    }
}
