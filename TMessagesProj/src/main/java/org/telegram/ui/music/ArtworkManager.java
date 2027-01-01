package org.telegram.ui.music;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.system.ErrnoException;
import android.system.Os;
import androidx.exifinterface.media.ExifInterface;
import java.nio.charset.StandardCharsets;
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
        bindPalette(view, song, small, tint == null ? null : palette -> tint.ready(palette.primary));
    }

    static void bindPalette(BackupImageView view, MessageObject song, boolean small, PaletteCallback callback) {
        if (view == null) return;
        Object token = new Object();
        view.setTag(token);
        view.getImageReceiver().setDelegate(null);
        view.setImageDrawable(null);
        if (song == null || song.getDocument() == null) {
            if (callback != null) callback.ready(ArtworkPalette.fallback(null));
            return;
        }

        MusicLibraryController lib = MusicLibraryController.getInstance(song.currentAccount);
        String trackKey = MusicLibraryController.key(song);
        long customStamp = lib.customCoverStamp(trackKey);
        // Cached/fallback delivery runs inline and an observer may rebind
        // the same view before this call gets to install its request.
        if (callback != null) {
            String cacheKey = cachePrefix(lib, trackKey) + customStamp;
            ArtworkPalette cached = PALETTE_CACHE.get(cacheKey);
            callback.ready(cached != null ? cached : ArtworkPalette.fallback(song.getMusicTitle()));
            if (view.getTag() != token) return;
            view.getImageReceiver().setDelegate((receiver, set, thumb, memory) -> {
                if (!set || view.getTag() != token) return;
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
                    safeCopy = copyForPalette(bitmap);
                    // Prove ownership before enqueue. Never capture the borrowed bitmap.
                    if (safeCopy == null || safeCopy == bitmap) return;
                } catch (RuntimeException e) {
                    return;
                }
                boolean queued = false;
                try {
                    final String title = song.getMusicTitle();
                    WORKER.execute(() -> {
                        try {
                            ArtworkPalette palette = ArtworkPalette.fromBitmap(safeCopy, title);
                            PALETTE_CACHE.put(cacheKey, palette);
                            AndroidUtilities.runOnUIThread(() -> {
                                if (view.getTag() == token) callback.ready(palette);
                            });
                        } finally {
                            if (!safeCopy.isRecycled()) {
                                safeCopy.recycle();
                            }
                        }
                    });
                    queued = true;
                } catch (RejectedExecutionException ignored) {
                    // The fallback palette was already delivered synchronously.
                } finally {
                    if (!queued && !safeCopy.isRecycled()) {
                        safeCopy.recycle();
                    }
                }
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
            // ImageReceiver.setImageBitmap invokes its delegate, so the
            // embedded art follows the same guarded palette path as thumbnails.
            view.setImageBitmap(coverBmp);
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

    private static Bitmap copyForPalette(Bitmap bitmap) {
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true);
        // createScaledBitmap returns its input when no dimensions change.
        // That bitmap still belongs to ImageReceiver or the media controller.
        return scaled == bitmap ? bitmap.copy(Bitmap.Config.ARGB_8888, false) : scaled;
    }

    private static String cachePrefix(MusicLibraryController lib, String trackKey) {
        return lib.account + ":" + lib.user + ":" + trackKey + ":";
    }

    private static void invalidatePalette(MusicLibraryController lib, String trackKey) {
        String prefix = cachePrefix(lib, trackKey);
        for (String key : PALETTE_CACHE.snapshot().keySet()) {
            if (key.startsWith(prefix)) PALETTE_CACHE.remove(key);
        }
    }

    private static InputStream open(ContentResolver resolver, Uri uri) throws IOException {
        InputStream input = resolver.openInputStream(uri);
        if (input == null) throw new IOException("No artwork stream");
        return input;
    }

    private static void encodeCover(ContentResolver resolver, Uri uri, FileOutputStream out) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = open(resolver, uri)) {
            BitmapFactory.decodeStream(input, null, options);
        }
        options.inSampleSize = ArtworkImport.sampleSize(options.outWidth, options.outHeight);

        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream input = open(resolver, uri)) {
            orientation = new ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException | RuntimeException ignored) {
            // Optional metadata may not exist in an otherwise readable image.
        }

        options.inJustDecodeBounds = false;
        options.inScaled = false;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap source;
        try (InputStream input = open(resolver, uri)) {
            source = BitmapFactory.decodeStream(input, null, options);
        }
        if (source == null) throw new IOException("Artwork could not be decoded");
        Bitmap oriented = source;
        try {
            if (source.getWidth() > ArtworkImport.MAX_EDGE || source.getHeight() > ArtworkImport.MAX_EDGE) {
                // A provider that changes content or ignores sampling must
                // not bypass the limit or reach the bitmap rotation step.
                throw new IOException("Decoded cover exceeds the size limit");
            }
            float[] values = ArtworkImport.orientationMatrix(orientation);
            if (values != null) {
                Matrix matrix = new Matrix();
                matrix.setValues(values);
                oriented = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
            }
            if (!oriented.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                throw new IOException("Artwork could not be encoded");
            }
        } finally {
            if (oriented != source) oriented.recycle();
            source.recycle();
        }
    }

    private static boolean sameImportOwner(MusicLibraryController lib, MessageObject song) {
        return lib != null && song != null && lib.account == song.currentAccount
                && lib.account >= 0 && lib.account < UserConfig.MAX_ACCOUNT_COUNT && lib.user != 0
                && lib.user == UserConfig.getInstance(lib.account).getClientUserId();
    }

    static void importFile(MusicLibraryController lib, MessageObject m, Uri uri, boolean cover, Runnable done, Runnable error) {
        WORKER.execute(() -> {
            try {
                if (!sameImportOwner(lib, m) || m.getDocument() == null || uri == null) {
                    throw new IOException("Artwork target is no longer available");
                }
                File dest = LyricsRepository.file(lib, m, cover ? ".jpg" : ".lrc");
                ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
                ArtworkImport.write(dest, out -> {
                    if (cover) {
                        encodeCover(resolver, uri, out);
                    } else {
                        String lrc = LyricsRepository.read(open(resolver, uri));
                        if (LrcParser.parse(lrc, BuildConfig.YUMI_CORE_QA_EXPERIMENT).isEmpty()) throw new IOException("Invalid synced lyrics");
                        out.write(lrc.getBytes(StandardCharsets.UTF_8));
                    }
                }, (temp, target) -> {
                    if (!sameImportOwner(lib, m)) throw new IOException("Artwork owner changed");
                    try {
                        Os.rename(temp.getAbsolutePath(), target.getAbsolutePath());
                    } catch (ErrnoException ex) {
                        throw new IOException("Could not replace artwork or lyrics", ex);
                    }
                });
                if (cover) {
                    String trackKey = MusicLibraryController.key(m);
                    lib.setCustomCoverStamp(trackKey, Math.max(System.currentTimeMillis(), lib.customCoverStamp(trackKey) + 1));
                    invalidatePalette(lib, trackKey);
                } else {
                    LyricsRepository.invalidateCache(lib, m);
                }
                if (done != null) AndroidUtilities.runOnUIThread(done);
            } catch (Exception | OutOfMemoryError failure) {
                if (error != null) AndroidUtilities.runOnUIThread(error);
            }
        });
    }
}
