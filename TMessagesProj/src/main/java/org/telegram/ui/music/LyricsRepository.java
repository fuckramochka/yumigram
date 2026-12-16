package org.telegram.ui.music;

import android.net.Uri;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.LruCache;
import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.*;
import java.io.*;
import java.util.ArrayList;
import java.util.concurrent.*;

final class LyricsRepository {
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(2);
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build();
    private static final long NEGATIVE_CACHE_TTL_MS = 10 * 60 * 1000L;
    private static final LruCache<String, LyricsData> MEMORY_CACHE = new LruCache<>(32);
    private static final ConcurrentHashMap<String, Long> NEGATIVE_CACHE = new ConcurrentHashMap<>();
    private static volatile long retryAt;

    private Future<?> pending;
    private int generation;
    private volatile Call activeCall;

    interface Callback { void show(ArrayList<LrcParser.Line> lines, String plain, boolean instrumental); }

    private static final class LyricsData {
        final ArrayList<LrcParser.Line> lines;
        final String plain;
        final boolean instrumental;

        LyricsData(ArrayList<LrcParser.Line> lines, String plain, boolean instrumental) {
            this.lines = lines;
            this.plain = plain;
            this.instrumental = instrumental;
        }
    }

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

    private static String cacheKey(MusicLibraryController lib, MessageObject song) {
        return lib.account + "_" + lib.user + "_" + MusicLibraryController.key(song);
    }

    static void invalidateCache(MusicLibraryController lib, MessageObject song) {
        if (lib == null || song == null || song.getDocument() == null) return;
        String key = cacheKey(lib, song);
        MEMORY_CACHE.remove(key);
        NEGATIVE_CACHE.remove(key);
    }

    void cancel() {
        generation++;
        if (pending != null) pending.cancel(true);
        Call old = activeCall;
        if (old != null) old.cancel();
    }

    void prefetch(MusicLibraryController lib, MessageObject m, String album) {
        if (lib == null || m == null || m.getDocument() == null || !MusicLibraryController.online(m)) return;
        String key = cacheKey(lib, m);
        if (MEMORY_CACHE.get(key) != null) return;
        Long missUntil = NEGATIVE_CACHE.get(key);
        if (missUntil != null && SystemClock.elapsedRealtime() < missUntil) return;
        NETWORK.execute(() -> {
            try {
                resolve(lib, m, null, album, false);
            } catch (Exception ignored) {}
        });
    }

    void load(MusicLibraryController lib, MessageObject m, String embedded, String album, Callback callback) {
        cancel();
        if (lib == null || m == null || m.getDocument() == null) return;
        String key = cacheKey(lib, m);
        LyricsData mem = MEMORY_CACHE.get(key);
        if (mem != null) {
            callback.show(new ArrayList<>(mem.lines), mem.plain, mem.instrumental);
            return;
        }
        int request = generation;
        pending = NETWORK.submit(() -> {
            LyricsData data = resolve(lib, m, embedded, album, true);
            AndroidUtilities.runOnUIThread(() -> {
                if (generation == request) {
                    callback.show(new ArrayList<>(data.lines), data.plain, data.instrumental);
                }
            });
        });
    }

    private LyricsData resolve(MusicLibraryController lib, MessageObject m, String embedded, String album, boolean trackCall) {
        String key = cacheKey(lib, m);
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
                Long missUntil = NEGATIVE_CACHE.get(key);
                boolean skipNetwork = missUntil != null && SystemClock.elapsedRealtime() < missUntil;
                if (result == null && !skipNetwork && MusicLibraryController.online(m) && !Thread.currentThread().isInterrupted()) {
                    result = lookup(m, album, trackCall);
                    if (result != null && !Thread.currentThread().isInterrupted()) {
                        NEGATIVE_CACHE.remove(key);
                        writeAtomicJson(cache, result);
                    } else if (!Thread.currentThread().isInterrupted() && System.currentTimeMillis() >= retryAt) {
                        NEGATIVE_CACHE.put(key, SystemClock.elapsedRealtime() + NEGATIVE_CACHE_TTL_MS);
                    }
                }
                if (result != null) {
                    lines = LrcParser.parse(result.optString("syncedLyrics", ""));
                    if (TextUtils.isEmpty(plain) && !result.isNull("plainLyrics")) {
                        plain = result.optString("plainLyrics", "");
                    }
                    instrumental = result.optBoolean("instrumental") && TextUtils.isEmpty(plain);
                }
            } catch (Exception ignored) { /* Offline or no match. Keep embedded text. */ }
        }

        LyricsData data = new LyricsData(lines, plain, instrumental);
        if (!lines.isEmpty() || !TextUtils.isEmpty(plain) || instrumental) {
            MEMORY_CACHE.put(key, data);
        }
        return data;
    }

    private static void writeAtomicJson(File cache, JSONObject result) {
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

    private JSONObject lookup(MessageObject m, String album, boolean trackCall) throws Exception {
        String rawArtist = m.getMusicAuthor(false);
        String rawTitle = m.getMusicTitle(false);
        String artist = LrcParser.cleanTrackQuery(rawArtist);
        String title = LrcParser.cleanTrackQuery(rawTitle);
        double duration = m.getDuration();
        if (System.currentTimeMillis() < retryAt || TextUtils.isEmpty(title) || duration < 1 || duration > 3600) {
            return null;
        }

        // Step 1: exact /api/get when artist is available
        if (!TextUtils.isEmpty(artist)) {
            Uri.Builder uri = Uri.parse("https://lrclib.net/api/get").buildUpon()
                    .appendQueryParameter("artist_name", artist)
                    .appendQueryParameter("track_name", title)
                    .appendQueryParameter("duration", Long.toString(Math.round(duration)));
            if (!TextUtils.isEmpty(album)) uri.appendQueryParameter("album_name", album);
            String body = executeGet(uri.build().toString(), trackCall);
            if (body != null) return new JSONObject(body);
        }

        if (Thread.currentThread().isInterrupted() || System.currentTimeMillis() < retryAt) return null;

        // Step 2: smart fuzzy fallback via /api/search
        String query = TextUtils.isEmpty(artist) ? title : (artist + " " + title);
        Uri.Builder searchUri = Uri.parse("https://lrclib.net/api/search").buildUpon()
                .appendQueryParameter("q", query);
        String searchBody = executeGet(searchUri.build().toString(), trackCall);
        if (searchBody == null) return null;

        JSONArray array = new JSONArray(searchBody);
        ArrayList<LyricsMatcher.Candidate> candidates = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.optJSONObject(i);
            if (obj == null) continue;
            candidates.add(new LyricsMatcher.Candidate(
                    i,
                    obj.optString("trackName", ""),
                    obj.optString("artistName", ""),
                    obj.optDouble("duration", 0),
                    !TextUtils.isEmpty(obj.optString("syncedLyrics", "")),
                    !obj.isNull("plainLyrics") && !TextUtils.isEmpty(obj.optString("plainLyrics", "")),
                    obj.optBoolean("instrumental", false)
            ));
        }
        int best = LyricsMatcher.pickBestIndex(candidates, title, artist, duration);
        return best >= 0 ? array.optJSONObject(best) : null;
    }

    private String executeGet(String url, boolean trackCall) throws IOException {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", "YumiMusic/2.0 (https://github.com/fuckramochka/yumigram)")
                .build();
        Call call = HTTP.newCall(request);
        if (trackCall) activeCall = call;
        try (Response response = call.execute()) {
            int status = response.code();
            if (status == 429 || status == 503) {
                String retry = response.header("Retry-After");
                int sec = 60;
                if (retry != null) {
                    try { sec = Math.max(1, Integer.parseInt(retry.trim())); } catch (NumberFormatException ignored) {}
                }
                retryAt = System.currentTimeMillis() + sec * 1000L;
                return null;
            }
            if (status != 200) return null;
            ResponseBody body = response.body();
            if (body == null) return null;
            return read(body.byteStream());
        } finally {
            if (trackCall && activeCall == call) activeCall = null;
        }
    }
}
