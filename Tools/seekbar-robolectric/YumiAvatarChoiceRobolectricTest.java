package org.telegram.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.Cells.DialogRadioCell;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, qualifiers = "w320dp-mdpi", manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class YumiAvatarChoiceRobolectricTest {
    @Test
    public void inheritedShapeChoiceFitsTheRealRadioCellInBothDirections() throws Exception {
        var labels = Files.readAllLines(Path.of(System.getProperty("yumi.settings.labels")));
        assertEquals(3, labels.size());
        Context base = RuntimeEnvironment.getApplication();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.fontScale = 2f;
        Context context = base.createConfigurationContext(config);
        var truncated = new ArrayList<String>();
        boolean wasRtl = LocaleController.isRTL;
        try {
            for (String line : labels) {
                String[] fields = line.split("\t", 2);
                assertEquals(2, fields.length);
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    DialogRadioCell row = new DialogRadioCell(context);
                    row.setHorizontalPadding(21);
                    row.setText(fields[1], false, true);
                    row.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                    row.layout(0, 0, 320, row.getMeasuredHeight());
                    TextView caption = (TextView) row.getChildAt(0);
                    assertEquals(rtl ? Gravity.RIGHT : Gravity.LEFT,
                            caption.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
                    assertEquals(1, caption.getLineCount());
                    assertTrue(caption.getLayout().getHeight() <= caption.getHeight());
                    int ellipsis = caption.getLayout().getEllipsisCount(0);
                    if (ellipsis != 0) truncated.add(fields[0] + (rtl ? "/RTL" : "/LTR") + "=" + ellipsis);
                }
            }
        } finally {
            LocaleController.isRTL = wasRtl;
        }
        assertTrue("Clipped settings captions: " + truncated, truncated.isEmpty());
    }

    @Test
    public void onlyOptInRadioRowsWrapLargeTextAndResetOnReuse() {
        Context base = RuntimeEnvironment.getApplication();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.fontScale = 2f;
        Context context = base.createConfigurationContext(config);
        boolean wasRtl = LocaleController.isRTL;
        try {
            for (boolean rtl : new boolean[]{false, true}) {
                LocaleController.isRTL = rtl;
                DialogRadioCell recycled = new DialogRadioCell(context);
                recycled.setHorizontalPadding(21);
                recycled.itemId = 101;
                var label = (TextView) recycled.getChildAt(0);
                View mark = recycled.getChildAt(2);
                String extended = "Як у цьому стилі, використовуючи вигляд інтерфейсу";
                for (int pass = 0; pass < 2; pass++) {
                    recycled.setScalableText(true);
                    recycled.setText(extended, true, true);
                    measure(recycled);
                    assertEquals(101, recycled.itemId);
                    assertTrue(recycled.isChecked());
                    assertEquals(38.4f, label.getTextSize(), 0.01f);
                    assertTrue(label.getLineCount() >= 2);
                    for (int line = 0; line < label.getLineCount(); line++) {
                        assertEquals(0, label.getLayout().getEllipsisCount(line));
                    }
                    assertTrue(label.getLayout().getHeight() <= label.getHeight());
                    assertTrue(recycled.getHeight() > 51);
                    assertTrue(Math.abs(mark.getTop() + mark.getHeight() * .5f
                            - recycled.getHeight() * .5f) <= 1f);
                    assertEquals(rtl, mark.getLeft() < recycled.getWidth() / 2);

                    recycled.setScalableText(false);
                    recycled.setTextAndValue("Choice", "Value", false, true);
                    measure(recycled);
                    assertEquals(101, recycled.itemId);
                    assertFalse(recycled.isChecked());
                    assertEquals(16f, label.getTextSize(), 0.01f);
                    assertEquals(1, label.getMaxLines());
                    assertEquals(51, recycled.getHeight());
                    assertEquals(15, mark.getTop());
                    assertEquals(View.VISIBLE, recycled.getChildAt(1).getVisibility());
                }
            }
        } finally {
            LocaleController.isRTL = wasRtl;
        }
    }

    private static void measure(View row) {
        row.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        row.layout(0, 0, 320, row.getMeasuredHeight());
    }
}
