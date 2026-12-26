package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/**
 * Actual production status renderer and settings-only equalizer band layout,
 * attached to a signed-out isolated test window. Fixtures contain invented
 * byte counts and gain labels; no updater, network, token, audio session,
 * playback controller, preferences writes or credential access.
 */
public class YumiorStatusRenderingTest {
    @Test
    public void updateStatusAndNativeBandRenderAtPhoneWidths() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        assertEquals("Only the isolated QA package is allowed",
                "me.yumigram.app.web.pickerqa", target.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> run = new FutureTask<>(() -> {
                ClassLoader loader = target.getClassLoader();
                // Telegram manually mirrors locale layouts; the manifest disables
                // framework RTL. Temporarily set only this in-memory layout flag.
                Field localeRtl = loader.loadClass("org.telegram.messenger.LocaleController").getField("isRTL");
                boolean initialRtl = localeRtl.getBoolean(null);
                try {
                    for (boolean rtl : new boolean[]{false, true}) {
                        localeRtl.setBoolean(null, rtl);
                        for (boolean dark : new boolean[]{false, true}) {
                            for (int widthDp : new int[]{320, 412}) {
                                for (float scale : new float[]{1f, 2f}) {
                                    Context context = configuredContext(target, widthDp, scale, dark);
                                    verifyStatus(loader, context, widthDp, rtl, dark, host);
                                    verifyBand(loader, context, widthDp, rtl, host);
                                }
                            }
                        }
                    }
                } finally {
                    localeRtl.setBoolean(null, initialRtl);
                }
                return null;
            });
            instrumentation.runOnMainSync(run);
            run.get();
        }
    }

    private static Context configuredContext(Context target, int width, float scale, boolean dark) {
        Configuration config = new Configuration(target.getResources().getConfiguration());
        config.fontScale = scale;
        config.screenWidthDp = width;
        config.smallestScreenWidthDp = width;
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        return target.createConfigurationContext(config);
    }

    private static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    private static Object get(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws Exception {
        Method method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static void measure(View view, int width) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        assertEquals(width, view.getWidth());
        assertTrue(view.getHeight() > 0);
    }

    private static void inside(View child, ViewGroup parent) {
        assertTrue("child bounds must be contained by its measured parent",
                child.getLeft() >= 0 && child.getTop() >= 0
                        && child.getRight() <= parent.getWidth()
                        && child.getBottom() <= parent.getHeight());
    }

    private static void textNotClipped(TextView text) {
        assertNotNull("real Android text layout", text.getLayout());
        int last = text.getLayout().getLineCount() - 1;
        assertTrue(last >= 0);
        assertEquals("No ellipsis in real status or dB text", 0, text.getLayout().getEllipsisCount(last));
        assertTrue("All supplied text is visible", text.getLayout().getLineEnd(last) >= text.length());
        assertTrue("Text layout fits natural measured height",
                text.getLayout().getHeight() <= text.getHeight()
                        - text.getCompoundPaddingTop() - text.getCompoundPaddingBottom() + 1);
    }

    /** Supply a local theme, not the tester's stored or live Telegram theme. */
    private static Object themeProvider(ClassLoader loader, boolean dark) throws Exception {
        Class<?> theme = loader.loadClass("org.telegram.ui.ActionBar.Theme");
        Class<?> type = loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
        Map<Integer, Integer> colors = new HashMap<>();
        colors.put(theme.getField("key_windowBackgroundWhite").getInt(null), dark ? 0xff111216 : 0xfffafafa);
        colors.put(theme.getField("key_dialogBackground").getInt(null), dark ? 0xff202127 : 0xffffffff);
        colors.put(theme.getField("key_windowBackgroundWhiteBlackText").getInt(null), dark ? 0xffeeeeee : 0xff202124);
        colors.put(theme.getField("key_windowBackgroundWhiteGrayText").getInt(null), dark ? 0xff9c9fa5 : 0xff666a70);
        colors.put(theme.getField("key_windowBackgroundWhiteBlueText").getInt(null), dark ? 0xffb6a4f1 : 0xff6746a9);
        colors.put(theme.getField("key_windowBackgroundWhiteGrayText4").getInt(null), dark ? 0xff686a74 : 0xff777780);
        colors.put(theme.getField("key_text_RedRegular").getInt(null), dark ? 0xffff8e98 : 0xffb12839);
        return Proxy.newProxyInstance(loader, new Class[]{type}, (proxy, m, args) -> {
            switch (m.getName()) {
                case "getColor":
                case "getCurrentColor":
                case "getColorOrDefault":
                    return colors.getOrDefault((Integer) args[0], dark ? 0xff25262d : 0xfff3f3f4);
                case "isDark": return dark;
                case "isCompactMode":
                case "hasGradientService": return false;
                case "hashCode": return System.identityHashCode(proxy);
                case "equals": return proxy == args[0];
                case "toString": return "SyntheticYumiorTheme";
                default: return null;
            }
        });
    }

    private static void bind(Method bind, View hero, Class<?> stateType, String state,
                             String heading, String detail, int percent) throws Exception {
        Object selected = null;
        for (Object any : stateType.getEnumConstants()) {
            if (((Enum<?>) any).name().equals(state)) selected = any;
        }
        assertNotNull(state, selected);
        bind.invoke(hero, selected, heading, "v1.0 → v1.1", detail, percent);
    }

    private static void verifyStatus(ClassLoader loader, Context context, int widthDp,
                                     boolean rtl, boolean dark, AttachedInterfaceTestHost host) throws Exception {
        Class<?> heroType = loader.loadClass("org.telegram.ui.UpdateHero");
        Class<?> stateType = loader.loadClass("org.telegram.ui.UpdateHero$State");
        Class<?> providerType = loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
        Constructor<?> ctor = heroType.getDeclaredConstructor(Context.class, providerType);
        ctor.setAccessible(true);
        LinearLayout hero = (LinearLayout) ctor.newInstance(context, themeProvider(loader, dark));
        host.attach(hero);
        Method bind = method(heroType, "bind", stateType, String.class, String.class, String.class, int.class);
        LinearLayout card = (LinearLayout) get(hero, "statusCard");
        LinearLayout labels = (LinearLayout) get(hero, "labels");
        LinearLayout headerRow = (LinearLayout) get(hero, "headerRow");
        View icon = (View) get(hero, "icon");
        TextView title = (TextView) get(hero, "title");
        TextView subtitle = (TextView) get(hero, "subtitle");
        TextView detail = (TextView) get(hero, "detail");
        View track = (View) get(hero, "track");
        int width = dp(context, widthDp);

        bind(bind, hero, stateType, "DOWNLOADING", "Download", "12 MB", -1);
        measure(hero, width);
        assertEquals(View.VISIBLE, detail.getVisibility());
        assertEquals(View.INVISIBLE, track.getVisibility());
        assertEquals(-1, ((Integer) get(track, "percent")).intValue());
        assertTrue("Unknown rail reserves geometry", track.getHeight() > 0 && track.getWidth() > 0);
        int unknownHeight = hero.getHeight(), unknownTrackTop = track.getTop();
        assertEquals("No percentage invented", "12 MB", detail.getText().toString());
        assertTrackPixels(track, -1, rtl);
        for (int percent : new int[]{0, 25, 100}) {
            // Same short, genuine label geometry across the indeterminate→known
            // transition. No expectation of a fake percent in unknown mode.
            String value = percent + "%";
            bind(bind, hero, stateType, "DOWNLOADING", "Download", value, percent);
            measure(hero, width);
            assertEquals(unknownHeight, hero.getHeight());
            assertEquals(unknownTrackTop, track.getTop());
            assertEquals(View.VISIBLE, track.getVisibility());
            assertEquals(value, detail.getText().toString());
            assertTrackPixels(track, percent, rtl);
        }

        // Exercise the actual renderer against its localized, bounded
        // reserve samples and realistic mixed units. The measure-only
        // templates are intentionally supplied as synthetic text in this QA
        // test, never fabricated values in production.
        String longInfo = "99% · 812.5 MB / 820.0 MB · 6.1 MB/s · ≈ 1 min";
        String[] samples = (String[]) method(heroType, "transferLayoutSamples").invoke(null);
        for (String info : samples) {
            bind(bind, hero, stateType, "DOWNLOADING", "Download", info, 99);
            measure(hero, width);
            assertEquals("Reserved transfer height includes all localized sample shapes", unknownHeight, hero.getHeight());
            assertEquals("Rail remains in its original layout position", unknownTrackTop, track.getTop());
            assertEquals(info, detail.getText().toString());
            textNotClipped(detail);
        }
        bind(bind, hero, stateType, "DOWNLOADING", "Download", longInfo, 99);
        measure(hero, width);
        assertEquals(unknownHeight, hero.getHeight());
        assertEquals(unknownTrackTop, track.getTop());
        for (TextView text : new TextView[]{title, subtitle, detail}) textNotClipped(text);
        assertEquals(longInfo, detail.getText().toString());
        inside(card, hero);
        inside(headerRow, card);
        inside(labels, headerRow);
        inside(detail, card);
        inside(track, card);
        assertEquals("Transfer text receives the full card content width",
                card.getWidth() - card.getPaddingLeft() - card.getPaddingRight(), detail.getWidth());
        assertEquals("Icon mirrors actual locale order", rtl ? 1 : 0, headerRow.indexOfChild(icon));
        assertTrue("Track cannot overlap transfer text", track.getTop() >= detail.getBottom());
        android.view.accessibility.AccessibilityNodeInfo titleNode = title.createAccessibilityNodeInfo();
        try {
            assertNotNull(titleNode.getText());
            assertTrue("Status isn't hidden from assistive tech", titleNode.getText().length() > 0);
        } finally { titleNode.recycle(); }
        assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE, title.getAccessibilityLiveRegion());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, track.getImportantForAccessibility());

        int bg = ((GradientDrawable) card.getBackground()).getColor().getDefaultColor();
        Class<?> tokenType = loader.loadClass("org.telegram.ui.Components.yumior.YumiorTokens");
        Method contrast = tokenType.getMethod("contrast", int.class, int.class);
        for (TextView text : new TextView[]{title, subtitle, detail})
            assertTrue("Theme text contrast ≥4.5:1",
                    ((Double) contrast.invoke(null, text.getCurrentTextColor(), bg)) >= 4.5);
        for (String field : new String[]{"outline", "accent"})
            assertTrue("Rail ink contrast ≥3:1",
                    ((Double) contrast.invoke(null, (Integer) get(track, field), bg)) >= 3);

        for (String state : new String[]{"PAUSED", "ERROR"}) {
            bind(bind, hero, stateType, state, state.equals("PAUSED") ? "Paused" : "Retry", "25%", 25);
            measure(hero, width);
            assertEquals(View.VISIBLE, track.getVisibility());
            assertTrackPixels(track, 25, rtl);
            textNotClipped(detail);
        }
        bind(bind, hero, stateType, "VERIFYING", "Download", null, 100);
        measure(hero, width);
        assertEquals("Verification keeps transfer geometry without inventing completion", unknownHeight, hero.getHeight());
        assertEquals(unknownTrackTop, track.getTop());
        assertEquals(View.INVISIBLE, track.getVisibility());
        assertEquals("", detail.getText().toString());
        assertTrackPixels(track, -1, rtl);
        for (String state : new String[]{"READY", "CHECKING", "IDLE", "ERROR"}) {
            bind(bind, hero, stateType, state, state, null, -1);
            measure(hero, width);
            assertEquals("Non-transfer state must not show the old track: " + state,
                    View.GONE, track.getVisibility());
            assertEquals(View.GONE, detail.getVisibility());
            assertEquals("", detail.getText().toString());
        }
        // Render actual card through the native Canvas; no file capture.
        Bitmap bitmap = Bitmap.createBitmap(hero.getWidth(), hero.getHeight(), Bitmap.Config.ARGB_8888);
        try { hero.draw(new Canvas(bitmap)); } finally { bitmap.recycle(); }
    }

    private static void assertTrackPixels(View track, int percent, boolean rtl) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(track.getWidth(), track.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            track.draw(new Canvas(bitmap));
            int y = track.getHeight() / 2;
            int near = Math.max(1, track.getWidth() / 8);
            int far = track.getWidth() - 1 - near;
            int left = bitmap.getPixel(near, y), right = bitmap.getPixel(far, y);
            if (percent < 0) {
                assertEquals(0, Color.alpha(left));
                assertEquals(0, Color.alpha(right));
            } else {
                int accent = (Integer) get(track, "accent");
                int outline = (Integer) get(track, "outline");
                assertEquals(percent == 100 || (percent == 25 && !rtl) ? accent : outline, left);
                assertEquals(percent == 100 || (percent == 25 && rtl) ? accent : outline, right);
            }
        } finally { bitmap.recycle(); }
    }

    private static void verifyBand(ClassLoader loader, Context context, int widthDp,
                                   boolean rtl, AttachedInterfaceTestHost host) throws Exception {
        // The production private TideBandLayout used by actual settings EQ,
        // not YumiPlayerController.Curve (which would require audio hardware).
        Class<?> bandType = loader.loadClass("org.telegram.ui.YumiEqualizerView$TideBandLayout");
        Constructor<?> constructor = bandType.getDeclaredConstructor(Context.class, TextView.class,
                SeekBar.class, TextView.class, String[].class);
        constructor.setAccessible(true);
        TextView frequency = new TextView(context), gain = new TextView(context);
        SeekBar seek = new SeekBar(context);
        float labelSp = (Float) loader.loadClass("org.telegram.messenger.yumigram.style.UiStyleManager")
                .getMethod("scaledTextSize", float.class).invoke(null, 13f);
        for (TextView label : new TextView[]{frequency, gain}) {
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp);
            label.setFontFeatureSettings("tnum");
        }
        frequency.setText("16.0 kHz");
        gain.setText("+0.0 dB");
        seek.setMax(3000);
        seek.setProgress(1500);
        seek.setContentDescription("16.0 kHz, +0.0 dB");
        ViewGroup band = (ViewGroup) constructor.newInstance(context, frequency, seek, gain,
                new String[]{"-15.0 dB", "+15.0 dB", "+0.0 dB"});
        host.attach(band);
        int width = dp(context, widthDp - 32); // actual settings row content inset
        measure(band, width);
        assertEquals(3, band.getChildCount());
        assertEquals(dp(context, 48), seek.getHeight());
        assertTrue(seek.getWidth() >= dp(context, 112));
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, frequency.getImportantForAccessibility());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, gain.getImportantForAccessibility());
        assertEquals("16.0 kHz, +0.0 dB", seek.getContentDescription().toString());
        boolean horizontal = (Boolean) get(band, "horizontal");
        if (context.getResources().getConfiguration().fontScale >= 2f) {
            assertFalse("Large text must have the full-width slider below labels", horizontal);
            assertEquals(width, seek.getWidth());
        }
        assertEquals(rtl ? width : 0, rtl ? frequency.getRight() : frequency.getLeft());
        assertEquals(rtl ? 0 : width, rtl ? gain.getLeft() : gain.getRight());
        Rect stable = new Rect(seek.getLeft(), seek.getTop(), seek.getRight(), seek.getBottom());
        int height = band.getHeight();
        for (String label : new String[]{"-15.0 dB", "+1.0 dB", "+15.0 dB", "+0.0 dB"}) {
            gain.setText(label);
            measure(band, width);
            assertEquals("Native slider does not shift when gain digits change",
                    stable, new Rect(seek.getLeft(), seek.getTop(), seek.getRight(), seek.getBottom()));
            assertEquals(height, band.getHeight());
            textNotClipped(frequency);
            textNotClipped(gain);
            inside(frequency, band);
            inside(gain, band);
            inside(seek, band);
        }
        Bitmap bitmap = Bitmap.createBitmap(band.getWidth(), band.getHeight(), Bitmap.Config.ARGB_8888);
        try { band.draw(new Canvas(bitmap)); } finally { bitmap.recycle(); }
    }
}
