#!/usr/bin/env python3
"""Exercise the actual release-check admission/finish paths with fake scheduling.
The HTTP/JSON worker alone is doubled; there is no network or real app state.
"""
from pathlib import Path
import os
import subprocess
import tempfile
import shutil

ROOT = Path(__file__).resolve().parents[2]
source = (ROOT / "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiUpdateManager.java").read_text()

def extract(name):
    start = source.index(name)
    end = source.index("{", start) + 1
    depth = 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]

check = extract("public static void checkUpdate(")
prefix, rest = check.split("Runnable check = () -> {", 1)
worker, tail = rest.split("        };\n        // A rejected queue admission", 1)
assert "URL url = new URL(GITHUB_API_URL)" in worker
assert "cachedUpdate = info;" in worker and "finishCheck(info, hasUpdate, null);" in worker
admission = prefix + """Runnable check = () -> {
            workerRuns++;
            finishCheck(SYNTHETIC, true, null);
        };
        // A rejected queue admission""" + tail
finish = extract("private static void finishCheck(")

fixture = r"""
import java.util.*;
class ReleaseCheckAdmission {
    static int assertions, workerRuns;
    static final String TAG="test", PREFS_NAME="test", KEY_LAST_AUTO_CHECK="attempt", KEY_LAST_AUTO_CHECK_SUCCESS="success";
    static final long AUTO_RETRY_INTERVAL_MS=1000L, AUTO_CHECK_INTERVAL_MS=1000L;
    static final ArrayList<CheckCallback> pendingCheckCallbacks=new ArrayList<>();
    static boolean isChecking, cachedHasUpdate;
    static UpdateInfo cachedUpdate;
    static final UpdateInfo SYNTHETIC=new UpdateInfo();
    static class UpdateInfo {}
    interface CheckCallback {
        void onSuccess(UpdateInfo update, boolean hasUpdate);
        default void onError(String error) {}
    }
    static class R { static class string {static final int YumiUpdateCheckFailed=1, YumiUpdateCheckDeferred=2;} }
    static class SharedPreferences {
        long getLong(String k,long d){return d;}
        SharedPreferences edit(){return this;}
        SharedPreferences putLong(String k,long l){return this;}
        void apply(){}
    }
    static class Context {
        static final int MODE_PRIVATE=0;
        SharedPreferences getSharedPreferences(String p,int m){return new SharedPreferences();}
    }
    static class ApplicationLoader {static Context applicationContext=new Context();}
    static class FileLog {
        static int errors;
        static void e(String tag,Throwable e){errors++;}
    }
    static class Queue {
        boolean reject, throwAdmission;
        Runnable joining;
        ArrayDeque<Runnable> workers=new ArrayDeque<>();
        boolean postRunnable(Runnable work) {
            if(joining!=null){Runnable r=joining;joining=null;r.run();}
            if(throwAdmission)throw new IllegalStateException("synthetic rejection");
            if(reject)return false;
            workers.add(work);
            return true;
        }
        void complete(){workers.remove().run();}
    }
    static class Utilities {static final Queue globalQueue=new Queue();}
    static class Handler {
        ArrayDeque<Runnable> pending=new ArrayDeque<>();
        boolean delivering;
        void post(Runnable r){pending.add(r);}
        void drain(){
            delivering=true;
            try {while(!pending.isEmpty())pending.remove().run();}
            finally{delivering=false;}
        }
    }
    static final Handler mainHandler=new Handler();

    static void check(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
    static class Listener implements CheckCallback {
        int errors, success;
        boolean throwsError, throwsSuccess;
        public void onSuccess(UpdateInfo i,boolean available){
            check(mainHandler.delivering,"success posted to UI");
            check(i==SYNTHETIC&&available,"actual worker value");
            success++;
            if(throwsSuccess)throw new IllegalStateException("synthetic callback exception");
        }
        public void onError(String e){
            check(mainHandler.delivering,"error posted to UI");
            check("string-1".equals(e),"truthful failure");
            errors++;
            if(throwsError)throw new IllegalStateException("synthetic callback exception");
        }
    }
    METHODS
    public static void main(String[] args) {
        Listener a=new Listener(), b=new Listener();
        Utilities.globalQueue.reject=true;
        Utilities.globalQueue.joining=() -> checkUpdate(true,b);
        a.throwsError=true;
        checkUpdate(true,a);
        check(!isChecking&&pendingCheckCallbacks.isEmpty(),"failed admission releases reservation and joined callbacks");
        check(Utilities.globalQueue.workers.isEmpty()&&workerRuns==0,"no worker executed");
        check(a.errors==0&&b.errors==0,"failure not synchronously emitted");
        mainHandler.drain();
        check(a.errors==1&&b.errors==1,"throwing listener does not starve joined error callback");

        Utilities.globalQueue.reject=false;
        Utilities.globalQueue.throwAdmission=true;
        checkUpdate(true,b);
        check(!isChecking&&pendingCheckCallbacks.isEmpty(),"exception admission releases reservation");
        mainHandler.drain();
        check(b.errors==2&&workerRuns==0,"exception settles error");
        Utilities.globalQueue.throwAdmission=false;

        a.throwsSuccess=true;
        checkUpdate(true,a);
        checkUpdate(true,b);
        check(isChecking&&pendingCheckCallbacks.size()==2,"both listeners join admitted request");
        check(Utilities.globalQueue.workers.size()==1,"coalesced one admitted worker");
        Utilities.globalQueue.complete();
        check(!isChecking&&pendingCheckCallbacks.isEmpty(),"worker releases reservation");
        mainHandler.drain();
        check(a.success==1&&b.success==1,"throwing success listener does not starve second");
        check(workerRuns==1,"no duplicate worker");

        b.throwsSuccess=false;
        checkUpdate(true,b);
        check(Utilities.globalQueue.workers.size()==1,"subsequent manual check starts");
        Utilities.globalQueue.complete();
        mainHandler.drain();
        check(b.success==2&&workerRuns==2,"subsequent check succeeds");
        check(FileLog.errors==3,"both listener exceptions and admission exception isolated/logged");
        check(org.telegram.messenger.yumigram.YumiDiagnostics.failures==2,"real failed admissions recorded");
        System.out.println("PASS "+assertions+" actual release check admission/coalescing assertions");
    }
}
""".replace("METHODS", admission + "\n" + finish)
java_home=os.environ.get("JAVA_HOME")
java=str(Path(java_home)/"bin/java") if java_home and (Path(java_home)/"bin/java").exists() else shutil.which("java")
if not java:
    raise RuntimeError("JDK required")
with tempfile.TemporaryDirectory(prefix="yumior-release-admission-") as d:
    root=Path(d)
    files={
        "ReleaseCheckAdmission.java":fixture,
        "org/telegram/messenger/yumigram/util/YumiLocale.java":"""package org.telegram.messenger.yumigram.util; public class YumiLocale {public static String getString(int i){return "string-"+i;}}""",
        "org/telegram/messenger/yumigram/YumiDiagnostics.java":"""package org.telegram.messenger.yumigram; public class YumiDiagnostics {public enum Event {CHECK_FAILED} public static int failures; public static void record(Event e){failures++;}}""",
    }
    for name, src in files.items():
        p=root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(src)
    subprocess.run([java,"-m","jdk.compiler/com.sun.tools.javac.Main","-source","17","-target","17","-d",d,*[str(root/n) for n in files]],check=True)
    subprocess.run([java,"-cp",d,"ReleaseCheckAdmission"],check=True)
