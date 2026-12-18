package org.telegram.messenger.yumigram.update;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.TextUtils;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Developer update channel: installs an APK from the latest successful GitHub Actions
 * run using a personal access token, without publishing a release.
 */
public class YumiDevUpdateManager {

    private static final String TAG = "YumiDevUpdate";
    private static final String REPO = "fuckramochka/yumigram";
    private static final String API = "https://api.github.com/repos/" + REPO;
    private static final String PREFS = "yumi_dev_updates";
    private static final String KEY_TOKEN = "github_token";
    private static final String KEY_TOKEN_ENCRYPTED = "github_token_encrypted";
    private static final String TOKEN_KEY_ALIAS = "yumigram_github_token_v1";
    private static final int MAX_TOKEN_LENGTH = 512;
    private static final int MAX_API_RESPONSE_BYTES = 4 * 1024 * 1024;
    private static final long MAX_EXPANDED_ARTIFACT_BYTES = 1024L * 1024L * 1024L + 1024L * 1024L;
    private static final int MAX_ARTIFACT_ENTRIES = 256;

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String getToken() {
        SharedPreferences preferences = prefs();
        String encrypted = preferences.getString(KEY_TOKEN_ENCRYPTED, "");
        if (!TextUtils.isEmpty(encrypted)) {
            try {
                String token = decryptToken(encrypted);
                return isValidToken(token) ? token : "";
            } catch (Exception e) {
                FileLog.e(TAG, e);
                return "";
            }
        }
        String legacyToken = preferences.getString(KEY_TOKEN, "");
        if (TextUtils.isEmpty(legacyToken)) return "";
        if (!setToken(legacyToken)) return "";
        String migratedToken = preferences.getString(KEY_TOKEN_ENCRYPTED, "");
        if (TextUtils.isEmpty(migratedToken)) return "";
        try {
            String token = decryptToken(migratedToken);
            return isValidToken(token) ? token : "";
        } catch (Exception e) {
            FileLog.e(TAG, e);
            return "";
        }
    }

    public static boolean setToken(String token) {
        String cleanToken = token == null ? "" : token.trim();
        if (!cleanToken.isEmpty() && !isValidToken(cleanToken)) return false;
        SharedPreferences.Editor editor = prefs().edit().remove(KEY_TOKEN);
        if (cleanToken.isEmpty()) {
            editor.remove(KEY_TOKEN_ENCRYPTED).apply();
            return true;
        }
        try {
            editor.putString(KEY_TOKEN_ENCRYPTED, encryptToken(cleanToken)).apply();
            return true;
        } catch (Exception e) {
            FileLog.e(TAG, e);
            // Keep the last working credential if Android Keystore is temporarily unavailable.
            return false;
        }
    }

    private static boolean isValidToken(String token) {
        return token != null && token.length() <= MAX_TOKEN_LENGTH
                && token.matches("[\\x21-\\x7E]{1," + MAX_TOKEN_LENGTH + "}");
    }

    private static SecretKey tokenKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(TOKEN_KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(TOKEN_KEY_ALIAS, null);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(TOKEN_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private static String encryptToken(String token) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, tokenKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        byte[] packed = new byte[1 + iv.length + encrypted.length];
        packed[0] = (byte) iv.length;
        System.arraycopy(iv, 0, packed, 1, iv.length);
        System.arraycopy(encrypted, 0, packed, 1 + iv.length, encrypted.length);
        return Base64.encodeToString(packed, Base64.NO_WRAP);
    }

    private static String decryptToken(String encoded) throws Exception {
        byte[] packed = Base64.decode(encoded, Base64.NO_WRAP);
        int ivLength = packed.length > 0 ? packed[0] & 0xff : 0;
        if (ivLength == 0 || packed.length <= 1 + ivLength) throw new IllegalArgumentException("Invalid encrypted token");
        byte[] iv = new byte[ivLength];
        byte[] encrypted = new byte[packed.length - 1 - ivLength];
        System.arraycopy(packed, 1, iv, 0, ivLength);
        System.arraycopy(packed, 1 + ivLength, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, tokenKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    public static class RunInfo {
        public final String id;
        public final String sha;
        public final String createdAt, branch, url;
        public final long size;

        public RunInfo(String id, String sha, String createdAt, String branch, String url, long size) {
            this.branch = branch;
            this.url = url;
            this.size = size;
            this.id = id;
            this.sha = sha;
            this.createdAt = createdAt;
        }
    }

    public interface RunCallback {
        void onSuccess(RunInfo run);
        void onError(String error);
    }

    /** Only the completed, signature-checked Actions download can create this capability. */
    public static final class VerifiedArtifact {
        private final File apk;
        private final long size;
        private final long lastModified;
        private final String digest;

        private VerifiedArtifact(File apk, long size, String digest) {
            this.apk = apk;
            this.size = size;
            this.lastModified = apk.lastModified();
            this.digest = digest;
        }

        public boolean isAvailable() {
            try {
                return apk.isFile() && apk.length() == size && apk.lastModified() == lastModified;
            } catch (SecurityException ignored) {
                return false;
            }
        }

        File apkFile() {
            return apk;
        }
    }

    public interface DownloadCallback {
        void onProgress(int percent, long downloaded, long total);
        void onSuccess(VerifiedArtifact apk);
        void onError(String error);
    }

    public interface InstallCallback {
        void onResult(YumiUpdateManager.InstallResult result);
    }

    private static String readAll(HttpURLConnection conn) throws Exception {
        long declaredLength = conn.getContentLengthLong();
        if (declaredLength > MAX_API_RESPONSE_BYTES) {
            throw new java.io.IOException("GitHub API response is too large");
        }
        try (InputStream input = conn.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > MAX_API_RESPONSE_BYTES) {
                    throw new java.io.IOException("GitHub API response is too large");
                }
                output.write(buffer, 0, count);
            }
            return output.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static HttpURLConnection open(URL url, String token) throws Exception {
        if (!"https".equalsIgnoreCase(url.getProtocol())) throw new java.io.IOException("HTTPS required");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        if (!TextUtils.isEmpty(token) && "api.github.com".equalsIgnoreCase(url.getHost())
                && (url.getPort() == -1 || url.getPort() == 443)) {
            conn.setRequestProperty("Authorization", "Bearer " + token);
        }
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "Yumigram-Dev-Updates");
        return conn;
    }

    private static HttpURLConnection follow(HttpURLConnection conn, String token, int maxRedirects) throws Exception {
        for (int i = 0; i < maxRedirects; i++) {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_MOVED_PERM && code != HttpURLConnection.HTTP_MOVED_TEMP &&
                    code != 307 && code != 308 && code != 303) {
                return conn;
            }
            String location = conn.getHeaderField("Location");
            conn.disconnect();
            if (TextUtils.isEmpty(location)) {
                throw new Exception("Redirect without destination");
            }
            conn = open(new URL(location), token);
        }
        return conn;
    }

    /** Remote error messages can contain a signed artifact URL or credential query values. */
    private static String safeError(Exception error, String token) {
        String message = error.getMessage();
        if (TextUtils.isEmpty(message)) return error.getClass().getSimpleName();
        if (!TextUtils.isEmpty(token) && token.length() >= 8) message = message.replace(token, "<redacted>");
        return message
                .replaceAll("(?i)https?://[^\\s\\\"'<>]+", "<url>")
                .replaceAll("(?i)(bearer\\s+)[A-Za-z0-9._~-]+", "$1<redacted>")
                .replaceAll("(?i)(gh[pousr]_[A-Za-z0-9_]{12,}|github_pat_[A-Za-z0-9_]{12,})", "<redacted>")
                .replaceAll("(?i)([?&](?:token|access_token|authorization|x-amz-signature|x-amz-credential)=)[^&\\s]+", "$1<redacted>");
    }

    private static final org.telegram.messenger.DispatchQueue2 queue =
            new org.telegram.messenger.DispatchQueue2("yumiActions");

    public static void latestSuccessfulRun(RunCallback callback) {
        queue.postRunnable(() -> {
            HttpURLConnection conn = null;
            String token = "";
            try {
                token = getToken();
                if (TextUtils.isEmpty(token)) {
                    throw new Exception("GitHub token is not set");
                }
                RunInfo found = null;
                boolean sawRuns = false;
                for (int page = 1; page <= 5 && found == null; page++) {
                    conn = follow(open(new URL(API + "/actions/workflows/build.yml/runs?status=completed&per_page=20&page=" + page), token), token, 3);
                    if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                        throw new Exception("GitHub API error: " + conn.getResponseCode());
                    }
                    JSONArray runs = new JSONObject(readAll(conn)).optJSONArray("workflow_runs");
                    conn.disconnect();
                    conn = null;
                    if (runs == null || runs.length() == 0) break;
                    sawRuns = true;
                    for (int i = 0; i < runs.length() && found == null; i++) {
                        JSONObject run = runs.getJSONObject(i);
                        if (!"completed".equals(run.optString("status")) || !"success".equals(run.optString("conclusion"))) continue;
                        String id = run.getString("id");
                        conn = follow(open(new URL(API + "/actions/runs/" + id + "/artifacts"), token), token, 3);
                        if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                            throw new Exception("GitHub artifact API error: " + conn.getResponseCode());
                        }
                        JSONArray artifacts = new JSONObject(readAll(conn)).getJSONArray("artifacts");
                        conn.disconnect();
                        conn = null;
                        for (int index = 0; index < artifacts.length(); index++) {
                            JSONObject item = artifacts.getJSONObject(index);
                            if (item.optBoolean("expired") || !"Yumigram-arm64-v8a".equals(item.optString("name"))
                                    || item.optLong("size_in_bytes") <= 0) continue;
                            found = new RunInfo(id, run.getString("head_sha"), run.getString("created_at"),
                                    run.getString("head_branch"), item.getString("archive_download_url"), item.getLong("size_in_bytes"));
                            break;
                        }
                    }
                }
                if (!sawRuns) throw new Exception(LocaleController.getString(org.telegram.messenger.R.string.YumiActionsNoBuilds));
                if (found == null) {
                    throw new Exception(LocaleController.getString(org.telegram.messenger.R.string.YumiActionsNoBuilds));
                }
                final RunInfo result = found;
                AndroidUtilities.runOnUIThread(() -> callback.onSuccess(result));
            } catch (Exception e) {
                final String error = safeError(e, token);
                // Do not attach the raw exception: its message may contain a
                // signed Actions artifact URL and query credentials.
                FileLog.e(TAG + ": " + error);
                AndroidUtilities.runOnUIThread(() -> callback.onError(error));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static void installLatestRun(RunInfo run, DownloadCallback callback) {
        queue.postRunnable(() -> {
            HttpURLConnection conn = null;
            File zipFile = null;
            File apkFile = null;
            String token = "";
            try {
                if (run == null || run.size <= 0 || run.size > 1024L * 1024L * 1024L
                        || run.id == null || !run.id.matches("[0-9]{1,20}")
                        || run.sha == null || !run.sha.matches("[a-fA-F0-9]{40,64}")) {
                    throw new Exception("Invalid developer artifact metadata");
                }
                token = getToken();
                String downloadUrl = run.url;
                URL artifactUrl = new URL(downloadUrl);
                if (!"https".equalsIgnoreCase(artifactUrl.getProtocol())
                        || !"api.github.com".equalsIgnoreCase(artifactUrl.getHost())
                        || artifactUrl.getPort() != -1 && artifactUrl.getPort() != 443
                        || !artifactUrl.getPath().matches("/repos/fuckramochka/yumigram/actions/artifacts/[0-9]+/zip")) {
                    throw new Exception("Invalid Actions artifact URL");
                }
                File dir = new File(ApplicationLoader.applicationContext.getCacheDir(), "yumi_dev_updates");
                if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory()) {
                    throw new Exception("Could not create dev update cache directory");
                }
                zipFile = new File(dir, "artifact-" + run.id + ".zip");
                clearStaleArtifactWork(dir, zipFile);
                apkFile = File.createTempFile("artifact-stage-", ".apk", dir);

                conn = open(new URL(downloadUrl), token);
                conn = follow(conn, token, 5);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new Exception("Artifact download failed: " + conn.getResponseCode());
                }
                long contentLength = conn.getContentLengthLong();
                if (contentLength > 0 && contentLength != run.size) throw new Exception("Unexpected Actions artifact size");
                long total = run.size;
                long downloaded = 0;
                byte[] buffer = new byte[65536];
                int lastPercent = -1;
                long lastProgressCallbackNanos = 0;
                try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(zipFile)) {
                    int bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        if (downloaded + bytesRead > run.size) throw new Exception("Actions artifact exceeds its declared size");
                        out.write(buffer, 0, bytesRead);
                        downloaded += bytesRead;
                        final int percent = (int) ((downloaded * 100) / total);
                        long now = System.nanoTime();
                        if (callback != null && (percent != lastPercent
                                || lastProgressCallbackNanos == 0 || now - lastProgressCallbackNanos >= 500_000_000L)) {
                            lastPercent = percent;
                            lastProgressCallbackNanos = now;
                            final long d = downloaded;
                            final long t = total;
                            AndroidUtilities.runOnUIThread(() -> callback.onProgress(percent, d, t));
                        }
                    }
                    out.getFD().sync();
                }
                if (downloaded != run.size) throw new Exception("Incomplete Actions artifact");
                conn.disconnect();
                conn = null;

                boolean foundApk = false;
                long extractedBytes = 0;
                long expandedBytes = 0;
                String apkEntryName = null;
                Map<String, String> checksums = new HashMap<>();
                try (ZipInputStream zis = new ZipInputStream(new java.io.FileInputStream(zipFile))) {
                    ZipEntry entry;
                    byte[] extractBuffer = new byte[65536];
                    int entryCount = 0;
                    while ((entry = zis.getNextEntry()) != null) {
                        if (++entryCount > MAX_ARTIFACT_ENTRIES)
                            throw new Exception("Actions artifact has too many entries");
                        if (entry.isDirectory()) continue;
                        String entryName = entry.getName();
                        String lowerName = entryName.toLowerCase(java.util.Locale.ROOT);
                        boolean targetApk = lowerName.equals("yumigram-arm64-v8a.apk")
                                || lowerName.endsWith("/yumigram-arm64-v8a.apk");
                        if (entry.getSize() > MAX_EXPANDED_ARTIFACT_BYTES)
                            throw new Exception("Actions artifact entry is too large");
                        if (lowerName.endsWith(".apk.sha256")) {
                            ChecksumFile checksum = readChecksum(zis);
                            expandedBytes += checksum.bytes;
                            if (expandedBytes > MAX_EXPANDED_ARTIFACT_BYTES)
                                throw new Exception("Actions artifact expands beyond the size limit");
                            if (checksum.digest != null)
                                checksums.put(entryName.substring(0, entryName.length() - 7), checksum.digest);
                        } else if (targetApk) {
                            if (foundApk) throw new Exception("Actions artifact contains multiple Yumigram APKs");
                            if (entry.getSize() > 1024L * 1024L * 1024L) throw new Exception("APK inside artifact is too large");
                            try (FileOutputStream out = new FileOutputStream(apkFile)) {
                                int bytesRead;
                                while ((bytesRead = zis.read(extractBuffer)) != -1) {
                                    extractedBytes += bytesRead;
                                    expandedBytes += bytesRead;
                                    if (extractedBytes > 1024L * 1024L * 1024L
                                            || expandedBytes > MAX_EXPANDED_ARTIFACT_BYTES)
                                        throw new Exception("Actions artifact expands beyond the size limit");
                                    out.write(extractBuffer, 0, bytesRead);
                                }
                                out.getFD().sync();
                            }
                            foundApk = true;
                            apkEntryName = entryName;
                        } else {
                            long skipped = drainEntry(zis, extractBuffer,
                                    MAX_EXPANDED_ARTIFACT_BYTES - expandedBytes);
                            expandedBytes += skipped;
                        }
                    }
                }
                zipFile.delete();
                if (!foundApk) {
                    throw new Exception("No APK inside the Actions artifact");
                }
                String expectedDigest = checksums.get(apkEntryName);
                if (!YumiUpdateApkChecks.matchesSha256(apkFile, extractedBytes, expectedDigest)) {
                    throw new Exception("Developer APK SHA-256 verification failed");
                }

                PackageManager packageManager = ApplicationLoader.applicationContext.getPackageManager();
                int signingFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                        ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
                PackageInfo info = packageManager.getPackageArchiveInfo(apkFile.getAbsolutePath(), signingFlags);
                if (info == null || info.applicationInfo == null
                        || !ApplicationLoader.getApplicationId().equals(info.packageName)) {
                    throw new Exception("Downloaded APK is not a Yumigram package");
                }
                if (info.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT) {
                    throw new Exception(ApplicationLoader.applicationContext.getString(R.string.YumiUpdateIncompatible));
                }
                PackageInfo installedInfo = packageManager.getPackageInfo(ApplicationLoader.getApplicationId(), signingFlags);
                if (!YumiUpdateManager.hasMatchingSigner(installedInfo, info)) {
                    throw new Exception("Downloaded APK signer does not match the installed app");
                }
                if (!YumiUpdateApkChecks.permitsVersion(packageVersionCode(info), packageVersionCode(installedInfo), true)) {
                    throw new Exception("Developer APK would downgrade the installed version");
                }

                File published = YumiUpdateApkChecks.publishActionsApk(
                        apkFile, dir, run.sha, expectedDigest, extractedBytes);
                apkFile = null;
                final VerifiedArtifact result = new VerifiedArtifact(published, extractedBytes, expectedDigest);
                if (callback != null) AndroidUtilities.runOnUIThread(() -> callback.onSuccess(result));
            } catch (Exception e) {
                if (zipFile != null) zipFile.delete();
                if (apkFile != null) apkFile.delete();
                final String error = safeError(e, token);
                // Keep signed redirect URLs out of logs as well as the UI.
                FileLog.e(TAG + ": " + error);
                if (callback != null) AndroidUtilities.runOnUIThread(() -> callback.onError(error));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    /**
     * Recheck even on retry. The launch guard is queried on the main thread
     * immediately before dispatch; returning from Settings never installs by itself.
     */
    public static void install(Activity activity, VerifiedArtifact artifact,
                               BooleanSupplier stillCurrent, InstallCallback callback) {
        if (stillCurrent == null || callback == null) return;
        WeakReference<Activity> owner = new WeakReference<>(activity);
        queue.postRunnable(() -> {
            boolean matches = false;
            try {
                matches = artifact != null && artifact.isAvailable() && YumiUpdateApkChecks.matchesSha256(
                        artifact.apk, artifact.size, artifact.digest) && artifact.isAvailable();
            } catch (java.io.IOException | SecurityException ignored) {
                // Don't surface file/HTTP details; the screen offers a fresh download.
            }
            final boolean verified = matches;
            AndroidUtilities.runOnUIThread(() -> {
                if (!stillCurrent.getAsBoolean()) return;
                if (!verified) {
                    callback.onResult(YumiUpdateManager.InstallResult.APK_CHANGED);
                    return;
                }
                callback.onResult(YumiUpdateManager.installVerifiedActionsApk(
                        owner.get(), artifact, stillCurrent));
            });
        });
    }

    private static long packageVersionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? info.getLongVersionCode() : info.versionCode;
    }

    /** Remove abandoned work files from this private queue, not published APKs. */
    private static void clearStaleArtifactWork(File directory, File currentArchive) {
        File[] work = directory.listFiles((parent, name) ->
                (name.startsWith("artifact-") && name.endsWith(".zip"))
                        || (name.startsWith("artifact-stage-") && name.endsWith(".apk")));
        if (work == null) return;
        for (File file : work) {
            if (!file.equals(currentArchive) && file.isFile()) file.delete();
        }
    }

    private static final class ChecksumFile {
        final String digest;
        final int bytes;
        ChecksumFile(String digest, int bytes) { this.digest = digest; this.bytes = bytes; }
    }

    private static ChecksumFile readChecksum(ZipInputStream input) throws Exception {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[128];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (data.size() + count > 512) throw new Exception("Actions checksum file is too large");
            data.write(buffer, 0, count);
        }
        String line = new String(data.toByteArray(), StandardCharsets.US_ASCII).trim();
        Matcher matcher = Pattern.compile("^([a-fA-F0-9]{64})(?:\\s+.*)?$").matcher(line);
        return new ChecksumFile(matcher.matches() ? matcher.group(1) : null, data.size());
    }

    private static long drainEntry(ZipInputStream input, byte[] buffer, long limit) throws Exception {
        long bytes = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            bytes += count;
            if (bytes > limit) throw new Exception("Actions artifact expands beyond the size limit");
        }
        return bytes;
    }
}
