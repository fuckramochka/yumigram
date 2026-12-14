package org.telegram.ui.music;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import org.telegram.messenger.*;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.BackupImageView;
import java.io.*;
import java.util.concurrent.*;

public final class ArtworkManager {
    static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    public interface Tint { void ready(int color); }

    public static void bind(BackupImageView view, MessageObject song, boolean small, Tint tint) {
        Object token = new Object();
        view.setTag(token);
        view.getImageReceiver().setDelegate(null);
        view.setImageDrawable(null);
        int fallback = Color.HSVToColor(new float[]{Math.abs(song.getMusicTitle().hashCode() % 360), .57f, .76f});
        tint.ready(fallback);
        view.getImageReceiver().setDelegate((receiver, set, thumb, memory) -> {
            Bitmap bitmap = receiver.getBitmap();
            if (bitmap == null || !set) return;
            WORKER.execute(() -> {
                try {
                    Bitmap sample = Bitmap.createScaledBitmap(bitmap, 12, 12, true);
                    int r = 0, g = 0, b = 0;
                    for (int y = 0; y < 12; y++) {
                        for (int x = 0; x < 12; x++) {
                            int pixel = sample.getPixel(x, y);
                            r += Color.red(pixel);
                            g += Color.green(pixel);
                            b += Color.blue(pixel);
                        }
                    }
                    int color = Color.rgb(r / 144, g / 144, b / 144);
                    AndroidUtilities.runOnUIThread(() -> {
                        if (view.getTag() == token) tint.ready(color);
                    });
                } catch (RuntimeException ignored) { /* Image cache released the source. */ }
            });
        });
        MusicLibraryController lib = new MusicLibraryController(song.currentAccount);
        File custom = LyricsRepository.file(lib, song, ".jpg");
        if (lib.prefs.contains("cover/" + MusicLibraryController.key(song))) {
            view.setImage(ImageLocation.getForPath(custom.getAbsolutePath()),
                    (small ? "36_36_" : "420_420_") + lib.prefs.getLong("cover/" + MusicLibraryController.key(song), 0), (Drawable)null, song);
            return;
        }
        AudioInfo info = MediaController.getInstance().getAudioInfo();
        if (info != null && info.getCover() != null && MediaController.getInstance().getPlayingMessageObject() == song) {
            view.setImageBitmap(small && info.getSmallCover() != null ? info.getSmallCover() : info.getCover());
            return;
        }
        TLRPC.Document doc = song.getDocument();
        TLRPC.PhotoSize photo = FileLoader.getClosestPhotoSizeWithSize(doc.thumbs, small ? 80 : 480);
        ImageLocation thumb = ImageLocation.getForDocument(photo, doc);
        String url = song.getArtworkUrl(small);
        ImageLocation remote = url == null ? null : ImageLocation.getForPath(url);
        String filter = small ? "36_36" : "420_420";
        view.setImage(remote == null ? thumb : remote, filter, remote == null ? null : thumb, filter, null, 0, 1, song);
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
                            if (bitmap == null || !bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw new IOException();
                        }
                    } else {
                        String text = LyricsRepository.read(resolver.openInputStream(uri));
                        if (LrcParser.parse(text).isEmpty()) throw new IOException();
                        out.write(text.getBytes("UTF-8"));
                    }
                }
                if (!temp.renameTo(dest)) throw new IOException();
                if (cover) lib.prefs.edit().putLong("cover/" + MusicLibraryController.key(m), System.currentTimeMillis()).apply();
                AndroidUtilities.runOnUIThread(done);
            } catch (Exception e) {
                temp.delete();
                AndroidUtilities.runOnUIThread(error);
            }
        });
    }
}
