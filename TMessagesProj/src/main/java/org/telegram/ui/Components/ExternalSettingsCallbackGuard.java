package org.telegram.ui.Components;

/** Isolate ordinary failures from an externally loaded child UI callback. Native
 * callbacks still fail normally; this never retries an action or runs a fallback. */
final class ExternalSettingsCallbackGuard {
    private ExternalSettingsCallbackGuard() {}

    static boolean invoke(Object callback, Runnable action) {
        final ClassLoader loader = callback.getClass().getClassLoader();
        final boolean external = loader != null && loader != ExternalSettingsCallbackGuard.class.getClassLoader();
        try {
            action.run();
            return true;
        } catch (RuntimeException | LinkageError failure) {
            if (!external) throw failure;
            return false;
        }
    }
}
