package org.telegram.ui;

import android.app.Activity;
import android.os.Looper;
import java.time.Duration;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE, application = android.app.Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
public class YumiPlayerDialogRobolectricTest {
    private Activity activity;
    private ProductionDialogSlice.NotificationCenter bus;

    @Before public void setup() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        bus = ProductionDialogSlice.NotificationCenter.global;
        bus.listeners.clear();
        bus.additions = bus.removals = 0;
        ProductionDialogSlice.UserConfig.selectedAccount = 0;
    }

    @Test public void firstFrameIsScheduledWithoutASecondPlaybackEvent() {
        ProductionDialogSlice dialog = new ProductionDialogSlice(activity);
        try {
            dialog.show();
            assertTrue(dialog.isShowing());
            assertFalse("Android has not attached the window during onStart", dialog.showingDuringStart);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40));
            assertEquals("already-playing track gets a frame on first show", 1, dialog.frames);
        } finally {
            dialog.dismiss();
        }
        assertFalse(dialog.frameRunning);
    }

    @Test public void oldDialogUnsubscribesOnceAndCannotBeShownAgainAfterSwitch() {
        ProductionDialogSlice dialog = new ProductionDialogSlice(activity);
        dialog.paused = true;
        try {
            dialog.show();
            bus.switchAccount(0);
            assertTrue("same account is not an owner change", dialog.isShowing());
            bus.switchAccount(1);
            assertFalse("even a paused player closes on account change", dialog.isShowing());
            assertFalse(bus.listeners.contains(dialog));
            assertEquals(1, bus.additions);
            assertEquals(1, bus.removals);

            dialog.dismiss();
            bus.switchAccount(2);
            dialog.show();
            assertFalse("stale player must not attach again", dialog.isShowing());
            assertEquals(1, bus.removals);
            assertEquals(1, bus.additions);
        } finally {
            dialog.dismiss();
        }
    }
}
