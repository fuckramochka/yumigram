package org.telegram.messenger.yumigram.update;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.DispatchQueue2;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;

/**
 * High-performance, reliable Auto-Update Manager for Yumigram (Юмиграм).
 * Connects directly to GitHub Releases API (fuckramochka/yumigram),
 * checks for green builds / releases, downloads the optimized arm64-v8a APK,
 * and seamlessly invokes the Android Package Installer.
 */
public class YumiUpdateManager {

    private static final String TAG = "YumiUpdateManager";
    public static final String CURRENT_VERSION = "v" + BuildConfig.YUMI_VERSION;
    public static final String GITHUB_REPO = "fuckramochka/yumigram";
    public static final String GITHUB_API_URL = "https://api.github.com/repos/" + GITHUB_REPO + "/releases/latest";

    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final DispatchQueue2 downloadQueue = new DispatchQueue2("yumiUpdateDownload");
    private static final String PREFS_NAME = "yumi_update_manager";
    private static final String KEY_LAST_AUTO_CHECK = "last_auto_check";
    private static final String KEY_LAST_AUTO_CHECK_SUCCESS = "last_auto_check_success";
    private static final String KEY_LAST_NOTIFIED_TAG = "last_notified_tag";
    private static final long AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final long AUTO_RETRY_INTERVAL_MS = 15L * 60L * 1000L;
    private static final int MAX_RELEASE_RESPONSE_BYTES = 2 * 1024 * 1024;
    private static volatile boolean isDownloading = false;
    // Admission/queue-rejection ownership only, guarded by the manager lock.
    private static long downloadAttemptGeneration;
    private static volatile boolean cancelDownloadRequested = false;
    private static volatile boolean pauseDownloadRequested = false;
    private static volatile YumiDownloadEngine activeEngine;
    private static volatile String activeDownloadTag;
    private static volatile String activeDownloadDigest;
    private static volatile long activeDownloadBytes, activeDownloadTotal;
    private static volatile boolean activeDownloadPaused, activeDownloadVerifying;
    private static volatile UpdateInfo cachedUpdate = null;
    private static volatile boolean cachedHasUpdate;
    private static boolean isChecking;
    private static final ArrayList<CheckCallback> pendingCheckCallbacks = new ArrayList<>();

    public static class UpdateInfo {
        public final String tagName;
        public final String name;
        public final String changelog;
        public final String apkUrl;
        public final long apkSize;
        public final String sha256;
        public final String publishedAt;

        public UpdateInfo(String tagName, String name, String changelog, String apkUrl, long apkSize, String publishedAt, String digest) {
            this.sha256 = normalizeDigest(digest);
            this.tagName = tagName;
            this.name = name;
            this.changelog = changelog;
            this.apkUrl = apkUrl;
            this.apkSize = apkSize;
            this.publishedAt = publishedAt;
        }

        public boolean isNewerThan(String currentVersion) {
            if (TextUtils.isEmpty(tagName) || TextUtils.isEmpty(currentVersion)) {
                return false;
            }
            String cleanNew = tagName.replaceAll("[^0-9.]", "");
            String cleanCurr = currentVersion.replaceAll("[^0-9.]", "");
            String[] newParts = cleanNew.split("\\.");
            String[] currParts = cleanCurr.split("\\.");

            int max = Math.max(newParts.length, currParts.length);
            for (int i = 0; i < max; i++) {
                long n = parseVersionPart(newParts, i);
                long c = parseVersionPart(currParts, i);
                if (n > c) return true;
                if (n < c) return false;
            }
            return false;
        }

        private static long parseVersionPart(String[] parts, int index) {
            if (index >= parts.length || parts[index].isEmpty()) return 0;
            try {
                return Long.parseLong(parts[index]);
            } catch (NumberFormatException ignored) {
                return Long.MAX_VALUE;
            }
        }
    }

    private static String normalizeDigest(String digest) {
        if (digest == null) return "";
        String value = digest.trim();
        if (value.startsWith("sha256:")) value = value.substring(7);
        return value.matches("[a-fA-F0-9]{64}") ? value : "";
    }

    /** Use the release's matching checksum sidecar for older GitHub assets without API digests. */
    private static String fetchChecksum(String checksumUrl) {
        try {
            URL current = new URL(checksumUrl);
            if (!isReleaseChecksumUrl(current)) return "";
            for (int redirect = 0; redirect <= 5; redirect++) {
                HttpURLConnection connection = (HttpURLConnection) current.openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty("User-Agent", "Yumigram-Android/" + CURRENT_VERSION);
                try {
                    int code = connection.getResponseCode();
                    if (code == HttpURLConnection.HTTP_MOVED_PERM || code == HttpURLConnection.HTTP_MOVED_TEMP
                            || code == 303 || code == 307 || code == 308) {
                        String location = connection.getHeaderField("Location");
                        if (redirect == 5 || TextUtils.isEmpty(location)) return "";
                        URL next = new URL(current, location);
                        if (!isTrustedReleaseHost(next) || "github.com".equalsIgnoreCase(next.getHost())
                                && !isReleaseChecksumUrl(next)) return "";
                        current = next;
                        continue;
                    }
                    if (code != HttpURLConnection.HTTP_OK) return "";
                    try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                        byte[] buffer = new byte[256];
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            if (output.size() + count > 1024) return "";
                            output.write(buffer, 0, count);
                        }
                        String text = output.toString(StandardCharsets.UTF_8.name()).trim();
                        String token = text.split("\\s+", 2)[0];
                        return normalizeDigest(token);
                    }
                } finally {
                    connection.disconnect();
                }
            }
        } catch (Exception e) {
            FileLog.e(TAG + ": Unable to read release checksum sidecar", e);
            return "";
        }
        return "";
    }

    private static boolean isReleaseChecksumUrl(URL url) {
        return "https".equalsIgnoreCase(url.getProtocol()) && "github.com".equalsIgnoreCase(url.getHost())
                && (url.getPort() == -1 || url.getPort() == 443)
                && url.getUserInfo() == null && url.getRef() == null
                && url.getPath().matches("/" + GITHUB_REPO + "/releases/download/[^/]+/[^/]+\\.apk\\.sha256");
    }

    static boolean isReleaseApkUrl(String value) {
        if (TextUtils.isEmpty(value)) return false;
        try {
            URL url = new URL(value);
            return "https".equalsIgnoreCase(url.getProtocol()) && "github.com".equalsIgnoreCase(url.getHost())
                    && (url.getPort() == -1 || url.getPort() == 443) && url.getUserInfo() == null
                    && url.getRef() == null
                    && url.getPath().matches("/" + GITHUB_REPO + "/releases/download/[^/]+/Yumigram-arm64-v8a\\.apk");
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean isTrustedReleaseHost(URL url) {
        if (!"https".equalsIgnoreCase(url.getProtocol()) || url.getPort() != -1 && url.getPort() != 443
                || url.getUserInfo() != null || url.getRef() != null) return false;
        String host = url.getHost().toLowerCase(java.util.Locale.ROOT);
        return host.equals("github.com") || host.equals("release-assets.githubusercontent.com")
                || host.equals("objects.githubusercontent.com")
                || host.equals("github-production-release-asset-2e65be.s3.amazonaws.com");
    }

    @FunctionalInterface
    public interface CheckCallback {
        void onSuccess(UpdateInfo update, boolean hasUpdate);
        default void onError(String error) {}
    }

    public interface DownloadCallback {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
        void onSuccess(File apkFile);
        default void onError(String error) {}
        default void onCancelled() {}
        default void onPaused() {}
        default void onVerifying() {}
    }

    public static void cancelDownload() {
        if (!isDownloading) return;
        cancelDownloadRequested = true;
        pauseDownloadRequested = false;
        YumiDownloadEngine engine = activeEngine;
        if (engine != null) engine.stop();
    }

    /** Cancel a paused job too, removing only its partial files for this immutable release. */
    public static synchronized boolean cancelDownload(UpdateInfo update) {
        if (isDownloading) {
            if (!matchesActiveDownload(update)) return false;
            cancelDownload();
            return true;
        }
        if (update == null || TextUtils.isEmpty(update.tagName) || TextUtils.isEmpty(update.sha256)
                || !update.sha256.matches("[a-fA-F0-9]{64}")
                || activeDownloadTag != null && !matchesActiveDownload(update)) return false;
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return false;
        File root = new File(context.getCacheDir(), "yumi_updates");
        deleteTree(new File(root, "blocks-" + update.sha256));
        new File(root, apkFileName(update, true)).delete();
        activeDownloadTag = null;
        activeDownloadDigest = null;
        activeDownloadBytes = activeDownloadTotal = 0;
        activeDownloadPaused = activeDownloadVerifying = false;
        cancelDownloadRequested = pauseDownloadRequested = false;
        return true;
    }

    private static void deleteTree(File path) {
        File[] children = path.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        path.delete();
    }

    public static void pauseDownload() {
        if (!isDownloading || cancelDownloadRequested) return;
        pauseDownloadRequested = true;
        YumiDownloadEngine engine = activeEngine;
        if (engine != null) engine.stop();
    }

    public static synchronized boolean pauseDownload(UpdateInfo update) {
        if (!isDownloading || cancelDownloadRequested || !matchesActiveDownload(update)) return false;
        pauseDownload();
        return true;
    }

    static boolean isCancellationRequested() { return cancelDownloadRequested; }

    private static boolean matchesActiveDownload(UpdateInfo update) {
        return update != null && !TextUtils.isEmpty(update.tagName) && !TextUtils.isEmpty(update.sha256)
                && update.tagName.equals(activeDownloadTag) && update.sha256.equalsIgnoreCase(activeDownloadDigest);
    }

    public static UpdateInfo getCachedUpdate() {
        return cachedUpdate;
    }

    /** Returns true once per release tag so resuming the app cannot repeat the same bulletin. */
    public static boolean shouldNotifyUpdate(String tagName) {
        if (TextUtils.isEmpty(tagName) || ApplicationLoader.applicationContext == null) return false;
        final SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (tagName.equals(preferences.getString(KEY_LAST_NOTIFIED_TAG, null))) return false;
        preferences.edit().putString(KEY_LAST_NOTIFIED_TAG, tagName).apply();
        return true;
    }

    public static boolean isDownloading() {
        return isDownloading;
    }

    public static final class DownloadSnapshot {
        public final String tag;
        public final String sha256;
        public final long bytes, total;
        public final boolean active, paused, verifying;
        private DownloadSnapshot(String tag, String sha256, long bytes, long total, boolean active, boolean paused, boolean verifying) {
            this.tag = tag; this.sha256 = sha256; this.bytes = bytes; this.total = total;
            this.active = active; this.paused = paused; this.verifying = verifying;
        }
    }

    public static DownloadSnapshot getDownloadSnapshot() {
        return new DownloadSnapshot(activeDownloadTag, activeDownloadDigest, activeDownloadBytes, activeDownloadTotal,
                isDownloading, activeDownloadPaused, activeDownloadVerifying);
    }

    /** Restores paused progress from durable range files after the process has been recreated. */
    public static DownloadSnapshot getDownloadSnapshot(UpdateInfo update) {
        DownloadSnapshot active = getDownloadSnapshot();
        if (update == null || update.tagName == null || update.sha256 == null
                || !update.sha256.matches("[a-fA-F0-9]{64}") || update.apkSize <= 0) return active;
        if (active.active && update.tagName.equals(active.tag) && update.sha256.equalsIgnoreCase(active.sha256)) return active;
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return active;
        return readDurableDownloadSnapshot(context, update);
    }

    /** Caller validates release metadata. May touch the filesystem; use only
     * from a worker when reserving a transfer or reading page metadata. */
    private static DownloadSnapshot readDurableDownloadSnapshot(Context context, UpdateInfo update) {
        File blocks = new File(new File(context.getCacheDir(), "yumi_updates"), "blocks-" + update.sha256);
        // A server without Range support forces a restart from zero. Don't show
        // its discarded single-stream partial as resumable progress while paused.
        if (new File(blocks, "single-stream").isFile())
            return new DownloadSnapshot(update.tagName, update.sha256, 0, update.apkSize, false, true, false);
        long bytes = 0;
        File[] parts = blocks.listFiles();
        if (parts != null) {
            for (File part : parts) {
                if (!part.isFile()) continue;
                try {
                    long offset = Long.parseLong(part.getName());
                    if (offset < 0 || offset >= update.apkSize || offset % YumiDownloadEngine.BLOCK != 0) continue;
                    long maxLength = Math.min(YumiDownloadEngine.BLOCK, update.apkSize - offset);
                    bytes += Math.min(Math.max(0, part.length()), maxLength);
                } catch (NumberFormatException ignored) {}
            }
        }
        boolean paused = bytes > 0 || YumiUpdateDownloadService.hasPausedDownload(context, update);
        return new DownloadSnapshot(update.tagName, update.sha256, bytes, update.apkSize, false, paused, false);
    }

    /** Returns only the final APK path produced after digest, package and signer verification. */
    public static File getDownloadedApk(UpdateInfo update) {
        if (update == null || TextUtils.isEmpty(update.tagName) || update.apkSize <= 0 || TextUtils.isEmpty(update.sha256)
                || !update.sha256.matches("[a-fA-F0-9]{64}") || ApplicationLoader.applicationContext == null) return null;
        File file = new File(new File(ApplicationLoader.applicationContext.getCacheDir(), "yumi_updates"), apkFileName(update, false));
        return file.isFile() && file.length() == update.apkSize ? file : null;
    }

    private static String apkFileName(UpdateInfo update, boolean temporary) {
        String safeTag = update.tagName.replaceAll("[^A-Za-z0-9._-]", "_");
        if (safeTag.length() > 80) safeTag = safeTag.substring(0, 80);
        return "Yumigram-" + safeTag + "-" + update.sha256.toLowerCase(java.util.Locale.ROOT)
                + (temporary ? ".tmp.apk" : ".apk");
    }

    /**
     * Checks for the latest release on GitHub in the background.
     */
    public static void checkUpdate(boolean manual, CheckCallback callback) {
        synchronized (pendingCheckCallbacks) {
            if (!manual && ApplicationLoader.applicationContext != null) {
                final SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                final long now = System.currentTimeMillis();
                final long lastAttempt = preferences.getLong(KEY_LAST_AUTO_CHECK, 0);
                final long lastSuccess = preferences.getLong(KEY_LAST_AUTO_CHECK_SUCCESS, 0);
                if (now - lastAttempt < AUTO_RETRY_INTERVAL_MS || now - lastSuccess < AUTO_CHECK_INTERVAL_MS) {
                    if (callback != null) {
                        if (cachedUpdate != null) {
                            final UpdateInfo update = cachedUpdate;
                            final boolean hasUpdate = cachedHasUpdate;
                            mainHandler.post(() -> callback.onSuccess(update, hasUpdate));
                        } else {
                            final String message = org.telegram.messenger.yumigram.util.YumiLocale.getString(
                                    R.string.YumiUpdateCheckDeferred);
                            mainHandler.post(() -> callback.onError(message));
                        }
                    }
                    return;
                }
            }
            if (ApplicationLoader.applicationContext != null) {
                ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putLong(KEY_LAST_AUTO_CHECK, System.currentTimeMillis()).apply();
            }
            if (callback != null) pendingCheckCallbacks.add(callback);
            if (isChecking) return;
            isChecking = true;
        }
        Runnable check = () -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(GITHUB_API_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
                conn.setRequestProperty("User-Agent", "Yumigram-Android/" + CURRENT_VERSION);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(15000);

                int code = conn.getResponseCode();
                if (code != 200) {
                    finishCheck(null, false, "HTTP " + code);
                    return;
                }

                long declaredLength = conn.getContentLengthLong();
                if (declaredLength > MAX_RELEASE_RESPONSE_BYTES)
                    throw new java.io.IOException("GitHub release response is too large");
                ByteArrayOutputStream response = new ByteArrayOutputStream(
                        declaredLength > 0 ? (int) declaredLength : 8192);
                try (InputStream input = conn.getInputStream()) {
                    byte[] chunk = new byte[8192];
                    int count;
                    while ((count = input.read(chunk)) != -1) {
                        if (response.size() + count > MAX_RELEASE_RESPONSE_BYTES)
                            throw new java.io.IOException("GitHub release response is too large");
                        response.write(chunk, 0, count);
                    }
                }

                JSONObject root = new JSONObject(response.toString(StandardCharsets.UTF_8.name()));
                String tagName = root.optString("tag_name");
                String name = root.optString("name", tagName);
                String body = root.optString("body", "");
                String publishedAt = root.optString("published_at", "");

                String digest = "";
                String apkUrl = null;
                String apkAssetName = null;
                long apkSize = 0;

                JSONArray assets = root.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.getJSONObject(i);
                        String assetName = asset.optString("name");
                        if ("Yumigram-arm64-v8a.apk".equalsIgnoreCase(assetName)) {
                            final String candidateUrl = asset.optString("browser_download_url");
                            final long candidateSize = asset.optLong("size", 0);
                            digest = asset.optString("digest", "");
                            apkUrl = candidateUrl;
                            apkAssetName = assetName;
                            apkSize = candidateSize;
                        }
                    }
                }

                if (!isReleaseApkUrl(apkUrl)) {
                    finishCheck(null, false, org.telegram.messenger.yumigram.util.YumiLocale.getString(
                            R.string.YumiUpdateNoCompatibleApk));
                    return;
                }
                if (apkSize <= 0 || apkSize > 2147483648L) {
                    finishCheck(null, false, org.telegram.messenger.yumigram.util.YumiLocale.getString(
                            R.string.YumiUpdateInvalidAssetSize));
                    return;
                }

                boolean newerRelease = new UpdateInfo(tagName, name, body, apkUrl, apkSize, publishedAt, digest)
                        .isNewerThan(CURRENT_VERSION);
                if (newerRelease && normalizeDigest(digest).isEmpty() && assets != null && apkAssetName != null) {
                    String sidecarUrl = null;
                    String sidecarName = apkAssetName + ".sha256";
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.getJSONObject(i);
                        if (sidecarName.equals(asset.optString("name"))) {
                            sidecarUrl = asset.optString("browser_download_url", null);
                            break;
                        }
                    }
                    if (sidecarUrl != null) digest = fetchChecksum(sidecarUrl);
                }

                UpdateInfo info = new UpdateInfo(tagName, name, body, apkUrl, apkSize, publishedAt, digest);
                boolean hasUpdate = info.isNewerThan(CURRENT_VERSION);
                if (hasUpdate && TextUtils.isEmpty(info.sha256)) {
                    finishCheck(null, false, org.telegram.messenger.yumigram.util.YumiLocale.getString(
                            R.string.YumiUpdateCheckFailed));
                    return;
                }
                cachedUpdate = info;
                cachedHasUpdate = hasUpdate;
                finishCheck(info, hasUpdate, null);

            } catch (Exception e) {
                FileLog.e(TAG, e);
                finishCheck(null, false, org.telegram.messenger.yumigram.util.YumiLocale.getString(
                        R.string.YumiUpdateCheckFailed));
            } finally {
                if (conn != null) conn.disconnect();
            }
        };
        // A rejected queue admission must release the shared check reservation
        // and notify every joined caller instead of leaving them checking forever.
        boolean posted;
        try {
            posted = Utilities.globalQueue.postRunnable(check);
        } catch (RuntimeException error) {
            FileLog.e(TAG, error);
            posted = false;
        }
        if (!posted) {
            finishCheck(null, false, org.telegram.messenger.yumigram.util.YumiLocale.getString(
                    R.string.YumiUpdateCheckFailed));
        }
    }

    private static void finishCheck(UpdateInfo update, boolean hasUpdate, String error) {
        if (error != null) org.telegram.messenger.yumigram.YumiDiagnostics.record(
                org.telegram.messenger.yumigram.YumiDiagnostics.Event.CHECK_FAILED);
        final ArrayList<CheckCallback> callbacks;
        synchronized (pendingCheckCallbacks) {
            isChecking = false;
            callbacks = new ArrayList<>(pendingCheckCallbacks);
            pendingCheckCallbacks.clear();
        }
        if (error == null && update != null && ApplicationLoader.applicationContext != null) {
            ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putLong(KEY_LAST_AUTO_CHECK_SUCCESS, System.currentTimeMillis()).apply();
        }
        mainHandler.post(() -> {
            for (CheckCallback callback : callbacks) {
                try {
                    if (error == null && update != null) callback.onSuccess(update, hasUpdate);
                    else callback.onError(error == null ? org.telegram.messenger.yumigram.util.YumiLocale.getString(
                            R.string.YumiUpdateCheckFailed) : error);
                } catch (RuntimeException callbackError) {
                    // One caller (for example, a retired screen) must not swallow
                    // the real result for the other callers of a shared request.
                    FileLog.e(TAG, callbackError);
                }
            }
        });
    }

    /**
     * Downloads the APK file to cache and notifies progress.
     */
    public static synchronized void downloadApk(UpdateInfo update, DownloadCallback callback) {
        if (update == null || TextUtils.isEmpty(update.tagName) || !isReleaseApkUrl(update.apkUrl)
                || update.apkSize <= 0 || update.apkSize > 2147483648L
                || TextUtils.isEmpty(update.sha256) || !update.sha256.matches("[a-fA-F0-9]{64}")) {
            if (callback != null) {
                String message = org.telegram.messenger.yumigram.util.YumiLocale.getString(R.string.YumiUpdateInvalidMetadata);
                mainHandler.post(() -> callback.onError(message));
            }
            return;
        }
        if (isDownloading) {
            if (callback != null) {
                String message = org.telegram.messenger.yumigram.util.YumiLocale.getString(
                        R.string.YumiUpdateDownloadBusy);
                mainHandler.post(() -> callback.onError(message));
            }
            return;
        }
        final Context downloadContext = ApplicationLoader.applicationContext;
        if (downloadContext == null) {
            if (callback != null) {
                String message = org.telegram.messenger.yumigram.util.YumiLocale.getString(
                        R.string.YumiUpdateUnavailable);
                mainHandler.post(() -> callback.onError(message));
            }
            return;
        }
        // Reserve the slot immediately, with memory-only state. The range
        // directory may contain hundreds of files; never scan it on the
        // service/main thread while holding this monitor.
        final DownloadSnapshot previousState = getDownloadSnapshot();
        final boolean previousCancel = cancelDownloadRequested, previousPause = pauseDownloadRequested;
        final long attempt = ++downloadAttemptGeneration;
        activeDownloadTag = update.tagName;
        activeDownloadDigest = update.sha256;
        activeDownloadBytes = 0;
        activeDownloadTotal = update.apkSize;
        activeDownloadPaused = false;
        activeDownloadVerifying = false;
        cancelDownloadRequested = false;
        pauseDownloadRequested = false;
        isDownloading = true;

        boolean posted = downloadQueue.postRunnable(() -> {
            File updatesDir = new File(ApplicationLoader.applicationContext.getCacheDir(), "yumi_updates");
            File destination = new File(updatesDir, apkFileName(update, false));
            File tempFile = new File(updatesDir, apkFileName(update, true));
            YumiDownloadEngine engine = new YumiDownloadEngine(
                    new File(updatesDir, "blocks-" + (update.sha256.matches("[a-fA-F0-9]{64}") ? update.sha256 : "invalid")),
                    new ApkTransport(update.apkUrl), update.apkSize, update.sha256,
                    new YumiDownloadEngine.Listener() {
                @Override public void progress(long done, long size) {
                    long total = Math.max(0, size);
                    long downloaded = Math.max(0, Math.min(done, total));
                    activeDownloadBytes = downloaded;
                    activeDownloadTotal = total;
                    if (callback != null) mainHandler.post(() -> callback.onProgress(
                            total == 0 ? 0 : (int)(downloaded * 100 / total), downloaded, total));
                }

                @Override public void rangeFallback() {
                    org.telegram.messenger.yumigram.YumiDiagnostics.record(
                            org.telegram.messenger.yumigram.YumiDiagnostics.Event.DOWNLOAD_RANGE_FALLBACK);
                }
            });
            activeEngine = engine;
            try {
                // Deliberately bypass the active in-memory snapshot: resume
                // classification comes from the durable range files. The
                // engine alone publishes actual downloaded/verified bytes.
                recordDurableDownloadAttempt(downloadContext, update);
                // A process may have died while assembling the verified range
                // blocks into the temporary APK. It is never a resume source;
                // the durable range files remain untouched and will be used
                // to assemble a fresh temporary file below.
                if (tempFile.exists() && !tempFile.delete()) {
                    throw new java.io.IOException(ApplicationLoader.applicationContext
                            .getString(R.string.YumiUpdateCannotStore));
                }
                if (cancelDownloadRequested || pauseDownloadRequested) engine.stop();
                engine.download(tempFile, () -> {
                    activeDownloadVerifying = true;
                    if (callback != null) mainHandler.post(callback::onVerifying);
                });
                final String packageName = ApplicationLoader.getApplicationId();
                final PackageManager packageManager = ApplicationLoader.applicationContext.getPackageManager();
                final int signingFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                        ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
                final PackageInfo downloadedPackage = packageManager
                        .getPackageArchiveInfo(tempFile.getAbsolutePath(), signingFlags);
                if (downloadedPackage == null || downloadedPackage.applicationInfo == null
                        || !packageName.equals(downloadedPackage.packageName)) {
                    throw new Exception(ApplicationLoader.applicationContext.getString(R.string.YumiUpdateNotYumigramPackage));
                }
                if (downloadedPackage.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT) {
                    throw new Exception(ApplicationLoader.applicationContext.getString(R.string.YumiUpdateIncompatible));
                }
                final PackageInfo installedPackage = packageManager.getPackageInfo(packageName, signingFlags);
                if (!hasMatchingSigner(installedPackage, downloadedPackage)) {
                    throw new Exception(ApplicationLoader.applicationContext.getString(R.string.YumiUpdateSignerMismatch));
                }
                if (!isNewerPackageVersion(downloadedPackage, installedPackage)) {
                    throw new Exception(ApplicationLoader.applicationContext.getString(R.string.YumiUpdateNotNewer));
                }

                if (cancelDownloadRequested || pauseDownloadRequested) throw new java.io.InterruptedIOException();
                if (!tempFile.renameTo(destination))
                    throw new java.io.IOException(ApplicationLoader.applicationContext.getString(R.string.YumiUpdateCannotStore));
                if (cancelDownloadRequested) {
                    destination.delete();
                    throw new java.io.InterruptedIOException("APK installation was cancelled");
                }
                org.telegram.messenger.yumigram.YumiDiagnostics.record(org.telegram.messenger.yumigram.YumiDiagnostics.Event.APK_VERIFIED);
                activeDownloadBytes = update.apkSize;
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess(destination);
                });
            } catch (Exception e) {
                final boolean cancelled = cancelDownloadRequested;
                final boolean paused = !cancelled && pauseDownloadRequested;
                activeDownloadPaused = paused;
                activeDownloadVerifying = false;
                if (cancelled) engine.discard();
                else org.telegram.messenger.yumigram.YumiDiagnostics.record(paused
                        ? org.telegram.messenger.yumigram.YumiDiagnostics.Event.DOWNLOAD_PAUSED
                        : org.telegram.messenger.yumigram.YumiDiagnostics.Event.DOWNLOAD_FAILED);
                if (cancelled || !paused) {
                    activeDownloadTag = null;
                    activeDownloadDigest = null;
                    activeDownloadBytes = activeDownloadTotal = 0;
                }
                tempFile.delete();
                if (!cancelled && !paused) FileLog.e(TAG, e);
                mainHandler.post(() -> {
                    if (callback == null) return;
                    if (paused) callback.onPaused();
                    else if (cancelled) callback.onCancelled();
                    else {
                        String message = e.getLocalizedMessage();
                        if (TextUtils.isEmpty(message)) {
                            message = org.telegram.messenger.yumigram.util.YumiLocale.getString(R.string.YumiUpdateFailed);
                        }
                        callback.onError(message);
                    }
                });
            } finally {
                activeEngine = null;
                isDownloading = false;
                activeDownloadVerifying = false;
            }
        });
        if (!posted) rollbackRejectedDownload(attempt, update, previousState, previousCancel, previousPause, callback);
    }

    private static void recordDurableDownloadAttempt(Context context, UpdateInfo update) {
        try {
            DownloadSnapshot previousDownload = readDurableDownloadSnapshot(context, update);
            org.telegram.messenger.yumigram.YumiDiagnostics.record(previousDownload.bytes > 0
                    ? org.telegram.messenger.yumigram.YumiDiagnostics.Event.DOWNLOAD_RESUME_ATTEMPTED
                    : org.telegram.messenger.yumigram.YumiDiagnostics.Event.DOWNLOAD_STARTED);
        } catch (RuntimeException ignored) {
            // A failed diagnostic scan is not a transfer failure and must
            // not fabricate a resume classification. The engine still owns
            // the actual storage checks and error/cancellation paths.
        }
    }

    private static synchronized void rollbackRejectedDownload(long attempt, UpdateInfo update,
            DownloadSnapshot previousState, boolean previousCancel, boolean previousPause, DownloadCallback callback) {
        if (attempt != downloadAttemptGeneration || !isDownloading || !matchesActiveDownload(update)) return;
        // Handler rejected the work: no worker will retire this reservation.
        // Restore the exact pre-admission memory state, never clear a newer job.
        activeDownloadTag = previousState.tag;
        activeDownloadDigest = previousState.sha256;
        activeDownloadBytes = previousState.bytes;
        activeDownloadTotal = previousState.total;
        activeDownloadPaused = previousState.paused;
        activeDownloadVerifying = previousState.verifying;
        cancelDownloadRequested = previousCancel;
        pauseDownloadRequested = previousPause;
        isDownloading = previousState.active;
        if (callback != null) {
            String message = org.telegram.messenger.yumigram.util.YumiLocale.getString(R.string.YumiUpdateUnavailable);
            mainHandler.post(() -> callback.onError(message));
        }
    }

    public static boolean hasMatchingSigner(PackageInfo installedPackage, PackageInfo downloadedPackage) {
        Signature[] installedSignatures;
        Signature[] downloadedSignatures;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (installedPackage.signingInfo == null || downloadedPackage.signingInfo == null) return false;
            installedSignatures = installedPackage.signingInfo.getApkContentsSigners();
            downloadedSignatures = downloadedPackage.signingInfo.getApkContentsSigners();
        } else {
            installedSignatures = installedPackage.signatures;
            downloadedSignatures = downloadedPackage.signatures;
        }
        if (installedSignatures == null || downloadedSignatures == null) return false;
        if (installedSignatures.length == 0 || installedSignatures.length != downloadedSignatures.length) return false;
        return new java.util.HashSet<>(java.util.Arrays.asList(installedSignatures))
                .equals(new java.util.HashSet<>(java.util.Arrays.asList(downloadedSignatures)));
    }

    private static long packageVersionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? info.getLongVersionCode() : info.versionCode;
    }

    private static boolean isNewerPackageVersion(PackageInfo downloaded, PackageInfo installed) {
        return downloaded != null && installed != null
                && YumiUpdateApkChecks.permitsVersion(packageVersionCode(downloaded), packageVersionCode(installed), false);
    }

    /** These are Android handoff outcomes, never a claim that installation completed. */
    public enum InstallResult {
        INSTALLER_OPENED, PERMISSION_SETTINGS_OPENED,
        APK_INVALID, APK_CHANGED, VERSION_NOT_ALLOWED, NOT_AVAILABLE
    }

    /** The release channel keeps its strictly newer version requirement. */
    public static void installApk(Activity activity, File apkFile) {
        launchInstaller(activity, apkFile, false, () -> true);
    }

    static InstallResult installVerifiedActionsApk(Activity activity, YumiDevUpdateManager.VerifiedArtifact artifact,
                                                   BooleanSupplier stillCurrent) {
        if (artifact == null || !artifact.isAvailable()) return InstallResult.APK_CHANGED;
        return launchInstaller(activity, artifact.apkFile(), true, stillCurrent);
    }

    /** Only a digest-checked, same-signer local patch can use the equal-version handoff. */
    static InstallResult installVerifiedLocalPatch(Activity activity, YumiPatchImporter.Ready patch,
                                                   BooleanSupplier stillCurrent) {
        if (activity == null || patch == null || !patch.stillCurrent(activity)) return InstallResult.APK_CHANGED;
        return launchInstaller(activity, patch.apk, true, () -> stillCurrent.getAsBoolean() && patch.stillCurrent(activity));
    }

    private static boolean canHandoff(Activity activity, boolean verifiedActions, BooleanSupplier stillCurrent) {
        return activity != null && (!verifiedActions || (!activity.isFinishing() && !activity.isDestroyed()
                && stillCurrent.getAsBoolean()));
    }

    private static InstallResult launchInstaller(Activity activity, File apkFile, boolean verifiedActions,
                                                 BooleanSupplier stillCurrent) {
        if (apkFile == null) return InstallResult.APK_CHANGED;
        try {
            if (!apkFile.exists()) return InstallResult.APK_CHANGED;
            if (!canHandoff(activity, verifiedActions, stillCurrent)) return InstallResult.NOT_AVAILABLE;
            String packageName = ApplicationLoader.getApplicationId();
            PackageManager packageManager = activity.getPackageManager();
            int signingFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo downloadedPackage = packageManager.getPackageArchiveInfo(apkFile.getAbsolutePath(), signingFlags);
            PackageInfo installedPackage = packageManager.getPackageInfo(packageName, signingFlags);
            if (downloadedPackage == null || downloadedPackage.applicationInfo == null || installedPackage == null
                    || !packageName.equals(downloadedPackage.packageName)
                    || downloadedPackage.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT
                    || !hasMatchingSigner(installedPackage, downloadedPackage)) {
                return rejectedApk(verifiedActions, InstallResult.APK_INVALID);
            }
            // Separate CI commits can share versionCode. Only an already verified Actions
            // artifact may match it; no source can install a lower version.
            if (!YumiUpdateApkChecks.permitsVersion(
                    packageVersionCode(downloadedPackage), packageVersionCode(installedPackage), verifiedActions)) {
                return rejectedApk(verifiedActions, InstallResult.VERSION_NOT_ALLOWED);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
                Intent permissionIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + packageName));
                permissionIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (!canHandoff(activity, verifiedActions, stillCurrent)) return InstallResult.NOT_AVAILABLE;
                activity.startActivity(permissionIntent);
                return InstallResult.PERMISSION_SETTINGS_OPENED;
            }

            Uri contentUri = FileProvider.getUriForFile(activity, packageName + ".provider", apkFile);
            Intent installIntent = new Intent(Intent.ACTION_VIEW);
            installIntent.setDataAndType(contentUri, "application/vnd.android.package-archive");
            installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (!canHandoff(activity, verifiedActions, stillCurrent)) return InstallResult.NOT_AVAILABLE;
            activity.startActivity(installIntent);
            return InstallResult.INSTALLER_OPENED;
        } catch (Exception e) {
            if (verifiedActions) FileLog.e(TAG + ": Android installer handoff failed");
            else FileLog.e(TAG, e);
            return InstallResult.NOT_AVAILABLE;
        }
    }

    private static InstallResult rejectedApk(boolean verifiedActions, InstallResult result) {
        if (!verifiedActions) FileLog.e(TAG, new java.io.IOException("APK validation failed before installation"));
        return result;
    }
}
