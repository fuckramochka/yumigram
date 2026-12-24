package org.telegram.ui;

/** Contrast floor for white ink on the optional peer-coloured Profile V2 cards. */
final class ProfileV2CardContrast {
    private static final double MAX_SURFACE_LUMINANCE = .14;
    private static final double MIN_TEXT_CONTRAST = 4.5;
    private static final double ROUNDING_MARGIN = .006;
    private static final double[] LINEAR_CHANNEL = new double[256];

    static {
        for (int i = 0; i < LINEAR_CHANNEL.length; i++) {
            double channel = i / 255d;
            LINEAR_CHANNEL[i] = channel <= .04045
                    ? channel / 12.92 : Math.pow((channel + .055) / 1.055, 2.4);
        }
    }

    private ProfileV2CardContrast() {}

    static double luminance(int color) {
        return .2126 * LINEAR_CHANNEL[(color >>> 16) & 255]
                + .7152 * LINEAR_CHANNEL[(color >>> 8) & 255]
                + .0722 * LINEAR_CHANNEL[color & 255];
    }

    static double contrast(int a, int b) {
        double x = luminance(a);
        double y = luminance(b);
        return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
    }

    /** Leave a readable tint alone; otherwise reduce brightness without changing its hue. */
    static int surfaceForWhiteInk(int surface) {
        if (luminance(surface) <= MAX_SURFACE_LUMINANCE) {
            return surface;
        }
        int lo = 0, hi = 255;
        while (lo < hi) {
            int scale = (lo + hi + 1) / 2;
            if (luminance(mix(surface, 0xff000000, 255 - scale)) <= MAX_SURFACE_LUMINANCE) {
                lo = scale;
            } else {
                hi = scale - 1;
            }
        }
        return mix(surface, 0xff000000, 255 - lo);
    }

    /** The label has to be readable at both gradient endpoints, not just at the edge tint. */
    static int labelForSurfaces(int preferred, int topSurface, int edgeSurface) {
        double brightest = Math.max(luminance(topSurface), luminance(edgeSurface)) + ROUNDING_MARGIN;
        double target = MIN_TEXT_CONTRAST * (brightest + .05) - .05;
        if (luminance(preferred) >= target) {
            return preferred;
        }
        int lo = 0, hi = 255;
        while (lo < hi) {
            int white = (lo + hi) / 2;
            if (luminance(mix(preferred, 0xffffffff, white)) >= target) {
                hi = white;
            } else {
                lo = white + 1;
            }
        }
        return mix(preferred, 0xffffffff, lo);
    }

    static int mix(int a, int b, int amount) {
        int inverse = 255 - amount;
        int r = (((a >>> 16) & 255) * inverse + ((b >>> 16) & 255) * amount + 127) / 255;
        int g = (((a >>> 8) & 255) * inverse + ((b >>> 8) & 255) * amount + 127) / 255;
        int bl = ((a & 255) * inverse + (b & 255) * amount + 127) / 255;
        return 0xff000000 | r << 16 | g << 8 | bl;
    }
}
