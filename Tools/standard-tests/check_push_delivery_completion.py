#!/usr/bin/env python3
"""Actual per-delivery scheduling/wait and stage completion extracted into host queues.
Synthetic lifecycle only: no tokens, accounts, encrypted pushes, network or Android Doze.
"""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

root=Path(__file__).resolve().parents[2]
msg=root/'TMessagesProj/src/main/java/org/telegram/messenger'
source=(msg/'PushListenerController.java').read_text()
notifs=(msg/'NotificationsController.java').read_text()

def block(source,needle):
    i=source.index(needle); j=source.index('{',i)+1; depth=1
    while depth:
        depth+=(source[j]=='{')-(source[j]=='}');j+=1
    return source[i:j]

dispatch=block(source,'private static void dispatchRemoteMessage(')
process=source.split('public static void processRemoteMessage(',1)[1].split('private static void dispatchRemoteMessage(',1)[0]
terminal=block(process,'finally {\n                    // Every delivery owns')
assert 'private static CountDownLatch' not in source
assert 'final CountDownLatch completion = new CountDownLatch(2)' in dispatch
assert process.count('processNewMessages(arrayList, true, true, countDownLatch);')==2
assert len(re.findall(r'processNewMessages\(arrayList, true, true, countDownLatch\);\s*notificationHandedOff = true;',process))==2
assert process.count('countDownLatch.countDown();')==2
assert 'boolean notificationHandedOff = false;' in process
assert 'if (!notificationHandedOff) countDownLatch.countDown();' in terminal
assert terminal.count('countDownLatch.countDown();')==2
assert 'countDownLatch' not in block(source,'private static void onDecryptError()')
assert 'if (args.length < 2) return;' in process and 'if (TextUtils.isEmpty(data_url)) return;' in process
assert process.index('try {') < process.index('case "OAUTH_REQUEST"') < process.index(terminal)
assert 'countDownLatch.countDown();' in notifs
assert 'messageObjects.isEmpty()' in notifs
assert 'notificationsQueue.postRunnable(() -> {' in notifs
assert 'notificationHandedOff' not in notifs
assert 'PushListenerController.processRemoteMessage' in (msg/'GcmPushListenerService.java').read_text()
timeout=re.search(r'private static final long PUSH_COMPLETION_TIMEOUT_MS = [\d_]+L;',source).group()
java=r'''
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;

public class DeliveryReplay {
    TIMEOUT
    static class BuildVars {static boolean LOGS_ENABLED=true;}
    static class FileLog {
        static final AtomicInteger timeouts=new AtomicInteger(),errors=new AtomicInteger();
        static void d(String tag){if(tag.endsWith("push completion timed out"))timeouts.incrementAndGet();}
        static void e(Throwable e){errors.incrementAndGet();}
    }
    static class Looper {
        static final Object main=new Object();
        static final ThreadLocal<Object> current=new ThreadLocal<>();
        static Object myLooper(){return current.get();}
        static Object getMainLooper(){return main;}
    }
    static class AndroidUtilities {
        static final LinkedBlockingQueue<Runnable> ui=new LinkedBlockingQueue<>();
        static void runOnUIThread(Runnable r){ui.add(r);}
    }
    static class ApplicationLoader {
        static boolean fail;
        static void postInitApplication(){if(fail)throw new IllegalStateException("synthetic init failure");}
    }
    static class StageQueue extends Thread {
        final LinkedBlockingQueue<Runnable> work=new LinkedBlockingQueue<>();
        boolean accept=true;
        Runnable later;
        boolean postRunnable(Runnable r){if(!accept)return false;work.add(r);return true;}
        @Override public void run(){if(later!=null)later.run();}
    }
    static class Utilities {static StageQueue stageQueue=new StageQueue();}
    DISPATCH
    static int n;
    static void check(boolean b,String m){n++;if(!b)throw new AssertionError(m);}
    static void waitOn(CountDownLatch l)throws Exception{
        if(!l.await(2,TimeUnit.SECONDS))throw new AssertionError("test synchronization timeout");
    }
    static Runnable take(BlockingQueue<Runnable> q)throws Exception{
        Runnable r=q.poll(2,TimeUnit.SECONDS);if(r==null)throw new AssertionError("expected scheduled work");return r;
    }
    static void ui()throws Exception{
        Looper.current.set(Looper.main);
        try{take(AndroidUtilities.ui).run();}finally{Looper.current.remove();}
    }
    static void stage()throws Exception{take(Utilities.stageQueue.work).run();}
    static class Worker extends Thread {
        final CountDownLatch exited=new CountDownLatch(1);
        final Consumer<CountDownLatch> delivery;
        volatile boolean interrupted;
        Worker(Consumer<CountDownLatch> d){super("fake-fcm-worker");delivery=d;setDaemon(true);start();}
        @Override public void run(){
            dispatchRemoteMessage("fixture",delivery);
            interrupted=Thread.currentThread().isInterrupted();
            exited.countDown();
        }
        void pending(String reason)throws Exception{check(!exited.await(50,TimeUnit.MILLISECONDS),reason);}
        void done()throws Exception{waitOn(exited);join(1000);}
    }
    // Exercise the exact source finally clause under each synthetic terminal
    // transition. Crypto/account parsing and actual Android queue are excluded.
    static void terminal(CountDownLatch countDownLatch,boolean notificationHandedOff,Runnable action){
        try{action.run();}TERMINAL
    }
    static void early(CountDownLatch l){terminal(l,false,()->{});}
    public static void main(String[]args)throws Exception {
        Worker first=new Worker(DeliveryReplay::early);
        ui();first.pending("first service survives until its stage work");
        stage();first.done();
        Worker later=new Worker(DeliveryReplay::early);
        ui();later.pending("second service must not see first delivery completed");
        stage();later.done();

        // Two simultaneous deliveries have separate latches, even if their
        // stage work completes and notification completion order is reversed.
        AtomicReference<CountDownLatch> a=new AtomicReference<>(),b=new AtomicReference<>();
        Worker wa=new Worker(l->terminal(l,true,()->a.set(l)));
        ui();stage();wa.pending("A waits for its notification queue");
        Worker wb=new Worker(l->terminal(l,true,()->b.set(l)));
        ui();stage();wb.pending("B waits for its own notification queue");
        check(a.get()!=b.get(),"each push owns independent completion");
        b.get().countDown();wb.done();
        wa.pending("B notification must not unblock A");
        a.get().countDown();wa.done();

        // Notification queue can finish inline before stage network resume.
        CountDownLatch entered=new CountDownLatch(1),go=new CountDownLatch(1);
        Worker fast=new Worker(l->terminal(l,true,()->{
            l.countDown();entered.countDown();
            try{waitOn(go);}catch(Exception e){throw new RuntimeException(e);}
        }));
        ui();Thread stage=new Thread(take(Utilities.stageQueue.work));stage.start();
        waitOn(entered);fast.pending("fast notification does not release before stage finishes");
        go.countDown();stage.join(1000);fast.done();

        // A stage parsing exception (or a malformed early-return branch) must
        // finish its own slots; it must not block a later valid push.
        Worker bad=new Worker(l->terminal(l,false,()->{throw new IllegalArgumentException("fixture");}));
        ui();try{stage();throw new AssertionError("fixture must throw");}catch(IllegalArgumentException expected){}
        bad.done();
        Worker valid=new Worker(DeliveryReplay::early);ui();stage();valid.done();

        // Stage rejection or app-init failure cannot leave the service blocked.
        Utilities.stageQueue.accept=false;
        Worker rejected=new Worker(l->{throw new AssertionError("rejected work");});ui();rejected.done();
        Utilities.stageQueue.accept=true;
        ApplicationLoader.fail=true;Worker init=new Worker(DeliveryReplay::early);
        try{ui();throw new AssertionError("original init exception must propagate");}catch(IllegalStateException expected){}
        init.done();ApplicationLoader.fail=false;
        check(FileLog.errors.get()==0,"dispatch does not mask original app-init failure");

        // Invocations already on UI/stage must enqueue and return without
        // blocking a queue required to execute their own completion.
        Thread main=new Thread(()->{
            Looper.current.set(Looper.main);
            dispatchRemoteMessage("fixture",DeliveryReplay::early);
        });main.setDaemon(true);main.start();main.join(500);
        check(!main.isAlive(),"UI caller never waits");
        ui();stage();
        StageQueue actualStage=Utilities.stageQueue;
        actualStage.later=()->dispatchRemoteMessage("fixture",DeliveryReplay::early);
        actualStage.setDaemon(true);actualStage.start();actualStage.join(500);
        check(!actualStage.isAlive(),"stage caller never waits");
        ui();stage();

        Worker interrupted=new Worker(DeliveryReplay::early);ui();
        interrupted.interrupt();interrupted.done();check(interrupted.interrupted,"worker interrupt preserved");
        stage(); // late work completes exactly its own latch; no global state.

        // Exact production timeout: scheduling that never makes progress is
        // bounded without canceling a late notification or inventing delivery.
        Worker unavailable=new Worker(DeliveryReplay::early);
        Runnable late=take(AndroidUtilities.ui);
        unavailable.pending("stalled queue does not return immediately");
        long start=System.nanoTime();
        check(unavailable.exited.await(PUSH_COMPLETION_TIMEOUT_MS+2000,TimeUnit.MILLISECONDS),"bounded unavailable queue");
        check(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)>=PUSH_COMPLETION_TIMEOUT_MS-1000,"actual production wait budget exercised");
        check(FileLog.timeouts.get()==1,"timeout recorded generically");
        Looper.current.set(Looper.main);try{late.run();}finally{Looper.current.remove();}
        stage(); // late work remains valid; another delivery is isolated.
        Worker last=new Worker(DeliveryReplay::early);ui();last.pending("late old completion never affects later push");stage();last.done();
        System.out.println("PASS "+n+" actual push dispatch/dual completion/independence/queue retirement assertions (host synthetic)");
    }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    t=Path(tmp)
    fixture=t/'DeliveryReplay.java'
    fixture.write_text(java.replace('    TIMEOUT',timeout,1).replace('DISPATCH',dispatch).replace('TERMINAL',terminal))
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(t),str(fixture)],check=True)
    subprocess.run(['java','-cp',str(t),'DeliveryReplay'],check=True)
    if len(sys.argv)>1:
        sdk=Path(sys.argv[1])
        # Compile actual dispatch helper against Android Looper; only app-specific
        # log/queue/application bindings are minimal API boundary stubs.
        f=t/'AndroidDispatch.java'
        f.write_text('''import android.os.Looper;
import java.util.concurrent.*;import java.util.function.Consumer;
class AndroidDispatch {
 static class BuildVars {static boolean LOGS_ENABLED;}
 static class FileLog {static void d(String s){} static void e(Throwable t){}}
 static class AndroidUtilities {static void runOnUIThread(Runnable r){}}
 static class ApplicationLoader {static void postInitApplication(){}}
 static class StageQueue extends Thread{boolean postRunnable(Runnable r){return true;}}
 static class Utilities {static StageQueue stageQueue;}
'''+timeout+'\n'+dispatch+'\n}')
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(sdk),'-d',str(t),str(f)],check=True)
        print('PASS actual push dispatch helper compile against Android API jar (app boundaries stubbed)')
