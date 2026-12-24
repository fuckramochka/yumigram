package org.telegram.messenger.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Cells.ProfileV2ActionCell;
import org.telegram.ui.Cells.TextCell;

@RunWith(AndroidJUnit4.class)
public class ProfileV2ActionCellTest {
    private static Context contextWithFontScale(float scale) {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.fontScale = scale;
        return context.createConfigurationContext(config);
    }

    private static void layout(TextCell cell, int widthDp) {
        cell.measure(View.MeasureSpec.makeMeasureSpec(dp(widthDp), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        cell.layout(0, 0, cell.getMeasuredWidth(), cell.getMeasuredHeight());
    }

    @Test
    public void defaultSingleLineActionUsesEntireWidthAndRestoresOnIconlessRebind() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    ProfileV2ActionCell cell = new ProfileV2ActionCell(contextWithFontScale(1f), null);
                    cell.setText("Add to Contacts", false);
                    layout(cell, 240);
                    assertEquals(dp(52), cell.getMeasuredHeight());
                    assertEquals(dp(16), cell.getTextView().getLeft());
                    assertEquals(dp(240) - dp(16), cell.getTextView().getRight());

                    cell.setTextAndIcon("Zu Kontakten hinzufügen", R.drawable.msg_contact_add, true);
                    layout(cell, 240);
                    assertEquals(dp(52), cell.getMeasuredHeight());
                    if (rtl) {
                        assertEquals(dp(240) - dp(61), cell.getTextView().getRight());
                        assertTrue(cell.getTextView().getRight() <= cell.getImageView().getLeft());
                    } else {
                        assertEquals(dp(61), cell.getTextView().getLeft());
                        assertTrue(cell.getTextView().getLeft() >= cell.getImageView().getRight());
                    }
                    cell.setNeedDivider(false);
                    layout(cell, 240);
                    assertEquals(dp(52), cell.getMeasuredHeight());

                    // A pooled action with a prior icon must be able to use all
                    // iconless text space again, without bleeding into regular rows.
                    cell.setText("Unblock", false);
                    layout(cell, 240);
                    assertEquals(View.GONE, cell.getImageView().getVisibility());
                    assertEquals(dp(16), cell.getTextView().getLeft());
                    assertEquals(dp(240) - dp(16), cell.getTextView().getRight());
                    TextCell legacy = new TextCell(contextWithFontScale(1f), 18, false, false, null);
                    legacy.setText("Unblock", false);
                    layout(legacy, 240);
                    assertEquals(dp(50), legacy.getMeasuredHeight());
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }

    @Test
    public void increasedFontScaleExpandsActionAndKeepsTextInsideNarrowCard() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            ProfileV2ActionCell normal = new ProfileV2ActionCell(contextWithFontScale(1f), null);
            ProfileV2ActionCell large = new ProfileV2ActionCell(contextWithFontScale(1.65f), null);
            normal.setText("Додати до контактів", false);
            large.setText("Додати до контактів", false);
            layout(normal, 240);
            layout(large, 240);
            assertTrue(large.getTextView().getPaint().getTextSize() > normal.getTextView().getPaint().getTextSize());
            assertTrue(large.getMeasuredHeight() > normal.getMeasuredHeight());
            assertTrue(large.getTextView().getTop() >= 0);
            assertTrue(large.getTextView().getBottom() <= large.getMeasuredHeight());
            assertTrue(large.getTextView().getRight() <= large.getMeasuredWidth());
            Bitmap bitmap = Bitmap.createBitmap(large.getWidth(), large.getHeight(), Bitmap.Config.ARGB_8888);
            try {
                Canvas canvas = new Canvas(bitmap);
                int saved = canvas.getSaveCount();
                large.draw(canvas);
                assertEquals(saved, canvas.getSaveCount());
            } finally {
                bitmap.recycle();
            }
        });
    }
    @Test
    public void retainedActionHolderMirrorsActualTextInkAcrossLiveLocaleDirectionChange() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                LocaleController.isRTL = false;
                ProfileV2ActionCell cell = new ProfileV2ActionCell(contextWithFontScale(1f), null);
                cell.setTextAndIcon("Unblock", R.drawable.msg_contact_add, false);
                layout(cell, 280);
                for (boolean rtl : new boolean[]{true, false}) {
                    LocaleController.isRTL = rtl;
                    // Same localized data can reuse exactly the same holder and width.
                    cell.setTextAndIcon("Unblock", R.drawable.msg_contact_add, false);
                    layout(cell, 280);
                    final float inkLeft = cell.getTextView().getTextStartX()
                            + cell.getTextView().getLayout().getLineLeft(0);
                    final float inkRight = inkLeft + cell.getTextView().getLayout().getLineWidth(0);
                    if (rtl) {
                        assertTrue(Math.abs(inkRight - cell.getTextView().getRight()) <= dp(2));
                        assertTrue(cell.getImageView().getLeft() >= cell.getTextView().getRight());
                    } else {
                        assertTrue(Math.abs(inkLeft - cell.getTextView().getLeft()) <= dp(2));
                        assertTrue(cell.getImageView().getRight() <= cell.getTextView().getLeft());
                    }
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }

}
