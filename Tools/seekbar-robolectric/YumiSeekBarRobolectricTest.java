package org.telegram.ui;
import android.content.Context;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import java.lang.reflect.Method;
import java.lang.reflect.InvocationTargetException;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=30, manifest=Config.NONE, application=android.app.Application.class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
public class YumiSeekBarRobolectricTest {
  @Test public void productionEventReplayInBothDirections() throws Throwable {
    Context ctx = RuntimeEnvironment.getApplication();
    org.telegram.messenger.AndroidUtilities.density = ctx.getResources().getDisplayMetrics().density;
    Method verify = YumiSeekBarInputTest.class.getDeclaredMethod("verify", Context.class, int.class);
    verify.setAccessible(true);
    for (int dir : new int[]{View.LAYOUT_DIRECTION_LTR,View.LAYOUT_DIRECTION_RTL}) {
      try { verify.invoke(null, ctx, dir); }
      catch (InvocationTargetException e) { throw e.getCause(); }
    }
  }
}
