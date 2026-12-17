package org.telegram.ui.music;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Bounded cover decoding and same-directory staged artwork/lyrics replacement. */
final class ArtworkImport {
    static final int MAX_EDGE = 1536;

    interface Encode {
        void write(FileOutputStream out) throws IOException;
    }

    interface Replace {
        void replace(File temp, File dest) throws IOException;
    }

    private ArtworkImport() {}

    static int sampleSize(int width, int height) throws IOException {
        if (width < 1 || height < 1 || width > 65536 || height > 65536
                || (long) width * height > 256_000_000L) {
            throw new IOException("Unsupported artwork bounds");
        }
        int sample = 1;
        int largest = Math.max(width, height);
        while ((largest + (long) sample - 1) / sample > MAX_EDGE) sample *= 2;
        return sample;
    }

    /** Row-major image transform (Android Matrix automatically handles the output translation). */
    static float[] orientationMatrix(int orientation) {
        return switch (orientation) {
            case 2 -> new float[]{-1, 0, 0, 0, 1, 0, 0, 0, 1};  // mirror horizontal
            case 3 -> new float[]{-1, 0, 0, 0, -1, 0, 0, 0, 1}; // rotate 180
            case 4 -> new float[]{1, 0, 0, 0, -1, 0, 0, 0, 1};  // mirror vertical
            case 5 -> new float[]{0, 1, 0, 1, 0, 0, 0, 0, 1};   // transpose
            case 6 -> new float[]{0, -1, 0, 1, 0, 0, 0, 0, 1};  // rotate 90 clockwise
            case 7 -> new float[]{0, -1, 0, -1, 0, 0, 0, 0, 1}; // transverse
            case 8 -> new float[]{0, 1, 0, -1, 0, 0, 0, 0, 1};  // rotate 270 clockwise
            default -> null;
        };
    }

    static void write(File dest, Encode encode, Replace replace) throws IOException {
        File staged = File.createTempFile("yumi-artwork-", ".tmp", dest.getParentFile());
        try {
            try (FileOutputStream out = new FileOutputStream(staged)) {
                encode.write(out);
                out.getFD().sync();
            }
            // The Android adapter uses POSIX rename: the destination is never
            // removed first, and an incomplete input cannot replace it.
            replace.replace(staged, dest);
        } finally {
            if (staged.exists()) staged.delete();
        }
    }
}
