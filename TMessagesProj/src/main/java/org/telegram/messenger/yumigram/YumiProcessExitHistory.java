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
    public enum StatusKind { NONE, EXIT_CODE, SIGNAL }

    public static final class Exit {
        public final long time;
        public final Kind kind;
        public final int reason;
        // Last reported OS sample, not peak memory or an allocation measurement.
        // -1 means missing/invalid; Android reports zero for unknown memory.
        public final long pssKiB, rssKiB;
        public final int importance, status;
        public final StatusKind statusKind;
        private Exit(long time, Kind kind, int reason, long pssKiB, long rssKiB,
                     int importance, StatusKind statusKind, int status) {
            this.time = time;
            this.kind = kind;
            this.reason = reason;
            this.pssKiB = pssKiB;
            this.rssKiB = rssKiB;
            this.importance = importance;
            this.statusKind = statusKind;
            this.status = status;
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
                StatusKind statusKind = reason == ApplicationExitInfo.REASON_EXIT_SELF ? StatusKind.EXIT_CODE
                        : reason == ApplicationExitInfo.REASON_SIGNALED ? StatusKind.SIGNAL : StatusKind.NONE;
                exits.add(new Exit(time, classify(reason), reason,
                        memorySample(info, true), memorySample(info, false), importance(info),
                        statusKind, status(info, statusKind)));
            }
            Collections.sort(exits, Comparator.comparingLong((Exit exit) -> exit.time).reversed());
            if (exits.size() > LIMIT) exits.subList(LIMIT, exits.size()).clear();
            return new Result(State.AVAILABLE, exits);
        }

        private static long memorySample(ApplicationExitInfo info, boolean proportional) {
            try {
                long kib = proportional ? info.getPss() : info.getRss();
                // Reject unknown samples and values that would overflow a byte conversion.
                return kib > 0 && kib <= Long.MAX_VALUE / 1024L ? kib : -1;
            } catch (RuntimeException | LinkageError unavailable) {
                return -1;
            }
        }

        private static int importance(ApplicationExitInfo info) {
            try {
                int value = info.getImportance();
                return switch (value) {
                    case ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_TOP_SLEEPING,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_CANT_SAVE_STATE,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_EMPTY,
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_GONE -> value;
                    default -> -1;
                };
            } catch (RuntimeException | LinkageError unavailable) {
                return -1;
            }
        }

        private static int status(ApplicationExitInfo info, StatusKind kind) {
            // getStatus has documented meaning for a self exit or a signaled
            // process only. It does not identify a REASON_CRASH_NATIVE signal.
            if (kind == StatusKind.NONE) return -1;
            try {
                int value = info.getStatus();
                return kind == StatusKind.EXIT_CODE
                        ? (value >= 0 && value <= 255 ? value : -1)
                        : (value > 0 && value <= 64 ? value : -1);
            } catch (RuntimeException | LinkageError unavailable) {
                return -1;
            }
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
