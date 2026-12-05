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
    public void yumiAndStandardAreNoOps() {
        for (InterfaceStyle style : new InterfaceStyle[] { InterfaceStyle.YUMI, InterfaceStyle.STANDARD_TELEGRAM }) {
            StyleSpec spec = StyleSpec.of(style);
            assertEquals(1f, spec.shapes.sizeScale, 0f);
            assertEquals(17, spec.shapes.bubbleRadius);
            assertEquals(12, spec.shapes.sectionPadding);
            assertEquals(16, spec.shapes.sectionRadius);
            assertEquals(1f, spec.shapes.avatarCornerFraction, 0f);
            assertEquals(26, spec.shapes.avatarRadius(26));
            assertFalse(spec.material.glassEnabled);
            assertFalse(spec.material.blurEnabled);
        }
    }

    @Test
    public void md3AndGlassChangeGeometryOnly() {
        StyleSpec md3 = StyleSpec.of(InterfaceStyle.MD3_PIXEL);
        assertTrue(md3.shapes.sizeScale > 1f);
        assertTrue(md3.shapes.bubbleRadius > 17);
        assertEquals(0.5f, md3.shapes.avatarCornerFraction, 0f);
        assertEquals(13, md3.shapes.avatarRadius(26));
        assertFalse(md3.material.glassEnabled);

        StyleSpec glass = StyleSpec.of(InterfaceStyle.LIQUID_GLASS_IOS);
        assertTrue(glass.shapes.sizeScale > 1f);
        assertTrue(glass.material.glassEnabled);
        assertTrue(glass.material.blurEnabled);
        assertEquals(1f, glass.shapes.avatarCornerFraction, 0f);
    }

    @Test
    public void motionScalesDurations() {
        assertEquals(100L, MotionTokens.telegram().duration(100));
        assertEquals(120L, MotionTokens.md3().duration(100));
        assertEquals(110L, MotionTokens.glass().duration(100));
    }
}
