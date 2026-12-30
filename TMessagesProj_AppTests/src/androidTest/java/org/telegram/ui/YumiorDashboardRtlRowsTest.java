package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;

import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/** Pure dashboard row construction on an actual attached Android window.
 * No account, playback, favorites or settings mutation. */
public class YumiorDashboardRtlRowsTest {
    @Test
    public void dashboardMetadataAndPinnedRowsUsePhysicalLocaleOrder() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        assertEquals("me.yumigram.app.web.pickerqa", target.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> task = new FutureTask<>(() -> {
                Class<?> dashboard = target.getClassLoader().loadClass("org.telegram.ui.YumiDashboard");
                Method header = dashboard.getDeclaredMethod("layoutNowPlayingHeader",
                        LinearLayout.class, ImageView.class, LinearLayout.class, TextView.class,
                        TextView.class, ImageView.class, boolean.class);
                Method pinned = dashboard.getDeclaredMethod("layoutPinnedRow",
                        LinearLayout.class, TextView.class, TextView.class, boolean.class);
                header.setAccessible(true);
                pinned.setAccessible(true);
                for (float scale : new float[]{1f, 2f}) {
                    Configuration configuration = new Configuration(target.getResources().getConfiguration());
                    configuration.fontScale = scale;
                    Context context = target.createConfigurationContext(configuration);
                    for (int widthDp : new int[]{320, 412}) {
                        for (boolean rtl : new boolean[]{false, true}) {
                            verifyHeader(host, context, header, widthDp, rtl);
                            verifyPinned(host, context, pinned, widthDp, rtl);
                        }
                    }
                }
                return null;
            });
            instrumentation.runOnMainSync(task);
            task.get();
        }
    }

    private static LinearLayout row(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        // App's manifest has supportsRtl=false. Physical ordering must not
        // rely on Android mirroring: start from the actual LTR framework root.
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        return row;
    }

    private static void measure(AttachedInterfaceTestHost host, View row, Context context, int widthDp) {
        host.attach(row);
        int width = Math.round(widthDp * context.getResources().getDisplayMetrics().density);
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        row.layout(0, 0, width, row.getMeasuredHeight());
        assertTrue(row.isAttachedToWindow());
        assertEquals(width, row.getMeasuredWidth());
        assertTrue(row.getMeasuredHeight() > 0);
    }

    private static void verifyHeader(AttachedInterfaceTestHost host, Context context, Method layout,
                                     int widthDp, boolean rtl) throws Exception {
        LinearLayout row = row(context);
        ImageView cover = new ImageView(context);
        ImageView toggle = new ImageView(context);
        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(context);
        TextView artist = new TextView(context);
        title.setSingleLine(true);
        artist.setSingleLine(true);
        title.setText("Track عنوان الموسيقى");
        artist.setText("اسم الفنان Artist");
        copy.addView(title, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        copy.addView(artist, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        layout.invoke(null, row, cover, copy, title, artist, toggle, rtl);
        measure(host, row, context, widthDp);
        assertEquals(View.LAYOUT_DIRECTION_LTR, row.getLayoutDirection());
        assertEquals(3, row.getChildCount());
        assertSame(rtl ? toggle : cover, row.getChildAt(0));
        assertSame(copy, row.getChildAt(1));
        assertSame(rtl ? cover : toggle, row.getChildAt(2));
        assertPhysicalOrder(rtl ? toggle : cover, copy, rtl ? cover : toggle, row.getMeasuredWidth());
        assertTrue("metadata has a measured positive width", copy.getWidth() > copy.getPaddingLeft() + copy.getPaddingRight());
        assertTrue("larger gap is adjacent to the cover", rtl ? copy.getPaddingRight() > copy.getPaddingLeft()
                : copy.getPaddingLeft() > copy.getPaddingRight());
        assertEquals("full toggle target", LinearLayout.LayoutParams.class, toggle.getLayoutParams().getClass());
        assertTrue(toggle.getWidth() > cover.getWidth());
        assertEquals(toggle.getWidth(), toggle.getHeight());
        assertAligned(title, rtl, false);
        assertAligned(artist, rtl, false);
    }

    private static void verifyPinned(AttachedInterfaceTestHost host, Context context, Method layout,
                                     int widthDp, boolean rtl) throws Exception {
        // Use the target app's class loader for its package-private native row.
        ClassLoader loader = layout.getDeclaringClass().getClassLoader();
        java.lang.reflect.Constructor<?> constructor = loader.loadClass("org.telegram.ui.YumiDashboard$PinnedRow")
                .getDeclaredConstructor(Context.class);
        constructor.setAccessible(true);
        LinearLayout row = (LinearLayout) constructor.newInstance(context);
        TextView title = new TextView(context);
        TextView state = new TextView(context);
        title.setTextSize(14);
        state.setTextSize(13);
        title.setText("Synthetic setting with a long title إعدادات");
        state.setText(rtl ? "مفعّل" : "Deaktiviert");
        layout.invoke(null, row, title, state, rtl);
        measure(host, row, context, widthDp);
        assertEquals(View.LAYOUT_DIRECTION_LTR, row.getLayoutDirection());
        assertEquals(2, row.getChildCount());
        View first = rtl ? state : title, last = rtl ? title : state;
        assertSame(first, row.getChildAt(0));
        assertSame(last, row.getChildAt(1));
        Class<?> tokens = loader.loadClass("org.telegram.ui.Components.yumior.YumiorTokens");
        int gapDp = tokens.getField("ROW_GAP_DP").getInt(null);
        Class<?> utilities = loader.loadClass("org.telegram.messenger.AndroidUtilities");
        int gap = (Integer) utilities.getMethod("dp", float.class).invoke(null, (float) gapDp);
        Class<?> geometry = loader.loadClass("org.telegram.ui.Components.yumior.YumiorDashboardLayout");
        Method capMethod = geometry.getMethod("pinnedStateMaxWidth", int.class, int.class, int.class, int.class);
        int cap = (Integer) capMethod.invoke(null, row.getMeasuredWidth(), row.getPaddingLeft(), row.getPaddingRight(), gap);
        assertEquals(row.getPaddingLeft(), first.getLeft());
        assertEquals(gap, last.getLeft() - first.getRight());
        assertEquals(row.getMeasuredWidth() - row.getPaddingRight(), last.getRight());
        assertTrue(title.getWidth() > 0 && state.getWidth() > 0);
        assertTrue(state.getWidth() <= cap);
        // Remeasure a deliberately wider localized state; the title still has room.
        state.setText(rtl ? "مفعّل مع إعداد طويل جدًا" : "Vollständig deaktiviert und nicht verfügbar");
        measure(host, row, context, widthDp);
        assertTrue(title.getWidth() > 0 && state.getWidth() > 0 && state.getWidth() <= cap);
        assertEquals(row.getPaddingLeft(), first.getLeft());
        assertEquals(gap, last.getLeft() - first.getRight());
        assertEquals(row.getMeasuredWidth() - row.getPaddingRight(), last.getRight());
        if (!rtl && widthDp == 320 && context.getResources().getConfiguration().fontScale >= 2f) {
            assertTrue("long localized state wraps at large text scale", state.getLineCount() > 1);
        }
        assertAligned(title, rtl, false);
        assertAligned(state, rtl, true);
    }

    private static void assertPhysicalOrder(View first, View middle, View last, int width) {
        assertEquals(0, first.getLeft());
        assertEquals(first.getRight(), middle.getLeft());
        assertEquals(middle.getRight(), last.getLeft());
        assertEquals(width, last.getRight());
    }

    private static void assertAligned(TextView text, boolean rtl, boolean trailing) {
        assertEquals(rtl != trailing ? Gravity.RIGHT : Gravity.LEFT, text.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK);
        assertEquals(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR, text.getTextDirection());
    }
}
