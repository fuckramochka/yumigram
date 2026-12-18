package org.telegram.ui.music;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, qualifiers = "mdpi", manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class YumiMusicDockLayoutRobolectricTest {
    @Test
    public void allExistingCaptionsFitAtDoubleFontSizeWithoutNarrowingTheButtons() {
        for (String[] labels : new String[][]{
                {"Lyrics", "Library", "Queue", "Audio"},
                {"Текст", "Музыка", "Очередь", "Аудио"},
                {"Текст", "Музика", "Черга", "Аудіо"}
        }) {
            Fixture fixture = measure(2f, labels);
            for (int i = 0; i < labels.length; i++) {
                TextView caption = fixture.captions[i];
                assertNotNull(labels[i], caption.getLayout());
                assertTrue(labels[i] + " text clipped vertically",
                        caption.getLayout().getHeight() <= caption.getHeight());
                assertEquals(labels[i], 66, fixture.tabs[i].getWidth());
                assertTrue(labels[i], fixture.tabs[i].getHeight() >= 42);
            }
        }
    }

    @Test
    public void dockIndicatorFillsTheRowWithoutSizingItOrCoveringControls() {
        String[] labels = {"Текст", "Музыка", "Очередь", "Аудио"};
        Fixture normal = measure(1f, labels);
        Fixture large = measure(2f, labels);
        assertEquals(50, normal.dock.getHeight());
        assertTrue(large.dock.getHeight() > normal.dock.getHeight());
        for (Fixture fixture : new Fixture[]{normal, large}) {
            View indicator = fixture.dock.getIndicator();
            assertEquals(72, indicator.getWidth());
            assertEquals(4, indicator.getTop());
            assertEquals(fixture.dock.getHeight() - 8, indicator.getHeight());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, indicator.getImportantForAccessibility());
            assertTrue("No artwork space left", fixture.stage.getHeight() > 0);
            assertTrue(fixture.seek.getBottom() <= fixture.transport.getTop());
            assertEquals(fixture.transport.getBottom() + 4, fixture.dock.getTop());
            assertTrue("Home indicator below window", fixture.home.getBottom() <= 352);
        }
    }

    private static Fixture measure(float fontScale, String[] labels) {
        Context base = RuntimeEnvironment.getApplication();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.fontScale = fontScale;
        Context context = base.createConfigurationContext(config);

        // A compact body with the dock's actual margins/padding and weighted
        // center stage. Other player sections only supply their fixed bounds.
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(24, 6, 24, 8);
        body.addView(new View(context), -1, 24);
        body.addView(new View(context), -1, 60);
        View stage = new View(context);
        body.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1f));
        View seek = new View(context);
        body.addView(seek, -1, 30);
        body.addView(new View(context), -1, 18);
        body.addView(new View(context), -1, 28);
        View transport = new View(context);
        body.addView(transport, -1, 64);

        YumiMusicDockLayout dock = new YumiMusicDockLayout(context, 4, 42, 72);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(21f);
        pill.setColor(0x30202020);
        pill.setStroke(1, 0x70202020);
        dock.getIndicator().setBackground(pill);
        TextView[] captions = new TextView[labels.length];
        YumiMusicDockTab[] tabs = new YumiMusicDockTab[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView label = new TextView(context);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            label.setText(labels[i]);
            label.setTextSize(10f);
            captions[i] = label;
            tabs[i] = new YumiMusicDockTab(context, label, 0xff181622,
                    new ColorDrawable(0xff181622), 20, 2);
            dock.addTab(tabs[i]);
        }
        LinearLayout.LayoutParams dockPlacement = new LinearLayout.LayoutParams(-1, -2);
        dockPlacement.topMargin = 4;
        body.addView(dock, dockPlacement);
        View home = new View(context);
        body.addView(home, -1, 15);

        body.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY));
        body.layout(0, 0, 320, 360);
        return new Fixture(dock, stage, seek, transport, home, captions, tabs);
    }

    private record Fixture(YumiMusicDockLayout dock, View stage, View seek, View transport, View home,
                           TextView[] captions, YumiMusicDockTab[] tabs) {}
}
