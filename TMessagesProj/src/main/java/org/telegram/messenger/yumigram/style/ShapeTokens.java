package org.telegram.messenger.yumigram.style;

/**
 * Geometry and size tokens, in density-independent pixels.
 *
 * <p>Values are read through {@link UiStyleManager#shapes()}. Component owners apply their own
 * metrics. {@link #sizeScale} is retained for compatibility but never scales global dp
 * conversion, which would also resize unrelated and system-facing UI.</p>
 */
public final class ShapeTokens {

    /** Legacy compatibility value. Component-local metrics supersede global size scaling. */
    public final float sizeScale;
    public final int bubbleRadius;
    public final int bubbleNearRadius;
    /** 1f = full circle, smaller values = squircle. */
    public final float avatarCornerFraction;
    public final int sectionPadding;
    public final int sectionRadius;
    public final int cardRadius;
    public final int buttonRadius;
    public final int sheetRadius;
    public final int inputRadius;
    public final int strokeWidth;
    public final int fabRadius;

    public ShapeTokens(float sizeScale, int bubbleRadius, int bubbleNearRadius, float avatarCornerFraction,
                       int sectionPadding, int sectionRadius, int cardRadius, int buttonRadius,
                       int sheetRadius, int inputRadius, int strokeWidth, int fabRadius) {
        this.sizeScale = sizeScale;
        this.bubbleRadius = bubbleRadius;
        this.bubbleNearRadius = bubbleNearRadius;
        this.avatarCornerFraction = avatarCornerFraction;
        this.sectionPadding = sectionPadding;
        this.sectionRadius = sectionRadius;
        this.cardRadius = cardRadius;
        this.buttonRadius = buttonRadius;
        this.sheetRadius = sheetRadius;
        this.inputRadius = inputRadius;
        this.strokeWidth = strokeWidth;
        this.fabRadius = fabRadius;
    }

    public int avatarRadius(int defaultRadiusDp) {
        return Math.max(0, Math.round(defaultRadiusDp * avatarCornerFraction));
    }

    public static ShapeTokens telegram() {
        return new ShapeTokens(1f, 17, 5, 1f, 12, 16, 12, 18, 16, 8, 1, 16);
    }

    /** Yumi's modular surfaces use clipped module corners and compact message groups. */
    public static ShapeTokens yumi() {
        return new ShapeTokens(1f, 18, 5, 0.82f, 14, 20, 18, 14, 24, 18, 1, 18);
    }

    /** Material Design 3 shape scale with a slightly more spacious layout. */
    public static ShapeTokens md3() {
        return new ShapeTokens(1f, 20, 8, 0.5f, 14, 16, 16, 999, 28, 16, 1, 16);
    }

    /** Liquid Glass: generous rounding, capsule controls and roomier spacing. */
    public static ShapeTokens glass() {
        return new ShapeTokens(1f, 22, 4, 1f, 16, 24, 24, 999, 32, 20, 1, 999);
    }
}
