package org.telegram.ui.Components;

import java.util.function.BooleanSupplier;

/** The action ink (not its glass) follows the actual open profile menu. */
final class ProfileV2MenuHighlight {
    private int selected = -1;
    private BooleanSupplier visible;

    void show(int key, BooleanSupplier menuVisible) {
        if (menuVisible != null && menuVisible.getAsBoolean()) {
            selected = key;
            visible = menuVisible;
        } else {
            clear();
        }
    }

    void clear() {
        selected = -1;
        visible = null;
    }

    void clearIfClosed() {
        if (visible != null && !visible.getAsBoolean()) clear();
    }

    float alphaFor(int key, boolean profileV2) {
        if (!profileV2) {
            clear();
            return 1f;
        }
        clearIfClosed();
        return selected == -1 || selected == key ? 1f : .3f;
    }
}
