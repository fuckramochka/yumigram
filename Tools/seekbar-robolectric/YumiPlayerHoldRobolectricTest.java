import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.time.Duration;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=30, manifest=Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
public class YumiPlayerHoldRobolectricTest {
 static class MessageObject {}
 static class TrackSeekGesture {
  static boolean isCurrent(MessageObject target, MessageObject bound, MessageObject active){return target==bound && target==active;}
 }
 static class Media {
  long position=20000; MessageObject playing;
  MessageObject getPlayingMessageObject(){return playing;}
  long getProgressMs(MessageObject p){return position;}
  boolean seekToProgressMs(MessageObject p,long ms){position=ms;return true;}
 }
 static class Slice extends Dialog {
  MessageObject song=new MessageObject();
  Media media=new Media();
  TextView scrubHint;
  Handler repeatSeekHandler=new Handler(Looper.getMainLooper());
  static class Clock { void anchor(long position, long uptime) {} }
  Clock positionClock=new Clock();
  Slice(Activity a){super(a);media.playing=song;scrubHint=new TextView(a);}
  long displayedDurationMs(){return 100000;}
  void restoreScrubPosition(){}
  void updateTimestamps(long ms,boolean force){}
    long fastSeekGeneration;
    // @PRODUCTION_HOLD_SEEK@
 }
 @Test public void accessibleAndPhysical() {
  Activity a=Robolectric.buildActivity(Activity.class).setup().get();
  Slice d=new Slice(a); Button b=new Button(a);d.setContentView(b);d.show();d.attachHoldFastSeek(b,10000);
  assertFalse(b.isPressed());
  assertTrue(b.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK,null));
  assertEquals(30000,d.media.position);
  assertEquals(View.VISIBLE, d.scrubHint.getVisibility());
  Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
  assertTrue(b.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK,null));
  assertEquals(40000,d.media.position);
  Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(150));
  assertEquals(View.VISIBLE, d.scrubHint.getVisibility());
  Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(190));
  assertEquals(View.INVISIBLE, d.scrubHint.getVisibility());
  assertEquals(40000,d.media.position);
  d.media.position=30000;
  b.setPressed(true);assertTrue(b.performLongClick());assertEquals(40000,d.media.position);
  Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350));assertEquals(50000,d.media.position);
  b.setPressed(false);Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));assertEquals(50000,d.media.position);
  b.setPressed(true);assertTrue(b.performLongClick());assertEquals(60000,d.media.position);
  d.media.playing=new MessageObject();Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));assertEquals(60000,d.media.position);
  d.media.playing=d.song;assertTrue(b.performLongClick());assertEquals(70000,d.media.position);
  d.dismiss();Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));assertEquals(70000,d.media.position);
 }
}
