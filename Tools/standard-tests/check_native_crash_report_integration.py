#!/usr/bin/env python3
"""Cross-layer source contracts for the optional native crash report.

The parser and reader also have independent executable synthetic fixtures. This
check protects the production call chain and data boundaries, not device UI or
trace contents; it never opens Android traces or accesses user data.
"""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[2]
java = root / 'TMessagesProj/src/main/java'
package = java / 'org/telegram/messenger/yumigram'
history = (package / 'YumiProcessExitHistory.java').read_text()
reader = (package / 'YumiNativeCrashReport.java').read_text()
parser = (package / 'YumiNativeTombstoneSummary.java').read_text()
ui = (java / 'org/telegram/ui/YumiDiagnosticsActivity.java').read_text()
checks = 0


def require(condition, label):
    global checks
    checks += 1
    assert condition, label


def method(source, signature):
    at = source.index(signature)
    begin = source.index('{', at)
    end, level = begin + 1, 1
    while level:
        level += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[at:end]


def ordered(source, *parts):
    pos = 0
    for part in parts:
        pos = source.index(part, pos) + len(part)
    return True


# Entire Android source tree: one trace consumer, never regular history or
# startup/background services. The separate reader only accepts main process.
trace_consumers = [p.relative_to(java).as_posix() for p in java.rglob('*.java')
                   if re.search(r'\bgetTraceInputStream\s*\(', p.read_text(errors='replace'))]
require(trace_consumers == ['org/telegram/messenger/yumigram/YumiNativeCrashReport.java'], 'one native trace consumer')
require('YumiNativeCrashReport' not in history and 'YumiNativeTombstoneSummary' not in history,
        'ordinary history stays scalar-only')
require('getTraceInputStream' not in history.split('public final class')[1], 'ordinary history never accesses trace')
require('Build.VERSION.SDK_INT < 31' in reader, 'native trace API 31 gate')
require(ordered(reader, 'packageName.equals(Application.getProcessName())',
                'getHistoricalProcessExitReasons(packageName, 0, LIMIT)',
                'info.getReason() != ApplicationExitInfo.REASON_CRASH_NATIVE',
                'info.getPackageUid() != uid', 'info.getRealUid() != uid', 'info.getDefiningUid() != uid',
                'if (latest == null)', 'if (ambiguous)', 'if (!stillAllowed.getAsBoolean())',
                'latest.getTraceInputStream()', 'YumiNativeTombstoneSummary.parse(input)'),
        'only latest exact main-process native trace enters parser after cancellation gate')
require('time > now || now - time > WEEK' in reader and 'history.size() > LIMIT' in reader,
        'bounded historical window and record count')
require(reader.count('getTraceInputStream()') == 1, 'no fallback opens older trace')
for source in (reader, parser):
    for token in ('getDescription(', 'getProcessStateSummary(', 'getPid(', 'FileOutputStream',
                  'openOutputStream(', 'FileLog.', 'System.out.', 'HttpURLConnection', 'URLConnection',
                  'sendRequest(', 'SharedPreferences'):
        require(token not in source, f'native read does not persist/log/transmit: {token}')
require('MAX_BYTES = 4 * 1024 * 1024' in parser and 'MAX_THREADS = 256' in parser and 'MAX_FRAMES = 20' in parser,
        'hard input/entry/frame budget')
require('try (InputStream input = stream)' in parser, 'parser owns raw stream')
require('if (position >= MAX_BYTES) throw new Limit()' in parser and 'length > MAX_BYTES - position' in parser,
        'wire rejects reads/declared lengths beyond budget')
require('new String(out)' in parser and parser.count('new String(') == 1,
        'only validated hex conversion creates raw-derived String')
require('Arrays.fill(path, (byte) 0)' in parser and 'Arrays.fill(id, (byte) 0)' in parser,
        'short candidate buffers wiped')
require('knownModule(path)' in parser and 'validatedBuildId(id)' in parser and 'relPc > MAX_REL_PC' in parser,
        'frame data allowlist enforced')
require(ordered(parser, 'if (module == null || buildId == null || relPc == null', 'new Frame(ordinal, module, relPc, buildId)'),
        'no unknown identity or fabricated offset can enter a frame')
require('return new Summary(status, null, null, Collections.emptyList(), false);' in parser,
        'failure cannot publish partial native data')

# UI route below is intentionally tied to production methods rather than a
# separate mock flow, to catch accidental auto-read or raw-export call sites.
require(ui.count('YumiNativeCrashReport.readLatest(') == 1, 'one explicitly admitted UI reader invocation')
require('case NATIVE_REPORT -> { showNativeCrashConsent(); return; }' in ui, 'native report action routes to consent')
allowed = method(ui, 'private boolean nativeCrashAllowed()')
require('Build.VERSION.SDK_INT >= 31 && YumiDiagnostics.enabled()' in allowed, 'UI SDK and diagnostics consent gate')
consent = method(ui, 'private void showNativeCrashConsent()')
require(ordered(consent, 'nativeCrashAllowed()', 'owner.isCurrent()', 'YumiNativeCrashConsent',
                '.setNegativeButton', 'Cancel', '.setPositiveButton', 'beginNativeCrashRead(owner, d)'),
        'extra consent dialog with cancel and positive action only')
require('readLatest(' not in consent, 'showing consent cannot open trace')
read = method(ui, 'private void beginNativeCrashRead(')
require(ordered(read, 'nativeCrashAllowed()', '!owner.consume(source)', 'new NativeCrashRequest(',
                'nativeRequest = request;', 'Utilities.globalQueue.postRunnable', 'nativeWorkAllowed(request)',
                'YumiNativeCrashReport.readLatest(', 'AndroidUtilities.runOnUIThread', 'finishNativeCrashRead(request, read)'),
        'consented exact owner -> worker -> UI delivery')
require('() -> nativeWorkAllowed(request)' in read, 'reader sees same volatile request cancellation token')
require('if (!posted)' in read and 'retireNativeRequest();' in read, 'failed read admission retires pending token')
require('volatile boolean cancelled;' in ui, 'cross-thread cancellation is volatile')
work_allowed = method(ui, 'private static boolean nativeWorkAllowed(')
for token in ('!request.cancelled', 'YumiDiagnostics.enabled()', 'request.account == UserConfig.selectedAccount', 'request.clientId == UserConfig.getInstance(request.account).getClientUserId()'):
    require(token in work_allowed, f'queued worker rechecks consent/owner: {token}')
owner = method(ui, 'private boolean nativeOwnerCurrent(')
for token in ('nativeRequest == request', '!request.cancelled', 'nativeCrashAllowed()', '!isFinished', '!isFinishing()',
              '(!resumed || !isPaused())', 'request.page.get() == fragmentView', 'fragmentView.isAttachedToWindow()',
              'request.activity.get() == getParentActivity()', 'request.account == currentAccount',
              'request.account == UserConfig.selectedAccount', 'request.clientId == UserConfig.getInstance(request.account).getClientUserId()'):
    require(token in owner, f'exact current UI ownership fence: {token}')
retire = method(ui, 'private void retireNativeRequest()')
require(ordered(retire, 'nativeRequest.cancelled = true', 'nativeRequest.snapshot = null',
                'nativeRequest.destination = null', 'nativeRequest = null'), 'cancel and clear ephemeral report fields')
for sig in ('public View createView(', 'public void onFragmentDestroy()', 'public void onPause()', 'public void onBecomeFullyHidden()'):
    require('retireNativeRequest()' in method(ui, sig), f'ownership teardown: {sig}')
require('if (!enabled) retireNativeRequest();' in ui, 'explicit diagnostics disable cancels native request')
require('!nativeOwnerCurrent(nativeRequest, false)) retireNativeRequest()' in method(ui, 'public void onResume()'), 'stale owner retires on resume')
require('YumiNativeCrashReport' not in method(ui, 'private void loadExitHistory()'), 'ordinary scalar history path unchanged')
for sig in ('private void refresh()', 'public void onResume()', 'public View createView(', 'private void beginReportExport('):
    body = method(ui, sig)
    require('readLatest(' not in body and 'beginNativeCrashRead(' not in body, f'no automatic read: {sig}')
finish = method(ui, 'private void finishNativeCrashRead(')
require(ordered(finish, 'nativeRequest != request', '!nativeOwnerCurrent(request, true)', 'request.phase != NativePhase.READING',
                'nativeCrashStatus(result)', 'formatNativeCrashPreview(result, status)', 'request.snapshot = snapshot',
                '.setMessage(snapshot)', 'if (status == null)', 'beginNativeReportPicker(request, owner, d)'),
        'only current completed read reaches filtered preview and save action')
require('request.phase == NativePhase.PREVIEW' in finish and 'retireNativeRequest();' in finish,
        'dismissed preview cancels unsaved report')
formatter = method(ui, 'private String formatNativeCrashPreview(')
status_method = method(ui, 'private String nativeCrashStatus(')
for obj, permitted in {'result': {'time', 'summary'}, 'summary': {'signalNumber', 'signalCode', 'frames', 'framesLimited'},
                       'frame': {'index', 'module', 'relativePc', 'buildId'}}.items():
    require(set(re.findall(r'\b' + obj + r'\.(\w+)', formatter)) == permitted,
            f'formatter uses only allowed {obj} fields')
require(ordered(formatter, 'YumiNativeCrashBuildWarning', 'if (status != null) return', 'result.summary', 'frame.module'),
        'historical build warning and failure status emitted before frame metadata')
picker = method(ui, 'private void beginNativeReportPicker(')
require(ordered(picker, 'nativeOwnerCurrent(request, true)', 'request.phase != NativePhase.PREVIEW',
                'request.snapshot == null', 'NEXT_NATIVE_PICKER.getAndIncrement()', 'request.pickerCode = picker',
                'request.phase = NativePhase.PICKER', '!owner.consume(source)', 'Intent.ACTION_CREATE_DOCUMENT',
                'Intent.CATEGORY_OPENABLE', '.setType("text/plain")', 'startActivityForResult(intent, picker)'),
        'save click only -> exact preview -> unique SAF picker')
result = method(ui, 'private void finishNativeReportPicker(')
require(ordered(result, 'request.phase != NativePhase.PICKER', 'request.pickerCode != code', 'nativeOwnerCurrent(request, false)',
                'result != Activity.RESULT_OK', 'destination == null', '!"content".equals(destination.getScheme())', 'request.destination = destination',
                'request.phase = NativePhase.READY', 'maybeWriteNativeReport()'), 'explicit successful picker required')
write = method(ui, 'private void maybeWriteNativeReport()')
require(ordered(write, 'request.phase != NativePhase.READY', 'nativeOwnerCurrent(request, false)',
                'request.destination == null', 'request.snapshot == null', 'if (isPaused()) return',
                'request.phase = NativePhase.WRITING', 'final String snapshot = request.snapshot',
                'final Uri destination = request.destination', 'request.snapshot = null', 'request.destination = null',
                'Utilities.globalQueue.postRunnable', 'nativeWorkAllowed(request)', 'openOutputStream(destination, "wt")', 'out != null && nativeWorkAllowed(request)',
                'out.write(snapshot.getBytes(StandardCharsets.UTF_8))'), 'only the exact immutable preview reaches selected URI')
require('if (!posted)' in write and 'finishNativeReportWrite(request, false)' in write, 'write admission failure ends request')
require(ui.count('openOutputStream(') == 2, 'only ordinary and native explicit SAF output paths')
require('finishNativeReportPicker(request, result, data);' in method(ui, 'public void onActivityResultFragment('), 'unique picker results routed')
require('retireNativeRequest()' in method(ui, 'private void finishNativeReportWrite('), 'completed or failed write retires request')
print(f'PASS {checks} native report cross-layer consent, ownership, parser and explicit SAF source contracts')

# Execute the actual reader, parser and formatter together with fake Android
# metadata/streams and real English resource text. Reuse the reader fixture's
# explicitly synthetic OS stand-ins rather than an alternative reader.
import ast
import json
import os
import subprocess
import tempfile
import xml.etree.ElementTree as ET

reader_test = Path(__file__).with_name('check_yumi_native_crash_report.py')
assignment = next(n for n in ast.parse(reader_test.read_text()).body
                  if isinstance(n, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'stubs' for t in n.targets))
stubs = ast.literal_eval(assignment.value)
stubs.pop('Test.java')
res = ET.parse(root/'TMessagesProj/src/main/res/values/strings.xml')
strings = {e.attrib['name']: ''.join(e.itertext()) for e in res.getroot().findall('string')}
keys = sorted(set(re.findall(r'R\.string\.(\w+)', formatter + status_method)))
fields = ''.join(f'public static final int {key}={i};' for i,key in enumerate(keys,1))
cases = ''.join(f'case {i}: return {json.dumps(strings[key], ensure_ascii=False)};' for i,key in enumerate(keys,1))
stubs['org/telegram/messenger/R.java'] = f'package org.telegram.messenger; public class R {{ public static class string {{ {fields} }} }}'
stubs['org/telegram/messenger/LocaleController.java'] = '''package org.telegram.messenger;
import java.util.Locale; public class LocaleController {public static LocaleController getInstance(){return new LocaleController();} public Locale getCurrentLocale(){return Locale.US;}}'''
stubs['org/telegram/messenger/yumigram/util/YumiLocale.java'] = f'''package org.telegram.messenger.yumigram.util;
import java.util.Locale; public class YumiLocale {{ public static String getString(int id){{switch(id){{{cases} default:throw new AssertionError(id);}}}} public static String formatString(String key,int id,Object... args){{return String.format(Locale.US,getString(id),args);}} }}'''
stubs['ReportFixture.java'] = '''import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiNativeCrashReport;
import org.telegram.messenger.yumigram.YumiNativeTombstoneSummary;
import static org.telegram.messenger.yumigram.util.YumiLocale.getString;
import java.io.*; import java.util.*; import java.nio.charset.StandardCharsets; import java.text.DateFormat;
import android.app.*; import android.content.Context;
public class ReportFixture {
''' + status_method + '\n' + formatter + r'''
static int checks;
static void check(boolean condition,String why){checks++;if(!condition)throw new AssertionError(why);}
static byte[] cat(byte[]... parts){ByteArrayOutputStream out=new ByteArrayOutputStream();for(byte[] p:parts)out.writeBytes(p);return out.toByteArray();}
static byte[] var(long value){ByteArrayOutputStream out=new ByteArrayOutputStream();do{int b=(int)(value&127);value>>>=7;out.write(b|(value!=0?128:0));}while(value!=0);return out.toByteArray();}
static byte[] v(int f,long n){return cat(var((long)f<<3),var(n));}
static byte[] m(int f,byte[] val){return cat(var(((long)f<<3)|2),var(val.length),val);}
static byte[] t(int f,String val){return m(f,val.getBytes(StandardCharsets.UTF_8));}
static byte[] frame(String path,long pc,String id){return cat(v(1,pc),v(2,0x999abcdefL),v(3,0xdeadbeefL),t(4,"PRIVATE_FUNCTION_42"),t(6,path),t(8,id));}
static byte[] thread(int id,byte[]... frames){ByteArrayOutputStream out=new ByteArrayOutputStream();out.writeBytes(v(1,id));out.writeBytes(t(2,"PRIVATE_THREAD_42"));out.writeBytes(t(5,"PRIVATE_MEMORY_42"));for(byte[] f:frames)out.writeBytes(m(4,f));return out.toByteArray();}
static byte[] map(int id,byte[] thread){return m(16,cat(v(1,id),m(2,thread)));}
static class Trace extends ByteArrayInputStream{int closes;Trace(byte[] b){super(b);}public void close(){closes++;}}
public static void main(String[] args){
 ReportFixture fixture=new ReportFixture();long now=1_000_000_000L;ActivityManager am=new ActivityManager();Context ctx=new Context(am);
 ApplicationExitInfo old=new ApplicationExitInfo(now-500), latest=new ApplicationExitInfo(now-300);
 byte[] bytes=cat(v(6,1234),t(14,"PRIVATE_ABORT_42"),m(19,"PRIVATE_LOG_42".getBytes(StandardCharsets.UTF_8)),
  map(9999,thread(9999,frame("libpython3.11.so",0x555,"abcdef12"))),
  map(1234,thread(1234,frame("/data/app/~~PRIVATE_INSTALL_42/me.yumigram.app.web-sample/base.apk!lib/arm64-v8a/libtmessages.49.so",0x12345,"ABCDEF0123456789"),
   frame("/data/user/0/PRIVATE_PATH_42/libc.so",0x77,"abcdef12"),frame("libc.so",0x456,"00AABBCC"))),m(10,cat(v(1,11),v(3,-6),t(2,"PRIVATE_SIGNAL_NAME_42"))));
 Trace trace=new Trace(bytes);latest.trace=trace;am.history=Arrays.asList(old,latest);
 var result=YumiNativeCrashReport.readLatest(ctx,now,()->true);String status=fixture.nativeCrashStatus(result);String text=fixture.formatNativeCrashPreview(result,status);
 check(status==null && result.summary.frames.size()==2,"combined eligible report");
 check(latest.calls==1&&old.calls==0&&trace.closes==1,"only newest trace opened once, exact stream closed");
 for(String expected:new String[]{"Native crash report","different app build","Signal: 11","Code: -6","#0","libtmessages.49.so","0x12345","abcdef0123456789","#2","libc.so","0x456","00aabbcc"})check(text.contains(expected),"missing allowed field "+expected);
 for(String forbidden:new String[]{"PRIVATE_","/data/","base.apk","0x999abcdef","deadbeef","1234","9999","libpython3.11.so","0x555","0x77","#1"}){
  // 1234 is a substring of the allowed PC 0x12345, so test raw numeric
  // identifier via exact standalone line rather than an ambiguous substring.
  if(forbidden.equals("1234"))check(!text.matches("(?s).*\\b1234\\b.*"),"raw crash thread id");
  else check(!text.contains(forbidden),"private/unselected data leaked "+forbidden);
 }
 latest.trace=null;result=YumiNativeCrashReport.readLatest(ctx,now,()->true);status=fixture.nativeCrashStatus(result);text=fixture.formatNativeCrashPreview(result,status);
 check(status!=null&&text.contains("did not retain")&&!text.contains("Relative PC:"),"no trace status only");
 latest.trace=new Trace(new byte[]{(byte)0x80});result=YumiNativeCrashReport.readLatest(ctx,now,()->true);status=fixture.nativeCrashStatus(result);text=fixture.formatNativeCrashPreview(result,status);
 check(status!=null&&text.contains("could not be safely interpreted")&&!text.contains("Relative PC:"),"malformed trace status only");
 result=YumiNativeCrashReport.readLatest(ctx,now,()->false);status=fixture.nativeCrashStatus(result);text=fixture.formatNativeCrashPreview(result,status);
 check(status!=null&&!text.contains("Relative PC:")&&latest.calls==3&&old.calls==0,"revoked worker does not open another trace");
 System.out.println("PASS "+checks+" actual parser-reader-formatter filtered output assertions (synthetic traces only)");
}
}
'''
java_home = os.environ.get('JAVA_HOME')
javac = str(Path(java_home)/'bin/javac') if java_home else 'javac'
java_cmd = str(Path(java_home)/'bin/java') if java_home else 'java'
with tempfile.TemporaryDirectory(prefix='native-report-integration-') as tmp:
    tmp = Path(tmp)
    for name, body in stubs.items():
        path = tmp/name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(body)
    subprocess.run([javac, '-d', str(tmp), str(package/'YumiNativeCrashReport.java'),
                    str(package/'YumiNativeTombstoneSummary.java')] + [str(tmp/name) for name in stubs], check=True)
    subprocess.run([java_cmd, '-cp', str(tmp), 'ReportFixture'], check=True)
