package org.telegram.ui.music;

import android.net.Uri;
import android.text.TextUtils;
import org.json.JSONObject;
import org.telegram.messenger.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.concurrent.*;

final class LyricsRepository {
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(2);
    private static volatile long retryAt;
    private Future<?> pending;
    private int generation;
    private volatile HttpURLConnection connection;

    interface Callback { void show(ArrayList<LrcParser.Line> lines, String plain, boolean instrumental); }

    static String read(InputStream input) throws IOException {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (out.size() + n > 256 * 1024) throw new IOException("Lyrics too large");
                out.write(buffer, 0, n);
            }
            return out.toString("UTF-8");
        }
    }

    static File file(MusicLibraryController lib, MessageObject song, String ext) {
        return new File(ApplicationLoader.applicationContext.getFilesDir(),
                "music_" + lib.account + "_" + lib.user + "_" + MusicLibraryController.key(song) + ext);
    }

    void cancel() {
        generation++;
        if (pending != null) pending.cancel(true);
        HttpURLConnection old = connection;
        if (old != null) NETWORK.execute(old::disconnect);
    }

    void load(MusicLibraryController lib, MessageObject m, String embedded, String album, Callback callback) {
        cancel();
        int request = generation;
        pending = NETWORK.submit(() -> {
            ArrayList<LrcParser.Line> lines = LrcParser.parse(embedded);
            File own = file(lib, m, ".lrc");
            try {
                if (own.exists()) {
                    ArrayList<LrcParser.Line> imported = LrcParser.parse(read(new FileInputStream(own)));
                    if (!imported.isEmpty()) lines = imported;
                }
            } catch (IOException ignored) {}
            String plain = embedded;
            boolean instrumental = false;
            if (lines.isEmpty()) {
                File cache = file(lib, m, ".json");
                try {
                    JSONObject result = null;
                    if (cache.exists()) {
                        try {
                            result = new JSONObject(read(new FileInputStream(cache)));
                        } catch (Exception corrupt) {
                            cache.delete();
                        }
                    }
                    if (result == null && MusicLibraryController.online(m) && !Thread.currentThread().isInterrupted()) {
                        result = lookup(m, album);
                        if (result != null && !Thread.currentThread().isInterrupted()) {
                            try {
                                File temp = File.createTempFile("lyrics", ".tmp", cache.getParentFile());
                                try {
                                    try (FileOutputStream out = new FileOutputStream(temp)) {
                                        out.write(result.toString().getBytes("UTF-8"));
                                    }
                                    if (!Thread.currentThread().isInterrupted()) temp.renameTo(cache);
                                } finally {
                                    temp.delete();
                                }
                            } catch (IOException ignored) {}
                        }
                    }
                    if (result != null) {
                        lines = LrcParser.parse(result.optString("syncedLyrics", ""));
                        if (TextUtils.isEmpty(plain) && !result.isNull("plainLyrics")) plain = result.optString("plainLyrics", "");
                        instrumental = result.optBoolean("instrumental") && TextUtils.isEmpty(plain);
                    }
                } catch (Exception ignored) { /* Offline or no match. Keep embedded text. */ }
            }
            ArrayList<LrcParser.Line> timed = lines;
            String text = plain;
            boolean musicOnly = instrumental;
            AndroidUtilities.runOnUIThread(() -> {
                if (generation == request) callback.show(timed, text, musicOnly);
            });
        });
    }

    private JSONObject lookup(MessageObject m, String album) throws Exception {
        String artist = m.getMusicAuthor(false), title = m.getMusicTitle(false);
        if (System.currentTimeMillis() < retryAt || TextUtils.isEmpty(artist) ||
                TextUtils.isEmpty(title) || m.getDuration() < 1 || m.getDuration() > 3600) return null;
        Uri.Builder uri = Uri.parse("https://lrclib.net/api/get").buildUpon()
                .appendQueryParameter("artist_name", artist).appendQueryParameter("track_name", title)
                .appendQueryParameter("duration", Long.toString(Math.round(m.getDuration())));
        if (!TextUtils.isEmpty(album)) uri.appendQueryParameter("album_name", album);
        HttpURLConnection http = (HttpURLConnection) new URL(uri.build().toString()).openConnection();
        connection = http;
        try {
            if (Thread.currentThread().isInterrupted()) return null;
            http.setRequestProperty("User-Agent", "YumiMusic/1.0 (https://github.com/fuckramochka/yumigram)");
            http.setConnectTimeout(5000);
            http.setReadTimeout(8000);
            int status = http.getResponseCode();
            if (status == 429 || status == 503) {
                retryAt = System.currentTimeMillis() + Math.max(1, http.getHeaderFieldInt("Retry-After", 60)) * 1000L;
            }
            return status == 200 ? new JSONObject(read(http.getInputStream())) : null;
        } finally {
            http.disconnect();
            if (connection == http) connection = null;
        }
    }
}
