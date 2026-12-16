package org.telegram.messenger.yumigram.tiktok;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.Call;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Disk-cached media downloader for TikTok videos, photo carousels, thumbnails & carousel audio.
 * Maintains a 150 MB / 24h LRU cache under cacheDir/yumi_tiktok/.
 */
public final class TikTokMediaCache {
    private static final long MAX_CACHE_BYTES = 150L * 1024L * 1024L;
    private static final long MAX_VIDEO_BYTES = 80L * 1024L * 1024L;
    private static final long MAX_IMAGE_BYTES = 15L * 1024L * 1024L;
    private static final long MAX_AUDIO_BYTES = 15L * 1024L * 1024L;
    private static final long MAX_FILE_AGE_MS = 24L * 60L * 60L * 1000L;
    private static final String UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";

    private static final ExecutorService ORCHESTRATOR_POOL = Executors.newCachedThreadPool();
    private static final ExecutorService ITEM_POOL = Executors.newFixedThreadPool(3);

    public static final class DownloadedMedia {
        public final TikTokMedia meta;
        public final File videoFile;
        public final File thumbFile;
        public final List<File> photoFiles;
        public final File musicFile;
        public final int width;
        public final int height;
        public final int durationSec;

        public DownloadedMedia(TikTokMedia meta, File videoFile, File thumbFile,
                               List<File> photoFiles, File musicFile,
                               int width, int height, int durationSec) {
            this.meta = meta;
            this.videoFile = videoFile;
            this.thumbFile = thumbFile;
            this.photoFiles = photoFiles;
            this.musicFile = musicFile;
            this.width = width;
            this.height = height;
            this.durationSec = durationSec;
        }
    }

    public interface DownloadCallback {
        void onProgress(float fraction, int completedItems, int totalItems);
        void onComplete(DownloadedMedia media);
        void onError(String reason);
    }

    public static final class DownloadHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private final CopyOnWriteArrayList<Call> calls = new CopyOnWriteArrayList<>();

        void track(Call call) {
            if (cancelled.get()) {
                call.cancel();
            } else {
                calls.add(call);
            }
        }

        void untrack(Call call) {
            calls.remove(call);
        }

        public boolean isCancelled() {
            return cancelled.get();
        }

        public void cancel() {
            cancelled.set(true);
            for (Call c : calls) c.cancel();
            calls.clear();
        }
    }

    private TikTokMediaCache() {}

    private static File cacheDir() {
        File dir = new File(ApplicationLoader.applicationContext.getCacheDir(), "yumi_tiktok");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static DownloadHandle download(TikTokMedia meta, boolean includeCarouselAudio, DownloadCallback callback) {
        DownloadHandle handle = new DownloadHandle();
        ORCHESTRATOR_POOL.execute(() -> {
            try {
                evictStaleIfNeeded();
                String key = Utilities.MD5(meta.id.isEmpty() ? meta.originalUrl : meta.id);
                if (meta.type == TikTokMedia.Type.VIDEO) {
                    DownloadedMedia done = downloadVideo(meta, key, handle, callback);
                    if (handle.isCancelled()) return;
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!handle.isCancelled()) callback.onComplete(done);
                    });
                } else {
                    DownloadedMedia done = downloadCarousel(meta, key, includeCarouselAudio, handle, callback);
                    if (handle.isCancelled()) return;
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!handle.isCancelled()) callback.onComplete(done);
                    });
                }
            } catch (Exception e) {
                FileLog.e("TikTokMediaCache download failed", e);
                if (!handle.isCancelled()) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!handle.isCancelled()) callback.onError(e.getMessage());
                    });
                }
            }
        });
        return handle;
    }

    private static DownloadedMedia downloadVideo(TikTokMedia meta, String key,
                                                 DownloadHandle handle, DownloadCallback callback) throws IOException {
        File dir = cacheDir();
        File mp4 = new File(dir, "v_" + key + ".mp4");
        File thumb = new File(dir, "t_" + key + ".jpg");

        if (!mp4.isFile() || mp4.length() < 4096) {
            String url = meta.bestVideoUrl();
            boolean downloaded = false;
            try {
                downloadToFile(url, mp4, MAX_VIDEO_BYTES, handle, frac ->
                        AndroidUtilities.runOnUIThread(() -> {
                            if (!handle.isCancelled()) callback.onProgress(frac, 0, 1);
                        }));
                downloaded = mp4.isFile() && mp4.length() >= 4096;
            } catch (IOException primaryErr) {
                if (!meta.videoUrl.isEmpty() && !meta.videoUrl.equals(url) && !handle.isCancelled()) {
                    downloadToFile(meta.videoUrl, mp4, MAX_VIDEO_BYTES, handle, frac ->
                            AndroidUtilities.runOnUIThread(() -> {
                                if (!handle.isCancelled()) callback.onProgress(frac, 0, 1);
                            }));
                    downloaded = mp4.isFile() && mp4.length() >= 4096;
                } else {
                    throw primaryErr;
                }
            }
            if (!downloaded) throw new IOException("Empty video download");
        } else {
            mp4.setLastModified(System.currentTimeMillis());
        }

        int width = meta.width;
        int height = meta.height;
        int duration = meta.durationSec;
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(mp4.getAbsolutePath());
            String wStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            String hStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            String rotStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            String durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (wStr != null) width = Integer.parseInt(wStr);
            if (hStr != null) height = Integer.parseInt(hStr);
            if ("90".equals(rotStr) || "270".equals(rotStr)) {
                int tmp = width;
                width = height;
                height = tmp;
            }
            if (durStr != null) duration = Math.max(1, (int) Math.round(Long.parseLong(durStr) / 1000.0));
            if (!thumb.isFile()) {
                Bitmap frame = retriever.getFrameAtTime(0);
                if (frame != null) {
                    try (FileOutputStream out = new FileOutputStream(thumb)) {
                        frame.compress(Bitmap.CompressFormat.JPEG, 86, out);
                    } finally {
                        frame.recycle();
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            try { retriever.release(); } catch (Exception ignored) {}
        }

        return new DownloadedMedia(meta, mp4, thumb.isFile() ? thumb : null,
                null, null, width, height, duration);
    }

    private static DownloadedMedia downloadCarousel(TikTokMedia meta, String key, boolean includeAudio,
                                                    DownloadHandle handle, DownloadCallback callback) throws Exception {
        File dir = cacheDir();
        int total = meta.imageUrls.size();
        File[] files = new File[total];
        AtomicInteger doneCount = new AtomicInteger(0);
        List<Future<?>> tasks = new ArrayList<>(total);

        for (int i = 0; i < total; i++) {
            final int idx = i;
            final String imgUrl = meta.imageUrls.get(i);
            final File dest = new File(dir, "p_" + key + "_" + idx + ".jpg");
            files[idx] = dest;
            tasks.add(ITEM_POOL.submit(() -> {
                if (handle.isCancelled()) return;
                try {
                    if (!dest.isFile() || dest.length() < 512) {
                        downloadImageAsJpeg(imgUrl, dest, handle);
                    } else {
                        dest.setLastModified(System.currentTimeMillis());
                    }
                    int count = doneCount.incrementAndGet();
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!handle.isCancelled()) callback.onProgress(count / (float) total, count, total);
                    });
                } catch (Exception e) {
                    FileLog.e("TikTok carousel photo failed #" + idx, e);
                }
            }));
        }

        File musicFile = null;
        Future<File> musicFuture = null;
        if (includeAudio && !meta.musicUrl.isEmpty()) {
            File mDest = new File(dir, "a_" + key + ".mp3");
            musicFuture = ITEM_POOL.submit(() -> {
                if (handle.isCancelled()) return null;
                try {
                    if (!mDest.isFile() || mDest.length() < 1024) {
                        downloadToFile(meta.musicUrl, mDest, MAX_AUDIO_BYTES, handle, null);
                    } else {
                        mDest.setLastModified(System.currentTimeMillis());
                    }
                    return mDest.isFile() ? mDest : null;
                } catch (Exception ignored) {
                    return null;
                }
            });
        }

        for (Future<?> f : tasks) f.get();
        if (musicFuture != null) {
            try { musicFile = musicFuture.get(); } catch (Exception ignored) {}
        }

        List<File> validPhotos = new ArrayList<>();
        for (File f : files) {
            if (f != null && f.isFile() && f.length() >= 512) validPhotos.add(f);
        }
        if (validPhotos.isEmpty()) throw new IOException("No carousel images downloaded");

        return new DownloadedMedia(meta, null, validPhotos.get(0), validPhotos, musicFile, 0, 0, meta.durationSec);
    }

    /** Downloads an image and normalizes WebP/HEIC responses to clean JPEG so Telegram albums render crisply everywhere. */
    private static void downloadImageAsJpeg(String url, File dest, DownloadHandle handle) throws IOException {
        File rawTmp = new File(dest.getPath() + ".raw");
        File jpgTmp = new File(dest.getPath() + ".tmp");
        try {
            downloadToFile(url, rawTmp, MAX_IMAGE_BYTES, handle, null);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(rawTmp.getAbsolutePath(), bounds);
            if ("image/jpeg".equalsIgnoreCase(bounds.outMimeType)) {
                if (!rawTmp.renameTo(dest)) throw new IOException("Rename failed");
                return;
            }
            Bitmap bmp = BitmapFactory.decodeFile(rawTmp.getAbsolutePath());
            if (bmp == null) throw new IOException("Invalid image");
            try (FileOutputStream out = new FileOutputStream(jpgTmp)) {
                if (!bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw new IOException("JPEG compress failed");
            } finally {
                bmp.recycle();
            }
            if (!jpgTmp.renameTo(dest)) throw new IOException("Rename JPEG failed");
        } finally {
            rawTmp.delete();
            jpgTmp.delete();
        }
    }

    private interface FloatProgress { void update(float fraction); }

    private static void downloadToFile(String url, File dest, long maxBytes,
                                       DownloadHandle handle, FloatProgress progress) throws IOException {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .header("Referer", "https://www.tiktok.com/")
                .build();
        Call call = TikTokMediaResolver.HTTP.newCall(request);
        handle.track(call);
        File tmp = new File(dest.getPath() + ".dl");
        try (Response resp = call.execute()) {
            if (!resp.isSuccessful()) throw new IOException("HTTP " + resp.code());
            ResponseBody body = resp.body();
            if (body == null) throw new IOException("Empty response body");
            long total = body.contentLength();
            if (total > maxBytes) throw new IOException("Media exceeds size limit");

            try (InputStream in = body.byteStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[16384];
                long read = 0;
                long lastEmit = 0;
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (handle.isCancelled()) throw new IOException("Cancelled");
                    read += n;
                    if (read > maxBytes) throw new IOException("Media exceeds size limit");
                    out.write(buf, 0, n);
                    if (progress != null && total > 0 && read - lastEmit >= 32768) {
                        lastEmit = read;
                        progress.update(Math.min(1f, read / (float) total));
                    }
                }
            }
            if (!tmp.renameTo(dest)) throw new IOException("Could not move downloaded file");
            if (progress != null) progress.update(1f);
        } catch (IOException e) {
            tmp.delete();
            throw e;
        } finally {
            handle.untrack(call);
        }
    }

    private static synchronized void evictStaleIfNeeded() {
        File dir = cacheDir();
        File[] all = dir.listFiles();
        if (all == null || all.length == 0) return;
        long now = System.currentTimeMillis();
        long totalSize = 0;
        for (File f : all) {
            long age = now - f.lastModified();
            boolean isOrphanTemp = (f.getName().endsWith(".dl") || f.getName().endsWith(".tmp") || f.getName().endsWith(".raw"))
                    && age > 10L * 60L * 1000L;
            if (age > MAX_FILE_AGE_MS || isOrphanTemp) {
                f.delete();
            } else {
                totalSize += f.length();
            }
        }
        if (totalSize <= MAX_CACHE_BYTES) return;
        Arrays.sort(all, Comparator.comparingLong(File::lastModified));
        for (File f : all) {
            if (!f.exists()) continue;
            long len = f.length();
            if (f.delete()) {
                totalSize -= len;
                if (totalSize <= MAX_CACHE_BYTES * 0.75) break;
            }
        }
    }
}
