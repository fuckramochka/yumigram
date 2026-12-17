package org.telegram.ui;

import org.junit.Test;

import static org.junit.Assert.*;

public class ProfilePhotoLegibilityTest {
    private static double linear(double c) {
        c /= 255;
        return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
    }

    private static double luminance(double[] rgb) {
        return .2126 * linear(rgb[0]) + .7152 * linear(rgb[1]) + .0722 * linear(rgb[2]);
    }

    private static double contrast(int rgb, int scrimAlpha, int inkAlpha) {
        double[] background = new double[3], foreground = new double[3];
        for (int i = 0; i < 3; i++) {
            int photo = (rgb >> (16 - i * 8)) & 255;
            background[i] = Math.round(photo * (255 - scrimAlpha) / 255.0);
            foreground[i] = Math.round((255 * inkAlpha + background[i] * (255 - inkAlpha)) / 255.0);
        }
        return (luminance(foreground) + .05) / (luminance(background) + .05);
    }

    @Test
    public void whitePhotoClearsAAForBothExpandedTextColors() {
        // Even the bottom overlay's full nominal opacity is not sufficient on white.
        assertTrue(contrast(0xffffff, 0x42, 0xb3) < 2.0);
        assertEquals(8.45, contrast(0xffffff, ProfilePhotoLegibility.alpha(1), 255), .02);
        assertEquals(5.16, contrast(0xffffff, ProfilePhotoLegibility.alpha(1), 0xb3), .02);
    }

    @Test
    public void blackAndMixedPhotoPixelsAreLegibleWithoutSamplingTheImage() {
        int[] checker = {0, 0xffffff, 0xff0000, 0x00ff00, 0x0000ff, 0xffff00, 0xabc5d2};
        for (int rgb : checker) {
            assertTrue(contrast(rgb, ProfilePhotoLegibility.alpha(1), 0xb3) >= 4.5);
        }
        assertTrue(contrast(0, ProfilePhotoLegibility.alpha(1), 0xb3) > 9);
    }

    @Test
    public void featherBeginsOutsideAllFourPaddedTextCorners() {
        double corner = Math.hypot(1 / ProfilePhotoLegibility.RADIUS_X_SCALE, 1 / ProfilePhotoLegibility.RADIUS_Y_SCALE);
        assertTrue(corner < ProfilePhotoLegibility.CORE_STOP);
    }

    @Test
    public void collapseStartsTransparentAndFadeIsBounded() {
        assertEquals(0, ProfilePhotoLegibility.alpha(0));
        assertEquals(0, ProfilePhotoLegibility.alpha(.55f));
        int previous = 0;
        for (int i = 0; i <= 100; i++) {
            int alpha = ProfilePhotoLegibility.alpha(i / 100f);
            assertTrue(alpha >= previous && alpha <= ProfilePhotoLegibility.CORE_ALPHA);
            previous = alpha;
        }
        assertEquals(ProfilePhotoLegibility.CORE_ALPHA, ProfilePhotoLegibility.alpha(1));
    }
}
