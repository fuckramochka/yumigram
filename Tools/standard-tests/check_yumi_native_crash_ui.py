#!/usr/bin/env python3
"""Actual native report UI/consent/SAF lifecycle with only synthetic doubles.
No OS trace is read and no actual provider, account, file or network is used.
"""
from pathlib import Path
import re, os, subprocess, tempfile, hashlib, json
root=Path(__file__).resolve().parents[2]
source=(root/'TMessagesProj/src/main/java/org/telegram/ui/YumiDiagnosticsActivity.java').read_text()

def block(key):
    start=source.index(key);at=source.index('{',start);depth=1
    for end in range(at+1,len(source)):
        depth+=(source[end]=='{')-(source[end]=='}')
        if not depth:return source[start:end+1]
    raise AssertionError(key)
methods='\n'.join(block(n) for n in (
 'private enum NativePhase','private static final class NativeCrashRequest','private final class DiagnosticsDialogOwner',
 'private boolean nativeCrashAllowed(', 'private boolean nativeOwnerCurrent(', 'private static boolean nativeWorkAllowed(',
 'private void retireNativeRequest(', 'private void refreshNativeRows(', 'private void showNativeCrashConsent(',
 'private void beginNativeCrashRead(', 'private String nativeCrashStatus(', 'private String formatNativeCrashPreview(',
 'private void finishNativeCrashRead(', 'private void beginNativeReportPicker(', 'private void finishNativeReportPicker(',
 'private void maybeWriteNativeReport(', 'private void finishNativeReportWrite(', 'private void beginReportExport(',
 '@Override public void onResume()', '@Override public void onBecomeFullyVisible()', '@Override public void onBecomeFullyHidden()',
 '@Override public void onPause()', '@Override public void onFragmentDestroy()', '@Override protected void onClick(',
 '@Override public void onActivityResultFragment('))
assert methods.count('YumiNativeCrashReport.readLatest(')==1
assert 'retireNativeRequest();' in block('@Override public View createView(')
assert 'case NATIVE_REPORT -> { showNativeCrashConsent(); return; }' in methods
assert 'if (nativeCrashAllowed())' in block('@Override protected void fillItems(')
for forbidden in ('getTraceInputStream(', 'getDescription(', 'getProcessStateSummary(', 'getAbsolutePc(', 'sendMessage(', 'FileLog.'):
    assert forbidden not in methods, forbidden
labels=sorted(set(re.findall(r'R\.string\.([A-Za-z_][\w]*)',methods)))
resources='class R {static class string {'+''.join(f'static final int {name}={i+1};' for i,name in enumerate(labels))+'}}'
fixture=r'''
import java.io.*;import java.lang.ref.WeakReference;import java.nio.charset.StandardCharsets;import java.text.DateFormat;import java.util.*;import java.util.concurrent.atomic.AtomicInteger;
import android.net.Uri;import android.content.DialogInterface;
class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
class UserConfig {static final int MAX_ACCOUNT_COUNT=4;static int selectedAccount;static final UserConfig[] slots={new UserConfig(),new UserConfig(),new UserConfig(),new UserConfig()};long clientId=11;static UserConfig getInstance(int i){return slots[i];}long getClientUserId(){return clientId;}}
class Build {static class VERSION {static int SDK_INT=36;}}
class Context {final Resolver resolver=new Resolver();Context getApplicationContext(){return this;}Resolver getContentResolver(){return resolver;}}
class Resolver {int opens;Uri target;String mode;ByteArrayOutputStream bytes;OutputStream openOutputStream(Uri uri,String mode){opens++;this.target=uri;this.mode=mode;bytes=new ByteArrayOutputStream();return bytes;}}
class Activity extends Context {static final int RESULT_OK=-1;boolean finishing;boolean isFinishing(){return finishing;}}
class Intent {static final String ACTION_CREATE_DOCUMENT="create",CATEGORY_OPENABLE="openable",EXTRA_TITLE="title";String action,category,type,title;Uri data;Intent(String action){this.action=action;}Intent addCategory(String c){category=c;return this;}Intent setType(String t){type=t;return this;}Intent putExtra(String k,String v){title=v;return this;}Uri getData(){return data;}}
class Toast {static final int LENGTH_LONG=1;static int notices;static Toast makeText(Context c,String s,int n){return new Toast();}void show(){notices++;}}
class YumiDiagnostics {static boolean enabled=true;static boolean enabled(){return enabled;}static void enable(boolean b){enabled=b;}static void clear(){}}
class Utilities {static final Queue globalQueue=new Queue();static class Queue {boolean accepts=true;ArrayDeque<Runnable> tasks=new ArrayDeque<>();boolean postRunnable(Runnable r){if(!accepts)return false;tasks.add(r);return true;}void step(){tasks.remove().run();}}}
class AndroidUtilities {static ArrayDeque<Runnable> ui=new ArrayDeque<>();static void runOnUIThread(Runnable r){ui.add(r);}}
class YumiNativeTombstoneSummary {
 enum Status {AVAILABLE,NO_TRACE,NO_MATCHING_THREAD,UNAVAILABLE_ORDER,MALFORMED,TOO_LARGE,IO_ERROR}
 static class Frame {int index=2;String module="libtmessages.49.so";long relativePc=0x12ab;String buildId="abcdef012345";}
 static class Summary {Status status=Status.AVAILABLE;Integer signalNumber=11,signalCode=1;List<Frame> frames=List.of(new Frame());boolean framesLimited=true;}
}
class YumiNativeCrashReport {enum State {AVAILABLE,UNSUPPORTED,UNAVAILABLE,NO_RECENT_CRASH,AMBIGUOUS}
 static class Result {State state=State.AVAILABLE;long time=123456789L;YumiNativeTombstoneSummary.Summary summary=new YumiNativeTombstoneSummary.Summary();}
 static int queries,opens;static Result next=new Result();static Runnable beforeOpen;
 static Result readLatest(Context c,long now,java.util.function.BooleanSupplier gate){if(!gate.getAsBoolean())return null;queries++;if(beforeOpen!=null){Runnable r=beforeOpen;beforeOpen=null;r.run();}if(!gate.getAsBoolean())return null;opens++;return next;}
}
class YumiorPageDecoration {static Object providerFor(Object list,Object fallback){return fallback;}}
class PluginsInfoActivity {}
class UItem {int id;UItem(int id){this.id=id;}}
class AlertDialog implements DialogInterface {
 interface Action {void run(DialogInterface dialog,int index);} interface Dismiss {void run(DialogInterface dialog);}
 Action positive,negative;Dismiss listener;String text,title;Base host;boolean shown,dismissed;
 boolean isShowing(){return shown;}boolean isDismissed(){return dismissed;}
 void dismiss(){if(dismissed)return;dismissed=true;if(listener!=null)listener.run(this);shown=false;if(host.visible==this)host.visible=null;}
 void confirm(){if(positive!=null)positive.run(this,-1);dismiss();}
 void cancel(){if(negative!=null)negative.run(this,-2);dismiss();}
 static class Builder {final AlertDialog d=new AlertDialog();Builder(Context c,Object p){} Builder setTitle(String s){d.title=s;return this;}Builder setMessage(String s){d.text=s;return this;}
 Builder setPositiveButton(String s,Action a){d.positive=a;return this;}Builder setNegativeButton(String s,Action a){d.negative=a;return this;}
 Builder setItems(String[] a,Action b){return this;}AlertDialog create(){return d;}}
}
class Base {
 View fragmentView=new View();Activity activity=new Activity();Object parentLayout=new Object();int currentAccount;boolean paused,isFinished,finishing;
 AlertDialog visible;Intent picker;int pickerCode,launches;boolean failPicker,failDialog;
 boolean isFinishing(){return finishing;}boolean isPaused(){return paused;}Activity getParentActivity(){return activity;}Context getContext(){return activity;}
 Object getParentLayout(){return parentLayout;}Object getResourceProvider(){return this;}AlertDialog getVisibleDialog(){return visible;}
 AlertDialog showDialog(AlertDialog d){return showDialog(d,null);}
 AlertDialog showDialog(AlertDialog d,AlertDialog.Dismiss listener){if(failDialog)return null;if(visible!=null)visible.dismiss();visible=d;d.host=this;d.listener=listener;d.shown=true;return d;}
 void startActivityForResult(Intent i,int code){if(visible!=null)throw new AssertionError("picker overlaps preview");if(failPicker)throw new IllegalStateException();picker=i;pickerCode=code;launches++;}
 public void onPause(){paused=true;if(visible!=null)visible.dismiss();}public void onResume(){paused=false;}
 public void onBecomeFullyVisible(){}public void onBecomeFullyHidden(){}public void onFragmentDestroy(){isFinished=true;}
 protected void onClick(UItem item,View v,int position,float x,float y){}void presentFragment(PluginsInfoActivity p){}
 public void onActivityResultFragment(int code,int value,Intent data){}
}
RESOURCES
public class Test extends Base {
 static final int RECORD=1,CATEGORY=2,PERIOD=3,ERRORS=4,SDK=5,EXPORT=6,CLEAR=7,NATIVE_REPORT=8,SAVE=5501;
 static final AtomicInteger NEXT_NATIVE_PICKER=new AtomicInteger(0x5600);
 static int checks;static void ck(boolean b){checks++;if(!b)throw new AssertionError("case "+checks);}
 NativeCrashRequest nativeRequest;String pending;String preview="ordinary report";int exitRequest,category,period;boolean exitRequested,errors;
 static class Adapter {int updates;void update(boolean animated){updates++;}}static class ListView {Adapter adapter=new Adapter();}ListView listView=new ListView();
 void refresh(){} String[] components(){return new String[]{"one"};}String[] periods(){return new String[]{"one"};}
 String getString(int id){return "label-"+id;}
 METHODS
 void click(int id){onClick(new UItem(id),fragmentView,0,0,0);}
 void drain(){Utilities.globalQueue.step();AndroidUtilities.ui.remove().run();}
 void reset(){retireNativeRequest();if(visible!=null)visible.dismiss();fragmentView=new View();activity=new Activity();parentLayout=new Object();currentAccount=0;
 UserConfig.selectedAccount=0;UserConfig.slots[0].clientId=11;paused=isFinished=finishing=failPicker=failDialog=false;YumiDiagnostics.enabled=true;Build.VERSION.SDK_INT=36;Utilities.globalQueue.accepts=true;}
 void consent(){click(NATIVE_REPORT);ck(visible!=null);ck(visible.title.equals(getString(R.string.YumiNativeCrashReport)));visible.confirm();}
 void preview(){consent();ck(nativeRequest!=null);drain();ck(nativeRequest!=null&&nativeRequest.phase==NativePhase.PREVIEW);ck(visible!=null);}
 Intent result(String scheme){Intent result=new Intent("result");result.data=new Uri(scheme);return result;}
 public static void main(String[] args){
  Test t=new Test();var queue=Utilities.globalQueue;
  Build.VERSION.SDK_INT=30;t.click(NATIVE_REPORT);ck(t.visible==null&&queue.tasks.isEmpty());Build.VERSION.SDK_INT=36;
  YumiDiagnostics.enabled=false;t.click(NATIVE_REPORT);ck(t.visible==null&&queue.tasks.isEmpty());YumiDiagnostics.enabled=true;
  t.click(NATIVE_REPORT);ck(t.visible!=null);t.visible.cancel();ck(queue.tasks.isEmpty()&&YumiNativeCrashReport.queries==0);
  t.consent();ck(queue.tasks.size()==1&&t.nativeRequest.phase==NativePhase.READING);t.click(NATIVE_REPORT);ck(queue.tasks.size()==1);
  t.onPause();t.drain();ck(t.nativeRequest==null&&YumiNativeCrashReport.opens==0&&t.visible==null);t.onResume();
  t.consent();YumiDiagnostics.enabled=false;t.drain();ck(t.nativeRequest==null&&YumiNativeCrashReport.opens==0&&t.visible==null);YumiDiagnostics.enabled=true;
  t.consent();YumiNativeCrashReport.beforeOpen=()->t.onPause();t.drain();ck(t.nativeRequest==null&&YumiNativeCrashReport.opens==0);t.onResume();
  t.preview();ck(YumiNativeCrashReport.opens==1);String snapshot=t.visible.text;
  ck(snapshot.contains("libtmessages.49.so|0x12ab|abcdef012345"));ck(snapshot.contains("YumiNativeCrashSignal:11|1"));
  ck(snapshot.contains(t.getString(R.string.YumiNativeCrashBuildWarning)));ck(snapshot.contains(t.getString(R.string.YumiNativeCrashLimited)));
  ck(!snapshot.contains("ordinary report"));t.visible.confirm();int first=t.pickerCode;
  ck(first==0x5600&&t.nativeRequest.phase==NativePhase.PICKER);ck(t.picker.title.equals("yumigram-native-crash.txt"));
  ck(t.picker.action.equals(Intent.ACTION_CREATE_DOCUMENT)&&t.picker.category.equals(Intent.CATEGORY_OPENABLE)&&t.picker.type.equals("text/plain"));
  t.onPause();Intent chosen=t.result("content");t.onActivityResultFragment(first,Activity.RESULT_OK,chosen);
  ck(t.nativeRequest.phase==NativePhase.READY&&queue.tasks.isEmpty()&&t.activity.resolver.opens==0);
  t.onResume();ck(queue.tasks.size()==1&&t.nativeRequest.phase==NativePhase.WRITING);t.drain();
  ck(t.nativeRequest==null&&t.activity.resolver.opens==1&&t.activity.resolver.target==chosen.data&&t.activity.resolver.mode.equals("wt"));
  ck(snapshot.equals(t.activity.resolver.bytes.toString(StandardCharsets.UTF_8)));t.onActivityResultFragment(first,Activity.RESULT_OK,chosen);ck(queue.tasks.isEmpty());
  t.preview();t.visible.confirm();int second=t.pickerCode;ck(second!=first);t.onActivityResultFragment(first,Activity.RESULT_OK,chosen);
  ck(t.nativeRequest.phase==NativePhase.PICKER&&queue.tasks.isEmpty());t.onActivityResultFragment(second,0,null);ck(t.nativeRequest==null&&t.activity.resolver.opens==1);
  t.preview();t.visible.confirm();t.onActivityResultFragment(t.pickerCode,Activity.RESULT_OK,t.result("file"));ck(t.nativeRequest==null&&queue.tasks.isEmpty());
  t.preview();t.visible.confirm();t.onPause();t.fragmentView.attached=false;t.onActivityResultFragment(t.pickerCode,Activity.RESULT_OK,chosen);ck(t.nativeRequest==null&&queue.tasks.isEmpty());t.reset();
  t.preview();t.visible.confirm();t.onPause();t.onActivityResultFragment(t.pickerCode,Activity.RESULT_OK,chosen);UserConfig.slots[0].clientId=99;t.onResume();ck(t.nativeRequest==null&&queue.tasks.isEmpty());t.reset();
  t.preview();t.visible.confirm();int abandoned=t.pickerCode;t.onPause();t.onBecomeFullyHidden();ck(t.nativeRequest==null);t.onResume();
  t.preview();t.visible.confirm();t.onActivityResultFragment(abandoned,Activity.RESULT_OK,chosen);ck(t.nativeRequest.phase==NativePhase.PICKER&&queue.tasks.isEmpty());
  t.onActivityResultFragment(t.pickerCode,Activity.RESULT_OK,chosen);ck(queue.tasks.size()==1);t.onPause();t.drain();ck(t.nativeRequest==null&&t.activity.resolver.opens==0);t.onResume();
  // Reader failures and status-only previews have no Save action or write.
  for(var state:YumiNativeCrashReport.State.values())if(state!=YumiNativeCrashReport.State.AVAILABLE){var r=new YumiNativeCrashReport.Result();r.state=state;r.summary=null;YumiNativeCrashReport.next=r;t.consent();t.drain();ck(t.visible!=null&&t.visible.positive==null);t.visible.confirm();ck(t.nativeRequest==null&&queue.tasks.isEmpty());}
  for(var status:YumiNativeTombstoneSummary.Status.values())if(status!=YumiNativeTombstoneSummary.Status.AVAILABLE){var r=new YumiNativeCrashReport.Result();r.summary.status=status;YumiNativeCrashReport.next=r;t.consent();t.drain();ck(t.visible!=null&&t.visible.positive==null);ck(!t.visible.text.contains("libtmessages"));t.visible.confirm();ck(t.nativeRequest==null);}
  YumiNativeCrashReport.next=new YumiNativeCrashReport.Result();queue.accepts=false;t.consent();ck(t.nativeRequest==null&&queue.tasks.isEmpty());queue.accepts=true;
  t.preview();t.failPicker=true;t.visible.confirm();ck(t.nativeRequest==null&&queue.tasks.isEmpty());t.failPicker=false;
  t.preview();t.visible.confirm();queue.accepts=false;t.onActivityResultFragment(t.pickerCode,Activity.RESULT_OK,chosen);ck(t.nativeRequest==null&&queue.tasks.isEmpty());queue.accepts=true;
  t.consent();t.onFragmentDestroy();t.drain();ck(t.nativeRequest==null);
  System.out.println("PASS "+checks+" exact native report consent/preview/SAF/ownership lifecycle assertions");
 }
}
'''
with tempfile.TemporaryDirectory(prefix='yumi-native-report-ui-') as temp:
 p=Path(temp);main=p/'Test.java';main.write_text(fixture.replace('METHODS',methods.replace('YumiDiagnosticsActivity','Test')).replace('RESOURCES',resources))
 files={'android/net/Uri.java':'package android.net; public class Uri {private final String scheme;public Uri(String s){scheme=s;}public String getScheme(){return scheme;}}',
 'android/content/DialogInterface.java':'package android.content; public interface DialogInterface {}',
 'org/telegram/messenger/LocaleController.java':'package org.telegram.messenger; public class LocaleController {public static LocaleController getInstance(){return new LocaleController();}public java.util.Locale getCurrentLocale(){return java.util.Locale.US;}}',
 'org/telegram/messenger/yumigram/util/YumiLocale.java':'package org.telegram.messenger.yumigram.util; public class YumiLocale {public static String formatString(String key,int id,Object... a){StringBuilder b=new StringBuilder(key+":");for(int i=0;i<a.length;i++){if(i>0)b.append("|");b.append(a[i]);}return b.toString();}}'}
 for name,code in files.items():
  target=p/name;target.parent.mkdir(parents=True,exist_ok=True);target.write_text(code)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',temp,str(main),*(str(p/n) for n in files)],check=True)
 subprocess.run(['java','-cp',temp,'Test'],check=True)
click=block('@Override protected void onClick(').removeprefix('@Override ')
print('T22 exact diagnostic click sha256',hashlib.sha256(click.encode()).hexdigest())
print('T22 exact diagnostic click JSON sha256',hashlib.sha256(json.dumps(click,ensure_ascii=False,separators=(',',':')).encode()).hexdigest())
