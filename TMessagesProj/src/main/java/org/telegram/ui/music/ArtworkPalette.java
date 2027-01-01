package org.telegram.ui.music;

import android.graphics.*;
import androidx.core.graphics.ColorUtils;
import androidx.palette.graphics.Palette;
import org.telegram.messenger.BuildConfig;

/** Multi-color palette and saturated, Gaussian-approximated blurred backdrop extracted from artwork. */
final class ArtworkPalette {
    final int primary;
    final int secondary;
    final int accent;
    final int glow;
    final int highlightText;
    final Bitmap blurredBackdrop;

    ArtworkPalette(int primary, int secondary, int accent, int glow, int highlightText, Bitmap blurredBackdrop) {
        this.primary = primary;
        this.secondary = secondary;
        this.accent = accent;
        this.glow = glow;
        this.highlightText = highlightText;
        this.blurredBackdrop = blurredBackdrop;
    }

    static ArtworkPalette fallback(String title) {
        int hash = title == null ? 0 : title.hashCode();
        float hue = Math.abs(hash % 360);
        int primary = Color.HSVToColor(new float[]{hue, 0.58f, 0.66f});
        int secondary = Color.HSVToColor(new float[]{(hue + 38f) % 360f, 0.54f, 0.48f});
        int accent = Color.HSVToColor(new float[]{(hue + 16f) % 360f, 0.72f, 0.86f});
        int glow = Color.HSVToColor(new float[]{(hue + 324f) % 360f, 0.62f, 0.74f});
        int highlight = ColorUtils.blendARGB(accent, Color.WHITE, 0.56f);
        return new ArtworkPalette(primary, secondary, accent, glow, highlight, null);
    }

    static ArtworkPalette fromBitmap(Bitmap source, String fallbackTitle) {
        if (source == null || source.isRecycled() || source.getWidth() <= 0 || source.getHeight() <= 0) {
            return fallback(fallbackTitle);
        }
        Bitmap small = null;
        Bitmap saturated = null;
        try {
            small = Bitmap.createScaledBitmap(source, 64, 64, true);
            Palette palette = Palette.from(small)
                    .maximumColorCount(16)
                    .resizeBitmapArea(64 * 64)
                    .generate();

            ArtworkPalette fb = fallback(fallbackTitle);
            int dominant = palette.getDominantColor(fb.primary);
            int vibrant = palette.getVibrantColor(dominant);
            int darkVibrant = palette.getDarkVibrantColor(ColorUtils.blendARGB(dominant, Color.BLACK, 0.34f));
            int lightVibrant = palette.getLightVibrantColor(vibrant);
            int muted = palette.getMutedColor(darkVibrant);

            int primary = boostSaturation(dominant, 1.24f, 0.22f, 0.64f);
            int secondary = boostSaturation(muted == dominant ? darkVibrant : muted, 1.20f, 0.16f, 0.54f);
            int accent = boostSaturation(vibrant, 1.32f, 0.32f, 0.72f);
            int glow = boostSaturation(lightVibrant, 1.26f, 0.38f, 0.76f);
            int highlight = ColorUtils.blendARGB(accent, Color.WHITE, 0.58f);

            // Apply 1.55x saturation boost (matching YumiMusic.html saturate(1.6)) before 3-pass Gaussian box blur
            saturated = applySaturation(small, 1.55f);
            Bitmap blurred = fastGaussianBlur(saturated, 6);
            return new ArtworkPalette(primary, secondary, accent, glow, highlight, blurred);
        } catch (RuntimeException e) {
            return fallback(fallbackTitle);
        } finally {
            if (saturated != null && !saturated.isRecycled()) saturated.recycle();
            if (small != null && small != source && !small.isRecycled()) small.recycle();
        }
    }

    private static Bitmap applySaturation(Bitmap src, float sat) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(sat);
        paint.setColorFilter(new ColorMatrixColorFilter(cm));
        canvas.drawBitmap(src, 0, 0, paint);
        return out;
    }

    private static int boostSaturation(int color, float factor, float minL, float maxL) {
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(color, hsl);
        hsl[1] = Math.min(0.92f, Math.max(0.28f, hsl[1] * factor));
        hsl[2] = Math.min(maxL, Math.max(minL, hsl[2]));
        return ColorUtils.HSLToColor(hsl);
    }

    /** 3-pass separable box blur closely approximating true Gaussian blur (<1.5ms off UI thread). */
    private static Bitmap fastGaussianBlur(Bitmap src, int radius) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] in = new int[w * h];
        src.getPixels(in, 0, w, 0, 0, w, h);
        ArtworkBlur.apply(in, w, h, radius, BuildConfig.YUMI_CORE_QA_EXPERIMENT);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(in, 0, w, 0, 0, w, h);
        return out;
    }

}
