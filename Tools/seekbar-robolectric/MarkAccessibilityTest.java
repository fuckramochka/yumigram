package org.telegram.ui.music;
import android.view.accessibility.AccessibilityNodeInfo;
import org.telegram.messenger.R;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=30, manifest=Config.NONE, application=android.app.Application.class)
public class MarkAccessibilityTest {
 @Test public void onlyCurrentMarksAppearAndSeekExactMilliseconds() {
  YumiSeekBar bar=new YumiSeekBar(RuntimeEnvironment.getApplication(),0xffffffff,true);
  long[] consumed={-1};
  bar.setListener(new YumiSeekBar.Listener() {
    public void onStartScrub() {}
    public void onScrub(float f,float p) {}
    public void onFinishScrub(float f) {}
    public boolean canSeekLocalMark(long ms){return ms==4123;}
    public boolean onAccessibilityLocalMark(long ms){consumed[0]=ms;return true;}
  });
  bar.setLocalMarks(new float[]{.12f,.8f},new long[]{4123,80000});
  AccessibilityNodeInfo node=bar.createAccessibilityNodeInfo();
  assertTrue(node.getActionList().stream().anyMatch(a->a.getId()==R.id.acc_action_local_audio_mark_1));
  assertFalse(node.getActionList().stream().anyMatch(a->a.getId()==R.id.acc_action_local_audio_mark_2));
  assertTrue(bar.performAccessibilityAction(R.id.acc_action_local_audio_mark_1,null));
  assertEquals(4123,consumed[0]);
  assertFalse(bar.performAccessibilityAction(R.id.acc_action_local_audio_mark_2,null));
  bar.setLocalMarks(new float[]{.31f},new long[]{4123});
  assertFalse(bar.performAccessibilityAction(R.id.acc_action_local_audio_mark_1,null));
  bar.createAccessibilityNodeInfo();
  assertTrue(bar.performAccessibilityAction(R.id.acc_action_local_audio_mark_1,null));
  bar.setLocalMarks(new float[0],new long[0]);
  assertFalse(bar.performAccessibilityAction(R.id.acc_action_local_audio_mark_1,null));
 }
}
