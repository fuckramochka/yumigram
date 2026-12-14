package org.telegram.messenger.yumigram.update;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.R;

/** Keeps a user-started release download alive and exposes pause, resume and cancel actions. */
public final class YumiUpdateDownloadService extends Service {
    private static final String CHANNEL = "yumi_update_downloads";
    private static final String STATE_PREFS = "yumi_update_service_state";
    private static final int NOTIFICATION_ID = 74031;
    private static final String START = "org.telegram.yumigram.update.START";
    private static final String PAUSE = "org.telegram.yumigram.update.PAUSE";
    private static final String CANCEL = "org.telegram.yumigram.update.CANCEL";
    private YumiUpdateManager.UpdateInfo update;
    private long downloadGeneration;
    private long lastSampleAt, lastSampleBytes, bytesPerSecond;

    public static synchronized boolean start(Context context, YumiUpdateManager.UpdateInfo update) {
        if (context == null || !isValidUpdate(update)) return false;
        if (YumiUpdateManager.isDownloading()) return false;
        // Reserve one immutable asset before starting the service. The manager's
        // in-memory flag is set only when onStartCommand reaches downloadApk(),
        // so it alone cannot prevent two quick taps for different releases from
        // overwriting the durable job identity in that gap.
        YumiUpdateManager.UpdateInfo active = restoreActive(context);
        if (active != null && !sameUpdate(active, update)) return false;
        YumiUpdateManager.UpdateInfo paused = getPausedDownload(context);
        if (paused != null && !sameUpdate(paused, update)) return false;
        persist(context, update, false);
        Intent intent = new Intent(context, YumiUpdateDownloadService.class).setAction(START)
                .putExtra("tag", update.tagName).putExtra("name", update.name)
                .putExtra("changelog", update.changelog).putExtra("url", update.apkUrl)
                .putExtra("size", update.apkSize).putExtra("sha256", update.sha256)
                .putExtra("published", update.publishedAt);
        try {
            ContextCompat.startForegroundService(context, intent);
            return true;
        } catch (RuntimeException error) {
            // The OS may reject a background start after the UI already persisted
            // the job. Keep it explicitly resumable instead of leaving an orphaned
            // "active" state that is retried as a phantom foreground download.
            persist(context, update, true);
            org.telegram.messenger.FileLog.e("Yumi update service could not start", error);
            return false;
        }
    }

    /** Cancels a release from the foreground screen and also clears paused state after process death. */
    public static synchronized void cancel(Context context, YumiUpdateManager.UpdateInfo update) {
        if (context == null || update == null) return;
        if (YumiUpdateManager.isDownloading()) {
            YumiUpdateManager.cancelDownload(update);
            return;
        }
        YumiUpdateManager.cancelDownload(update);
        clearIfMatches(context, update);
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID);
    }

    /** True while an unpaused service job should be restored after process death. */
    public static boolean hasRestorableDownload(Context context, YumiUpdateManager.UpdateInfo expected) {
        if (context == null || !isValidUpdate(expected)) return false;
        android.content.SharedPreferences state = context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE);
        if (state.getBoolean("paused", true)) return false;
        return sameUpdate(restoreActive(context), expected);
    }

    /** A stopped job can still be resumed from its saved range files. */
    public static boolean hasPausedDownload(Context context, YumiUpdateManager.UpdateInfo expected) {
        if (context == null || !isValidUpdate(expected)) return false;
        android.content.SharedPreferences state = context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE);
        YumiUpdateManager.UpdateInfo saved = restoreAny(context);
        return state.getBoolean("paused", true) && isValidUpdate(saved) && sameUpdate(saved, expected);
    }

    /** True when the paused asset stopped with an error, so the screen can show failure + retry. */
    public static boolean hasFailedDownload(Context context, YumiUpdateManager.UpdateInfo expected) {
        if (context == null || !isValidUpdate(expected)) return false;
        android.content.SharedPreferences state = context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE);
        return state.getBoolean("paused", true) && state.getBoolean("failed", false)
                && sameUpdate(restoreAny(context), expected);
    }

    /** Returns the persisted paused/failed asset so the update screen can show a blocker after process death. */
    public static YumiUpdateManager.UpdateInfo getPausedDownload(Context context) {
        if (context == null || !context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE).getBoolean("paused", true))
            return null;
        YumiUpdateManager.UpdateInfo info = restoreAny(context);
        return isValidUpdate(info) ? info : null;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onTimeout(int startId, int fgsType) {
        // Android 15+ enforces a daily time limit for dataSync foreground
        // services. Preserve resumable blocks and leave a clear paused state.
        synchronized (YumiUpdateDownloadService.class) {
            YumiUpdateManager.UpdateInfo active = update;
            if (isValidUpdate(active) && sameUpdate(restoreAny(this), active)) {
                java.io.File completedApk = YumiUpdateManager.getDownloadedApk(active);
                if (completedApk != null) {
                    clearIfMatches(this, active);
                    notifyState(getString(R.string.YumiUpdateInstallNow), 100, false, false);
                } else {
                    // Persist the pause even if the timeout arrives after the
                    // reservation but before the download queue marks itself active.
                    // Otherwise START_STICKY can restore a phantom running job.
                    YumiUpdateManager.pauseDownload(active);
                    persist(this, active, true);
                    notifyPausedState();
                }
            }
            org.telegram.messenger.FileLog.d("Yumi update download service reached its dataSync time limit");
            stopForeground(false);
            stopSelf(startId);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        ensureChannel();
        String action = intent == null ? null : intent.getAction();
        if (intent == null) {
            update = restoreActive(this);
            if (update == null) {
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            action = START;
        }
        if (PAUSE.equals(action)) {
            if (!YumiUpdateManager.isDownloading()) {
                YumiUpdateManager.UpdateInfo target = intent == null ? update : fromIntent(intent);
                // Notification actions can outlive the job that created them.
                // Do not let a stale pause action replace a newer persisted
                // reservation after the original process has died.
                if (isValidUpdate(target) && sameUpdate(restoreAny(this), target)) {
                    update = target;
                    persist(this, target, true);
                    notifyPausedState();
                }
                stopForeground(false);
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            YumiUpdateManager.UpdateInfo target = intent == null ? update : fromIntent(intent);
            if (YumiUpdateManager.pauseDownload(target)) {
                persist(this, target, true);
                notifyState(getString(R.string.YumiUpdatePaused), 0, true, false);
            }
            return START_NOT_STICKY;
        }
        if (CANCEL.equals(action)) {
            synchronized (YumiUpdateDownloadService.class) {
                YumiUpdateManager.UpdateInfo target = intent == null ? update : fromIntent(intent);
                if (!YumiUpdateManager.isDownloading()) {
                    boolean isSavedJob = sameUpdate(restoreAny(this), target);
                    YumiUpdateManager.cancelDownload(target);
                    clearIfMatches(this, target);
                    if (isSavedJob && (update == null || sameUpdate(update, target))) {
                        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID);
                        stopForeground(true);
                        stopSelf(startId);
                    }
                    return START_NOT_STICKY;
                }
                YumiUpdateManager.cancelDownload(target);
                clearIfMatches(this, target);
                return START_NOT_STICKY;
            }
        }
        if (!START.equals(action)) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        // Serialize reservation validation with foreground starts/cancels. If
        // cancellation lands between the durable-state check and setting the
        // manager's in-memory active flag, the service could otherwise start a
        // download after its saved job had already been removed.
        synchronized (YumiUpdateDownloadService.class) {
            // A duplicate start must not replace the identity carried by the active
            // notification actions. The manager has one process-wide download slot.
            if (YumiUpdateManager.isDownloading()) return START_NOT_STICKY;
            if (intent != null) update = fromIntent(intent);
            if (!isValidUpdate(update)) {
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            // The UI can cancel a queued start before Android dispatches it. Only
            // begin work while this exact release still owns the durable reservation.
            if (!sameUpdate(restoreAny(this), update)) {
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            final YumiUpdateManager.UpdateInfo activeUpdate = update;
            // Speed samples belong to a single immutable asset. A service instance
            // can be reused for another release without being recreated.
            lastSampleAt = 0;
            lastSampleBytes = 0;
            bytesPerSecond = 0;
            final long activeGeneration = ++downloadGeneration;
            persist(this, activeUpdate, false);
            startForeground(NOTIFICATION_ID, notification(getString(R.string.YumiUpdateTransfer), 0, true, true).build());

            // The process can die after the manager verifies and renames the
            // APK, but before its success callback clears the durable job.
            // Reuse that verified final artifact instead of downloading it again.
            java.io.File completedApk = YumiUpdateManager.getDownloadedApk(activeUpdate);
            if (completedApk != null) {
                clearIfMatches(this, activeUpdate);
                notifyState(getString(R.string.YumiUpdateInstallNow), 100, false, false);
                stopForeground(false);
                stopSelf(startId);
                return START_NOT_STICKY;
            }

            YumiUpdateManager.downloadApk(activeUpdate, new YumiUpdateManager.DownloadCallback() {
                private boolean isCurrentJob() {
                    return activeGeneration == downloadGeneration
                            && sameUpdate(YumiUpdateDownloadService.this.update, activeUpdate);
                }

                @Override public void onProgress(int percent, long bytes, long total) {
                    if (!isCurrentJob() || !sameUpdate(restoreAny(YumiUpdateDownloadService.this), activeUpdate)) return;
                    long now = android.os.SystemClock.elapsedRealtime();
                    if (lastSampleAt == 0 || now - lastSampleAt >= 1000) {
                        long elapsed = now - lastSampleAt;
                        if (elapsed > 0) bytesPerSecond = bytes >= lastSampleBytes
                                ? (bytes - lastSampleBytes) * 1000L / elapsed : 0;
                        lastSampleAt = now;
                        lastSampleBytes = bytes;
                    }
                    String detail = getString(R.string.YumiUpdateDownloading, percent,
                            android.text.format.Formatter.formatFileSize(YumiUpdateDownloadService.this, bytes),
                            android.text.format.Formatter.formatFileSize(YumiUpdateDownloadService.this, total));
                    if (bytesPerSecond > 0) {
                        detail += getString(R.string.YumiUpdateRate,
                                android.text.format.Formatter.formatFileSize(YumiUpdateDownloadService.this, bytesPerSecond));
                        if (total > bytes) detail += getString(R.string.YumiUpdateEta,
                                Math.max(1, (total - bytes) / bytesPerSecond), getString(R.string.YumiUpdateSeconds));
                    }
                    notifyState(detail, percent, true, true);
                }
                @Override public void onVerifying() {
                    if (!isCurrentJob() || !sameUpdate(restoreAny(YumiUpdateDownloadService.this), activeUpdate)) return;
                    notifyState(getString(R.string.YumiUpdateVerify), 100, true, false);
                }
                @Override public void onSuccess(java.io.File apk) {
                    if (!isCurrentJob()) return;
                    if (apk == null || !apk.isFile()
                            || !sameUpdate(restoreAny(YumiUpdateDownloadService.this), activeUpdate)) {
                        stopForeground(true);
                        stopSelf();
                        return;
                    }
                    clearIfMatches(YumiUpdateDownloadService.this, activeUpdate);
                    notifyState(getString(R.string.YumiUpdateInstallNow), 100, false, false);
                    stopForeground(false);
                    stopSelf();
                }
                @Override public void onError(String error) {
                    if (!isCurrentJob()) return;
                    if (!sameUpdate(restoreAny(YumiUpdateDownloadService.this), activeUpdate)) {
                        stopForeground(true);
                        stopSelf();
                        return;
                    }
                    persist(YumiUpdateDownloadService.this, activeUpdate, true, true);
                    YumiUpdateManager.DownloadSnapshot state = YumiUpdateManager.getDownloadSnapshot(activeUpdate);
                    int progress = state.total > 0 ? (int) Math.min(100, state.bytes * 100 / state.total) : 0;
                    notifyState(getString(R.string.YumiUpdateFailed), progress, false, false);
                    stopForeground(false);
                    stopSelf();
                }
                @Override public void onPaused() {
                    if (!isCurrentJob()) return;
                    if (!sameUpdate(restoreAny(YumiUpdateDownloadService.this), activeUpdate)) {
                        stopForeground(true);
                        stopSelf();
                        return;
                    }
                    persist(YumiUpdateDownloadService.this, activeUpdate, true);
                    notifyPausedState();
                    stopForeground(false);
                    stopSelf();
                }
                @Override public void onCancelled() {
                    if (!isCurrentJob()) return;
                    clearIfMatches(YumiUpdateDownloadService.this, activeUpdate);
                    NotificationManagerCompat.from(YumiUpdateDownloadService.this).cancel(NOTIFICATION_ID);
                    stopForeground(true);
                    stopSelf();
                }
            });
            return START_STICKY;
        }
    }

    private static void persist(Context context, YumiUpdateManager.UpdateInfo info, boolean paused) {
        persist(context, info, paused, false);
    }

    private static void persist(Context context, YumiUpdateManager.UpdateInfo info,
                                boolean paused, boolean failed) {
        if (context == null || info == null) return;
        context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE).edit()
                .putString("tag", info.tagName).putString("name", info.name)
                .putString("changelog", info.changelog).putString("url", info.apkUrl)
                .putLong("size", info.apkSize).putString("sha256", info.sha256)
                .putString("published", info.publishedAt).putBoolean("paused", paused)
                .putBoolean("failed", failed).apply();
    }

    private static YumiUpdateManager.UpdateInfo restoreActive(Context context) {
        android.content.SharedPreferences saved = context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE);
        if (saved.getBoolean("paused", true)) return null;
        YumiUpdateManager.UpdateInfo info = new YumiUpdateManager.UpdateInfo(saved.getString("tag", null),
                saved.getString("name", null), saved.getString("changelog", null), saved.getString("url", null),
                saved.getLong("size", 0), saved.getString("published", null), saved.getString("sha256", null));
        return isValidUpdate(info) ? info : null;
    }

    private static void clearIfMatches(Context context, YumiUpdateManager.UpdateInfo expected) {
        if (context == null || expected == null) return;
        YumiUpdateManager.UpdateInfo saved = restoreAny(context);
        if (sameUpdate(saved, expected)) context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE).edit().clear().apply();
    }

    private static YumiUpdateManager.UpdateInfo restoreAny(Context context) {
        android.content.SharedPreferences saved = context.getSharedPreferences(STATE_PREFS, MODE_PRIVATE);
        return new YumiUpdateManager.UpdateInfo(saved.getString("tag", null), saved.getString("name", null),
                saved.getString("changelog", null), saved.getString("url", null), saved.getLong("size", 0),
                saved.getString("published", null), saved.getString("sha256", null));
    }

    private static boolean isValidUpdate(YumiUpdateManager.UpdateInfo info) {
        return info != null && !TextUtils.isEmpty(info.tagName)
                && YumiUpdateManager.isReleaseApkUrl(info.apkUrl)
                && info.sha256 != null && info.sha256.matches("[a-fA-F0-9]{64}")
                && info.apkSize > 0 && info.apkSize <= 2147483648L;
    }

    private static boolean sameUpdate(YumiUpdateManager.UpdateInfo first, YumiUpdateManager.UpdateInfo second) {
        return first != null && second != null && first.tagName != null && second.tagName != null
                && first.tagName.equals(second.tagName) && first.sha256 != null && second.sha256 != null
                && first.sha256.equalsIgnoreCase(second.sha256);
    }

    private static YumiUpdateManager.UpdateInfo fromIntent(Intent intent) {
        return new YumiUpdateManager.UpdateInfo(intent.getStringExtra("tag"), intent.getStringExtra("name"),
                intent.getStringExtra("changelog"), intent.getStringExtra("url"), intent.getLongExtra("size", 0),
                intent.getStringExtra("published"), intent.getStringExtra("sha256"));
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null && manager.getNotificationChannel(CHANNEL) == null)
                manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                        getString(R.string.YumiUpdateChannel), NotificationManager.IMPORTANCE_LOW));
        }
    }

    private NotificationCompat.Builder notification(String text, int progress, boolean ongoing, boolean allowPause) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
        PendingIntent open = launch == null ? null : PendingIntent.getActivity(this, 0, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(getString(R.string.AppName))
                .setContentText(text)
                .setContentIntent(open)
                .setOnlyAlertOnce(true)
                .setOngoing(ongoing)
                .setProgress(100, progress, progress == 0 && ongoing && !allowPause);
        if (ongoing && allowPause) {
            builder.addAction(0, getString(R.string.YumiUpdatePauseDownload), command(PAUSE));
            builder.addAction(0, getString(R.string.YumiUpdateCancelDownload), command(CANCEL));
        } else if (!ongoing && update != null && (text.equals(getString(R.string.YumiUpdatePaused))
                || text.equals(getString(R.string.YumiUpdateFailed)))) {
            builder.addAction(0, getString(R.string.YumiUpdateResumeDownload), startIntent());
            builder.addAction(0, getString(R.string.YumiUpdateCancelDownload), command(CANCEL));
        }
        return builder;
    }

    private PendingIntent command(String action) {
        Intent intent = new Intent(this, YumiUpdateDownloadService.class).setAction(action);
        if (update != null) intent.putExtras(extras());
        return PendingIntent.getService(this, action.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
    }

    private android.os.Bundle extras() {
        android.os.Bundle bundle = new android.os.Bundle();
        bundle.putString("tag", update.tagName); bundle.putString("name", update.name);
        bundle.putString("changelog", update.changelog); bundle.putString("url", update.apkUrl);
        bundle.putLong("size", update.apkSize); bundle.putString("sha256", update.sha256);
        bundle.putString("published", update.publishedAt);
        return bundle;
    }

    private PendingIntent startIntent() {
        Intent intent = new Intent(this, YumiUpdateDownloadService.class).setAction(START);
        if (update != null) intent.putExtras(extras());
        return PendingIntent.getService(this, START.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
    }

    private void notifyState(String text, int progress, boolean ongoing, boolean allowPause) {
        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID,
                    notification(text, progress, ongoing, allowPause).build());
        } catch (SecurityException ignored) {
            // A denied notification permission must not interrupt the download itself.
        }
    }

    private void notifyPausedState() {
        YumiUpdateManager.DownloadSnapshot state = YumiUpdateManager.getDownloadSnapshot(update);
        int progress = state.total > 0 ? (int) Math.min(100, state.bytes * 100 / state.total) : 0;
        notifyState(getString(R.string.YumiUpdatePaused), progress, false, true);
    }
}
