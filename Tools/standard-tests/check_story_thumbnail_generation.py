#!/usr/bin/env python3
"""Exact Cell queue/callback/cache methods with fake bitmap identities and queues; no real media."""
from pathlib import Path
import sys, subprocess, tempfile
rel=Path('TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder/GalleryListView.java');root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
s=(root/rel).read_text()
def method(t,sig):
 i=t.index(sig);j=t.index('{',i)+1;n=1
 while n:n+=(t[j]=='{')-(t[j]=='}');j+=1
 return t[i:j]
def cut(t,a,b):
 i=t.index(a);return t[i:t.index(b,i)]
new=cut(s,'        private Runnable loadingBitmap;','        private void updateMatrix()')
old=new
# O9 additionally guards stale work inside the decoder and worker post path.
# Keep `new` as the exact current loader; invert these two local changes only
# for the historical pre-O7 reference loader used to reproduce the original bug.
old=old.replace('        // Workers read the UI-owned generation at safe decoder boundaries.\n        private volatile long bitmapLoadGeneration;', '        private long bitmapLoadGeneration;')
old=old.replace('                Pair<Bitmap, int[]> result = getThumbnail(entry, generation);\n                if (result == null || generation != bitmapLoadGeneration) {\n                    return;\n                }','                Pair<Bitmap, int[]> result = getThumbnail(entry);')
replacements=[('''        private long bitmapLoadGeneration;
        // currentKey is a requested key, not proof that this cell owns a cache retain.
        private String retainedBitmapKey;

        private void releaseRetainedBitmap() {
            final String key = retainedBitmapKey;
            retainedBitmapKey = null;
            bitmap = null;
            if (key != null) {
                releaseBitmap(key);
            }
        }

        private long cancelBitmapLoad() {
            final long generation = ++bitmapLoadGeneration;
            if (loadingBitmap != null) {
                getQueue().cancelRunnable(loadingBitmap);
                loadingBitmap = null;
            }
            return generation;
        }
''',''),('''                cancelBitmapLoad();
                releaseRetainedBitmap();
                currentKey = null;''','''                releaseBitmap(currentKey);
                currentKey = null;
                bitmap = null;'''),('''            if (currentKey != null) {
                releaseRetainedBitmap();
                invalidate();
            }''','''            if (currentKey != null) {
                bitmap = null;
                releaseBitmap(currentKey);
                invalidate();
            }'''),('''            if ((bitmap = getBitmap(key)) != null) {
                retainedBitmapKey = key;
                invalidate();''','''            if ((bitmap = getBitmap(key)) != null) {
                invalidate();'''),('''            // Cancel obsolete work before either cache-hit or decode paths.
            final long generation = cancelBitmapLoad();
''',''),('''            getQueue().postRunnable(loadingBitmap = () -> {
                Pair<Bitmap, int[]> result = getThumbnail(entry);
                AndroidUtilities.runOnUIThread(() -> afterLoad(generation, key, result.first, result.second));
            });''','''            if (loadingBitmap != null) {
                getQueue().cancelRunnable(loadingBitmap);
                loadingBitmap = null;
            }
            getQueue().postRunnable(loadingBitmap = () -> {
                Pair<Bitmap, int[]> result = getThumbnail(entry);
                AndroidUtilities.runOnUIThread(() -> afterLoad(key, result.first, result.second));
            });'''),('''        private void afterLoad(long generation, String key, Bitmap bitmap, int[] colors) {
            // The same key may have been selected again while a prior decode
            // was running. Only the current request may retain a cache entry.
            if (generation != bitmapLoadGeneration || loadingBitmap == null || !TextUtils.equals(key, currentKey)) {
                return;
            }
            loadingBitmap = null;
            if (bitmap == null) {
                return;
            }
            putBitmap(key, bitmap);''','''        private void afterLoad(String key, Bitmap bitmap, int[] colors) {
            if (bitmap == null) {
                return;
            }
            putBitmap(key, bitmap);
            if (!TextUtils.equals(key, currentKey)) {
                releaseBitmap(key);
                return;
            }'''),('''            retainedBitmapKey = key;
            this.bitmap = bitmap;''','''            this.bitmap = bitmap;''')]
for a,b in replacements:assert old.count(a)==1,a;old=old.replace(a,b)
if len(sys.argv)>2:
 orig=(Path(sys.argv[2])/rel).read_text();assert old==cut(orig,'        private Runnable loadingBitmap;','        private void updateMatrix()'),'inverse changed unrelated loader source'
 # Later O8/O9 decode changes have their own full-source inverse fixtures.
 assert old==cut(orig,'        private Runnable loadingBitmap;','        private void updateMatrix()')
 for marker in ['private static Bitmap getBitmap(', 'private static void releaseBitmap(', 'private static void putBitmap(', 'private void releaseAllBitmaps(', 'private DispatchQueue getQueue(', 'protected void onDetachedFromWindow()']:
    # releaseAllBitmaps is static; the separate check below covers its entire block.
    if marker in orig:assert method(s,marker)==method(orig,marker)
 assert cut(s,'        private static final HashMap<String, Integer> bitmapsUseCounts','        private DispatchQueue getQueue()')==cut(orig,'        private static final HashMap<String, Integer> bitmapsUseCounts','        private DispatchQueue getQueue()')
assert 'AndroidUtilities.runOnUIThread(unload, 250);' in s and 'AndroidUtilities.cancelRunOnUIThread(unload);' in s
assert new.index('generation != bitmapLoadGeneration')<new.index('putBitmap(key, bitmap);')
assert new.index('final long generation = cancelBitmapLoad();',new.index('private void loadBitmap('))<new.index('getBitmap(key)')
cache=cut(s,'        private static final HashMap<String, Integer> bitmapsUseCounts','        public static void cleanupQueues()')
key=method(s,'private String key(MediaController.PhotoEntry photoEntry)')
# Callback can never touch a real Bitmap or decoder. The fake queue deliberately
# separates decode start/finish from UI callback admission; cancel removes only queued work.
h=r'''
import java.util.*;
class Check {
 static long checks; static int nextId,decodes,invalidates; static boolean failDecode; static final ArrayList<Bitmap> decoded=new ArrayList<>();
 static class Bitmap{final int id=++nextId;boolean recycled;boolean isRecycled(){return recycled;}void recycle(){recycled=true;}}
 static class LruCache<K,V>{final int capacity;final LinkedHashMap<K,V> map=new LinkedHashMap<>(16,.75f,true);LruCache(int capacity){this.capacity=capacity;}protected void entryRemoved(boolean evicted,K key,V old,V next){}V get(K key){return map.get(key);}void put(K k,V v){V old=map.put(k,v);if(old!=null)entryRemoved(false,k,old,v);while(map.size()>capacity){Map.Entry<K,V> e=map.entrySet().iterator().next();K x=e.getKey();V y=e.getValue();map.remove(x);entryRemoved(true,x,y,null);}}void evictAll(){while(!map.isEmpty()){K k=map.keySet().iterator().next();V v=map.remove(k);entryRemoved(true,k,v,null);}}}
 static class StoryEntry{int draftId;StoryEntry(int id){draftId=id;}}
 static class MediaController{static class PhotoEntry{String thumbPath,path;boolean isVideo;long imageId;int gradientTopColor,gradientBottomColor;boolean isLivePhoto(){return false;}}}
 static class LinearGradient{LinearGradient(int a,int b,int c,int d,int[] colors,float[] positions,Shader.TileMode m){}}
 static class Shader{enum TileMode{CLAMP}}
 static class Paint{void setShader(Object o){}}
 static class Pair<A,B>{A first;B second;Pair(A a,B b){first=a;second=b;}}
 static class TextUtils{static boolean equals(Object a,Object b){return Objects.equals(a,b);}}
 static class AndroidUtilities{static final ArrayList<Runnable> ui=new ArrayList<>();static void runOnUIThread(Runnable r){ui.add(r);}static void deliver(int index){ui.remove(index).run();}}
 static class DispatchQueue{final ArrayList<Runnable> pending=new ArrayList<>();int cancels;void cancelRunnable(Runnable r){cancels++;pending.remove(r);}void postRunnable(Runnable r){pending.add(r);}void decode(){pending.remove(0).run();}}
 static class Base{String currentKey;Bitmap bitmap;Object gradient;Paint gradientPaint=new Paint();DispatchQueue queue=new DispatchQueue();DispatchQueue getQueue(){return queue;}void invalidate(){invalidates++;}void updateMatrix(){}Pair<Bitmap,int[]> getThumbnail(Object entry){decodes++;if(failDecode){failDecode=false;return new Pair<>(null,null);}Bitmap b=new Bitmap();decoded.add(b);return new Pair<>(b,null);}
 Pair<Bitmap,int[]> getThumbnail(Object entry,long generation){return getThumbnail(entry);}
 CACHE
 KEY
 void bind(Object o){throw new AssertionError();}boolean loading(){throw new AssertionError();}
 }
 static class OldCell extends Base{OLD void bind(Object o){loadBitmap(o);}boolean loading(){return loadingBitmap!=null;}}
 static class NewCell extends Base{NEW void bind(Object o){loadBitmap(o);}boolean loading(){return loadingBitmap!=null;}}
 static void yes(boolean c,String m){checks++;if(!c)throw new AssertionError(m);}
 static void reset(){Base.releaseAllBitmaps();AndroidUtilities.ui.clear();decoded.clear();nextId=decodes=invalidates=0;failDecode=false;}
 static void seed(int id){Base.bitmapsCache.put("d"+id,new Bitmap());}
 static int refs(int id){return Base.bitmapsUseCounts.getOrDefault("d"+id,0);}
 static void aba(boolean candidate,boolean reverse){reset();Base c=candidate?new NewCell():new OldCell();seed(2);StoryEntry a=new StoryEntry(1),b=new StoryEntry(2);c.bind(a);c.queue.decode();Bitmap a1=decoded.get(0);c.bind(b);c.bind(a);c.queue.decode();Bitmap a2=decoded.get(1);if(reverse){AndroidUtilities.deliver(1);AndroidUtilities.deliver(0);}else{AndroidUtilities.deliver(0);AndroidUtilities.deliver(0);}int n=refs(1);yes(n==(candidate?1:2),"same-key duplicate retains "+candidate+" "+reverse+" "+n);if(candidate){yes(c.bitmap==a2,"only latest generation accepted");yes(!a1.recycled,"stale result not manually recycled");yes(!c.loading(),"completed owner clears closure");}c.bind(null);yes(refs(1)==(candidate?0:1),"unload leaks old duplicate count only");}
 static void cancelled(){reset();NewCell c=new NewCell();seed(2);c.bind(new StoryEntry(1));yes(c.queue.pending.size()==1,"queued");c.bind(new StoryEntry(2));yes(c.queue.pending.isEmpty(),"cached changed key cancels pending old decode");yes(!c.loading(),"cached path clears old closure");c.bind(new StoryEntry(3));c.bind(null);yes(c.queue.pending.isEmpty()&&!c.loading()&&decodes==0,"null unload cancels decode before worker");}
 static void staleCache(){reset();NewCell c=new NewCell();for(int i=2;i<=46;i++)seed(i);c.bind(new StoryEntry(1));c.queue.decode();Bitmap stale=decoded.get(0);c.bind(null);AndroidUtilities.deliver(0);yes(!Base.bitmapsCache.map.containsKey("d1")&&Base.bitmapsCache.map.size()==45,"stale does not displace LRU");yes(!stale.recycled&&refs(1)==0,"stale result unretained, not manually recycled");reset();OldCell old=new OldCell();for(int i=2;i<=46;i++)seed(i);old.bind(new StoryEntry(1));old.queue.decode();old.bind(null);AndroidUtilities.deliver(0);yes(Base.bitmapsCache.map.containsKey("d1")&&!Base.bitmapsCache.map.containsKey("d2"),"old callback admits stale bitmap and evicts useful cache entry");}
 static void sameKeyAndFailure(){reset();NewCell c=new NewCell();StoryEntry a=new StoryEntry(1);c.bind(a);c.bind(new StoryEntry(1));yes(c.queue.pending.size()==1&&c.queue.cancels==0,"same-key no duplicate/cancel");c.queue.decode();AndroidUtilities.deliver(0);Bitmap b=c.bitmap;c.bind(a);yes(c.bitmap==b&&refs(1)==1,"same art stable no additional retain");c.bind(null);yes(refs(1)==0,"release once");c.bind(new StoryEntry(3));failDecode=true;c.queue.decode();AndroidUtilities.deliver(0);yes(!c.loading()&&c.bitmap==null&&refs(3)==0,"null decode clears only matching job, no retain");}
 static void sibling(){reset();OldCell oa=new OldCell(),ob=new OldCell();StoryEntry sameOld=new StoryEntry(1);oa.bind(sameOld);ob.bind(sameOld);ob.queue.decode();AndroidUtilities.deliver(0);yes(refs(1)==1,"old sibling acquired cache retain");oa.bind(null);yes(refs(1)==0&&ob.bitmap!=null,"reproduced old pending cell steals sibling retain");
 reset();NewCell a=new NewCell(),b=new NewCell();StoryEntry same=new StoryEntry(1);a.bind(same);a.queue.decode();Bitmap obsolete=decoded.get(0);b.bind(same);b.queue.decode();Bitmap latest=decoded.get(1);AndroidUtilities.deliver(1);yes(b.bitmap==latest&&refs(1)==1,"sibling accepted and retained once");a.bind(null);AndroidUtilities.deliver(0);yes(b.bitmap==latest&&Base.bitmapsCache.get("d1")==latest&&refs(1)==1,"obsolete cell cannot replace sibling cache");yes(!obsolete.recycled&&!latest.recycled,"no stale recycle or sibling damage");a.bind(same);yes(a.bitmap==b.bitmap&&refs(1)==2,"valid sibling cache hit shares retain");a.bind(null);yes(refs(1)==1,"first release");b.bind(null);yes(refs(1)==0,"second release");}
 static void simultaneousAcceptedSiblings(){reset();NewCell a=new NewCell(),b=new NewCell();StoryEntry same=new StoryEntry(1);a.bind(same);b.bind(same);a.queue.decode();b.queue.decode();AndroidUtilities.deliver(0);AndroidUtilities.deliver(0);yes(refs(1)==2&&a.bitmap!=null&&b.bitmap!=null&&!a.bitmap.recycled&&!b.bitmap.recycled,"both accepted generation retains counted independently");a.bind(null);yes(refs(1)==1&&!b.bitmap.recycled,"first accepted cell releases only its retain");b.bind(null);yes(refs(1)==0,"second accepted cell releases only its retain");}
 static void duplicateCallback(){reset();NewCell c=new NewCell();c.bind(new StoryEntry(1));c.queue.decode();Runnable callback=AndroidUtilities.ui.remove(0);callback.run();Bitmap retained=c.bitmap;callback.run();yes(c.bitmap==retained&&refs(1)==1,"duplicate same-generation result cannot retain twice");c.bind(null);yes(refs(1)==0,"duplicate release remains exact");}
 static void staleClearsOnlyOwner(){reset();NewCell a=new NewCell();a.bind(new StoryEntry(1));a.queue.decode();a.bind(new StoryEntry(2));yes(a.loading(),"new work queued");AndroidUtilities.deliver(0);yes(a.loading(),"old callback cannot clear current loading runnable");a.bind(null);yes(a.queue.pending.isEmpty(),"current still cancellable");}
 public static void main(String[] args){for(boolean rev:new boolean[]{false,true}){aba(false,rev);aba(true,rev);}cancelled();staleCache();sameKeyAndFailure();sibling();simultaneousAcceptedSiblings();duplicateCallback();staleClearsOnlyOwner();System.out.println("PASS "+checks+" exact Cell/cache/runnable assertions; reproduced old duplicate retain, stale LRU eviction, and pending sibling undercount; candidate avoids all three");}
}
'''.replace('CACHE',cache).replace('KEY',key).replace('OLD',old).replace('NEW',new)
# Base private helpers/cache from source remain verbatim; nested subclasses need access
# in the fixture only because production Cell has all methods on the same class.
h=h.replace('private static Bitmap getBitmap(', 'static Bitmap getBitmap(').replace('private static void releaseBitmap(', 'static void releaseBitmap(').replace('private static void putBitmap(', 'static void putBitmap(').replace('private String key(', 'String key(')
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'Check.java';f.write_text(h)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
 subprocess.run(['java','-cp',t,'Check'],check=True)
