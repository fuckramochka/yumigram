#!/usr/bin/env python3
"""Keep-alive reservation + scheduler admission regressions. Local JVM fakes
only: no Android scheduling, push, account, wakelock or network operation."""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
main=root/'TMessagesProj/src/main/java/org/telegram/messenger'
keep=main/'KeepAliveJob.java'
job=(main/'support/JobIntentService.java').read_text()
assert 'public static void enqueueWork(@NonNull Context context, @NonNull Class cls' in job
assert 'public static void enqueueWork(@NonNull Context context, @NonNull ComponentName component,' in job
assert 'protected static boolean enqueueWorkChecked(@NonNull Context context, @NonNull Class<?> cls,' in job
assert 'return mJobScheduler.enqueue(mJobInfo, new JobWorkItem(work)) == JobScheduler.RESULT_SUCCESS;' in job
assert 'return we.enqueueWork(work);' in job
assert 'new JobWorkItem(work)' in job and 'new Intent(work)' in job
assert 'new Intent().putExtra(EXTRA_ADMISSION, admission)' in keep.read_text()
assert 'postRunnable(finishByTimeout, 60 * 1000)' in keep.read_text()
# Generic work completion remains owned by the original service processor:
# stale work is returned as a no-op and still gets exactly one normal complete.
assert 'onHandleWork(work.getIntent());' in job
assert job.count('work.complete();')==1

def put(tmp,name,content):
    p=tmp/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(content);return str(p)

def compile_run(tmp,sources,entry):
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(tmp),*sources],check=True)
    subprocess.run(['java','-cp',str(tmp),entry],check=True)

# Compile the real KeepAliveJob unchanged against a fake Android admission
# API/queue. Real CountDownLatch/thread interleavings, no actual wait budget.
with tempfile.TemporaryDirectory() as d:
    tmp=Path(d)
    intent=put(tmp,'android/content/Intent.java','''package android.content;
public class Intent {
 private final java.util.HashMap<String,String> values = new java.util.HashMap<>();
 public Intent(){}
 public Intent(Intent other){values.putAll(other.values);}
 public Intent putExtra(String key,String value){values.put(key,value);return this;}
 public String getStringExtra(String key){return values.get(key);}
}''')
    service=put(tmp,'org/telegram/messenger/support/JobIntentService.java','''package org.telegram.messenger.support;
import android.content.Intent;
public abstract class JobIntentService {
 public static int attempts; public static boolean accepted=true,fail;
 public static Intent last;
 public static java.util.function.Consumer<Intent> concurrentDelivery;
 protected static boolean enqueueWorkChecked(Object context,Class<?> service,int jobId,Intent intent){
  if(jobId!=1000)throw new AssertionError("job id changed");
  attempts++;last=new Intent(intent); // platform delivery snapshots extras
  if(concurrentDelivery!=null)concurrentDelivery.accept(last);
  if(fail)throw new IllegalStateException("synthetic scheduler rejection");
  return accepted;
 }
 protected abstract void onHandleWork(Intent intent);
}''')
    fake=put(tmp,'org/telegram/messenger/Stubs.java','''package org.telegram.messenger;
class ApplicationLoader {static final Object applicationContext=new Object();}
class BuildVars {static final boolean LOGS_ENABLED=false;}
class FileLog {static void d(String text){}}
class Utilities {static final Queue globalQueue=new Queue();}
class Queue {
 final java.util.ArrayList<Runnable> timeouts=new java.util.ArrayList<>();
 volatile boolean rejectTimeout,failTimeout;
 boolean postRunnable(Runnable task){task.run();return true;} // deterministic serialized caller
 synchronized boolean postRunnable(Runnable task,long delay){
  if(delay!=60000L)throw new AssertionError("keep-alive budget changed: "+delay);
  if(failTimeout)throw new IllegalStateException("synthetic timeout queue failure");
  if(rejectTimeout)return false;
  timeouts.add(task);notifyAll();return true;
 }
 void cancelRunnable(Runnable task){} // deliberately retain a retired callback for replay
 synchronized int count(){return timeouts.size();}
 synchronized Runnable await(int previous)throws Exception{
  long until=System.currentTimeMillis()+3000;
  while(timeouts.size()<=previous&&System.currentTimeMillis()<until)wait(Math.max(1,until-System.currentTimeMillis()));
  if(timeouts.size()<=previous)throw new AssertionError("work never armed existing timeout");
  return timeouts.get(previous);
 }
}''')
    test=put(tmp,'org/telegram/messenger/Test.java','''package org.telegram.messenger;
import android.content.Intent;
import org.telegram.messenger.support.JobIntentService;
public class Test {
 static final String KEY="org.telegram.messenger.keep_alive_admission";
 static final KeepAliveJob service=new KeepAliveJob();
 static final Queue queue=Utilities.globalQueue;
 static int tests;
 static void check(boolean b,String label){tests++;if(!b)throw new AssertionError(label);}
 static Intent last(){return new Intent(JobIntentService.last);}
 static Thread enter(Intent intent){Thread t=new Thread(()->service.onHandleWork(intent));t.setDaemon(true);t.start();return t;}
 static void done(Thread t,String label)throws Exception{t.join(3000);check(!t.isAlive(),label);}
 static void expectAttempt(int expected){check(JobIntentService.attempts==expected,"unexpected duplicate/suppressed admission");}
 public static void main(String[] args)throws Exception{
  // Scheduler rejection and exception release the exact reservation so a
  // later real push can retry, with no new timer or synthetic push.
  JobIntentService.accepted=false;KeepAliveJob.startJob();expectAttempt(1);
  JobIntentService.fail=true;KeepAliveJob.startJob();expectAttempt(2);
  JobIntentService.fail=false;JobIntentService.accepted=true;KeepAliveJob.startJob();expectAttempt(3);
  Intent a=last();check(a.getStringExtra(KEY)!=null,"ownership token carried by real intent");
  KeepAliveJob.startJob();expectAttempt(3);
  KeepAliveJob.finishJob();KeepAliveJob.startJob();expectAttempt(4);
  Intent b=last();check(!a.getStringExtra(KEY).equals(b.getStringExtra(KEY)),"new reservation distinct");
  int timeouts=queue.count();
  done(enter(a),"retired work A must not block or claim newer B");
  done(enter(new Intent()),"legacy/unowned work must finish harmlessly");
  check(queue.count()==timeouts,"stale work armed no timeout");
  Thread running=enter(b);Runnable retiredTimeout=queue.await(timeouts);
  check(running.isAlive(),"accepted work B owns latch");
  done(enter(b),"duplicate work must not replace running latch");
  KeepAliveJob.startJob();expectAttempt(4);
  KeepAliveJob.finishJob();done(running,"normal network finish released active work");

  // Previously canceled timeout cannot release a later work item.
  KeepAliveJob.startJob();expectAttempt(5);
  Intent c=last();timeouts=queue.count();running=enter(c);Runnable cTimeout=queue.await(timeouts);
  retiredTimeout.run();check(running.isAlive(),"stale timeout cannot finish new C");
  KeepAliveJob.startJob();expectAttempt(5);
  cTimeout.run();done(running,"same existing 60 second timeout releases its own work");

  // If interrupted, or the existing timeout cannot be posted, retire only
  // that admission. Neither path leaves an indefinite pending/running flag.
  KeepAliveJob.startJob();expectAttempt(6);timeouts=queue.count();
  final Intent interruptedIntent=last(); final boolean[] restoredInterrupt={false};
  running=new Thread(()->{service.onHandleWork(interruptedIntent);restoredInterrupt[0]=Thread.currentThread().isInterrupted();});
  running.setDaemon(true);running.start();queue.await(timeouts);
  running.interrupt();done(running,"interrupted worker retires exact state");
  check(restoredInterrupt[0],"interrupt status restored after timeout cancellation");
  KeepAliveJob.startJob();expectAttempt(7);queue.rejectTimeout=true;done(enter(last()),"timeout queue rejection cannot await forever");
  queue.rejectTimeout=false;KeepAliveJob.startJob();expectAttempt(8);queue.failTimeout=true;done(enter(last()),"timeout queue exception retires reservation");
  queue.failTimeout=false;KeepAliveJob.startJob();expectAttempt(9);KeepAliveJob.finishJob();

  // Work can enter while its admission result is returning. If it is
  // already executing, a failed/uncertain result must not release the
  // real latch or let a second push claim it.
  final Thread[] admittedWorker={null};final Runnable[] admittedTimeout={null};
  JobIntentService.accepted=false;
  JobIntentService.concurrentDelivery=intent->{
   int before=queue.count();admittedWorker[0]=enter(intent);
   try{admittedTimeout[0]=queue.await(before);}catch(Exception e){throw new AssertionError(e);}
  };
  KeepAliveJob.startJob();expectAttempt(10);JobIntentService.concurrentDelivery=null;
  check(admittedWorker[0].isAlive(),"concurrent real delivery retained despite failed result");
  KeepAliveJob.startJob();expectAttempt(10);
  admittedTimeout[0].run();done(admittedWorker[0],"real admitted owner finished normally");
  JobIntentService.accepted=true;KeepAliveJob.startJob();expectAttempt(11);KeepAliveJob.finishJob();
  System.out.println("PASS "+tests+" real KeepAliveJob reservation/latch regression assertions");
 }
}''')
    compile_run(tmp,[intent,service,fake,str(keep),test],'org.telegram.messenger.Test')

# Extract the real platform enqueuer methods to exercise their exact return
# semantics and preserve the old void API. No real JobScheduler or wakelock.
def method(source,needle,start=0):
    a=source.index(needle,start);b=source.index('{',a)+1;depth=1
    while depth:
        depth+=(source[b]=='{')-(source[b]=='}');b+=1
    return source[a:b]
compat=method(job,'boolean enqueueWork(Intent work) {',job.index('static final class CompatWorkEnqueuer'))
scheduler=method(job,'boolean enqueueWork(Intent work) {',job.index('static final class JobWorkEnqueuer'))
checked=method(job,'private static boolean enqueueWorkChecked(')
checked_class=method(job,'protected static boolean enqueueWorkChecked(')
public_component=method(job,'public static void enqueueWork(@NonNull Context context, @NonNull ComponentName component,')
public_class=method(job,'public static void enqueueWork(@NonNull Context context, @NonNull Class cls,')
with tempfile.TemporaryDirectory() as d:
    tmp=Path(d)
    test=put(tmp,'Test.java','''public class Test {
 @interface NonNull {}
 static final String TAG="test";static final boolean DEBUG=false;
 static class Log{static void d(String k,String v){}}
 static class FileLog{static void e(Throwable t,boolean send){if(send)throw new AssertionError();}}
 static class Intent {final String token;ComponentName component;Intent(String t){token=t;}Intent(Intent x){token=x.token;}void setComponent(ComponentName c){component=c;}}
 static class ComponentName {ComponentName(){}ComponentName(Context c,Class<?> cls){}}
 static class Context {boolean accepted;int starts;Intent sent;ComponentName startService(Intent i){starts++;sent=i;return accepted?new ComponentName():null;}}
 static class WakeLock {boolean fail;int acquisitions;void acquire(long timeout){check(timeout==60000L,"existing launch lock budget");acquisitions++;if(fail)throw new IllegalStateException();}}
 static class JobWorkItem {Intent work;JobWorkItem(Intent work){this.work=work;}}
 static class JobScheduler {static final int RESULT_SUCCESS=1,RESULT_FAILURE=0;int result,calls;JobWorkItem sent;boolean fail;int enqueue(Object info,JobWorkItem w){calls++;sent=w;if(fail)throw new IllegalStateException();return result;}}
 abstract static class WorkEnqueuer {ComponentName mComponentName=new ComponentName();int ids;void ensureJobId(int id){check(id==1000,"unchanged job id");ids++;}abstract boolean enqueueWork(Intent work);}
 static class JobWorkEnqueuer extends WorkEnqueuer {Object mJobInfo=new Object();JobScheduler mJobScheduler=new JobScheduler();
'''+scheduler+'''
 }
 static class CompatWorkEnqueuer extends WorkEnqueuer {Context mContext=new Context();WakeLock mLaunchWakeLock=new WakeLock();boolean mLaunchingService,mServiceProcessing;
'''+compat+'''
 }
 static final Object sLock=new Object();static WorkEnqueuer selected;
 static WorkEnqueuer getWorkEnqueuer(Context c,ComponentName n,boolean hasId,int id){return selected;}
'''+checked+'\n'+checked_class+'\n'+public_component+'\n'+public_class+'''
 static int tests;
 static void check(boolean b,String label){tests++;if(!b)throw new AssertionError(label);}
 public static void main(String[] args){
  Intent work=new Intent("owner");Context c=new Context();
  JobWorkEnqueuer modern=new JobWorkEnqueuer();selected=modern;
  modern.mJobScheduler.result=JobScheduler.RESULT_FAILURE;
  check(!enqueueWorkChecked(c,Test.class,1000,work),"RESULT_FAILURE rejected");
  modern.mJobScheduler.result=JobScheduler.RESULT_SUCCESS;
  check(enqueueWorkChecked(c,Test.class,1000,work),"RESULT_SUCCESS accepted");
  check(modern.mJobScheduler.sent.work==work,"JobWorkItem carries exact original intent");
  modern.mJobScheduler.fail=true;try{enqueueWorkChecked(c,Test.class,1000,work);throw new AssertionError();}catch(IllegalStateException expected){}
  modern.mJobScheduler.fail=false;modern.mJobScheduler.result=JobScheduler.RESULT_FAILURE;
  enqueueWork(c,Test.class,1000,work);enqueueWork(c,new ComponentName(),1000,work); // prior void overloads
  check(modern.mJobScheduler.calls==5,"void entry dispatch compatibility");
  CompatWorkEnqueuer legacy=new CompatWorkEnqueuer();selected=legacy;
  check(!enqueueWorkChecked(c,Test.class,1000,work),"null startService rejected");
  check(!legacy.mLaunchingService&&legacy.mLaunchWakeLock.acquisitions==0,"no lock for rejected start");
  legacy.mContext.accepted=true;check(enqueueWorkChecked(c,Test.class,1000,work),"non-null startService admitted");
  check(legacy.mContext.sent!=work&&legacy.mContext.sent.token.equals(work.token),"compat copy retains reservation extra");
  check(legacy.mContext.sent.component==legacy.mComponentName,"compat explicit service retained");
  check(enqueueWorkChecked(c,Test.class,1000,work),"second admitted start");
  check(legacy.mLaunchWakeLock.acquisitions==1,"existing single launch lock policy");
  legacy.mLaunchingService=false;legacy.mLaunchWakeLock.fail=true;
  check(enqueueWorkChecked(c,Test.class,1000,work),"post-admission lock exception not mislabeled rejected");
  System.out.println("PASS "+tests+" actual enqueuer return/compatibility assertions");
 }
}''')
    compile_run(tmp,[test],'Test')
