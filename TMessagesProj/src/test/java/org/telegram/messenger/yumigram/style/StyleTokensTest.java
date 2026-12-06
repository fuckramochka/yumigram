package org.telegram.messenger.yumigram.style;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Pure-Java checks: no Android runtime is needed for tokens or style lookup. */
public class StyleTokensTest {

    @Test
    public void styleKeysRoundTrip() {
        for (InterfaceStyle style : InterfaceStyle.values()) {
            assertSame(style, InterfaceStyle.fromKey(style.key, InterfaceStyle.YUMI));
        }
        assertSame(InterfaceStyle.YUMI, InterfaceStyle.fromKey(null, InterfaceStyle.YUMI));
        assertSame(InterfaceStyle.YUMI, InterfaceStyle.fromKey("unknown", InterfaceStyle.YUMI));
    }

    @Test
    public void yumiHasItsOwnLayoutAndStandardKeepsTelegramMetrics() {
        StyleSpec standard = StyleSpec.of(InterfaceStyle.STANDARD_TELEGRAM);
        assertEquals(1f, standard.shapes.sizeScale, 0f);
        assertEquals(17, standard.shapes.bubbleRadius);
        assertEquals(5, standard.shapes.bubbleNearRadius);
        assertEquals(12, standard.shapes.sectionPadding);
        assertEquals(16, standard.shapes.sectionRadius);
        assertFalse(standard.layout.spacesEnabled);
        assertEquals(44, standard.composer.minimumInputHeight);
        assertEquals(70, standard.chatList.withDensity(UiVariantProfile.Density.COMFORTABLE).rowHeight);

        StyleSpec yumi = StyleSpec.of(InterfaceStyle.YUMI);
        assertEquals(1f, yumi.shapes.sizeScale, 0f);
        assertEquals(18, yumi.shapes.bubbleRadius);
        assertEquals(5, yumi.shapes.bubbleNearRadius);
        assertEquals(14, yumi.shapes.sectionPadding);
        assertTrue(yumi.layout.spacesEnabled);
        assertEquals(InterfaceLayout.Navigation.YUMI_DOCK, yumi.layout.navigation);
        assertEquals(48, yumi.composer.minimumInputHeight);
        assertFalse(yumi.material.glassEnabled);
        assertFalse(yumi.material.blurEnabled);
    }

    @Test
    public void md3AndGlassHaveDistinctGeometryAndMaterials() {
        StyleSpec md3 = StyleSpec.of(InterfaceStyle.MD3_PIXEL);
        assertEquals(1f, md3.shapes.sizeScale, 0f);
        assertTrue(md3.shapes.bubbleRadius > 17);
        assertEquals(0.5f, md3.shapes.avatarCornerFraction, 0f);
        assertEquals(13, md3.shapes.avatarRadius(26));
        assertFalse(md3.material.glassEnabled);
        assertEquals(48, md3.composer.minimumInputHeight);

        StyleSpec glass = StyleSpec.of(InterfaceStyle.LIQUID_GLASS_IOS);
        assertEquals(1f, glass.shapes.sizeScale, 0f);
        assertTrue(glass.material.glassEnabled);
        assertTrue(glass.material.blurEnabled);
        assertEquals(1f, glass.shapes.avatarCornerFraction, 0f);
        assertEquals(52, glass.composer.minimumInputHeight);
    }

    @Test
    public void motionScalesDurations() {
        assertEquals(100L, MotionTokens.telegram().duration(100));
        assertEquals(120L, MotionTokens.md3().duration(100));
        assertEquals(110L, MotionTokens.glass().duration(100));
    }
}
