package org.telegram.messenger.yumigram.style;

/**
 * Complete description of one interface style.
 *
 * <p>A style only changes geometry, sizes, materials, typography and motion — never the
 * color theme or accent chosen by the user.</p>
 */
public final class StyleSpec {

    public final InterfaceStyle style;
    public final ShapeTokens shapes;
    public final MaterialTokens material;
    public final TypeTokens type;
    public final MotionTokens motion;

    public StyleSpec(InterfaceStyle style, ShapeTokens shapes, MaterialTokens material,
                     TypeTokens type, MotionTokens motion) {
        this.style = style;
        this.shapes = shapes;
        this.material = material;
        this.type = type;
        this.motion = motion;
    }

    public static StyleSpec of(InterfaceStyle style) {
        switch (style) {
            case MD3_PIXEL:
                return new StyleSpec(style, ShapeTokens.md3(), MaterialTokens.md3(),
                        TypeTokens.md3(), MotionTokens.md3());
            case LIQUID_GLASS_IOS:
                return new StyleSpec(style, ShapeTokens.glass(), MaterialTokens.glass(),
                        TypeTokens.glass(), MotionTokens.glass());
            case STANDARD_TELEGRAM:
                return new StyleSpec(style, ShapeTokens.telegram(), MaterialTokens.plain(),
                        TypeTokens.telegram(), MotionTokens.telegram());
            case YUMI:
            default:
                return new StyleSpec(InterfaceStyle.YUMI, ShapeTokens.telegram(), MaterialTokens.plain(),
                        TypeTokens.telegram(), MotionTokens.telegram());
        }
    }
}
