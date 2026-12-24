package org.telegram.messenger.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ColorDrawable;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ClickableSpan;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.concurrent.atomic.AtomicInteger;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Cells.TextDetailCell;
import org.telegram.ui.ActionBar.Theme;

@RunWith(AndroidJUnit4.class)
public class ProfileV2DetailCellTest {
    private static void layout(TextDetailCell cell, int widthDp) {
        cell.measure(View.MeasureSpec.makeMeasureSpec(dp(widthDp), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        cell.layout(0, 0, cell.getMeasuredWidth(), cell.getMeasuredHeight());
    }

    private static void assertBodyDoesNotOverlapLabels(TextDetailCell cell) {
        assertTrue(cell.textView.getTop() >= cell.valueTextView.getBottom());
        if (cell.rightValueTextView.getVisibility() == View.VISIBLE) {
            assertTrue(cell.textView.getTop() >= cell.rightValueTextView.getBottom());
        }
        assertTrue(cell.getMeasuredHeight() >= cell.textView.getBottom() + dp(10));
    }

    @Test
    public void noteLabelsFitThenStackOnNarrowScreen() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    TextDetailCell cell = new TextDetailCell(
                            InstrumentationRegistry.getInstrumentation().getTargetContext(),
                            18, null, true, false);
                    cell.setProfileV2Layout(true, false, 0);
                    String note = "Quarterly planning for a very long private note.\n"
                            + "The whole note needs to remain visible.\n"
                            + "This third line must not fall behind the row divider.";
                    cell.setTextAndValue(note, "Notes", "only visible to you", true);
                    layout(cell, 420);
                    assertEquals(cell.valueTextView.getTop(), cell.rightValueTextView.getTop());
                    if (rtl) {
                        assertTrue(cell.rightValueTextView.getRight() <= cell.valueTextView.getLeft());
                    } else {
                        assertTrue(cell.valueTextView.getRight() <= cell.rightValueTextView.getLeft());
                    }
                    assertBodyDoesNotOverlapLabels(cell);
                    int oldHeight = cell.getMeasuredHeight();

                    // Repeat measurement after a narrow layout with unusually long translations.
                    cell.setTextAndValue(note, "Privatnotizen", "nur für dich und niemals im Chat sichtbar", true);
                    layout(cell, 240);
                    assertTrue(cell.rightValueTextView.getTop() >= cell.valueTextView.getBottom());
                    assertBodyDoesNotOverlapLabels(cell);
                    assertTrue(cell.getMeasuredHeight() >= oldHeight);

                    // Recycled single-label content no longer reserves the trailing label.
                    cell.setTextAndValue("short", "Notes", false);
                    layout(cell, 420);
                    assertEquals(View.GONE, cell.rightValueTextView.getVisibility());
                    assertBodyDoesNotOverlapLabels(cell);
                    assertTrue(cell.getMeasuredHeight() < oldHeight);
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }

    @Test
    public void usernameActionReservesBothTextRowsAndClearsOnReuse() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    TextDetailCell cell = new TextDetailCell(
                            InstrumentationRegistry.getInstrumentation().getTargetContext(),
                            18, null, false, true);
                    cell.setProfileV2Layout(false, true, Color.LTGRAY);
                    cell.setTextAndValue("@long_username_value",
                            "Username and additional linked usernames or explanatory text that must wrap", true);
                    cell.setImage(new ColorDrawable(Color.CYAN), "QR");
                    layout(cell, 280);
                    assertBodyDoesNotOverlapLabels(cell);
                    if (rtl) {
                        assertTrue(cell.textView.getLeft() >= cell.getImageView().getRight());
                        assertTrue(cell.valueTextView.getLeft() >= cell.getImageView().getRight());
                    } else {
                        assertTrue(cell.textView.getRight() <= cell.getImageView().getLeft());
                        assertTrue(cell.valueTextView.getRight() <= cell.getImageView().getLeft());
                    }
                    int withIconWidth = cell.valueTextView.getMeasuredWidth();
                    cell.setImage(null);
                    layout(cell, 280);
                    assertEquals(View.GONE, cell.getImageView().getVisibility());
                    assertTrue(cell.valueTextView.getMeasuredWidth() > withIconWidth);
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }
    private static void pointerDownAndCancel(View cell, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, x, y, 0);
        try {
            cell.dispatchTouchEvent(down);
            cell.dispatchTouchEvent(cancel);
        } finally {
            down.recycle();
            cancel.recycle();
        }
    }

    @Test
    public void profileQrGlyphMatchesFirstLineWithoutShrinkingOrMovingTapTarget() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    TextDetailCell cell = new TextDetailCell(
                            InstrumentationRegistry.getInstrumentation().getTargetContext(),
                            18, null, false, true);
                    cell.setProfileV2Layout(false, false, 0);
                    cell.setTextAndValue("@a_long_username", "Username and additional usernames "
                            + "with enough text to wrap through several lines on a small phone. "
                            + "The QR action remains at the first row's label.", true);
                    cell.setImage(cell.getContext().getDrawable(R.drawable.header_qr_24),
                            LocaleController.getString(R.string.GetQRCode));
                    AtomicInteger deliveredDown = new AtomicInteger();
                    AtomicInteger clicks = new AtomicInteger();
                    cell.getImageView().setOnTouchListener((v, event) -> {
                        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) deliveredDown.incrementAndGet();
                        return false;
                    });
                    cell.setImageClickListener(v -> clicks.incrementAndGet());

                    for (int width : new int[]{240, 280}) {
                        layout(cell, width);
                        ImageView qr = cell.getImageView();
                        assertEquals(dp(48), qr.getWidth());
                        assertEquals(dp(48), qr.getHeight());
                        assertEquals(dp(30), qr.getWidth() - qr.getPaddingLeft() - qr.getPaddingRight());
                        assertEquals(dp(30), qr.getHeight() - qr.getPaddingTop() - qr.getPaddingBottom());
                        assertEquals(dp(15), qr.getTop() + qr.getPaddingTop());
                        final int glyphEnd = rtl ? qr.getLeft() + qr.getPaddingLeft()
                                : cell.getMeasuredWidth() - qr.getRight() + qr.getPaddingRight();
                        assertEquals(dp(12), glyphEnd);
                        assertEquals(ImageView.ScaleType.FIT_CENTER, qr.getScaleType());
                        assertEquals(1f, qr.getScaleX(), .001f);
                        assertEquals(1f, qr.getScaleY(), .001f);
                        assertBodyDoesNotOverlapLabels(cell);
                        assertTrue(cell.getMeasuredHeight() > qr.getBottom() + dp(4));
                        if (rtl) {
                            assertTrue(cell.valueTextView.getLeft() >= qr.getRight());
                            assertTrue(cell.textView.getLeft() >= qr.getRight());
                        } else {
                            assertTrue(cell.valueTextView.getRight() <= qr.getLeft());
                            assertTrue(cell.textView.getRight() <= qr.getLeft());
                        }

                        final float qrCenterX = (qr.getLeft() + qr.getRight()) / 2f;
                        final float qrCenterY = (qr.getTop() + qr.getBottom()) / 2f;
                        int before = deliveredDown.get();
                        pointerDownAndCancel(cell, qrCenterX, qrCenterY);
                        assertEquals(before + 1, deliveredDown.get());
                        // No icon action when tapping body/label text or below
                        // the button on a taller, multiline row.
                        pointerDownAndCancel(cell, (cell.valueTextView.getLeft() + cell.valueTextView.getRight()) / 2f,
                                (cell.valueTextView.getTop() + cell.valueTextView.getBottom()) / 2f);
                        pointerDownAndCancel(cell, qrCenterX, qr.getBottom() + dp(3));
                        assertEquals(before + 1, deliveredDown.get());

                        final int heightWithDivider = cell.getMeasuredHeight();
                        cell.setNeedDivider(false);
                        cell.forceLayout();
                        layout(cell, width);
                        assertEquals(heightWithDivider, cell.getMeasuredHeight());
                        cell.setNeedDivider(true);
                    }
                    // The actual listener remains installed and works normally.
                    assertTrue(cell.getImageView().performClick());
                    assertEquals(1, clicks.get());

                    TextDetailCell legacy = new TextDetailCell(cell.getContext(), 18, null, false, false);
                    legacy.setTextAndValue("user", "Phone", false);
                    layout(legacy, 280);
                    final int legacyHeight = legacy.getMeasuredHeight();
                    legacy.setNeedDivider(true);
                    legacy.forceLayout();
                    layout(legacy, 280);
                    assertEquals(legacyHeight + 1, legacy.getMeasuredHeight());
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }

    @Test
    public void retainedDetailHolderMirrorsLabelsAndQrWithSameColorAndWidth() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                for (boolean colored : new boolean[]{false, true}) {
                    LocaleController.isRTL = false;
                    TextDetailCell cell = new TextDetailCell(
                            InstrumentationRegistry.getInstrumentation().getTargetContext(),
                            18, null, true, false);
                    cell.setProfileV2Layout(true, colored, Color.LTGRAY);
                    cell.setTextAndValue("Long retained note or value",
                            "Notes", "Private to you", true);
                    cell.setImage(cell.getContext().getDrawable(R.drawable.header_qr_24),
                            LocaleController.getString(R.string.GetQRCode));
                    layout(cell, 300);
                    for (boolean rtl : new boolean[]{true, false}) {
                        LocaleController.isRTL = rtl;
                        // The common bind path previously returned early because all
                        // V2 style parameters matched, leaving left/right gravity stale.
                        cell.setProfileV2Layout(true, colored, Color.LTGRAY);
                        layout(cell, 300);
                        int leading = rtl ? Gravity.RIGHT : Gravity.LEFT;
                        int trailing = rtl ? Gravity.LEFT : Gravity.RIGHT;
                        assertEquals(leading, cell.textView.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
                        assertEquals(leading, cell.valueTextView.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
                        assertEquals(trailing, cell.rightValueTextView.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
                        if (rtl) {
                            assertEquals(dp(12), cell.getImageView().getLeft() + cell.getImageView().getPaddingLeft());
                            assertTrue(cell.valueTextView.getLeft() >= cell.getImageView().getRight());
                        } else {
                            assertEquals(dp(12), cell.getMeasuredWidth() - cell.getImageView().getRight()
                                    + cell.getImageView().getPaddingRight());
                            assertTrue(cell.valueTextView.getRight() <= cell.getImageView().getLeft());
                        }
                        assertBodyDoesNotOverlapLabels(cell);
                    }
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }

    @Test
    public void usernameLabelPrimaryAndExtraLinksStayInOrderAndRebindSafely() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            final boolean oldRtl = LocaleController.isRTL;
            try {
                TextDetailCell cell = new TextDetailCell(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(), 18, null, false, true);
                cell.setProfileV2Layout(false, false, 0);
                final String primary = "@a_very_long_primary_username_name";
                AtomicInteger taps = new AtomicInteger();
                final ClickableSpan link = new ClickableSpan() {
                    @Override public void onClick(View widget) {
                        assertTrue(widget == cell.rightValueTextView);
                        taps.incrementAndGet();
                    }
                };
                final SpannableString extra = new SpannableString("Also @second_link and @third_very_long_public_username");
                extra.setSpan(link, 5, 17, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                for (boolean rtl : new boolean[]{false,true,false}) {
                    LocaleController.isRTL = rtl;
                    cell.setProfileV2Username(primary, "Username", extra, true);
                    cell.setImage(cell.getContext().getDrawable(R.drawable.header_qr_24),
                            LocaleController.getString(R.string.GetQRCode));
                    layout(cell, 240);
                    assertEquals("Username", cell.valueTextView.getText().toString());
                    assertEquals(primary, cell.textView.getText().toString());
                    assertEquals(extra.toString(), cell.rightValueTextView.getText().toString());
                    assertTrue(cell.textView.getTop() >= cell.valueTextView.getBottom());
                    assertTrue(cell.rightValueTextView.getTop() >= cell.textView.getBottom());
                    assertTrue(cell.getMeasuredHeight() >= cell.rightValueTextView.getBottom() + dp(10));
                    assertTrue(cell.textView.getLineCount() > 1);
                    assertEquals(primary.length(), cell.textView.getLayout().getLineEnd(cell.textView.getLineCount()-1));
                    assertEquals(extra.length(), cell.rightValueTextView.getLayout().getLineEnd(
                            cell.rightValueTextView.getLineCount()-1));
                    assertEquals(rtl ? Gravity.RIGHT : Gravity.LEFT,
                            cell.rightValueTextView.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
                    if (rtl) {
                        assertTrue(cell.rightValueTextView.getLeft() >= cell.getImageView().getRight());
                    } else {
                        assertTrue(cell.rightValueTextView.getRight() <= cell.getImageView().getLeft());
                    }
                    AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
                    cell.onInitializeAccessibilityNodeInfo(info);
                    assertTrue(info.getText().toString().startsWith("Username: " + primary));
                    assertTrue(info.getText().toString().endsWith(extra.toString()));
                    info.recycle();

                    // Find an actual hit for the preserved span on its new view.
                    int before = taps.get();
                    boolean delivered = false;
                    for (int y=1; y<cell.rightValueTextView.getHeight() && !delivered; y++) {
                        for (int x=1; x<cell.rightValueTextView.getWidth(); x++) {
                            if (cell.rightValueTextView.hit(x,y) != link) continue;
                            long now = SystemClock.uptimeMillis();
                            MotionEvent down = MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,
                                    cell.rightValueTextView.getLeft()+x,cell.rightValueTextView.getTop()+y,0);
                            MotionEvent up = MotionEvent.obtain(now,now+1,MotionEvent.ACTION_UP,
                                    cell.rightValueTextView.getLeft()+x,cell.rightValueTextView.getTop()+y,0);
                            try {
                                // Actual RecyclerListView first probes this
                                // method; it must suppress primary row click
                                // but let the normal child dispatch invoke the link.
                                assertTrue(cell.onTouchEvent(down));
                                assertEquals(before, taps.get());
                                cell.dispatchTouchEvent(down);
                                cell.dispatchTouchEvent(up);
                            } finally {
                                down.recycle();
                                up.recycle();
                            }
                            delivered = true;
                            break;
                        }
                    }
                    assertTrue(delivered);
                    assertEquals(before+1,taps.get());
                    // Non-link text in the extra node must still permit
                    // the ordinary profile row action.
                    boolean foundBlank = false;
                    for (int y=1; y<cell.rightValueTextView.getHeight() && !foundBlank; y++) {
                        for (int x=1; x<cell.rightValueTextView.getWidth(); x++) {
                            if (cell.rightValueTextView.hit(x,y) != null) continue;
                            long now = SystemClock.uptimeMillis();
                            MotionEvent blank = MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,
                                    cell.rightValueTextView.getLeft()+x,cell.rightValueTextView.getTop()+y,0);
                            try {
                                assertFalse(cell.onTouchEvent(blank));
                            } finally {
                                blank.recycle();
                            }
                            foundBlank = true;
                            break;
                        }
                    }
                    assertTrue(foundBlank);
                    assertEquals(before+1,taps.get());
                    int extraHeight = cell.getMeasuredHeight();
                    cell.setProfileV2Username(primary, "Username", null, true);
                    layout(cell, 240);
                    assertEquals(View.GONE, cell.rightValueTextView.getVisibility());
                    assertTrue(cell.getMeasuredHeight() < extraHeight);
                    cell.setImage(null);
                    cell.setTextAndValue("Phone value", "Phone", false);
                    layout(cell, 240);
                    assertEquals(View.GONE, cell.rightValueTextView.getVisibility());
                    assertEquals(Integer.MAX_VALUE, cell.textView.getMaxLines());
                    assertEquals(1, cell.textView.getLineCount());
                    assertEquals("Phone", cell.valueTextView.getText().toString());
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }

    private static TextView noteMore(TextDetailCell cell) {
        return (TextView) cell.getChildAt(cell.getChildCount() - 1);
    }

    @Test
    public void profileNoteShowsFourLinesOrThreeWithMoreWithoutExposingHiddenLink() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean oldRtl = LocaleController.isRTL;
            try {
                TextDetailCell cell = new TextDetailCell(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(), 18, null, true, false);
                final String four = "First\nSecond\nThird\nFourth";
                final SpannableString longNote = new SpannableString(four + "\nHidden link\nSixth");
                final ClickableSpan hidden = new ClickableSpan() {
                    @Override public void onClick(View widget) { }
                };
                final int hiddenStart = longNote.toString().indexOf("Hidden link");
                longNote.setSpan(hidden, hiddenStart, hiddenStart + "Hidden link".length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                AtomicInteger expansions = new AtomicInteger();
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    cell.setProfileV2Layout(true, false, 0);
                    cell.setProfileV2Note(four, "Notes", "Private to you", false, false, expansions::incrementAndGet);
                    layout(cell, 240);
                    assertEquals(4, cell.textView.getLayout().getLineCount());
                    assertEquals(View.GONE, noteMore(cell).getVisibility());
                    assertFalse(noteMore(cell).isClickable());
                    cell.setProfileV2Note(longNote, "Notes", "Private to you", false, false, expansions::incrementAndGet);
                    layout(cell, 240);
                    TextView more = noteMore(cell);
                    assertEquals(View.VISIBLE, more.getVisibility());
                    assertTrue(more.isClickable());
                    assertEquals(6, cell.textView.getLayout().getLineCount()); // original layout retained
                    assertEquals(cell.textView.getLayout().getLineBottom(2), cell.textView.getHeight());
                    assertTrue(more.getTop() >= cell.textView.getBottom());
                    assertTrue(cell.getMeasuredHeight() >= more.getBottom() + dp(10));
                    if (rtl) assertEquals(dp(16), more.getLeft());
                    else assertEquals(cell.getWidth() - dp(16), more.getRight());
                    assertTrue(cell.textView.hit(dp(10), cell.textView.getLayout().getLineTop(4)) == null);
                    int collapsed = cell.getMeasuredHeight();
                    final float oldMoreX = (more.getLeft() + more.getRight()) / 2f;
                    final float oldMoreY = (more.getTop() + more.getBottom()) / 2f;
                    int before = expansions.get();
                    // More is a real clickable child, separate from the row's edit menu.
                    assertTrue(more.performClick());
                    assertEquals(before+1, expansions.get());
                    layout(cell, 240);
                    assertEquals(View.GONE, more.getVisibility());
                    assertFalse(more.isClickable());
                    assertTrue(cell.getMeasuredHeight() > collapsed);
                    // The old footer rectangle can still exist inside the
                    // expanded row. RecyclerListView's child preflight must
                    // not suppress a normal edit tap there.
                    assertTrue(oldMoreY < cell.getHeight());
                    long now = SystemClock.uptimeMillis();
                    MotionEvent oldFooterTap = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, oldMoreX, oldMoreY, 0);
                    try {
                        assertFalse(cell.onTouchEvent(oldFooterTap));
                    } finally {
                        oldFooterTap.recycle();
                    }
                    assertEquals(6, cell.textView.getLayout().getLineCount());
                    assertTrue(cell.textView.getHeight() >= cell.textView.getLayout().getLineBottom(5));

                    // Recycled/reattached note explicitly receives page expansion state.
                    cell.setProfileV2Note(longNote, "Notes", "Private to you", false, true, expansions::incrementAndGet);
                    layout(cell, 240);
                    assertEquals(View.GONE, more.getVisibility());
                    assertFalse(more.isClickable());
                    cell.setTextAndValue("Ordinary value", "Label", false);
                    layout(cell, 240);
                    assertEquals(View.GONE, more.getVisibility());
                    assertFalse(more.isClickable());
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }

    private static int sampleDrawable(Drawable drawable) {
        Bitmap bitmap = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        try {
            drawable.setBounds(0,0,12,12);
            drawable.draw(new Canvas(bitmap));
            return bitmap.getPixel(6,6);
        } finally {
            bitmap.recycle();
        }
    }

    @Test
    public void v2ActionTintFollowsBothHoldersAndClearsOnReuseWithoutChangingLegacy() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            final AtomicInteger accent = new AtomicInteger(0xff379de5);
            Theme.ResourcesProvider provider = new Theme.ResourcesProvider() {
                @Override public int getColor(int key) {
                    return key == Theme.key_windowBackgroundWhiteBlueIcon ? accent.get() : Theme.getColor(key);
                }
                @Override public boolean isCompactMode() { return false; }
            };
            TextDetailCell qr = new TextDetailCell(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), 18, provider, false, true);
            TextDetailCell gift = new TextDetailCell(qr.getContext(), 18, provider, false, false);
            qr.setProfileV2Layout(false, false, 0);
            gift.setProfileV2Layout(false, false, 0);
            qr.setProfileV2ActionImage(new ColorDrawable(Color.WHITE), "QR");
            gift.setProfileV2ActionImage(new ColorDrawable(Color.WHITE), "Gift");
            AtomicInteger qrClicks = new AtomicInteger();
            AtomicInteger giftClicks = new AtomicInteger();
            qr.setImageClickListener(v -> qrClicks.incrementAndGet());
            gift.setImageClickListener(v -> giftClicks.incrementAndGet());
            Drawable qrDrawable = qr.getImageView().getDrawable();
            Drawable giftDrawable = gift.getImageView().getDrawable();
            assertTrue(qrDrawable != giftDrawable);
            assertEquals(accent.get(), sampleDrawable(qrDrawable));
            assertEquals(accent.get(), sampleDrawable(giftDrawable));

            // A new theme accent must update each existing holder, not just
            // the most recently bound image in ProfileActivity.
            accent.set(0xff5ba1f1);
            qr.updateColors();
            gift.updateColors();
            assertEquals(accent.get(), sampleDrawable(qrDrawable));
            assertEquals(accent.get(), sampleDrawable(giftDrawable));

            // A live peer-coloured surface uses white ink; clearing the peer
            // colour uses the current accent again.
            qr.setProfileV2Layout(false, true, Color.LTGRAY);
            gift.setProfileV2Layout(false, true, Color.LTGRAY);
            assertEquals(Color.WHITE, sampleDrawable(qrDrawable));
            assertEquals(Color.WHITE, sampleDrawable(giftDrawable));
            accent.set(0xff1683be);
            qr.updateColors();
            gift.updateColors();
            assertEquals(Color.WHITE, sampleDrawable(qrDrawable));
            assertEquals(Color.WHITE, sampleDrawable(giftDrawable));
            qr.setProfileV2Layout(false, false, 0);
            gift.setProfileV2Layout(false, false, 0);
            assertEquals(accent.get(), sampleDrawable(qrDrawable));
            assertEquals(accent.get(), sampleDrawable(giftDrawable));
            assertTrue(qr.getImageView().performClick());
            assertTrue(gift.getImageView().performClick());
            assertEquals(1, qrClicks.get());
            assertEquals(1, giftClicks.get());

            qr.setImage(null);
            qr.setImageClickListener(null);
            assertTrue(qrDrawable.getColorFilter() == null);
            assertEquals(View.GONE, qr.getImageView().getVisibility());
            assertFalse(qr.getImageView().isClickable());
            assertTrue(qr.getImageView().getContentDescription() == null);
            assertEquals(accent.get(), sampleDrawable(giftDrawable));

            // Unmanaged replacement and legacy image filters remain their own.
            int legacyInk = 0xff992233;
            Drawable other = new ColorDrawable(Color.WHITE);
            other.setColorFilter(new PorterDuffColorFilter(legacyInk, PorterDuff.Mode.MULTIPLY));
            qr.setImage(other, "Other");
            qr.updateColors();
            assertEquals(legacyInk, sampleDrawable(other));
            TextDetailCell legacy = new TextDetailCell(qr.getContext(), 18, provider, false, false);
            Drawable legacyDrawable = new ColorDrawable(Color.WHITE);
            legacyDrawable.setColorFilter(new PorterDuffColorFilter(legacyInk, PorterDuff.Mode.MULTIPLY));
            legacy.setImage(legacyDrawable, "Legacy");
            legacy.updateColors();
            assertEquals(legacyInk, sampleDrawable(legacyDrawable));
        });
    }


    @Test
    public void v2BirthdayAndOrdinaryValuesWrapWithoutShrinkingGiftTargetOrLegacy() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            final boolean oldRtl = LocaleController.isRTL;
            try {
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    TextDetailCell cell = new TextDetailCell(
                            InstrumentationRegistry.getInstrumentation().getTargetContext(),
                            18, null, false, false);
                    cell.setProfileV2Layout(false, false, 0);
                    cell.setTextAndValue("Mobile", "Phone", false);
                    layout(cell, 288);
                    int shortHeight = cell.getMeasuredHeight();
                    assertEquals(1, cell.textView.getLineCount());
                    final String birthday = "🎂 Dec 24, 1995 (31 years old)";
                    for (int width : new int[]{288, 240}) {
                        for (float size : new float[]{17f, 24f}) {
                            cell.textView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
                            cell.setTextAndValue(birthday, "Birthday today", false);
                            cell.setProfileV2ActionImage(new ColorDrawable(Color.WHITE), "Gift");
                            layout(cell, width);
                            assertEquals(Integer.MAX_VALUE, cell.textView.getMaxLines());
                            int lines = cell.textView.getLineCount();
                            assertTrue(lines >= 1);
                            if (width == 240 || size == 24f) assertTrue(lines > 1);
                            assertEquals(birthday.length(), cell.textView.getLayout().getLineEnd(lines - 1));
                            for (int i = 0; i < lines; i++) {
                                assertEquals(0, cell.textView.getLayout().getEllipsisCount(i));
                            }
                            assertEquals(dp(48), cell.getImageView().getWidth());
                            assertEquals(dp(48), cell.getImageView().getHeight());
                            assertBodyDoesNotOverlapLabels(cell);
                            if (rtl) {
                                assertTrue(cell.textView.getLeft() >= cell.getImageView().getRight());
                            } else {
                                assertTrue(cell.textView.getRight() <= cell.getImageView().getLeft());
                            }
                            assertTrue(cell.getMeasuredHeight() >= cell.textView.getBottom() + dp(10));
                        }
                    }
                    cell.textView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 17f);
                    cell.setImage(null);
                    cell.setTextAndValue("Mobile", "Phone", false);
                    layout(cell, 288);
                    assertEquals(shortHeight, cell.getMeasuredHeight());
                    assertEquals(View.GONE, cell.getImageView().getVisibility());
                    TextDetailCell legacy = new TextDetailCell(cell.getContext(), 18, null, false, false);
                    legacy.setTextAndValue(birthday, "Birthday today", false);
                    layout(legacy, 240);
                    assertEquals(1, legacy.textView.getMaxLines());
                    assertEquals(1, legacy.textView.getLineCount());
                }
            } finally {
                LocaleController.isRTL = oldRtl;
            }
        });
    }
}
