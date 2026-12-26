#!/usr/bin/env python3
"""Exact scrub close: abandon retained UI references, never recycle admitted pixels on close."""
from pathlib import Path
import sys, subprocess, tempfile, os

repo=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
source=(repo/'TMessagesProj/src/main/java/org/telegram/ui/Components/VideoSeekPreviewImage.java').read_text()

def block(s,signature):
    start=s.index(signature)
    i=s.index('{',start)+1;depth=1
    while depth:
        depth+=(s[i]=='{')-(s[i]=='}');i+=1
    return s[start:i]

close=block(source,'public void close()')
assert 'previewCloseGeneration++;' in close
assert 'setVisibility(INVISIBLE);' in close
assert 'bitmapPaint.setShader(null);' in close
assert 'bitmapToRecycle = null;' in close
assert 'bitmapToDraw = null;' in close and 'bitmapShader = null;' in close
assert close.index('webView = null;') < close.index('storyBoardsReceiver.setImageBitmap((Drawable) null);')
assert close.index('storyBoardMap = null;') < close.index('storyBoardsReceiver.setImageBitmap((Drawable) null);')
receiver=(repo/'TMessagesProj/src/main/java/org/telegram/messenger/ImageReceiver.java').read_text()
receiver_clear=block(receiver,'public void setImageBitmap(Drawable bitmap)')
assert 'cancelLoadingForImageReceiver(this, true)' in receiver_clear
assert 'currentImageKey = null;' in receiver_clear and 'currentThumbKey = null;' in receiver_clear
assert 'key == null || currentGuid != guid' in block(receiver,'protected boolean setImageBitmapByKey(')
assert '.recycle()' not in close[close.index('        setVisibility(INVISIBLE);'):close.index('        currentPixel =')]
draw=block(source,'protected void onDraw(Canvas canvas)')
assert 'bitmapToDraw != null && bitmapShader != null' in draw
assert 'bitmapToRecycle.recycle();' in draw
assert 'if (closeGeneration != previewCloseGeneration)' in source
# Preserve the old actual close statements for a narrow source-repro of
# retention (same lifecycle and admitted bitmaps, but no shader/previous release).
fixed='''        bitmapPaint.setShader(null);
        bitmapShader = null;
        bitmapToDraw = null;
        bitmapToRecycle = null;'''
assert fixed in close
old=close.replace(fixed,'''        bitmapToDraw = null;
        bitmapShader = null;''')
java=r'''
import java.util.*;
class PreviewCloseReferences {
 static class Bitmap {int recycles; void recycle(){recycles++;}}
 static class BitmapShader {final Bitmap bitmap;BitmapShader(Bitmap b){bitmap=b;}}
 static class Paint {BitmapShader shader;void setShader(BitmapShader s){shader=s;}}
 static class Drawable {}
 static class ImageReceiver {
  Object retained=new Object();
  void setImageBitmap(Drawable drawable){retained=drawable;}
 }
 static class AnimatedFileDrawable{
  int resets,recycles;void resetStream(boolean b){resets++;}void recycle(){recycles++;}
 }
 static class Queue {
  List<Runnable> tasks=new ArrayList<>();
  void cancelRunnable(Runnable task){tasks.remove(task);}
  void postRunnable(Runnable r){tasks.add(r);}
  void drain(){for(Runnable r:new ArrayList<>(tasks))r.run();tasks.clear();}
 }
 static class Utilities {static Queue globalQueue=new Queue();}
 static class Preview {
  static final int INVISIBLE=4;int visibility=0,invalidations,currentPixel=10;
  long storyBoardMapDocId,previewCloseGeneration;
  Object downloadingStoryBoardMapFilename=new Object(),downloadingStoryboardMapDocument=new Object(),
      storyBoardMap=new Object(),videoUri=new Object(),webView=new Object();
  boolean ready=true,open=true,isYoutube=true,drawStoryBoard=true;
  ImageReceiver storyBoardsReceiver=new ImageReceiver();
  float pendingProgress=.5f;
  Runnable loadRunnable,progressRunnable;
  AnimatedFileDrawable fileDrawable=new AnimatedFileDrawable();
  Bitmap bitmapToDraw,bitmapToRecycle;
  BitmapShader bitmapShader;
  Paint bitmapPaint=new Paint();
  void setVisibility(int v){visibility=v;}void invalidate(){invalidations++;}void listen(int x){}
  CLOSE
 }
 static int count;
 static void ck(boolean b,String m){count++;if(!b)throw new AssertionError(m);}
 static void scenario(boolean fixed,boolean previous){
  Utilities.globalQueue=new Queue();
  Preview p=new Preview();
  Bitmap admitted=new Bitmap(),retired=new Bitmap();
  p.bitmapToDraw=admitted;
  if(previous)p.bitmapToRecycle=retired;
  p.bitmapShader=new BitmapShader(admitted);
  p.bitmapPaint.setShader(p.bitmapShader);
  AnimatedFileDrawable decoder=p.fileDrawable;
  Runnable pendingLoad=()->{}; Runnable pendingSeek=()->{};
  Utilities.globalQueue.tasks.add(p.loadRunnable=pendingLoad);
  Utilities.globalQueue.tasks.add(p.progressRunnable=pendingSeek);
  p.close();
  ck(p.bitmapToDraw==null&&p.bitmapShader==null,"draw gate immediately closed");
  ck((p.bitmapPaint.shader==null)==fixed,"Paint no longer retains last native bitmap");
  ck((p.bitmapToRecycle==null)==(fixed||!previous),"previous admitted bitmap no longer retained by invisible view");
  ck(admitted.recycles==0&&retired.recycles==0,"already admitted pixels never explicitly reclaimed on close");
  ck(p.visibility==Preview.INVISIBLE&&!p.open&&!p.ready&&p.currentPixel==-1&&p.videoUri==null,"native close semantics");
  ck(p.webView==null&&p.storyBoardMap==null&&!p.isYoutube&&!p.drawStoryBoard&&p.storyBoardMapDocId==0
      &&p.downloadingStoryBoardMapFilename==null&&p.downloadingStoryboardMapDocument==null,"retire both storyboard modes");
  ck(p.storyBoardsReceiver.retained==null,"release storyboard via receiver owner");
  ck(!Utilities.globalQueue.tasks.contains(pendingLoad)&&!Utilities.globalQueue.tasks.contains(pendingSeek),"existing work cancellation");
  ck(p.previewCloseGeneration==1,"late-result generation invalidated");
  Utilities.globalQueue.drain();
  ck(decoder.resets==1&&decoder.recycles==1&&p.fileDrawable==null&&p.pendingProgress==0,"unchanged decoder release");
  p.close();Utilities.globalQueue.drain();
  ck(admitted.recycles==0&&retired.recycles==0&&decoder.recycles==1,"repeated close idempotent");
  ck(p.previewCloseGeneration==2,"close epoch retained");
  // New open/admission can still bind a fresh bitmap/Shader normally; no
  // stale old reference may be needed to draw it.
  Bitmap next=new Bitmap();
  p.bitmapToDraw=next;p.bitmapShader=new BitmapShader(next);p.bitmapPaint.setShader(p.bitmapShader);
  ck(p.bitmapPaint.shader.bitmap==next&&p.bitmapToDraw==next&&next.recycles==0,"fresh admission independent");
 }
 public static void main(String[]args){
  boolean fixed=Boolean.parseBoolean(args[0]);
  for(int i=0;i<20;i++)for(boolean previous:new boolean[]{false,true})scenario(fixed,previous);
  System.out.println((fixed?"PASS candidate ":"REPRODUCED historical ")+count+" exact closed preview reference/decoder assertions (synthetic)");
 }
}
'''
with tempfile.TemporaryDirectory(prefix='preview-close-references-') as temp:
    file=Path(temp)/'PreviewCloseReferences.java'
    for fixed_state,method in [(True,close),(False,old)]:
        file.write_text(java.replace('CLOSE',method))
        subprocess.run([os.environ.get('JAVAC','javac'),'-d',temp,str(file)],check=True)
        subprocess.run([os.environ.get('JAVA','java'),'-cp',temp,'PreviewCloseReferences',str(fixed_state).lower()],check=True)
