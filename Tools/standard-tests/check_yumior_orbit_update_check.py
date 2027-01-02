#!/usr/bin/env python3
"""Compile and exercise the exact owner-scoped orbit check controller.
Only a fake manager and synthetic release identities; never calls GitHub or downloads.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "TMessagesProj/src/main/java/org/telegram/ui"
CONTROLLER = UI / "YumiorOrbitUpdateCheck.java"

MANAGER = """
package org.telegram.messenger.yumigram.update;
import java.util.ArrayList;

public class YumiUpdateManager {
    public static class UpdateInfo {
        public final String tagName;
        public UpdateInfo(String tag) { tagName = tag; }
    }
    public interface CheckCallback {
        void onSuccess(UpdateInfo update, boolean hasUpdate);
        default void onError(String error) {}
    }
    public static ArrayList<CheckCallback> requests = new ArrayList<>();
    public static boolean lastManual;
    public static void checkUpdate(boolean manual, CheckCallback callback) {
        lastManual = manual;
        requests.add(callback);
    }
}
"""

CHECKS = """
package org.telegram.ui;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.messenger.yumigram.update.YumiUpdateManager.CheckCallback;
import org.telegram.messenger.yumigram.update.YumiUpdateManager.UpdateInfo;

public class OrbitUpdateCheckTest {
    static int assertions;
    static final UpdateInfo RELEASE = new UpdateInfo("SYNTHETIC");
    static void check(boolean ok, String description) {
        assertions++;
        if (!ok) throw new AssertionError(description);
    }

    static class Probe implements YumiorOrbitUpdateCheck.Listener {
        boolean current = true;
        int started, succeeded, failed;
        boolean hasUpdate;
        UpdateInfo update;
        Runnable startedAction;
        public void onChecking() {
            started++;
            if (startedAction != null) startedAction.run();
        }
        public void onFinished(UpdateInfo update, boolean hasUpdate) {
            succeeded++;
            this.update = update;
            this.hasUpdate = hasUpdate;
        }
        public void onFailure() { failed++; }
        YumiorOrbitUpdateCheck controller() {
            return new YumiorOrbitUpdateCheck(() -> current, this);
        }
    }

    public static void main(String[] args) throws Exception {
        Probe probe = new Probe();
        YumiorOrbitUpdateCheck check = probe.controller();
        check(!check.isChecking(), "initial idle");
        probe.current = false;
        check(!check.start(), "reject stale owner admission");
        check(YumiUpdateManager.requests.isEmpty(), "no dispatch from stale owner");
        probe.current = true;

        check(check.start() && check.isChecking(), "start accepted");
        check(probe.started == 1 && YumiUpdateManager.requests.size() == 1, "one start + one request");
        check(YumiUpdateManager.lastManual, "manual check must bypass auto deferral");
        check(!check.start(), "reject duplicate whilst active");
        CheckCallback first = YumiUpdateManager.requests.get(0);
        // Callback has no implicit enclosing owner and stores only weak owner reference.
        check(java.lang.reflect.Modifier.isStatic(first.getClass().getModifiers()), "static completion callback");
        check(first.getClass().getDeclaredField("owner").getType() == java.lang.ref.WeakReference.class, "weak owner");
        check(first.getClass().getDeclaredField("operation").getType() == Object.class, "isolated operation identity");
        first.onSuccess(RELEASE, true);
        check(!check.isChecking() && probe.succeeded == 1, "available result completion");
        check(probe.hasUpdate && probe.update == RELEASE, "preserve truthful result");
        first.onError("late error");
        check(probe.failed == 0, "duplicate terminal callback ignored");
        first.onSuccess(RELEASE, false);
        check(probe.succeeded == 1, "duplicate success ignored");

        check(check.start(), "second start");
        CheckCallback second = YumiUpdateManager.requests.get(1);
        second.onSuccess(RELEASE, false);
        check(!check.isChecking() && probe.succeeded == 2 && !probe.hasUpdate, "truthful no-update");
        check(check.start(), "error request");
        YumiUpdateManager.requests.get(2).onError("Synthetic error");
        check(!check.isChecking() && probe.failed == 1, "real transport failure");
        check(check.start(), "malformed success request");
        YumiUpdateManager.requests.get(3).onSuccess(null, true);
        check(probe.failed == 2 && probe.succeeded == 2, "missing metadata cannot be available");

        check(check.start(), "cancel request");
        CheckCallback retired = YumiUpdateManager.requests.get(4);
        check.cancel();
        check(!check.isChecking(), "cancel clears local state");
        check(check.start(), "reopen after cancel");
        CheckCallback fresh = YumiUpdateManager.requests.get(5);
        retired.onSuccess(RELEASE, true);
        retired.onError("late");
        check(check.isChecking() && probe.succeeded == 2 && probe.failed == 2, "retired callback cannot finish replacement");
        fresh.onSuccess(RELEASE, false);
        check(!check.isChecking() && probe.succeeded == 3, "replacement finishes normally");

        check(check.start(), "owner switch request");
        CheckCallback staleOwner = YumiUpdateManager.requests.get(6);
        probe.current = false;
        staleOwner.onSuccess(RELEASE, true);
        check(!check.isChecking() && probe.succeeded == 3, "wrong owner receives no result");
        probe.current = true;
        staleOwner.onError("late");
        check(probe.failed == 2, "retired owner cannot revive completed check");

        YumiorOrbitUpdateCheck rejected = new YumiorOrbitUpdateCheck(() -> true, probe,
                callback -> { throw new IllegalStateException("Synthetic admission failure"); });
        check(rejected.start() && !rejected.isChecking(), "admission rejection settles");
        check(probe.failed == 3, "admission exception reports failure");

        Probe reentrant = new Probe();
        YumiorOrbitUpdateCheck reentrantCheck = reentrant.controller();
        int prior = YumiUpdateManager.requests.size();
        reentrant.startedAction = reentrantCheck::cancel;
        check(!reentrantCheck.start(), "start notification retires request");
        check(!reentrantCheck.isChecking() && YumiUpdateManager.requests.size() == prior,
                "cancel during start prevents dispatch");
        reentrant.startedAction = () -> reentrant.current = false;
        check(!reentrantCheck.start(), "owner change during start");
        check(!reentrantCheck.isChecking() && YumiUpdateManager.requests.size() == prior,
                "owner change during start prevents dispatch");

        Probe immediate = new Probe();
        YumiorOrbitUpdateCheck immediateCheck = new YumiorOrbitUpdateCheck(() -> true, immediate,
                callback -> callback.onSuccess(RELEASE, true));
        check(immediateCheck.start() && !immediateCheck.isChecking() && immediate.succeeded == 1,
                "only actual inline completion settles");
        System.out.println("PASS " + assertions + " orbit update request/ownership assertions");
    }
}
"""

activity = (UI / "YumiUpdateActivity.java").read_text()
assert "static YumiUpdateActivity forDeveloperActions()" in activity
assert "page.actions = true;" in activity
assert "presentFragment(forDeveloperActions());" in activity

java_home = os.environ.get("JAVA_HOME")
java = str(Path(java_home) / "bin/java") if java_home and (Path(java_home) / "bin/java").exists() else shutil.which("java")
if not java:
    raise RuntimeError("JDK required; java not found")
with tempfile.TemporaryDirectory(prefix="yumior-orbit-update-") as d:
    root = Path(d)
    files = {
        "org/telegram/messenger/yumigram/update/YumiUpdateManager.java": MANAGER,
        "org/telegram/ui/OrbitUpdateCheckTest.java": CHECKS,
    }
    for name, body in files.items():
        target = root / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(body)
    subprocess.run([
        java, "-m", "jdk.compiler/com.sun.tools.javac.Main", "-source", "17", "-target", "17", "-d", d,
        str(CONTROLLER), *(str(root / name) for name in files)
    ], check=True)
    subprocess.run([java, "-cp", d, "org.telegram.ui.OrbitUpdateCheckTest"], check=True)
