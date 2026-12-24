package org.telegram.ui.Components;

/** Screen-space policies shared by Profile V2 drawing, touch and accessibility. */
final class ProfileV2ActionGeometry {
    private ProfileV2ActionGeometry() {}

    static float pitch(int count, float width, float singleWidth, float minPitch, float margin, float gap) {
        if (count <= 0 || width <= 0f) return 0f;
        if (count == 1) return Math.min(width, singleWidth);
        // At regular widths retain the reference action spacing. On narrow
        // split-screen windows shrink evenly instead of clipping the outer ones.
        final float reference = Math.min(minPitch + gap,
                Math.max(minPitch, (width - margin - minPitch) / (count - 1)));
        return Math.min(reference, width / count);
    }

    static float visibleBottom(float top, float bottomPadding, float currentHeight,
                               float targetContentHeight, float cachedBottom, float viewBottom,
                               float clipBottom, float alpha) {
        final float contentHeight = Math.max(0f, currentHeight - bottomPadding - top);
        // The action glyphs and labels appear only after this threshold
        // in ProfileActionsView.onDraw. Never expose invisible action nodes.
        if (!(alpha > 0f) || !(targetContentHeight > 0f)
                || !(contentHeight > targetContentHeight * .4f)) return top;
        return Math.max(top, Math.min(Math.min(top + contentHeight, cachedBottom),
                Math.min(viewBottom, clipBottom)));
    }
}
