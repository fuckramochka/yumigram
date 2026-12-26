#!/usr/bin/env python3
"""Host tests of actual cached-release binding and diagnostic history queue admission.

Synthetic assets, queue, OS result, and UI doubles only. No network, installation,
credential access, actual log reads, or Android runtime are involved.
"""
from pathlib import Path
import os, subprocess, tempfile

root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
update=(ui/'YumiUpdateActivity.java').read_text()
diag=(ui/'YumiDiagnosticsActivity.java').read_text()

def method(source,key):
    start=source.index(key); brace=source.index('{',start); level=1
    for at in range(brace+1,len(source)):
        level+=(source[at]=='{')-(source[at]=='}')
        if level==0:return source[start:at+1]
    raise AssertionError(key)

view=method(update,'public View createView(')
assert view.index('invalidateDownloadRead();')<view.index('bindCachedRelease(YumiUpdateManager.getCachedUpdate());')<view.index('fragmentView = super.createView(context);')
cache='\n'.join(method(update,n) for n in ('private void bindCachedRelease(', 'private static boolean sameAsset(', 'private static final class UpdateActionTicket', 'private UItem withUpdateTicket(', 'private YumiUpdateManager.UpdateInfo actionTarget('))
cache_fixture=r'''
import java.io.File;
public class CacheTest {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("case "+checks);}
 static class YumiUpdateManager {
  static final String CURRENT_VERSION="current";
  static class UpdateInfo {
   final String tagName,sha256; final boolean newer;
   UpdateInfo(String tag,String digest,boolean newer){this.tagName=tag;this.sha256=digest;this.newer=newer;}
   boolean isNewerThan(String current){return newer;}
  }
 }
 static class UItem {boolean enabled=true;Object object;UItem setEnabled(boolean e){enabled=e;return this;}}
 YumiUpdateManager.UpdateInfo updateInfo,otherPausedAsset;
 String downloadProgress,otherDownloadInfo;
 Boolean hasUpdateAvailable;
 UpdateActionTicket currentActionTicket,otherActionTicket;
 boolean failed,downloadFailed,verifying,downloadPaused,isChecking;
 long pausedDownloadBytes,pausedDownloadTotal,lastProgressRenderTime,speedSampleTime,speedSampleBytes,lastSpeedBytesPerSecond,resumePollUntil,downloadReadGeneration;
 int lastRenderedProgress;
 File readyApkFile;
 METHODS
 void populate(YumiUpdateManager.UpdateInfo a){
  updateInfo=a;otherPausedAsset=new YumiUpdateManager.UpdateInfo("other","digest",true);
  downloadProgress="actual A progress";otherDownloadInfo="actual other";hasUpdateAvailable=true;
  failed=downloadFailed=verifying=downloadPaused=isChecking=true;
  pausedDownloadBytes=100;pausedDownloadTotal=200;lastProgressRenderTime=2;
  speedSampleTime=3;speedSampleBytes=4;lastSpeedBytesPerSecond=5;resumePollUntil=6;lastRenderedProgress=50;
  readyApkFile=new File("synthetic-ready.apk");
  withUpdateTicket(new UItem(),a,false);withUpdateTicket(new UItem(),otherPausedAsset,true);
 }
 void cleared(){
  check(downloadProgress==null&&otherDownloadInfo==null&&otherPausedAsset==null);
  check(currentActionTicket==null&&otherActionTicket==null);
  check(!failed&&!downloadFailed&&!verifying&&!downloadPaused);
  check(pausedDownloadBytes==0&&pausedDownloadTotal==0&&lastRenderedProgress==-1);
  check(lastProgressRenderTime==0&&speedSampleTime==0&&speedSampleBytes==0&&lastSpeedBytesPerSecond==0&&resumePollUntil==0);
  check(readyApkFile==null);check(isChecking); // actual active check not arbitrarily cancelled
 }
 public static void main(String[] args){
  CacheTest t=new CacheTest();
  var a=new YumiUpdateManager.UpdateInfo("A","aa",true);
  var same=new YumiUpdateManager.UpdateInfo("A","AA",true);
  var b=new YumiUpdateManager.UpdateInfo("B","bb",true);
  var replaced=new YumiUpdateManager.UpdateInfo("A","new-digest",true);
  t.populate(a);t.bindCachedRelease(same);
  check(t.updateInfo==same);check(Boolean.TRUE.equals(t.hasUpdateAvailable));check(t.readyApkFile==null);
  check(t.downloadProgress.equals("actual A progress")&&t.downloadPaused&&t.verifying&&t.currentActionTicket!=null);
  t.populate(a);UItem old=t.withUpdateTicket(new UItem(),a,false);t.bindCachedRelease(b);
  check(t.updateInfo==b);t.cleared();check(t.actionTarget(old,false)==null);
  t.populate(a);t.bindCachedRelease(replaced);check(t.updateInfo==replaced);t.cleared();
  t.populate(a);t.bindCachedRelease(null);check(t.updateInfo==null&&t.hasUpdateAvailable==null);t.cleared();
  var older=new YumiUpdateManager.UpdateInfo("older","digest",false);t.bindCachedRelease(older);
  check(Boolean.FALSE.equals(t.hasUpdateAvailable));t.cleared();
  System.out.println("PASS "+checks+" exact release-identity/rebind state assertions");
 }
}
'''
exit_methods='\n'.join(method(diag,n) for n in ('private void appendExitHistory(', 'private String exitScalarDetails(', 'private void loadExitHistory(', 'private void refresh()', '@Override public void onResume()', '@Override public void onPause()'))
exit_fixture=r'''
import java.util.*;
import java.text.DateFormat;
import java.lang.ref.WeakReference;
class UItem {final String text;UItem(String s){text=s;}static UItem asShadow(String text){return new UItem(text);}static UItem asHeader(String text){return new UItem(text);}}
class R {static class string {
 static final int YumiLogOsExitTitle=1,YumiLogOsExitPolicy=2,YumiLogOsExitUnavailable=3,Loading=4,YumiLogOsExitUnsupported=5,NoResult=6,
 YumiLogOsJavaCrash=7,YumiLogOsNativeCrash=8,YumiLogOsAnr=9,YumiLogOsLowMemory=10,YumiLogOsSignaled=11,YumiLogOsInitFailure=12,YumiLogOsSystemExit=13,YumiLogOsOtherExit=14,YumiLogOsMetricUnavailable=15,
 YumiLogOsLastSample=16,YumiLogOsImportance=17,YumiLogOsExitCode=18,YumiLogOsSignalNumber=19;
}}
class Context {Context getApplicationContext(){return this;}}
class Base {boolean isFinished,paused;Context ctx=new Context();Context getContext(){return ctx;}boolean isPaused(){return paused;}public void onResume(){paused=false;}public void onPause(){paused=true;}}
class YumiDiagnostics {static boolean enabled=true;static boolean enabled(){return enabled;}}
enum Component {APP}
class Utilities {static final Queue globalQueue=new Queue();static class Queue {boolean accepts=true;int attempts;ArrayDeque<Runnable> tasks=new ArrayDeque<>();boolean postRunnable(Runnable r){attempts++;if(!accepts)return false;tasks.add(r);return true;}}}
class AndroidUtilities {static ArrayDeque<Runnable> tasks=new ArrayDeque<>();static void runOnUIThread(Runnable r){tasks.add(r);}static String formatFileSize(long bytes){return "bytes:"+bytes;}}
class YumiProcessExitHistory {
 enum State {AVAILABLE,UNSUPPORTED,UNAVAILABLE}
 enum Kind {JAVA_CRASH,NATIVE_CRASH,ANR,LOW_MEMORY,SIGNALED,INIT_FAILURE,SYSTEM_EXIT,OTHER}
 enum StatusKind {NONE,EXIT_CODE,SIGNAL}
 static class Exit {long time=1;Kind kind=Kind.JAVA_CRASH;int reason=4;long pssKiB=8,rssKiB=12;int importance=400,status=-1;StatusKind statusKind=StatusKind.NONE;boolean isError(){return true;}}
 static class Result {State state=State.AVAILABLE;List<Exit> exits=List.of(new Exit());}
 static int reads;static Result read(Context c,long time){reads++;return new Result();}
}
public class YumiDiagnosticsActivity extends Base {
 static int checks;static void check(boolean ok){checks++;if(!ok)throw new AssertionError("case "+checks);}
 boolean exitRequested,exitReadUnavailable,errors;
 int exitRequest,category;
 String query="";
 YumiProcessExitHistory.Result exitHistory;
 enum NativePhase {PICKER,OTHER} static class NativeCrashRequest {NativePhase phase;}
 NativeCrashRequest nativeRequest;
 boolean nativeOwnerCurrent(NativeCrashRequest request,boolean resumed){return false;}
 void retireNativeRequest(){nativeRequest=null;}void maybeWriteNativeReport(){}
 static class ListView {Adapter adapter=new Adapter();}
 static class Adapter {int updates;void update(boolean b){updates++;}}
 ListView listView=new ListView();
 String getString(int id){return "label-"+id;}
 METHODS
 String display(){ArrayList<UItem> rows=new ArrayList<>();StringBuilder report=new StringBuilder();appendExitHistory(rows,report,DateFormat.getDateInstance(),0);String shown=rows.stream().map(x->x.text).reduce((a,b)->a+"\n"+b).orElse("");check(report.toString().strip().equals(shown.strip()));return shown;}
 public static void main(String[] args){
  var t=new YumiDiagnosticsActivity();var q=Utilities.globalQueue;
  q.accepts=false;t.refresh();check(q.attempts==1);check(q.tasks.isEmpty());check(!t.exitRequested&&t.exitReadUnavailable&&t.exitHistory==null);
  check(t.display().contains("label-3"));check(!t.display().contains("label-4"));check(YumiProcessExitHistory.reads==0);
  q.accepts=true;t.refresh();t.refresh();check(q.attempts==2&&q.tasks.size()==1&&t.exitRequested&&!t.exitReadUnavailable);
  check(t.display().contains("label-4"));q.tasks.remove().run();AndroidUtilities.tasks.remove().run();check(t.exitHistory!=null);check(YumiProcessExitHistory.reads==1);
  check(!t.display().contains("label-4"));check(t.display().contains("label-7 (4)"));
  check(t.display().contains("YumiLogOsLastSample:bytes:8192|bytes:12288"));
  check(t.display().contains("YumiLogOsImportance:400"));
  // Only documented reasons carry a status. Native crash reason 5 never guesses a signal.
  YumiProcessExitHistory.Exit scalar=t.exitHistory.exits.get(0);scalar.kind=YumiProcessExitHistory.Kind.NATIVE_CRASH;scalar.reason=5;
  scalar.pssKiB=-1;scalar.rssKiB=-1;scalar.importance=-1;
  String details=t.display();check(details.contains("label-8 (5)"));check(details.contains("YumiLogOsLastSample:label-15|label-15"));
  check(details.contains("YumiLogOsImportance:label-15"));check(!details.contains("YumiLogOsSignalNumber")&&!details.contains("YumiLogOsExitCode"));
  scalar.kind=YumiProcessExitHistory.Kind.SIGNALED;scalar.reason=2;scalar.statusKind=YumiProcessExitHistory.StatusKind.SIGNAL;scalar.status=11;
  check(t.display().contains("YumiLogOsSignalNumber:11"));scalar.status=-1;check(t.display().contains("YumiLogOsSignalNumber:label-15"));
  scalar.kind=YumiProcessExitHistory.Kind.SYSTEM_EXIT;scalar.reason=1;scalar.statusKind=YumiProcessExitHistory.StatusKind.EXIT_CODE;scalar.status=0;
  check(t.display().contains("YumiLogOsExitCode:0"));check(!t.display().contains("YumiLogOsSignalNumber"));
  // Reject a fresh read after a previously available snapshot: don't present stale history as a newly collected report.
  t.onPause();q.accepts=false;t.onResume();check(t.exitHistory==null&&t.exitReadUnavailable&&!t.exitRequested);check(t.display().contains("label-3"));
  q.accepts=true;t.refresh();check(q.tasks.size()==1);q.tasks.remove().run();t.onPause();AndroidUtilities.tasks.remove().run();check(t.exitHistory==null);
  t.onResume();check(q.tasks.size()==1);q.tasks.remove().run();AndroidUtilities.tasks.remove().run();check(t.exitHistory!=null);
  YumiDiagnostics.enabled=false;int attempts=q.attempts;t.refresh();check(q.attempts==attempts);check(t.exitHistory==null&&!t.exitRequested&&!t.exitReadUnavailable);check(t.display().isEmpty());
  System.out.println("PASS "+checks+" exact diagnostics queue/status assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    directory=Path(tmp)
    locale=directory/'org/telegram/messenger/yumigram/util/YumiLocale.java';locale.parent.mkdir(parents=True)
    locale.write_text('package org.telegram.messenger.yumigram.util; public class YumiLocale {public static String formatString(String key,int id,Object... values){StringBuilder s=new StringBuilder(key+":"); for(int i=0;i<values.length;i++){if(i>0)s.append("|");s.append(values[i]);}return s.toString();}}')
    for name, fixture, methods in [('CacheTest', cache_fixture, cache),('YumiDiagnosticsActivity',exit_fixture,exit_methods)]:
        source=directory/f'{name}.java';source.write_text(fixture.replace('METHODS',methods))
        subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(source),str(locale)],check=True)
        subprocess.run(['java','-cp',tmp,name],check=True)
