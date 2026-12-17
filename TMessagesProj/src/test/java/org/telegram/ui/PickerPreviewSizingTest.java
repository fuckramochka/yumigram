package org.telegram.ui;

import org.junit.Test;

import static org.junit.Assert.*;

public class PickerPreviewSizingTest {
    @Test
    public void normalCaptionAndStatusRemainInOneRow() {
        assertFalse(PickerPreviewSizing.stackStatus(190, 121, 82, 4));
        assertFalse(PickerPreviewSizing.stackStatus(190, 70, 102, 4));
    }

    @Test
    public void aWideDevelopmentChipDoesNotLeaveA40DpStatusColumn() {
        assertTrue(PickerPreviewSizing.stackStatus(190, 224, 146, 4));
        assertTrue(PickerPreviewSizing.stackStatus(190, 169, 161, 4));
    }

    @Test
    public void aShortCaptionMayUseACompactColumnSoLongAsItFits() {
        assertFalse(PickerPreviewSizing.stackStatus(190, 32, 154, 4));
        assertTrue(PickerPreviewSizing.stackStatus(190, 33, 154, 4));
    }
}
