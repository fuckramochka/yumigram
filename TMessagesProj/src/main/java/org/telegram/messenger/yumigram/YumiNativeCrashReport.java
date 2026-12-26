package org.telegram.messenger.yumigram;

import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.Process;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Explicit, on-demand read of a single historical native crash of this app's main process. */
public final class YumiNativeCrashReport {
    private static final long WEEK = 7L * 24 * 60 * 60 * 1000;
    private static final int LIMIT = 32;

    public enum State { AVAILABLE, UNSUPPORTED, UNAVAILABLE, NO_RECENT_CRASH, AMBIGUOUS }

    public static final class Result {
        public final State state;
        public final long time;
        public final YumiNativeTombstoneSummary.Summary summary;

        private Result(State state, long time, YumiNativeTombstoneSummary.Summary summary) {
            this.state = state;
            this.time = time;
            this.summary = summary;
        }
    }

    private YumiNativeCrashReport() {}

    /** Call only after explicit local diagnostic consent, on a worker thread. */
    public static Result readLatest(Context context, long now, BooleanSupplier stillAllowed) {
        if (Build.VERSION.SDK_INT < 31) return empty(State.UNSUPPORTED, 0);
        if (context == null || now <= 0 || stillAllowed == null) return empty(State.UNAVAILABLE, 0);
        try {
            if (!stillAllowed.getAsBoolean()) return empty(State.UNAVAILABLE, 0);
            return Api31.readLatest(context, now, stillAllowed);
        } catch (RuntimeException | LinkageError ignored) {
            return empty(State.UNAVAILABLE, 0);
        }
    }

    private static Result empty(State state, long time) {
        return new Result(state, time, null);
    }

    private static final class Api31 {
        static Result readLatest(Context context, long now, BooleanSupplier stillAllowed) {
            // Verify the requesting context and process belong to the installed app.
            final String packageName = context.getPackageName();
            final ApplicationInfo app = context.getApplicationInfo();
            final int uid = Process.myUid();
            if (uid < 0 || packageName == null || packageName.isEmpty() || app == null
                    || app.uid != uid || !packageName.equals(app.packageName)
                    || !packageName.equals(Application.getProcessName())) {
                return empty(State.UNAVAILABLE, 0);
            }
            final ActivityManager manager = context.getSystemService(ActivityManager.class);
            if (manager == null) return empty(State.UNAVAILABLE, 0);

            if (!stillAllowed.getAsBoolean()) return empty(State.UNAVAILABLE, 0);
            final List<ApplicationExitInfo> history = manager.getHistoricalProcessExitReasons(packageName, 0, LIMIT);
            if (history == null || history.size() > LIMIT) return empty(State.UNAVAILABLE, 0);
            ApplicationExitInfo latest = null;
            long latestTime = 0;
            boolean ambiguous = false;
            for (ApplicationExitInfo info : history) {
                if (info == null || !packageName.equals(info.getProcessName())
                        || info.getReason() != ApplicationExitInfo.REASON_CRASH_NATIVE
                        || info.getPackageUid() != uid || info.getRealUid() != uid
                        || info.getDefiningUid() != uid) continue;
                long time = info.getTimestamp();
                if (time <= 0 || time > now || now - time > WEEK) continue;
                if (time > latestTime) {
                    latest = info;
                    latestTime = time;
                    ambiguous = false;
                } else if (time == latestTime) {
                    // A timestamp tie (including duplicate metadata) cannot identify
                    // one unambiguous OS record. Never inspect both traces or guess.
                    ambiguous = true;
                }
            }
            if (latest == null) return empty(State.NO_RECENT_CRASH, 0);
            if (ambiguous) return empty(State.AMBIGUOUS, latestTime);

            try {
                // The parser owns and closes this stream. No trace from any other
                // record is opened, even if the selected trace was already evicted.
                if (!stillAllowed.getAsBoolean()) return empty(State.UNAVAILABLE, latestTime);
                InputStream input = latest.getTraceInputStream();
                return new Result(State.AVAILABLE, latestTime, YumiNativeTombstoneSummary.parse(input));
            } catch (IOException | RuntimeException | LinkageError ignored) {
                return empty(State.UNAVAILABLE, latestTime);
            }
        }
    }
}
