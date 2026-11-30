package org.telegram.messenger.yumigram.style;

/**
 * Geometry tokens, in density-independent pixels. Values are consumed through
 * {@link UiStyleManager#shapes()} so screens never have to hard-code their own radii.
 * The defaults are exactly the values used before interface styles were introduced, therefore
 * {@link InterfaceStyle#YUMI} and {@link InterfaceStyle#STANDARD_TELEGRAM} are no-ops.
 */
public final class ShapeTokens {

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

    public ShapeTokens(int bubbleRadius, int bubbleNearRadius, float avatarCornerFraction,
                       int sectionPadding, int sectionRadius, int cardRadius, int buttonRadius,
                       int sheetRadius, int inputRadius, int strokeWidth, int fabRadius) {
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
        return new ShapeTokens(17, 6, 1f, 12, 16, 12, 18, 16, 8, 1, 16);
    }

    /** Material Design 3 shape scale: large cards/sheets, capsule buttons. */
    public static ShapeTokens md3() {
        return new ShapeTokens(20, 8, 0.5f, 12, 16, 16, 999, 28, 16, 1, 16);
    }

    /** Liquid Glass: generous rounding, reduced bubble radius, capsule controls. */
    public static ShapeTokens glass() {
        return new ShapeTokens(22, 8, 1f, 12, 24, 24, 999, 32, 20, 1, 999);
    }
}
