#!/usr/bin/env python3
"""Compile the production resolver with deterministic queues and fake updater.
No Android rendering, filesystem access to actual APK cache, network or timing.
"""
from pathlib import Path
import os, subprocess, tempfile
root = Path(__file__).resolve().parents[1]
src = root / 'TMessagesProj/src/main/java/org/telegram/ui'
helper = src / 'YumiorReleaseSnapshot.java'
source = (src / 'YumiDashboard.java').read_text()
assert 'getDownloadSnapshot(latest)' not in source
assert 'releaseSnapshots.resolve(latest, YumiUpdateManager.getDownloadSnapshot())' in source
assert 'if (releaseSnapshots != null) releaseSnapshots.stop();' in source
assert 'Utilities.globalQueue.postRunnable(task)' in source
assert 'handler::post' in source
assert 'WeakReference<YumiDashboard>' in source
assert source.count('view.canPollReleaseStatus()') >= 2
stub = r'''
package org.telegram.messenger.yumigram.update;
public class YumiUpdateManager {
 public static class UpdateInfo {
   public final String tagName, sha256, apkUrl; public final long apkSize;
   public UpdateInfo(String t,String d,long s,String u){tagName=t;sha256=d;apkSize=s;apkUrl=u;}
 }
 public static class DownloadSnapshot {
   public final String tag, sha256; public final long bytes,total;
   public final boolean active,paused,verifying;
   public DownloadSnapshot(String t,String d,long b,long s,boolean a,boolean p,boolean v) {
    tag=t;sha256=d;bytes=b;total=s;active=a;paused=p;verifying=v;
   }
 }
 public static UpdateInfo latest;
 public static DownloadSnapshot live, disk;
 public static boolean worker, fail;
 public static int reads;
 public static UpdateInfo getCachedUpdate(){return latest;}
 public static DownloadSnapshot getDownloadSnapshot(){return live;}
 public static DownloadSnapshot getDownloadSnapshot(UpdateInfo update){
   if(!worker)throw new AssertionError("disk access from UI");
   reads++;
   if(fail)throw new IllegalStateException("unavailable");
   return disk;
 }
}
'''
java = r'''
package org.telegram.ui;
import java.util.*;
import static org.telegram.messenger.yumigram.update.YumiUpdateManager.*;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
public class CheckReleaseSnapshot {
 static String a="a".repeat(64), b="b".repeat(64);
 static final UpdateInfo A = new UpdateInfo("A",a,200,"apk-a"),
     B = new UpdateInfo("B",b,300,"apk-b");
 static DownloadSnapshot none=new DownloadSnapshot(null,null,0,0,false,false,false);
 static DownloadSnapshot snap(UpdateInfo info,long bytes,boolean active,boolean paused,boolean verifying){
  return new DownloadSnapshot(info.tagName,info.sha256,bytes,info.apkSize,active,paused,verifying);
 }
 static int checks;
 static void req(boolean ok,String reason){checks++;if(!ok)throw new AssertionError(reason);}
 static class Harness {
  boolean current=true, rejected=false; long clock=1;
  int binds; final ArrayDeque<Runnable> bg=new ArrayDeque<>(), ui=new ArrayDeque<>();
  YumiorReleaseSnapshot resolver;
  DownloadSnapshot painted;
  Harness(){
    latest=A;live=none;disk=snap(A,77,false,true,false);reads=0;fail=false;
    resolver=new YumiorReleaseSnapshot(r->{if(rejected)return false;return bg.offer(r);},
      ui::offer,()->clock,()->current,()->{binds++;painted=bind();});
  }
  DownloadSnapshot bind(){return resolver.resolve(latest,live);}
  void work(){worker=true;try{bg.remove().run();}finally{worker=false;}}
  void deliver(){ui.remove().run();}
  void poll(){clock+=1200;bind();}
  void stop(){current=false;resolver.stop();}
  void show(){current=true;}
 }
 public static void main(String[] args){
  Harness h=new Harness();
  req(h.bind()==null,"unobserved transfer no fake data");
  for(int i=0;i<100;i++)req(h.bind()==null,"duplicate binder coalesces");
  req(h.bg.size()==1&&reads==0,"one queued request and zero UI reads");
  h.work();req(reads==1&&h.binds==0,"disk worker does not touch UI");
  h.deliver();req(h.binds==1&&h.painted.bytes==77&&h.painted.paused,"truthful paused restoration");
  h.clock+=1199;h.bind();req(h.bg.isEmpty(),"no extra frequent layouts");
  h.clock++;h.bind();req(h.bg.size()==1,"next 1200ms refresh");
  disk=snap(A,0,false,false,false);
  h.work();h.deliver();req(!h.painted.paused,"cancel/erase observed at existing cadence");

  // While a read is pending, actual verifying/progress takes precedence.
  h.poll();live=snap(A,99,true,false,true);
  req(h.bind()==live,"active directly displayed, no wait");
  h.work();h.deliver();req(reads==2&&h.binds==2,"queued obsolete disk job skipped");
  for(int i=0;i<10;i++){h.poll();req(h.bg.isEmpty()&&h.bind()==live,"active direct no scans");}
  live=snap(A,100,false,true,false);
  req(h.bind()==live,"immediate real memory pause, not stale cache");
  disk=snap(A,100,false,true,false);h.work();h.deliver();
  req(h.painted.bytes==100&&h.painted.paused,"durable pause confirmed");

  // Account unavailability / detach invalidates a queued or completed request.
  h=new Harness();h.bind();h.stop();h.work();h.deliver();
  req(reads==0&&h.binds==0,"queued hidden read skipped");
  req(h.bind()==null&&h.bg.isEmpty(),"hidden bind no scan");
  h.show();h.bind();h.work();h.stop();h.deliver();
  req(h.binds==0,"completion after detach inert");
  h.show();h.bind();h.work();h.deliver();req(h.binds==1,"reattach freshly restored");
  h.poll();h.stop();h.show();h.bind();
  req(h.bg.size()==1,"old attach worker retained as coalescing barrier");
  h.work();h.deliver();
  req(h.binds==1,"rapid detach/reattach old request inert");
  h.poll();h.work();h.deliver();req(h.binds==2,"next visible tick restores");
  h.poll();h.work();h.current=false;h.deliver();
  req(h.binds==2,"stale selected account cannot paint");

  // Replacement artifact, including same tag/digest at a different path/size.
  for(UpdateInfo replacement : new UpdateInfo[]{B,new UpdateInfo("A",a,201,"apk-a"),new UpdateInfo("A",a,200,"new-url")}){
   h=new Harness();h.bind();h.work();latest=replacement;
   req(h.bind()==null,"new asset not polluted by old cached progress");
   h.deliver();req(h.binds==0,"old artifact callback rejected");
   disk=snap(replacement,13,false,true,false);
   h.poll();h.work();h.deliver();
   req(h.painted.bytes==13&&h.painted.total==replacement.apkSize,"new exact artifact restored");
  }

  // Active state changes between worker and callback, including unrelated assets.
  h=new Harness();h.bind();h.work();live=snap(A,55,true,false,false);
  h.deliver();req(h.binds==0&&h.bind()==live,"late scan cannot replace new active state");
  latest=B;req(h.bind()==null,"different artifact does not display unrelated active state");
  disk=snap(B,7,false,true,false);h.work();h.deliver();
  req(h.painted.bytes==7&&h.painted.tag.equals("B"),"durable latest release remains distinct");
  live=snap(B,99,true,false,false);req(h.bind()==live,"switch to active clears old durable cache");
  live=snap(B,99,false,false,false);h.bind();disk=snap(B,101,true,false,false);h.work();h.deliver();
  req(!h.painted.active&&h.painted.bytes==99,"racing worker active result never replaces inactive direct");

  // Long slow work uses original polling cadence, not recursive background tasks.
  h=new Harness();h.bind();for(int i=0;i<20;i++)h.poll();
  req(h.bg.size()==1,"slow read has one queued task");
  h.work();h.deliver();req(h.bg.isEmpty()&&h.binds==1,"completion cannot recursively scan");
  h.poll();req(h.bg.size()==1,"next actual poll scans");
  fail=true;h.work();h.deliver();req(h.painted==null,"cache exception not fake 0 percent");
  fail=false;h.poll();h.work();h.deliver();req(h.painted.bytes==77,"later poll recovers error");

  h=new Harness();h.rejected=true;
  h.bind();h.bind();req(h.bg.isEmpty()&&reads==0,"queue rejection safe");
  h.rejected=false;h.poll();h.work();h.deliver();req(h.painted.bytes==77,"queue retry");
  h=new Harness();latest=null;req(h.bind()==none&&h.bg.isEmpty(),"no cached update no read");
  latest=new UpdateInfo("broken","invalid",32,"x");
  req(h.bind()==none&&h.bg.isEmpty(),"invalid release cannot request path");
  System.out.println("PASS "+checks+" exact async release resolver checks (synthetic queues/cache)");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
    path=Path(t)
    (path/'YumiUpdateManager.java').write_text(stub)
    (path/'CheckReleaseSnapshot.java').write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',t,str(helper),
                    str(path/'YumiUpdateManager.java'),str(path/'CheckReleaseSnapshot.java')],check=True)
    subprocess.run([os.environ.get('JAVA','java'),'-cp',t,'org.telegram.ui.CheckReleaseSnapshot'],check=True)
