package org.telegram.ui.Components;

import java.util.function.BooleanSupplier;

/** A failed external settings page is retired for this instance. Core errors remain visible. */
final class ExternalSettingsBoundary {
    private final boolean external;
    private boolean failed;

    ExternalSettingsBoundary(boolean external) {
        this.external = external;
    }

    boolean hasFailed() {
        return failed;
    }

    boolean invoke(Runnable action, Runnable onFailure) {
        if (failed) return false;
        try {
            action.run();
            return !failed;
        } catch (RuntimeException | LinkageError error) {
            if (!external) throw error;
            retire(onFailure);
            return false;
        }
    }

    boolean invokeBoolean(BooleanSupplier action, Runnable onFailure) {
        if (failed) return true;
        try {
            return action.getAsBoolean() || failed;
        } catch (RuntimeException | LinkageError error) {
            if (!external) throw error;
            retire(onFailure);
            return true;
        }
    }

    private void retire(Runnable onFailure) {
        if (!failed) {
            failed = true;
            onFailure.run();
        }
    }
}
