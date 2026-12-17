package org.telegram.messenger.yumigram.style;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SettingsTextLayoutTest {
    @Test
    public void typicalTitleAndDescriptionKeepThePresetMinimum() {
        SettingsTextLayout fit = SettingsTextLayout.fit(68, 19, 16, 3, 9, 1);
        assertEquals(69, fit.height);
        assertEquals(15, fit.titleTop);
        assertEquals(37, fit.valueTop);
    }

    @Test
    public void largeMeasuredLinesGrowTheCellWithoutOverlapping() {
        SettingsTextLayout fit = SettingsTextLayout.fit(70, 57, 41, 3, 9, 1);
        assertEquals(120, fit.height);
        assertEquals(9, fit.titleTop);
        assertEquals(69, fit.valueTop);
    }

    @Test
    public void hiddenDescriptionUsesNoGapOrHeight() {
        SettingsTextLayout fit = SettingsTextLayout.fit(54, 21, 0, 3, 9, 0);
        assertEquals(54, fit.height);
        assertEquals(16, fit.titleTop);
        assertEquals(37, fit.valueTop);
    }
}
