package org.telegram.ui.Cells;

import java.util.Random;

public class ProfileDetailCellLayoutTest {
    private static int checks;
    private static void check(boolean condition, String label) {
        ++checks;
        if (!condition) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        check(!ProfileDetailCellLayout.stackLabels(200, 42, 125, 8), "short notes labels share a line");
        check(ProfileDetailCellLayout.stackLabels(160, 42, 125, 8), "long localization stacks at narrow width");
        check(!ProfileDetailCellLayout.stackLabels(175, 42, 125, 8), "exact fit includes 8dp gap");
        check(ProfileDetailCellLayout.stackLabels(174, 42, 125, 8), "one pixel smaller stacks");
        check(ProfileDetailCellLayout.stackLabels(200, Integer.MAX_VALUE, Integer.MAX_VALUE, 8), "avoid integer overflow");
        check(ProfileDetailCellLayout.bodyTop(11, 18, 0, 3, false) == 32, "standard one-line label");
        check(ProfileDetailCellLayout.rowHeight(64, 32, 22, 10) == 64, "normal row unchanged");
        check(ProfileDetailCellLayout.rowHeight(64, 32, 22, 10) == 64, "divider inside design row");
        check(ProfileDetailCellLayout.bodyTop(11, 18, 36, 3, false) == 50, "tall side-by-side label pushes body down");
        check(ProfileDetailCellLayout.trailingTop(11, 18, 3, true) == 32, "stack second label below first");
        check(ProfileDetailCellLayout.bodyTop(11, 18, 36, 3, true) == 71, "stacked long label and body gap");
        check(ProfileDetailCellLayout.rowHeight(64, 71, 180, 10) == 261, "long note not clipped");
        for (float density : new float[]{1f, 1.25f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f}) {
            final int touch = (int) Math.ceil(ProfileDetailCellLayout.ACTION_TOUCH_SIZE_DP * density);
            final int glyph = (int) Math.ceil(ProfileDetailCellLayout.ACTION_GLYPH_SIZE_DP * density);
            final int leading = ProfileDetailCellLayout.actionPaddingLeading(touch, glyph);
            final int trailing = ProfileDetailCellLayout.actionPaddingTrailing(touch, glyph);
            final int glyphTop = (int) Math.ceil(ProfileDetailCellLayout.ACTION_GLYPH_TOP_DP * density);
            final int glyphEnd = (int) Math.ceil(ProfileDetailCellLayout.ACTION_GLYPH_TRAILING_DP * density);
            final int end = ProfileDetailCellLayout.actionViewInset(glyphEnd, trailing);
            final int top = ProfileDetailCellLayout.actionViewInset(glyphTop, leading);
            final int gap = (int) Math.ceil(ProfileDetailCellLayout.ACTION_BODY_GAP_DP * density);
            final int textEnd = ProfileDetailCellLayout.actionTextTrailingInset(touch, end, gap);
            check(touch - leading - trailing == glyph, "exact glyph size across densities");
            check(top + leading == glyphTop, "exact glyph top");
            check(end + trailing == glyphEnd, "exact RTL/LTR visual trailing inset");
            check(textEnd - touch - end == gap, "body avoids full touch target");
            check(textEnd - (int) Math.ceil(6f * density) >= touch + end, "body view itself avoids the touch target");
        }
        Random random = new Random(31);
        for (int i = 0; i < 10000; ++i) {
            int width = random.nextInt(2600);
            int first = random.nextInt(1600);
            int second = random.nextInt(1600);
            int inlineGap = random.nextInt(32);
            boolean stack = ProfileDetailCellLayout.stackLabels(width, first, second, inlineGap);
            check(stack || first + second + inlineGap <= width, "inline horizontal collision");
            int labelHeight = random.nextInt(300);
            int trailingHeight = random.nextInt(300);
            int bodyHeight = random.nextInt(1200);
            int top = random.nextInt(64);
            int gap = random.nextInt(24);
            int bottom = random.nextInt(64);
            int trailingTop = ProfileDetailCellLayout.trailingTop(top, labelHeight, gap, stack);
            int bodyTop = ProfileDetailCellLayout.bodyTop(top, labelHeight, trailingHeight, gap, stack);
            check(bodyTop >= top + labelHeight + gap, "primary above first label");
            check(bodyTop >= trailingTop + trailingHeight + gap, "primary above right label");
            if (stack) check(trailingTop >= top + labelHeight + gap, "stack labels overlap");
            int row = ProfileDetailCellLayout.rowHeight(64, bodyTop, bodyHeight, bottom);
            check(row >= 64 && row >= bodyTop + bodyHeight + bottom, "row clips content");
        }
        System.out.println("ProfileDetailCellLayoutTest: " + checks + " passed");
    }
}
