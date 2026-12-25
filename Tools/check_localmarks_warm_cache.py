#!/usr/bin/env python3
"""Actual LocalAudioMarks class with in-memory AtomicFile/context/account stand-ins."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/LocalAudioMarks.java').read_text()
body=s[s.index('public final class LocalAudioMarks'):].replace('public final class LocalAudioMarks','static final class LocalAudioMarks',1)
java='''import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
public class LocalMarksFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class File{String path;File(String p){path=p;}File(File p,String child){path=(p==null?"":p.path+"/")+child;}}
 static class Context{int directories;boolean throwDirectory,nullDirectory;File getNoBackupFilesDir(){directories++;if(throwDirectory)throw new SecurityException("directory denied");return nullDirectory?null:new File("fixture-only");}}
 static class ApplicationLoader{static Context applicationContext=new Context();}
 static class UserConfig{static final int MAX_ACCOUNT_COUNT=4;static long[] owners={101,202,303,404};final int account;UserConfig(int a){account=a;}static UserConfig getInstance(int i){return new UserConfig(i);}long getClientUserId(){return owners[account];}}
 static class FileOutputStream extends ByteArrayOutputStream{boolean fail;FileOutputStream(boolean f){fail=f;}@Override public synchronized void write(byte[] b)throws IOException{if(fail)throw new IOException("write failed");super.write(b,0,b.length);}}
 static class AtomicFile{static Map<String,byte[]> data=new HashMap<>();static int constructions,reads,writes,commits,failures;static boolean readFault,writeFault,swapOwnerOnRead,swapOwnerOnWrite;final File file;AtomicFile(File f){constructions++;file=f;}InputStream openRead()throws IOException{reads++;if(swapOwnerOnRead)UserConfig.owners[0]=999;if(readFault)throw new IOException("read failure");byte[] b=data.get(file.path);if(b==null)throw new FileNotFoundException();return new ByteArrayInputStream(b);}FileOutputStream startWrite(){writes++;if(swapOwnerOnWrite)UserConfig.owners[0]=999;return new FileOutputStream(writeFault);}void finishWrite(FileOutputStream out){commits++;data.put(file.path,out.toByteArray());}void failWrite(FileOutputStream out){failures++;}}
'''+body+'''
 static long[] get(int account,long owner,long did,int mid,long doc){return LocalAudioMarks.get(account,owner,did,mid,doc);}
 static void eq(long[] a,long... b){ok(Arrays.equals(a,b),"exact marks "+Arrays.toString(a));}
 public static void main(String[] args){
  Context context=ApplicationLoader.applicationContext;AtomicFile.data.put("fixture-only/local_audio_marks_0","101\\n7:8:9=9000,2000,5000,\\n".getBytes(StandardCharsets.UTF_8));
  long[] a=get(0,101,7,8,9);eq(a,2000,5000,9000);ok(AtomicFile.constructions==1&&AtomicFile.reads==1&&context.directories==1,"exact cold factory/read/probe");a[0]=1234;long[] b=get(0,101,7,8,9);eq(b,2000,5000,9000);ok(a!=b,"nonempty independent clones");ok(AtomicFile.constructions==1&&context.directories==2,"warm wrapper allocations eliminated, directory probe retained");
  long[] missing1=get(0,101,7,8,10),missing2=get(0,101,7,8,10);ok(missing1.length==0&&missing2.length==0&&missing1!=missing2,"fresh empty identity preserved");
  int wrappers=AtomicFile.constructions,probes=context.directories;for(int i=0;i<10000;i++){long[] x=get(0,101,7,8,i%2==0?9:10);if((i%2==0&&x.length!=3)||(i%2!=0&&x.length!=0))throw new AssertionError();}ok(AtomicFile.constructions==wrappers&&context.directories==probes+10000,"10k warm calls retain dir semantics, avoid wrapper allocations");
  context.throwDirectory=true;boolean threw=false;try{get(0,101,7,8,9);}catch(SecurityException e){threw=true;}ok(threw,"warm directory failure propagated same as before");context.throwDirectory=false;context.nullDirectory=true;eq(get(0,101,7,8,9),2000,5000,9000);context.nullDirectory=false;
  ApplicationLoader.applicationContext=null;eq(get(0,101,7,8,9));ApplicationLoader.applicationContext=context;eq(get(-1,101,7,8,9));eq(get(4,101,7,8,9));eq(get(0,202,7,8,9));eq(get(0,101,0,8,9));eq(get(0,101,7,0,9));eq(get(0,101,7,8,0));
  long rev=LocalAudioMarks.revision();ok(LocalAudioMarks.put(0,101,7,8,9,7000),"warm put commits");ok(LocalAudioMarks.revision()==rev+1&&AtomicFile.commits==1,"same native revision and atomic commit");eq(get(0,101,7,8,9),2000,5000,7000,9000);
  AtomicFile.writeFault=true;rev=LocalAudioMarks.revision();ok(!LocalAudioMarks.put(0,101,7,8,9,11000)&&LocalAudioMarks.revision()==rev&&AtomicFile.failures==1,"failed write no revision or publish");AtomicFile.writeFault=false;eq(get(0,101,7,8,9),2000,5000,7000,9000);
  UserConfig.owners[0]=606;int reads=AtomicFile.reads;eq(get(0,606,7,8,9));ok(AtomicFile.reads==reads+1,"same-slot new owner cold read, old owner not exposed");eq(get(0,101,7,8,9));ok(LocalAudioMarks.put(0,606,7,8,9,3000),"new owner independent put");eq(get(0,606,7,8,9),3000);UserConfig.owners[0]=101;eq(get(0,101,7,8,9));
  AtomicFile.readFault=true;eq(get(1,202,7,8,9));AtomicFile.readFault=false;int coldReads=AtomicFile.reads;eq(get(1,202,7,8,9));ok(AtomicFile.reads==coldReads,"existing cold read failure publishes empty cache unchanged");
  UserConfig.owners[0]=707;AtomicFile.swapOwnerOnRead=true;eq(get(0,707,7,8,9));ok(UserConfig.owners[0]==999,"owner switched during cold read; no stale values returned");AtomicFile.swapOwnerOnRead=false;eq(get(0,999,7,8,9));
  AtomicFile.swapOwnerOnWrite=true;UserConfig.owners[0]=808;rev=LocalAudioMarks.revision(); // explicit change to another owner before write commit
  AtomicFile.swapOwnerOnWrite=true;ok(!LocalAudioMarks.put(0,808,7,8,9,12345)&&LocalAudioMarks.revision()==rev,"owner switched during put; no stale commit/revision");AtomicFile.swapOwnerOnWrite=false;
  System.out.println("PASS "+checks+" exact warm cache/fresh array/directory/owner/atomic persistence assertions; 10000 warm file wrapper allocations avoided");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'LocalMarksFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
