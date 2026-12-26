package org.telegram.ui.Components.yumior;

import org.telegram.ui.ActionBar.Theme;

import java.util.function.BooleanSupplier;

/**
 * Per-row text-only provider. A disabled native settings row uses solid readable
 * ink instead of compositing fractional alpha against an arbitrary theme.
 * The original text key is retained by ThemeBind, so role/theme changes and
 * re-enabling remain authoritative. Never pass this provider to icons or controls.
 */
public final class YumiorGroupedLabelColors {
    private YumiorGroupedLabelColors() {}

    public static Theme.ResourcesProvider wrap(Theme.ResourcesProvider provider, BooleanSupplier disabled) {
        if (!(provider instanceof YumiorControls)) return provider;
        YumiorControls scoped = (YumiorControls) provider;
        return new Theme.ResourcesProvider() {
            @Override public int getColor(int key) {
                return disabled.getAsBoolean() ? scoped.getTokens().disabledInk : scoped.getColor(key);
            }

            @Override public boolean isCompactMode() {
                // The scoped provider already owns actual settings colors.
                return false;
            }

            @Override public boolean isDark() {
                return scoped.isDark();
            }
        };
    }
}
