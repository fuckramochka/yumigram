#!/usr/bin/env python3
"""Exercise the production Android history adapter with isolated OS test doubles.

This covers policy, filtering and failure behavior, not Android system history availability.
"""
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[2]
src = root / "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/YumiProcessExitHistory.java"
ui = (root / "TMessagesProj/src/main/java/org/telegram/ui/YumiDiagnosticsActivity.java").read_text()
assert "if (!YumiDiagnostics.enabled()" in ui
assert "Utilities.globalQueue.postRunnable(() -> {" in ui
assert "WeakReference<YumiDiagnosticsActivity> owner" in ui
assert "screen.exitRequest != request || !YumiDiagnostics.enabled()" in ui
assert "exitRequest++;" in ui[ui.index("public void onPause()"):]
assert "appendExitHistory(items, report, format, cutoff);" in ui
assert "exit.time < cutoff || errors && !exit.isError()" in ui
assert "getTraceInputStream(" not in src.read_text()
assert "getDescription(" not in src.read_text()
keys = set(__import__("re").findall(r"R\.string\.(YumiLogOs\w+)", ui))
assert len(keys) == 12
for lang in ("", "-uk", "-ru", "-de"):
    labels = ET.parse(root / f"TMessagesProj/src/main/res/values{lang}/strings.xml").getroot()
    for key in keys:
        entries = [e for e in labels if e.attrib.get("name") == key]
        assert len(entries) == 1 and entries[0].text, (lang, key)

sources = {
    "android/os/Build.java": """package android.os;
public class Build { public static class VERSION { public static int SDK_INT=36; } }""",
    "android/content/Context.java": """package android.content;
public class Context {
 public android.app.ActivityManager am;
 public Context(android.app.ActivityManager am){this.am=am;}
 public String getPackageName(){return "me.yumi";}
 public <T>T getSystemService(Class<T> c){return c.cast(am);}
}""",
    "android/app/ActivityManager.java": """package android.app; import java.util.*;
public class ActivityManager {
 public int calls; public boolean fail; public List<ApplicationExitInfo> history;
 public List<ApplicationExitInfo> getHistoricalProcessExitReasons(String pkg,int pid,int limit){
  if (!pkg.equals("me.yumi") || pid!=0 || limit!=32) throw new AssertionError();
  calls++; if(fail) throw new SecurityException(); return history;
 }
}""",
    "android/app/ApplicationExitInfo.java": """package android.app;
public class ApplicationExitInfo {
 public static final int REASON_CRASH=4,REASON_CRASH_NATIVE=5,REASON_ANR=6,REASON_LOW_MEMORY=3,
 REASON_SIGNALED=2,REASON_INITIALIZATION_FAILURE=7,REASON_EXIT_SELF=1,
 REASON_USER_REQUESTED=10,REASON_USER_STOPPED=11,REASON_PACKAGE_UPDATED=16,
 REASON_PACKAGE_STATE_CHANGE=15,REASON_PERMISSION_CHANGE=8;
 private final long t; private final int r; private final String p;
 public ApplicationExitInfo(String p,long t,int r){this.p=p;this.t=t;this.r=r;}
 public String getProcessName(){return p;} public long getTimestamp(){return t;} public int getReason(){return r;}
}""",
    "Test.java": """import android.app.*; import android.content.Context; import android.os.Build;
import java.util.*;
import org.telegram.messenger.yumigram.YumiProcessExitHistory;
import static org.telegram.messenger.yumigram.YumiProcessExitHistory.*;
public class Test {
 private static int n;
 private static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
 public static void main(String[] args){
  long now=1_000_000_000L, week=604800000L; ActivityManager am=new ActivityManager();
  Context c=new Context(am);
  Build.VERSION.SDK_INT=29; check(read(c,now).state==State.UNSUPPORTED);check(am.calls==0);
  Build.VERSION.SDK_INT=30; check(read(null,now).state==State.UNAVAILABLE);
  check(read(new Context(null),now).state==State.UNAVAILABLE);
  check(read(c,now).state==State.UNAVAILABLE);
  am.fail=true; check(read(c,now).state==State.UNAVAILABLE);am.fail=false;
  am.history=new ArrayList<>();
  check(read(c,now).state==State.AVAILABLE);check(read(c,now).exits.isEmpty());
  int[] reasons={4,5,6,3,2,7,1,10,11,16,15,8,999};
  Kind[] kinds={Kind.JAVA_CRASH,Kind.NATIVE_CRASH,Kind.ANR,Kind.LOW_MEMORY,Kind.SIGNALED,Kind.INIT_FAILURE,
   Kind.SYSTEM_EXIT,Kind.SYSTEM_EXIT,Kind.SYSTEM_EXIT,Kind.SYSTEM_EXIT,Kind.SYSTEM_EXIT,Kind.SYSTEM_EXIT,Kind.OTHER};
  for(int i=0;i<reasons.length;i++)am.history.add(new ApplicationExitInfo("me.yumi",now-100+i,reasons[i]));
  am.history.add(null);am.history.add(new ApplicationExitInfo("me.yumi:analyzer",now,4));
  am.history.add(new ApplicationExitInfo("other.app",now,4));
  am.history.add(new ApplicationExitInfo("me.yumi",now+1,4));
  am.history.add(new ApplicationExitInfo("me.yumi",now-week-1,4));
  am.history.add(new ApplicationExitInfo("me.yumi",0,4));
  am.history.add(new ApplicationExitInfo("me.yumi",now-week,4));
  Collections.shuffle(am.history,new Random(9));
  Result r=read(c,now); check(r.exits.size()==reasons.length+1);
  for(int i=0;i<reasons.length;i++){
   Exit e=r.exits.get(reasons.length-1-i);
   check(e.reason==reasons[i]);check(e.kind==kinds[i]);check(e.isError()==(i<6));check(e.time==now-100+i);
  }
  check(r.exits.get(reasons.length).time==now-week);
  try {r.exits.clear();throw new AssertionError("mutable");}catch(UnsupportedOperationException expected){check(true);}
  for(int i=0;i<80;i++)am.history.add(new ApplicationExitInfo("me.yumi",now-i,4));
  r=read(c,now);check(r.exits.size()==32);check(r.exits.get(0).time==now);
  for(int i=1;i<r.exits.size();i++)check(r.exits.get(i-1).time>=r.exits.get(i).time);
  System.out.println("process exit history: "+n+" assertions passed");
 }
}"""
}
with tempfile.TemporaryDirectory() as tmp:
    tmp = Path(tmp)
    for name, data in sources.items():
        p=tmp/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(data)
    javac=os.environ.get("JAVAC","javac")
    subprocess.run([javac,"-d",str(tmp),str(src),*(str(tmp/p) for p in sources)],check=True)
    subprocess.run(["java","-cp",str(tmp),"Test"],check=True)
print("UI opt-in, worker, lifecycle, privacy and 48 localized labels checked")
