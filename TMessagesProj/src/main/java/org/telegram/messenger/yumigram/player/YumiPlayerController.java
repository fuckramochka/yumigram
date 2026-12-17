package org.telegram.messenger.yumigram.player;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.audiofx.Equalizer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;

/**
 * Controller for Yumigram (Юмиграм) enhanced media player features.
 */
public class YumiPlayerController {

    private static final String TAG = "YumiPlayerController";
    private static final String EQ_PRESET_CUSTOM = "preset_custom";
    private static final String EQ_PRESET_INDEX = "preset_index";
    private static final String EQ_PRESET_DEFAULT = "preset_default";
    private static Equalizer equalizer;
    private static java.lang.ref.WeakReference<Runnable> listener = new java.lang.ref.WeakReference<>(null);

    public static void listen(Runnable refresh) { listener = new java.lang.ref.WeakReference<>(refresh); }
    public static void unlisten(Runnable refresh) { if (listener.get() == refresh) listener.clear(); }
    private static void notifyControls() {
        sleepTimerHandler.post(() -> {
            Runnable refresh = listener.get();
            if (refresh != null) refresh.run();
        });
    }

    private static int currentSession;
    private static int lastAudioSessionId = 0;

    private static final Handler sleepTimerHandler = new Handler(Looper.getMainLooper());
    private static final String SLEEP_TIMER_ACTION = "org.telegram.yumigram.player.SLEEP_TIMER";
    private static final String SLEEP_DEADLINE = "sleep_deadline_wall";
    private static final String SLEEP_ACCOUNT = "sleep_account";
    private static final String SLEEP_OWNER = "sleep_owner";
    private static Runnable sleepTimerRunnable;
    private static long sleepTimerDeadlineMs;
    private static int sleepTimerAccount = -1;
    private static long sleepTimerOwner;
    private static final EndOfTrackTimer endOfTrackTimer = new EndOfTrackTimer();

    /**
     * Attaches or updates the audio equalizer for the current audio session.
     */
    public static synchronized void attachEqualizer(int audioSessionId) {
        notifyControls();
        currentSession = audioSessionId;
        if (!YumiConfig.isEqualizerEnabled() || audioSessionId <= 0) {
            releaseEqualizer();
            return;
        }

        if (equalizer != null && lastAudioSessionId == audioSessionId) {
            return;
        }

        releaseEqualizer();
        try {
            lastAudioSessionId = audioSessionId;
            equalizer = new Equalizer(0, audioSessionId);
            if (equalizer.setEnabled(true) != android.media.audiofx.AudioEffect.SUCCESS)
                throw new IllegalStateException("Equalizer unavailable");
            restoreCurve();
            org.telegram.messenger.yumigram.YumiDiagnostics.record(org.telegram.messenger.yumigram.YumiDiagnostics.Event.EQ_CONNECTED);
            FileLog.d(TAG + ": Equalizer attached to session " + audioSessionId);
        } catch (Exception e) {
            org.telegram.messenger.yumigram.YumiDiagnostics.record(org.telegram.messenger.yumigram.YumiDiagnostics.Event.EQ_FAILED);
            releaseEqualizer();
            FileLog.e(TAG, e);
        }
    }

    public static synchronized void refreshEqualizer() {
        attachEqualizer(currentSession);
    }

    private static android.content.SharedPreferences prefs() {
        android.content.Context context = org.telegram.messenger.ApplicationLoader.applicationContext;
        if (context == null) throw new IllegalStateException("Application context is not ready");
        return context.getSharedPreferences("yumi_audio", android.content.Context.MODE_PRIVATE);
    }

    private static void restoreCurve() {
        short[] range = equalizer.getBandLevelRange();
        var saved = prefs();
        boolean hasSavedBand = false;
        for (short i = 0; i < equalizer.getNumberOfBands(); i++) {
            String key = "hz_" + equalizer.getCenterFreq(i);
            if (saved.contains(key)) {
                hasSavedBand = true;
                equalizer.setBandLevel(i,
                        (short)Math.max(range[0], Math.min(range[1], saved.getInt(key, 0))));
            } else if (saved.getBoolean(EQ_PRESET_DEFAULT, false)) {
                equalizer.setBandLevel(i, (short)Math.max(range[0], Math.min(range[1], 0)));
            }
        }
        // Older versions stored manual bands without tracking whether a
        // platform preset had been selected. Such curves should read as custom.
        if (!saved.contains(EQ_PRESET_CUSTOM) && hasSavedBand)
            saved.edit().putBoolean(EQ_PRESET_CUSTOM, true).apply();
    }

    /** Portable manual bands keyed by center frequency, so devices with different EQ layouts can share them. */
    public static synchronized java.util.Map<Integer, Integer> savedCurve() {
        java.util.LinkedHashMap<Integer, Integer> result = new java.util.LinkedHashMap<>();
        if (org.telegram.messenger.ApplicationLoader.applicationContext == null)
            return java.util.Collections.unmodifiableMap(result);
        for (java.util.Map.Entry<String, ?> entry : prefs().getAll().entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("hz_") || !(entry.getValue() instanceof Integer)) continue;
            try {
                int frequency = Integer.parseInt(key.substring(3));
                int gain = (Integer) entry.getValue();
                if (frequency > 0 && frequency <= 1_000_000 && gain >= -1500 && gain <= 1500)
                    result.put(frequency, gain);
            } catch (NumberFormatException ignored) {}
        }
        return java.util.Collections.unmodifiableMap(result);
    }

    public static boolean hasSavedCurve() { return !savedCurve().isEmpty(); }

    public static void resetSavedCurve() {
        java.util.Map<Integer, Integer> before = savedCurve();
        if (before.isEmpty()) return;
        restoreSavedCurve(java.util.Collections.emptyMap());
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                org.telegram.messenger.R.string.YumiMusicShort,
                org.telegram.messenger.yumigram.util.YumiLocale.getString(org.telegram.messenger.R.string.YumiEqCustom),
                org.telegram.messenger.yumigram.util.YumiLocale.getString(org.telegram.messenger.R.string.YumiEqDefault));
    }

    /** Replaces the saved curve, applying matching bands and neutralizing unmatched device bands. */
    public static synchronized void restoreSavedCurve(java.util.Map<Integer, Integer> curve) {
        if (org.telegram.messenger.ApplicationLoader.applicationContext == null) return;
        var settings = prefs();
        var editor = settings.edit();
        for (String key : settings.getAll().keySet()) if (key.startsWith("hz_")) editor.remove(key);
        java.util.LinkedHashMap<Integer, Integer> accepted = new java.util.LinkedHashMap<>();
        if (curve != null) for (java.util.Map.Entry<Integer, Integer> entry : curve.entrySet()) {
            Integer frequency = entry.getKey();
            Integer gain = entry.getValue();
            if (frequency == null || gain == null || frequency <= 0 || frequency > 1_000_000
                    || gain < -1500 || gain > 1500) continue;
            accepted.put(frequency, gain);
            editor.putInt("hz_" + frequency, gain);
        }
        editor.apply();
        prefs().edit().putBoolean(EQ_PRESET_CUSTOM, !accepted.isEmpty())
                .putBoolean(EQ_PRESET_DEFAULT, accepted.isEmpty())
                .remove(EQ_PRESET_INDEX).apply();
        try {
            if (equalizer != null && equalizer.hasControl()) {
                short[] range = equalizer.getBandLevelRange();
                for (short band = 0; band < equalizer.getNumberOfBands(); band++) {
                    Integer gain = accepted.get((int) equalizer.getCenterFreq(band));
                    // A band absent from the imported device-independent curve
                    // has no saved intent on this device; neutralize it instead
                    // of leaving a stale value from the curve being replaced.
                    int target = gain == null ? 0 : gain;
                    equalizer.setBandLevel(band, (short) Math.max(range[0], Math.min(range[1], target)));
                }
            }
        } catch (RuntimeException error) {
            FileLog.e(TAG + ": Could not apply imported equalizer curve", error);
        }
        notifyControls();
    }

    public static final class Curve {
        public final int[] frequency, gain;
        public final int min, max;
        public final int currentPreset;
        public final String[] presets;
        private final Equalizer source;

        private Curve(Equalizer eq) {
            source = eq;
            short[] range = eq.getBandLevelRange();
            min = range[0];
            max = range[1];
            frequency = new int[eq.getNumberOfBands()];
            gain = new int[frequency.length];
            for (short i = 0; i < frequency.length; i++) {
                frequency[i] = eq.getCenterFreq(i);
                gain[i] = eq.getBandLevel(i);
            }
            presets = new String[Math.max(0, eq.getNumberOfPresets())];
            for (short i = 0; i < presets.length; i++) presets[i] = eq.getPresetName(i);
            var saved = prefs();
            if (saved.getBoolean(EQ_PRESET_DEFAULT, false)) {
                currentPreset = -2;
            } else if (saved.getBoolean(EQ_PRESET_CUSTOM, false)) {
                currentPreset = -1;
            } else {
                int systemPreset = eq.getCurrentPreset();
                int storedPreset = saved.getInt(EQ_PRESET_INDEX, systemPreset);
                currentPreset = storedPreset >= 0 && storedPreset < presets.length
                        ? storedPreset : systemPreset;
            }
        }

        public boolean adjust(int index, int value) {
            synchronized (YumiPlayerController.class) {
                if (source != equalizer || index < 0 || index >= frequency.length || value < min || value > max) return false;
                try {
                    source.setBandLevel((short)index, (short)value);
                    gain[index] = value;
                    prefs().edit().putInt("hz_" + frequency[index], value)
                            .putBoolean(EQ_PRESET_CUSTOM, true)
                            .putBoolean(EQ_PRESET_DEFAULT, false)
                            .remove(EQ_PRESET_INDEX).apply();
                    return true;
                } catch (RuntimeException e) { FileLog.e(e); return false; }
            }
        }

        public boolean preset(int index) {
            synchronized (YumiPlayerController.class) {
                if (source != equalizer || index < 0 || index >= presets.length) return false;
                try {
                    source.usePreset((short)index);
                    var editor = prefs().edit();
                    for (short i = 0; i < gain.length; i++) {
                        gain[i] = source.getBandLevel(i);
                        editor.putInt("hz_" + frequency[i], gain[i]);
                    }
                    editor.putBoolean(EQ_PRESET_CUSTOM, false).putBoolean(EQ_PRESET_DEFAULT, false)
                            .putInt(EQ_PRESET_INDEX, index);
                    editor.apply();
                    return true;
                } catch (RuntimeException e) { FileLog.e(e); return false; }
            }
        }
    }

    public static synchronized Curve curve() {
        try {
            return equalizer == null || !equalizer.hasControl() ? null : new Curve(equalizer);
        } catch (RuntimeException e) {
            FileLog.e(e);
            return null;
        }
    }

    /**
     * Releases active equalizer instance.
     */
    public static synchronized void releaseEqualizer() {
        if (equalizer != null) {
            try {
                equalizer.release();
            } catch (Exception e) {
                FileLog.e(TAG, e);
            }
            equalizer = null;
            lastAudioSessionId = 0;
        }
    }

    /**
     * Starts a sleep timer to pause playback after specified minutes.
     */
    public static synchronized boolean startSleepTimer(int minutes) {
        if (minutes <= 0) return false;
        minutes = Math.min(minutes, 7 * 24 * 60);
        String timerBefore = sleepTimerHistoryValue();
        var playing = MediaController.getInstance().getPlayingMessageObject();
        int playingAccount = playing == null ? -1 : playing.currentAccount;
        int scheduledAccount = playingAccount >= 0 && playingAccount < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                ? playingAccount : org.telegram.messenger.UserConfig.selectedAccount;
        if (scheduledAccount < 0 || scheduledAccount >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT) return false;
        long scheduledOwner = org.telegram.messenger.UserConfig.getInstance(scheduledAccount).getClientUserId();
        if (scheduledOwner == 0) return false;
        long scheduledDeadline = System.currentTimeMillis() + minutes * 60_000L;
        boolean persisted = prefs().edit().putLong(SLEEP_DEADLINE, scheduledDeadline)
                .putInt(SLEEP_ACCOUNT, scheduledAccount).putLong(SLEEP_OWNER, scheduledOwner).commit();
        if (!persisted) {
            // Keep the old timer active if persisting its replacement fails.
            return false;
        }
        if (sleepTimerRunnable != null) sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
        sleepTimerRunnable = null;
        cancelSleepAlarm(org.telegram.messenger.ApplicationLoader.applicationContext);
        sleepTimerAccount = scheduledAccount;
        sleepTimerOwner = scheduledOwner;
        sleepTimerDeadlineMs = scheduledDeadline;
        endOfTrackTimer.clear();
        scheduleSleepAlarm(scheduledAccount, scheduledOwner, scheduledDeadline);
        sleepTimerRunnable = () -> finishSleepTimer(scheduledAccount, scheduledOwner, scheduledDeadline);
        sleepTimerHandler.postDelayed(sleepTimerRunnable, Math.max(0, sleepTimerDeadlineMs - System.currentTimeMillis()));
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                org.telegram.messenger.R.string.YumiSleepTimer, timerBefore,
                org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiSleepTimerMinutes",
                        org.telegram.messenger.R.string.YumiSleepTimerMinutes, minutes));
        notifyControls();
        return true;
    }

    private static String sleepTimerHistoryValue() {
        if (!isSleepTimerActive())
            return org.telegram.messenger.yumigram.util.YumiLocale.getString(
                    org.telegram.messenger.R.string.YumiSleepTimerOff);
        return org.telegram.messenger.yumigram.util.YumiLocale.formatString("YumiSleepTimerMinutes",
                org.telegram.messenger.R.string.YumiSleepTimerMinutes, getSleepTimerRemainingMinutes());
    }

    private static PendingIntent sleepAlarmIntent(Context context, int account, long owner, long deadline, int flags) {
        Intent intent = new Intent(context, YumiSleepTimerReceiver.class).setAction(SLEEP_TIMER_ACTION)
                .putExtra("account", account).putExtra("owner", owner).putExtra("deadline", deadline);
        int immutable = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        return PendingIntent.getBroadcast(context, 0, intent, flags | immutable);
    }

    private static void scheduleSleepAlarm(int account, long owner, long deadline) {
        Context context = org.telegram.messenger.ApplicationLoader.applicationContext;
        if (context == null || account < 0 || owner == 0 || deadline <= 0) return;
        try {
            AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarm != null) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline,
                    sleepAlarmIntent(context, account, owner, deadline, PendingIntent.FLAG_UPDATE_CURRENT));
        } catch (RuntimeException error) {
            FileLog.e(TAG, error);
        }
    }

    /** Reschedules the durable wall-clock deadline after device reboot. */
    public static void restoreSleepTimer(Context context) {
        if (context == null) return;
        var saved = context.getSharedPreferences("yumi_audio", Context.MODE_PRIVATE);
        long deadline = saved.getLong(SLEEP_DEADLINE, 0);
        int account = saved.getInt(SLEEP_ACCOUNT, -1);
        long owner = saved.getLong(SLEEP_OWNER, 0);
        if (deadline <= 0) return;
        if (account < 0 || account >= org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT || owner == 0
                || org.telegram.messenger.UserConfig.getInstance(account).getClientUserId() != owner) {
            clearSleepTimerState();
            return;
        }
        sleepTimerAccount = account;
        sleepTimerOwner = owner;
        sleepTimerDeadlineMs = deadline;
        if (deadline <= System.currentTimeMillis()) finishSleepTimer(account, owner, deadline);
        else {
            scheduleSleepAlarm(account, owner, deadline);
            if (sleepTimerRunnable == null) {
                sleepTimerRunnable = () -> finishSleepTimer(account, owner, deadline);
                sleepTimerHandler.postDelayed(sleepTimerRunnable, deadline - System.currentTimeMillis());
            }
        }
    }

    public static void onSleepTimerAlarm(int account, long owner, long deadline) {
        finishSleepTimer(account, owner, deadline);
    }

    private static synchronized void finishSleepTimer(int account, long owner, long deadline) {
        var saved = prefs();
        if (saved.getLong(SLEEP_DEADLINE, 0) != deadline
                || saved.getInt(SLEEP_ACCOUNT, -1) != account || saved.getLong(SLEEP_OWNER, 0) != owner) return;
        boolean cleared = saved.edit().remove(SLEEP_DEADLINE).remove(SLEEP_ACCOUNT).remove(SLEEP_OWNER).commit();
        if (!cleared) {
            // A storage error must not suppress the actual sleep action. SharedPreferences
            // applies edits to its in-memory state before commit reports disk failure; retry
            // persistence asynchronously, then complete the timer normally.
            saved.edit().remove(SLEEP_DEADLINE).remove(SLEEP_ACCOUNT).remove(SLEEP_OWNER).apply();
            FileLog.e(TAG + ": Could not persist sleep timer completion; retrying asynchronously");
        }
        cancelSleepAlarm(org.telegram.messenger.ApplicationLoader.applicationContext);
        if (sleepTimerRunnable != null) sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
        sleepTimerRunnable = null;
        sleepTimerDeadlineMs = 0;
        sleepTimerAccount = -1;
        sleepTimerOwner = 0;
        if (account >= 0 && account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && owner != 0 && owner == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId()) {
            MediaController controller = MediaController.getInstance();
            var track = controller.getPlayingMessageObject();
            if (track != null && track.currentAccount == account && track.isMusic()) controller.pauseMessage(track);
        }
        org.telegram.messenger.yumigram.YumiDiagnostics.record(
                org.telegram.messenger.yumigram.YumiDiagnostics.Event.SLEEP_TIMER_FINISHED);
        FileLog.d(TAG + ": Sleep timer triggered, paused playback.");
        notifyControls();
    }

    private static void clearSleepTimerState() {
        Context context = org.telegram.messenger.ApplicationLoader.applicationContext;
        if (context != null) {
            var storage = context.getSharedPreferences("yumi_audio", Context.MODE_PRIVATE);
            boolean cleared = storage.edit().remove(SLEEP_DEADLINE).remove(SLEEP_ACCOUNT).remove(SLEEP_OWNER).commit();
            if (!cleared) {
                // A failed commit still updates SharedPreferences' in-memory view, but an old
                // on-disk deadline could otherwise restore a timer the user already canceled.
                storage.edit().remove(SLEEP_DEADLINE).remove(SLEEP_ACCOUNT).remove(SLEEP_OWNER).apply();
                FileLog.e(TAG + ": Could not persist sleep timer cancellation; retrying asynchronously");
            }
            cancelSleepAlarm(context);
        }
        sleepTimerDeadlineMs = 0;
        sleepTimerAccount = -1;
        sleepTimerOwner = 0;
        if (sleepTimerRunnable != null) sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
        sleepTimerRunnable = null;
    }

    private static void cancelSleepAlarm(Context context) {
        if (context == null) return;
        PendingIntent pending = sleepAlarmIntent(context, 0, 0, 0, PendingIntent.FLAG_NO_CREATE);
        if (pending == null) return;
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm != null) alarm.cancel(pending);
        pending.cancel();
    }

    /**
     * Cancels active sleep timer.
     */
    public static synchronized void cancelSleepTimer() {
        String timerBefore = sleepTimerHistoryValue();
        Context context = org.telegram.messenger.ApplicationLoader.applicationContext;
        cancelSleepAlarm(context);
        clearSleepTimerState();
        endOfTrackTimer.clear();
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                org.telegram.messenger.R.string.YumiSleepTimer, timerBefore,
                org.telegram.messenger.yumigram.util.YumiLocale.getString(
                        org.telegram.messenger.R.string.YumiSleepTimerOff));
        notifyControls();
    }

    /**
     * Checks if sleep timer is running.
     */
    public static boolean isSleepTimerActive() {
        Context context = org.telegram.messenger.ApplicationLoader.applicationContext;
        if (context == null) return false;
        long deadline = context.getSharedPreferences("yumi_audio", Context.MODE_PRIVATE).getLong(SLEEP_DEADLINE, 0);
        if (deadline <= 0) return false;
        if (sleepTimerRunnable == null) restoreSleepTimer(context);
        return context.getSharedPreferences("yumi_audio", Context.MODE_PRIVATE).getLong(SLEEP_DEADLINE, 0) > 0;
    }

    public static int getSleepTimerRemainingMinutes() {
        Context context = org.telegram.messenger.ApplicationLoader.applicationContext;
        if (context == null || !isSleepTimerActive()) return 0;
        long deadline = context.getSharedPreferences("yumi_audio", Context.MODE_PRIVATE).getLong(SLEEP_DEADLINE, 0);
        long remainingMs = Math.max(0, deadline - System.currentTimeMillis());
        return (int) Math.max(1, (remainingMs + 59_999L) / 60_000L);
    }

    private static EndOfTrackTimer.Track trackKey(MessageObject track, long source) {
        if (track == null || source == 0 || track.currentAccount < 0
                || track.currentAccount >= UserConfig.MAX_ACCOUNT_COUNT || !track.isMusic()) return null;
        long owner = UserConfig.getInstance(track.currentAccount).getClientUserId();
        return owner == 0 ? null : new EndOfTrackTimer.Track(track.currentAccount, owner,
                track.getDialogId(), track.getId(), track.eventId, source);
    }

    private static EndOfTrackTimer.Track liveTrackKey(MessageObject track) {
        return trackKey(track, MediaController.getInstance().getLocalMusicSource(track));
    }

    public static boolean canSleepAfterCurrentTrack(MessageObject track) {
        return EndOfTrackTimer.readLocalSource(() -> liveTrackKey(track)) != null;
    }

    public static synchronized boolean startSleepAfterCurrentTrack(MessageObject selectedTrack) {
        EndOfTrackTimer.Track key = EndOfTrackTimer.readLocalSource(() -> liveTrackKey(selectedTrack));
        // A stale sheet or a source without a reliable end callback must not
        // replace a valid ordinary (minutes-based) sleep timer.
        if (key == null) return false;
        cancelSleepTimer();
        boolean armed = endOfTrackTimer.arm(key);
        if (armed) notifyControls();
        return armed;
    }

    public static synchronized boolean isSleepAfterCurrentTrack() {
        if (!endOfTrackTimer.isArmed()) return false;
        MediaController media = MediaController.getInstance();
        MessageObject track = media.getPlayingMessageObject();
        return endOfTrackTimer.matches(EndOfTrackTimer.readLocalSource(() -> liveTrackKey(track)));
    }

    /** Called on decoder teardown or when handing playback off to an external source. */
    public static synchronized void clearSleepAfterCurrentTrack() {
        if (endOfTrackTimer.clear()) notifyControls();
    }

    public static synchronized boolean consumeSleepAfterCurrentTrack(MessageObject track) {
        if (!endOfTrackTimer.isArmed()) return false;
        boolean shouldPause = endOfTrackTimer.completeLiveSource(() -> liveTrackKey(track));
        if (!endOfTrackTimer.isArmed()) notifyControls();
        return shouldPause;
    }
}
