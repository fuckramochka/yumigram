package org.telegram.messenger.yumigram.style;

import android.graphics.drawable.GradientDrawable;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;

/** Creates theme-bound surfaces from the active variant's geometry contracts. */
public final class StyleComponentFactory {

    public enum Surface { CARD, MODULE, MESSAGE, INPUT, NAVIGATION }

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
            case NAVIGATION:
                radius = variant == InterfaceStyle.MD3_PIXEL ? 20
                        : variant == InterfaceStyle.YUMI ? 22
                        : variant == InterfaceStyle.LIQUID_GLASS_IOS ? 30 : 28;
                color = colors.surface;
                break;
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

        // Keep the active theme authoritative while giving each variant its own
        // material treatment. Glass surfaces let the preview underneath show
        // through, Pixel uses a crisp low-contrast keyline, and Yumi gets a small
        // accent wash that echoes its modular cards.
        if (variant == InterfaceStyle.LIQUID_GLASS_IOS) {
            color = Theme.multAlpha(color, surface == Surface.MESSAGE ? 0.78f : 0.68f);
        } else if (variant == InterfaceStyle.YUMI) {
            color = Theme.blendOver(color,
                    Theme.multAlpha(colors.accent, surface == Surface.MESSAGE ? 0.045f
                            : surface == Surface.NAVIGATION ? 0.035f : 0.065f));
        }
        drawable.setColor(color);
        drawable.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(radius));
        if (variant == InterfaceStyle.MD3_PIXEL) {
            drawable.setStroke(org.telegram.messenger.AndroidUtilities.dp(surface == Surface.NAVIGATION ? 1.25f : 1),
                    Theme.multAlpha(colors.outline, surface == Surface.NAVIGATION ? 0.5f : 0.30f));
        } else if (variant == InterfaceStyle.LIQUID_GLASS_IOS) {
            drawable.setStroke(org.telegram.messenger.AndroidUtilities.dp(1), Theme.multAlpha(colors.outline, 0.48f));
        } else if (variant == InterfaceStyle.YUMI) {
            int outline = surface == Surface.CARD || surface == Surface.MODULE
                    ? Theme.blendOver(colors.outline, Theme.multAlpha(colors.accent, 0.12f))
                    : Theme.multAlpha(colors.outline, 0.32f);
            drawable.setStroke(org.telegram.messenger.AndroidUtilities.dp(1), outline);
        }
        return drawable;
    }

    /** Applies a theme-aware selectable card surface to a settings row for non-Standard variants. */
    public static void applySettingsRowSurface(View view, Theme.ResourcesProvider provider) {
        InterfaceStyle style = UiStyleManager.getCurrent();
        if (style == InterfaceStyle.STANDARD_TELEGRAM) {
            view.setBackground(null);
            return;
        }
        int horizontal = style == InterfaceStyle.LIQUID_GLASS_IOS ? 10
                : style == InterfaceStyle.MD3_PIXEL ? 6 : 8;
        int vertical = style == InterfaceStyle.LIQUID_GLASS_IOS ? 3 : 2;
        int radius = StyleSpec.of(style).shapes.cardRadius;
        GradientDrawable surface = createSurface(provider, style, Surface.CARD);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, provider));
        mask.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(radius));
        int selector = Theme.multAlpha(Theme.getColor(Theme.key_listSelector, provider), .7f);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(selector),
                new android.graphics.drawable.InsetDrawable(surface,
                        org.telegram.messenger.AndroidUtilities.dp(horizontal),
                        org.telegram.messenger.AndroidUtilities.dp(vertical),
                        org.telegram.messenger.AndroidUtilities.dp(horizontal),
                        org.telegram.messenger.AndroidUtilities.dp(vertical)),
                new android.graphics.drawable.InsetDrawable(mask,
                        org.telegram.messenger.AndroidUtilities.dp(horizontal),
                        org.telegram.messenger.AndroidUtilities.dp(vertical),
                        org.telegram.messenger.AndroidUtilities.dp(horizontal),
                        org.telegram.messenger.AndroidUtilities.dp(vertical))));
    }
}
