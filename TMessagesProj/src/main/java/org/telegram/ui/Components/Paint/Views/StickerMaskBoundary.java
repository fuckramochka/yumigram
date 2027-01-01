package org.telegram.ui.Components.Paint.Views;

import java.util.Arrays;

/** Pure endpoint extraction from the downscaled sticker segmentation mask.
 * Output: horizontal left/right x pairs by row, then vertical top/bottom y
 * pairs by column. -1 denotes absence. The owner still constructs, scales,
 * deduplicates and intersects the exact original Point lists and Paths. */
final class StickerMaskBoundary {
    private static final int MAX_SIDE = 512;
    private static final int NATIVE_MIN_PIXELS = 384 * 384;
    private StickerMaskBoundary() {}

    /** Unsupported shapes select the original owner loop (not a new approximation). */
    static int[] scan(int[] pixels, int w, int h, boolean enableRust) {
        if (pixels == null || w < 2 || h < 2 || w > MAX_SIDE || h > MAX_SIDE || pixels.length != w*h) {
            return null;
        }
        final int[] out = new int[(w+h)*2];
        if (enableRust && pixels.length >= NATIVE_MIN_PIXELS) {
            try {
                if (nativeScan(pixels, w, h, out) && valid(out, w, h)) {
                    return out;
                }
            } catch (UnsatisfiedLinkError unavailable) {
                // Old binaries lack the optional QA capability.
            }
        }
        scanJava(pixels, w, h, out);
        return out;
    }

    private static boolean valid(int[] out, int w, int h) {
        for (int i = 0; i < out.length; i++) {
            int limit = i < h*2 ? w : h;
            if (out[i] < -1 || out[i] >= limit) return false;
        }
        return true;
    }

    /** Independent column states allow both original scans in one row-major pass. */
    static void scanJava(int[] pixels, int w, int h, int[] out) {
        Arrays.fill(out, -1);
        for (int y = 0; y < h; y++) {
            int left = -1, right = -1, row = y*w;
            for (int x = 0; x < w; x++) {
                final int i = row+x, col = 2*h+2*x;
                if (pixels[i] == 0) {
                    // Deliberately preserve the former horizontal scan's
                    // predecessor/successor behavior across row boundaries.
                    if (i > 0 && pixels[i-1] != 0) right = x;
                    if (left < 0 && i+1 < pixels.length && pixels[i+1] != 0) left = x;
                    if (y > 0 && pixels[i-w] != 0) out[col+1] = y;
                    if (out[col] < 0 && y+1 < h && pixels[i+w] != 0) out[col] = y;
                } else {
                    if (x == 0) left = 0;
                    if (x == w-1) right = w-1;
                    if (y == 0) out[col] = 0;
                    if (y == h-1) out[col+1] = h-1;
                }
            }
            out[y*2] = left;
            out[y*2+1] = right;
        }
    }

    static native boolean nativeScan(int[] pixels, int w, int h, int[] out);
}
