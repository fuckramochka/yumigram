package org.telegram.ui.music;

/** Integer artwork blur. Android keeps Bitmap ownership, scaling and palette selection. */
final class ArtworkBlur {
    private ArtworkBlur() {}

    static void apply(int[] pixels, int w, int h, int radius, boolean enableRust) {
        if (enableRust && tryNative(pixels, w, h, radius)) return;
        int[] tmp = new int[w * h];
        for (int pass = 0; pass < 3; pass++) {
            blurHorizontal(pixels, tmp, w, h, radius);
            blurVertical(tmp, pixels, w, h, radius);
        }
    }

    /** False leaves the input untouched and selects the original Java implementation. */
    static boolean tryNative(int[] pixels, int w, int h, int radius) {
        if (pixels == null || w != 64 || h != 64 || radius != 6 || pixels.length != 4096) return false;
        try {
            return nativeBlur(pixels, w, h, radius);
        } catch (UnsatisfiedLinkError unavailable) {
            return false;
        }
    }

    static native boolean nativeBlur(int[] pixels, int w, int h, int radius);

    private static void blurHorizontal(int[] in, int[] out, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int p = in[row + Math.max(0, Math.min(w - 1, i))];
                sr += (p >> 16) & 0xff;
                sg += (p >> 8) & 0xff;
                sb += p & 0xff;
            }
            for (int x = 0; x < w; x++) {
                out[row + x] = 0xff000000 | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                int add = in[row + Math.min(w - 1, x + r + 1)];
                int sub = in[row + Math.max(0, x - r)];
                sr += ((add >> 16) & 0xff) - ((sub >> 16) & 0xff);
                sg += ((add >> 8) & 0xff) - ((sub >> 8) & 0xff);
                sb += (add & 0xff) - (sub & 0xff);
            }
        }
    }

    private static void blurVertical(int[] in, int[] out, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int x = 0; x < w; x++) {
            int sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int p = in[Math.max(0, Math.min(h - 1, i)) * w + x];
                sr += (p >> 16) & 0xff;
                sg += (p >> 8) & 0xff;
                sb += p & 0xff;
            }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = 0xff000000 | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                int add = in[Math.min(h - 1, y + r + 1) * w + x];
                int sub = in[Math.max(0, y - r) * w + x];
                sr += ((add >> 16) & 0xff) - ((sub >> 16) & 0xff);
                sg += ((add >> 8) & 0xff) - ((sub >> 8) & 0xff);
                sb += (add & 0xff) - (sub & 0xff);
            }
        }
    }
}
