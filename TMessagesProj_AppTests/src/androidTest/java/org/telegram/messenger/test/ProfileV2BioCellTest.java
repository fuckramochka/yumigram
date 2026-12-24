package org.telegram.messenger.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.text.StaticLayout;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.reflect.Field;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Cells.AboutLinkCell;

@RunWith(AndroidJUnit4.class)
public class ProfileV2BioCellTest {
    private static void layout(AboutLinkCell cell, int widthDp) {
        cell.measure(View.MeasureSpec.makeMeasureSpec(dp(widthDp), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        cell.layout(0, 0, cell.getMeasuredWidth(), cell.getMeasuredHeight());
    }

    private static View more(AboutLinkCell cell) {
        return ((ViewGroup) cell.getChildAt(2)).getChildAt(0);
    }

    private static void assertCanvasBalanced(AboutLinkCell cell) {
        Bitmap bitmap = Bitmap.createBitmap(cell.getWidth(), cell.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            int initial = canvas.getSaveCount();
            cell.draw(canvas);
            assertEquals(initial, canvas.getSaveCount());
        } finally {
            bitmap.recycle();
        }
    }

    @Test
    public void bioFourLinesFullLongBioRevealsAndRecycles() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean originalRtl = LocaleController.isRTL;
            try {
                for (boolean rtl : new boolean[]{false,true}) {
                    LocaleController.isRTL = rtl;
                    AboutLinkCell cell = new AboutLinkCell(
                            InstrumentationRegistry.getInstrumentation().getTargetContext(), null);
                    cell.setProfileV2Layout(false, 0, 0);
                    String four = rtl ? "ألف\nباء\nجيم\nدال" : "one\ntwo\nthree\nfour";
                    String five = four + (rtl ? "\nهاء\nواو" : "\nfive\nsix");
                    cell.setTextAndValue(four, "Bio", false);
                    layout(cell, 360);
                    assertEquals(View.GONE, more(cell).getVisibility());
                    int fourHeight = cell.getMeasuredHeight();
                    assertFalse(cell.onClick());

                    cell.setTextAndValue(five, "Bio", false);
                    layout(cell, 360);
                    assertEquals(View.VISIBLE, more(cell).getVisibility());
                    View moreBox = cell.getChildAt(2);
                    if (rtl) {
                        assertEquals(dp(16), moreBox.getLeft());
                    } else {
                        assertEquals(cell.getWidth() - dp(16), moreBox.getRight());
                    }
                    int collapsed = cell.getMeasuredHeight();
                    assertCanvasBalanced(cell);

                    cell.updateCollapse(true, false);
                    layout(cell, 360);
                    assertEquals(View.GONE, more(cell).getVisibility());
                    assertTrue(cell.getMeasuredHeight() > collapsed);
                    assertTrue(cell.getMeasuredHeight() > fourHeight);
                    assertCanvasBalanced(cell);

                    cell.updateCollapse(false, false);
                    layout(cell, 360);
                    assertEquals(collapsed, cell.getMeasuredHeight());
                    assertEquals(View.VISIBLE, more(cell).getVisibility());

                    // Recycled holder must not carry previous expanded state to new text.
                    cell.updateCollapse(true, false);
                    cell.setTextAndValue(four, null, false);
                    layout(cell, 240);
                    assertEquals(View.GONE, more(cell).getVisibility());
                    assertTrue(cell.getMeasuredHeight() < fourHeight);
                    assertCanvasBalanced(cell);
                }
            } finally {
                LocaleController.isRTL = originalRtl;
            }
        });
    }

    @Test
    public void narrowLongBioAndLocalizedLabelKeepAllLinesAfterExpansion() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            AboutLinkCell cell = new AboutLinkCell(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), null);
            cell.setProfileV2Layout(false, 0, 0);
            String bio = "A long biography should not have a More label on top of its third line. "
                    + "Narrow screens keep the original line breaks and the full bio becomes available "
                    + "as soon as the card expands. This content contains enough lines.";
            cell.setTextAndValue(bio, "Lange Profilbeschreibung für schmale Bildschirme", false);
            layout(cell, 240);
            int collapsed = cell.getMeasuredHeight();
            assertEquals(View.VISIBLE, more(cell).getVisibility());
            assertCanvasBalanced(cell);
            cell.updateCollapse(true, false);
            layout(cell, 240);
            assertTrue(cell.getMeasuredHeight() > collapsed);
            int narrowExpanded = cell.getMeasuredHeight();
            layout(cell, 420);
            assertTrue(cell.getMeasuredHeight() < narrowExpanded);
            cell.setMoreButtonDisabled(true);
            assertEquals(View.GONE, more(cell).getVisibility());
            layout(cell, 240);
            assertEquals(narrowExpanded, cell.getMeasuredHeight());
        });
    }
    private static StaticLayout renderedBioLayout(AboutLinkCell cell) {
        try {
            Field field = AboutLinkCell.class.getDeclaredField("textLayout");
            field.setAccessible(true);
            return (StaticLayout) field.get(cell);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void retainedBioRebuildsAlignmentAndLocalizedMoreLabelWithoutNewHolder() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                for (boolean colored : new boolean[]{false,true}) {
                    LocaleController.isRTL = false;
                    AboutLinkCell cell = new AboutLinkCell(
                            InstrumentationRegistry.getInstrumentation().getTargetContext(), null);
                    cell.setProfileV2Layout(colored, 0xffbbbbbb, 0xff223344);
                    cell.setTextAndValue("First\nSecond\nThird\nFourth\nFifth\nSixth", "Bio", false);
                    layout(cell, 360);
                    StaticLayout previousLayout = renderedBioLayout(cell);
                    TextView label = (TextView) ((ViewGroup) cell.getChildAt(1)).getChildAt(0);
                    TextView moreLabel = (TextView) more(cell);
                    // Simulate a retained text node with a previously localized label.
                    moreLabel.setText("stale locale");
                    for (boolean rtl : new boolean[]{true,false}) {
                        LocaleController.isRTL = rtl;
                        cell.setProfileV2Layout(colored, 0xffbbbbbb, 0xff223344);
                        layout(cell, 360);
                        StaticLayout refreshed = renderedBioLayout(cell);
                        assertTrue(refreshed != previousLayout);
                        previousLayout = refreshed;
                        assertEquals(rtl ? Gravity.RIGHT : Gravity.LEFT,
                                label.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
                        assertEquals(LocaleController.getString(R.string.DescriptionMore), moreLabel.getText().toString());
                        View moreBox = cell.getChildAt(2);
                        assertEquals(View.VISIBLE, moreLabel.getVisibility());
                        if (rtl) {
                            assertEquals(dp(16), moreBox.getLeft());
                            assertTrue(Math.abs(refreshed.getLineRight(0) - refreshed.getWidth()) <= dp(2));
                        } else {
                            assertEquals(cell.getWidth() - dp(16), moreBox.getRight());
                            assertTrue(Math.abs(refreshed.getLineLeft(0)) <= dp(2));
                        }
                        assertCanvasBalanced(cell);
                    }
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }


    @Test
    public void pageExpansionKeepsLiveAndSyntheticBioHeightAcrossResizeAndReuse() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            final String bio = "A long biography should continue to occupy the same height in the " +
                    "visible row and the fresh measurement holder after a width change. " +
                    "Here are more words for narrow or wide displays.";
            AboutLinkCell live = new AboutLinkCell(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), null);
            live.setProfileV2Layout(false, 0, 0);
            live.setTextAndValue(bio, "Bio", false);
            final int[] expanded = {0};
            final Object adapter = new Object();
            live.setProfileV2Expansion(bio, adapter, 0, 1, 2, false, false, () -> expanded[0]++);
            layout(live, 240);
            int collapsedHeight = live.getMeasuredHeight();
            live.updateCollapse(true, false);
            layout(live, 240);
            assertEquals(1, expanded[0]);
            assertTrue(live.getMeasuredHeight() > collapsedHeight);
            for (int width : new int[]{240, 600, 360, 240}) {
                layout(live, width);
                AboutLinkCell synthetic = new AboutLinkCell(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(), null);
                synthetic.setProfileV2Layout(false, 0, 0);
                synthetic.setTextAndValue(bio, "Bio", false);
                synthetic.setProfileV2Expansion(bio, adapter, 0, 1, 2, false, true, () -> expanded[0]++);
                layout(synthetic, width);
                assertEquals(live.getMeasuredHeight(), synthetic.getMeasuredHeight());
                assertEquals(View.GONE, more(live).getVisibility());
                assertEquals(View.GONE, more(synthetic).getVisibility());
            }
            assertEquals(1, expanded[0]); // programmatic rebind never notifies a second time
            String replacement = new String(bio);
            live.setTextAndValue(replacement, "Bio", false);
            live.setProfileV2Expansion(replacement, adapter, 0, 1, 2, false, false, null);
            layout(live, 240);
            assertEquals(collapsedHeight, live.getMeasuredHeight());
            assertEquals(View.VISIBLE, more(live).getVisibility());
        });
    }
}
