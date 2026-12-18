import org.telegram.messenger.*;
import org.telegram.messenger.yumigram.player.LocalAudioMarks;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.File;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=30, manifest=Config.NONE, application=android.app.Application.class)
public class LocalAudioMarksStorageTest {
 @Test public void boundedMarksMatchMessageAndCurrentOwnerNeverUsingBackupStorage() {
  ApplicationLoader.applicationContext=RuntimeEnvironment.getApplication();
  UserConfig.all[0].owner=100; UserConfig.all[1].owner=200;
  assertFalse(LocalAudioMarks.put(-1,100,3,1,9,10));
  assertFalse(LocalAudioMarks.put(0,100,3,-1,9,10));
  for(int i=1;i<=193;i++) assertTrue(LocalAudioMarks.put(0,100,3,i,9,i*10));
  assertEquals(0,LocalAudioMarks.get(0,100,3,1,9).length);
  assertArrayEquals(new long[]{20},LocalAudioMarks.get(0,100,3,2,9));
  assertEquals(0,LocalAudioMarks.get(0,100,4,2,9).length);
  assertEquals(0,LocalAudioMarks.get(0,100,3,2,8).length);
  assertEquals(0,LocalAudioMarks.get(1,200,3,2,9).length);
  assertTrue(new File(ApplicationLoader.applicationContext.getNoBackupFilesDir(),"local_audio_marks_0").isFile());
  UserConfig.all[0].owner=333;
  assertEquals(0,LocalAudioMarks.get(0,100,3,2,9).length);
  assertFalse(LocalAudioMarks.put(0,100,3,2,9,0));
  assertTrue(LocalAudioMarks.put(0,333,3,2,9,0));
  assertArrayEquals(new long[]{0},LocalAudioMarks.get(0,333,3,2,9));
  for (int i=1; i<=9; i++) assertTrue(LocalAudioMarks.put(0,333,3,2,9,i*3000));
  assertArrayEquals(new long[]{6000,9000,12000,15000,18000,21000,24000,27000},LocalAudioMarks.get(0,333,3,2,9));
  assertTrue(LocalAudioMarks.put(0,333,3,2,9,27100));
  assertArrayEquals(new long[]{6000,9000,12000,15000,18000,21000,24000,27100},LocalAudioMarks.get(0,333,3,2,9));
  UserConfig.all[0].owner=100;
  assertEquals(0,LocalAudioMarks.get(0,100,3,2,9).length);
 }
}
