#!/usr/bin/env python3
"""Actual developer-operation owner/progress callbacks with synthetic manager and views.
No credentials, network, files or installer are used by this host test.
"""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
src=(root/'TMessagesProj/src/main/java/org/telegram/ui/YumiUpdateActivity.java').read_text()

def grab(key):
    start=src.index(key); pos=src.index('{',start); level=1
    for at in range(pos+1,len(src)):
        level+=(src[at]=='{')-(src[at]=='}')
        if level==0:return src[start:at+1]
    raise AssertionError(key)
methods='\n'.join(grab(k) for k in ('private static final class DeveloperOperation','private boolean developerOwnerCurrent(',
    'private boolean retireChangedDeveloperOwner(', 'private boolean canUpdateDeveloperUi(', 'private boolean acceptsDeveloperOperation(',
    'private boolean canAutoInstallDeveloperResult(', 'private void beginDeveloperInstallRequest(', 'private void renderDeveloperProgress(',
    'private static void lookupDeveloperRun(', 'private static void downloadDeveloperArtifact(', 'private void finishDeveloperError(',
    '@Override public void onPause()', 'public void onFragmentDestroy()'))
# Real createView retires automatic installer eligibility before replacing
# widgets and binds from the retained operation before the adapter first fills.
create=grab('public View createView(')
rebind='if (devOperation != null) devOperation.autoInstall = false;\n        cancelDeveloperInstall();\n        retireChangedDeveloperOwner();'
assert rebind in create and create.index(rebind)<create.index('devProgressView = new DeveloperProgressCard')
assert create.index('renderDeveloperProgress();')<create.index('fragmentView = super.createView(context);')
assert 'setEnabled(!verifyingInstall && devOperation == null)' in grab('private void fillActions(')
assert 'beginDeveloperInstallRequest();' in grab('protected void onClick(')
assert 'renderDeveloperProgress();' in grab('@Override public void onResume()')
assert 'activity.developerOwnerCurrent(activity.devArtifactOwner)' in grab('private void startDeveloperInstall(')
fixture=r'''
import java.lang.ref.WeakReference;
class UserConfig { static final int MAX_ACCOUNT_COUNT=4;static int selectedAccount;static final UserConfig[] slots={new UserConfig(),new UserConfig(),new UserConfig(),new UserConfig()};long id=1;static UserConfig getInstance(int i){return slots[i];}long getClientUserId(){return id;} }
class View {static final int GONE=8,VISIBLE=0,INVISIBLE=4;int visibility;boolean attached=true;boolean isAttachedToWindow(){return attached;}void setVisibility(int v){visibility=v;}}
class Activity {boolean finishing;boolean isFinishing(){return finishing;}}
class Track extends View {int value=-100;void setPercent(int n){value=n;}}
class Text extends View {String text;void setText(String v){text=v;}}
class Dialog {boolean showing;boolean isShowing(){return showing;}}
class Base {View fragmentView=new View();Activity activity=new Activity();boolean paused,isFinished,finishing;int currentAccount;Dialog dialog;
 boolean isFinishing(){return finishing;}boolean isPaused(){return paused;}Activity getParentActivity(){return activity;}Dialog getVisibleDialog(){return dialog;}
 public void onPause(){paused=true;}public void onFragmentDestroy(){isFinished=true;}}
class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}
class R {static class raw {static final int error=1;}static class string {static final int YumiActionsToken=1,YumiActionsLookup=2,YumiUpdateSeconds=3,YumiUpdatePreparingDownload=4;}}
class YumiLocale {static String getString(int id){return "label-"+id;}}
class AndroidUtilities {static String formatFileSize(long v){return "bytes:"+v;}}
class BulletinFactory {static int shows;static BulletinFactory of(Object host){return new BulletinFactory();}BulletinFactory createSimpleBulletin(int raw,String text){return this;}void show(){shows++;}}
class YumiTransferPresentation {static int percent(long bytes,long total){return total<=0?-1:(int)(bytes*100/total);}}
class YumiDevUpdateManager {
 static class RunInfo {final String branch,sha;RunInfo(String name){branch=name;sha="abcdef123456";}}
 static class VerifiedArtifact {boolean available=true;boolean isAvailable(){return available;}}
 interface RunCallback {void onSuccess(RunInfo run);void onError(String error);}
 interface DownloadCallback {void onProgress(int percent,long downloaded,long total);void onSuccess(VerifiedArtifact apk);void onError(String error);}
 static int lookups,downloads;static RunCallback lookup;static DownloadCallback download;
 static String getToken(){return "dummy test only";} // synthetic non-secret; actual manager is not loaded
 static void latestSuccessfulRun(RunCallback callback){lookups++;lookup=callback;}
 static void installLatestRun(RunInfo run,DownloadCallback callback){downloads++;download=callback;}
}
public class YumiUpdateActivity extends Base {
 static int checks;static void check(boolean ok){checks++;if(!ok)throw new AssertionError("case "+checks);}
 boolean actions=true,downloadUiAttached=true;
 View devProgressView=new View();Track devProgressBar=new Track();Text devProgressText=new Text();
 DeveloperOperation devOperation,devArtifactOwner;
 YumiDevUpdateManager.RunInfo devRun;YumiDevUpdateManager.VerifiedArtifact devApk;
 Runnable devInstallTimeout;int devInstallNotice,updates,installs,errors;
 long speedSampleTime,speedSampleBytes,lastSpeedBytesPerSecond,lastProgressRenderTime;
 boolean canUpdateDownloadUi(){return downloadUiAttached&&fragmentView!=null&&activity!=null;}
 void invalidateDownloadRead(){}void cancelDeveloperInstall(){devInstallTimeout=null;}
 void updateList(){updates++;}void startDeveloperInstall(YumiDevUpdateManager.VerifiedArtifact apk){check(apk==devApk&&developerOwnerCurrent(devArtifactOwner));installs++;}
 void showDeveloperUpdateError(String error){errors++;}
 String formatTransferBytes(long b,long t,int pct){return b+"/"+t+":"+pct;}
 METHODS
 void rebuild(){ REBIND
  fragmentView=new View();devProgressView=new View();devProgressBar=new Track();devProgressText=new Text();renderDeveloperProgress(); }
 void resume(){paused=false;downloadUiAttached=true;retireChangedDeveloperOwner();renderDeveloperProgress();}
 static YumiDevUpdateManager.RunInfo run(String name){return new YumiDevUpdateManager.RunInfo(name);}
 static YumiDevUpdateManager.VerifiedArtifact artifact(){return new YumiDevUpdateManager.VerifiedArtifact();}
 public static void main(String[] args){
  YumiUpdateActivity a=new YumiUpdateActivity();a.beginDeveloperInstallRequest();DeveloperOperation first=a.devOperation;
  check(first!=null);check(YumiDevUpdateManager.lookups==1);check(a.devProgressView.visibility==View.VISIBLE);check(a.devProgressBar.visibility==View.INVISIBLE);check(a.devProgressText.text.equals("label-2"));
  a.beginDeveloperInstallRequest();check(YumiDevUpdateManager.lookups==1);
  var lookup=YumiDevUpdateManager.lookup;var r=run("branch A");lookup.onSuccess(r);check(YumiDevUpdateManager.downloads==1);check(a.devRun==r);
  check(a.devProgressText.text.equals("label-4"));check(!a.devProgressText.text.contains(r.branch));
  lookup.onSuccess(r);check(YumiDevUpdateManager.downloads==1);var cb=YumiDevUpdateManager.download;
  android.os.SystemClock.now=10;cb.onProgress(99,50,-1);check(a.devProgressBar.value==-1);check(a.devProgressBar.visibility==View.INVISIBLE);check(a.devProgressText.text.startsWith("50/-1:-1"));
  android.os.SystemClock.now=1010;cb.onProgress(0,200,1000);check(a.devProgressBar.value==20);check(a.devProgressBar.visibility==View.VISIBLE);
  check(a.devProgressText.text.contains("bytes:150"));Text old=a.devProgressText;
  a.onPause();cb.onProgress(90,400,1000);check(a.devOperation.bytes==400);check(old.text.startsWith("200/1000"));
  a.rebuild();a.resume();check(a.devOperation==first);check(a.devProgressView.visibility==View.VISIBLE);check(a.devProgressBar.value==40);check(a.devProgressText.text.startsWith("400/1000:40"));
  a.beginDeveloperInstallRequest();check(YumiDevUpdateManager.lookups==1);
  var apk=artifact();cb.onSuccess(apk);check(a.devOperation==null&&a.devApk==apk);check(a.devProgressView.visibility==View.GONE);check(a.installs==0);
  cb.onSuccess(artifact());check(a.devApk==apk);a.beginDeveloperInstallRequest();check(a.installs==1);check(YumiDevUpdateManager.lookups==1);
  // A new fresh operation on the unchanged visible origin preserves the prior auto-install behavior.
  apk.available=false;a.beginDeveloperInstallRequest();check(YumiDevUpdateManager.lookups==2);check(a.devRun==null);
  YumiDevUpdateManager.lookup.onSuccess(run("branch B"));var second=YumiDevUpdateManager.download;second.onSuccess(artifact());check(a.installs==2);
  cb.onError("old");check(a.errors==0);
  // Same-account view recreation without a pause must still revoke automatic install.
  a.devApk.available=false;a.beginDeveloperInstallRequest();a.rebuild();YumiDevUpdateManager.lookup.onSuccess(run("branch C"));YumiDevUpdateManager.download.onSuccess(artifact());check(a.installs==2);check(a.devApk!=null);
  // Reused slot: old callbacks must not start a download or hand off an artifact.
  a.devApk.available=false;a.beginDeveloperInstallRequest();var stale=YumiDevUpdateManager.lookup;int count=YumiDevUpdateManager.downloads;
  UserConfig.slots[0].id=2;stale.onSuccess(run("stale"));check(a.devOperation==null);check(YumiDevUpdateManager.downloads==count);check(a.devProgressView.visibility==View.GONE);
  a.beginDeveloperInstallRequest();var replacement=a.devOperation;stale.onError("old");check(a.devOperation==replacement);check(a.errors==0);
  YumiDevUpdateManager.lookup.onError("synthetic failure");check(a.devOperation==null);check(a.errors==1);check(a.devProgressView.visibility==View.GONE);
  a.beginDeveloperInstallRequest();YumiDevUpdateManager.lookup.onSuccess(run("replacement"));var newer=YumiDevUpdateManager.download;
  a.dialog=new Dialog();a.dialog.showing=true;newer.onSuccess(artifact());check(a.devApk!=null);check(a.installs==2);
  a.dialog.showing=false;a.beginDeveloperInstallRequest();check(a.installs==3);
  // A result after the initiating screen is destroyed never shows or launches a replacement.
  a.devApk.available=false;a.beginDeveloperInstallRequest();var dead=YumiDevUpdateManager.lookup;a.onFragmentDestroy();
  dead.onSuccess(run("dead"));check(a.devOperation==null);check(a.installs==3);
  System.out.println("PASS "+checks+" exact developer operation/rebuild/progress/callback assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as temp:
    path=Path(temp);j=path/'YumiUpdateActivity.java';j.write_text(fixture.replace('METHODS',methods).replace('REBIND',rebind))
    clock=path/'android/os/SystemClock.java';clock.parent.mkdir(parents=True);clock.write_text('package android.os;public class SystemClock{public static long now;public static long uptimeMillis(){return now;}}')
    locale=path/'org/telegram/messenger/LocaleController.java';locale.parent.mkdir(parents=True);locale.write_text('package org.telegram.messenger;public class LocaleController{public static String formatDuration(int s){return "seconds:"+s;}}')
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',temp,str(j),str(clock),str(locale)],check=True)
    subprocess.run(['java','-cp',temp,'YumiUpdateActivity'],check=True)
