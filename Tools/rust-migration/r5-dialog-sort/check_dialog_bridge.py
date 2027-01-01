#!/usr/bin/env python3
"""Exact current MessagesController sort comparators/owner entry and
DialogObject draft date helper; synthetic generated TL and draft-map fixtures.
Native bridge consumes only primitive tier/order snapshots."""
from pathlib import Path
import hashlib,os,shutil,subprocess,tempfile
HERE=Path(__file__).resolve().parent
REPO=HERE.parents[2]
PIN="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
PREFIX="TMessagesProj/src/main/java/org/telegram/messenger/"

def git(path):return subprocess.check_output(["git","-C",str(REPO),"show",f"{PIN}:{path}"],text=True)
def run(cmd,**kwargs):subprocess.run(cmd,check=True,**kwargs)

def main():
    app=REPO/PREFIX;native=REPO/"TMessagesProj/jni"
    base=git(PREFIX+"MessagesController.java");actual=(app/"MessagesController.java").read_text()
    start="    private DialogFilter sortingDialogFilter;"
    end="    private Comparator<CommunityPeerDialog> communityPeerDialogComparator"
    base_block=base[base.index(start):base.index(end)]
    actual_block=actual[actual.index(start):actual.index(end)]
    guard_start=actual_block.index("    // Snapshot only on the existing UI owner")
    guard_end=actual_block.index("    private Comparator<TLGen_Dialog> dialogComparator",guard_start)
    assert (actual_block[:guard_start]+actual_block[guard_end:]).replace("sortDialogsOnOwner(dialogs, false);","Collections.sort(dialogs, dialogComparator);")==base_block
    assert base.count("Collections.sort(allDialogs, dialogDateComparator);")==2
    assert actual.count("sortDialogsOnOwner(allDialogs, true);")==2
    assert base.count("Collections.sort(allDialogs, dialogComparator);")==2
    assert actual.count("sortDialogsOnOwner(allDialogs, false);")==2
    dialog=git(PREFIX+"DialogObject.java")
    begin=dialog.index("    public static long getLastMessageOrDraftDate(")
    date=dialog[begin:dialog.index("    public static boolean isChatDialog",begin)]
    media=git(PREFIX+"MediaDataController.java")
    begin=media.index("    public TLGen_DraftMessage getDraft(long dialogId, long threadId)")
    get_draft=media[begin:media.index("    public Pair<Long, TLGen_DraftMessage> getOneThreadDraft",begin)]
    # Preserve actual body; one host-only read-counter increment for cost evidence.
    get_draft=get_draft.replace("{\n        LongSparseArray", "{\n        reads++;\n        LongSparseArray",1)
    api36=REPO.parent/"Yumior-qa-sdk/android-36/android.jar"
    javac=shutil.which("javac") or str(REPO.parent/"Yumior-qa-sdk/bin/javac")
    env=os.environ.copy();env["PATH"]=str(REPO.parent/"Yumigram-Rust-Toolchain/bin")+os.pathsep+env["PATH"]
    headers=Path(os.environ.get("JNI_HEADERS",str(REPO.parent/"Yumigram-Rust-Toolchain/jni-headers")))
    with tempfile.TemporaryDirectory(prefix="r5-dialog-") as raw:
        tmp=Path(raw);src=tmp/"java";src.mkdir()
        pkg="package org.telegram.messenger;\nimport java.util.*;\nimport org.telegram.tlgen.*;\nimport android.os.Looper;\n"
        control=actual_block.replace("() -> !filterOrder || sortingDialogFilter == filter))", "() -> !filterOrder || sortingDialogFilter == filter, JavaDialogSortControl::project))")
        assert control!=actual_block
        for name,block,wrapper in (
            ("LegacyMessagesController",base_block,"if(filter)Collections.sort(dialogs,dialogDateComparator);else sortDialogsList(dialogs);"),
            ("MessagesController",actual_block,"sortDialogsOnOwner(dialogs,filter);"),
            ("ControlMessagesController",control,"sortDialogsOnOwner(dialogs,filter);")):
            (src/(name+".java")).write_text(pkg+f"class {name} {{\nprivate final MediaDataController media;\n"+
                f"{name}(MediaDataController m,DialogFilter f){{media=m;sortingDialogFilter=f;}}\n"+
                "MediaDataController getMediaDataController(){return media;}\n"+block+
                f"void run(ArrayList<TLGen_Dialog> dialogs,boolean filter){{{wrapper}}}\n}}\n")
        (src/"DialogObject.java").write_text(pkg+"class DialogObject{\n"+date+"\n}\n")
        (src/"MediaDataController.java").write_text(pkg+"""
class MediaDataController {
    long reads;
    private final LongSparseArray<LongSparseArray<TLGen_DraftMessage>> drafts=new LongSparseArray<>();
    void putDraft(long id,long thread,TLGen_DraftMessage draft){
        var threads=drafts.get(id);
        if(threads==null){threads=new LongSparseArray<>();drafts.put(id,threads);}
        threads.put(thread,draft);
    }
"""+get_draft+"\n}\n")
        (src/"LongSparseArray.java").write_text(pkg+"""
// Synthetic primitive sorted-array fixture approximates AndroidX lookups.
// Exact getDraft method above, not a claim of real AndroidX/Android timing.
final class LongSparseArray<T> {
    long[] keys=new long[8];Object[] values=new Object[8];int size;
    @SuppressWarnings("unchecked") T get(long key){int i=Arrays.binarySearch(keys,0,size,key);return i<0?null:(T)values[i];}
    void put(long key,T value){
        int i=Arrays.binarySearch(keys,0,size,key);
        if(i>=0){values[i]=value;return;}
        i=-i-1;
        if(size==keys.length){keys=Arrays.copyOf(keys,size*2);values=Arrays.copyOf(values,size*2);}
        System.arraycopy(keys,i,keys,i+1,size-i);System.arraycopy(values,i,values,i+1,size-i);
        keys[i]=key;values[i]=value;size++;
    }
}
""")
        (src/"DialogFilter.java").write_text(pkg+"class DialogFilter {org.telegram.messenger.support.LongSparseIntArray pinnedDialogs=new org.telegram.messenger.support.LongSparseIntArray();}")
        (src/"TLGen_Dialog.java").write_text("package org.telegram.tlgen;public class TLGen_Dialog {public long id,last_message_date;public int pinnedNum;public boolean pinned;}")
        (src/"TLGen_Dialog_dialogFolder.java").write_text("package org.telegram.tlgen;public class TLGen_Dialog_dialogFolder extends TLGen_Dialog {}")
        (src/"TLGen_DraftMessage.java").write_text("package org.telegram.tlgen;public class TLGen_DraftMessage {public long date;}")
        (src/"Looper.java").write_text("package android.os;public class Looper {private final Thread thread=Thread.currentThread();private static final Looper MAIN=new Looper();public static Looper getMainLooper(){return MAIN;} public Thread getThread(){return thread;}}")
        for name in ("LongSparseIntArray.java","ArrayUtils.java"):
            (src/name).write_text(git(PREFIX+"support/"+name))
        shutil.copy(app/"DialogSortRustBridge.java",src);shutil.copy(HERE/"JavaDialogSortControl.java",src);shutil.copy(HERE/"DialogSortBridgeTest.java",src)
        for enabled in ("true","false"):
            out=tmp/("classes-"+enabled);out.mkdir()
            (src/"BuildConfig.java").write_text(pkg+"class BuildConfig{static final boolean YUMI_CORE_QA_EXPERIMENT="+enabled+";}")
            run([javac,"-source","17","-target","17","-cp",str(api36),"-d",str(out),*map(str,src.glob("*.java"))])
        print("API36 scoped exact Java comparator/owner source-target17 PASS",flush=True)
        c=native/"yumi-core/bridge/yumi_dialog_sort_jni.c"
        common=["cc","-O2","-Wall","-Wextra","-Werror","-shared","-fPIC","-I",str(headers),"-I",str(headers/"linux"),str(c)]
        for mode in ("present","absent","mismatch","no-capability"):
            so=tmp/(mode+".so")
            if mode=="absent":run([*common,"-o",str(so)]);continue
            rs=tmp/(mode+".rs");archive=tmp/(mode+".a")
            abi=2 if mode=="mismatch" else 1
            sources=f'#[path="{native/"yumi-core/src/dialog_sort.rs"}"] pub mod dialog_sort;\nextern crate self as yumi_core;\n'
            if mode!="no-capability":sources+=f'#[path="{native/"rust-bundle/src/dialog_sort_bridge.rs"}"] mod dialog_sort_bridge;\n'
            sources+=f'#[unsafe(no_mangle)]pub extern "C" fn yumi_core_abi_version()->u32{{{abi}}}\n'
            rs.write_text(sources)
            run(["rustc","--edition=2024","-O","-C","panic=abort","--crate-type","staticlib",str(rs),"-o",str(archive)],env=env)
            run([*common,"-Wl,--whole-archive",str(archive),"-Wl,--no-whole-archive","-ldl","-lm","-lpthread","-o",str(so)])
        count=os.environ.get("R5_DIALOG_CASES","150")
        for mode in ("present","absent","mismatch","no-capability"):
            args=["java","-Xms128m","-Xmx256m","-XX:+UseSerialGC","-cp",str(tmp/"classes-true"),"org.telegram.messenger.DialogSortBridgeTest",str(tmp/(mode+".so")),mode,count]
            if mode=="present" and os.environ.get("R5_DIALOG_BENCHMARK")=="1":args.append("benchmark")
            run(args)
        run(["java","-Xms128m","-Xmx256m","-XX:+UseSerialGC","-cp",str(tmp/"classes-false"),"org.telegram.messenger.DialogSortBridgeTest",str(tmp/"present.so"),"present",count])
        print("Exact original comparator block SHA256",hashlib.sha256(base_block.encode()).hexdigest())
if __name__=="__main__":main()
