#!/usr/bin/env python3
"""Native system page presentation fixtures. Actual row/filter methods, synthetic data."""
from pathlib import Path
import os,re,shutil,subprocess,tempfile

ROOT=Path(__file__).resolve().parents[2]
UI=ROOT/'TMessagesProj/src/main/java/org/telegram/ui'
update=(UI/'YumiUpdateActivity.java').read_text()
diag=(UI/'YumiDiagnosticsActivity.java').read_text()
about=(UI/'YumiAboutActivity.java').read_text()

def extract(src, sig):
    start=src.index(sig)
    end=src.index('{',start)+1
    depth=1
    while depth:
        depth+=(src[end]=='{')-(src[end]=='}');end+=1
    return src[start:end]

def resources(body):
    return "class R {"+''.join("static class "+group+" {"+''.join("static final int "+k+"="+str(i+1)+";" for i,k in enumerate(sorted(set(re.findall(r'R\.'+group+r'\.(\w+)',body)))) )+"}" for group in ('string','drawable'))+"}"

common=r'''
import java.util.*;
import java.text.*;
class UItem {
 int id, kind; CharSequence text,value; boolean enabled=true,red,accent,checked;
 Object ticket;
 UItem(int id,int kind,CharSequence text){this.id=id;this.kind=kind;this.text=text;}
 static UItem asCustom(Object v){return new UItem(0,1,"CUSTOM");}
 static UItem asHeader(CharSequence s){return new UItem(0,2,s);}
 static UItem asShadow(CharSequence s){return new UItem(0,3,s);}
 static UItem asButton(int id,int icon,CharSequence s){return new UItem(id,4,s);}
 static UItem asButton(int id,CharSequence s,CharSequence v){return asButton(id,0,s,v);}
 static UItem asButton(int id,int icon,CharSequence s,CharSequence v){return asButton(id,icon,s).setValue(v);}
 static UItem asCheck(int id,CharSequence s){return new UItem(id,5,s);}
 UItem setValue(CharSequence s){value=s;return this;} UItem red(){red=true;return this;}
 UItem accent(){accent=true;return this;} UItem setEnabled(boolean e){enabled=e;return this;}
 UItem setChecked(boolean e){checked=e;return this;}
}
class UniversalAdapter {}
class AndroidUtilities {static String formatFileSize(long b){return b+" bytes";}}
class Check {
 static int n;
 static void yes(boolean b,String s){n++;if(!b)throw new AssertionError(s);}
 static UItem row(List<UItem> rows,int id){for(UItem r:rows)if(r.id==id)return r;return null;}
 static int pos(List<UItem> rows,int id){for(int i=0;i<rows.size();i++)if(rows.get(i).id==id)return i;return -1;}
 static boolean contains(List<UItem> rows,String s){for(UItem r:rows)if(r.text!=null&&r.text.toString().contains(s))return true;return false;}
}
'''
updateMethods=extract(update,'protected void fillItems(')+extract(update,'private void fillActions(')
updateTest=r'''
class TextUtils {static boolean isEmpty(CharSequence t){return t==null||t.length()==0;}}
class View {static final int VISIBLE=0;int getVisibility(){return VISIBLE;}}
class UpdateHero {
 enum State { IDLE,CHECKING,AVAILABLE,DOWNLOADING,PAUSED,VERIFYING,READY,ERROR }
 State state;
 void bind(State s,String a,String b,String c,int p){state=s;}
}
class YumiTransferPresentation {static int percent(long b,long t){return t==0?-1:(int)(100*b/t);}}
class YumiLocale {static String getString(int i){return "s"+i;}static String formatString(String k,int i,Object... v){return k+Arrays.toString(v);}}
class YumiConfig {static boolean isAutoCheckUpdatesEnabled(){return true;}}
class YumiDevUpdateManager {
 static String getToken(){return ""; }
 static class RunInfo {String branch,sha,createdAt;long size;}
 static class VerifiedArtifact {boolean isAvailable(){return true;}}
}
class YumiUpdateManager {static String CURRENT_VERSION="installed";static class UpdateInfo {
 String tagName="new",publishedAt="date",changelog="notes";long apkSize=100;
}}
public class UpdateRows {
 static final int ID_AUTO_CHECK=1,ID_CHECK_NOW=2,ID_DOWNLOAD_INSTALL=3,ID_DEV_TOKEN=4,
 ID_DEV_INSTALL=5,ID_CANCEL_DOWNLOAD=6,ID_PAUSE_DOWNLOAD=7,ID_ACTIONS=8,
 ID_RELEASE_HISTORY=9,ID_CANCEL_OTHER_DOWNLOAD=10,ID_OPEN_PATCH=11;
 boolean actions,downloadStateKnown,failed,downloadFailed,isChecking,verifying,downloadPaused;
 Boolean hasUpdateAvailable;
 String downloadProgress,otherDownloadInfo;
 YumiUpdateManager.UpdateInfo updateInfo,otherPausedAsset;
 Object readyApkFile,devInstallTimeout,devOperation;
 YumiDevUpdateManager.RunInfo devRun;
 YumiDevUpdateManager.VerifiedArtifact devApk;
 long pausedDownloadBytes,pausedDownloadTotal;int lastRenderedProgress,devInstallNotice;
 View devProgressView;
 UpdateHero hero=new UpdateHero();
 UItem withUpdateTicket(UItem u,YumiUpdateManager.UpdateInfo info,boolean other){u.ticket=info;return u;}
 String formatPublishedDate(String s){return s;}
 static String formatTransferBytes(long b,long t,int p){return "real paused";}
 METHODS
 ArrayList<UItem> rows(){ArrayList<UItem> l=new ArrayList<>();fillItems(l,null);return l;}
 static void yes(boolean b,String why){Check.yes(b,why);}
 static UItem row(List<UItem> r,int id){return Check.row(r,id);}
 static int pos(List<UItem> r,int id){return Check.pos(r,id);}
 public static void main(String[] args){
  UpdateRows u=new UpdateRows();
  var r=u.rows();
  yes(r.get(0).kind==1&&pos(r,ID_CHECK_NOW)==1&&row(r,ID_CHECK_NOW).accent,"idle primary check immediately after hero");
  yes(pos(r,ID_OPEN_PATCH)<pos(r,ID_RELEASE_HISTORY)&&pos(r,ID_RELEASE_HISTORY)<pos(r,ID_ACTIONS),"tools grouped");
  yes(row(r,ID_AUTO_CHECK).checked,"real enabled preference");
  u.isChecking=true;r=u.rows();yes(!row(r,ID_CHECK_NOW).enabled&&u.hero.state==UpdateHero.State.CHECKING,"true checking state");
  u.isChecking=false;u.hasUpdateAvailable=true;u.updateInfo=new YumiUpdateManager.UpdateInfo();r=u.rows();
  yes(pos(r,ID_DOWNLOAD_INSTALL)==1&&pos(r,ID_CHECK_NOW)==2,"new release install first, secondary check next");
  yes(row(r,ID_DOWNLOAD_INSTALL).ticket==u.updateInfo&&!row(r,ID_DOWNLOAD_INSTALL).enabled,"exact target not enabled before scan");
  yes(row(r,ID_DOWNLOAD_INSTALL).value==null,"avoid duplicate release tag already on hero");
  yes(!row(r,ID_CHECK_NOW).accent&&row(r,ID_DOWNLOAD_INSTALL).accent,"only install primary");
  yes(pos(r,ID_ACTIONS)<r.size()-2,"tools before long changelog");
  u.downloadStateKnown=true;r=u.rows();yes(row(r,ID_DOWNLOAD_INSTALL).enabled,"scanned target enabled");
  u.readyApkFile=new Object();r=u.rows();yes(u.hero.state==UpdateHero.State.READY&&pos(r,ID_DOWNLOAD_INSTALL)==1,"verified ready state");
  u.readyApkFile=null;u.downloadProgress="100 bytes";r=u.rows();yes(pos(r,ID_PAUSE_DOWNLOAD)==1&&pos(r,ID_CANCEL_DOWNLOAD)==2&&pos(r,ID_CHECK_NOW)==-1,"active controls before tools");
  yes(row(r,ID_CANCEL_DOWNLOAD).ticket==u.updateInfo&&row(r,ID_CANCEL_DOWNLOAD).red,"real cancellation target and destructive affordance");
  u.verifying=true;r=u.rows();yes(pos(r,ID_PAUSE_DOWNLOAD)==-1&&pos(r,ID_CANCEL_DOWNLOAD)==1&&u.hero.state==UpdateHero.State.VERIFYING,"verification cannot pause");
  u.verifying=false;u.downloadProgress=null;u.downloadPaused=true;r=u.rows();yes(pos(r,ID_DOWNLOAD_INSTALL)==1&&pos(r,ID_CANCEL_DOWNLOAD)==2&&pos(r,ID_CHECK_NOW)==-1,"resume before cancellation");
  u.hasUpdateAvailable=false;r=u.rows();yes(pos(r,ID_DOWNLOAD_INSTALL)==-1&&pos(r,ID_CANCEL_DOWNLOAD)==1,"obsolete paused release cancellable, not installable");
  u.downloadPaused=false;u.otherPausedAsset=new YumiUpdateManager.UpdateInfo();u.otherDownloadInfo="other";r=u.rows();
  yes(pos(r,ID_CANCEL_OTHER_DOWNLOAD)==2&&row(r,ID_CANCEL_OTHER_DOWNLOAD).ticket==u.otherPausedAsset&&pos(r,ID_CHECK_NOW)==-1,"other paused release immutable target");
  u.actions=true;u.devProgressView=new View();r=u.rows();yes(r.get(0).kind==1&&pos(r,ID_DEV_INSTALL)==1,"developer progress then real action");
  yes(pos(r,ID_DEV_TOKEN)<pos(r,ID_OPEN_PATCH)&&pos(r,ID_DEV_INSTALL)<pos(r,ID_DEV_TOKEN),"developer tools grouped after primary");
  u.devInstallTimeout=new Object();r=u.rows();yes(!row(r,ID_DEV_INSTALL).enabled,"developer verify disables exact action");
  System.out.println("PASS "+Check.n+" actual update row presentation assertions");
 }
}
'''.replace('METHODS',updateMethods)

# Real diagnostics rendering is extracted as-is. Public enum doubles mirror
# production component ordinals; synthetic events cannot access any real logs.
diagMethods='\n'.join(extract(diag,s) for s in ('private String[] components(', 'private String eventName(', 'protected void fillItems(', 'private static CharSequence summary(', 'private String[] periods(', 'private void appendExitHistory(', 'private String exitScalarDetails('))
events=re.findall(r'case (\w+): resource =',diagMethods)
diagTest=r'''
class Build {static String[] SUPPORTED_ABIS={"fake-arm64"};static String UNKNOWN="unknown";static class VERSION {static int SDK_INT=36;}}
class YumiUpdateManager {static final String CURRENT_VERSION="test";}
class YumiDashboard {static String style(){return "style";}}
class SharedSettings {static Flag roundVideoExperimentalEffects=new Flag(); static class Flag{boolean get(){return false;}}}
class YumiDiagnostics {
 enum Component { APP,UPDATES,AI,PLAYER,PLUGINS,MEDIA }
 enum Event {
 EVENTS;
 Component component=Component.APP;
 boolean error=true;
 }
 static class Row {long time;Event event;Row(long t,Event e){time=t;event=e;}}
 static ArrayList<Row> data=new ArrayList<>();
 static ArrayList<Row> snapshot(){return data;}
 static boolean enabled(){return true;}
 static String crashDetails(long t){return "safe.synthetic.frame";}
}
class YumiProcessExitHistory {
 enum Kind { JAVA_CRASH,NATIVE_CRASH,ANR,LOW_MEMORY,SIGNALED,INIT_FAILURE,SYSTEM_EXIT,OTHER }
 enum State { AVAILABLE,UNSUPPORTED,UNAVAILABLE }
 enum StatusKind { NONE,EXIT_CODE,SIGNAL }
 static class Exit {
  long time=System.currentTimeMillis(),pssKiB=512,rssKiB=1024;
  int reason=5,importance=100,status=11;Kind kind=Kind.NATIVE_CRASH;StatusKind statusKind=StatusKind.SIGNAL;
  boolean isError(){return true;}
 }
 static class Result {State state=State.AVAILABLE;ArrayList<Exit> exits=new ArrayList<>();}
}
public class DiagnosticsRows {
 static final int RECORD=1,CATEGORY=2,PERIOD=3,ERRORS=4,SDK=5,EXPORT=6,CLEAR=7,NATIVE_REPORT=8,ROUND_VIDEO_EXPERIMENT=9;
 enum NativePhase { READING }
 static class Native {NativePhase phase=NativePhase.READING;}
 Native nativeRequest;
 String pending,query="",preview;
 int category,period;
 boolean errors,exitReadUnavailable;
 YumiProcessExitHistory.Result exitHistory;
 long[] ages={604800000L,86400000L,3600000L};
 boolean nativeCrashAllowed(){return true;}
 static String getString(int i){return "s"+i;}
 METHODS
 ArrayList<UItem> rows(){ArrayList<UItem> l=new ArrayList<>();fillItems(l,null);return l;}
 static void yes(boolean b,String why){Check.yes(b,why);}
 static boolean text(List<UItem> r,String s){return Check.contains(r,s);}
 static int pos(List<UItem> r,int id){return Check.pos(r,id);}
 public static void main(String[] args) {
  DiagnosticsRows d=new DiagnosticsRows();
  long now=System.currentTimeMillis();
  YumiDiagnostics.Event.DOWNLOAD_STARTED.component=Component.UPDATES;YumiDiagnostics.Event.DOWNLOAD_STARTED.error=false;
  YumiDiagnostics.Event.MEDIA_EXPORT_SUCCEEDED.component=Component.MEDIA;
  YumiDiagnostics.data.add(new YumiDiagnostics.Row(now,YumiDiagnostics.Event.FATAL_CRASH));
  YumiDiagnostics.data.add(new YumiDiagnostics.Row(now,YumiDiagnostics.Event.DOWNLOAD_STARTED));
  YumiDiagnostics.data.add(new YumiDiagnostics.Row(now,YumiDiagnostics.Event.MEDIA_EXPORT_SUCCEEDED));
  YumiDiagnostics.data.add(new YumiDiagnostics.Row(now-7200000,YumiDiagnostics.Event.APP_ERROR));
  d.exitHistory=new YumiProcessExitHistory.Result();d.exitHistory.exits.add(new YumiProcessExitHistory.Exit());
  var r=d.rows();
  yes(pos(r,RECORD)<pos(r,CATEGORY)&&pos(r,CATEGORY)<pos(r,EXPORT)&&pos(r,EXPORT)<pos(r,SDK),"record/filter/report/testing groups");
  yes(Check.row(r,CLEAR).red&&Check.row(r,NATIVE_REPORT).enabled,"clear destructive, native availability real");
  yes(d.preview.contains("YumiLogReportCount[3]")&&text(r,"YumiLogReportCount[3]"),"only actual filtered count");
  yes(!text(r,"safe.synthetic.frame")&&d.preview.contains("safe.synthetic.frame"),"sanitized trace only in report when not searched");
  yes(r.stream().filter(x->x.text instanceof android.text.SpannableString).count()==4,"three event and one exit title summaries");
  yes(d.preview.contains("YumiLogOsLastSample")&&text(r,"YumiLogOsLastSample"),"actual OS scalar details remain");
  d.errors=true;d.period=2;r=d.rows();yes(d.preview.contains("YumiLogReportCount[1]"),"true error/period filter");
  d.query="safe.synthetic.frame";r=d.rows();yes(text(r,d.query)&&d.preview.contains(getString(R.string.YumiLogReportSearch)),"trace search preserved without exposing query metadata");
  d.query="totallyunmatchedquery";r=d.rows();
  yes(!d.preview.contains(d.query)&&d.preview.contains("YumiLogReportCount[0]")&&text(r,getString(R.string.NoResult)),"no invented rows or query leakage");
  d.nativeRequest=new Native();r=d.rows();yes(!Check.row(r,NATIVE_REPORT).enabled&&!Check.row(r,EXPORT).enabled,"existing request disables competing reports");
  System.out.println("PASS "+Check.n+" diagnostics row/filter/preview assertions");
 }
}
'''.replace('EVENTS',','.join(events+['MEDIA_EXPORT_SUCCEEDED'])).replace('METHODS',diagMethods)
diagTest=diagTest.replace('class Build', 'class Build',1)
# Component type alias import normally comes from YumiDiagnostics; nested
# fixture member references need qualification outside the production class.
diagTest=diagTest.replace('== Component.', '== YumiDiagnostics.Component.').replace('!= Component.', '!= YumiDiagnostics.Component.').replace('=Component.','=YumiDiagnostics.Component.')

java=os.environ.get('JAVA_HOME')
java=str(Path(java)/'bin/java') if java and (Path(java)/'bin/java').exists() else shutil.which('java')
if not java: raise RuntimeError("JDK required")
for name,body in [('UpdateRows',updateTest),('DiagnosticsRows',diagTest)]:
    with tempfile.TemporaryDirectory(prefix='yumior-system-detail-') as d:
        path=Path(d)
        main=path/(name+'.java')
        main.write_text(common+resources(common+body)+body)
        files=[str(main)]
        if name=='DiagnosticsRows':
            stubs={
                'android/text/SpannableString.java':'''package android.text; public class SpannableString implements CharSequence {final String s; public SpannableString(String s){this.s=s;} public void setSpan(Object x,int a,int b,int f){} public int length(){return s.length();} public char charAt(int i){return s.charAt(i);} public CharSequence subSequence(int a,int b){return s.subSequence(a,b);} public String toString(){return s;}}''',
                'android/text/Spanned.java':'package android.text; public interface Spanned {int SPAN_EXCLUSIVE_EXCLUSIVE=33;}',
                'android/text/style/StyleSpan.java':'package android.text.style; public class StyleSpan {public StyleSpan(int s){}}',
                'android/graphics/Typeface.java':'package android.graphics; public class Typeface {public static int BOLD=1;}',
                'org/telegram/messenger/yumigram/util/YumiLocale.java':'''package org.telegram.messenger.yumigram.util; public class YumiLocale {public static String formatString(String k,int i,Object... v){return k+java.util.Arrays.toString(v);}}''',
                'org/telegram/messenger/LocaleController.java':'''package org.telegram.messenger; public class LocaleController {public static LocaleController getInstance(){return new LocaleController();} public java.util.Locale getCurrentLocale(){return java.util.Locale.US;}}'''
            }
            for n,s in stubs.items():
                p=path/n;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(s);files.append(str(p))
        subprocess.run([java,'-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',d,*files],check=True)
        subprocess.run([java,'-cp',d,name],check=True)
for url in ('https://github.com/exteraSquad/exteraGram','https://github.com/" + YumiUpdateManager.GITHUB_REPO','https://www.gnu.org/licenses/old-licenses/gpl-2.0.html'):
    assert url in about
aboutClick=extract(about,'protected void onClick(')
assert 'getClientUserId() != pageClient' in aboutClick and 'UserConfig.selectedAccount != pageAccount' in aboutClick
assert about.count('YumiUpdateManager.CURRENT_VERSION')==1
assert 'case CLEAR ->' in diag and 'if (!owner.consume(d)) return;' in extract(diag,'protected void onClick(')
print('PASS native About fixed link/version owner guards and diagnostics clear confirmation')
