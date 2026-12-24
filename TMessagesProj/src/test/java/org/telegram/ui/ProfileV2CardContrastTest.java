package org.telegram.ui;

import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileV2CardContrastTest {
    @Test
    public void keepsReadableColorsIntactAndDarkensLightPeerColors() {
        int dark = 0xff283748;
        assertEquals(dark, ProfileV2CardContrast.surfaceForWhiteInk(dark));
        int[] light = {0xffffffff, 0xffffdebe, 0xffecff8f, 0xff17ffb7, 0xff7fd8fb};
        for (int color : light) {
            int surface = ProfileV2CardContrast.surfaceForWhiteInk(color);
            assertTrue(ProfileV2CardContrast.contrast(0xffffffff, surface) >= 5.0);
            assertTrue(surface != color);
        }
    }

    @Test
    public void mutedLabelsStayReadableAcrossPeerCardGradient() {
        int[] peerColors = {0xff000000, 0xff283748, 0xff766141, 0xffffffff,
                0xffffdebe, 0xffecff8f, 0xff17ffb7, 0xff7fd8fb, 0xff885aff};
        for (int a : peerColors) {
            for (int b : peerColors) {
                int top = ProfileV2CardContrast.surfaceForWhiteInk(a);
                int edge = ProfileV2CardContrast.surfaceForWhiteInk(b);
                int label = ProfileV2CardContrast.labelForSurfaces(0xff8b96a8, top, edge);
                for (int i = 0; i <= 255; i += 5) {
                    int background = ProfileV2CardContrast.mix(top, edge, i);
                    assertTrue(ProfileV2CardContrast.contrast(label, background) >= 4.5);
                    assertTrue(ProfileV2CardContrast.contrast(0xffffffff, background) >= 5.0);
                }
            }
        }
    }

    @Test
    public void preservesAlreadyReadableMutedLabel() {
        final int preferred = 0xffbabdca;
        assertEquals(preferred, ProfileV2CardContrast.labelForSurfaces(preferred, 0xff242428, 0xff393740));
    }
}
