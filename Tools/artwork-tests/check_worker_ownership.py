from pathlib import Path
import subprocess, tempfile
src = (Path(__file__).resolve().parents[2] / 'TMessagesProj/src/main/java/org/telegram/ui/music/ArtworkManager.java').read_text()
block = 'final Bitmap safeCopy;' + src.split('final Bitmap safeCopy;',1)[1].split('            });\n        }\n\n        if (customStamp',1)[0]
copy = 'private static Bitmap copyForPalette(' + src.split('private static Bitmap copyForPalette(',1)[1].split('    private static String cachePrefix(',1)[0]
harness = r'''
import java.util.HashMap;
import java.util.concurrent.RejectedExecutionException;
public class ArtworkWorkerOwnershipCheck {
 static final class Bitmap {
  enum Config {ARGB_8888} static int mode; static Bitmap owned;
  final int size; int recycled; Bitmap(int s){size=s;}
  static Bitmap createScaledBitmap(Bitmap b,int w,int h,boolean f){
   if(mode==1)throw new IllegalStateException("scale");
   return b.size==64?b:(owned=new Bitmap(64));
  }
  Bitmap copy(Config c,boolean m){return mode==2?this:mode==3?null:(owned=new Bitmap(64));}
  boolean isRecycled(){return recycled!=0;} void recycle(){recycled++;}
 }
 static final class Song {boolean fail; String getMusicTitle(){if(fail)throw new IllegalStateException("title");return "song";}}
 static final class Queue {int mode; Runnable job; void execute(Runnable r){if(mode==1)throw new RejectedExecutionException();if(mode==2)throw new AssertionError("submit");job=r;}}
 static final Queue WORKER=new Queue(); static final HashMap<String,ArtworkPalette> PALETTE_CACHE=new HashMap<>();
 static final class ArtworkPalette {static boolean fail;static Bitmap received;static ArtworkPalette fromBitmap(Bitmap b,String t){received=b;if(fail)throw new IllegalStateException("pal");return new ArtworkPalette();}}
 static final class View {Object tag;Object getTag(){return tag;}}
 interface Callback {void ready(ArtworkPalette p);}
 static final class AndroidUtilities {static Runnable ui;static void runOnUIThread(Runnable r){ui=r;}}
 static final View view=new View();static final Song song=new Song();static Object token;static int callbacks, checks;
 static void check(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static void reset(){Bitmap.mode=0;Bitmap.owned=null;WORKER.mode=0;WORKER.job=null;PALETTE_CACHE.clear();ArtworkPalette.fail=false;ArtworkPalette.received=null;AndroidUtilities.ui=null;song.fail=false;token=new Object();view.tag=token;callbacks=0;}
 static void enqueue(Bitmap bitmap){ final String cacheKey="key"; final Object token=view.tag; final Callback callback=p->callbacks++; BLOCK }
 COPY
 public static void main(String[] a)throws Exception{
  reset();Bitmap original=new Bitmap(1024);enqueue(original);Bitmap owned=Bitmap.owned;
  check(WORKER.job!=null&&owned!=null&&owned!=original,"queued distinct owner");
  int captures=0;for(var field:WORKER.job.getClass().getDeclaredFields()){if(field.getType()==Bitmap.class){field.setAccessible(true);captures++;check(field.get(WORKER.job)==owned,"borrowed original captured in worker");}}
  check(captures==1,"one owned bitmap field");WORKER.job.run();check(ArtworkPalette.received==owned&&owned.recycled==1&&original.recycled==0,"successful work releases only owner");AndroidUtilities.ui.run();check(callbacks==1,"current UI delivery");
  reset();original=new Bitmap(64);enqueue(original);owned=Bitmap.owned;check(owned!=original&&WORKER.job!=null,"same-size scales via distinct copy");view.tag=new Object();WORKER.job.run();AndroidUtilities.ui.run();check(callbacks==0&&owned.recycled==1&&original.recycled==0,"stale UI retired, owner freed");
  reset();original=new Bitmap(64);Bitmap.mode=2;enqueue(original);check(WORKER.job==null&&original.recycled==0,"alias refused");
  reset();original=new Bitmap(64);Bitmap.mode=3;enqueue(original);check(WORKER.job==null&&original.recycled==0,"null copy refused");
  reset();original=new Bitmap(1024);Bitmap.mode=1;enqueue(original);check(WORKER.job==null&&original.recycled==0,"scale failure");
  reset();original=new Bitmap(1024);WORKER.mode=1;enqueue(original);check(WORKER.job==null&&Bitmap.owned.recycled==1&&original.recycled==0,"rejected submission releases owner");
  reset();original=new Bitmap(1024);WORKER.mode=2;boolean threw=false;try{enqueue(original);}catch(AssertionError e){threw=true;}check(threw&&Bitmap.owned.recycled==1&&original.recycled==0,"submit error releases owner");
  reset();original=new Bitmap(1024);song.fail=true;threw=false;try{enqueue(original);}catch(IllegalStateException e){threw=true;}check(threw&&Bitmap.owned.recycled==1&&original.recycled==0,"pre-enqueue exception releases owner");
  reset();original=new Bitmap(1024);enqueue(original);ArtworkPalette.fail=true;threw=false;try{WORKER.job.run();}catch(IllegalStateException e){threw=true;}check(threw&&Bitmap.owned.recycled==1&&original.recycled==0,"worker exception releases owner");
  System.out.println("ArtworkWorkerOwnershipCheck: "+checks+" passed");
 }
}
'''
with tempfile.TemporaryDirectory() as d:
    p = Path(d) / 'ArtworkWorkerOwnershipCheck.java'
    p.write_text(harness.replace('BLOCK',block).replace('COPY',copy))
    subprocess.run(['java',str(p)],check=True)
