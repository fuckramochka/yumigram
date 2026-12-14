package org.telegram.messenger.yumigram;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;

import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Resolve the event account even when a different account is in the foreground. */
public final class YumiGhostController {
    public static final int READ = 1, TYPING = 2, STORY = 4, VOICE = 8, ONLINE = 16;
    public static final int FULL = 31, READING = READ | STORY | VOICE;
    private static final String MASK = "mask", ACTIVE = "active", UNTIL = "until", EXCEPT = "except";
    private static final String LEGACY_MIGRATION_OWNER = "yumi_ghost_migrated_owner";
    private static final String TILE_REFRESH_ACTION = "org.telegram.yumigram.ghost.REFRESH_TILE";
    private final int account;
    private final long owner;
    private final SharedPreferences prefs;

    public static YumiGhostController selected() { return forAccount(UserConfig.selectedAccount); }

    public static YumiGhostController forAccount(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT)
            throw new IllegalArgumentException("Invalid Yumigram account: " + account);
        long owner = UserConfig.getInstance(account).getClientUserId();
        Context context = ApplicationLoader.applicationContext;
        String key = owner != 0 ? Long.toString(owner) : "slot" + account;
        return new YumiGhostController(context, account, owner, key);
    }

    private YumiGhostController(Context context, int account, long owner, String key) {
        this.account = account;
        this.owner = owner;
        prefs = context.getSharedPreferences("yumi_ghost_" + key, Context.MODE_PRIVATE);
        if (!prefs.contains(MASK)) migrate(context, account, owner);
    }

    private void migrate(Context context, int account, long owner) {
        synchronized (YumiGhostController.class) {
            if (prefs.contains(MASK)) return;
            // No account owns this slot yet. Keep its defaults isolated and do
            // not copy the old global privacy profile into a reusable slot.
            if (owner == 0) {
                int defaults = FULL ^ ONLINE;
                prefs.edit().putBoolean(ACTIVE, false).putInt(MASK, defaults).putInt("custom", defaults).apply();
                return;
            }
            SharedPreferences legacy = context.getSharedPreferences("yumigram_config", Context.MODE_PRIVATE);
            long migratedOwner = legacy.getLong(LEGACY_MIGRATION_OWNER, 0);
            // The old profile was global. Give it to the account selected at
            // upgrade time, regardless of which account's controller was
            // first touched by background work. Other already signed-in
            // accounts still need a real default profile so background
            // privacy hooks do not interpret an uninitialized mask as empty.
            if (migratedOwner == 0 && account != UserConfig.selectedAccount) {
                int defaults = FULL ^ ONLINE;
                prefs.edit().putBoolean(ACTIVE, false).putInt(MASK, defaults).putInt("custom", defaults).apply();
                return;
            }
            if (migratedOwner != 0 && migratedOwner != owner) {
                int defaults = FULL ^ ONLINE;
                prefs.edit().putBoolean(ACTIVE, false).putInt(MASK, defaults).putInt("custom", defaults).apply();
                return;
            }
            boolean master = legacy.getBoolean(YumiConfig.KEY_GHOST_MODE, false);
            String[] keys = {YumiConfig.KEY_HIDE_READ, YumiConfig.KEY_HIDE_TYPING,
                    YumiConfig.KEY_HIDE_STORIES_SEEN, YumiConfig.KEY_HIDE_VOICE_LISTEN, YumiConfig.KEY_STAY_OFFLINE};
            boolean hasLegacyPrivacyState = legacy.contains(YumiConfig.KEY_GHOST_MODE);
            for (String key : keys) hasLegacyPrivacyState |= legacy.contains(key);
            // In v1 the master forced the first four flags on, including explicitly false flags.
            int mask = master ? FULL ^ ONLINE : 0;
            for (int i = 0; i < keys.length; i++) if (legacy.getBoolean(keys[i], false)) mask |= 1 << i;
            // Keep a deliberately empty legacy profile empty; only initialize the new profile
            // defaults when no old privacy choice was ever stored.
            int saved = !hasLegacyPrivacyState ? FULL ^ ONLINE : mask;
            prefs.edit().putBoolean(ACTIVE, master || mask != 0).putInt(MASK, saved).putInt("custom", saved).apply();
            legacy.edit().putLong(LEGACY_MIGRATION_OWNER, owner).apply();
        }
    }

    public int mask() {
        synchronized (YumiGhostController.class) { return prefs.getInt(MASK, 0) & FULL; }
    }
    public boolean has(int bit) { return (mask() & bit) != 0; }
    public void set(int bit, boolean enabled) {
        if (bit == 0 || (bit & FULL) != bit || Integer.bitCount(bit) != 1) return;
        int before;
        int value;
        synchronized (YumiGhostController.class) {
            before = mask();
            value = enabled ? before | bit : before & ~bit;
            prefs.edit().putInt(MASK, value).putInt("custom", value).apply();
            org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
        }
        recordMaskChanges(before, value);
    }

    private static void recordMaskChanges(int before, int after) {
        String[] keys = {"hide_read", "hide_typing", "hide_story_views", "hide_voice_listen", "stay_offline"};
        int[] bits = {READ, TYPING, STORY, VOICE, ONLINE};
        for (int i = 0; i < bits.length; i++) {
            org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordChange(
                    keys[i], (before & bits[i]) != 0, (after & bits[i]) != 0);
        }
    }

    public int custom() { return prefs.getInt("custom", FULL ^ ONLINE) & FULL; }
    /** Apply a built-in profile without replacing the separately remembered custom mask. */
    public void preset(int mask) {
        int before;
        int after;
        synchronized (YumiGhostController.class) {
            before = mask();
            after = mask & FULL;
            prefs.edit().putInt(MASK, after).apply();
            org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
        }
        recordMaskChanges(before, after);
    }

    public void profile(int mask) {
        int before;
        int after;
        synchronized (YumiGhostController.class) {
            before = mask();
            after = mask & FULL;
            prefs.edit().putInt(MASK, after).putInt("custom", after).apply();
            org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
        }
        recordMaskChanges(before, after);
    }
    public long until() { return prefs.getLong(UNTIL, 0); }
    public int days() { return prefs.getInt("days", 0) & 127; }
    public int start() { return clampMinute(prefs.getInt("start", 1320)); }
    public int end() { return clampMinute(prefs.getInt("end", 480)); }

    public boolean hasScheduleOrExceptions() {
        return days() != 0 || !exceptions().isEmpty();
    }

    /** True when account-local Ghost settings differ from the initial privacy profile. */
    public boolean hasResettableConfiguration() {
        int defaults = FULL ^ ONLINE;
        return mask() != defaults || custom() != defaults || active() || until() != 0
                || hasScheduleOrExceptions();
    }

    /** Restore the initial profile and clear its timed state, schedule and chat exceptions. */
    public void resetConfiguration() {
        int before;
        int beforeDays = days(), beforeStart = start(), beforeEnd = end();
        int beforeExceptions = exceptions().size();
        int defaults = FULL ^ ONLINE;
        synchronized (YumiGhostController.class) {
            before = mask();
            prefs.edit().putBoolean(ACTIVE, false).putLong(UNTIL, 0).putInt(MASK, defaults)
                    .putInt("custom", defaults).remove("days").remove("start").remove("end")
                    .remove("skip").remove(EXCEPT).apply();
            scheduleTileRefresh();
            org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
        }
        recordMaskChanges(before, defaults);
        recordScheduleChange(beforeDays, beforeStart, beforeEnd, 0, 1320, 480);
        recordExceptionCount(beforeExceptions, 0);
    }

    /** Clear account-local schedule and chat exceptions without changing the selected privacy mask. */
    public void resetScheduleAndExceptions() {
        int beforeDays = days(), beforeStart = start(), beforeEnd = end();
        int beforeExceptions = exceptions().size();
        synchronized (YumiGhostController.class) {
            prefs.edit().remove("days").remove("start").remove("end").remove("skip").remove(EXCEPT).apply();
            scheduleTileRefresh();
            org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
        }
        recordScheduleChange(beforeDays, beforeStart, beforeEnd, 0, 1320, 480);
        recordExceptionCount(beforeExceptions, 0);
    }

    private static int clampMinute(int value) { return Math.max(0, Math.min(1439, value)); }

    private static String scheduleHistoryValue(int days, int start, int end) {
        if ((days & 127) == 0) {
            return org.telegram.messenger.yumigram.util.YumiLocale.getString(
                    org.telegram.messenger.R.string.YumiGhostScheduleOff);
        }
        java.util.Locale locale = org.telegram.messenger.LocaleController.getInstance() == null
                ? java.util.Locale.getDefault()
                : org.telegram.messenger.LocaleController.getInstance().getCurrentLocale();
        if (locale == null) locale = java.util.Locale.getDefault();
        String[] names = new java.text.DateFormatSymbols(locale).getShortWeekdays();
        java.util.ArrayList<String> selectedDays = new java.util.ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            if ((days & (1 << i)) != 0) selectedDays.add(names[(i + 1) % 7 + 1]);
        }
        int fromMinute = clampMinute(start), untilMinute = clampMinute(end);
        String from = String.format(java.util.Locale.ROOT, "%02d:%02d", fromMinute / 60, fromMinute % 60);
        String until = String.format(java.util.Locale.ROOT, "%02d:%02d", untilMinute / 60, untilMinute % 60);
        return org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiGhostScheduleValue",
                org.telegram.messenger.R.string.YumiGhostScheduleValue,
                android.text.TextUtils.join(" · ", selectedDays), from, until);
    }

    private static void recordScheduleChange(int beforeDays, int beforeStart, int beforeEnd,
                                             int afterDays, int afterStart, int afterEnd) {
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                org.telegram.messenger.R.string.YumiMenuGhost,
                scheduleHistoryValue(beforeDays, beforeStart, beforeEnd),
                scheduleHistoryValue(afterDays, afterStart, afterEnd));
    }

    private static void recordExceptionCount(int before, int after) {
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                org.telegram.messenger.R.string.YumiGhostExceptions,
                Integer.toString(before), Integer.toString(after));
    }

    public void schedule(int days, int start, int end) {
        int beforeDays = days(), beforeStart = start(), beforeEnd = end();
        synchronized (YumiGhostController.class) {
            days &= 127;
            if (days == 0) {
                prefs.edit().remove("days").remove("skip").apply();
                scheduleTileRefresh();
                org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
            } else {
                long deadline = until();
                boolean keepManualOverride = prefs.getBoolean(ACTIVE, false)
                        && (deadline == 0 || deadline > System.currentTimeMillis());
                SharedPreferences.Editor editor = prefs.edit()
                        .putInt("days", days).putInt("start", clampMinute(start)).putInt("end", clampMinute(end))
                        .remove("skip");
                // Saving a weekly schedule must not turn off an already active manual
                // session. Once its deadline passes, active() hands control back to the schedule.
                if (!keepManualOverride) editor.putBoolean(ACTIVE, false).remove(UNTIL);
                editor.apply();
                scheduleTileRefresh();
                org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
            }
        }
        recordScheduleChange(beforeDays, beforeStart, beforeEnd, days(), start(), end());
    }

    /** Keep the Quick Settings tile in sync when a timed session or schedule changes state. */
    public void scheduleTileRefresh() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return;
        try {
            Intent intent = new Intent(context, YumiGhostRefreshReceiver.class).setAction(TILE_REFRESH_ACTION)
                    .putExtra("account", account).putExtra("owner", owner);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(context, account, intent, flags);
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarms == null) return;
            long deadline = nextTileBoundary();
            if (deadline > System.currentTimeMillis()) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pending);
            } else {
                alarms.cancel(pending);
                pending.cancel();
            }
        } catch (RuntimeException error) {
            org.telegram.messenger.FileLog.e("Yumigram Ghost tile scheduling failed", error);
        }
    }

    private long nextTileBoundary() {
        long now = System.currentTimeMillis();
        if (prefs.getBoolean(ACTIVE, false)) {
            long deadline = until();
            if (deadline > now) return deadline;
            if (deadline == 0) return 0;
        }
        long end = scheduledEnd();
        if (end > now) return end;
        return days() == 0 ? 0 : nextOpening(Calendar.getInstance(), days(), start());
    }

    public static void handleTileRefresh(Context context, int account, long owner) {
        if (context == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || owner == 0
                || UserConfig.getInstance(account).getClientUserId() != owner) return;
        YumiGhostController profile = forAccount(account);
        profile.scheduleTileRefresh();
        if (UserConfig.selectedAccount == account) org.telegram.ui.YumiGhostTileService.requestRefresh(context);
    }

    // The selected weekday is the start day, including windows spanning midnight.
    static long windowEnd(Calendar now, int days, int start, int end) {
        if (days == 0) return 0;
        Calendar opening = (Calendar) now.clone();
        opening.set(Calendar.SECOND, 0);
        opening.set(Calendar.MILLISECOND, 0);
        opening.set(Calendar.HOUR_OF_DAY, start / 60);
        opening.set(Calendar.MINUTE, start % 60);
        if (opening.after(now)) opening.add(Calendar.DAY_OF_MONTH, -1);
        int weekday = (opening.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        if ((days & (1 << weekday)) == 0) return 0;
        if (end <= start) opening.add(Calendar.DAY_OF_MONTH, 1);
        opening.set(Calendar.HOUR_OF_DAY, end / 60);
        opening.set(Calendar.MINUTE, end % 60);
        return opening.after(now) ? opening.getTimeInMillis() : 0;
    }

    private long scheduledEnd() {
        int days = days();
        return days == 0 ? 0 : windowEnd(Calendar.getInstance(), days, start(), end());
    }

    public boolean active() {
        synchronized (YumiGhostController.class) {
            long now = System.currentTimeMillis();
            if (prefs.getBoolean(ACTIVE, false) && (until() == 0 || until() > now)) return true;
            return prefs.getLong("skip", 0) <= now && scheduledEnd() > now;
        }
    }

    // Manual activation between scheduled windows hands control back at the next opening.
    static long nextOpening(Calendar now, int days, int start) {
        Calendar next = (Calendar) now.clone();
        next.set(Calendar.HOUR_OF_DAY, start / 60);
        next.set(Calendar.MINUTE, start % 60);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i <= 7; i++) {
            int day = (next.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            if (next.after(now) && (days & (1 << day)) != 0) return next.getTimeInMillis();
            next.add(Calendar.DAY_OF_MONTH, 1);
        }
        return 0;
    }

    public void enable(boolean enabled, long deadline) {
        boolean wasActive;
        boolean isActive;
        synchronized (YumiGhostController.class) {
            wasActive = active();
            if (enabled && deadline == 0 && days() != 0) {
                long end = scheduledEnd();
                deadline = end != 0 ? end : nextOpening(Calendar.getInstance(), days(), start());
            }
            prefs.edit().putBoolean(ACTIVE, enabled).putLong(UNTIL, enabled ? deadline : 0)
                    // A timed manual session temporarily overrides a schedule; once it expires,
                    // the schedule should resume if its window is still open. Explicitly turning
                    // Ghost Mode off skips only the remainder of the current scheduled window.
                    .putLong("skip", enabled ? 0 : scheduledEnd()).apply();
            scheduleTileRefresh();
            isActive = active();
            org.telegram.ui.YumiGhostTileService.requestRefresh(ApplicationLoader.applicationContext);
        }
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordChange("ghost_mode", wasActive, isActive);
    }

    public Set<String> exceptions() {
        return Collections.unmodifiableSet(new HashSet<>(prefs.getStringSet(EXCEPT, Collections.emptySet())));
    }

    public void exclude(long id, boolean exclude) {
        int before;
        int after;
        synchronized (YumiGhostController.class) {
            if (id == 0) return;
            Set<String> values = new HashSet<>(exceptions());
            before = values.size();
            boolean changed = exclude ? values.add(Long.toString(id)) : values.remove(Long.toString(id));
            if (!changed) return;
            prefs.edit().putStringSet(EXCEPT, values).apply();
            after = values.size();
        }
        recordExceptionCount(before, after);
    }

    public boolean suppress(int bit, long dialog) {
        synchronized (YumiGhostController.class) {
            return has(bit) && active() && (bit == ONLINE || !exceptions().contains(Long.toString(dialog)));
        }
    }
}
