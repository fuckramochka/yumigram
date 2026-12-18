package org.telegram.ui.music;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.Locale;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
public class YumiMusicDockTabRobolectricTest {
    @Test
    public void oneNamedButtonRoutesKeyboardAndAccessibilityClick() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            TextView label = caption(activity, "Lyrics");
            YumiMusicDockTab tab = new YumiMusicDockTab(activity, label, 0xff181622,
                    new ColorDrawable(0xff181622), 20, 2);
            int[] clicks = {0};
            tab.setOnClickListener(v -> clicks[0]++);
            activity.setContentView(tab);
            assertTrue(tab.isAttachedToWindow());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, tab.getChildAt(0).getImportantForAccessibility());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, label.getImportantForAccessibility());

            var node = tab.createAccessibilityNodeInfo();
            try {
                assertEquals("android.widget.Button", node.getClassName().toString());
                assertEquals("Lyrics", node.getContentDescription().toString());
                assertTrue(node.isFocusable());
                assertTrue(node.isClickable());
                assertTrue(node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK));
            } finally {
                node.recycle();
            }

            tab.measure(View.MeasureSpec.makeMeasureSpec(66, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(50, View.MeasureSpec.EXACTLY));
            tab.layout(0, 0, 66, 50);
            assertTrue(tab.requestFocus());
            assertTrue(tab.isFocused());
            assertTrue(tab.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
            assertTrue(tab.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)));
            assertTrue(tab.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER)));
            org.robolectric.Shadows.shadowOf(activity.getMainLooper()).idle();
            assertEquals(2, clicks[0]);
        }
    }

    @Test
    public void lyricsQueueAndClosedHaveStableSizeAndOneSelectionInBothThemes() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            for (int ink : new int[]{0xff181622, 0xffffffff}) {
                Configuration config = new Configuration(activity.getResources().getConfiguration());
                config.fontScale = 2f;
                boolean rtl = ink == 0xffffffff;
                config.setLayoutDirection(Locale.forLanguageTag(rtl ? "ar" : "en"));
                Context context = activity.createConfigurationContext(config);
                TextView lyrics = caption(context, "Текст");
                TextView queue = caption(context, "Очередь");
                var lyricsTab = new YumiMusicDockTab(context, lyrics, ink, new ColorDrawable(ink), 20, 2);
                var queueTab = new YumiMusicDockTab(context, queue, ink, new ColorDrawable(ink), 20, 2);
                LinearLayout row = new LinearLayout(context);
                row.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                row.addView(lyricsTab, new LinearLayout.LayoutParams(0, 50, 1));
                row.addView(queueTab, new LinearLayout.LayoutParams(0, 50, 1));
                activity.setContentView(row);
                int width = View.MeasureSpec.makeMeasureSpec(132, View.MeasureSpec.EXACTLY);
                int height = View.MeasureSpec.makeMeasureSpec(50, View.MeasureSpec.EXACTLY);
                row.measure(width, height);
                row.layout(0, 0, 132, 50);
                int captionWidth = queue.getWidth();
                int captionHeight = queue.getHeight();
                float font = queue.getTextSize();

                lyricsTab.setPanelSelected(true);
                assertPanel(lyricsTab, lyrics, true, ink);
                assertPanel(queueTab, queue, false, ink);
                lyricsTab.setPanelSelected(false);
                queueTab.setPanelSelected(true);
                assertPanel(lyricsTab, lyrics, false, ink);
                assertPanel(queueTab, queue, true, ink);
                queueTab.setPanelSelected(false);
                assertPanel(lyricsTab, lyrics, false, ink);
                assertPanel(queueTab, queue, false, ink);

                row.measure(width, height);
                row.layout(0, 0, 132, 50);
                assertEquals(66, queueTab.getWidth());
                assertEquals(captionWidth, queue.getWidth());
                assertEquals(captionHeight, queue.getHeight());
                assertEquals(font, queue.getTextSize(), 0f);
            }
        }
    }

    private static TextView caption(Context context, String text) {
        TextView label = new TextView(context);
        label.setText(text);
        label.setTextSize(10f);
        return label;
    }

    private static void assertPanel(YumiMusicDockTab tab, TextView caption, boolean selected, int ink) {
        assertTrue(tab.isAttachedToWindow());
        var node = tab.createAccessibilityNodeInfo();
        try {
            assertEquals(selected, node.isSelected());
            assertFalse(node.isCheckable());
        } finally {
            node.recycle();
        }
        assertEquals(selected ? ink : (0xc3000000 | (ink & 0x00ffffff)), caption.getCurrentTextColor());
    }
}
