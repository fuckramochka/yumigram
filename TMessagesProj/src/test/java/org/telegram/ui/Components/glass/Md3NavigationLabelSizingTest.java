package org.telegram.ui.Components.glass;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class Md3NavigationLabelSizingTest {
    @Test
    public void normalLabelsKeepTheirRequestedSize() {
        assertEquals(12.12f, Md3NavigationLabelSizing.fit(12.12f, 11f, 61f, 16, 69, 27), 0f);
    }

    @Test
    public void four320DpDestinationsFitBothWeightsAndEndAboveTheSelectionLine() {
        int slot = (320 - 6 * 2) / 4;
        int labelBottom = (72 - 6 * 2) - 2 - 3 - 2;
        int available = labelBottom - 26;
        float requested = 27.15f;
        float fitted = Md3NavigationLabelSizing.fit(requested, 11f, 130f, 33, slot - 8, available);
        assertTrue(fitted > 12.12f);
        assertTrue(130 * fitted / requested <= slot - 8 + .001f);
        assertTrue(33 * fitted / requested <= available - 1);
        assertTrue(26 + 33 * fitted / requested < (72 - 6 * 2) - 2 - 3);
    }

    @Test
    public void clearanceWinsOverTheFloorWhenNecessaryButNotOverlongLabels() {
        assertEquals(11f, Md3NavigationLabelSizing.fit(27f, 11f, 500f, 32, 69, 27), 0f);
        assertTrue(Md3NavigationLabelSizing.fit(27f, 11f, 100f, 32, 69, 10) < 11f);
    }
}
