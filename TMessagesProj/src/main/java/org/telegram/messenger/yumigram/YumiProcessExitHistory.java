package org.telegram.messenger.yumigram;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Read-only Android process-exit history. Called by the opted-in diagnostics UI
 * on its worker queue, never during startup or from an uncaught exception handler.
 * Do not open OS trace streams, descriptions, process summaries or other app data.
 */
public final class YumiProcessExitHistory {
    private static final long WEEK = 7L * 24 * 60 * 60 * 1000;
    private static final int LIMIT = 32;

    public enum Kind { JAVA_CRASH, NATIVE_CRASH, ANR, LOW_MEMORY, SIGNALED, INIT_FAILURE, SYSTEM_EXIT, OTHER }
    public enum State { AVAILABLE, UNSUPPORTED, UNAVAILABLE }

    public static final class Exit {
        public final long time;
        public final Kind kind;
        public final int reason;
        private Exit(long time, Kind kind, int reason) {
            this.time = time;
            this.kind = kind;
            this.reason = reason;
        }

        public boolean isError() {
            return kind != Kind.SYSTEM_EXIT && kind != Kind.OTHER;
        }
    }

    public static final class Result {
        public final State state;
        public final List<Exit> exits;
        private Result(State state, List<Exit> exits) {
            this.state = state;
            this.exits = Collections.unmodifiableList(exits);
        }
    }

    private YumiProcessExitHistory() {}

    public static Result read(Context context, long now) {
        if (Build.VERSION.SDK_INT < 30) return empty(State.UNSUPPORTED);
        if (context == null) return empty(State.UNAVAILABLE);
        try {
            return Api30.read(context, now);
        } catch (RuntimeException | LinkageError ignored) {
            // Diagnostics must not crash on an unavailable/restricted OS service.
            return empty(State.UNAVAILABLE);
        }
    }

    private static Result empty(State state) {
        return new Result(state, new ArrayList<>());
    }

    // Keep API 30-only types behind the SDK check, not in the public result.
    private static final class Api30 {
        static Result read(Context context, long now) {
            ActivityManager manager = context.getSystemService(ActivityManager.class);
            if (manager == null) return empty(State.UNAVAILABLE);
            String packageName = context.getPackageName();
            List<ApplicationExitInfo> history = manager.getHistoricalProcessExitReasons(packageName, 0, LIMIT);
            if (history == null) return empty(State.UNAVAILABLE);
            ArrayList<Exit> exits = new ArrayList<>();
            for (ApplicationExitInfo info : history) {
                if (info == null || !packageName.equals(info.getProcessName())) continue;
                long time = info.getTimestamp();
                if (time <= 0 || time > now || now - time > WEEK) continue;
                int reason = info.getReason();
                exits.add(new Exit(time, classify(reason), reason));
            }
            Collections.sort(exits, Comparator.comparingLong((Exit exit) -> exit.time).reversed());
            if (exits.size() > LIMIT) exits.subList(LIMIT, exits.size()).clear();
            return new Result(State.AVAILABLE, exits);
        }

        static Kind classify(int reason) {
            switch (reason) {
                case ApplicationExitInfo.REASON_CRASH: return Kind.JAVA_CRASH;
                case ApplicationExitInfo.REASON_CRASH_NATIVE: return Kind.NATIVE_CRASH;
                case ApplicationExitInfo.REASON_ANR: return Kind.ANR;
                case ApplicationExitInfo.REASON_LOW_MEMORY: return Kind.LOW_MEMORY;
                case ApplicationExitInfo.REASON_SIGNALED: return Kind.SIGNALED;
                case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE: return Kind.INIT_FAILURE;
                case ApplicationExitInfo.REASON_EXIT_SELF:
                case ApplicationExitInfo.REASON_USER_REQUESTED:
                case ApplicationExitInfo.REASON_USER_STOPPED:
                case ApplicationExitInfo.REASON_PACKAGE_UPDATED:
                case ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE:
                case ApplicationExitInfo.REASON_PERMISSION_CHANGE:
                    return Kind.SYSTEM_EXIT;
                default: return Kind.OTHER;
            }
        }
    }
}
