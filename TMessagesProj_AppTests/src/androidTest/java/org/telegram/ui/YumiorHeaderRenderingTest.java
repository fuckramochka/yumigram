package org.telegram.ui;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.FutureTask;

import static org.junit.Assert.*;

/**
 * Exercises the production SimpleActionBar, RecyclerListView, native overscan
 * and Yumior header helper in an isolated attached Android window. This is
 * intentionally not an authenticated settings page or a screenshot mockup.
 * Synthetic view sizes/insets probe compact and rotated geometry without
 * changing device settings, the selected account, style, or language.
 */
public class YumiorHeaderRenderingTest {
    @Test
    public void opaqueHeaderAndNativeListViewportStayAligned() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context target = instrumentation.getTargetContext();
        assertEquals("Use only the isolated QA application",
                "me.yumigram.app.web.pickerqa", target.getPackageName());
        try (AttachedInterfaceTestHost host = AttachedInterfaceTestHost.launch(instrumentation)) {
            FutureTask<Void> checks = new FutureTask<>(() -> {
                // Telegram's manifest disables framework RTL. Exercise the
                // actual in-memory layout flag, not just a possibly ignored
                // View direction. Nothing is persisted or translated here.
                Field direction = target.getClassLoader().loadClass("org.telegram.messenger.LocaleController")
                        .getField("isRTL");
                boolean original = direction.getBoolean(null);
                try {
                    direction.setBoolean(null, false);
                    verify(target, host, 320, 640, 2f, false, true, true);
                    direction.setBoolean(null, true);
                    verify(target, host, 640, 320, 2f, true, true, false);
                    direction.setBoolean(null, false);
                    verify(target, host, 412, 800, 1f, false, false, true);
                } finally {
                    direction.setBoolean(null, original);
                }
                return null;
            });
            instrumentation.runOnMainSync(checks);
            checks.get();
        }
    }

    private static void verify(Context target, AttachedInterfaceTestHost host,
                               int widthDp, int heightDp, float fontScale,
                               boolean rtl, boolean occupiesStatus, boolean hub) throws Exception {
        Configuration configuration = new Configuration(target.getResources().getConfiguration());
        configuration.fontScale = fontScale;
        configuration.screenWidthDp = widthDp;
        configuration.screenHeightDp = heightDp;
        configuration.smallestScreenWidthDp = Math.min(widthDp, heightDp);
        configuration.orientation = widthDp > heightDp
                ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
        Context context = target.createConfigurationContext(configuration);
        int width = dp(context, widthDp);
        int height = dp(context, heightDp);
        ClassLoader loader = target.getClassLoader();
        Class<?> provider = loader.loadClass("org.telegram.ui.ActionBar.Theme$ResourcesProvider");
        Class<?> barType = loader.loadClass("org.telegram.ui.ActionBar.SimpleActionBar");
        Class<?> actionBar = loader.loadClass("org.telegram.ui.ActionBar.ActionBar");
        Class<?> listType = loader.loadClass("org.telegram.ui.Components.RecyclerListView");
        Class<?> continuity = loader.loadClass("org.telegram.ui.Components.yumior.YumiorHeaderContinuity");
        Class<?> overscan = loader.loadClass("org.telegram.utils.glass.BaseFragmentSimpleGlass");
        Class<?> androidUtilities = loader.loadClass("org.telegram.messenger.AndroidUtilities");
        int status = androidUtilities.getField("statusBarHeight").getInt(null);
        int toolbar = (int) actionBar.getMethod("getCurrentActionBarHeight").invoke(null);
        assertTrue("Native row exists", toolbar > 0);
        Method nativeInsets = overscan.getMethod("setListViewParams",
                ViewGroup.class, int.class, int.class, int.class, int.class);
        Method install = continuity.getMethod("install", barType, ViewGroup.class, provider);
        Method viewport = continuity.getMethod(hub ? "applyHubTopViewport" :
                "applyDetailTopViewport", barType, ViewGroup.class, int.class);

        ViewGroup header = (ViewGroup) barType.getConstructor(Context.class, provider)
                .newInstance(context, null);
        barType.getMethod("setOccupyStatusBar", boolean.class).invoke(header, occupiesStatus);
        barType.getMethod("setExtraHeight", int.class).invoke(header, dp(context, 6));
        barType.getMethod("setTitle", CharSequence.class).invoke(header, "Yumior");
        barType.getMethod("setBackButtonImage", int.class).invoke(header,
                loader.loadClass("org.telegram.messenger.R$drawable").getField("ic_ab_back").getInt(null));
        Object menu = barType.getMethod("createMenu").invoke(header);
        Object item = menu.getClass().getMethod("addItem", int.class, int.class).invoke(menu, 0,
                loader.loadClass("org.telegram.messenger.R$drawable").getField("outline_header_search").getInt(null));
        item.getClass().getMethod("setIsSearchField", boolean.class).invoke(item, true);

        RecyclerView list = (RecyclerView) listType.getConstructor(Context.class, provider)
                .newInstance(context, null);
        LinearLayoutManager manager = new LinearLayoutManager(context);
        list.setLayoutManager(manager);
        SampleRows rows = new SampleRows();
        list.setAdapter(rows);
        list.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(0xff203020);
        root.addView(list, new FrameLayout.LayoutParams(-1, -1));
        root.addView(header, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        host.attach(root);
        assertTrue(header.isAttachedToWindow());
        assertTrue(list.isAttachedToWindow());

        // BaseFragment's native inset pass followed by the production scoped
        // conversion. The header helper must normalize the original overscan.
        int systemTop = occupiesStatus ? status : 0;
        int bottom = dp(context, 24);
        int left = dp(context, 6), right = dp(context, 11);
        int dock = dp(context, 18);
        int expectedPadding = hub ? 0 :
                (int) androidUtilities.getMethod("dp", float.class).invoke(null, 8f);
        applyNativeThenYumior(nativeInsets, install, viewport, header, list, systemTop, status,
                occupiesStatus, toolbar, bottom, dock, left, right);
        measure(root, width, height);
        assertGeometry(root, header, list, toolbar + systemTop, expectedPadding, left, right);
        assertEquals("Decorative extra height removed", 0,
                (int) barType.getMethod("getExtraHeight").invoke(header));
        assertTrue(header.getBackground() instanceof ColorDrawable);
        assertEquals("No translucent strip over the banner", 255,
                Color.alpha(((ColorDrawable) header.getBackground()).getColor()));
        assertTrue(list.getClipToPadding());
        assertTrue(list.isVerticalScrollBarEnabled());
        assertTrue(list.isScrollbarFadingEnabled());
        assertEquals(View.SCROLLBARS_INSIDE_OVERLAY, list.getScrollBarStyle());
        boolean nativeRtl = loader.loadClass("org.telegram.messenger.LocaleController")
                .getField("isRTL").getBoolean(null);
        assertEquals("Native locale-direction fixture is actually active", rtl, nativeRtl);
        final int expectedScrollbar = rtl ? View.SCROLLBAR_POSITION_LEFT : View.SCROLLBAR_POSITION_RIGHT;
        assertEquals("Native scrollbar follows the actual locale direction",
                expectedScrollbar, list.getVerticalScrollbarPosition());

        View first = manager.findViewByPosition(0);
        assertNotNull("The real first row is laid out", first);
        assertEquals("First row starts below opaque header", list.getPaddingTop(), first.getTop());
        assertTrue("First row has nonzero measured content", first.getMeasuredHeight() > 0);
        TextView label = (TextView) first;
        assertNotNull(label.getLayout());
        assertTrue("No vertically clipped large-font text",
                label.getLayout().getHeight() <= label.getHeight() - label.getPaddingTop() - label.getPaddingBottom());
        drawOpaqueHeader(root, header);

        manager.scrollToPositionWithOffset(7, 0);
        measure(root, width, height);
        View anchor = manager.findViewByPosition(7);
        assertNotNull("Scrolled row is actually present", anchor);
        int anchorOffset = anchor.getTop() - list.getPaddingTop();
        Object background = header.getBackground();
        for (int i = 0; i < 3; ++i) {
            applyNativeThenYumior(nativeInsets, install, viewport, header, list, systemTop, status,
                    occupiesStatus, toolbar, bottom, dock, left, right);
            measure(root, width, height);
            assertGeometry(root, header, list, toolbar + systemTop, expectedPadding, left, right);
            assertEquals("Inset replay retains locale scrollbar edge",
                    expectedScrollbar, list.getVerticalScrollbarPosition());
            assertSame("Repeated attach/inset does not replace unchanged background",
                    background, header.getBackground());
            View still = manager.findViewByPosition(7);
            assertNotNull("Inset replay preserves the actual scroll anchor", still);
            assertEquals(anchorOffset, still.getTop() - list.getPaddingTop());
        }

        // Probe a local display cutout/inset distinct from the global
        // statusBarHeight. Before the scoped correction the list's top
        // moved but the native bar and all toolbar controls stayed above it.
        // Exercise both a status-occupying header and a pane without one,
        // then replay the original inset to ensure there is no stale gap.
        int largerTop = systemTop + dp(context, 12);
        Field backField = barType.getDeclaredField("backButton");
        backField.setAccessible(true);
        View back = (View) backField.get(header);
        for (int localTop : new int[]{largerTop, largerTop, systemTop}) {
            applyNativeThenYumior(nativeInsets, install, viewport, header, list, localTop, status,
                    occupiesStatus, toolbar, bottom, dock, left, right);
            measure(root, width, height);
            int nativeTop = occupiesStatus ? Math.max(status, localTop) : localTop;
            assertGeometry(root, header, list, toolbar + nativeTop, expectedPadding, left, right);
            assertEquals("The real toolbar button follows the safe local inset",
                    nativeTop + (toolbar - back.getMeasuredHeight()) / 2, back.getTop());
            assertSame(background, header.getBackground());
            drawOpaqueHeader(root, header);
            View still = manager.findViewByPosition(7);
            assertNotNull("Local cutout replay preserves the scroll anchor", still);
            assertEquals(anchorOffset, still.getTop() - list.getPaddingTop());
        }

        // Open real toolbar search without requesting the system keyboard.
        // Resizing the test viewport models a short IME/multiwindow viewport;
        // it doesn't claim a physical keyboard or device rotation occurred.
        assertEquals(true, barType.getMethod("openSearchField", boolean.class, boolean.class)
                .invoke(header, false, false));
        barType.getMethod("setSearchFieldText", CharSequence.class).invoke(header, "style");
        EditText field = (EditText) barType.getMethod("getSearchField").invoke(header);
        assertTrue((boolean) barType.getMethod("isSearchFieldVisible").invoke(header));
        assertEquals("style", field.getText().toString());
        assertTrue(field.isAttachedToWindow());
        // Rebind a fixture result set in the actual RecyclerView while
        // search is expanded. This exercises measured results, not the user's
        // real settings registry, preferences or plugins.
        rows.showResults(true);
        manager.scrollToPositionWithOffset(0, 0);
        int smallerHeight = Math.max(toolbar + systemTop + dp(context, 100), height - dp(context, 80));
        int resizedBottom = dp(context, 42);
        applyNativeThenYumior(nativeInsets, install, viewport, header, list, systemTop, status,
                occupiesStatus, toolbar, resizedBottom, dock, left, right);
        measure(root, width, smallerHeight);
        assertGeometry(root, header, list, toolbar + systemTop, expectedPadding, left, right);
        assertEquals("Search resize retains locale scrollbar edge",
                expectedScrollbar, list.getVerticalScrollbarPosition());
        assertTrue("Search gets real width even in a 320dp viewport", field.getWidth() > 0);
        View result = manager.findViewByPosition(0);
        assertNotNull("Filtered result is laid out", result);
        assertEquals(list.getPaddingTop(), result.getTop());
        assertEquals("style", field.getText().toString());
        assertTrue((boolean) barType.getMethod("isSearchFieldVisible").invoke(header));
        barType.getMethod("closeSearchField", boolean.class).invoke(header, false);
        rows.showResults(false);
        manager.scrollToPositionWithOffset(0, 0);
        measure(root, width, height);
        assertFalse((boolean) barType.getMethod("isSearchFieldVisible").invoke(header));
        assertGeometry(root, header, list, toolbar + systemTop, expectedPadding, left, right);
        assertEquals(expectedScrollbar, list.getVerticalScrollbarPosition());
    }

    private static void applyNativeThenYumior(Method nativeInsets, Method install, Method viewport,
                                             ViewGroup header, RecyclerView list, int systemTop, int status,
                                             boolean occupiesStatus, int toolbar, int bottom, int dock,
                                             int left, int right) throws Exception {
        nativeInsets.invoke(null, list, occupiesStatus ? Math.max(status, systemTop) : systemTop,
                bottom, toolbar, 0);
        FrameLayout.LayoutParams margins = (FrameLayout.LayoutParams) list.getLayoutParams();
        int bottomMargin = margins.bottomMargin;
        // Existing caller-owned horizontal/dock reserves must be preserved,
        // not re-applied or inferred by the helper.
        margins.leftMargin = left;
        margins.rightMargin = right;
        list.setPadding(left, list.getPaddingTop(), right, list.getPaddingBottom() + dock);
        int bottomPadding = list.getPaddingBottom();
        install.invoke(null, header, list, null);
        viewport.invoke(null, header, list, systemTop);
        assertEquals(bottomMargin, margins.bottomMargin);
        assertEquals(bottomPadding, list.getPaddingBottom());
        assertEquals(left, list.getPaddingLeft());
        assertEquals(right, list.getPaddingRight());
        assertEquals(left, margins.leftMargin);
        assertEquals(right, margins.rightMargin);
    }

    private static void assertGeometry(FrameLayout root, ViewGroup header, RecyclerView list,
                                       int top, int padding, int left, int right) {
        assertEquals("Native header bottom", top, header.getBottom());
        assertEquals("Physical viewport starts below header", top, list.getTop());
        assertEquals("Stable top padding on every pass", padding, list.getPaddingTop());
        assertEquals(left, list.getLeft());
        assertEquals(root.getWidth() - right, list.getRight());
        assertTrue("Usable scroll viewport", list.getHeight() > list.getPaddingTop() + list.getPaddingBottom());
        assertEquals("Bottom reserve remains physically scrollable",
                root.getHeight() - ((FrameLayout.LayoutParams) list.getLayoutParams()).bottomMargin,
                list.getBottom());
    }

    private static void drawOpaqueHeader(FrameLayout root, View header) {
        Bitmap picture = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            root.draw(new Canvas(picture));
            int expected = ((ColorDrawable) header.getBackground()).getColor();
            // The very last header pixel just above the first row must be its
            // solid surface, rather than scrolled content or a transparent seam.
            assertEquals(expected, picture.getPixel(0, header.getBottom() - 1));
        } finally {
            picture.recycle();
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static void measure(View root, int width, int height) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private static final class SampleRows extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private boolean results;

        void showResults(boolean value) {
            results = value;
            notifyDataSetChanged();
        }

        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
            TextView label = new TextView(parent.getContext());
            int padding = dp(parent.getContext(), 16);
            label.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            label.setPadding(padding, padding, padding, padding);
            label.setMinimumHeight(dp(parent.getContext(), 64));
            label.setTextSize(18);
            label.setSingleLine(false);
            return new RecyclerView.ViewHolder(label) {};
        }

        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            ((TextView) holder.itemView).setText(results ? "Matching settings result " + position
                    : position == 0 ? "Yumior appearance and interface settings"
                    : "Sample settings row " + position);
        }

        @Override public int getItemCount() { return results ? 2 : 32; }
    }
}
