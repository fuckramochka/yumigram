"""Execute production gallery software-frame ownership under deterministic interleavings."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
src=(Path(__file__).resolve().parents[2]/"TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileGalleryBlurView.java").read_text()
def block(marker):
 start=src.index(marker);i=src.index("{",start);depth=1
 for j in range(i+1,len(src)):
  if src[j]=="{":depth+=1
  if src[j]=="}":
   depth-=1
   if depth==0:return src[start:j+1]
 raise AssertionError(marker)
markers=["private static final class SoftwareFrame","private final class BlurBatch","private void swap(",
 "private void retireInput(","private void clearSoftwareFrames(","public void destroy()","private boolean batchCurrent(",
 "private void scheduleBlur()","private SoftwareFrame acquireBlurFrame(","private void discardAcquiredFrame(","private boolean finishBlurFrame(",
 "private void doBlur(","private void finishBlurBatch(","private static boolean canCaptureSoftware(",
 "private boolean captureNextFrame()","private void drawView("]
methods="\n".join(block(m) for m in markers)
assert src.count("bitmap.recycle()")==1 and "retired && !busy && !published" in methods
assert "++frameGeneration" in block("public void destroy()") and "++frameGeneration" in block("private boolean captureNextFrame()")
assert "++frameGeneration" in block("public void onPageScrolled(")
assert "frame.published = true" in block("private boolean finishBlurFrame(")
assert "AndroidUtilities.runOnUIThread(() -> finishBlurBatch(batch" in block("private void doBlur(")
assert "synchronized (lock)" in block("public void draw(Canvas canvas")
assert "if (gallery != null) draw(" in block("protected void onDraw(")
java='''
import java.util.*;
public class GalleryOwnership {
 static class Bitmap {
   enum Config {ARGB_8888}
   final int w,h; int recycled,mutations,reads; boolean editing,nativeReading,renderOwner;
   Bitmap(int w,int h){this.w=w;this.h=h;}
   static Bitmap createBitmap(int w,int h,Config c){return new Bitmap(w,h);}
   int getWidth(){alive();return w;}int getHeight(){alive();return h;}
   boolean isRecycled(){return recycled!=0;}
   void alive(){if(isRecycled())throw new AssertionError("use of recycled bitmap");}
   void recycle(){alive();if(editing||nativeReading||renderOwner)throw new AssertionError("recycled with live reader");recycled++;}
   void eraseColor(int color){alive();if(nativeReading||renderOwner)throw new AssertionError("mutated displayed or worker bitmap");mutations++;}
 }
 static class Canvas {
   Bitmap b;boolean failSave,failRestore;Canvas(Bitmap b){this.b=b;}
   int save(){if(failSave)throw new IllegalStateException("canvas save failed");b.alive();if(b.renderOwner||b.nativeReading)throw new AssertionError("capture aliases immutable/native buffer");b.editing=true;return 1;}
   void scale(float x,float y){}void translate(float x,float y){}
   void restoreToCount(int save){b.alive();b.editing=false;if(failRestore)throw new IllegalStateException("canvas restore failed");}
 }
 static class Color {static final int TRANSPARENT=0;}
 static class Shader {Bitmap bitmap;Shader(Bitmap b){bitmap=b;}}
 static class Paint {
   Object shader;boolean failNext;
   void setShader(Object s){
     shader=s;if(s instanceof Shader v)v.bitmap.renderOwner=true;
     if(failNext&&s!=null){failNext=false;throw new IllegalStateException("failed installing shader");}
   }
 }
 static class Build {static class VERSION{static int SDK_INT=36;}static class VERSION_CODES{static int Q=29;}}
 static class RenderNode {boolean discarded;void discardDisplayList(){discarded=true;}}
 static class View {
   static final int VISIBLE=0,GONE=8;int width=600,height=400,window=VISIBLE,visibility=VISIBLE;boolean attached=true;Runnable drawHook;
   int getMeasuredWidth(){return width;}int getMeasuredHeight(){return height;}
   int getWindowVisibility(){return window;}int getVisibility(){return visibility;}boolean isAttachedToWindow(){return attached;}
   void draw(Canvas c){c.b.alive();if(drawHook!=null)drawHook.run();c.b.alive();}
 }
 static class ProfileGalleryView extends View {
   boolean zooming;View[] children={new View(),new View(),new View()};boolean isZooming(){return zooming;}
   View getItemViewAt(int index){return index>=0&&index<children.length?children[index]:null;}
   void removeOnPageChangeListener(Object listener){}
 }
 static interface IViewWithInvalidateCallback {void listenInvalidate(Runnable callback);}
 static class SizeNotifierFrameLayout {interface IViewWithInvalidateCallback extends GalleryOwnership.IViewWithInvalidateCallback {}}
 static class Utilities {
   static Runnable duringBlur;static boolean fail;
   static void stackBlurBitmap(Bitmap b,int radius){
      b.alive();if(b.editing||b.renderOwner)throw new AssertionError("worker aliases capture/display");
      b.nativeReading=true;
      try{if(duringBlur!=null){Runnable r=duringBlur;duringBlur=null;r.run();}b.alive();b.mutations++;if(fail)throw new IllegalStateException();}
      finally{b.nativeReading=false;}
   }
 }
 static class FileLog {static int errors;static void e(Throwable e){errors++;}}
 static class AndroidUtilities {static ArrayDeque<Runnable> queue=new ArrayDeque<>(); static void runOnUIThread(Runnable r){queue.add(r);}static void drain(){while(!queue.isEmpty())queue.remove().run();}}
 static class Queue {
   ArrayDeque<Runnable> tasks=new ArrayDeque<>();boolean reject;
   boolean postRunnable(Runnable r){if(reject)return false;tasks.add(r);return true;}
   void cancelRunnable(Runnable r){tasks.remove(r);}
   void runOne(){tasks.remove().run();}
 }
 Queue profileBlurQueue=new Queue();
 final Object lock=new Object();final SoftwareFrame[] nextFrame=new SoftwareFrame[3],currentFrame=new SoftwareFrame[3];
 long frameGeneration;BlurBatch activeBlur;
 boolean usingRenderNode,loopInvalidate,sizeChanged,needNewFrame;
 Paint[] paints={new Paint(),new Paint()};ProfileGalleryView view=new ProfileGalleryView();int size=96,currentPosition=0,offset=0,frameWidth,frameHeight;
 RenderNode blurNode;Object listener=new Object();Runnable invalidateTask=()->{};
 IViewWithInvalidateCallback[] listeners=new IViewWithInvalidateCallback[3];
 int invalidations;boolean shaderFailure;void postInvalidateOnAnimation(){invalidations++;}
 Shader createFrameShader(Bitmap bitmap){bitmap.alive();if(shaderFailure)throw new IllegalStateException("failed shader creation");return new Shader(bitmap);}
 void applyShader(Bitmap bitmap,int index){if(index>=2)return;paints[index].setShader(createFrameShader(bitmap));}
 METHODS
 static int checks; static void check(boolean yes,String label){checks++;if(!yes)throw new AssertionError(label);}
 void resetLoop(){loopInvalidate=false;needNewFrame=false;sizeChanged=false;}
 void bind(ProfileGalleryView gallery){destroy();view=gallery;}
 public static void main(String... args){
   var g=new GalleryOwnership();
   // One normal capture, native blur, immutable publication. Subsequent
   // resize/replacements drop displayed refs, never recycle while renderer
   // may retain an old shader.
   check(g.captureNextFrame(),"capture normal");g.resetLoop();
   var first=g.nextFrame[0];g.scheduleBlur();g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(g.currentFrame[0]==first&&first.published&&!first.busy&&!first.bitmap.isRecycled()&&g.nextFrame[0]==null,"one frame transferred immutably");
   int displayedWrites=first.bitmap.mutations;
   check(g.captureNextFrame(),"recapture");g.resetLoop();
   check(g.nextFrame[0]!=first,"fresh frame never aliases display");
   g.scheduleBlur();g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(first.bitmap.mutations==displayedWrites&&!first.bitmap.isRecycled(),"replacement does not mutate/recycle renderer reference");
   g.destroy();check(!first.bitmap.isRecycled()&&g.paints[0].shader==null&&g.currentFrame[0]==null,"destroy drops references, renderer owns old bitmap");
   // Destroy while acquired during a simulated native call: bitmap cannot
   // be recycled until native returns; no old publication or requeue.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.scheduleBlur();
   GalleryOwnership d=g;SoftwareFrame old=first;
   Utilities.duringBlur=()->{d.destroy();check(old.retired&&old.busy&&!old.bitmap.isRecycled(),"destroy defers acquired recycle");};
   g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(old.bitmap.recycled==1&&g.currentFrame[0]==null&&g.activeBlur==null&&g.profileBlurQueue.tasks.isEmpty(),"released exactly once after native");
   // Destroy before worker begins; cancel old queued token; no resurrect.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.scheduleBlur();var stale=g.activeBlur;g.destroy();
   check(first.bitmap.recycled==1&&g.profileBlurQueue.tasks.isEmpty(),"queued capture retired");
   stale.run();AndroidUtilities.drain();check(g.currentFrame[0]==null&&g.activeBlur==null,"stale token cannot resurrect");
   // Reattach same view object/new gallery while old native blur running.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.scheduleBlur();GalleryOwnership r=g;
   Utilities.duringBlur=()->{r.bind(new ProfileGalleryView());r.captureNextFrame();r.resetLoop();r.scheduleBlur();};
   g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(g.activeBlur!=null&&g.profileBlurQueue.tasks.size()==1&&first.bitmap.recycled==1,"old completion cannot cancel newer batch");
   g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(g.currentFrame[0]!=null&&g.activeBlur==null,"new batch publishes after old generation");
   // Resize/capture replacement while old frame is in native. Identity and
   // dimensions reject stale output; the newly acquired input survives.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.scheduleBlur();GalleryOwnership z=g;SoftwareFrame original=first;
   Utilities.duringBlur=()->{z.view.width=780;z.sizeChanged=true;z.captureNextFrame();z.resetLoop();check(original.busy&&!original.bitmap.isRecycled(),"resize defers native frame recycle");};
   g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(first.bitmap.recycled==1&&g.activeBlur!=null&&g.currentFrame[0]==null,"stale resize publication discarded");
   g.profileBlurQueue.runOne();AndroidUtilities.drain();check(g.currentFrame[0].bitmap.getWidth()==130,"new dimensions published");
   // Swipe reorders exact slot under a running worker; old generation cannot
   // publish into default slot zero or erase a newly captured input.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.scheduleBlur();GalleryOwnership swipe=g;
   Utilities.duringBlur=()->{synchronized(swipe.lock){++swipe.frameGeneration;}swipe.swap(0,1,1);swipe.needNewFrame=true;};
   g.profileBlurQueue.runOne();AndroidUtilities.drain();check(first.bitmap.recycled==1&&g.activeBlur!=null,"moved acquired frame retired and requeued current");
   g.resetLoop();g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(g.currentFrame[0]!=first&&g.currentFrame[1]!=first,"old moved frame not resurrected");
   // Reentrant UI draw can trigger destruction. The capture itself owns
   // its private input until Canvas.restoreToCount returns.
   g=new GalleryOwnership();GalleryOwnership ui=g;
   g.view.children[0].drawHook=()->{SoftwareFrame f=ui.nextFrame[0];ui.destroy();check(f.busy&&f.retired&&!f.bitmap.isRecycled(),"UI capture holds frame through destroy");};
   check(!g.captureNextFrame()&&g.activeBlur==null&&g.view==null,"stale capture cannot resume");
   // Even a synchronous canvas failure must release its acquired owner.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];first.canvas.failSave=true;
   try{g.captureNextFrame();throw new AssertionError("missing canvas failure");}catch(IllegalStateException expected){}
   check(!first.busy&&!first.ready,"save failure releases acquired frame");
   first.canvas.failSave=false;first.canvas.failRestore=true;
   try{g.captureNextFrame();throw new AssertionError("missing restore failure");}catch(IllegalStateException expected){}
   check(!first.busy&&!first.ready,"restore failure releases acquired frame");
   g.destroy();check(first.bitmap.recycled==1,"failed capture stays recyclable");
   // Native failure and queue rejection don't wedge or spin.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.scheduleBlur();Utilities.fail=true;
   g.profileBlurQueue.runOne();AndroidUtilities.drain();Utilities.fail=false;
   check(first.bitmap.recycled==1&&g.activeBlur==null&&g.profileBlurQueue.tasks.isEmpty(),"failure retires private input not infinite retry");
   g.captureNextFrame();g.resetLoop();g.profileBlurQueue.reject=true;g.scheduleBlur();
   check(g.activeBlur==null&&g.profileBlurQueue.tasks.isEmpty(),"queue rejection releases active token");
   g.profileBlurQueue.reject=false;g.scheduleBlur();check(g.activeBlur!=null,"later draw may retry once");
   // Shader creation fails before publication: private frame released and
   // previous displayed frame/paint retained. Installing a prepared shader
   // may have handed it to the renderer before throwing: retire by reference.
   g=new GalleryOwnership();g.captureNextFrame();g.resetLoop();g.scheduleBlur();g.profileBlurQueue.runOne();AndroidUtilities.drain();
   var previous=g.currentFrame[0];g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.shaderFailure=true;g.scheduleBlur();
   g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(first.bitmap.recycled==1&&!first.busy&&g.currentFrame[0]==previous&&g.paints[0].shader!=null,"shader build failure retains previous output, drops private input");
   g.shaderFailure=false;g.captureNextFrame();g.resetLoop();first=g.nextFrame[0];g.paints[0].failNext=true;g.scheduleBlur();
   g.profileBlurQueue.runOne();AndroidUtilities.drain();
   check(first.published&&!first.busy&&!first.bitmap.isRecycled()&&g.currentFrame[0]==null&&g.paints[0].shader==null,"shader install failure drops potentially renderer-owned refs without recycle");
   // Window hidden/native renderer switched while outstanding: finish once
   // without continuing software capture. No orphan worker queue.
   g=new GalleryOwnership();g.captureNextFrame();g.scheduleBlur();g.view.window=8;
   g.profileBlurQueue.runOne();AndroidUtilities.drain();check(g.activeBlur==null&&g.profileBlurQueue.tasks.isEmpty(),"hidden window stops loop");
   g=new GalleryOwnership();g.captureNextFrame();g.scheduleBlur();g.usingRenderNode=true;
   g.profileBlurQueue.runOne();AndroidUtilities.drain();check(g.activeBlur==null&&g.profileBlurQueue.tasks.isEmpty()&&g.currentFrame[0]==null,"mode change stops software loop before publish");
   g=new GalleryOwnership();g.captureNextFrame();first=g.nextFrame[0];g.scheduleBlur();GalleryOwnership mode=g;
   Utilities.duringBlur=()->mode.usingRenderNode=true;
   g.profileBlurQueue.runOne();AndroidUtilities.drain();check(g.activeBlur==null&&g.currentFrame[0]==null&&first.bitmap.recycled==1,"mode change during native rejects publication");
   System.out.println("PASS: "+checks+" actual gallery frame ownership/scheduling interleaving checks");
 }
}
'''.replace("METHODS",methods)
with TemporaryDirectory() as t:
 p=Path(t)/"GalleryOwnership.java";p.write_text(java)
 subprocess.run(["javac","-encoding","UTF-8","-d",t,p],check=True)
 subprocess.run(["java","-cp",t,"GalleryOwnership"],check=True)
