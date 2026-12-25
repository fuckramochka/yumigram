#!/usr/bin/env python3
"""Actual source-extracted native observer lifecycle with fake resolver/handler.
No Android account, media query, screenshot, file access or actual notifications.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
arg = argparse.ArgumentParser()
arg.add_argument("--repro-baseline", action="store_true")
args = arg.parse_args()
path = root / "TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java"
source = path.read_bytes().decode("utf-8")

def extract(signature):
    start = source.index(signature)
    brace = source.index("{", start)
    depth = 1
    i = brace + 1
    while depth:
        c = source[i]
        depth += (c == "{") - (c == "}")
        i += 1
    return source[start:i]

actual = "\n".join(extract(sig) for sig in (
    "private class InternalObserver extends ContentObserver",
    "private class ExternalObserver extends ContentObserver",
    "private final class StopMediaObserverRunnable implements Runnable",
    "public void startMediaObserver()",
    "public void stopMediaObserver()",
))
assert "processMediaObserver(MediaStore.Images.Media.INTERNAL_CONTENT_URI)" in actual
assert "processMediaObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)" in actual

java = r'''
import java.util.*;

public class CheckMediaObserverLifecycle {
  static int checks;
  static void check(boolean b, String what) {
    checks++;
    if (!b) throw new AssertionError(what);
  }
  static final String EX = "external", IN = "internal";
  static class MediaStore {
    static class Images {
      static class Media {
        static final String EXTERNAL_CONTENT_URI = EX, INTERNAL_CONTENT_URI = IN;
      }
    }
  }
  static class ContentObserver {
    ContentObserver(Object ignored) {}
    public void onChange(boolean selfChange) {}
  }
  static class Resolver {
    final IdentityHashMap<ContentObserver,String> registered = new IdentityHashMap<>();
    final Map<String,Integer> attempts = new HashMap<>();
    final Map<String,Integer> failures = new HashMap<>();
    final Map<String,Integer> failUnregister = new HashMap<>();
    int unregisterAttempts;
    int count(String uri) {
      return (int) registered.values().stream().filter(uri::equals).count();
    }
    int attempts(String uri) { return attempts.getOrDefault(uri, 0); }
    static boolean consume(Map<String,Integer> map, String uri) {
      int n = map.getOrDefault(uri, 0);
      if (n <= 0) return false;
      map.put(uri, n - 1);
      return true;
    }
    void registerContentObserver(String uri, boolean descendants, ContentObserver observer) {
      check(!descendants, "native descendants scope unchanged");
      attempts.merge(uri, 1, Integer::sum);
      if (consume(failures, uri)) throw new SecurityException("synthetic");
      check(!registered.containsKey(observer), "same observer not registered twice");
      registered.put(observer, uri);
    }
    void unregisterContentObserver(ContentObserver observer) {
      unregisterAttempts++;
      String uri = registered.get(observer);
      check(uri != null, "unregister only registered owner");
      if (consume(failUnregister, uri)) throw new IllegalStateException("synthetic");
      registered.remove(observer);
    }
    void emit(String uri) {
      new ArrayList<>(registered.entrySet()).forEach(e -> {
        if (uri.equals(e.getValue())) e.getKey().onChange(false);
      });
    }
  }
  static class Handler {
    long now;
    int posted, removed;
    static class Event {
      final Runnable runnable;
      final long due;
      Event(Runnable r,long when){runnable=r;due=when;}
    }
    final ArrayList<Event> queue = new ArrayList<>();
    void removeCallbacks(Runnable runnable) {
      if (runnable == null) return;
      int old = queue.size();
      queue.removeIf(e -> e.runnable == runnable);
      removed += old - queue.size();
    }
    void postDelayed(Runnable runnable, long delay) {
      check(delay == 5000, "preserve exact grace interval");
      posted++;
      queue.add(new Event(runnable, now + delay));
    }
    void advance(long delta) {
      long target = now + delta;
      for (;;) {
        Event next = queue.stream().filter(e -> e.due<=target)
          .min(Comparator.comparingLong(e -> e.due)).orElse(null);
        if (next == null) break;
        queue.remove(next);
        now = next.due;
        next.runnable.run();
      }
      now = target;
    }
  }
  static class FakeContext {
    final Resolver resolver = new Resolver();
    Resolver getContentResolver(){return resolver;}
  }
  static class ApplicationLoader {
    static Handler applicationHandler;
    static FakeContext applicationContext;
  }
  static class FileLog {
    static int errors;
    static void e(Exception e){errors++;}
  }
  static class MediaController {
    private ExternalObserver externalObserver;
    private InternalObserver internalObserver;
    private int startObserverToken;
    private StopMediaObserverRunnable stopMediaObserverRunnable;
    final ArrayList<String> callbacks = new ArrayList<>();
    void processMediaObserver(String uri){ callbacks.add(uri); }
''' + actual + r'''
  }
  static class Fixture {
    final MediaController media;
    final Resolver resolver;
    final Handler handler;
    Fixture() {
      ApplicationLoader.applicationContext = new FakeContext();
      ApplicationLoader.applicationHandler = new Handler();
      FileLog.errors=0;
      media=new MediaController();
      resolver=ApplicationLoader.applicationContext.resolver;
      handler=ApplicationLoader.applicationHandler;
    }
    void live(int ex, int in, String message) {
      check(resolver.count(EX)==ex && resolver.count(IN)==in,message);
      check((media.externalObserver!=null)==(ex>0),message+" ext owner");
      check((media.internalObserver!=null)==(in>0),message+" int owner");
    }
  }
  static void baseline() {
    Fixture f=new Fixture();
    f.media.stopMediaObserver();
    check(f.handler.posted==1, "baseline modern no-op queues unnecessary callback");
    f.media.startMediaObserver();
    check(f.resolver.count(EX)==1 && f.resolver.count(IN)==0, "baseline drops internal registration");
    for(int i=0;i<5;i++) f.media.startMediaObserver();
    check(f.resolver.count(EX)==6 && f.resolver.count(IN)==0, "baseline duplicate external registrations");
    f.media.stopMediaObserver();
    f.handler.advance(5000);
    check(f.resolver.count(EX)==5, "baseline loses handles and leaks duplicate external registration");
    f=new Fixture();
    f.resolver.failures.put(EX, 1);
    f.media.startMediaObserver();
    check(f.media.externalObserver!=null && f.resolver.count(EX)==0,
      "baseline retains failed registration as active field");
    System.out.println("BASELINE: missing internal observer, duplicate external and leak, no-op queue, failed registration cached");
  }
  static void modernNoOp() {
    Fixture f=new Fixture();
    for(int i=0;i<1500;i++) {
      f.media.stopMediaObserver(); f.handler.advance(17);
      check(f.handler.posted==0 && f.handler.queue.isEmpty(),"no observers: no schedule");
      check(f.media.stopMediaObserverRunnable==null,"no observers: no runnable allocation");
    }
    check(f.resolver.attempts(EX)==0&&f.resolver.attempts(IN)==0&&f.resolver.unregisterAttempts==0,
      "no active observers means no resolver action");
  }
  static void repeatedStartAndStop() {
    Fixture f=new Fixture();
    f.media.startMediaObserver(); f.live(1,1,"first start registers both URIs");
    for(int i=0;i<250;i++) {
      f.media.startMediaObserver(); f.live(1,1,"repeated start no duplicate or handle replacement");
    }
    check(f.resolver.attempts(EX)==1 && f.resolver.attempts(IN)==1, "one registration per URI");
    f.resolver.emit(IN); f.resolver.emit(EX);
    check(f.media.callbacks.equals(Arrays.asList(IN,EX)), "real callbacks retain exact matching URIs");
    f.media.stopMediaObserver(); check(f.handler.posted==1,"active stop schedules");
    f.handler.advance(4999); f.live(1,1,"active during grace");
    f.handler.advance(1); f.live(0,0,"both stop at 5s");
    check(f.resolver.unregisterAttempts==2,"unregister each exact owner once");
    f.media.stopMediaObserver(); check(f.handler.posted==1,"idle stop no new callback");
    f.media.startMediaObserver(); f.live(1,1,"restart after complete stop");
    check(f.resolver.attempts(EX)==2&&f.resolver.attempts(IN)==2,"one new registration each");
    f.media.stopMediaObserver(); f.media.stopMediaObserver(); f.handler.advance(5000);
    f.live(0,0,"multiple queued stops safe and no repeat unregister");
    check(f.resolver.unregisterAttempts==4,"two full cycles remove exact four owners");
  }
  static void cancelReentry() {
    for(int delay: new int[]{0,1,2499,4999}) {
      Fixture f=new Fixture();
      f.media.startMediaObserver(); f.media.stopMediaObserver();
      Runnable stale=f.handler.queue.get(0).runnable;
      f.handler.advance(delay); f.media.startMediaObserver();
      check(f.handler.queue.isEmpty()&&f.handler.removed==1,"restart cancels delayed stop");
      stale.run(); f.live(1,1,"stale token does not unregister reentered owner");
      f.handler.advance(5000); f.live(1,1,"no stale callback");
      f.media.stopMediaObserver(); f.handler.advance(4999); f.live(1,1,"new stop gives full grace");
      f.handler.advance(1); f.live(0,0,"new stop removes both");
    }
  }
  static void registrationFailure() {
    for(String failed: new String[]{EX,IN}) {
      Fixture f=new Fixture();
      f.resolver.failures.put(failed,1);
      f.media.startMediaObserver();
      f.live(failed.equals(EX)?0:1,failed.equals(IN)?0:1,"only successful field retained");
      check(FileLog.errors==1,"failure logged separately");
      String other=failed.equals(EX)?IN:EX;
      f.media.startMediaObserver(); f.live(1,1,"failed URI retried");
      check(f.resolver.attempts(failed)==2&&f.resolver.attempts(other)==1,"successful URI not repeated");
      f.media.stopMediaObserver(); f.handler.advance(5000); f.live(0,0,"failure recovery cleanup");
      check(f.resolver.unregisterAttempts==2,"failed unregistered observer not passed to resolver");
      // Partial registration without an intervening retry still observes grace.
      f=new Fixture();
      f.resolver.failures.put(failed,1);
      f.media.startMediaObserver(); f.media.stopMediaObserver();
      f.handler.advance(4999);
      f.live(failed.equals(EX)?0:1,failed.equals(IN)?0:1,"partial active during grace");
      f.handler.advance(1); f.live(0,0,"partial stopped");
      check(f.resolver.unregisterAttempts==1,"partial stop removes only registered URI");
    }
    Fixture f=new Fixture();
    f.resolver.failures.put(EX,1);f.resolver.failures.put(IN,1);
    f.media.startMediaObserver();f.live(0,0,"both failed");
    check(FileLog.errors==2,"two failure logs");
    f.media.stopMediaObserver();check(f.handler.posted==0,"all failed no deregistration");
    f.media.startMediaObserver();f.live(1,1,"both retried successfully");
    f.media.stopMediaObserver();f.handler.advance(5000);f.live(0,0,"retry cleanup");
  }
  static void unregisterFailure() {
    for(String failed:new String[]{EX,IN}) {
      Fixture f=new Fixture(); f.media.startMediaObserver();
      f.resolver.failUnregister.put(failed,1);
      f.media.stopMediaObserver();f.handler.advance(5000);
      f.live(failed.equals(EX)?1:0,failed.equals(IN)?1:0,"failed deregistration owner remains for retry");
      check(FileLog.errors==1,"native unregister error logging preserved");
      f.media.stopMediaObserver();f.handler.advance(4999);
      f.live(failed.equals(EX)?1:0,failed.equals(IN)?1:0,"partial grace still honored");
      f.handler.advance(1);f.live(0,0,"second stop retries failed unregister");
    }
  }
  public static void main(String[] args) {
    if(args.length>0 && args[0].equals("baseline")) {baseline();return;}
    modernNoOp(); repeatedStartAndStop(); cancelReentry(); registrationFailure(); unregisterFailure();
    System.out.println("PASS "+checks+" actual extracted MediaController fake resolver/handler registration, retry, stop/5s/reentry and no-op scheduling checks");
  }
}
'''
with tempfile.TemporaryDirectory() as out:
    p = Path(out) / "CheckMediaObserverLifecycle.java"
    p.write_text(java)
    subprocess.run([os.environ.get("JAVAC", "javac"), "-d", out, str(p)],check=True)
    subprocess.run(["java", "-cp", out, "CheckMediaObserverLifecycle"] + (["baseline"] if args.repro_baseline else []), check=True)
