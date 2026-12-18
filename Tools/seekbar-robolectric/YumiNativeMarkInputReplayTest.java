package org.telegram.ui;

import android.content.Context;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE, application = android.app.Application.class)
public class YumiNativeMarkInputReplayTest {
    @Test public void exactDeviceTestCasesOnOfflineFramework() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        org.telegram.messenger.AndroidUtilities.density = context.getResources().getDisplayMetrics().density;
        YumiSeekBarInputTest.verifyLocalMarks(context, View.LAYOUT_DIRECTION_LTR);
        YumiSeekBarInputTest.verifyLocalMarks(context, View.LAYOUT_DIRECTION_RTL);
    }
}
