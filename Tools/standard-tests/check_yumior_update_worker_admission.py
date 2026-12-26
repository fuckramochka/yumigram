#!/usr/bin/env python3
"""Exercise exact extracted manager admission, durable scan and queue-rejection
methods with fake handler/engine scheduling and real private temporary files.
No app data, network, installer, or Android service execution."""
from pathlib import Path
import os, shutil, subprocess, tempfile
ROOT=Path(__file__).resolve().parents[2]
base=ROOT/'TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update'
source=(base/'YumiUpdateManager.java').read_text()
engine=(base/'YumiDownloadEngine.java').read_text()
def extract(s,n):
    start=s.index(n);end=s.index('{',start)+1;depth=1
    while depth:
        depth+=(s[end]=='{')-(s[end]=='}');end+=1
    return s[start:end]
actual=extract(source,'public static synchronized void downloadApk(')
prefix,worker_and_tail=actual.split('boolean posted = downloadQueue.postRunnable(() -> {',1)
worker,tail=worker_and_tail.rsplit('        });\n        if (!posted)',1)
assert 'getDownloadSnapshot(update)' not in prefix
assert 'readDurableDownloadSnapshot(' not in prefix and 'listFiles(' not in prefix
assert 'File ' not in prefix
assert 'final DownloadSnapshot previousState = getDownloadSnapshot();' in prefix
assert 'final long attempt = ++downloadAttemptGeneration;' in prefix
assert 'activeDownloadBytes = 0;' in prefix and 'isDownloading = true;' in prefix
assert actual.count('recordDurableDownloadAttempt(downloadContext, update)')==1
assert worker.index('recordDurableDownloadAttempt(downloadContext, update)') < worker.index('engine.download(tempFile')
assert 'if (cancelDownloadRequested || pauseDownloadRequested) engine.stop();' in worker
assert 'final boolean paused = !cancelled && pauseDownloadRequested;' in worker
assert 'if (cancelled) engine.discard();' in worker
assert 'if (!hasMatchingSigner(installedPackage, downloadedPackage))' in worker
assert 'if (!isNewerPackageVersion(downloadedPackage, installedPackage))' in worker
assert 'tempFile.renameTo(destination)' in worker
assert 'if (cancelDownloadRequested)' in worker and 'destination.delete()' in worker
assert 'rollbackRejectedDownload(attempt, update, previousState, previousCancel, previousPause, callback)' in tail
record=extract(source,'private static void recordDurableDownloadAttempt(')
assert 'readDurableDownloadSnapshot(context, update)' in record
assert 'activeDownloadBytes =' not in record and 'callback.onProgress' not in record
assert 'catch (RuntimeException ignored)' in record
restore=extract(source,'private static DownloadSnapshot readDurableDownloadSnapshot(')
assert '.delete()' not in restore and 'single-stream' in restore
rollback=extract(source,'private static synchronized void rollbackRejectedDownload(')
assert 'attempt != downloadAttemptGeneration || !isDownloading || !matchesActiveDownload(update)' in rollback
# Replace ONLY the long authenticated downloader/installer worker body with a
# scheduling double, leaving exact admission, actual scan and rollback source.
admission=prefix+'boolean posted = downloadQueue.postRunnable(() -> {\n'+'''
            recordDurableDownloadAttempt(downloadContext, update);
            observedCancel = cancelDownloadRequested;
            observedPause = pauseDownloadRequested;
            workerRuns++;
            isDownloading = false; // scheduling double, not production lifecycle
        });
        if (!posted)'''+tail
fixture=r'''
import java.io.File;
import java.nio.file.*;
import java.util.*;
import org.telegram.messenger.yumigram.YumiDiagnostics;
class YumiUpdateManager {
 static int assertions,workerRuns;
 static boolean observedCancel,observedPause;
 static void check(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
 static class TextUtils {static boolean isEmpty(CharSequence s){return s==null||s.length()==0;}}
 static class R {static class string {static final int YumiUpdateInvalidMetadata=1,YumiUpdateDownloadBusy=2,YumiUpdateUnavailable=3;}}
 static class Context {
  final File root;int dirReads;boolean fail;
  Context(File root){this.root=root;}
  File getCacheDir(){
   check(YumiDiagnostics.worker,"durable cache access must be on worker");
   dirReads++;
   if(fail)throw new SecurityException("synthetic read failure");
   return root;
  }
 }
 static class ApplicationLoader {static Context applicationContext;}
 static class YumiUpdateDownloadService {
  static boolean paused;static boolean hasPausedDownload(Context c,UpdateInfo i){
   check(YumiDiagnostics.worker,"durable pref check must be on worker");return paused;
  }
 }
 static class YumiDownloadEngine {
  static final int BLOCK=4*1024*1024;int stops;
  void stop(){stops++;}
 }
 static class UpdateInfo {
  final String tagName,sha256,apkUrl;
  final long apkSize;
  UpdateInfo(String tag,String digest,long size){tagName=tag;sha256=digest;apkSize=size;apkUrl="https://example.invalid/release.apk";}
 }
 static class Queue {
  ArrayDeque<Runnable> pending=new ArrayDeque<>();
  boolean reject;
  boolean postRunnable(Runnable r){if(reject)return false;pending.add(r);return true;}
  void runOne(){YumiDiagnostics.worker=true;try{pending.removeFirst().run();}finally{YumiDiagnostics.worker=false;}}
 }
 static class MainHandler {
  ArrayDeque<Runnable> pending=new ArrayDeque<>();
  boolean post(Runnable r){pending.add(r);return true;}
  void drain(){while(!pending.isEmpty())pending.removeFirst().run();}
 }
 static final Queue downloadQueue=new Queue();
 static final MainHandler mainHandler=new MainHandler();
 static boolean isDownloading,cancelDownloadRequested,pauseDownloadRequested,activeDownloadPaused,activeDownloadVerifying;
 static long activeDownloadBytes,activeDownloadTotal,downloadAttemptGeneration;
 static String activeDownloadTag,activeDownloadDigest;
 static YumiDownloadEngine activeEngine;
 static boolean isReleaseApkUrl(String s){return s!=null;}
 METHODS
 static class Callback implements DownloadCallback {
  int errors; String message;
  public void onProgress(int p,long bytes,long total){throw new AssertionError("worker double cannot report real transfer progress");}
  public void onSuccess(File f){throw new AssertionError("worker double cannot install");}
  public void onError(String e){check(!YumiDiagnostics.worker,"callback on main queue");errors++;message=e;}
 }
 static Path blocks(Path root,UpdateInfo u)throws Exception {
  Path dir=root.resolve("yumi_updates").resolve("blocks-"+u.sha256);
  Files.createDirectories(dir);
  return dir;
 }
 static void reset(){
  activeDownloadTag=null;activeDownloadDigest=null;activeDownloadBytes=activeDownloadTotal=0;
  activeDownloadPaused=activeDownloadVerifying=false;
  isDownloading=cancelDownloadRequested=pauseDownloadRequested=false;
  activeEngine=null;downloadQueue.reject=false;downloadQueue.pending.clear();mainHandler.pending.clear();
  YumiDiagnostics.events.clear();
 }
 public static void main(String[] args)throws Exception{
  Path root=Path.of(args[0]);Context context=new Context(root.toFile());ApplicationLoader.applicationContext=context;
  UpdateInfo a=new UpdateInfo("A","a".repeat(64),YumiDownloadEngine.BLOCK+7L);
  UpdateInfo b=new UpdateInfo("B","b".repeat(64),500L);
  Path ad=blocks(root,a),bd=blocks(root,b);
  Files.write(ad.resolve("0"),new byte[3]);
  Files.write(ad.resolve(Integer.toString(YumiDownloadEngine.BLOCK)),new byte[30]);
  Files.write(ad.resolve("1"),new byte[20]); // invalid alignment
  Files.write(ad.resolve("junk"),new byte[18]);
  Files.write(ad.resolve(Long.toString(2L*YumiDownloadEngine.BLOCK)),new byte[18]); // out of range
  Files.createDirectories(ad.resolve("-1"));
  Files.write(bd.resolve("0"),new byte[4]);
  // Public snapshot wrapper's durable path still retains all prior bounds.
  YumiDiagnostics.worker=true;
  DownloadSnapshot durable=getDownloadSnapshot(a);
  YumiDiagnostics.worker=false;
  check(durable.bytes==10&&durable.total==a.apkSize&&durable.paused,"valid partial capped at exact final block");
  int reads=context.dirReads;
  Callback cb=new Callback();
  reset();
  // Queue rejection restores previous paused observation, including flags.
  activeDownloadTag=b.tagName;activeDownloadDigest=b.sha256;activeDownloadBytes=123;activeDownloadTotal=500;
  activeDownloadPaused=true;pauseDownloadRequested=true;
  downloadQueue.reject=true;
  downloadApk(a,cb);
  check(context.dirReads==reads,"rejected queue never scanned disk");
  DownloadSnapshot restored=getDownloadSnapshot();
  check(!restored.active&&restored.paused&&restored.bytes==123&&restored.total==500
    &&restored.tag.equals(b.tagName)&&restored.sha256.equals(b.sha256),"exact previous memory state restored");
  check(pauseDownloadRequested&&!cancelDownloadRequested,"previous pause/cancel flags restored");
  check(downloadQueue.pending.isEmpty()&&mainHandler.pending.size()==1&&YumiDiagnostics.events.isEmpty(),"one error, no rejected-work diagnostic");
  mainHandler.drain();check(cb.errors==1&&"msg:3".equals(cb.message),"existing unavailable result");
  // Normal START immediately reserves a real active job, no prequeue disk.
  reset();cb=new Callback();downloadApk(a,cb);
  check(context.dirReads==reads&&downloadQueue.pending.size()==1,"admission is memory-only");
  DownloadSnapshot active=getDownloadSnapshot(a);
  check(active.active&&active.bytes==0&&active.total==a.apkSize&&active.tag.equals("A"),"no fabricated resume bytes in memory");
  check(context.dirReads==reads,"active same-asset query remains memory-only");
  Callback busy=new Callback();downloadApk(b,busy);check(downloadQueue.pending.size()==1,"second start denied while first queued");
  mainHandler.drain();check(busy.errors==1&&"msg:2".equals(busy.message),"busy result preserved");
  long attemptA=downloadAttemptGeneration;
  downloadQueue.runOne();
  check(context.dirReads==reads+1&&YumiDiagnostics.events.equals(List.of(YumiDiagnostics.Event.DOWNLOAD_RESUME_ATTEMPTED)),"worker recognizes bounded resumable files");
  check(Files.exists(ad.resolve("0"))&&Files.exists(ad.resolve("junk"))&&Files.exists(bd.resolve("0")),"scan performs no deletion");
  reads=context.dirReads;
  // Same digest re-admission has a different generation; old rejection cannot
  // mutate the newer active slot even with identical release metadata.
  downloadApk(a,cb);
  check(downloadAttemptGeneration!=attemptA&&isDownloading,"same asset new admission");
  rollbackRejectedDownload(attemptA,a,restored,true,true,cb);
  check(isDownloading&&activeDownloadTag.equals("A")&&!pauseDownloadRequested&&!cancelDownloadRequested&&mainHandler.pending.isEmpty(),"stale generation cannot roll back replacement");
  rollbackRejectedDownload(downloadAttemptGeneration,b,restored,true,true,cb);
  check(isDownloading&&activeDownloadTag.equals("A")&&mainHandler.pending.isEmpty(),"wrong asset cannot roll back current generation");
  // Cancel can be requested before scan/engine begins; pause cannot clear it.
  check(cancelDownload(a),"same queued asset cancel accepted");
  check(!pauseDownload(a),"cancel precedence for queued work");
  check(context.dirReads==reads,"cancel flag before worker performs no disk");
  downloadQueue.runOne();check(observedCancel&&!observedPause,"worker sees cancel intent after deferred scan");
  // Marker is a real zero-resume state, not a fake partial.
  Files.write(ad.resolve("single-stream"),new byte[]{1});
  reset();reads=context.dirReads;downloadApk(a,new Callback());downloadQueue.runOne();
  check(context.dirReads==reads+1&&YumiDiagnostics.events.equals(List.of(YumiDiagnostics.Event.DOWNLOAD_STARTED)),"single-stream partial is not a resume");
  check(Files.exists(ad.resolve("single-stream")),"diagnostic scan does not remove marker");
  Files.delete(ad.resolve("single-stream"));
  // Failed optional diagnostic scan must not report a fictitious classification.
  reset();context.fail=true;int beforeRuns=workerRuns;
  downloadApk(a,new Callback());downloadQueue.runOne();
  check(workerRuns==beforeRuns+1&&YumiDiagnostics.events.isEmpty(),"scan failure leaves actual worker live, no invented diagnostic");
  context.fail=false;
  // Validation and unavailable branches still never enqueue or touch cache.
  reset();reads=context.dirReads;cb=new Callback();
  downloadApk(new UpdateInfo("bad","invalid",100),cb);mainHandler.drain();
  check(cb.errors==1&&"msg:1".equals(cb.message)&&downloadQueue.pending.isEmpty(),"invalid metadata rejected before work");
  ApplicationLoader.applicationContext=null;cb=new Callback();downloadApk(a,cb);mainHandler.drain();
  check(cb.errors==1&&"msg:3".equals(cb.message)&&downloadQueue.pending.isEmpty()&&context.dirReads==reads,"null context rejected without disk");
  ApplicationLoader.applicationContext=context;
  reset();downloadQueue.reject=true;downloadApk(a,null);
  check(!isDownloading&&downloadQueue.pending.isEmpty()&&mainHandler.pending.isEmpty(),"null callback rejection releases slot too");
  System.out.println("PASS "+assertions+" extracted admission, durable metadata and rejection assertions");
 }
}
'''
methods='\n'.join(extract(source,n) for n in ('public static final class DownloadSnapshot','public interface DownloadCallback','public static DownloadSnapshot getDownloadSnapshot()','public static DownloadSnapshot getDownloadSnapshot(UpdateInfo update)','private static DownloadSnapshot readDurableDownloadSnapshot(','private static void recordDurableDownloadAttempt(','private static synchronized void rollbackRejectedDownload(','private static boolean matchesActiveDownload(','public static void cancelDownload()','public static synchronized boolean cancelDownload(UpdateInfo update)','private static void deleteTree(','private static String apkFileName(','public static void pauseDownload()','public static synchronized boolean pauseDownload(UpdateInfo update)'))
fixture=fixture.replace(' METHODS',methods+'\n'+admission)
assert 'static final int BLOCK = 4 * 1024 * 1024;' in engine
jdk=Path(os.environ.get('JAVA_HOME',str(ROOT.parent/'T8-QA/jdk')))
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else shutil.which('java')
with tempfile.TemporaryDirectory(prefix='yumior-update-admission-') as td:
    t=Path(td);files={
       'YumiUpdateManager.java':fixture,
       'org/telegram/messenger/yumigram/YumiDiagnostics.java':'''package org.telegram.messenger.yumigram; public class YumiDiagnostics {
          public static boolean worker; public enum Event { DOWNLOAD_RESUME_ATTEMPTED, DOWNLOAD_STARTED }
          public static java.util.List<Event> events=new java.util.ArrayList<>();
          public static void record(Event e){if(!worker)throw new AssertionError("diagnostic outside worker");events.add(e);}
       }''',
       'org/telegram/messenger/yumigram/util/YumiLocale.java':'package org.telegram.messenger.yumigram.util; public class YumiLocale {public static String getString(int id){return "msg:"+id;}}'
    }
    for f,body in files.items():
        p=t/f;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(body)
    (t/'cache').mkdir()
    subprocess.run([java,'-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',td,*[str(t/f) for f in files]],check=True)
    subprocess.run([java,'-cp',td,'YumiUpdateManager',str(t/'cache')],check=True)
print('PASS source queue placement, verification/install/cancellation preservation and no fabricated scan progress')
