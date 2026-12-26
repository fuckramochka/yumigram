#!/usr/bin/env python3
"""Actual model admission/worker/cleanup against synthetic filesystem+network doubles."""
from pathlib import Path
import re, subprocess, tempfile

root=Path(__file__).resolve().parents[2]
manager=(root/"TMessagesProj/src/main/java/org/telegram/messenger/yumigram/ai/YumiLocalAiManager.java").read_text()
ui=(root/"TMessagesProj/src/main/java/org/telegram/ui/YumiAiSettingsActivity.java").read_text()
def block(source,needle):
    i=source.index(needle); a=source.index("{",i); d=1
    for j in range(a+1,len(source)):
        d+=(source[j]=="{")-(source[j]=="}")
        if not d:return source[i:j+1]
    raise AssertionError(needle)

download=block(manager,"public static void downloadModel(")
worker=block(manager,"private static void runModelDownload(")
delete=block(manager,"public static void deleteModel(")
assert download.index("beginOperation(info.id, false)") < download.index("modelDownloadQueue.postRunnable(")
assert worker.index("isModelDownloaded(info.id)") < worker.index("new URL(info.hfUrl)")
assert worker.index("actualSha256") < worker.index("tempFile.renameTo(destination)")
assert worker.index("checksumTemp.renameTo(checksumDestination)") < worker.index("completeOperation(operation")
assert worker.index("tempFile.delete()") < worker.index("completeOperation(operation")
assert delete.index("beginOperation(info.id, true)") < delete.index("YumiLocalInference.deleteModel(")
assert "completeOperation(operation" in delete
assert "activeDownloads" not in manager
assert "addOperationObserver(modelOperationObserver)" in block(ui,"@Override public void onResume(")
for route in ("@Override public void onPause(","public void onFragmentDestroy("):
    assert "removeOperationObserver(modelOperationObserver)" in block(ui,route)
for route in ("public View createView(","public void onFragmentDestroy("):
    assert "switchToLocalAfterDownloadModelId = null;" in block(ui,route)
observer=block(ui,"private final Runnable modelOperationObserver")
sync=block(ui,"private void syncModelOperationStatus(")
for forbidden in ("YumiConfig.","setAiModeWithHistory","setAiModelWithHistory","downloadModel(","deleteModel("):
    assert forbidden not in observer+sync
assert "getOperationSnapshot()" in sync and "operation.downloadedBytes" in sync

names=("public static final class OperationSnapshot","private static final class ModelOperation",
       "public static OperationSnapshot getOperationSnapshot(","public static void addOperationObserver(",
       "public static void removeOperationObserver(","private static void notifyOperationChanged(",
       "private static ModelOperation beginOperation(","private static boolean finishOperation(",
       "private static void completeOperation(","private static void updateOperationProgress(",
       "public static class LocalModelInfo","public interface DownloadProgressCallback",
       "public interface DeleteModelCallback","public static LocalModelInfo getModelInfo(",
       "public static boolean isModelDownloaded(","public static File getModelFile(",
       "public static void deleteModel(","public static void downloadModel(","private static void runModelDownload(")
body="\n".join(block(manager,n) for n in names)
ui_status=sync.replace("YumiLocalAiManager.", "")+"\n"+block(ui,"private static String downloadProgressLabel(")
keys=sorted(set(re.findall(r"R\.string\.(\w+)",body+ui_status)))
key_defs="".join("static int "+k+"="+str(i+1)+";" for i,k in enumerate(keys))
fixture=r'''
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;
public class Test {
 static final String TAG="fixture";
 static final long MAX_MODEL_BYTES=8L*1024*1024*1024, DISK_SPACE_RESERVE_BYTES=128L*1024*1024;
 static final Queue mainHandler=new Queue(), modelDownloadQueue=new Queue();
 static final AtomicReference<ModelOperation> activeOperation=new AtomicReference<>();
 static final CopyOnWriteArrayList<Runnable> operationObservers=new CopyOnWriteArrayList<>();
 static final AtomicBoolean operationNoticePending=new AtomicBoolean();
 static File dir;
 static java.util.List<LocalModelInfo> AVAILABLE_LOCAL_MODELS;
 static byte[] payload; static int networkOpens; static boolean failNetwork,failDisconnect;
 static boolean isLocalInferenceSupported(){return true;}
 static File getModelsDir(){return dir;}
 static String toHex(byte[] bytes){return HexFormat.of().formatHex(bytes);}
 static class Queue {
  final ArrayDeque<Runnable> queue=new ArrayDeque<>();boolean reject, fail;
  synchronized boolean post(Runnable r){if(fail)throw new IllegalStateException("queue fixture");if(reject)return false;queue.add(r);return true;}
  boolean postRunnable(Runnable r){return post(r);}
  void drain(){while(true){Runnable r; synchronized(this){r=queue.poll();}if(r==null)return;r.run();}}
 }
 static class URL {
  URL(String ignored){}
  HttpURLConnection openConnection(){networkOpens++;return new HttpURLConnection();}
 }
 static class HttpURLConnection {
  static final int HTTP_OK=200;
  void setInstanceFollowRedirects(boolean b){} void setConnectTimeout(int i){}void setReadTimeout(int i){}
  void setRequestProperty(String a,String b){}
  int getResponseCode(){return failNetwork?500:200;}
  long getContentLengthLong(){return payload.length;}
  InputStream getInputStream(){return new ByteArrayInputStream(payload);}
  void disconnect(){if(failDisconnect)throw new IllegalStateException("disconnect fixture");}
 }
 static class org { static class telegram { static class messenger {
 static class AndroidUtilities {static String formatFileSize(long bytes){return bytes+"B";}}
 static class R {static class string {
 %KEYS%
 }}}}}
 static class R extends org.telegram.messenger.R {}
 static class UiReplay {
   String downloadStatus;
   %UI_STATUS%
 }
 static class YumiLocale {static String getString(int i){return ""+i;}static String formatString(String name,int key,Object... args){return key+":"+Arrays.toString(args);}}
 static class FileLog {static void e(String tag,Throwable t){} static void e(String message){}}
 static class YumiLocalInference {
   static BiConsumer<Boolean,String> callback; static String path;
   static void deleteModel(String value,BiConsumer<Boolean,String> cb){path=value;callback=cb;}
   static void finishDelete(boolean success) {
     if(success){new File(path).delete();new File(path+".sha256").delete();}
     callback.accept(success,null);
   }
 }
 %BODY%
 static int checks;
 static void ck(boolean b,String m){if(!b)throw new AssertionError(m);checks++;}
 static class Result implements DownloadProgressCallback, DeleteModelCallback {
  int ok,errors,progress;boolean reservationHeld;
  public void onProgress(int p,long b,long t){progress++;ck(b>=0&&b<=t,"real callback progress");}
  public void onSuccess(File f){ok++;reservationHeld=activeOperation.get()!=null;ck(f.isFile(),"successful model installed");}
  public void onSuccess(){ok++;reservationHeld=activeOperation.get()!=null;}
  public void onError(String e){errors++;}
 }
 public static void main(String[] args)throws Exception{
  dir=Files.createTempDirectory("synthetic-model").toFile();
  payload=new byte[1048576+2048];payload[0]='G';payload[1]='G';payload[2]='U';payload[3]='F';
  String sha=toHex(MessageDigest.getInstance("SHA-256").digest(payload));
  AVAILABLE_LOCAL_MODELS=List.of(new LocalModelInfo("one","One","fixture","local:fixture","one.gguf",payload.length,sha),
    new LocalModelInfo("two","Two","fixture","local:fixture","two.gguf",payload.length,sha));
  try {
   Result first=new Result(),duplicate=new Result(),denyDelete=new Result();
   int[] observations={0};Runnable observer=()->observations[0]++;
   addOperationObserver(observer);addOperationObserver(observer);
   downloadModel("ONE",first);OperationSnapshot initial=getOperationSnapshot();
   ck(initial!=null&&initial.modelId.equals("one")&&initial.percent==-1&&initial.totalBytes==-1,"preparing truthful canonical snapshot");
   UiReplay originalPage=new UiReplay();originalPage.syncModelOperationStatus();
   ck(originalPage.downloadStatus.equals("One · "+YumiLocale.getString(R.string.Downloading)),"actual UI preparing label");
   downloadModel("one",duplicate);deleteModel("one",denyDelete);
   ck(modelDownloadQueue.queue.size()==1,"one queued network operation");
   mainHandler.drain();ck(observations[0]==1&&duplicate.errors==1&&denyDelete.errors==1,"coalesced admission and rejection");
   removeOperationObserver(observer);
   modelDownloadQueue.drain();ck(networkOpens==1&&isModelDownloaded("one"),"synthetic worker verified artifact");
   ck(getOperationSnapshot()!=null&&getOperationSnapshot().percent==100&&initial.percent==-1,"old snapshot immutable; real progress");
   UiReplay reopened=new UiReplay();reopened.syncModelOperationStatus();
   ck(reopened.downloadStatus.contains("One · ")&&reopened.downloadStatus.contains("100"),"reattached page shows actual current model progress");
   ck(first.ok==0,"terminal held until main callback");
   Result race=new Result();deleteModel("one",race);ck(activeOperation.get()!=null,"delete cannot race terminal");
   addOperationObserver(observer);mainHandler.drain();
   ck(first.ok==1&&first.reservationHeld&&race.errors==1&&getOperationSnapshot()==null,"terminal completion reservation and release");
   reopened.syncModelOperationStatus();ck(reopened.downloadStatus==null,"reattached page clears terminal status");
   int oldNetwork=networkOpens;
   Result cached=new Result();downloadModel("one",cached);modelDownloadQueue.drain();mainHandler.drain();
   ck(cached.ok==1&&networkOpens==oldNetwork,"valid installed artifact uses no additional network");
   List<Thread> callers=new ArrayList<>();for(int i=0;i<20;i++){Thread th=new Thread(()->downloadModel("one",null));callers.add(th);th.start();}
   for(Thread th:callers)th.join();
   ck(modelDownloadQueue.queue.size()==1,"racing callers admit exactly one worker");
   modelDownloadQueue.drain();mainHandler.drain();ck(networkOpens==oldNetwork,"concurrent cache requests use zero network");
   Result deleted=new Result(),denyDownload=new Result();deleteModel("one",deleted);
   ck(getOperationSnapshot().deleting&&getOperationSnapshot().percent==-1,"deleting actual state");
   reopened.syncModelOperationStatus();ck(reopened.downloadStatus.equals("One · "+YumiLocale.getString(R.string.YumiAiRemovingLocalModel)),"reattached removing label");
   downloadModel("two",denyDownload);YumiLocalInference.finishDelete(true);YumiLocalInference.finishDelete(true);
   mainHandler.drain();ck(deleted.ok==1&&deleted.reservationHeld&&denyDownload.errors==1&&!isModelDownloaded("one"),"delete excludes network and delivers once");
   modelDownloadQueue.reject=true;Result rejected=new Result();downloadModel("two",rejected);
   mainHandler.drain();ck(rejected.errors==1&&activeOperation.get()==null,"rejected enqueue recovers");modelDownloadQueue.reject=false;
   modelDownloadQueue.fail=true;Result threw=new Result();downloadModel("two",threw);
   mainHandler.drain();ck(threw.errors==1&&activeOperation.get()==null,"throwing enqueue recovers");modelDownloadQueue.fail=false;
   failNetwork=true;failDisconnect=true;Files.write(new File(dir,"two.gguf.download").toPath(),new byte[]{1});Files.write(new File(dir,"two.gguf.sha256.download").toPath(),new byte[]{2});
   Result failure=new Result();downloadModel("two",failure);modelDownloadQueue.drain();mainHandler.drain();
   ck(failure.errors==1&&activeOperation.get()==null&&!new File(dir,"two.gguf.download").exists()&&!new File(dir,"two.gguf.sha256.download").exists(),"worker failure cleans both targets even if disconnect throws");
   failNetwork=false;failDisconnect=false;
   ModelOperation stale=beginOperation("two",false);finishOperation(stale);int networkBeforeStale=networkOpens;
   runModelDownload(getModelInfo("two"),stale,null);
   ck(networkOpens==networkBeforeStale,"retired queued owner cannot open network");
   Result rejectedMain=new Result();downloadModel("two",rejectedMain);mainHandler.drain();mainHandler.reject=true;modelDownloadQueue.drain();
   ck(activeOperation.get()==null,"rejected terminal main post releases reservation");mainHandler.reject=false;
   mainHandler.fail=true;downloadModel("two",null);modelDownloadQueue.drain();
   ck(activeOperation.get()==null,"throwing observer and terminal posts release reservation");mainHandler.fail=false;
   removeOperationObserver(observer);
   int old=observations[0];mainHandler.drain();ck(observations[0]==old,"no detached observer");
   System.out.println(checks+" actual model operation and synthetic worker assertions passed");
  } finally {for(File f:dir.listFiles())f.delete();dir.delete();}
 }
}
'''.replace("%BODY%",body).replace("%KEYS%",key_defs).replace("%UI_STATUS%",ui_status)
with tempfile.TemporaryDirectory(prefix="yumior-model-operation-") as temp:
    java=Path(temp)/"Test.java";java.write_text(fixture)
    subprocess.run(["javac","-d",temp,str(java)],check=True)
    subprocess.run(["java","-cp",temp,"Test"],check=True)
print("Manager admission, real worker cache/verification/cleanup, UI reattach and origin-only routing source checks passed; no external network")
