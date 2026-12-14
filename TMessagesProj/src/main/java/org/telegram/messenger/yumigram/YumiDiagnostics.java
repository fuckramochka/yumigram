package org.telegram.messenger.yumigram;

import android.content.SharedPreferences;
import org.telegram.messenger.ApplicationLoader;

import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

/** No free-form payload API. Only the timestamp and a known event can be recorded. */
public final class YumiDiagnostics {
    public enum Component { APP, UPDATES, AI, PLAYER, PLUGINS, MEDIA }
    public enum Event {
        APP_ERROR(Component.APP, true), FATAL_CRASH(Component.APP, true),
        SETTINGS_SEARCH_FAILED(Component.APP, true),
        DOWNLOAD_STARTED(Component.UPDATES, false), DOWNLOAD_RESUME_ATTEMPTED(Component.UPDATES, false),
        DOWNLOAD_RANGE_FALLBACK(Component.UPDATES, false),
        CHECK_FAILED(Component.UPDATES, true), APK_VERIFIED(Component.UPDATES, false),
        DOWNLOAD_FAILED(Component.UPDATES, true), DOWNLOAD_PAUSED(Component.UPDATES, false),
        RESEARCH_STARTED(Component.AI, false), RESEARCH_DONE(Component.AI, false),
        RESEARCH_STOPPED(Component.AI, false), RESEARCH_FAILED(Component.AI, true),
        ANALYSIS_FAILED(Component.AI, true),
        AI_REQUEST_FAILED(Component.AI, true),
        EQ_CONNECTED(Component.PLAYER, false), EQ_FAILED(Component.PLAYER, true),
        TRACK_PLAY_STARTED(Component.PLAYER, false), TRACK_PLAY_PAUSED(Component.PLAYER, false),
        TRACK_PLAY_FAILED(Component.PLAYER, true), SLEEP_TIMER_STARTED(Component.PLAYER, false),
        SLEEP_TIMER_CANCELLED(Component.PLAYER, false), SLEEP_TIMER_FINISHED(Component.PLAYER, false),
        SLEEP_TIMER_FAILED(Component.PLAYER, true),
        PLUGIN_ERROR(Component.PLUGINS, true),
        MEDIA_EXPORT_SUCCEEDED(Component.MEDIA, false), MEDIA_EXPORT_FAILED(Component.MEDIA, true),
        MEDIA_EXPORT_DENIED(Component.MEDIA, false);
        public final Component component;
        public final boolean error;
        Event(Component component, boolean error) { this.component = component; this.error = error; }
    }

    public static final class Row {
        public final long time;
        public final Event event;
        Row(long time, Event event) { this.time = time; this.event = event; }
    }

    private static final int LIMIT = 250;
    private static final long TTL = TimeUnit.DAYS.toMillis(7);
    private static final String CRASH_DETAILS = "crash_details";
    private static final String CRASH_DETAILS_TIME = "crash_details_time";
    private static final ArrayList<Row> rows = new ArrayList<>();
    private static volatile boolean enabled;
    private static SharedPreferences storage;
    private static boolean fatalHandlerInstalled;

    private static SharedPreferences prefs() {
        if (ApplicationLoader.applicationContext == null) return null;
        if (storage == null) {
            storage = ApplicationLoader.applicationContext.getSharedPreferences("yumi_diagnostics", 0);
            enabled = storage.getBoolean("enabled", false);
            for (String line : storage.getString("events","").split("\n")) {
                int split = line.indexOf(' ');
                if (split < 1) continue;
                try {
                    rows.add(new Row(Long.parseLong(line.substring(0, split)), Event.valueOf(line.substring(split+1))));
                } catch (IllegalArgumentException ignored) {}
            }
            if (prune(System.currentTimeMillis())) save();
        }
        return storage;
    }

    public static synchronized boolean enabled() {
        boolean value = prefs() != null && enabled;
        if (value) installFatalHandler();
        return value;
    }
    public static synchronized void enable(boolean value) {
        SharedPreferences preferences = prefs();
        if (preferences == null) return;
        preferences.edit().putBoolean("enabled", value).apply();
        enabled = value;
        if (value) installFatalHandler();
    }

    private static void installFatalHandler() {
        if (fatalHandlerInstalled) return;
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        // Keep the runtime's ThreadGroup fallback intact if it has not exposed
        // a default handler yet; a wrapper that simply returns would swallow a crash.
        if (previous == null) return;
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                recordFatal(error);
            } catch (Throwable ignored) {}
            previous.uncaughtException(thread, error);
        });
        fatalHandlerInstalled = true;
    }

    /** Persist only exception/class/method/line data; never save exception messages or locals. */
    public static synchronized void recordFatal(Throwable error) {
        SharedPreferences preferences = prefs();
        if (preferences == null || !enabled) return;
        preferences.edit().putString(CRASH_DETAILS, safeCrashDetails(error))
                .putLong(CRASH_DETAILS_TIME, System.currentTimeMillis()).commit();
        record(Event.FATAL_CRASH);
    }

    private static String safeCrashDetails(Throwable error) {
        StringBuilder result = new StringBuilder();
        Throwable current = error;
        for (int cause = 0; current != null && cause < 3 && result.length() < 3500; cause++) {
            if (cause > 0) result.append("\nCaused by: ");
            result.append(current.getClass().getName());
            StackTraceElement[] frames = current.getStackTrace();
            for (int i = 0; frames != null && i < frames.length && i < 10 && result.length() < 3500; i++) {
                StackTraceElement frame = frames[i];
                result.append("\n  at ").append(frame.getClassName()).append('.').append(frame.getMethodName());
                if (frame.getLineNumber() >= 0) result.append(':').append(frame.getLineNumber());
            }
            Throwable next = current.getCause();
            if (next == current) break;
            current = next;
        }
        return result.toString();
    }

    public static synchronized String crashDetails(long eventTime) {
        SharedPreferences preferences = prefs();
        if (preferences == null || Math.abs(eventTime - preferences.getLong(CRASH_DETAILS_TIME, 0)) > 5000L) return "";
        return preferences.getString(CRASH_DETAILS, "");
    }

    public static synchronized void record(Event event) {
        if (ApplicationLoader.applicationContext == null || !enabled()) return;
        long now = System.currentTimeMillis();
        if (!rows.isEmpty()) {
            Row last = rows.get(rows.size()-1);
            if (last.event == event && now >= last.time && now - last.time < 2000) return;
        }
        rows.add(new Row(now,event));
        prune(now);
        if (event == Event.FATAL_CRASH) saveSynchronously(); else save();
    }

    private static boolean prune(long now) {
        boolean changed = false;
        // Keep this compatible with Android releases where Collection.removeIf
        // is not available on the platform collection implementation.
        for (int i = rows.size() - 1; i >= 0; i--) {
            long time = rows.get(i).time;
            if (time < now - TTL || time > now) {
                rows.remove(i);
                changed = true;
            }
        }
        while (rows.size() > LIMIT) {
            rows.remove(0);
            changed = true;
        }
        return changed;
    }

    private static void save() {
        prefsEditor().apply();
    }

    private static SharedPreferences.Editor prefsEditor() {
        StringBuilder out = new StringBuilder();
        for (Row row : rows) out.append(row.time).append(' ').append(row.event.name()).append('\n');
        return storage.edit().putString("events",out.toString());
    }

    private static void saveSynchronously() {
        prefsEditor().commit();
    }

    public static synchronized void clear() {
        if (prefs() == null) return;
        rows.clear();
        prefsEditor().remove(CRASH_DETAILS).remove(CRASH_DETAILS_TIME).apply();
    }

    public static synchronized ArrayList<Row> snapshot() {
        if (prefs() == null) return new ArrayList<>();
        if (enabled) installFatalHandler();
        if (prune(System.currentTimeMillis())) save();
        return new ArrayList<>(rows);
    }
}
