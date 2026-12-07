package org.telegram.messenger.yumigram.update;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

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

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String getToken() {
        String token = prefs().getString(KEY_TOKEN, "");
        return token == null ? "" : token.trim();
    }

    public static void setToken(String token) {
        prefs().edit().putString(KEY_TOKEN, token == null ? "" : token.trim()).apply();
    }

    public static class RunInfo {
        public final String id;
        public final String sha;
        public final String createdAt;

        public RunInfo(String id, String sha, String createdAt) {
            this.id = id;
            this.sha = sha;
            this.createdAt = createdAt;
        }
    }

    public interface RunCallback {
        void onSuccess(RunInfo run);
        void onError(String error);
    }

    public interface DownloadCallback {
        void onProgress(int percent, long downloaded, long total);
        void onSuccess(File apk);
        void onError(String error);
    }

    private static String readAll(HttpURLConnection conn) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private static HttpURLConnection open(URL url, String token) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        if (!TextUtils.isEmpty(token) && url.getHost().equals("api.github.com")) {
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

    public static void latestSuccessfulRun(RunCallback callback) {
        Utilities.globalQueue.postRunnable(() -> {
            HttpURLConnection conn = null;
            try {
                String token = getToken();
                if (TextUtils.isEmpty(token)) {
                    throw new Exception("GitHub token is not set");
                }
                conn = open(new URL(API + "/actions/runs?per_page=20"), token);
                conn = follow(conn, token, 3);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new Exception("GitHub API error: " + conn.getResponseCode());
                }
                JSONArray runs = new JSONObject(readAll(conn)).optJSONArray("workflow_runs");
                conn.disconnect();
                conn = null;
                if (runs == null || runs.length() == 0) {
                    throw new Exception("No workflow runs found");
                }
                RunInfo found = null;
                for (int i = 0; i < runs.length(); i++) {
                    JSONObject run = runs.getJSONObject(i);
                    if ("completed".equals(run.optString("status")) && "success".equals(run.optString("conclusion"))) {
                        found = new RunInfo(
                                run.optString("id"),
                                run.optString("head_sha"),
                                run.optString("created_at")
                        );
                        break;
                    }
                }
                if (found == null) {
                    throw new Exception("No successful CI run found");
                }
                final RunInfo result = found;
                AndroidUtilities.runOnUIThread(() -> callback.onSuccess(result));
            } catch (Exception e) {
                FileLog.e(TAG + ": " + e.getMessage(), e);
                final String error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                AndroidUtilities.runOnUIThread(() -> callback.onError(error));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static void installLatestRun(RunInfo run, DownloadCallback callback) {
        Utilities.globalQueue.postRunnable(() -> {
            HttpURLConnection conn = null;
            try {
                String token = getToken();
                conn = open(new URL(API + "/actions/runs/" + run.id + "/artifacts"), token);
                conn = follow(conn, token, 3);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new Exception("Artifacts API error: " + conn.getResponseCode());
                }
                JSONArray artifacts = new JSONObject(readAll(conn)).optJSONArray("artifacts");
                conn.disconnect();
                conn = null;
                String downloadUrl = null;
                if (artifacts != null) {
                    for (int i = 0; i < artifacts.length(); i++) {
                        JSONObject artifact = artifacts.getJSONObject(i);
                        if ("Yumigram-arm64-v8a".equals(artifact.optString("name"))) {
                            downloadUrl = artifact.optString("archive_download_url");
                            break;
                        }
                    }
                }
                if (TextUtils.isEmpty(downloadUrl)) {
                    throw new Exception("APK artifact not found in CI run");
                }

                File dir = new File(ApplicationLoader.applicationContext.getCacheDir(), "yumi_dev_updates");
                if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory()) {
                    throw new Exception("Could not create dev update cache directory");
                }
                File zipFile = new File(dir, "artifact-" + run.id + ".zip");
                File apkFile = new File(dir, "Yumigram-" + run.sha + ".apk");

                conn = open(new URL(downloadUrl), token);
                conn = follow(conn, token, 5);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw new Exception("Artifact download failed: " + conn.getResponseCode());
                }
                long total = conn.getContentLengthLong();
                long downloaded = 0;
                byte[] buffer = new byte[65536];
                int lastPercent = -1;
                try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(zipFile)) {
                    int bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                        downloaded += bytesRead;
                        if (total > 0) {
                            final int percent = (int) ((downloaded * 100) / total);
                            if (percent != lastPercent) {
                                lastPercent = percent;
                                final long d = downloaded;
                                final long t = total;
                                AndroidUtilities.runOnUIThread(() -> callback.onProgress(percent, d, t));
                            }
                        }
                    }
                    out.getFD().sync();
                }
                conn.disconnect();
                conn = null;

                boolean foundApk = false;
                try (ZipInputStream zis = new ZipInputStream(new java.io.FileInputStream(zipFile))) {
                    ZipEntry entry;
                    byte[] extractBuffer = new byte[65536];
                    while ((entry = zis.getNextEntry()) != null) {
                        if (!entry.isDirectory() && entry.getName().toLowerCase().endsWith(".apk")) {
                            try (FileOutputStream out = new FileOutputStream(apkFile)) {
                                int bytesRead;
                                while ((bytesRead = zis.read(extractBuffer)) != -1) {
                                    out.write(extractBuffer, 0, bytesRead);
                                }
                                out.getFD().sync();
                            }
                            foundApk = true;
                            break;
                        }
                    }
                }
                if (!foundApk) {
                    throw new Exception("No APK inside the Actions artifact");
                }

                PackageInfo info = ApplicationLoader.applicationContext.getPackageManager()
                        .getPackageArchiveInfo(apkFile.getAbsolutePath(), 0);
                if (info == null || !ApplicationLoader.getApplicationId().equals(info.packageName)) {
                    throw new Exception("Downloaded APK is not a Yumigram package");
                }

                final File result = apkFile;
                AndroidUtilities.runOnUIThread(() -> callback.onSuccess(result));
            } catch (Exception e) {
                FileLog.e(TAG + ": " + e.getMessage(), e);
                final String error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                AndroidUtilities.runOnUIThread(() -> callback.onError(error));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static void install(Activity activity, File apk) {
        YumiUpdateManager.installApk(activity, apk);
    }
}
