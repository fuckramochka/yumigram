#!/usr/bin/env python3
"""Compile and execute exact FileStreamLoadOperation with deterministic synthetic boundaries.
No live Telegram calls, media decoder, or Android hardware are exercised.
"""
from pathlib import Path
import subprocess, tempfile, textwrap, sys

SOURCES = Path(__file__).resolve().parents[2]
BASE = "TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java"
TARGET = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else SOURCES
production = TARGET / BASE
stubs = {
"android/net/Uri.java": '''
package android.net;
import java.io.File;
public class Uri {
 private final String value;
 private Uri(String v){value=v;}
 public String getQueryParameter(String k){for(String p:value.substring(value.indexOf('?')+1).split("&")) {
 int i=p.indexOf('=');if(i>=0&&p.substring(0,i).equals(k))return p.substring(i+1);}return null;}
 public static Uri parse(String s){return new Uri(s);}
 public static Uri fromFile(File f){return new Uri(f.toURI().toString());}
}''',
"androidx/annotation/Nullable.java":"package androidx.annotation; public @interface Nullable {}",
"androidx/annotation/OptIn.java":"package androidx.annotation; public @interface OptIn {Class<?> markerClass();}",
"androidx/media3/common/util/UnstableApi.java":"package androidx.media3.common.util; public @interface UnstableApi {}",
"androidx/media3/common/util/Assertions.java":"package androidx.media3.common.util; public class Assertions { public static <T> T checkNotNull(T t){return java.util.Objects.requireNonNull(t);} }",
"androidx/media3/common/util/Util.java":"package androidx.media3.common.util; public class Util { public static <T> T castNonNull(T t){return java.util.Objects.requireNonNull(t);} }",
"androidx/media3/common/C.java":"package androidx.media3.common; public class C {public static final int RESULT_END_OF_INPUT=-1, RESULT_NOTHING_READ=-3, LENGTH_UNSET=-1;}",
"androidx/media3/datasource/DataSource.java":'''
package androidx.media3.datasource;
import android.net.Uri;
import java.io.IOException;
public interface DataSource {
 long open(DataSpec spec) throws IOException;
 int read(byte[] b,int o,int l) throws IOException;
 Uri getUri(); void close(); void addTransferListener(TransferListener listener);
}''',
"androidx/media3/datasource/DataSpec.java":'''
package androidx.media3.datasource;
import android.net.Uri;
public class DataSpec { public Uri uri; public long position,length;
public DataSpec(Uri u,long p,long l){uri=u;position=p;length=l;}
}''',
"androidx/media3/datasource/TransferListener.java":'''
package androidx.media3.datasource;
public interface TransferListener {
 default void onTransferInitializing(DataSource s,DataSpec d,boolean n){}
 default void onTransferStart(DataSource s,DataSpec d,boolean n){}
 default void onBytesTransferred(DataSource s,DataSpec d,boolean n,int bytes){}
 default void onTransferEnd(DataSource s,DataSpec d,boolean n){}
}''',
"org/telegram/tgnet/TLRPC.java":'''
package org.telegram.tgnet;
import java.util.ArrayList;
public class TLRPC {
 public static class Document { public long access_hash,id,size;public int dc_id;public String mime_type;public byte[] file_reference; public ArrayList<Object> attributes = new ArrayList<>();}
 public static class TL_document extends Document {}
 public static class TL_documentAttributeFilename {public String file_name;}
 public static class TL_documentAttributeVideo {}
 public static class TL_documentAttributeAudio {}
}''',
"org/telegram/messenger/FileLoadOperationStream.java":"package org.telegram.messenger; public interface FileLoadOperationStream { void newDataAvailable(); }",
"org/telegram/messenger/Utilities.java":'''
package org.telegram.messenger; public class Utilities { public static int parseInt(String s){return Integer.parseInt(s);}
public static long parseLong(String s){return Long.parseLong(s);}
public static byte[] hexToBytes(String s){return new byte[0];}
public static String bytesToHex(byte[] b){return "";}
}''',
"org/telegram/messenger/BuildVars.java":"package org.telegram.messenger; public class BuildVars {public static boolean LOGS_ENABLED=false;}",
"org/telegram/messenger/FileLog.java":"package org.telegram.messenger; public class FileLog {public static void e(Object o){} public static void d(Object o){} }",
"org/telegram/messenger/MessageObject.java":'''
package org.telegram.messenger; import org.telegram.tgnet.TLRPC;
public class MessageObject {public static int getVideoWidth(TLRPC.Document d){return 4;} public static String getVideoCodec(TLRPC.Document d){return "fixture";}}
''',
"org/telegram/messenger/FileLoader.java":'''
package org.telegram.messenger;
import java.io.File;
import org.telegram.tgnet.TLRPC;
public class FileLoader {
 static final FileLoader INSTANCE=new FileLoader();
 public static final int PRIORITY_HIGH=2;
 public volatile FileLoadOperation operation;
 public volatile FileLoadOperation replacement;
 public volatile int requests;
 public Object getParentObject(int i){return null;}
 public static FileLoader getInstance(int a){return INSTANCE;}
 public FileLoadOperation loadStreamFile(FileLoadOperationStream s,TLRPC.Document d,Object l,Object p,long o,boolean q,int r){
     requests++;
     if(requests>1 && replacement!=null) operation=replacement;
     if(operation!=null) operation.stream=s;
     return operation;
 }
 public static String getAttachFileName(TLRPC.Document d){return "fixture";}
 public static String getDocumentFileName(TLRPC.Document d){return "fixture.mp4";}
 public File getPathToAttach(TLRPC.Document d){return null;}
 public int getFileReference(Object o){return 0;}
 public void cancelLoadFile(String f){}
}
''',
"org/telegram/messenger/FileLoadOperation.java":'''
package org.telegram.messenger;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
public class FileLoadOperation {
 public volatile int available;
 public volatile File file;
 public volatile boolean finished, failed, race, blockRange;
 public volatile FileLoadOperationStream stream;
 public volatile int removals;
 public final AtomicInteger queries = new AtomicInteger();
 public final CountDownLatch queried = new CountDownLatch(1);
 FileLoadOperation(File f,int a){file=f;available=a;}
 public long[] getDownloadedLengthFromOffset(long o,long l){
    try{return getDownloadedLengthFromOffsetForStream(o,l);}catch(InterruptedException ignored){return new long[2];}
 }
 public long[] getDownloadedLengthFromOffsetForStream(long o,long l) throws InterruptedException {
    int n=queries.incrementAndGet();
    queried.countDown();
    if(blockRange){new CountDownLatch(1).await();}
    if(n==1 && race){available=4; stream.newDataAvailable(); return new long[]{0,0};}
    return new long[]{Math.min(Math.max(0,available-o),l),finished?1:0};
 }
 public File getCurrentFile(){return file;}
 public File getCurrentFileFast(){return file;}
 public boolean isFinished(){return finished;}
 public boolean isStreamFailed(){return failed;}
 public String getFileName(){return "fixture";}
 public void removeStreamListener(FileLoadOperationStream s){removals++;}
}
''',
"org/telegram/messenger/RoundStreamTest.java":'''
package org.telegram.messenger;
import android.net.Uri;
import androidx.media3.datasource.*;
import androidx.media3.common.C;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
public class RoundStreamTest {
 static int checks=0;
 static void check(boolean p,String msg){checks++; if(!p)throw new AssertionError(msg);}
 static File data(byte... b)throws IOException{Path p=Files.createTempFile("stream-fixture",".mp4");Files.write(p,b);p.toFile().deleteOnExit();return p.toFile();}
 static DataSpec spec(long pos,long len){return new DataSpec(Uri.parse("tg://fixture?account=0&rid=0&hash=0&id=12&size=4&dc=1&mime=video/mp4&reference=&name=fixture.mp4"),pos,len);}
 static void init(FileLoadOperation op){FileLoader.INSTANCE.operation=op;FileLoader.INSTANCE.replacement=null;FileLoader.INSTANCE.requests=0;}
 static ExecutorService executor(){return Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r);t.setDaemon(true);return t;});}
 static void race() throws Exception {
   FileLoadOperation op=new FileLoadOperation(data((byte)1,(byte)2,(byte)3,(byte)4),0);op.race=true;init(op);
   FileStreamLoadOperation src=new FileStreamLoadOperation();src.open(spec(0,4));
   byte[] b=new byte[4]; ExecutorService exec=executor();
   Future<Integer> f=exec.submit(()->src.read(b,0,b.length));
   int n=f.get(500,TimeUnit.MILLISECONDS); check(n==4&&Arrays.equals(b,new byte[]{1,2,3,4}),"lost wake read");
   check(src.read(b,0,b.length)==C.RESULT_END_OF_INPUT,"EOF");src.close();exec.shutdownNow();
 }
 static void closing() throws Exception {
   FileLoadOperation op=new FileLoadOperation(null,0);init(op);
   FileStreamLoadOperation src=new FileStreamLoadOperation();src.open(spec(0,4));
   ExecutorService exec=executor();Future<Integer> f=exec.submit(()->src.read(new byte[4],0,4));
   check(op.queried.await(500,TimeUnit.MILLISECONDS),"reader entered");
   src.close();check(f.get(500,TimeUnit.MILLISECONDS)==C.RESULT_END_OF_INPUT,"close while file unavailable");
   check(src.read(new byte[4],0,4)==C.RESULT_END_OF_INPUT,"closed read");exec.shutdownNow();
 }
 static void replacement() throws Exception {
   FileLoadOperation old=new FileLoadOperation(data((byte)9,(byte)9,(byte)9,(byte)9),0);
   FileLoadOperation newop=new FileLoadOperation(data((byte)1,(byte)2,(byte)3,(byte)4),4);
   old.failed=true; // a canceled/failed operation can have a fresh replacement
   init(old);FileLoader.INSTANCE.replacement=newop;
   FileStreamLoadOperation src=new FileStreamLoadOperation();src.open(spec(0,4));byte[] b=new byte[4];
   check(src.read(b,0,4)==4&&Arrays.equals(b,new byte[]{1,2,3,4}),"replacement bytes");check(old.removals==1,"old listener retired");src.close();
 }
 static void sameDocument()throws Exception{
   FileLoadOperation op=new FileLoadOperation(data((byte)1,(byte)2,(byte)3,(byte)4),4);init(op);
   FileStreamLoadOperation a=new FileStreamLoadOperation(),b=new FileStreamLoadOperation();
   a.open(spec(0,4));b.open(spec(0,4));
   a.close();check(FileStreamLoadOperation.allStreams.get(12L)==b,"old close retains newer same document stream");
   b.close();check(!FileStreamLoadOperation.allStreams.containsKey(12L),"owner removed on close"); a.close();
 }
 static void terminal()throws Exception{
   FileLoadOperation op=new FileLoadOperation(null,0);op.failed=true;init(op);
   FileStreamLoadOperation src=new FileStreamLoadOperation();src.open(spec(0,4));ExecutorService exec=executor();
   Future<Boolean> f=exec.submit(()->{try{src.read(new byte[4],0,4);return false;}catch(IOException e){return true;}});
   check(f.get(500,TimeUnit.MILLISECONDS),"terminal failure surfaced");src.close();exec.shutdownNow();
 }
 static void cached()throws Exception{
   FileLoadOperation op=new FileLoadOperation(data((byte)1,(byte)2,(byte)3,(byte)4),4);op.finished=true;init(op);
   FileStreamLoadOperation src=new FileStreamLoadOperation();check(src.open(spec(1,2))==2,"bounded length");
   byte[] b=new byte[4];check(src.read(b,0,4)==2&&b[0]==2&&b[1]==3,"cached seek and requested length");
   check(src.read(b,0,4)==C.RESULT_END_OF_INPUT,"bounded EOF");src.close();
 }
 static void renameGap()throws Exception{
   File original=data((byte)1,(byte)2,(byte)3,(byte)4);
   FileLoadOperation op=new FileLoadOperation(original,4);init(op);FileStreamLoadOperation src=new FileStreamLoadOperation();src.open(spec(0,4));
   byte[] b=new byte[4];check(src.read(b,0,1)==1&&b[0]==1,"first byte");
   File unpublished=new File(original.getParentFile(),original.getName()+".final");check(original.delete(),"temp now absent");op.file=unpublished;op.finished=true;
   check(src.read(b,1,3)==3&&Arrays.equals(b,new byte[]{1,2,3,4}),"retain descriptor across rename gap");src.close();
 }
 static void interruption(boolean blockRange)throws Exception{
   FileLoadOperation op=new FileLoadOperation(null,0);op.blockRange=blockRange;init(op);FileStreamLoadOperation src=new FileStreamLoadOperation();src.open(spec(0,4));
   AtomicReference<Object> outcome=new AtomicReference<>();Thread thread=new Thread(()->{try{src.read(new byte[4],0,4);outcome.set("returned");}catch(InterruptedIOException e){outcome.set(Thread.currentThread().isInterrupted());}catch(Throwable e){outcome.set(e);}});thread.setDaemon(true);thread.start();
   check(op.queried.await(500,TimeUnit.MILLISECONDS),"interrupt reader entered");thread.interrupt();thread.join(500);
   check(!thread.isAlive()&&Boolean.TRUE.equals(outcome.get()),"interrupted IO preserves interrupt");src.close();
 }
 static void unavailable()throws Exception{
   init(null);FileStreamLoadOperation src=new FileStreamLoadOperation();boolean threw=false;
   try{src.open(spec(0,4));}catch(IOException e){threw=true;}
   check(threw,"null loader open fails");src.close();new FileStreamLoadOperation().close();
 }
 static void missingCompleted() throws Exception {
   FileLoadOperation op=new FileLoadOperation(null,4); op.finished=true; init(op);
   FileStreamLoadOperation src=new FileStreamLoadOperation();src.open(spec(0,4));
   ExecutorService exec=executor();Future<Boolean> f=exec.submit(()->{try{src.read(new byte[4],0,4);return false;}catch(IOException e){return true;}});
   check(f.get(7,TimeUnit.SECONDS),"missing finalized file returns IOError not indefinite hang");
   check(op.queries.get()<=8,"no busy spin");src.close();exec.shutdownNow();
 }
 public static void main(String[] args)throws Exception{
   String[] cases=args.length==0?new String[]{"race","closing","replacement","sameDocument","terminal","cached","renameGap","interruption","rangeInterruption","unavailable","missingCompleted"}:args;
   for(String c:cases){switch(c){case "race":race();break;case "closing":closing();break;case "replacement":replacement();break;case "sameDocument":sameDocument();break;case "terminal":terminal();break;case "cached":cached();break;case "renameGap":renameGap();break;case "interruption":interruption(false);break;case "rangeInterruption":interruption(true);break;case "unavailable":unavailable();break;case "missingCompleted":missingCompleted();break;default:throw new AssertionError(c);} System.out.println(c+" PASS");}
   System.out.println("FileStreamLoadOperation actual source: "+checks+" assertions PASS");
 }
}
''',
}
with tempfile.TemporaryDirectory(prefix="round-stream-") as directory:
    root=Path(directory)
    for filename, contents in stubs.items():
        path=root/filename
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(textwrap.dedent(contents))
    src=root/"org/telegram/messenger/FileStreamLoadOperation.java"
    src.write_bytes(production.read_bytes())
    java_files=[str(p) for p in root.rglob("*.java")]
    subprocess.run(["javac","--release","17","-d",str(root/"classes"),*java_files],check=True)
    java=["java","-cp",str(root/"classes"),"org.telegram.messenger.RoundStreamTest"]
    if "--baseline" in sys.argv[2:]:
        failures={"race","closing","replacement","sameDocument","terminal","renameGap","interruption","rangeInterruption","unavailable","missingCompleted"}
        for case in sorted(failures|{"cached"}):
            try:
                result=subprocess.run([*java,case],capture_output=True,text=True,timeout=9)
            except subprocess.TimeoutExpired:
                assert case in failures, case
                print(f"{case}: baseline reproduced process timeout")
                continue
            failed=result.returncode!=0
            assert failed==(case in failures),(case,result.stdout,result.stderr)
            if failed:
                cause=next((line.strip() for line in result.stderr.splitlines() if "Exception" in line or "AssertionError" in line),result.stderr[:120])
                print(f"{case}: baseline reproduced {cause}")
            else:
                print(f"{case}: preserved baseline success")
    else:
        subprocess.run([*java,*sys.argv[2:]],check=True,timeout=20)
