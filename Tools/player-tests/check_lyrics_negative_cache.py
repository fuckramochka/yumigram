from pathlib import Path
import subprocess,tempfile,re
base=Path(__file__).resolve().parents[2]/'TMessagesProj/src/main/java/org/telegram/ui/music'
source=(base/'LyricsRepository.java').read_text()
helper=(base/'LyricsNegativeCache.java').read_text().replace('package org.telegram.ui.music;\n','').replace('import java.util.LinkedHashMap;\n','').replace('import java.util.Iterator;\n','')
decl=re.search(r'private static final .* NEGATIVE_CACHE =.*;',source).group()
ttl=re.search(r'private static final long NEGATIVE_CACHE_TTL_MS =.*;',source).group()
read=re.search(r'boolean skipNetwork =.*;',source).group()
write=re.search(r'NEGATIVE_CACHE.remember\(key,.*?\);',source).group()
program=r'''
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.concurrent.atomic.AtomicReference;
public class LyricsNegativeCacheProbe {
 static class SystemClock {static volatile long now;static long elapsedRealtime(){return now;}}
 DECL
 TTL
 static boolean live(String key){ READ return skipNetwork; }
 static void remember(String key){ WRITE }
 static void remove(String key){NEGATIVE_CACHE.remove(key);}
 static int count(){return NEGATIVE_CACHE.size();}
 static int checks;
 static void check(boolean v,String m){checks++;if(!v)throw new AssertionError(m+" count="+count());}
 public static void main(String[] args)throws Exception {
  long ttl=NEGATIVE_CACHE_TTL_MS;
  for(int i=0;i<4096;i++){SystemClock.now=i*(ttl+1);remember("expired-"+i);}
  System.out.println("Distinct expiry stream retained entries: "+count());
  check(count()==1,"expired entries retained indefinitely");
  String last="expired-4095";check(live(last),"latest miss live");SystemClock.now+=ttl-1;check(live(last),"TTL final millisecond live");SystemClock.now++;check(!live(last)&&count()==0,"expired entries removed at exact TTL boundary");
  remember("a_01_song");remember("b_02_song");SystemClock.now+=10;remember("a_01_song");remove("b_02_song");check(live("a_01_song")&&!live("b_02_song"),"exact-key and account isolation");SystemClock.now+=ttl-1;check(live("a_01_song"),"refresh extends TTL");SystemClock.now++;check(!live("a_01_song"),"refresh expires");
  for(int i=0;i<256;i++)remember("burst-"+i);check(count()==256&&live("burst-0"),"fills bounded LRU capacity");remember("burst-overflow");check(count()==256&&live("burst-overflow")&&live("burst-0")&&!live("burst-1"),"deterministic least-recent eviction and access-order retention");
  SystemClock.now+=ttl;remember("new-live");check(count()==1&&live("new-live"),"new insert prunes all expirations before capacity eviction");
  AtomicReference<Throwable> error=new AtomicReference<>();Thread[] threads=new Thread[4];
  for(int t=0;t<threads.length;t++){final int id=t;threads[t]=new Thread(()->{try{for(int i=0;i<1000;i++){String k=id+"_"+i;remember(k);live(k);if(i%2==0)remove(k);}}catch(Throwable e){error.compareAndSet(null,e);}});threads[t].start();}
  for(Thread t:threads)t.join();check(error.get()==null&&count()<=256,"concurrent record/read/invalidate bounded without races");
  System.out.println("LyricsNegativeCacheProbe: "+checks+" passed");
 }
}
HELPER
'''
program=program.replace('DECL',decl).replace('TTL\n',ttl+'\n').replace('READ',read).replace('WRITE',write).replace('HELPER',helper)
with tempfile.TemporaryDirectory() as d:
    p=Path(d)/'LyricsNegativeCacheProbe.java';p.write_text(program);subprocess.run(['java',str(p)],check=True)
