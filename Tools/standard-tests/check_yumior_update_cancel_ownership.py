#!/usr/bin/env python3
"""Exercise extracted update cancellation ownership and immutable action tickets.
Only synthetic metadata and temporary files; no application data or service run."""
from pathlib import Path
import os,shutil,subprocess,tempfile
ROOT=Path(__file__).resolve().parents[2]
BASE=ROOT/'TMessagesProj/src/main/java/org/telegram'
ui=(BASE/'ui/YumiUpdateActivity.java').read_text()
service=(BASE/'messenger/yumigram/update/YumiUpdateDownloadService.java').read_text()
manager=(BASE/'messenger/yumigram/update/YumiUpdateManager.java').read_text()
def extract(s,n):
    start=s.index(n);end=s.index('{',start)+1;depth=1
    while depth:
        depth+=(s[end]=='{')-(s[end]=='}');end+=1
    return s[start:end]
click=extract(ui,'protected void onClick(')
fill=extract(ui,'protected void fillItems(')
for item in ('ID_DOWNLOAD_INSTALL','ID_PAUSE_DOWNLOAD','ID_CANCEL_DOWNLOAD','ID_CANCEL_OTHER_DOWNLOAD'):
    assert 'withUpdateTicket(UItem.asButton('+item in fill
assert click.count('actionTarget(item, false)')==3 and click.count('actionTarget(item, true)')==1
assert 'YumiUpdateDownloadService.start(getParentActivity(), installTarget)' in click
assert 'YumiUpdateManager.pauseDownload(pauseTarget)' in click
assert 'if (!YumiUpdateDownloadService.cancel(getParentActivity(), cancelTarget))' in click
assert 'if (!YumiUpdateDownloadService.cancel(getParentActivity(), paused))' in click
assert 'YumiUpdateManager.installApk(getParentActivity(), readyApkFile)' in click
assert '++reservationGeneration;' in extract(service,'public static synchronized boolean start(')
assert 'final long activeReservation = ++reservationGeneration;' in service
assert 'lastCommandStartId = startId;' in service
assert 'stopSelf(lastCommandStartId)' in extract(service,'public void onCancelled(')
assert '.setData(android.net.Uri.parse("yumigram-update://reservation/" + reservation))' in extract(service,'private static Intent commandIntent(')
assert 'FLAG_UPDATE_CURRENT' not in extract(service,'private PendingIntent command(')
assert 'final boolean paused = !cancelled && pauseDownloadRequested;' in manager
assert 'cancelDownloadRequested' in extract(manager,'public static synchronized boolean pauseDownload(UpdateInfo update)')
assert 'sameReservation(this, active, jobReservation) && !YumiUpdateManager.isCancellationRequested()' in extract(service,'public void onTimeout(')
assert 'activeReservationId = jobReservation' in service
# Exact scope of the prior deletion remains digest blocks and temp APK.
actual_cancel=extract(manager,'public static synchronized boolean cancelDownload(UpdateInfo update)')
assert 'deleteTree(new File(root, "blocks-" + update.sha256))' in actual_cancel
assert 'new File(root, apkFileName(update, true)).delete()' in actual_cancel
assert actual_cancel.count('.delete()')==1 and 'apkFileName(update, false)' not in actual_cancel
fixture=r'''
import java.util.*;
import java.io.*;
import java.nio.file.*;
class UpdateCancelOwnership {
 static int count;
 static void check(boolean b,String why){count++;if(!b)throw new AssertionError(why);}
 static class TextUtils {static boolean isEmpty(CharSequence s){return s==null||s.length()==0;}}
 static class Prefs implements android.content.SharedPreferences {
  Map<String,Object> values=new HashMap<>();
  public String getString(String k,String d){return (String) values.getOrDefault(k,d);}
  public long getLong(String k,long d){return (Long) values.getOrDefault(k,d);}
  public boolean getBoolean(String k,boolean d){return (Boolean) values.getOrDefault(k,d);}
  Prefs edit(){return this;} Prefs putString(String k,String v){values.put(k,v);return this;}
  Prefs putLong(String k,long v){values.put(k,v);return this;}
  Prefs putBoolean(String k,boolean v){values.put(k,v);return this;}
  Prefs clear(){values.clear();return this;} void apply(){}
 }
 static class Context {static final int MODE_PRIVATE=0;static final Prefs prefs=new Prefs();File root;Context(File f){root=f;}File getCacheDir(){return root;}Prefs getSharedPreferences(String n,int m){return prefs;}}
 static class ApplicationLoader {static Context applicationContext;}
 static class R {static class string {static int YumiUpdatePaused;}}
 static class YumiDownloadEngine {int stops;void stop(){stops++;}}
 static class YumiUpdateManager {
  static class UpdateInfo {
   final String tagName,sha256,apkUrl,name,changelog,publishedAt;
   final long apkSize;
   UpdateInfo(String t,String d){this(t,"synthetic","","https://example.invalid/release.apk",1000,"",d);}
   UpdateInfo(String t,String n,String c,String u,long bytes,String p,String d){tagName=t;name=n;changelog=c;apkUrl=u;apkSize=bytes;publishedAt=p;sha256=d;}
  }
  static boolean isDownloading,cancelDownloadRequested,pauseDownloadRequested,activeDownloadPaused,activeDownloadVerifying;
  static long activeDownloadBytes,activeDownloadTotal;
  static String activeDownloadTag,activeDownloadDigest;
  static YumiDownloadEngine activeEngine;
  static boolean isDownloading(){return isDownloading;}
  static boolean isReleaseApkUrl(String url){return url!=null;}
  MANAGER
 }
 static class NotificationManagerCompat {
  static int cancelled;
  static NotificationManagerCompat from(Context c){return new NotificationManagerCompat();}
  void cancel(int id){cancelled++;}
 }
 static class Intent {
  String action;android.net.Uri data;
  Map<String,Object> extras=new HashMap<>();
  Intent(){} Intent(Context c,Class<?> s){}
  Intent setAction(String a){action=a;return this;} String getAction(){return action;}
  Intent setData(android.net.Uri d){data=d;return this;}
  Intent putExtra(String k,Object value){extras.put(k,value);return this;}
  String getStringExtra(String k){return (String)extras.get(k);}
  long getLongExtra(String k,long d){return (Long)extras.getOrDefault(k,d);}
 }
 static class ContextCompat {static Intent last;static void startForegroundService(Context c,Intent i){last=i;}}
 static class Build {static class VERSION {static int SDK_INT=36;}}
 static class PendingIntent {
  static final int FLAG_IMMUTABLE=1;static final Map<String,PendingIntent> entries=new HashMap<>();
  final Intent intent;
  PendingIntent(Intent i){intent=i;}
  static PendingIntent getService(Context c,int code,Intent i,int flags){
   check(flags==FLAG_IMMUTABLE,"immutable PendingIntent without update-current");
   return entries.computeIfAbsent(code+"|"+i.action+"|"+i.data,k->new PendingIntent(i));
  }
 }
 static class YumiUpdateDownloadService extends Context {
  static final String START="START",PAUSE="PAUSE",CANCEL="CANCEL",RESERVATION="reservation",STATE_PREFS="state";
  static final int START_NOT_STICKY=2,START_STICKY=1,NOTIFICATION_ID=77;
  static volatile long reservationGeneration;
  YumiUpdateManager.UpdateInfo update;
  String jobReservation;
  long downloadGeneration;
  int lastCommandStartId,stoppedId,foregroundStops,pausedNotices,latestAssignedStartId;
  YumiUpdateDownloadService(File root){super(root);}
  void ensureChannel(){}
  void notifyPausedState(){pausedNotices++;}
  void notifyState(String x,int a,boolean b,boolean c){pausedNotices++;}
  String getString(int i){return "";}
  void stopForeground(boolean remove){foregroundStops++;}
  void stopSelf(int id){stoppedId=id;}
  boolean stopSelfResult(int id){if(id!=latestAssignedStartId)return false;stoppedId=id;return true;}
  SERVICE
  int deliver(Intent intent,int startId){
   latestAssignedStartId=Math.max(latestAssignedStartId,startId);
   COMMAND_PREFIX
   ++downloadGeneration;++reservationGeneration;
   persist(this,update,activeReservationId,false,false);
   return START_STICKY;
   }
  }
  class Callback {
   long activeGeneration,activeReservation;
   final String activeReservationId;
   YumiUpdateManager.UpdateInfo activeUpdate;
   Callback(YumiUpdateManager.UpdateInfo i){activeUpdate=i;activeGeneration=downloadGeneration;activeReservation=reservationGeneration;activeReservationId=jobReservation;}
   CURRENT
   TERMINAL
  }
 }
 static class UItem {Object object;boolean enabled=true;UItem setEnabled(boolean b){enabled=b;return this;}}
 YumiUpdateManager.UpdateInfo updateInfo,otherPausedAsset;
 long downloadReadGeneration;
 UpdateActionTicket currentActionTicket,otherActionTicket;
 UI
 static void active(YumiUpdateManager.UpdateInfo i){
  YumiUpdateManager.isDownloading=true;YumiUpdateManager.activeDownloadTag=i.tagName;YumiUpdateManager.activeDownloadDigest=i.sha256;
  YumiUpdateManager.activeEngine=new YumiDownloadEngine();YumiUpdateManager.cancelDownloadRequested=false;
 }
 static void inactive(){
  YumiUpdateManager.isDownloading=false;YumiUpdateManager.activeDownloadTag=null;YumiUpdateManager.activeDownloadDigest=null;
 }
 static Path blocks(Path root,YumiUpdateManager.UpdateInfo i) throws Exception{
  Path dir=root.resolve("yumi_updates/blocks-"+i.sha256);Files.createDirectories(dir);Files.writeString(dir.resolve("0"),"synthetic");return dir;
 }
 static Path file(Path root,YumiUpdateManager.UpdateInfo i,boolean temp) throws Exception{
  Path f=root.resolve("yumi_updates").resolve(YumiUpdateManager.apkFileName(i,temp));Files.writeString(f,"synthetic");return f;
 }
 public static void main(String[] args)throws Exception{
  Path root=Path.of(args[0]);Context c=new Context(root.toFile());ApplicationLoader.applicationContext=c;
  var a=new YumiUpdateManager.UpdateInfo("vA","a".repeat(64));
  var b=new YumiUpdateManager.UpdateInfo("vB","b".repeat(64));
  var sameTagDifferent=new YumiUpdateManager.UpdateInfo("vA","c".repeat(64));
  var aCopy=new YumiUpdateManager.UpdateInfo("vA","a".repeat(64));
  Path ad=blocks(root,a),bd=blocks(root,b),at=file(root,a,true),af=file(root,a,false);
  inactive();
  String aId=YumiUpdateDownloadService.newReservation(),bId=YumiUpdateDownloadService.newReservation();
  YumiUpdateDownloadService.persist(c,b,bId,true,false);
  check(!YumiUpdateDownloadService.cancel(c,a),"stale UI action rejected");
  check(Files.exists(ad)&&Files.exists(bd)&&YumiUpdateDownloadService.sameReservation(c,b,bId)&&NotificationManagerCompat.cancelled==0,"stale action deleted nothing");
  active(b);check(!YumiUpdateDownloadService.cancel(c,a),"wrong active asset rejected");
  check(!YumiUpdateManager.cancelDownloadRequested&&YumiUpdateManager.activeEngine.stops==0,"wrong active did not stop");
  inactive();YumiUpdateDownloadService.persist(c,a,aId,true,false);
  YumiUpdateManager.activeDownloadTag=b.tagName;YumiUpdateManager.activeDownloadDigest=b.sha256;
  check(!YumiUpdateDownloadService.cancel(c,a),"manager ownership refusal propagated");
  check(YumiUpdateDownloadService.sameReservation(c,a,aId)&&NotificationManagerCompat.cancelled==0,"refusal leaves notification/state");
  inactive();check(YumiUpdateDownloadService.cancel(c,a),"legitimate paused cancel accepted");
  check(!Files.exists(ad)&&!Files.exists(at)&&Files.exists(af)&&Files.exists(bd),"only original digest blocks/temp deleted, final retained");
  check(YumiUpdateDownloadService.reservationId(c)==null&&NotificationManagerCompat.cancelled==1,"owned notification retired");
  ad=blocks(root,a);check(YumiUpdateDownloadService.cancel(c,a),"orphaned partial explicit cancel");
  check(!Files.exists(ad)&&NotificationManagerCompat.cancelled==1,"orphan has no notification ownership");
  YumiUpdateDownloadService svc=new YumiUpdateDownloadService(root.toFile());
  // Start an actual attempt through the production START ownership prefix.
  check(YumiUpdateDownloadService.start(c,a),"foreground start reserve");
  Intent firstStart=ContextCompat.last;
  check(svc.deliver(firstStart,1)==YumiUpdateDownloadService.START_STICKY,"current START accepted");
  active(a);String first=svc.jobReservation;
  check(!first.equals(firstStart.getStringExtra("reservation")),"actual attempt renews identity");
  PendingIntent oldCancel=svc.command(YumiUpdateDownloadService.CANCEL),oldPause=svc.command(YumiUpdateDownloadService.PAUSE);
  var callback=svc.new Callback(a);
  check(YumiUpdateDownloadService.cancel(c,a)&&YumiUpdateManager.cancelDownloadRequested,"foreground active cancellation flag");
  check(YumiUpdateDownloadService.restoreActive(c)==null&&NotificationManagerCompat.cancelled==1,"accepted active cancel durable owner retired immediately");
  svc.deliver(oldPause.intent,2);
  check(YumiUpdateManager.cancelDownloadRequested&&!YumiUpdateManager.pauseDownloadRequested&&YumiUpdateDownloadService.restoreAny(c).tagName==null,"CANCEL then stale PAUSE cannot restore job");
  check(!YumiUpdateManager.pauseDownload(a),"manager refuses pause after cancellation");
  inactive();check(YumiUpdateDownloadService.start(c,b),"replacement reserved before START delivery");
  String replacement=YumiUpdateDownloadService.reservationId(c);
  callback.onCancelled();
  check(YumiUpdateDownloadService.sameReservation(c,b,replacement)&&NotificationManagerCompat.cancelled==1,"old callback cannot retire new reservation");
  check(svc.deliver(ContextCompat.last,3)==YumiUpdateDownloadService.START_STICKY,"replacement START accepted");
  active(b);String second=svc.jobReservation;
  PendingIntent newCancel=svc.command(YumiUpdateDownloadService.CANCEL);
  check(newCancel!=oldCancel&&!newCancel.intent.data.equals(oldCancel.intent.data),"distinct PendingIntent URI prevents extras retarget");
  check(oldCancel.intent.getStringExtra("reservation").equals(first),"retained old PendingIntent immutable identity");
  svc.deliver(oldCancel.intent,4);
  check(!YumiUpdateManager.cancelDownloadRequested&&YumiUpdateDownloadService.sameReservation(c,b,second),"old cancel cannot affect different release");
  svc.deliver(newCancel.intent,5);check(YumiUpdateManager.cancelDownloadRequested&&YumiUpdateDownloadService.reservationId(c)==null,"owned notification cancel accepted");
  var callbackB=svc.new Callback(b);
  inactive();check(YumiUpdateDownloadService.start(c,b),"same digest replacement admitted");
  String sameNew=YumiUpdateDownloadService.reservationId(c);
  svc.deliver(newCancel.intent,6);
  check(YumiUpdateDownloadService.sameReservation(c,b,sameNew),"old CANCEL cannot clear same-digest queued reservation");
  // Simulate Android already assigning a newer START id before an old START
  // is delivered. stopSelfResult(oldId) must not stop that queued replacement.
  svc.latestAssignedStartId=70;int beforeStop=svc.stoppedId;
  svc.deliver(firstStart,69);
  check(svc.stoppedId==beforeStop&&YumiUpdateDownloadService.sameReservation(c,b,sameNew),"stale START cannot stop newer queued reservation");
  callbackB.onCancelled();check(YumiUpdateDownloadService.sameReservation(c,b,sameNew),"same-digest old callback retired");
  // Actual new START rotates again; duplicate old START is stale.
  Intent queued=ContextCompat.last;
  check(svc.deliver(queued,7)==YumiUpdateDownloadService.START_STICKY,"same release new attempt accepted");
  String latest=svc.jobReservation;
  check(!latest.equals(sameNew)&&svc.deliver(queued,8)==YumiUpdateDownloadService.START_NOT_STICKY,"queued same-digest START cannot resume replacement");
  // Legacy active metadata without UUID is still accepted on null sticky restoration.
  YumiUpdateDownloadService.clearIfMatches(c,b,latest);
  YumiUpdateDownloadService.persist(c,a,aId,false,false);Context.prefs.values.remove("reservation");
  inactive();svc=new YumiUpdateDownloadService(root.toFile());
  check(svc.deliver(null,9)==YumiUpdateDownloadService.START_STICKY&&YumiUpdateDownloadService.validReservation(svc.jobReservation),"legacy active sticky migration");
  // Legacy paused metadata remains resumable via foreground UI.
  YumiUpdateDownloadService.persist(c,a,aId,true,false);Context.prefs.values.remove("reservation");
  Intent legacyOld=new Intent(c,YumiUpdateDownloadService.class).setAction(YumiUpdateDownloadService.CANCEL)
      .putExtra("tag",a.tagName).putExtra("name",a.name).putExtra("changelog",a.changelog).putExtra("url",a.apkUrl).putExtra("size",a.apkSize).putExtra("published",a.publishedAt).putExtra("sha256",a.sha256);
  svc.deliver(legacyOld,10);
  check(YumiUpdateDownloadService.getPausedDownload(c)!=null,"legacy unbound notification rejected, saved job retained");
  check(YumiUpdateDownloadService.start(c,aCopy),"legacy paused screen remains resumable");
  svc.deliver(ContextCompat.last,11);
  callback=svc.new Callback(aCopy);svc.lastCommandStartId=12;
  callback.onCancelled();check(YumiUpdateDownloadService.reservationId(c)==null&&NotificationManagerCompat.cancelled==2&&svc.stoppedId==12,"owned terminal retires latest command");
  var page=new UpdateCancelOwnership();page.updateInfo=a;
  UItem row=page.withUpdateTicket(new UItem(),a,false),same=page.withUpdateTicket(new UItem(),aCopy,false);
  check(row.object==same.object&&page.actionTarget(row,false)==a,"canonical displayed ticket stable on unchanged poll");
  row.enabled=false;check(page.actionTarget(row,false)==null,"disabled action blocked");
  row.enabled=true;page.otherPausedAsset=b;
  UItem other=page.withUpdateTicket(new UItem(),b,true);
  check(page.actionTarget(other,true)==b&&page.actionTarget(other,false)==null,"other route independent");
  page.updateInfo=sameTagDifferent;check(page.actionTarget(row,false)==null,"changed digest stale");
  UItem changed=page.withUpdateTicket(new UItem(),sameTagDifferent,false);
  check(changed.object!=row.object&&page.actionTarget(changed,false)==sameTagDifferent,"new real asset");
  page.downloadReadGeneration++;
  check(page.actionTarget(changed,false)==null&&page.actionTarget(other,true)==null,"action epoch retires both old rows");
  System.out.println("PASS "+count+" extracted cancellation ownership/ticket assertions");
 }
}
'''
replace={
 'MANAGER':'\n'.join(extract(manager,n) for n in ('public static void cancelDownload()','public static synchronized boolean cancelDownload(UpdateInfo update)','private static void deleteTree(','public static void pauseDownload()','public static synchronized boolean pauseDownload(UpdateInfo update)','static boolean isCancellationRequested()','private static boolean matchesActiveDownload(','private static String apkFileName(')),
 'SERVICE':'\n'.join(extract(service,n) for n in ('public static synchronized boolean start(','public static synchronized boolean cancel(','private static boolean isValidUpdate(','private static boolean sameUpdate(','private int rejectCommand(','private static String newReservation(','private static boolean validReservation(','private static String reservationId(','private static boolean sameReservation(','private static void persist(','private static YumiUpdateManager.UpdateInfo restoreActive(','private static void clearIfMatches(','private static YumiUpdateManager.UpdateInfo restoreAny(','public static YumiUpdateManager.UpdateInfo getPausedDownload(','private static YumiUpdateManager.UpdateInfo fromIntent(','private static Intent commandIntent(','private PendingIntent command(')),
 'COMMAND_PREFIX':service.split('public int onStartCommand(Intent intent, int flags, int startId) {',1)[1].split('final YumiUpdateManager.UpdateInfo activeUpdate = update;',1)[0],
 'CURRENT':extract(service,'private boolean isCurrentJob()'),
 'TERMINAL':extract(service,'public void onCancelled('),
 'UI':'\n'.join(extract(ui,n) for n in ('private static boolean sameAsset(','private static final class UpdateActionTicket','private UItem withUpdateTicket(','private YumiUpdateManager.UpdateInfo actionTarget(')),
}
for key,val in replace.items():
    fixture=fixture.replace('\n '+key+'\n','\n '+val+'\n').replace('\n  '+key+'\n','\n  '+val+'\n').replace('\n   '+key+'\n','\n   '+val+'\n')
# Existing production start logs a generic error on platform refusal. The
# fake start never refuses; only the referenced symbol is stubbed.
jdk=Path(os.environ.get('JAVA_HOME',str(ROOT.parent/'T8-QA/jdk')))
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else shutil.which('java')
with tempfile.TemporaryDirectory(prefix='yumior-cancel-owner-') as d:
    t=Path(d)
    (t/'org/telegram/messenger').mkdir(parents=True)
    (t/'org/telegram/messenger/FileLog.java').write_text('package org.telegram.messenger; public class FileLog{public static void e(String s,Throwable e){}}')
    (t/'android/content').mkdir(parents=True)
    (t/'android/content/SharedPreferences.java').write_text('package android.content; public interface SharedPreferences {String getString(String k,String d);long getLong(String k,long d);boolean getBoolean(String k,boolean d);}')
    (t/'android/net').mkdir(parents=True)
    (t/'android/net/Uri.java').write_text('package android.net; public class Uri {final String text; Uri(String t){text=t;} public static Uri parse(String t){return new Uri(t);} public String toString(){return text;} public boolean equals(Object x){return x instanceof Uri && text.equals(((Uri)x).text);} public int hashCode(){return text.hashCode();}}')
    (t/'UpdateCancelOwnership.java').write_text(fixture)
    (t/'cache').mkdir()
    subprocess.run([java,'-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',d,str(t/'UpdateCancelOwnership.java'),str(t/'org/telegram/messenger/FileLog.java'),str(t/'android/net/Uri.java'),str(t/'android/content/SharedPreferences.java')],check=True)
    subprocess.run([java,'-cp',d,'UpdateCancelOwnership',str(t/'cache')],check=True)
print('PASS exact service/manager routes, action ticket and preserved installer source constraints')
