#!/usr/bin/env python3
"""Exercise the actual extracted update-page capture/ownership/poll methods.
Fake metadata only; never accesses credentials, storage, services or network."""
from pathlib import Path
import os, subprocess, tempfile, shutil
ROOT=Path(__file__).resolve().parents[2]
UI=ROOT/'TMessagesProj/src/main/java/org/telegram/ui'
source=(UI/'YumiUpdateActivity.java').read_text()
def extract(n):
    start=source.index(n);end=source.index('{',start)+1;depth=1
    while depth:
        depth+=(source[end]=='{')-(source[end]=='}');end+=1
    return source[start:end]
capture=extract('private static final class DownloadRead')
# Every potentially durable read is scoped to the worker capture.
for call in ('getPausedDownload(context)','getDownloadSnapshot(expected)','getDownloadSnapshot(paused)','getDownloadedApk(expected)','hasFailedDownload(context, expected)','hasRestorableDownload(context, expected)'):
    assert call in capture and source.count(call)==1,call
assert 'globalQueue.postRunnable' in extract('private void syncDownloadState(')
assert 'WeakReference<YumiUpdateActivity>' in extract('private void syncDownloadState(')
for method in ('public View createView(','public void onResume(','public void onPause(','public void onFragmentDestroy('):
    assert 'invalidateDownloadRead()' in extract(method)
click=extract('protected void onClick(')
assert 'if (!downloadStateKnown || installTarget == null) { syncDownloadState(); return; }' in click
assert click.count('YumiUpdateDownloadService.start(getParentActivity(), installTarget)')==1
assert click.count('YumiUpdateManager.pauseDownload(pauseTarget)')==1
assert click.count('YumiUpdateDownloadService.cancel(getParentActivity(), cancelTarget)')==1
assert click.count('YumiUpdateDownloadService.cancel(getParentActivity(), paused)')==1
assert click.count('YumiUpdateManager.installApk(getParentActivity(), readyApkFile)')==1
assert 'YumiUpdateManager.UpdateInfo installTarget = actionTarget(item, false)' in click
assert 'YumiUpdateManager.UpdateInfo cancelTarget = actionTarget(item, false)' in click
assert 'YumiUpdateManager.UpdateInfo paused = actionTarget(item, true)' in click
assert 'if (!YumiUpdateDownloadService.cancel(getParentActivity(), cancelTarget))' in click
assert 'if (!YumiUpdateDownloadService.cancel(getParentActivity(), paused))' in click
assert 'notifyBlockedDownload = true' in click and 'preparingDownload = true' in click
assert 'invalidateDownloadRead()' in extract('private static void checkForStableUpdate(')
form=extract('private void showDeveloperTokenDialog(')
assert form.count('new AlertDialog.Builder(ctx)')==1
assert form.count('YumiDevUpdateManager.setToken(input.getText().toString())')==1
assert 'setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD)' in form
assert 'setSaveEnabled(false)' in form and 'setFreezesText(false)' in form
assert 'dialogInput(' in form and 'input.setError(' in form and 'input.getText().clear()' in form
assert 'setOnShowListener' in form and 'setPositiveButton(YumiLocale.getString(R.string.Save), null)' in form
fixture=r'''
import java.io.File;
import java.util.*;
import java.lang.ref.WeakReference;
class YumiUpdateActivity {
 static int checks;
 static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
 static class TextUtils {
  static boolean equals(CharSequence a,CharSequence b){return Objects.equals(a,b);}
  static boolean isEmpty(CharSequence a){return a==null||a.length()==0;}
 }
 static class Context {Context getApplicationContext(){return this;}}
 static class AndroidUtilities {
  static ArrayDeque<Runnable> ui=new ArrayDeque<>();
  static void runOnUIThread(Runnable r){ui.add(r);}
  static String formatFileSize(long bytes){return Long.toString(bytes);}
 }
 static class YumiUpdateManager {
  static class UpdateInfo {String tagName,sha256;UpdateInfo(String t,String h){tagName=t;sha256=h;}}
  static class DownloadSnapshot {
   String tag,sha256;long bytes,total;boolean active,paused,verifying;
   DownloadSnapshot(String t,String h,long b,long n,boolean a,boolean p,boolean v){tag=t;sha256=h;bytes=b;total=n;active=a;paused=p;verifying=v;}
  }
  static DownloadSnapshot live=idle, restored=idle;
  static File ready;
  static int scans,stats;
  static DownloadSnapshot getDownloadSnapshot(){return live;}
  static DownloadSnapshot getDownloadSnapshot(UpdateInfo u){worker();scans++;return restored;}
  static File getDownloadedApk(UpdateInfo u){worker();stats++;return ready;}
  static boolean isDownloading(){return live.active;}
 }
 static class YumiUpdateDownloadService {
  static YumiUpdateManager.UpdateInfo paused;
  static int preferences;
  static boolean failed,restorable,throwRead;
  static YumiUpdateManager.UpdateInfo getPausedDownload(Context c){worker();preferences++;if(throwRead)throw new RuntimeException();return paused;}
  static boolean hasFailedDownload(Context c,YumiUpdateManager.UpdateInfo e){worker();preferences++;return failed;}
  static boolean hasRestorableDownload(Context c,YumiUpdateManager.UpdateInfo e){worker();preferences++;return restorable;}
 }
 static void worker(){check(org.telegram.messenger.Utilities.globalQueue.inWorker,"durable read not in UI");}
 static final YumiUpdateManager.DownloadSnapshot idle=new YumiUpdateManager.DownloadSnapshot("", "",0,0,false,false,false);
 static YumiUpdateManager.DownloadSnapshot state(String tag,String sha,long bytes,boolean active,boolean paused){
  return new YumiUpdateManager.DownloadSnapshot(tag,sha,bytes,1000,active,paused,false);
 }
 static class ListView {
  Runnable task; int posts;
  void removeCallbacks(Runnable r){if(task==r)task=null;}
  void postDelayed(Runnable r,long delay){check(delay==500,"poll delay");task=r;posts++;}
 }
 static class R {static class raw {static int chats_infotip;} static class string {static int YumiUpdateDifferentPaused=1,YumiUpdateDifferentDownload=2,YumiUpdateSeconds=3;}}
 static class YumiLocale {static String formatString(String a,int b,Object... args){return a+Arrays.toString(args);}static String getString(int r){return "/s";}}
 static class BulletinFactory {static int count; static BulletinFactory of(YumiUpdateActivity a){return new BulletinFactory();} BulletinFactory createSimpleBulletin(int r,String s){check(s!=null&&!s.isEmpty(),"real bulletin");return this;}void show(){count++;}}
 static class YumiTransferPresentation {static int percent(long b,long t){return t<1?-1:(int)(b*100/t);}static long safeBytes(long b){return Math.max(0,b);}}
 boolean downloadUiAttached=true, actions, downloadReadInFlight, downloadStateKnown, notifyBlockedDownload, preparingDownload;
 long downloadReadGeneration,downloadReadRetryUntil,resumePollUntil;
 boolean downloadPaused,downloadFailed,verifying;
 String otherDownloadInfo,downloadProgress;
 long pausedDownloadBytes,pausedDownloadTotal,speedSampleTime,speedSampleBytes,lastSpeedBytesPerSecond,lastProgressRenderTime;
 int lastRenderedProgress=-1, renders;
 YumiUpdateManager.UpdateInfo updateInfo=new YumiUpdateManager.UpdateInfo("A","aaa"),otherPausedAsset;
 File readyApkFile;
 Context context=new Context(); Object fragmentView=new Object();
 ListView listView=new ListView(); final Runnable downloadStatePoll=this::syncDownloadState;
 Context getParentActivity(){return context;}
 void updateList(){renders++;}
 METHODS
 static void drain(){org.telegram.messenger.Utilities.globalQueue.step();AndroidUtilities.ui.removeFirst().run();}
 void poll(){Runnable r=listView.task;listView.task=null;if(r!=null)r.run();}
 static int queued(){return org.telegram.messenger.Utilities.globalQueue.tasks.size();}
 public static void main(String[] args) {
  android.os.SystemClock.now=100;
  YumiUpdateActivity a=new YumiUpdateActivity();a.invalidateDownloadRead();
  YumiUpdateManager.restored=state("A","aaa",0,false,false);YumiUpdateManager.ready=new File("fake_A.apk");
  a.syncDownloadState();a.syncDownloadState();check(queued()==1,"one in-flight read");drain();
  check(a.downloadStateKnown&&a.readyApkFile.equals(YumiUpdateManager.ready),"accepted ready metadata");
  check(a.renders==1&&a.listView.task==null,"idle no repeat scan");
  a.syncDownloadState();drain();check(a.renders==1,"identical idle did not redraw");
  YumiUpdateManager.ready=null;YumiUpdateManager.live=state("A","aaa",100,true,false);
  int reads=YumiUpdateManager.scans+YumiUpdateManager.stats+YumiUpdateDownloadService.preferences;
  a.syncDownloadState();drain();
  check(a.readyApkFile==null&&a.lastRenderedProgress==10&&a.downloadProgress!=null,"active actual progress");
  check(YumiUpdateManager.scans+YumiUpdateManager.stats+YumiUpdateDownloadService.preferences==reads,"active no disk reads");
  int oldRender=a.renders;a.poll();drain();check(a.renders==oldRender,"same active progress no adapter update");
  // Worker saw active but it finished before UI callback: retry for real ready path.
  a.poll();org.telegram.messenger.Utilities.globalQueue.step();
  YumiUpdateManager.live=idle;YumiUpdateManager.ready=new File("fake_A_done.apk");
  AndroidUtilities.ui.removeFirst().run();check(queued()==1,"finish supersedes old active result");
  drain();check(a.readyApkFile.equals(YumiUpdateManager.ready)&&a.downloadProgress==null,"real ready");
  // Worker scanned old release, a new release is selected before delivery.
  a.syncDownloadState();org.telegram.messenger.Utilities.globalQueue.step();
  a.invalidateDownloadRead();a.updateInfo=new YumiUpdateManager.UpdateInfo("B","bbb");
  YumiUpdateManager.ready=null;YumiUpdateManager.restored=state("B","bbb",400,false,true);
  YumiUpdateDownloadService.failed=true;
  AndroidUtilities.ui.removeFirst().run();check(queued()==1&&!a.downloadStateKnown,"reject old release result");
  drain();check(a.downloadPaused&&a.downloadFailed&&a.pausedDownloadBytes==400&&a.readyApkFile==null,"real paused result");
  // Different persisted asset blocks, exact captured metadata used in bulletin.
  YumiUpdateDownloadService.paused=new YumiUpdateManager.UpdateInfo("A","aaa");
  YumiUpdateManager.restored=state("A","aaa",220,false,true);
  a.invalidateDownloadRead();a.notifyBlockedDownload=true;a.syncDownloadState();drain();
  check(a.otherPausedAsset==YumiUpdateDownloadService.paused&&a.otherDownloadInfo.contains("A"),"other paused asset");
  check(BulletinFactory.count==1&&!a.notifyBlockedDownload,"only valid blocker bulletin");
  // Pausing fragment retires even a completed worker. Resume schedules fresh.
  a.syncDownloadState();org.telegram.messenger.Utilities.globalQueue.step();
  a.downloadUiAttached=false;a.invalidateDownloadRead();int render=a.renders;
  AndroidUtilities.ui.removeFirst().run();check(a.renders==render&&queued()==0,"hidden callback retired");
  a.downloadUiAttached=true;a.invalidateDownloadRead();a.syncDownloadState();drain();
  // A real accepted start has a preparing state during service reservation.
  YumiUpdateDownloadService.paused=null;YumiUpdateDownloadService.failed=false;
  YumiUpdateManager.restored=state("B","bbb",0,false,false);
  a.invalidateDownloadRead();a.preparingDownload=true;a.downloadProgress="preparing";a.resumePollUntil=5100;
  a.syncDownloadState();drain();check(a.preparingDownload&&"preparing".equals(a.downloadProgress),"preparing not false idle");
  YumiUpdateManager.live=state("B","bbb",120,true,false);a.poll();drain();check(!a.preparingDownload&&a.lastRenderedProgress==12,"real service begins");
  // A new live job appearing after disk scan takes precedence immediately.
  a.invalidateDownloadRead();YumiUpdateManager.live=idle;a.syncDownloadState();org.telegram.messenger.Utilities.globalQueue.step();
  YumiUpdateManager.live=state("B","bbb",333,true,false);AndroidUtilities.ui.removeFirst().run();
  check(a.lastRenderedProgress==33&&!a.downloadPaused,"latest live beats durable scan");
  // Error does not synthesize a state, bounded retry ends.
  a.invalidateDownloadRead();YumiUpdateManager.live=idle;YumiUpdateDownloadService.throwRead=true;
  a.resumePollUntil=0;a.syncDownloadState();drain();check(!a.downloadStateKnown&&a.listView.task!=null,"retry read failure");
  android.os.SystemClock.now=6000;a.poll();drain();check(a.listView.task==null,"bounded failed read retry");
  System.out.println("PASS "+checks+" extracted update metadata/ownership/poll assertions");
 }
}
'''
methods='\n'.join(extract(n) for n in ('private static final class DownloadRead','private static boolean sameAsset(','private static boolean sameIdleObservation(','private void syncDownloadState(','private void finishDownloadRead(','private void scheduleDownloadPoll(','private void invalidateDownloadRead(','private void applyDownloadState(','private static String formatTransferBytes(','private boolean canUpdateDownloadUi('))
fixture=fixture.replace(' METHODS',methods)
jdk=Path(os.environ.get('JAVA_HOME',str(ROOT.parent/'T8-QA/jdk')))
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else shutil.which('java')
with tempfile.TemporaryDirectory(prefix='yumi-update-t11-') as d:
    t=Path(d)
    files={
      'YumiUpdateActivity.java':fixture,
      'android/os/SystemClock.java':'package android.os; public class SystemClock { public static long now; public static long uptimeMillis(){return now;} }',
      'org/telegram/messenger/LocaleController.java':'package org.telegram.messenger; public class LocaleController { public static String formatDuration(int i){return Integer.toString(i);} }',
      'org/telegram/messenger/Utilities.java':'''package org.telegram.messenger;
         public class Utilities {public static final Queue globalQueue=new Queue();
          public static class Queue {public boolean inWorker;public java.util.ArrayDeque<Runnable> tasks=new java.util.ArrayDeque<>();
          public boolean postRunnable(Runnable r){tasks.add(r);return true;}public void step(){inWorker=true;try{tasks.removeFirst().run();}finally{inWorker=false;}}}}'''
    }
    for f,body in files.items():
        p=t/f;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(body)
    subprocess.run([java,'-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',d,*[str(t/f) for f in files]],check=True)
    subprocess.run([java,'-cp',d,'YumiUpdateActivity'],check=True)
print('PASS source routes, native action preservation and private token form constraints')
