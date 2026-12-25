#!/usr/bin/env python3
"""Extract PhotoViewer's holder-only lifecycle around fake detector and fake bitmap. No images or recognition."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
rel='TMessagesProj/src/main/java/org/telegram/ui/PhotoViewer.java'
s=(root if root.is_file() else root/rel).read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
m='\n'.join(method(s,sig) for sig in ['private void detectFaces()','private void detectFaces(String key, ImageReceiver.BitmapHolder bitmap, int orientation)'])
native=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
if native.is_dir():
 j=native/'TMessagesProj/src/main/java/org/telegram/messenger'
 receiver=(j/'ImageReceiver.java').read_text()
 loader=(j/'ImageLoader.java').read_text()
 assert 'new BitmapHolder(bitmap, key, orientation)' in method(receiver,'public BitmapHolder getBitmapSafe()')
 assert 'incrementUseCount(key)' in method(receiver,'public BitmapHolder(Bitmap b, String k, int o)')
 assert 'decrementUseCount(key)' in method(receiver,'public void release()')
 assert 'bitmapUseCounts.remove(key)' in method(loader,'public boolean decrementUseCount(String key)')
assert s.count('detectFaces();')==2
assert 'detectFaces(key, bitmap, centerImage.getOrientation());' in m
java='''import java.util.*;
public class FaceHolderFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static boolean ui=true;static ArrayDeque<Runnable> uiQ=new ArrayDeque<>(),workers=new ArrayDeque<>();
 static class AndroidUtilities {static void runOnUIThread(Runnable r){uiQ.add(r);}}
 static class Utilities {static final Queue globalQueue=new Queue();static class Queue{void postRunnable(Runnable r){workers.add(r);}}}
 static class ApplicationLoader{static final Object applicationContext=new Object();}
 static class BuildVars{static final boolean LOGS_ENABLED=true;}
 static class FileLog{static int count;static void e(Object e){count++;}}
 static class Face{}
 static class SparseArray<T>{int size;SparseArray(int n){size=n;}int size(){return size;}}
 static class Bitmap{}
 static class ImageReceiver {
  String key="key";BitmapHolder holder;boolean animated;int orientation=90;
  Object getAnimation(){return animated?this:null;}String getImageKey(){return key;}BitmapHolder getBitmapSafe(){return holder;}int getOrientation(){return orientation;}
  static class BitmapHolder{Bitmap bitmap;int references=1,releases;BitmapHolder(boolean b){bitmap=b?new Bitmap():null;}
   void release(){ok(ui,"holder refcount release must be on UI");ok(references==1,"release exactly once");references--;releases++;bitmap=null;}}
 }
 static class Frame{Bitmap bitmap;int rotation;static class Builder{Frame f=new Frame();Builder setBitmap(Bitmap b){f.bitmap=b;return this;}Builder setRotation(int o){f.rotation=o;return this;}Frame build(){return f;}}}
 static class FaceDetector{
  static final int FAST_MODE=1,NO_LANDMARKS=2;static int mode,createCount,detectCount,releaseCount;static ImageReceiver.BitmapHolder expected;
  static class Builder{Builder(Object o){}Builder setMode(int m){return this;}Builder setLandmarkType(int v){return this;}Builder setTrackingEnabled(boolean b){return this;}FaceDetector build(){createCount++;if(mode==4)throw new RuntimeException("create");return new FaceDetector();}}
  boolean isOperational(){if(mode==5)throw new RuntimeException("status");return mode!=2;}
  SparseArray<Face> detect(Frame f){ok(!ui&&expected.references==1&&expected.bitmap==f.bitmap&&f.rotation==90,"fake detector synchronously borrows live owner only");detectCount++;if(mode==3)throw new RuntimeException("detect");return mode==1?new SparseArray<>(0):new SparseArray<>(1);}
  void release(){releaseCount++;ok(!ui&&expected.references==1,"detector release before UI bitmap release");if(mode==6)throw new RuntimeException("release");}
 }
 ImageReceiver centerImage=new ImageReceiver();ArrayList<Object> imagesArrLocals=new ArrayList<>(List.of(new Object()));int sendPhotoType=0;static final int SELECT_TYPE_AVATAR=1;String currentImageFaceKey;int currentImageHasFace=7;
'''+m+'''
 static FaceHolderFixture fresh(int mode,boolean bitmap){uiQ.clear();workers.clear();ui=true;FileLog.count=0;FaceDetector.mode=mode;FaceDetector.createCount=FaceDetector.detectCount=FaceDetector.releaseCount=0;FaceHolderFixture f=new FaceHolderFixture();f.centerImage.holder=new ImageReceiver.BitmapHolder(bitmap);FaceDetector.expected=f.centerImage.holder;return f;}
 static void worker(boolean expectFailure){ok(workers.size()==1,"one unchanged worker");ui=false;boolean failed=false;try{workers.remove().run();}catch(RuntimeException e){failed=true;}finally{ui=true;}ok(failed==expectFailure,"detector release error propagation unchanged");}
 static void drain(){while(!uiQ.isEmpty())uiQ.remove().run();}
 static void released(FaceHolderFixture f){ok(f.centerImage.holder.references==0&&f.centerImage.holder.releases==1,"no leaked bitmap use count");}
 public static void main(String[] args){
  for(int mode=0;mode<=6;mode++){FaceHolderFixture f=fresh(mode,true);f.detectFaces();ok(f.currentImageHasFace==0&&f.centerImage.holder.references==1,"native initial state and queued ownership");worker(mode==6);ok(f.centerImage.holder.references==1,"no background bitmap release");drain();released(f);ok(FaceDetector.createCount==1&&FaceDetector.detectCount==((mode==0||mode==1||mode==3||mode==6)?1:0),"same detector work");ok(FaceDetector.releaseCount==(mode==4?0:1),"native detector cleanup");int result=mode==0||mode==6?1:mode==2?2:0;ok(f.currentImageHasFace==result,"native face status");ok(Objects.equals(f.currentImageFaceKey,(mode==0||mode==1||mode==2||mode==6)?"key":null),"native key state");ok(FileLog.count==((mode==2||mode==3||mode==4||mode==5)?1:0),"native log/error behavior");}
  FaceHolderFixture f=fresh(0,true);f.detectFaces();worker(false);f.centerImage.key="new";drain();released(f);ok(f.currentImageHasFace==0&&f.currentImageFaceKey==null,"stale image result not published, holder still released");
  f=fresh(2,true);f.detectFaces();worker(false);f.centerImage.key="new";drain();released(f);ok(f.currentImageHasFace==0&&f.currentImageFaceKey==null,"stale unavailable result not published");
  f=fresh(0,true);f.centerImage.key=null;f.detectFaces();released(f);ok(workers.isEmpty()&&uiQ.isEmpty(),"invalid key immediate holder release without new work");
  f=fresh(0,false);f.detectFaces();released(f);ok(workers.isEmpty(),"invalid bitmap still releases acquired holder");
  f=fresh(0,true);f.centerImage.holder=null;f.detectFaces();ok(workers.isEmpty()&&uiQ.isEmpty(),"null holder harmless");
  for(int skip=0;skip<4;skip++){f=fresh(0,true);if(skip==0)f.centerImage.animated=true;else if(skip==1)f.imagesArrLocals.clear();else if(skip==2)f.sendPhotoType=SELECT_TYPE_AVATAR;else f.currentImageFaceKey="key";f.detectFaces();ok(workers.isEmpty()&&f.centerImage.holder.releases==0&&f.currentImageHasFace==7,"native no-acquisition skip unchanged");}
  System.out.println("PASS "+checks+" exact PhotoViewer holder lifetime/fake-detector assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'FaceHolderFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
