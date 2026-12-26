package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/** Native 4dp track drawing on an attached isolated test window; no download,
 * account or preference access. Synthetic palette and progress values only. */
public class YumiorProgressRasterTest {
    @Test
    public void attachedTrackRendersOnlyMeasuredProgressAndMirrorsNativeRtl() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        assertEquals("me.yumigram.app.web.pickerqa", target.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> task = new FutureTask<>(() -> {
                ClassLoader loader = target.getClassLoader();
                Class<?> palette = loader.loadClass("org.telegram.ui.Components.yumior.YumiorTokens");
                Class<?> component = loader.loadClass("org.telegram.ui.Components.yumior.YumiorProgressTrack");
                View track = (View) component.getConstructor(Context.class).newInstance(target);
                Method setTokens = component.getMethod("setTokens", palette);
                Method setPercent = component.getMethod("setPercent", int.class);
                Method fromColors = palette.getMethod("fromColors", int.class, int.class, int.class,
                        int.class, int.class, int.class, int.class);
                Method ensure = palette.getMethod("ensure", int.class, int.class, double.class);
                Method contrast = palette.getMethod("contrast", int.class, int.class);
                Field rtl = loader.loadClass("org.telegram.messenger.LocaleController").getField("isRTL");
                boolean originalRtl = rtl.getBoolean(null);
                float density = target.getResources().getDisplayMetrics().density;
                // One 4dp native-height rail, enough width to sample centers
                // well away from antialiased rounded caps or fill boundaries.
                int width = Math.max(160, Math.round(200 * density));
                int height = Math.max(4, Math.round(4 * density));
                track.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                host.attach(track);
                track.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                track.layout(0, 0, width, height);
                assertTrue(track.isAttachedToWindow());
                assertEquals(width, track.getMeasuredWidth());
                assertEquals(height, track.getMeasuredHeight());

                try {
                    int previousSurface = 0;
                    for (boolean dark : new boolean[]{false, true}) {
                        Object colors = fromColors.invoke(null,
                                dark ? 0xff121212 : 0xfffafafa,
                                dark ? 0xff222222 : 0xffeeeeee,
                                dark ? 0xffeeeeee : 0xff202020,
                                dark ? 0xffaaaaaa : 0xff505050,
                                dark ? 0xff96c6ff : 0xff2159a0,
                                dark ? 0xff777777 : 0xff777777,
                                dark ? 0xffff8080 : 0xffaa0000);
                        setTokens.invoke(track, colors);
                        int surface = palette.getField("rowSurface").getInt(colors);
                        int accent = (Integer) ensure.invoke(null, palette.getField("accent").getInt(colors), surface, 3d);
                        int outline = (Integer) ensure.invoke(null, palette.getField("controlOutline").getInt(colors), surface, 3d);
                        assertEquals(255, surface >>> 24);
                        assertTrue((Double) contrast.invoke(null, accent, surface) >= 3d);
                        assertTrue((Double) contrast.invoke(null, outline, surface) >= 3d);
                        if (dark) {
                            assertNotEquals("actual themed surface must change", previousSurface, surface);
                            // The preceding light pass left an active RTL 40%
                            // rail. Theme change alone must repaint it now.
                            assertSamples(track, surface, accent);
                        }
                        previousSurface = surface;

                        rtl.setBoolean(null, false);
                        setPercent.invoke(track, -1);
                        assertBlank(track);
                        setPercent.invoke(track, 0);
                        assertSamples(track, surface, surface);
                        // Edge sample at rail center/top, away from both caps.
                        Bitmap zero = render(track);
                        try {
                            assertEquals(outline, zero.getPixel(width / 2, 0));
                        } finally {
                            zero.recycle();
                        }

                        setPercent.invoke(track, 40);
                        assertSamples(track, accent, surface);
                        rtl.setBoolean(null, true);
                        // No new percentage required: the same measured transfer
                        // must mirror according to Telegram's RTL locale flag.
                        assertSamples(track, surface, accent);

                        setPercent.invoke(track, 100);
                        assertSamples(track, accent, accent);
                        setPercent.invoke(track, -1);
                        assertBlank(track);
                        assertEquals(width, track.getMeasuredWidth());
                        assertEquals(height, track.getMeasuredHeight());
                        if (!dark) setPercent.invoke(track, 40); // retain measured RTL progress during palette change
                    }
                } finally {
                    rtl.setBoolean(null, originalRtl);
                }
                return null;
            });
            instrumentation.runOnMainSync(task);
            task.get();
        }
    }

    private static Bitmap render(View track) {
        Bitmap bitmap = Bitmap.createBitmap(track.getWidth(), track.getHeight(), Bitmap.Config.ARGB_8888);
        track.draw(new Canvas(bitmap));
        return bitmap;
    }

    private static void assertSamples(View track, int left, int right) {
        Bitmap bitmap = render(track);
        try {
            int middle = bitmap.getHeight() / 2;
            assertEquals("left rail center", left, bitmap.getPixel(bitmap.getWidth() / 5, middle));
            assertEquals("right rail center", right, bitmap.getPixel(bitmap.getWidth() * 4 / 5, middle));
        } finally {
            bitmap.recycle();
        }
    }

    private static void assertBlank(View track) {
        Bitmap bitmap = render(track);
        try {
            int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
            bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
            for (int pixel : pixels) {
                assertEquals("unknown progress must draw nothing", 0, pixel);
            }
        } finally {
            bitmap.recycle();
        }
    }
}
