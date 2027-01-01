package org.telegram.ui;

import org.telegram.messenger.yumigram.update.YumiUpdateManager;

import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;

/**
 * Main-thread owner for a manual release check launched from an orbit.
 * A check is a real release metadata request, never a download or installation.
 * Cancelling retires only this presentation: the shared/coalesced request may
 * still serve other callers. A completed check never publishes to an old page.
 */
final class YumiorOrbitUpdateCheck {
    interface Listener {
        void onChecking();
        void onFinished(YumiUpdateManager.UpdateInfo update, boolean hasUpdate);
        void onFailure();
    }

    interface Dispatcher {
        void check(YumiUpdateManager.CheckCallback callback);
    }

    private final BooleanSupplier current;
    private final Listener listener;
    private final Dispatcher dispatcher;
    private Object active;

    YumiorOrbitUpdateCheck(BooleanSupplier current, Listener listener) {
        this(current, listener, callback -> YumiUpdateManager.checkUpdate(true, callback));
    }

    // Injectable only for deterministic host tests; production uses manual check.
    YumiorOrbitUpdateCheck(BooleanSupplier current, Listener listener, Dispatcher dispatcher) {
        this.current = current;
        this.listener = listener;
        this.dispatcher = dispatcher;
    }

    boolean isChecking() {
        return active != null;
    }

    boolean start() {
        if (active != null || !current.getAsBoolean()) return false;
        Object operation = new Object();
        active = operation;
        listener.onChecking();
        // The start notification can synchronously navigate away/cancel.
        if (active != operation) return false;
        if (!current.getAsBoolean()) {
            cancel();
            return false;
        }
        try {
            dispatcher.check(new Callback(this, operation));
        } catch (RuntimeException error) {
            // Synchronous admission failure must settle the same operation.
            finish(operation, null, false);
        }
        return true;
    }

    /** Retire the presentation before changing layer or detaching the panel. */
    void cancel() {
        active = null;
    }

    private void finish(Object operation, YumiUpdateManager.UpdateInfo update, boolean hasUpdate) {
        if (operation != active) return;
        active = null;
        if (!current.getAsBoolean()) return;
        if (update == null) {
            listener.onFailure();
        } else {
            listener.onFinished(update, hasUpdate);
        }
    }

    // The shared manager may run for several seconds, beyond this view's lifetime.
    // It retains neither this controller nor the listener/current owner suppliers.
    private static final class Callback implements YumiUpdateManager.CheckCallback {
        private final WeakReference<YumiorOrbitUpdateCheck> owner;
        private final Object operation;

        Callback(YumiorOrbitUpdateCheck owner, Object operation) {
            this.owner = new WeakReference<>(owner);
            this.operation = operation;
        }

        @Override public void onSuccess(YumiUpdateManager.UpdateInfo update, boolean hasUpdate) {
            YumiorOrbitUpdateCheck target = owner.get();
            if (target != null) target.finish(operation, update, hasUpdate);
        }

        @Override public void onError(String error) {
            YumiorOrbitUpdateCheck target = owner.get();
            if (target != null) target.finish(operation, null, false);
        }
    }
}
