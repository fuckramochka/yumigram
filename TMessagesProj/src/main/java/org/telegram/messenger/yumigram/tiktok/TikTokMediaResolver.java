package org.telegram.messenger.yumigram.tiktok;

import android.util.LruCache;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.yumigram.YumiConfig;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Multi-provider TikTok media resolver:
 * 1. Primary: TikWM JSON API (watermark-free HD/SD MP4 + multi-photo carousels + music)
 * 2. Fallback: Direct TikTok mobile HTML (__UNIVERSAL_DATA_FOR_REHYDRATION__)
 * 3. Optional: User-configured custom Cobalt instance
 */
public final class TikTokMediaResolver {
    private static final String MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";
    private static final Pattern REHYDRATION_PATTERN = Pattern.compile(
            "<script[^>]+id=[\"']__UNIVERSAL_DATA_FOR_REHYDRATION__[\"'][^>]*>(.*?)</script>",
            Pattern.DOTALL
    );

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

    private static final LruCache<String, TikTokMedia> META_CACHE = new LruCache<>(64);

    public interface Callback {
        void onResolved(TikTokMedia media);
        void onError(String reason);
    }

    public static final class CancelHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile Call activeCall;

        void setCall(Call call) {
            this.activeCall = call;
            if (cancelled.get() && call != null) call.cancel();
        }

        public boolean isCancelled() {
            return cancelled.get();
        }

        public void cancel() {
            cancelled.set(true);
            Call c = activeCall;
            if (c != null) c.cancel();
        }
    }

    private TikTokMediaResolver() {}

    public static CancelHandle resolve(String rawUrl, Callback callback) {
        CancelHandle handle = new CancelHandle();
        String normalized = TikTokUrlParser.normalizeUrl(rawUrl);
        if (normalized == null) {
            AndroidUtilities.runOnUIThread(() -> callback.onError("Invalid TikTok URL"));
            return handle;
        }
        String key = TikTokUrlParser.cacheKey(normalized);
        TikTokMedia cached = META_CACHE.get(key);
        if (cached != null) {
            AndroidUtilities.runOnUIThread(() -> {
                if (!handle.isCancelled()) callback.onResolved(cached);
            });
            return handle;
        }

        EXECUTOR.execute(() -> {
            TikTokMedia resolved = null;
            String lastError = "Could not resolve TikTok media";

            // Optional custom Cobalt endpoint (if explicitly configured by user)
            String customCobalt = YumiConfig.getTikTokCustomResolver();
            if (!handle.isCancelled() && customCobalt != null && !customCobalt.trim().isEmpty()) {
                try {
                    resolved = resolveViaCobalt(customCobalt.trim(), normalized, handle);
                } catch (Exception e) {
                    lastError = e.getMessage();
                    FileLog.e("TikTok Cobalt fallback failed", e);
                }
            }

            // Tier 1: TikWM JSON API
            if (resolved == null && !handle.isCancelled()) {
                try {
                    resolved = resolveViaTikWm(normalized, handle);
                } catch (Exception e) {
                    lastError = e.getMessage();
                    FileLog.e("TikTok TikWM resolve failed", e);
                }
            }

            // Tier 2: Direct TikTok HTML rehydration JSON fallback
            if (resolved == null && !handle.isCancelled()) {
                try {
                    resolved = resolveViaDirectHtml(normalized, handle);
                } catch (Exception e) {
                    lastError = e.getMessage();
                    FileLog.e("TikTok HTML resolve failed", e);
                }
            }

            if (handle.isCancelled()) return;
            final TikTokMedia finalMedia = resolved;
            final String finalError = lastError;
            if (finalMedia != null) {
                META_CACHE.put(key, finalMedia);
                if (!finalMedia.id.isEmpty()) {
                    META_CACHE.put("id_" + finalMedia.id, finalMedia);
                }
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (handle.isCancelled()) return;
                if (finalMedia != null) callback.onResolved(finalMedia);
                else callback.onError(finalError);
            });
        });
        return handle;
    }

    private static TikTokMedia resolveViaTikWm(String url, CancelHandle handle) throws Exception {
        String apiUrl = "https://www.tikwm.com/api/?hd=1&url=" + URLEncoder.encode(url, "UTF-8");
        Request request = new Request.Builder()
                .url(apiUrl)
                .header("User-Agent", MOBILE_UA)
                .header("Accept", "application/json")
                .build();
        String body = executeString(request, handle);
        if (body == null) return null;
        return parseTikWmResponse(body, url);
    }

    private static TikTokMedia resolveViaDirectHtml(String url, CancelHandle handle) throws Exception {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", MOBILE_UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build();
        String html = executeString(request, handle);
        if (html == null) return null;
        return parseRehydrationHtml(html, url);
    }

    private static TikTokMedia resolveViaCobalt(String endpoint, String url, CancelHandle handle) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("url", url);
        payload.put("videoQuality", "1080");
        Request request = new Request.Builder()
                .url(endpoint)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .post(RequestBody.create(payload.toString(),
                        MediaType.parse("application/json; charset=utf-8")))
                .build();
        String body = executeString(request, handle);
        if (body == null) return null;
        return parseCobaltResponse(body, url);
    }

    private static String executeString(Request request, CancelHandle handle) throws IOException {
        Call call = HTTP.newCall(request);
        handle.setCall(call);
        try (Response resp = call.execute()) {
            if (!resp.isSuccessful()) return null;
            ResponseBody rb = resp.body();
            return rb == null ? null : rb.string();
        } finally {
            handle.setCall(null);
        }
    }

    /** Pure JSON parser for TikWM API response (unit-testable). */
    public static TikTokMedia parseTikWmResponse(String jsonStr, String originalUrl) {
        if (jsonStr == null || jsonStr.isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(jsonStr);
            if (root.optInt("code", -1) != 0) return null;
            JSONObject data = root.optJSONObject("data");
            if (data == null) return null;

            String id = data.optString("id", "");
            String title = data.optString("title", "");
            String cover = normalizeTikWmAsset(data.optString("cover", ""));
            String music = normalizeTikWmAsset(data.optString("music", ""));
            int duration = data.optInt("duration", 0);

            JSONObject author = data.optJSONObject("author");
            String handle = author == null ? "" : author.optString("unique_id", "");
            String nick = author == null ? "" : author.optString("nickname", "");

            JSONArray imagesArr = data.optJSONArray("images");
            if (imagesArr != null && imagesArr.length() > 0) {
                List<String> images = new ArrayList<>(imagesArr.length());
                for (int i = 0; i < imagesArr.length() && images.size() < 35; i++) {
                    String img = normalizeTikWmAsset(imagesArr.optString(i, ""));
                    if (!img.isEmpty()) images.add(img);
                }
                if (!images.isEmpty()) {
                    return new TikTokMedia(TikTokMedia.Type.PHOTO_CAROUSEL, id, originalUrl,
                            handle, nick, title, "", "", cover, duration, 0, 0, images, music);
                }
            }

            String play = normalizeTikWmAsset(data.optString("play", ""));
            String hdPlay = normalizeTikWmAsset(data.optString("hdplay", ""));
            if (play.isEmpty() && hdPlay.isEmpty()) return null;

            return new TikTokMedia(TikTokMedia.Type.VIDEO, id, originalUrl,
                    handle, nick, title, play, hdPlay, cover, duration, 0, 0, null, music);
        } catch (Exception e) {
            return null;
        }
    }

    /** Pure parser for TikTok mobile HTML __UNIVERSAL_DATA_FOR_REHYDRATION__ script (unit-testable). */
    public static TikTokMedia parseRehydrationHtml(String html, String originalUrl) {
        if (html == null || html.isEmpty()) return null;
        Matcher m = REHYDRATION_PATTERN.matcher(html);
        if (!m.find()) return null;
        try {
            JSONObject root = new JSONObject(m.group(1));
            JSONObject scope = root.optJSONObject("__DEFAULT_SCOPE__");
            if (scope == null) return null;
            JSONObject detail = scope.optJSONObject("webapp.video-detail");
            if (detail == null) return null;
            JSONObject itemInfo = detail.optJSONObject("itemInfo");
            if (itemInfo == null) return null;
            JSONObject item = itemInfo.optJSONObject("itemStruct");
            if (item == null) return null;

            String id = item.optString("id", "");
            String desc = item.optString("desc", "");
            JSONObject author = item.optJSONObject("author");
            String handle = author == null ? "" : author.optString("uniqueId", "");
            String nick = author == null ? "" : author.optString("nickname", "");
            JSONObject musicObj = item.optJSONObject("music");
            String musicUrl = musicObj == null ? "" : musicObj.optString("playUrl", "");

            JSONObject imagePost = item.optJSONObject("imagePost");
            if (imagePost != null) {
                JSONArray imgs = imagePost.optJSONArray("images");
                if (imgs != null && imgs.length() > 0) {
                    List<String> urls = new ArrayList<>();
                    for (int i = 0; i < imgs.length() && urls.size() < 35; i++) {
                        JSONObject imgObj = imgs.optJSONObject(i);
                        JSONObject urlObj = imgObj == null ? null : imgObj.optJSONObject("imageURL");
                        JSONArray list = urlObj == null ? null : urlObj.optJSONArray("urlList");
                        if (list != null && list.length() > 0) {
                            String u = list.optString(0, "");
                            if (!u.isEmpty()) urls.add(u);
                        }
                    }
                    if (!urls.isEmpty()) {
                        return new TikTokMedia(TikTokMedia.Type.PHOTO_CAROUSEL, id, originalUrl,
                                handle, nick, desc, "", "", urls.get(0), 0, 0, 0, urls, musicUrl);
                    }
                }
            }

            JSONObject video = item.optJSONObject("video");
            if (video == null) return null;
            String playAddr = video.optString("playAddr", "");
            String downloadAddr = video.optString("downloadAddr", "");
            if (playAddr.isEmpty() && downloadAddr.isEmpty()) return null;
            String cover = video.optString("cover", "");
            int duration = video.optInt("duration", 0);
            int width = video.optInt("width", 0);
            int height = video.optInt("height", 0);

            return new TikTokMedia(TikTokMedia.Type.VIDEO, id, originalUrl,
                    handle, nick, desc, playAddr, downloadAddr, cover, duration, width, height, null, musicUrl);
        } catch (Exception e) {
            return null;
        }
    }

    /** Pure JSON parser for Cobalt v10+ response (tunnel/redirect video or picker photo carousel). */
    public static TikTokMedia parseCobaltResponse(String jsonStr, String originalUrl) {
        if (jsonStr == null || jsonStr.isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(jsonStr);
            String status = obj.optString("status", "");
            String id = TikTokUrlParser.cacheKey(originalUrl);
            if ("picker".equals(status)) {
                JSONArray picker = obj.optJSONArray("picker");
                if (picker == null || picker.length() == 0) return null;
                List<String> imgs = new ArrayList<>();
                for (int i = 0; i < picker.length() && imgs.size() < 35; i++) {
                    JSONObject item = picker.optJSONObject(i);
                    if (item != null && "photo".equals(item.optString("type", "photo"))) {
                        String u = item.optString("url", "");
                        if (!u.isEmpty()) imgs.add(u);
                    }
                }
                if (imgs.isEmpty()) return null;
                String audio = obj.optString("audio", "");
                return new TikTokMedia(TikTokMedia.Type.PHOTO_CAROUSEL, id, originalUrl,
                        "", "", "", "", "", imgs.get(0), 0, 0, 0, imgs, audio);
            }
            if ("tunnel".equals(status) || "redirect".equals(status) || "stream".equals(status)) {
                String mediaUrl = obj.optString("url", "");
                if (mediaUrl.isEmpty()) return null;
                return new TikTokMedia(TikTokMedia.Type.VIDEO, id, originalUrl,
                        "", "", "", mediaUrl, mediaUrl, "", 0, 0, 0, null, "");
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String normalizeTikWmAsset(String value) {
        if (value == null || value.isEmpty()) return "";
        if (value.startsWith("/")) return "https://www.tikwm.com" + value;
        return value;
    }
}
