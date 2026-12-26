package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.AtomicFile;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

public class YumiStylePickerRenderingTest {
    @Test
    public void productionCardsMeasureLayoutAndDrawAtPhoneWidths() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        File captures = null;
        if ("true".equals(InstrumentationRegistry.getArguments().getString("yumiCapturePicker"))) {
            assertEquals("Picker capture is only allowed on the isolated QA target",
                    "me.yumigram.app.web.pickerqa", target.getPackageName());
            captures = new File(target.getFilesDir(), "picker-renders");
            if (!captures.mkdirs() && !captures.isDirectory()) {
                throw new IOException("Could not create private picker-renders directory");
            }
        }
        File captureDirectory = captures;
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> assertion = new FutureTask<>(() -> {
                verifyStatusContrast(target);
                verify(target, 320, 2f, "MD3_PIXEL", captureDirectory, host);
                verify(target, 412, 1f, "YUMI", captureDirectory, host);
                verifyLongNativeCards(target, host);
                return null;
            });
            instrumentation.runOnMainSync(assertion);
            assertion.get();
        }
    }

    private static void verifyStatusContrast(Context target) throws Exception {
        ClassLoader loader = target.getClassLoader();
        Class<?> colors = loader.loadClass("org.telegram.ui.PickerStateColors");
        Method withContrast = colors.getDeclaredMethod("withContrast", int.class, int.class, int.class, double.class);
        withContrast.setAccessible(true);
        Class<?> colorUtils = loader.loadClass("androidx.core.graphics.ColorUtils");
        Method ratio = colorUtils.getMethod("calculateContrast", int.class, int.class);
        // Bundled Night uses translucent caption text, and light development badges
        // have their own tinted background rather than the white used by captions.
        for (int[] fixture : new int[][]{
                {0xff808384, 0xff222222, 0xffffffff},
                {0xff4092cd, 0xff222222, 0xffe8f2f9},
                {0x6effffff, 0xfff5f5f5, 0xff1e1e1e}
        }) {
            assertTrue((double) ratio.invoke(null, fixture[0], fixture[2]) < 4.5);
            int fixed = (int) withContrast.invoke(null, fixture[0], fixture[1], fixture[2], 4.5);
            assertTrue((double) ratio.invoke(null, fixed, fixture[2]) >= 4.5);
        }
        assertEquals(0xff112233, (int) withContrast.invoke(null, 0xff112233, 0xff111111, 0xffffffff, 4.5));
    }

    private static void verify(Context target, int widthDp, float fontScale, String active,
                               File captures, AttachedInterfaceTestHost host) throws Exception {
        Configuration config = new Configuration(target.getResources().getConfiguration());
        config.fontScale = fontScale;
        config.screenWidthDp = widthDp;
        config.smallestScreenWidthDp = widthDp;
        Context context = target.createConfigurationContext(config);
        float density = context.getResources().getDisplayMetrics().density;
        int width = Math.round(widthDp * density);

        // Exercise the exact private factory used by fillItems, without a login or a test-only
        // production entry point. Refactor this lookup when the production picker is reorganized.
        ClassLoader loader = target.getClassLoader();
        Class<?> pickerType = loader.loadClass("org.telegram.ui.YumiInterfaceSettingsActivity");
        Class<?> styleType = loader.loadClass("org.telegram.messenger.yumigram.style.InterfaceStyle");
        Object[] styles = styleType.getEnumConstants();
        assertNotNull(styles);
        assertEquals(4, styles.length);
        Object current = null;
        for (Object style : styles) {
            if (((Enum<?>) style).name().equals(active)) current = style;
        }
        assertNotNull(active, current);
        Method height = pickerType.getDeclaredMethod("previewCardHeight", Context.class);
        height.setAccessible(true);
        int itemHeight = (int) height.invoke(null, context);
        assertTrue(fontScale > 1f ? itemHeight > 252 : itemHeight == 252);

        Method create = pickerType.getDeclaredMethod("createVariantPreview", Context.class,
                styleType, styleType, int.class);
        create.setAccessible(true);
        HorizontalScrollView picker = (HorizontalScrollView) create.invoke(
                pickerType.getConstructor().newInstance(), context, current, current, itemHeight);
        host.attach(picker);
        // The actual adapter now supplies WRAP_CONTENT, not a guessed
        // maximum. A scrolling RecyclerView permits the naturally measured
        // strip to grow instead of clipping its selected-style previews.
        picker.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        picker.layout(0, 0, picker.getMeasuredWidth(), picker.getMeasuredHeight());
        assertEquals(width, picker.getWidth());
        assertTrue("Measured picker keeps at least the former baseline reserve",
                picker.getHeight() >= Math.round(itemHeight * density) + Math.round(14 * density));
        LinearLayout row = (LinearLayout) picker.getChildAt(0);
        assertEquals(4, row.getChildCount());
        assertTrue("Carousel should scroll, not shrink all cards into the viewport", row.getWidth() > width);

        Set<String> titles = new HashSet<>();
        int selected = 0;
        int commonCardHeight = row.getChildAt(0).getHeight();
        for (int i = 0; i < styles.length; i++) {
            String key = ((Enum<?>) styles[i]).name();
            LinearLayout card = (LinearLayout) row.getChildAt(i);
            assertTrue(key, card.getWidth() < width && card.getHeight() > 0);
            assertEquals("All cards share the actual tallest content height", commonCardHeight, card.getHeight());
            assertTrue(key + " card bottom must be within scrolling strip",
                    card.getBottom() <= row.getHeight());
            TextView title = (TextView) card.getChildAt(0);
            LinearLayout sample = (LinearLayout) card.getChildAt(2);
            LinearLayout navigation = (LinearLayout) card.getChildAt(3);
            assertTrue(key + " missing or duplicate label", title.length() > 0 && titles.add(title.getText().toString()));
            assertTrue(key + " preview collapsed", sample.getHeight() > 0 && navigation.getHeight() > 0);
            assertTrue(key + " card navigation overflows", navigation.getBottom() <= card.getHeight());
            TextView caption = (TextView) ((LinearLayout) card.getChildAt(1)).getChildAt(0);
            assertReadableText(title);
            assertReadableText(caption);
            for (int n = 0; n < sample.getChildCount(); n++) {
                View child = sample.getChildAt(n);
                assertTrue(key + " sample child clipped vertically",
                        child.getBottom() <= sample.getHeight() - sample.getPaddingBottom()
                                && child.getHeight() > 0);
            }
            int expectedTabs = switch (key) {
                case "MD3_PIXEL" -> 3;
                case "YUMI" -> 5;
                case "LIQUID_GLASS_IOS", "STANDARD_TELEGRAM" -> 4;
                default -> throw new AssertionError("Unknown picker style: " + key);
            };
            assertEquals(key, expectedTabs, navigation.getChildCount());
            if (key.equals("LIQUID_GLASS_IOS")) {
                assertTrue("Glass preview dock must be inset from the visible sample",
                        navigation.getWidth() < sample.getWidth());
            }
            for (int tab = 0; tab < expectedTabs; tab++) {
                LinearLayout slot = (LinearLayout) navigation.getChildAt(tab);
                boolean hasLabels = key.equals("MD3_PIXEL") || key.equals("STANDARD_TELEGRAM");
                assertEquals(key, hasLabels ? 2 : 1, slot.getChildCount());
                if (hasLabels) {
                    assertTrue(key + " label clipped vertically",
                            slot.getChildAt(1).getBottom() <= slot.getHeight()
                                    && slot.getChildAt(1).getHeight() > 0);
                }
            }

            boolean expectedSelected = key.equals(active);
            if (card.isSelected()) selected++;
            assertTrue(key + " card was not attached to the test window", card.isAttachedToWindow());
            AccessibilityNodeInfo node = card.createAccessibilityNodeInfo();
            try {
                assertEquals(key, "android.widget.Button", node.getClassName().toString());
                assertEquals(key, expectedSelected, node.isSelected());
                assertTrue(key + " accessibility node is not clickable", node.isClickable());
                assertTrue(key + " accessibility click action is missing", node.getActionList().contains(
                        AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
                assertTrue(key, node.getContentDescription().toString().contains(title.getText()));
            } finally {
                node.recycle();
            }
            assertDrawsSample(key, card, sample,
                    captures == null ? null : new File(captures, widthDp + "-" + key + ".png"));
        }
        assertEquals(1, selected);
    }

    /** Force native line wrapping beyond the prior 372dp estimate. Actual
     * app cards are tested above; this independent fixture proves the same
     * carousel component never trades the sample away for long metadata. */
    private static void verifyLongNativeCards(Context target, AttachedInterfaceTestHost host) throws Exception {
        Configuration config = new Configuration(target.getResources().getConfiguration());
        config.fontScale = 2f;
        config.screenWidthDp = 320;
        config.smallestScreenWidthDp = 320;
        Context context = target.createConfigurationContext(config);
        float density = context.getResources().getDisplayMetrics().density;
        Class<?> type = target.getClassLoader().loadClass("org.telegram.ui.YumiorPreviewStrip");
        java.lang.reflect.Constructor<?> ctor = type.getDeclaredConstructor(Context.class, boolean.class, int.class);
        ctor.setAccessible(true);
        Method getRow = type.getDeclaredMethod("row");
        getRow.setAccessible(true);
        Method fit = type.getDeclaredMethod("fitCardHeights", int.class, int.class);
        fit.setAccessible(true);
        HorizontalScrollView strip = (HorizontalScrollView) ctor.newInstance(context, false, 0);
        LinearLayout row = (LinearLayout) getRow.invoke(strip);
        int width = Math.round(214 * density);
        int oldCap = Math.round(372 * density);
        int reserve = Math.round(14 * density);
        StringBuilder longLabel = new StringBuilder();
        for (int n = 0; n < 24; n++) longLabel.append("Synthetic caption ").append(n).append('\n');
        for (int n = 0; n < 2; n++) {
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(10, 10, 10, 10);
            TextView title = new TextView(context);
            title.setTextSize(18);
            title.setText(n == 0 ? "Short caption" : longLabel);
            card.addView(title, new LinearLayout.LayoutParams(-1, -2));
            TextView sample = new TextView(context);
            sample.setText("Visible preview sample");
            sample.setMinimumHeight(Math.round(72 * density));
            card.addView(sample, new LinearLayout.LayoutParams(-1, -2, 1f));
            TextView footer = new TextView(context);
            footer.setText("Preview navigation");
            card.addView(footer, new LinearLayout.LayoutParams(-1, -2));
            row.addView(card, new LinearLayout.LayoutParams(width, -2));
        }
        int common = (int) fit.invoke(strip, oldCap, reserve);
        assertTrue("Actual native content may exceed the old hard cap", common > oldCap);
        host.attach(strip);
        strip.measure(View.MeasureSpec.makeMeasureSpec(Math.round(320 * density), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        strip.layout(0, 0, strip.getMeasuredWidth(), strip.getMeasuredHeight());
        assertTrue(strip.getHeight() >= common + reserve);
        for (int n = 0; n < row.getChildCount(); n++) {
            LinearLayout card = (LinearLayout) row.getChildAt(n);
            assertEquals(common, card.getHeight());
            TextView title = (TextView) card.getChildAt(0);
            View sample = card.getChildAt(1);
            View footer = card.getChildAt(2);
            assertReadableText(title);
            assertTrue("Actual body remains visible at large text sizes", sample.getHeight() >= Math.round(72 * density));
            assertTrue(footer.getBottom() <= card.getHeight() - card.getPaddingBottom());
        }
    }

    private static void assertReadableText(TextView text) {
        assertNotNull("Text must have native line layout", text.getLayout());
        assertTrue("Native text clips vertically", text.getLayout().getHeight()
                <= text.getHeight() - text.getCompoundPaddingTop() - text.getCompoundPaddingBottom());
    }

    private static void assertDrawsSample(String key, LinearLayout card, View sample, File capture) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(card.getWidth(), card.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            card.draw(new Canvas(bitmap)); // Actual Android software Canvas, not a screenshot/golden mock.
            Set<Integer> colors = new HashSet<>();
            int step = Math.max(1, sample.getWidth() / 96);
            samplePixels:
            for (int y = sample.getTop(); y < sample.getBottom() && y < bitmap.getHeight(); y += step) {
                for (int x = sample.getLeft(); x < sample.getRight(); x += step) {
                    int pixel = bitmap.getPixel(x, y);
                    if ((pixel >>> 24) != 0) colors.add(pixel);
                    if (colors.size() >= 4) break samplePixels;
                }
            }
            assertTrue(key + " synthetic Conversations sample did not paint visible content", colors.size() >= 4);
            if (capture != null) writePng(bitmap, capture);
        } finally {
            bitmap.recycle();
        }
    }

    private static void writePng(Bitmap bitmap, File destination) throws IOException {
        AtomicFile file = new AtomicFile(destination);
        FileOutputStream stream = file.startWrite();
        boolean complete = false;
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw new IOException("Picker PNG compression failed for " + destination.getName());
            }
            file.finishWrite(stream);
            complete = true;
        } finally {
            if (!complete) file.failWrite(stream);
        }
    }
}
