package org.telegram.messenger.yumigram.style;

import org.junit.Test;

import static org.junit.Assert.*;

public class InterfaceStyleSelectionTest {
    @Test
    public void allFourCarouselCardsDistinguishActiveStagedAndOnlyPreviewed() {
        for (InterfaceStyle active : InterfaceStyle.values()) {
            for (InterfaceStyle draft : InterfaceStyle.values()) {
                InterfaceStyleSelection picker = new InterfaceStyleSelection();
                assertEquals(active, picker.selected(active));
                assertEquals(active != draft, picker.stage(draft, active));
                assertEquals(draft, picker.selected(active));
                for (InterfaceStyle card : InterfaceStyle.values()) {
                    InterfaceStyleSelection.Status expected = card == active
                            ? InterfaceStyleSelection.Status.ACTIVE
                            : card == draft ? InterfaceStyleSelection.Status.AWAITING_APPLY
                            : InterfaceStyleSelection.Status.PREVIEW;
                    assertEquals(expected, picker.status(card, active));
                }
                assertFalse("Retapping a radio must not rebuild the carousel", picker.stage(draft, active));
                assertEquals(active == draft ? null : draft, picker.takeForApply(active));
                assertNull(picker.takeForApply(active));
            }
        }
    }

    @Test
    public void closingAStudioPreviewLeavesThePriorSelectionIntact() {
        InterfaceStyle active = InterfaceStyle.YUMI;
        InterfaceStyleSelection picker = new InterfaceStyleSelection();
        picker.stage(InterfaceStyle.MD3_PIXEL, active);

        // Opening the Glass studio reads the status; cancel/system Back just dismisses that sheet.
        assertEquals(InterfaceStyleSelection.Status.PREVIEW, picker.status(InterfaceStyle.LIQUID_GLASS_IOS, active));
        assertEquals(InterfaceStyle.MD3_PIXEL, picker.selected(active));
        assertEquals(InterfaceStyleSelection.Status.ACTIVE, picker.status(active, active));
    }

    @Test
    public void discardingTheDraftOrLeavingSettingsDoesNotChangeTheActiveStyle() {
        InterfaceStyle active = InterfaceStyle.STANDARD_TELEGRAM;
        InterfaceStyleSelection picker = new InterfaceStyleSelection();
        picker.stage(InterfaceStyle.YUMI, active);
        assertTrue(picker.discard());
        assertFalse(picker.discard());
        assertEquals(active, picker.selected(active));
        assertNull(picker.takeForApply(active));

        picker.stage(InterfaceStyle.MD3_PIXEL, active);
        assertTrue(picker.stage(active, active));
        assertEquals(active, picker.selected(active));
        assertNull(picker.takeForApply(active));
    }

    @Test
    public void applyingDoesNotRecommitAStyleThatBecameActiveOutsideThePicker() {
        InterfaceStyleSelection picker = new InterfaceStyleSelection();
        picker.stage(InterfaceStyle.LIQUID_GLASS_IOS, InterfaceStyle.YUMI);
        assertNull(picker.takeForApply(InterfaceStyle.LIQUID_GLASS_IOS));
    }
}
