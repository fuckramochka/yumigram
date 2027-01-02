#!/usr/bin/env python3
"""Execute the actual diagnostics action callbacks with synthetic native-window/picker doubles.

No diagnostic records, external document providers or Android runtime are accessed.
"""
from pathlib import Path
import hashlib, json, os, subprocess, tempfile

root = Path(__file__).resolve().parents[2]
source = (root / 'TMessagesProj/src/main/java/org/telegram/ui/YumiDiagnosticsActivity.java').read_text()

def method(key):
    start = source.index(key)
    brace = source.index('{', start)
    level = 1
    for at in range(brace + 1, len(source)):
        level += (source[at] == '{') - (source[at] == '}')
        if level == 0:
            return source[start:at + 1]
    raise AssertionError(key)

# The actual production export payload stays exactly the displayed preview,
# not a recomputed or expanded report. Test the full action methods, not a clone.
body = '\n'.join(method(key) for key in (
    'private final class DiagnosticsDialogOwner', 'private void beginReportExport(',
    '@Override public void onFragmentDestroy()', '@Override protected void onClick(',
    '@Override public void onActivityResultFragment('))

harness = r'''
import java.io.*;
import java.nio.charset.StandardCharsets;
import android.content.DialogInterface;
class View { boolean attached=true; boolean isAttachedToWindow(){return attached;} }
class UserConfig {
    static final int MAX_ACCOUNT_COUNT=4;
    static int selectedAccount;
    static final UserConfig[] slots={new UserConfig(),new UserConfig(),new UserConfig(),new UserConfig()};
    long id;
    static UserConfig getInstance(int account){return slots[account];}
    long getClientUserId(){return id;}
}
class UItem { final int id; UItem(int id) { this.id=id; } }
class Context {
    final Resolver resolver = new Resolver();
    Context getApplicationContext(){ return this; }
    Resolver getContentResolver(){ return resolver; }
}
class Resolver {
    int writes;
    Object target;
    String mode;
    ByteArrayOutputStream bytes;
    OutputStream openOutputStream(Object uri, String mode) {
        writes++; target=uri; this.mode=mode; bytes=new ByteArrayOutputStream(); return bytes;
    }
}
class Activity extends Context { static final int RESULT_OK=-1; boolean finishing; boolean isFinishing(){return finishing;} }
class Intent {
    static final String ACTION_CREATE_DOCUMENT="create", CATEGORY_OPENABLE="openable", EXTRA_TITLE="title";
    final String action;
    String category, type, title;
    Object data;
    Intent(String action) { this.action=action; }
    Intent addCategory(String x){category=x;return this;}
    Intent setType(String x){type=x;return this;}
    Intent putExtra(String key, String x){if (!EXTRA_TITLE.equals(key)) throw new AssertionError();title=x;return this;}
    Object getData(){ return data; }
}
class Toast {
    static final int LENGTH_LONG=1;
    static String text;
    static int count;
    static Toast makeText(Context c, String t, int ignored){ text=t; return new Toast(); }
    void show(){ count++; }
}
class R { static class string {static int YumiLogClear=1, Cancel=2, Clear=3, YumiLogPreview=4, Save=5, YumiLogFailed=6, YumiLogSaved=7;} }
class YumiDiagnostics {static boolean enabled; static int clears; static boolean enabled(){return enabled;} static void enable(boolean v){enabled=v;} static void clear(){clears++;}}
class Utilities { static final Queue globalQueue=new Queue(); static class Queue {void postRunnable(Runnable r){r.run();}} }
class AndroidUtilities { static void runOnUIThread(Runnable r){r.run();} }
class YumiorPageDecoration {static Object providerFor(Object list, Object provider){return provider;} }
class PluginsInfoActivity {}
class AlertDialog implements DialogInterface {
    interface Action { void run(DialogInterface d, int i); }
    Action positive, items;
    String message;
    boolean shown, dismissed;
    Base host;
    boolean isShowing(){return shown;}
    boolean isDismissed(){return dismissed;}
    void dismiss(){dismissed=true;shown=false;if(host.visible==this)host.visible=null;}
    void select(int i){items.run(this,i);dismiss();}
    void confirm(){positive.run(this,-1);dismiss();}
    static class Builder {
        final AlertDialog dialog=new AlertDialog();
        Builder(Context c,Object provider){}
        Builder setItems(String[] names,Action a){dialog.items=a;return this;}
        Builder setTitle(String s){return this;}
        Builder setMessage(String s){dialog.message=s;return this;}
        Builder setNegativeButton(String s,Action a){return this;}
        Builder setPositiveButton(String s,Action a){dialog.positive=a;return this;}
        AlertDialog create(){return dialog;}
    }
}
class SharedSettings { static final Flag roundVideoExperimentalEffects=new Flag(); static class Flag { boolean active; void toggle(){active=!active;} } }
class FakeList { static class Adapter { int updates; void update(boolean animated){updates++;} } Adapter adapter=new Adapter(); }
class Base {
    View fragmentView=new View(); Activity activity=new Activity(); Object parentLayout=new Object(); FakeList listView=new FakeList();
    int currentAccount, launches; boolean isFinished, finishing, paused, failLaunch; AlertDialog visible; Intent picker;
    Activity getParentActivity(){ return activity; } Context getContext(){return activity;}
    Object getParentLayout(){return parentLayout;} boolean isPaused(){return paused;} boolean isFinishing(){return finishing;}
    Object getResourceProvider(){return new Object();}
    AlertDialog getVisibleDialog(){return visible;}
    void showDialog(AlertDialog d){ if(visible!=null)visible.dismiss();visible=d;d.host=this;d.shown=true;}
    void presentFragment(PluginsInfoActivity p){}
    protected void onClick(UItem item,View v,int pos,float x,float y){}
    void startActivityForResult(Intent intent,int req){
        if(visible!=null)throw new AssertionError("picker overlaps preview");
        if(req!=5501)throw new AssertionError("request changed");
        if(failLaunch)throw new IllegalStateException("no handler");
        launches++;picker=intent;
    }
    public void onFragmentDestroy(){isFinished=true;}
    public void onActivityResultFragment(int request,int result,Intent data){}
}
public class Test extends Base {
    private static final int RECORD=1,CATEGORY=2,PERIOD=3,ERRORS=4,SDK=5,EXPORT=6,CLEAR=7,NATIVE_REPORT=8,ROUND_VIDEO_EXPERIMENT=9,SAVE=5501;
    private String preview="preview text\\nПодії: 2", pending;
    private Object nativeRequest;
    private void retireNativeRequest(){nativeRequest=null;}
    private void showNativeCrashConsent(){throw new AssertionError("native route excluded from ordinary report fixture");}
    private void finishNativeReportPicker(int code,int result,Intent data){throw new AssertionError("native route excluded from ordinary report fixture");}
    private int category,period,refreshes;
    private boolean errors;
    static int cases;
    static void check(boolean value){cases++;if(!value)throw new AssertionError("assertion " + cases);}
    private void refresh(){refreshes++;}
    String getString(int key){return "label-"+key;}
    String[] components(){return new String[]{"all","app","updates","ai","player","plugins"};}
    String[] periods(){return new String[]{"week","day","hour"};}
    void click(int key){onClick(new UItem(key),fragmentView,0,0,0);}
    void restore(){fragmentView=new View();activity=new Activity();parentLayout=new Object();currentAccount=0;UserConfig.selectedAccount=0;UserConfig.slots[0].id=0;isFinished=false;finishing=false;paused=false;}
    INTENT_METHODS
    public static void main(String[] args){
        Test t=new Test();
        t.click(ROUND_VIDEO_EXPERIMENT);check(SharedSettings.roundVideoExperimentalEffects.active);check(t.listView.adapter.updates==1);
        t.click(ROUND_VIDEO_EXPERIMENT);check(!SharedSettings.roundVideoExperimentalEffects.active);check(t.listView.adapter.updates==2);
        t.click(CATEGORY);AlertDialog cat=t.visible;cat.select(3);
        check(t.category==3);check(t.refreshes==1);check(t.visible==null);
        cat.select(5);check(t.category==3);check(t.refreshes==1);
        t.click(PERIOD);AlertDialog period=t.visible;period.select(7);check(t.period==0);check(t.refreshes==1);
        t.click(PERIOD);t.visible.select(2);check(t.period==2);check(t.refreshes==2);
        // A stale old native callback cannot clear historic data after page replacement, pause, account change or a new modal.
        for(int i=0;i<13;i++){
            t.restore();t.click(CLEAR);AlertDialog old=t.visible;int clears=YumiDiagnostics.clears;
            switch(i){case 0->t.fragmentView=new View();case 1->t.activity=new Activity();case 2->t.paused=true;
                case 3->UserConfig.selectedAccount=1;case 4->t.parentLayout=null;case 5->t.isFinished=true;case 6->t.click(CATEGORY);
                case 7->UserConfig.slots[0].id=22;case 8->t.fragmentView.attached=false;case 9->t.finishing=true;
                case 10->t.activity.finishing=true;case 11->{t.currentAccount=-1;UserConfig.selectedAccount=-1;}
                case 12->{t.currentAccount=UserConfig.MAX_ACCOUNT_COUNT;UserConfig.selectedAccount=t.currentAccount;}}
            old.confirm();check(YumiDiagnostics.clears==clears);
        }
        // Invalid current slots must not call getInstance or open a destructive dialog.
        t.restore();t.currentAccount=UserConfig.selectedAccount=-1;t.click(CLEAR);check(t.visible==null);
        t.restore();t.currentAccount=UserConfig.selectedAccount=UserConfig.MAX_ACCOUNT_COUNT;t.click(EXPORT);check(t.visible==null);
        // The signed-out diagnostics page remains usable (valid slot, unchanged client ID zero).
        t.restore();t.click(CLEAR);AlertDialog current=t.visible;int before=YumiDiagnostics.clears;
        current.confirm();current.confirm();check(YumiDiagnostics.clears==before+1);
        // The native report review is immutable throughout save; a second tap cannot overwrite pending.
        t.restore();t.click(EXPORT);AlertDialog report=t.visible;String text=t.preview;
        check(report.message.equals(text));t.preview="new data after display";report.confirm();
        check(t.launches==1);check(t.visible==null);check(text.equals(t.pending));
        check(Intent.ACTION_CREATE_DOCUMENT.equals(t.picker.action));check(Intent.CATEGORY_OPENABLE.equals(t.picker.category));
        check("text/plain".equals(t.picker.type));check("yumigram-report.txt".equals(t.picker.title));
        t.click(EXPORT);check(t.visible==null);report.confirm();check(t.launches==1);check(text.equals(t.pending));
        Intent result=new Intent("result");result.data=new Object();t.onActivityResultFragment(123,Activity.RESULT_OK,result);
        check(text.equals(t.pending));check(t.activity.resolver.writes==0);
        // Real OS picker can return before onResume. Don't lose explicitly authorized save solely because page is paused.
        t.paused=true;t.onActivityResultFragment(SAVE,Activity.RESULT_OK,result);check(t.pending==null);
        check(t.activity.resolver.writes==1);check(t.activity.resolver.target==result.data);check("wt".equals(t.activity.resolver.mode));
        check(text.equals(t.activity.resolver.bytes.toString(StandardCharsets.UTF_8)));check(Toast.text.equals("label-7"));
        t.onActivityResultFragment(SAVE,Activity.RESULT_OK,result);check(t.activity.resolver.writes==1);
        t.paused=false;t.click(EXPORT);t.visible.confirm();check(t.launches==2);t.onActivityResultFragment(SAVE,0,result);check(t.pending==null);check(t.activity.resolver.writes==1);
        t.failLaunch=true;t.click(EXPORT);int notices=Toast.count;t.visible.confirm();check(t.pending==null);check(t.launches==2);
        check(Toast.count==notices+1);check(Toast.text.equals("label-6"));
        t.failLaunch=false;t.click(EXPORT);t.visible.confirm();check(t.launches==3);t.onFragmentDestroy();check(t.pending==null);
        t.onActivityResultFragment(SAVE,Activity.RESULT_OK,result);check(t.activity.resolver.writes==1);
        t.restore();t.click(EXPORT);AlertDialog obsolete=t.visible;t.fragmentView=new View();obsolete.confirm();check(t.launches==3);check(t.pending==null);
        // The same slot changing from one nonzero client ID to another invalidates the old explicit preview.
        t.restore();UserConfig.slots[0].id=21;t.click(EXPORT);AlertDialog differentOwner=t.visible;
        UserConfig.slots[0].id=22;differentOwner.confirm();check(t.launches==3);check(t.pending==null);
        t.restore();t.click(EXPORT);AlertDialog detached=t.visible;t.fragmentView.attached=false;
        detached.confirm();check(t.launches==3);check(t.pending==null);
        t.restore();t.click(EXPORT);AlertDialog closing=t.visible;t.finishing=true;closing.confirm();check(t.launches==3);check(t.pending==null);
        System.out.println("PASS " + cases + " extracted diagnostics owner/picker callback assertions");
    }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    directory = Path(tmp)
    package = directory / 'android/content'
    package.mkdir(parents=True)
    (package / 'DialogInterface.java').write_text('package android.content; public interface DialogInterface {}')
    test = directory / 'Test.java'
    test.write_text(harness.replace('INTENT_METHODS', body))
    subprocess.run([os.environ.get('JAVAC', 'javac'), '-d', tmp, str(test), str(package / 'DialogInterface.java')], check=True)
    subprocess.run(['java', '-cp', tmp, 'Test'], check=True)

# Confirm the tested source still excludes retired media and query contents,
# uses only the existing explicit document-picker intent, and keeps the report.
assert 'if (row.event.component == Component.MEDIA) continue;' in source
assert 'if (!query.isEmpty()) report.append("\\n").append(getString(R.string.YumiLogReportSearch));' in source
assert 'out.write(snapshot.getBytes(StandardCharsets.UTF_8));' in source
assert 'pending = snapshot;' in source and 'String snapshot = preview;' in source
click=method('protected void onClick(')
normalized=click.replace(', tideDialogProvider()', '').replace(', YumiorPageDecoration.providerFor(listView, getResourceProvider())','').replace(', getResourceProvider()','')
print('Diagnostics dialog pin:', hashlib.sha256(normalized.encode()).hexdigest())
print('Diagnostics subpage pin:', hashlib.sha256(json.dumps(click,ensure_ascii=False,separators=(',',':')).encode()).hexdigest())
