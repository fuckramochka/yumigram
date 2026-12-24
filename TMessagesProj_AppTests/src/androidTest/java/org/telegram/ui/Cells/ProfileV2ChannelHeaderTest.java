package org.telegram.ui.Cells;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.Components.AnimatedTextView;

@RunWith(AndroidJUnit4.class)
public class ProfileV2ChannelHeaderTest {
    @Test
    public void longSubscriberCountAndLocalizedTitleStaySeparateInBothDirections() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            final boolean original = LocaleController.isRTL;
            try {
                TextView title = new TextView(context);
                title.setText("Very long localized channel title for testing");
                AnimatedTextView count = new AnimatedTextView(context);
                count.setText("123 456 789 subscribers with a long localized label", false);
                ProfileV2ChannelHeader header = new ProfileV2ChannelHeader(context, title, count);
                header.setSubscribersShown(true);
                for (boolean rtl : new boolean[]{false, true}) {
                    LocaleController.isRTL = rtl;
                    for (int width : new int[]{dp(240), dp(360), dp(600)}) {
                        header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                        header.layout(0, 0, width, header.getMeasuredHeight());
                        assertTrue(count.getWidth() <= width / 2);
                        assertTrue(title.getWidth() > 0);
                        if (rtl) {
                            assertEquals(dp(16), count.getLeft());
                            assertTrue(count.getRight() + dp(8) <= title.getLeft());
                            assertEquals(width - dp(16), title.getRight());
                        } else {
                            assertEquals(dp(16), title.getLeft());
                            assertTrue(title.getRight() + dp(8) <= count.getLeft());
                            assertEquals(width - dp(16), count.getRight());
                        }
                    }
                }
                header.setSubscribersShown(false);
                header.measure(View.MeasureSpec.makeMeasureSpec(dp(240), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                header.layout(0, 0, dp(240), header.getMeasuredHeight());
                assertEquals(View.GONE, count.getVisibility());
                assertEquals(dp(240) - 2 * dp(16), title.getWidth());
            } finally {
                LocaleController.isRTL = original;
            }
        });
    }
}
