#!/usr/bin/env python3
"""Actual reader + parser, synthetic OS records only. No Android records are accessed."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
package = root/'TMessagesProj/src/main/java/org/telegram/messenger/yumigram'
reader = package/'YumiNativeCrashReport.java'
parser = package/'YumiNativeTombstoneSummary.java'
src = reader.read_text()
assert src.count('getTraceInputStream()') == 1
for forbidden in ('getDescription(', 'getProcessStateSummary(', 'getPid(', 'FileLog', 'System.out', 'FileOutputStream', 'getInstance(', 'getStatus(', 'getHistoricalProcessExitReasons(null'):
    assert forbidden not in src, forbidden
stubs = {
    'android/os/Build.java': '''package android.os; public final class Build { public static final class VERSION { public static int SDK_INT=31; } }''',
    'android/os/Process.java': '''package android.os; public final class Process { public static int uid=12345; public static int myUid(){return uid;} }''',
    'android/app/Application.java': '''package android.app; public final class Application { public static String name="me.yumi"; public static String getProcessName(){return name;} }''',
    'android/content/pm/ApplicationInfo.java': '''package android.content.pm; public class ApplicationInfo { public int uid=12345; public String packageName="me.yumi"; }''',
    'android/content/Context.java': '''package android.content; import android.app.ActivityManager; import android.content.pm.ApplicationInfo;
public class Context { public ActivityManager am; public String pkg="me.yumi"; public ApplicationInfo info=new ApplicationInfo();
 public Context(ActivityManager manager){am=manager;} public String getPackageName(){return pkg;} public ApplicationInfo getApplicationInfo(){return info;}
 public <T>T getSystemService(Class<T> c){return c.cast(am);} }''',
    'android/app/ActivityManager.java': '''package android.app; import java.util.*;
public class ActivityManager { public int calls; public boolean fail; public List<ApplicationExitInfo> history; public Runnable afterList;
 public List<ApplicationExitInfo> getHistoricalProcessExitReasons(String pkg,int pid,int max){ calls++; if(!"me.yumi".equals(pkg)||pid!=0||max!=32)throw new AssertionError();if(fail)throw new SecurityException();if(afterList!=null)afterList.run();return history;} }''',
    'android/app/ApplicationExitInfo.java': '''package android.app; import java.io.*;
public class ApplicationExitInfo {public static final int REASON_CRASH_NATIVE=5;
 public String name="me.yumi"; public int reason=5,pkg=12345,real=12345,defining=12345,calls; public long time; public int error; public boolean metadataFail;
 public InputStream trace; public ApplicationExitInfo(long t){time=t;} public String getProcessName(){return name;} public int getReason(){return reason;}
 public int getPackageUid(){return pkg;} public int getRealUid(){return real;} public int getDefiningUid(){return defining;}
 public long getTimestamp(){if(metadataFail)throw new SecurityException();return time;}
 public InputStream getTraceInputStream()throws IOException{calls++;if(error==1)throw new IOException();if(error==2)throw new SecurityException();return trace;} }''',
    'Test.java': '''import android.app.*; import android.content.Context; import android.os.Build; import java.io.*; import java.util.*;
import static org.telegram.messenger.yumigram.YumiNativeCrashReport.*;
import static org.telegram.messenger.yumigram.YumiNativeTombstoneSummary.Status;
public class Test {
 static int n; static final long now=1_000_000_000L, week=604800000L;
 static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
 static class Trace extends ByteArrayInputStream {int closes;Trace(){super(new byte[]{(byte)0x80});} public void close(){closes++;}}
 static void untouched(ApplicationExitInfo... infos){for(ApplicationExitInfo info:infos)check(info.calls==0);}
 public static void main(String[] args){
 ActivityManager am=new ActivityManager();Context c=new Context(am);Result r;
 Build.VERSION.SDK_INT=30;check(readLatest(c,now,()->true).state==State.UNSUPPORTED);check(am.calls==0);Build.VERSION.SDK_INT=31;
 check(readLatest(null,now,()->true).state==State.UNAVAILABLE);check(readLatest(c,0,()->true).state==State.UNAVAILABLE);check(am.calls==0);
 c.info.uid++;check(readLatest(c,now,()->true).state==State.UNAVAILABLE);c.info.uid--;
 c.info.packageName="other";check(readLatest(c,now,()->true).state==State.UNAVAILABLE);c.info.packageName="me.yumi";
 Application.name="me.yumi:widgets";check(readLatest(c,now,()->true).state==State.UNAVAILABLE);Application.name="me.yumi";check(am.calls==0);
 check(readLatest(new Context(null),now,()->true).state==State.UNAVAILABLE);check(readLatest(c,now,()->true).state==State.UNAVAILABLE);
 am.fail=true;check(readLatest(c,now,()->true).state==State.UNAVAILABLE);am.fail=false;
 am.history=Collections.emptyList();r=readLatest(c,now,()->true);check(r.state==State.NO_RECENT_CRASH&&r.time==0&&r.summary==null);
 ApplicationExitInfo old=new ApplicationExitInfo(now-500), latest=new ApplicationExitInfo(now-300);
 ApplicationExitInfo anr=new ApplicationExitInfo(now);anr.reason=6;
 ApplicationExitInfo remote=new ApplicationExitInfo(now);remote.name="me.yumi:voip";
 ApplicationExitInfo other=new ApplicationExitInfo(now);other.name="other.app";
 ApplicationExitInfo pkg=new ApplicationExitInfo(now);pkg.pkg++;
 ApplicationExitInfo real=new ApplicationExitInfo(now);real.real++;
 ApplicationExitInfo def=new ApplicationExitInfo(now);def.defining++;
 ApplicationExitInfo tooOld=new ApplicationExitInfo(now-week-1),future=new ApplicationExitInfo(now+1),invalid=new ApplicationExitInfo(0);
 am.history=Arrays.asList(old,anr,remote,latest,other,null,pkg,real,def,tooOld,future,invalid);
 Trace trace=new Trace();latest.trace=trace;r=readLatest(c,now,()->true);
 check(r.state==State.AVAILABLE&&r.time==latest.time&&r.summary.status==Status.MALFORMED);check(latest.calls==1&&trace.closes==1);
 untouched(old,anr,remote,other,pkg,real,def,tooOld,future,invalid);
 latest.trace=null;r=readLatest(c,now,()->true);check(r.state==State.AVAILABLE&&r.time==latest.time&&r.summary.status==Status.NO_TRACE);check(latest.calls==2);untouched(old);
 latest.error=1;r=readLatest(c,now,()->true);check(r.state==State.UNAVAILABLE&&r.time==latest.time&&r.summary==null);latest.error=2;
 r=readLatest(c,now,()->true);check(r.state==State.UNAVAILABLE&&r.time==latest.time);check(latest.calls==4);untouched(old);latest.error=0;
 ApplicationExitInfo tie=new ApplicationExitInfo(latest.time);am.history=Arrays.asList(latest,tie,old);
 r=readLatest(c,now,()->true);check(r.state==State.AMBIGUOUS&&r.time==latest.time&&r.summary==null);check(latest.calls==4);untouched(tie,old);
 am.history=Arrays.asList(latest,latest);check(readLatest(c,now,()->true).state==State.AMBIGUOUS);check(latest.calls==4);
 ApplicationExitInfo winner=new ApplicationExitInfo(now);am.history=Arrays.asList(latest,tie,winner,old);
 r=readLatest(c,now,()->true);check(r.state==State.AVAILABLE&&r.time==now);check(winner.calls==1&&latest.calls==4);untouched(tie,old);
 ApplicationExitInfo bad=new ApplicationExitInfo(now);bad.metadataFail=true;am.history=Arrays.asList(old,bad);r=readLatest(c,now,()->true);check(r.state==State.UNAVAILABLE&&r.time==0);untouched(old,bad);
 ApplicationExitInfo exactWeek=new ApplicationExitInfo(now-week);am.history=Arrays.asList(exactWeek,tooOld);
 check(readLatest(c,now,()->true).time==exactWeek.time);check(exactWeek.calls==1);untouched(tooOld);
 am.history=new ArrayList<>();for(int i=0;i<33;i++)am.history.add(old);check(readLatest(c,now,()->true).state==State.UNAVAILABLE);untouched(old);
 am.history=Arrays.asList(old);int before=am.calls;
 check(readLatest(c,now,null).state==State.UNAVAILABLE);check(readLatest(c,now,()->false).state==State.UNAVAILABLE);check(am.calls==before);untouched(old);
 java.util.concurrent.atomic.AtomicBoolean allowed=new java.util.concurrent.atomic.AtomicBoolean(true);
 am.afterList=()->allowed.set(false);r=readLatest(c,now,allowed::get);check(r.state==State.UNAVAILABLE&&r.summary==null&&r.time==old.time);untouched(old);
 am.afterList=null;check(am.calls==before+1);
 System.out.println("Native crash reader: "+n+" synthetic OS record checks passed");
 }
}'''
}
qa=root.parent/'T8-QA'; java_home=os.environ.get('JAVA_HOME')
javac=str(Path(java_home)/'bin/javac') if java_home else shutil.which('javac') or str(qa/'jdk/bin/javac')
java=str(Path(java_home)/'bin/java') if java_home else shutil.which('java') or str(qa/'jdk/bin/java')
with tempfile.TemporaryDirectory() as tmp:
    p=Path(tmp)
    for name,body in stubs.items():
        f=p/name; f.parent.mkdir(parents=True,exist_ok=True);f.write_text(body)
    classes=p/'classes';classes.mkdir()
    subprocess.run([javac,'-d',str(classes),str(reader),str(parser)]+[str(p/n) for n in stubs],check=True)
    subprocess.run([java,'-cp',str(classes),'Test'],check=True)
    api=qa/'android/android.jar'
    if api.exists():
        subprocess.run([javac,'-cp',str(api),'-d',str(p/'api36'),str(reader),str(parser)],check=True)
        print('Android API36 actual reader + parser compile passed')
    else:
        print('Android API36 jar unavailable; synthetic replay only')
