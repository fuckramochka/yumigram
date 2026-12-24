package org.telegram.messenger.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.telegram.messenger.LocaleController;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Business.ProfileLocationCell;

@RunWith(AndroidJUnit4.class)
public class ProfileV2LocationCellTest {
    private static void layout(ProfileLocationCell cell, int width) {
        cell.measure(View.MeasureSpec.makeMeasureSpec(dp(width), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        cell.layout(0, 0, cell.getMeasuredWidth(), cell.getMeasuredHeight());
    }

    @Test
    public void noMapUsesFullWidthAndLabelFirstInRetainedRtlHolder() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            final boolean rtlBefore = LocaleController.isRTL;
            try {
                LocaleController.isRTL = false;
                final ProfileLocationCell cell = new ProfileLocationCell(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(), null);
                cell.setProfileV2Layout();
                final String text = "Synthetic Street address for layout testing, apartment 123, "
                        + "sample town with a deliberately long name";
                for (boolean emptyPoint : new boolean[]{false, true}) {
                    TLRPC.TL_businessLocation location = new TLRPC.TL_businessLocation();
                    location.address = text;
                    if (emptyPoint) location.geo_point = new TLRPC.TL_geoPointEmpty();
                    // No valid coordinate is ever provided; no map request is needed.
                    cell.set(location, true);
                    for (boolean rtl : new boolean[]{false, true, false}) {
                        LocaleController.isRTL = rtl;
                        for (int width : new int[]{208, 288}) {
                            layout(cell, width);
                            TextView label = (TextView) cell.getChildAt(0);
                            TextView value = (TextView) cell.getChildAt(1);
                            assertEquals(text, value.getText().toString());
                            assertTrue(value.getTop() > label.getBottom());
                            assertEquals(dp(16), value.getLeft());
                            assertEquals(cell.getWidth() - dp(16), value.getRight());
                            assertTrue(value.getLineCount() > 1);
                            assertEquals(text.length(), value.getLayout().getLineEnd(value.getLineCount() - 1));
                            assertEquals(0, cell.getPaddingBottom());
                            assertTrue(cell.getHeight() >= value.getBottom() + dp(10));
                        }
                    }
                }
                cell.set(null, false);
                layout(cell, 288);
                assertEquals("", ((TextView) cell.getChildAt(1)).getText().toString());
                final ProfileLocationCell legacy = new ProfileLocationCell(cell.getContext(), null);
                TLRPC.TL_businessLocation noMap = new TLRPC.TL_businessLocation();
                noMap.address = text;
                legacy.set(noMap, true);
                layout(legacy, 288);
                TextView address = (TextView) legacy.getChildAt(0);
                assertEquals(text, address.getText().toString());
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) address.getLayoutParams();
                assertEquals(dp(70), params.rightMargin);
                assertEquals(1, legacy.getPaddingBottom());
            } finally {
                LocaleController.isRTL = rtlBefore;
            }
        });
    }
}
