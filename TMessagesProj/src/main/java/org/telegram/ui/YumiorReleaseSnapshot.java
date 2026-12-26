package org.telegram.ui;

import org.telegram.messenger.yumigram.update.YumiUpdateManager;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Main-thread release-card resolver. The updater's cheap live state is read on
 * every bind; durable range-file inspection runs on the supplied background queue.
 * Only an attached, current dashboard may start or use a durable observation.
 */
final class YumiorReleaseSnapshot {
    private static final long REFRESH_MS = 1200;
    private final Predicate<Runnable> background;
    private final Predicate<Runnable> main;
    private final LongSupplier clock;
    private final BooleanSupplier current;
    private final Runnable changed;
    private Request pending, observed;
    private YumiUpdateManager.DownloadSnapshot observation;
    private boolean delivering;

    private static final class Request {
        final YumiUpdateManager.UpdateInfo update;
        final YumiUpdateManager.DownloadSnapshot live;
        final long startedAt;
        volatile boolean cancelled;

        Request(YumiUpdateManager.UpdateInfo update, YumiUpdateManager.DownloadSnapshot live, long startedAt) {
            this.update = update;
            this.live = live;
            this.startedAt = startedAt;
        }

        boolean matches(YumiUpdateManager.UpdateInfo update, YumiUpdateManager.DownloadSnapshot live) {
            return sameAsset(this.update, update) && sameLive(this.live, live);
        }
    }

    YumiorReleaseSnapshot(Predicate<Runnable> background, Predicate<Runnable> main, LongSupplier clock,
                          BooleanSupplier current, Runnable changed) {
        this.background = background;
        this.main = main;
        this.clock = clock;
        this.current = current;
        this.changed = changed;
    }

    private static boolean validAsset(YumiUpdateManager.UpdateInfo update) {
        return update != null && update.tagName != null && update.sha256 != null
                && update.sha256.matches("[a-fA-F0-9]{64}") && update.apkSize > 0;
    }

    private static boolean sameAsset(YumiUpdateManager.UpdateInfo first, YumiUpdateManager.UpdateInfo second) {
        return first == second || first != null && second != null
                && Objects.equals(first.tagName, second.tagName)
                && Objects.equals(first.sha256, second.sha256)
                && first.apkSize == second.apkSize && Objects.equals(first.apkUrl, second.apkUrl);
    }

    private static boolean matchesAsset(YumiUpdateManager.UpdateInfo update, YumiUpdateManager.DownloadSnapshot state) {
        return state != null && Objects.equals(update.tagName, state.tag)
                && update.sha256.equalsIgnoreCase(state.sha256);
    }

    private static boolean sameLive(YumiUpdateManager.DownloadSnapshot first, YumiUpdateManager.DownloadSnapshot second) {
        return first == second || first != null && second != null
                && Objects.equals(first.tag, second.tag) && Objects.equals(first.sha256, second.sha256)
                && first.bytes == second.bytes && first.total == second.total && first.active == second.active
                && first.paused == second.paused && first.verifying == second.verifying;
    }

    void stop() {
        if (pending != null) pending.cancelled = true;
        observed = null;
        observation = null;
    }

    YumiUpdateManager.DownloadSnapshot resolve(YumiUpdateManager.UpdateInfo update,
                                              YumiUpdateManager.DownloadSnapshot live) {
        if (!current.getAsBoolean()) {
            stop();
            return !validAsset(update) || matchesAsset(update, live) ? live : null;
        }
        if (!validAsset(update) || live.active && matchesAsset(update, live)) {
            stop();
            return live;
        }
        if (pending != null && !pending.matches(update, live)) pending.cancelled = true;
        if (observed != null && !observed.matches(update, live)) {
            observed = null;
            observation = null;
        }
        final long now = clock.getAsLong();
        if (!delivering && pending == null && (observed == null || now - observed.startedAt >= REFRESH_MS)) {
            Request request = new Request(update, live, now);
            pending = request;
            if (!background.test(() -> inspect(request))) {
                pending = null;
                // Queue unavailable: retry at the next visible poll, not a layout bind loop.
                observed = request;
            }
        }
        // While a first disk observation is pending, only matching memory state
        // is sound. Don't render an unrelated transfer or manufacture a percent.
        return observation != null ? observation : matchesAsset(update, live) ? live : null;
    }

    private void inspect(Request request) {
        YumiUpdateManager.DownloadSnapshot result = null;
        if (!request.cancelled) {
            try {
                result = YumiUpdateManager.getDownloadSnapshot(request.update);
            } catch (RuntimeException ignored) {
                // An unavailable cache is not evidence of a zero-byte download.
            }
        }
        final YumiUpdateManager.DownloadSnapshot snapshot = result;
        main.test(() -> complete(request, snapshot));
    }

    private void complete(Request request, YumiUpdateManager.DownloadSnapshot result) {
        if (pending != request) return;
        pending = null;
        if (request.cancelled || !current.getAsBoolean()) return;
        final YumiUpdateManager.UpdateInfo update = YumiUpdateManager.getCachedUpdate();
        final YumiUpdateManager.DownloadSnapshot live = YumiUpdateManager.getDownloadSnapshot();
        if (!request.matches(update, live)) return;
        observed = request;
        // A race can return direct volatile state instead of a disk snapshot.
        // Only cache the result if it belongs to this exact artifact.
        observation = matchesAsset(update, result) && !result.active && !result.verifying ? result : null;
        delivering = true;
        try {
            changed.run();
        } finally {
            delivering = false;
        }
    }
}
