package org.telegram.messenger.yumigram.style;

/** Complete description of one interface style. */
public final class StyleSpec {

    public final InterfaceStyle style;
    public final ColorStrategy colorStrategy;
    public final ShapeTokens shapes;
    public final MaterialTokens material;
    public final TypeTokens type;
    public final MotionTokens motion;
    /** Name of a built-in theme applied once when the style is selected, or null. */
    public final String baselineDayTheme;
    public final String baselineNightTheme;

    public StyleSpec(InterfaceStyle style, ColorStrategy colorStrategy, ShapeTokens shapes,
                     MaterialTokens material, TypeTokens type, MotionTokens motion,
                     String baselineDayTheme, String baselineNightTheme) {
        this.style = style;
        this.colorStrategy = colorStrategy;
        this.shapes = shapes;
        this.material = material;
        this.type = type;
        this.motion = motion;
        this.baselineDayTheme = baselineDayTheme;
        this.baselineNightTheme = baselineNightTheme;
    }

    public static StyleSpec of(InterfaceStyle style) {
        switch (style) {
            case MD3_PIXEL:
                return new StyleSpec(style, ColorStrategy.MD3_TONAL, ShapeTokens.md3(),
                        MaterialTokens.md3(), TypeTokens.md3(), MotionTokens.md3(),
                        "Day", "Night");
            case LIQUID_GLASS_IOS:
                return new StyleSpec(style, ColorStrategy.GLASS_SURFACES, ShapeTokens.glass(),
                        MaterialTokens.glass(), TypeTokens.glass(), MotionTokens.glass(),
                        null, null);
            case STANDARD_TELEGRAM:
                return new StyleSpec(style, ColorStrategy.NONE, ShapeTokens.telegram(),
                        MaterialTokens.plain(), TypeTokens.telegram(), MotionTokens.telegram(),
                        "Blue", "Dark Blue");
            case YUMI:
            default:
                return new StyleSpec(InterfaceStyle.YUMI, ColorStrategy.NONE, ShapeTokens.telegram(),
                        MaterialTokens.plain(), TypeTokens.telegram(), MotionTokens.telegram(),
                        null, null);
        }
    }
}
