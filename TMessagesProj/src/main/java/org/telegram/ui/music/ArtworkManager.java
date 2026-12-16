package org.telegram.ui.music;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.LruCache;
import org.telegram.messenger.*;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.BackupImageView;
import java.io.*;
import java.util.concurrent.*;

public final class ArtworkManager {
    static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final LruCache<String, ArtworkPalette> PALETTE_CACHE = new LruCache<>(64);

    public interface Tint { void ready(int color); }
    interface PaletteCallback { void ready(ArtworkPalette palette); }

    public static void bind(BackupImageView view, MessageObject song, boolean small, Tint tint) {
        bindPalette(view, song, small, palette -> {
            if (tint != null) tint.ready(palette.primary);
        });
    }

    static void bindPalette(BackupImageView view, MessageObject song, boolean small, PaletteCallback callback) {
        if (view == null || song == null || song.getDocument() == null) return;
        Object token = new Object();
        view.setTag(token);
        view.getImageReceiver().setDelegate(null);
        view.setImageDrawable(null);

        MusicLibraryController lib = MusicLibraryController.getInstance(song.currentAccount);
        String trackKey = MusicLibraryController.key(song);
        long customStamp = lib.customCoverStamp(trackKey);
        String cacheKey = song.currentAccount + ":" + trackKey + ":" + customStamp;

        ArtworkPalette cached = PALETTE_CACHE.get(cacheKey);
        if (cached != null) {
            if (callback != null) callback.ready(cached);
        } else {
            if (callback != null) callback.ready(ArtworkPalette.fallback(song.getMusicTitle()));
        }

        if (callback != null) {
            view.getImageReceiver().setDelegate((receiver, set, thumb, memory) -> {
                if (!set) return;
                ArtworkPalette hit = PALETTE_CACHE.get(cacheKey);
                if (hit != null && (!small || hit.blurredBackdrop != null || !thumb)) {
                    if (view.getTag() == token) callback.ready(hit);
                    return;
                }
                Bitmap bitmap = receiver.getBitmap();
                if (bitmap == null || bitmap.isRecycled()) return;
                // Downscale on UI thread into an owned tiny 64x64 bitmap so ImageReceiver recycling can never race.
                final Bitmap safeCopy;
                try {
                    safeCopy = Bitmap.createScaledBitmap(bitmap, 64, 64, true);
                } catch (RuntimeException e) {
                    return;
                }
                final String title = song.getMusicTitle();
                WORKER.execute(() -> {
                    try {
                        ArtworkPalette palette = ArtworkPalette.fromBitmap(safeCopy, title);
                        PALETTE_CACHE.put(cacheKey, palette);
                        AndroidUtilities.runOnUIThread(() -> {
                            if (view.getTag() == token) callback.ready(palette);
                        });
                    } finally {
                        if (safeCopy != bitmap && !safeCopy.isRecycled()) {
                            safeCopy.recycle();
                        }
                    }
                });
            });
        }

        if (customStamp > 0) {
            File custom = LyricsRepository.file(lib, song, ".jpg");
            view.setImage(ImageLocation.getForPath(custom.getAbsolutePath()),
                    (small ? "48_48_" : "480_480_") + customStamp, (Drawable) null, song);
            return;
        }
        AudioInfo info = MediaController.getInstance().getAudioInfo();
        if (info != null && info.getCover() != null && !info.getCover().isRecycled()
                && MediaController.getInstance().getPlayingMessageObject() == song) {
            Bitmap coverBmp = small && info.getSmallCover() != null && !info.getSmallCover().isRecycled()
                    ? info.getSmallCover() : info.getCover();
            view.setImageBitmap(coverBmp);
            if (callback != null && cached == null) {
                try {
                    final Bitmap safeCopy = Bitmap.createScaledBitmap(coverBmp, 64, 64, true);
                    final String title = song.getMusicTitle();
                    WORKER.execute(() -> {
                        try {
                            ArtworkPalette palette = ArtworkPalette.fromBitmap(safeCopy, title);
                            PALETTE_CACHE.put(cacheKey, palette);
                            AndroidUtilities.runOnUIThread(() -> {
                                if (view.getTag() == token) callback.ready(palette);
                            });
                        } finally {
                            if (safeCopy != coverBmp && !safeCopy.isRecycled()) safeCopy.recycle();
                        }
                    });
                } catch (RuntimeException ignored) {}
            }
            return;
        }
        TLRPC.Document doc = song.getDocument();
        TLRPC.PhotoSize photo = FileLoader.getClosestPhotoSizeWithSize(doc.thumbs, small ? 90 : 480);
        ImageLocation thumb = ImageLocation.getForDocument(photo, doc);
        String url = song.getArtworkUrl(small);
        ImageLocation remote = url == null ? null : ImageLocation.getForPath(url);
        String filter = small ? "48_48" : "480_480";
        view.setImage(remote == null ? thumb : remote, filter, remote == null ? null : thumb, filter, null, 0, 1, song);
    }

    static void invalidatePalette(int account, MessageObject song) {
        if (song == null || song.getDocument() == null) return;
        PALETTE_CACHE.evictAll();
    }

    static void importFile(MusicLibraryController lib, MessageObject m, Uri uri, boolean cover, Runnable done, Runnable error) {
        WORKER.execute(() -> {
            File dest = LyricsRepository.file(lib, m, cover ? ".jpg" : ".lrc");
            File temp = new File(dest.getPath() + ".tmp");
            try {
                android.content.ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
                try (FileOutputStream out = new FileOutputStream(temp)) {
                    if (cover) {
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inJustDecodeBounds = true;
                        try (InputStream in = resolver.openInputStream(uri)) {
                            BitmapFactory.decodeStream(in, null, options);
                        }
                        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException();
                        options.inJustDecodeBounds = false;
                        options.inSampleSize = 1;
                        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 1536) options.inSampleSize *= 2;
                        try (InputStream in = resolver.openInputStream(uri)) {
                            Bitmap bitmap = BitmapFactory.decodeStream(in, null, options);
                            if (bitmap == null) throw new IOException();
                            try {
                                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw new IOException();
                            } finally {
                                bitmap.recycle();
                            }
                        }
                    } else {
                        String text = LyricsRepository.read(resolver.openInputStream(uri));
                        if (LrcParser.parse(text).isEmpty()) throw new IOException();
                        out.write(text.getBytes("UTF-8"));
                    }
                }
                if (!temp.renameTo(dest)) throw new IOException();
                if (cover) {
                    lib.setCustomCoverStamp(MusicLibraryController.key(m), System.currentTimeMillis());
                    invalidatePalette(lib.account, m);
                } else {
                    LyricsRepository.invalidateCache(lib, m);
                }
                AndroidUtilities.runOnUIThread(done);
            } catch (Exception e) {
                temp.delete();
                AndroidUtilities.runOnUIThread(error);
            }
        });
    }
}
