"""Deterministic test of production load/invalidate/publish methods with a
simulated blocking disk/lookup read. No Android/network/real lyrics."""
from pathlib import Path
import re, subprocess, sys, tempfile

base = Path(__file__).resolve().parents[2] / "TMessagesProj/src/main/java/org/telegram/ui/music"
source = Path(sys.argv[1] if len(sys.argv)>1 else base/"LyricsRepository.java").read_text()
helper_src = Path(sys.argv[2] if len(sys.argv)>2 else base/"LyricsNegativeCache.java").read_text()
def method(signature):
    start=source.index(signature)
    pos=source.index('{', start)
    depth=0
    for end in range(pos,len(source)):
        c=source[end]
        if c=='{': depth+=1
        if c=='}':
            depth-=1
            if depth==0: return source[start:end+1]
    raise ValueError(signature)
def decl(regex):
    match=re.search(regex,source)
    return match.group() if match else ''
fields='\n'.join(filter(None, [
    decl(r'private static final long NEGATIVE_CACHE_TTL_MS = [^;]*;'),
    decl(r'private static final LruCache<String, LyricsData> MEMORY_CACHE = [^;]*;'),
    decl(r'private static final Object CACHE_LOCK = [^;]*;'),
    decl(r'private static long cacheEpoch;'),
    decl(r'private static final LyricsNegativeCache NEGATIVE_CACHE = [^;]*;'),
    decl(r'private Future<\?> pending;'),
    decl(r'private int generation;'),
    decl(r'private volatile Call activeCall;'),
]))
resolve=method('private LyricsData resolve(')
tail=resolve[resolve.index('        LyricsData data = new LyricsData('):]
header=resolve[:resolve.index('{')+1]
negative=resolve[resolve.index('} else if (System.currentTimeMillis() >= retryAt) {')+2:]
negative=negative[negative.index('{')+1:]
depth=1
for end,c in enumerate(negative):
    if c=='{': depth+=1
    if c=='}':
        depth-=1
        if depth==0: break
negative=negative[:end]
helper='\n'.join(line for line in helper_src.splitlines() if not line.startswith(('package ', 'import ')))
program=r'''
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
public class LyricsImportCacheProbe {
    static final ExecutorService NETWORK = Executors.newFixedThreadPool(2);
    static class TextUtils {
        static boolean isEmpty(String s) { return s==null||s.isEmpty(); }
    }
    static class SystemClock { static long elapsedRealtime(){ return 100; } }
    static class MusicLibraryController {
        int account; long user;
        MusicLibraryController(int account,long user){this.account=account;this.user=user;}
        static String key(MessageObject m){ return m.id; }
    }
    static class MessageObject {
        final String id;
        volatile String local = "initial";
        volatile boolean missing;
        volatile Block next;
        MessageObject(String id){ this.id=id; }
        Object getDocument(){return this;}
    }
    static class Call { void cancel(){} }
    static class AndroidUtilities {
        static final BlockingQueue<Runnable> ui = new LinkedBlockingQueue<>();
        static void runOnUIThread(Runnable callback){ ui.add(callback); }
    }
    static class LrcParser { static class Line {} }
    static class Block {
        final CountDownLatch read=new CountDownLatch(1), release=new CountDownLatch(1), finished=new CountDownLatch(1);
        void awaitRelease() {
            read.countDown();
            boolean interrupted=false;
            for(;;) {
                try { release.await(); break; }
                catch(InterruptedException e) { interrupted=true; }
            }
            if(interrupted) Thread.currentThread().interrupt();
        }
    }
    static class LruCache<K,V> {
        final int size; final LinkedHashMap<K,V> map = new LinkedHashMap<>(16,.75f,true);
        LruCache(int size){this.size=size;}
        synchronized V get(K k){return map.get(k);}
        synchronized void remove(K k){map.remove(k);}
        synchronized void put(K k,V v){map.put(k,v);if(map.size()>size)map.remove(map.keySet().iterator().next());}
    }
    static class Repo {
        FIELDS
        interface Callback { void show(ArrayList<LrcParser.Line> lines, String plain, boolean instrumental); }
        DATA
        KEY
        INVALIDATE
        CANCEL
        LOAD
        RESOLVE_HEADER
            String key=cacheKey(lib,m);
            ArrayList<LrcParser.Line> lines=new ArrayList<>();
            // Simulate the production resolve() reading the old file/data
            // before import commits, and returning after invalidation.
            String plain=m.local;
            boolean missing=m.missing;
            boolean instrumental=false;
            Block gate=m.next;
            if(gate!=null) {
                m.next=null;
                gate.awaitRelease();
            }
            try {
                if(missing) {
                    plain="";
                    NEGATIVE
                }
                TAIL
            } finally { if(gate!=null) gate.finished.countDown(); }
        }
    }
    static int checks, failures;
    static void check(boolean ok,String msg){checks++;if(!ok){failures++;System.out.println("FAIL: "+msg);}else System.out.println("PASS: "+msg);}
    static void waitFor(CountDownLatch latch) throws Exception {
        if(!latch.await(5, TimeUnit.SECONDS)) throw new AssertionError("fixture timeout");
    }
    static Runnable nextUi() throws Exception {
        Runnable r=AndroidUtilities.ui.poll(5,TimeUnit.SECONDS);
        if(r==null) throw new AssertionError("callback timeout");
        return r;
    }
    static void setCallback(Repo repo,MusicLibraryController lib, MessageObject m, AtomicReference<String> out) {
        repo.load(lib,m,null,null,(l,p,i)->out.set(p));
    }
    static void checkLoaded(Repo repo,MusicLibraryController lib,MessageObject track,String expected,String msg)throws Exception{
        AtomicReference<String> out=new AtomicReference<>();
        setCallback(repo,lib,track,out);
        if(out.get()==null) nextUi().run();
        check(expected.equals(out.get()),msg+" expected "+expected+" got "+out.get());
    }
    static void scenarioBeforeRebind()throws Exception {
        MusicLibraryController lib=new MusicLibraryController(0,100);
        MessageObject track=new MessageObject("before-rebind");
        Repo repo=new Repo(); AtomicReference<String> out=new AtomicReference<>();
        Block old=new Block();track.next=old;
        setCallback(repo,lib,track,out);waitFor(old.read);
        track.local="imported";Repo.invalidateCache(lib,track);
        old.release.countDown();waitFor(old.finished);Runnable stale=nextUi();
        checkLoaded(repo,lib,track,"imported","old worker cannot reinsert old lyrics before rebind");
        // Previous UI callback can arrive late; generation must reject it.
        stale.run();check(out.get()==null,"retired callback rejected");
        checkLoaded(repo,lib,track,"imported","fresh result remains cached");
    }
    static void scenarioAfterRebind()throws Exception {
        MusicLibraryController lib=new MusicLibraryController(0,100);
        MessageObject track=new MessageObject("after-rebind");
        Repo oldRepo=new Repo(), freshRepo=new Repo();
        AtomicReference<String> out=new AtomicReference<>();
        Block old=new Block();track.next=old;
        setCallback(oldRepo,lib,track,out);waitFor(old.read);
        track.local="new import";Repo.invalidateCache(lib,track);
        checkLoaded(freshRepo,lib,track,"new import","fresh worker resolves imported data");
        old.release.countDown();waitFor(old.finished);nextUi().run();
        checkLoaded(freshRepo,lib,track,"new import","old worker cannot overwrite a newer cache entry");
    }
    static void scenarioCancelledDuringRebind()throws Exception {
        MusicLibraryController lib=new MusicLibraryController(0,100);
        MessageObject track=new MessageObject("cancelled");
        Repo repo=new Repo(); AtomicReference<String> out=new AtomicReference<>();
        Block old=new Block();track.next=old;
        setCallback(repo,lib,track,out);waitFor(old.read);
        track.local="fresh import";Repo.invalidateCache(lib,track);
        checkLoaded(repo,lib,track,"fresh import","same repository rebind after import");
        old.release.countDown();waitFor(old.finished);nextUi().run();
        check(out.get()==null,"cancelled worker cannot invoke current UI");
        checkLoaded(repo,lib,track,"fresh import","cancelled worker cannot overwrite rebind result");
    }
    static void scenarioNegative()throws Exception {
        MusicLibraryController lib=new MusicLibraryController(1,101);
        MessageObject track=new MessageObject("negative");
        Repo repo=new Repo();track.missing=true;
        Block old=new Block();track.next=old;
        setCallback(repo,lib,track,new AtomicReference<>());waitFor(old.read);
        track.missing=false;track.local="new";Repo.invalidateCache(lib,track);
        old.release.countDown();waitFor(old.finished);nextUi().run();
        check(!Repo.NEGATIVE_CACHE.isLive(Repo.cacheKey(lib,track),100),"old unsuccessful lookup cannot restore invalidated cache miss");
        checkLoaded(repo,lib,track,"new","new local lyrics after old no-result");
    }
    static void scenarioIsolation()throws Exception {
        Repo repo=new Repo();
        MusicLibraryController alpha=new MusicLibraryController(0,100),beta=new MusicLibraryController(1,101);
        MessageObject a=new MessageObject("same"),b=new MessageObject("same");a.local="alpha";b.local="beta";
        checkLoaded(repo,alpha,a,"alpha","initial owner A");
        checkLoaded(repo,beta,b,"beta","initial owner B");
        Repo.invalidateCache(alpha,a);a.local="fresh alpha";
        checkLoaded(repo,alpha,a,"fresh alpha","new owner A content");
        b.local="changed source behind cache";
        checkLoaded(repo,beta,b,"beta","unrelated owner B cached data remains");
    }
    public static void main(String[] args)throws Exception{
        try {
            scenarioBeforeRebind();scenarioAfterRebind();scenarioCancelledDuringRebind();scenarioNegative();scenarioIsolation();
            System.out.println((checks-failures)+"/"+checks+" passed");
            if(failures>0) System.exit(1);
        } finally { NETWORK.shutdownNow(); }
    }
}
HELPER
'''
# Replace longest named placeholders first, including the resolve() method's closing brace.
tail=tail.rsplit('}',1)[0]
repls={
    "RESOLVE_HEADER":header,"NEGATIVE":negative,"FIELDS":fields,
    "DATA":method('private static final class LyricsData'),'KEY':method('private static String cacheKey'),
    'INVALIDATE':method('static void invalidateCache'),'CANCEL':method('void cancel'),
    'LOAD':method('void load'),'TAIL':tail,'HELPER':helper,
}
for k,v in repls.items():
    program=re.sub(r'^\s*'+k+r'$',lambda m:v,program, flags=re.M)
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'LyricsImportCacheProbe.java'; f.write_text(program)
    result=subprocess.run(['java',str(f)])
    raise SystemExit(result.returncode)
