package org.telegram.messenger.yumigram.style;

import android.graphics.drawable.GradientDrawable;

import org.telegram.ui.ActionBar.Theme;

/** Creates theme-bound surfaces from the active variant's geometry contracts. */
public final class StyleComponentFactory {

    public enum Surface { CARD, MODULE, MESSAGE, INPUT }

    private StyleComponentFactory() {}

    public static GradientDrawable createSurface(Theme.ResourcesProvider provider, Surface surface) {
        return createSurface(provider, UiStyleManager.getCurrent(), surface);
    }

    public static GradientDrawable createSurface(Theme.ResourcesProvider provider, InterfaceStyle style, Surface surface) {
        InterfaceStyle variant = style == null ? InterfaceStyle.YUMI : style;
        ThemeRoles colors = ThemeRoles.resolve(provider);
        ShapeTokens shapes = StyleSpec.of(variant).shapes;
        GradientDrawable drawable = new GradientDrawable();
        int radius;
        int color;
        switch (surface) {
            case MODULE:
                radius = shapes.sectionRadius;
                color = colors.elevatedSurface;
                break;
            case MESSAGE:
                radius = variant == UiStyleManager.getCurrent()
                        ? UiStyleManager.bubbleRadius() : shapes.bubbleRadius;
                color = colors.incomingMessage;
                break;
            case INPUT:
                radius = shapes.inputRadius;
                color = colors.surface;
                break;
            case CARD:
            default:
                radius = shapes.cardRadius;
                color = colors.surface;
                break;
        }
        drawable.setColor(color);
        drawable.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(radius));
        if (variant != InterfaceStyle.STANDARD_TELEGRAM) {
            drawable.setStroke(org.telegram.messenger.AndroidUtilities.dp(1), colors.outline);
        }
        return drawable;
    }
}
