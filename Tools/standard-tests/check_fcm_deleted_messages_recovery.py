#!/usr/bin/env python3
"""Run actual FCM deletion callback against synthetic UI/stage/account queues.
No FCM payload/token, user records, server traffic or Android runtime is involved.
"""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
source=root/'TMessagesProj/src/main/java/org/telegram/messenger/GcmPushListenerService.java'
s=source.read_text()
def block(src, signature):
    i=src.index(signature);j=src.index('{',i)+1;depth=1
    while depth:
        depth+=(src[j]=='{')-(src[j]=='}');j+=1
    return src[i:j]
recovery=block(s,'public void onDeletedMessages()')
assert 'new CountDownLatch(1)' in recovery
assert recovery.index('postInitApplication()') < recovery.index('Utilities.stageQueue.postRunnable(') < recovery.index('getDifference()')
assert recovery.index('isClientActivated()') < recovery.index('ConnectionsManager.onInternalPushReceived(account)') < recovery.index('resumeNetworkMaybe()') < recovery.index('getDifference()')
assert 'if (Looper.myLooper() == handler.getLooper())' in recovery
assert 'recoveryStarted.await(5, TimeUnit.SECONDS)' in recovery
assert 'Thread.currentThread().interrupt()' in recovery
assert 'RemoteMessage' not in recovery and 'sendRegistrationToServer' not in recovery
assert 'postDelayed' not in recovery and 'registerForPush' not in recovery

# Shared source-compatible test APIs; no real network implementation.
common={
'androidx/annotation/NonNull.java':'package androidx.annotation; public @interface NonNull{}',
'com/google/firebase/messaging/FirebaseMessagingService.java':'''package com.google.firebase.messaging;public class FirebaseMessagingService {
 public void onMessageReceived(RemoteMessage message){}public void onNewToken(String token){}public void onDeletedMessages(){}
}''',
'com/google/firebase/messaging/RemoteMessage.java':'''package com.google.firebase.messaging;import java.util.Map;public class RemoteMessage{
 public String getFrom(){throw new AssertionError("no message payload");}public Map<String,String> getData(){throw new AssertionError("no message payload");}public long getSentTime(){throw new AssertionError("no message payload");}
}''',
'org/telegram/messenger/BuildVars.java':'package org.telegram.messenger;public class BuildVars{public static boolean LOGS_ENABLED=false;}',
'org/telegram/messenger/FileLog.java':'package org.telegram.messenger;public class FileLog{public static void d(String s){}}',
'org/telegram/messenger/PushListenerController.java':'''package org.telegram.messenger;public class PushListenerController{
 public static final int PUSH_TYPE_FIREBASE=2;public static void processRemoteMessage(int t,String payload,long time){throw new AssertionError("no payload");}
 public static void sendRegistrationToServer(int type,String token){throw new AssertionError("no token");}
}''',
'org/telegram/messenger/AndroidUtilities.java':'package org.telegram.messenger;public class AndroidUtilities{public static void runOnUIThread(Runnable r){throw new AssertionError("not deletion route");}}',
'org/telegram/messenger/ApplicationLoader.java':'''package org.telegram.messenger;import android.os.Handler;
 public class ApplicationLoader{public static Handler applicationHandler;public static boolean failInit;public static int inits;
 public static void postInitApplication(){inits++;if(failInit)throw new IllegalStateException("synthetic unavailable");}
}''',
'org/telegram/messenger/UserConfig.java':'''package org.telegram.messenger;public class UserConfig{
 public static final int MAX_ACCOUNT_COUNT=5;public static boolean[] activated=new boolean[5];int account;
 public static UserConfig getInstance(int a){UserConfig c=new UserConfig();c.account=a;return c;}
 public boolean isClientActivated(){return activated[account];}
}''',
'org/telegram/messenger/Utilities.java':'''package org.telegram.messenger;import java.util.concurrent.LinkedBlockingQueue;
 public class Utilities{public static Queue stageQueue=new Queue();public static class Queue{
 public final LinkedBlockingQueue<Runnable> tasks=new LinkedBlockingQueue<>();public boolean reject;
 public boolean postRunnable(Runnable r){return !reject&&tasks.offer(r);}
 }}''',
'org/telegram/tgnet/ConnectionsManager.java':'''package org.telegram.tgnet;import java.util.*;public class ConnectionsManager{
 public static List<String> events=Collections.synchronizedList(new ArrayList<>());
 public static int failed=-1;int account;
 public static void onInternalPushReceived(int a){events.add("wake"+a);if(a==failed)throw new IllegalStateException("synthetic retired slot");}
 public static ConnectionsManager getInstance(int a){ConnectionsManager m=new ConnectionsManager();m.account=a;return m;}
 public void resumeNetworkMaybe(){events.add("resume"+account);}
}''',
'org/telegram/messenger/MessagesController.java':'''package org.telegram.messenger;import org.telegram.tgnet.ConnectionsManager;
 public class MessagesController{int account;public static MessagesController getInstance(int a){MessagesController m=new MessagesController();m.account=a;return m;}
 public void getDifference(){ConnectionsManager.events.add("difference"+account);}
}'''
}
host={
'android/os/Looper.java':'''package android.os;public class Looper{
 public static final Looper MAIN=new Looper();public static final ThreadLocal<Looper> current=new ThreadLocal<>();
 public static Looper myLooper(){return current.get();}
}''',
'android/os/Handler.java':'''package android.os;import java.util.concurrent.LinkedBlockingQueue;public class Handler{
 public final LinkedBlockingQueue<Runnable> tasks=new LinkedBlockingQueue<>();public boolean reject;
 public Looper getLooper(){return Looper.MAIN;}public boolean post(Runnable r){return !reject&&tasks.offer(r);}
}'''
}
test=r'''
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import org.telegram.messenger.*;
import org.telegram.tgnet.ConnectionsManager;
public class Test{
 static int checks;
 static void check(boolean b,String reason){checks++;if(!b)throw new AssertionError(reason);}
 static void reset(boolean...active){
  ApplicationLoader.applicationHandler=new Handler();ApplicationLoader.failInit=false;ApplicationLoader.inits=0;
  Utilities.stageQueue=new Utilities.Queue();ConnectionsManager.events.clear();ConnectionsManager.failed=-1;
  Arrays.fill(UserConfig.activated,false);System.arraycopy(active,0,UserConfig.activated,0,active.length);
  Looper.current.remove();
 }
 static Runnable awaitTask(BlockingQueue<Runnable> q)throws Exception{
  Runnable r=q.poll(2,TimeUnit.SECONDS);if(r==null)throw new AssertionError("callback queue not reached");return r;
 }
 static void finish(Thread worker)throws Exception{worker.join(2000);check(!worker.isAlive(),"bounded callback returns after local admission");}
 static Thread launch(){Thread t=new Thread(()->new GcmPushListenerService().onDeletedMessages());t.start();return t;}
 static void bootstrap()throws Exception{awaitTask(ApplicationLoader.applicationHandler.tasks).run();}
 static void stage()throws Exception{awaitTask(Utilities.stageQueue.tasks).run();}
 public static void main(String[]args)throws Exception{
  reset(false,true,false,true,false);
  Thread worker=launch();
  Runnable init=awaitTask(ApplicationLoader.applicationHandler.tasks);
  check(worker.isAlive()&&ApplicationLoader.inits==0&&ConnectionsManager.events.isEmpty(),"worker waits for application bootstrap");
  init.run();check(ApplicationLoader.inits==1&&worker.isAlive(),"worker waits for stage, not server reply");
  stage();finish(worker);
  check(ConnectionsManager.events.equals(List.of("wake1","resume1","difference1","wake3","resume3","difference3")),"all and only current activated accounts in native order");
  ConnectionsManager.events.clear();worker=launch();bootstrap();check(worker.isAlive(),"later callback has independent latch");stage();finish(worker);
  check(ConnectionsManager.events.size()==6,"second callback performs its own bounded pass");
  reset(false,false);worker=launch();bootstrap();stage();finish(worker);
  check(ConnectionsManager.events.isEmpty(),"signed-out no network sync");
  reset(true,true);worker=launch();bootstrap();
  UserConfig.activated[0]=false;UserConfig.activated[2]=true;stage();finish(worker);
  check(ConnectionsManager.events.equals(List.of("wake1","resume1","difference1","wake2","resume2","difference2")),"activation revalidated at actual stage execution");
  reset(true,true,true);ConnectionsManager.failed=1;worker=launch();bootstrap();stage();finish(worker);
  check(ConnectionsManager.events.equals(List.of("wake0","resume0","difference0","wake1","wake2","resume2","difference2")),"retired account failure cannot block other accounts");
  reset(true);ApplicationLoader.failInit=true;worker=launch();bootstrap();finish(worker);
  check(Utilities.stageQueue.tasks.isEmpty()&&ConnectionsManager.events.isEmpty(),"initialization failure skips sync");
  reset(true);Utilities.stageQueue.reject=true;worker=launch();bootstrap();finish(worker);
  check(ConnectionsManager.events.isEmpty()&&Utilities.stageQueue.tasks.isEmpty(),"stage queue rejection releases waiter");
  reset(true);ApplicationLoader.applicationHandler.reject=true;worker=launch();finish(worker);
  check(ApplicationLoader.inits==0&&Utilities.stageQueue.tasks.isEmpty(),"UI queue rejection no sync");
  reset(true);ApplicationLoader.applicationHandler=null;worker=launch();finish(worker);
  check(ApplicationLoader.inits==0&&ConnectionsManager.events.isEmpty(),"handler unavailable no sync");
  reset(true);Looper.current.set(Looper.MAIN);new GcmPushListenerService().onDeletedMessages();
  check(ApplicationLoader.inits==1&&ConnectionsManager.events.isEmpty(),"UI caller never blocks stage");
  stage();check(ConnectionsManager.events.equals(List.of("wake0","resume0","difference0")),"UI caller still async sync");
  reset(true);boolean[] interrupted={false};
  Thread t=new Thread(()->{new GcmPushListenerService().onDeletedMessages();interrupted[0]=Thread.currentThread().isInterrupted();});
  t.start();init=awaitTask(ApplicationLoader.applicationHandler.tasks);t.interrupt();finish(t);
  check(interrupted[0],"interrupt status preserved");init.run();stage();
  check(ConnectionsManager.events.size()==3,"queued work remains single ordinary recovery after interruption");
  System.out.println(checks+" actual FCM deletion callback recovery/lifecycle assertions passed (synthetic)");
 }
}
'''
jdk=Path(os.environ.get('JAVA_HOME',str(root.parent/'T8-QA/jdk')))
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else 'java'
javac=str(jdk/'bin/javac') if (jdk/'bin/javac').exists() else 'javac'
def files(p,dict_):
    for name,value in dict_.items():
        f=p/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(value)
with tempfile.TemporaryDirectory(prefix='fcm-deleted-messages-') as td:
    p=Path(td);files(p,common);files(p,host);(p/'Test.java').write_text(test)
    subprocess.run([javac,'-d',td,str(source),*map(str,p.rglob('*.java'))],check=True)
    subprocess.run([java,'-cp',td,'Test'],check=True)
api=root.parent/'T8-QA/android/android.jar'
if api.exists():
    with tempfile.TemporaryDirectory(prefix='fcm-deleted-api36-') as td:
        p=Path(td);files(p,common)
        subprocess.run([javac,'-cp',str(api),'-d',td,str(source),*map(str,p.rglob('*.java'))],check=True)
        print('Android API36 Handler/Looper signature compile passed (Firebase/Telegram boundaries stubbed)')
