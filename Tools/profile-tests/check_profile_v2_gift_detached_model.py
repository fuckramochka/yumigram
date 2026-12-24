#!/usr/bin/env python3
"""Source-extracted retirement and model receiver/loader cancellation protocol.

No actual Android media, device, networking, or file-loader request. The non-gate
part of ImageReceiver.setImage and final empty CacheImage native task cleanup
are modeled at the exact load/cancel boundaries. The real native code that
decides whether another receiver keeps sharing its task is extracted unchanged.
"""
from pathlib import Path
import re,sys,os,subprocess,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src=root/'TMessagesProj/src/main/java/org/telegram'
override=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else None
profile=(override/'ProfileGiftsView.java' if override else src/'ui/Stars/ProfileGiftsView.java').read_text()
sheet=(override/'StarGiftSheet.java' if override else src/'ui/Stars/StarGiftSheet.java').read_text()
receiver=(src/'messenger/ImageReceiver.java').read_text()
loader=(src/'messenger/ImageLoader.java').read_text()
stars=(src/'ui/Stars/StarsIntroActivity.java').read_text()
def block(s,at):
 a=s.index('{',at);i=a+1;d=1
 while d:
  d+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
def method(s,needle):
 a=s.index(needle);return s[a:s.index('{',a)]+block(s,a)
native_set=method(receiver,'public void setImage(ImageLocation mediaLocation, String mediaFilter,')
gate=native_set[:native_set.index('if (ignoreImageSet)')] + 'currentImageLocation=imageLocation;loadImage();}'
assert 'loadImage();' in native_set
cache_remove=method(loader,'public void removeImageReceiver(ImageReceiver imageReceiver)')
cache_remove=cache_remove[:cache_remove.index('if (imageReceiverArray.isEmpty())')]+'if (imageReceiverArray.isEmpty()) { emptyTaskCancels++; } }'
assert 'if (!forceLoadingImages.containsKey(key))' in method(loader,'public void removeImageReceiver(ImageReceiver imageReceiver)')
helper=method(profile,'private void releaseProfileGiftDrawables(Gift gift')
sig='releaseProfileGiftDrawables(gift'
permanent=', true' if 'boolean retiring' in helper else ''
temporary=', false' if permanent else ''
for needle,call in [
 ('protected void onDetachedFromWindow()',sig+temporary+')'),
 ('private void clearGifts()',sig+permanent+')'),
 ('private void prepareGiftFrames()',sig+permanent+')'),
 ('public void update()','releaseProfileGiftDrawables(oldGift'+permanent+')'),
 ('public void update()','releaseProfileGiftDrawables(g'+permanent+')'),
 ]:
 assert call in method(profile,needle),(needle,call)
assert 'clearGifts();' in method(profile,'private void retireProfileGiftOwner()')
icon=sheet[sheet.index('public static class StarGiftDrawableIcon'):]
dispose=method(icon,'void disposeDetachedProfileGiftModel()') if 'void disposeDetachedProfileGiftModel()' in icon else ''
# Do not accidentally replace valid prefetch or stock constructor methods.
ctor=method(icon,'StarGiftDrawableIcon(View view, TL_stars.StarGift gift, int sizeDp, float patternsScale, int currentAccount, boolean autoAttach)')
assert 'setGiftImage(imageReceiver, model.document,' in ctor
assert 'setAllowLoadingOnAttachedOnly' not in ctor
assert 'private boolean allowLoadingOnAttachedOnly = false;' in receiver
assert 'currentAccount, false)' in method(profile,'public void update()')
assert 'gifts.set(i, oldGift);' in method(profile,'public void update()')
assert 'gift.starGiftDrawable.onAttachedToWindow();' in method(profile,'protected void onAttachedToWindow()')
assert 'if (!attachedToWindow)' in method(receiver,'public void onDetachedFromWindow()')
assert 'clearImage();' in method(receiver,'public void onDetachedFromWindow()')
# Discarding a model must reject an already-posted nonnull result carrying the
# old image key; the native recycle method clears all target keys and caller
# rejects mismatched keys before installing model data.
recycle=method(receiver,'public void recycleBitmap(String newKey, int type)')
late=method(receiver,'protected boolean setImageBitmapByKey(')
assert all(k+' = null;' in recycle for k in ['currentImageKey','currentThumbKey','currentMediaKey'])
assert all('key.equals('+k+')' in late for k in ['currentImageKey','currentThumbKey','currentMediaKey'])

source=r'''
import java.util.*;
class Check{
 static int checks,emptyTaskCancels,nextTag=1;
 static void req(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 static class ImageLocation{Object webFile,path;}
 static class Drawable{}
 static class ImageReceiver{
  static final int TYPE_IMAGE=0,TYPE_THUMB=1,TYPE_MEDIA=2,TYPE_CROSSFADE=3;
  boolean allowLoadingOnAttachedOnly=false,attachedToWindow;
  ImageLocation currentImageLocation;
  int loads,recycles,detachCalls,attachCalls,invalidations;
  int[] tags={0,0,0}; Object preloadReceivers;
  ArrayList<Runnable> operations=new ArrayList<>();
  SetImageBackup setImageBackup;
  BACKUP
  SET_GATE
  LOAD
  CLEAR
  boolean isAttachedToWindow(){return attachedToWindow;}
  int getTag(int t){return tags[t];}
  ArrayList<Runnable> getLoadingOperations(){return operations;}
  void addLoadingImageRunnable(Runnable r){if(r!=null)operations.add(r);}
  void recycleBitmap(Object key,int type){recycles++;}
  void invalidate(){invalidations++;}
  // Adapter for native attach/detach outside the extracted clear/load boundary.
  void attach(){if(attachedToWindow)return;attachedToWindow=true;attachCalls++;}
  void detach(){if(!attachedToWindow)return;attachedToWindow=false;detachCalls++;clearImage();}
  void bind(){setImage(null,null,new ImageLocation(),"40_40",null,null,null,0,null,null,0);}
 }
 static class WebInstantView {static void cancelLoadPhoto(ImageReceiver r){}}
 static class ImageLoader {
  static final ImageLoader INSTANCE=new ImageLoader();
  static ImageLoader getInstance(){return INSTANCE;}
  final Map<Integer,CacheImage> imageLoadingByTag=new HashMap<>();
  final Queue imageLoadQueue=new Queue();
  int canceledQueued,loadCalls;
  CacheImage shared=new CacheImage();
  void loadImageForImageReceiver(ImageReceiver r,Object preloads){
   loadCalls++;r.loads++;r.tags[ImageReceiver.TYPE_IMAGE]=nextTag++;
   shared.imageReceiverArray.add(r);shared.imageReceiverGuidsArray.add(1);shared.keys.add("same-art");
   shared.filters.add("40_40");shared.types.add(ImageReceiver.TYPE_IMAGE);
   imageLoadingByTag.put(r.getTag(ImageReceiver.TYPE_IMAGE),shared);
   r.operations.add(()->{});
  }
  void removeFromWaitingForThumb(int tag,ImageReceiver r){}
  class Queue{
   final ArrayList<Runnable> pending=new ArrayList<>();
   void cancelRunnable(Runnable r){canceledQueued++;pending.remove(r);}
   void postRunnable(Runnable r){pending.add(r);}
   void flush(){while(!pending.isEmpty())pending.remove(0).run();}
  }
  class CacheImage{
   int type=ImageReceiver.TYPE_IMAGE;
   ArrayList<ImageReceiver> imageReceiverArray=new ArrayList<>();
   ArrayList<Integer> imageReceiverGuidsArray=new ArrayList<>(),types=new ArrayList<>();
   ArrayList<String> keys=new ArrayList<>(),filters=new ArrayList<>();
   REMOVE
  }
  CANCEL
  void reset(){imageLoadQueue.flush();imageLoadingByTag.clear();shared=new CacheImage();loadCalls=0;canceledQueued=0;emptyTaskCancels=0;}
 }
 static class Icon{
  final ImageReceiver imageReceiver=new ImageReceiver();
  int patternAttach,patternDetach;
  Icon(){imageReceiver.bind();}
  void onAttachedToWindow(){imageReceiver.attach();patternAttach++;}
  void onDetachedToWindow(){imageReceiver.detach();patternDetach++;}
  DISPOSE
 }
 static class Gift{
  Icon starGiftDrawable=new Icon();
  boolean starGiftDrawableAttached;
  int glassReleases;
  void releaseGlassDrawable(){glassReleases++;}
  void attach(){starGiftDrawable.onAttachedToWindow();starGiftDrawableAttached=true;}
 }
 HELPER
 public static void main(String[] args){
  for(int route=0;route<4;route++){
   for(boolean attached:new boolean[]{false,true}){
    ImageLoader l=ImageLoader.getInstance();l.reset();
    Gift obsolete=new Gift(),sibling=new Gift();
    ImageReceiver old=obsolete.starGiftDrawable.imageReceiver,other=sibling.starGiftDrawable.imageReceiver;
    if(attached)obsolete.attach();
    req(old.loads==1&&other.loads==1&&l.shared.imageReceiverArray.size()==2,"valid detached prefetch retained");
    releaseProfileGiftDrawables(obsolete RETIRE);
    l.imageLoadQueue.flush();
    req(old.recycles==4&&old.operations.isEmpty(),"retired model slots recycled and request canceled");
    req(!obsolete.starGiftDrawableAttached&&!old.attachedToWindow,"retired model never attaches");
    req(old.detachCalls==(attached?1:0)&&obsolete.starGiftDrawable.patternDetach==(attached?1:0),"existing attach-only pattern lifecycle");
    req(l.shared.imageReceiverArray.equals(Arrays.asList(other))&&emptyTaskCancels==0,"same art sibling keeps shared request");
    req(other.recycles==0&&other.operations.size()==1,"sibling model unchanged");
    sibling.attach();req(other.loads==1&&other.attachCalls==1,"valid prefetch survives until first live attach");
    releaseProfileGiftDrawables(sibling RETIRE);l.imageLoadQueue.flush();
    req(l.shared.imageReceiverArray.isEmpty()&&emptyTaskCancels==1,"last receiver cancels native task");
   }
  }
  ImageLoader l=ImageLoader.getInstance();l.reset();
  Gift retained=new Gift();ImageReceiver r=retained.starGiftDrawable.imageReceiver;
  releaseProfileGiftDrawables(retained TEMP);l.imageLoadQueue.flush();
  req(r.recycles==0&&r.loads==1&&l.shared.imageReceiverArray.contains(r),"temporary unattached release preserves prefetch");
  retained.attach();req(r.loads==1,"first actual attach no added load");
  releaseProfileGiftDrawables(retained TEMP);l.imageLoadQueue.flush();
  req(r.recycles==4&&r.detachCalls==1,"temporary active detach uses existing native lifecycle");
  releaseProfileGiftDrawables(retained RETIRE);l.imageLoadQueue.flush();
  req(r.recycles==8&&r.detachCalls==1,"permanent detached cleanup idempotent model-only");
  Gift absent=new Gift();absent.starGiftDrawable=null;
  releaseProfileGiftDrawables(absent RETIRE);
  req(absent.glassReleases==1,"null sticker leaves normal glass cleanup");
  EXTRA_GUARD
  System.out.println("PASS "+checks+" actual extracted retirement/clear/per-receiver cancellation checks; synthetic");
 }
}
'''
source=source.replace('BACKUP',method(receiver,'private static class SetImageBackup')).replace('SET_GATE',gate).replace('LOAD',method(receiver,'private void loadImage()')).replace('CLEAR',method(receiver,'public void clearImage()')).replace('REMOVE',cache_remove).replace('CANCEL',method(loader,'public void cancelLoadingForImageReceiver(')).replace('DISPOSE',dispose).replace('HELPER',helper.replace('private void','private static void',1)).replace(' RETIRE',permanent).replace(' TEMP',temporary)
source=source.replace('EXTRA_GUARD', 'l.reset();Gift live=new Gift();live.attach();live.starGiftDrawable.disposeDetachedProfileGiftModel();l.imageLoadQueue.flush();req(live.starGiftDrawable.imageReceiver.recycles==0&&l.shared.imageReceiverArray.size()==1,"native receiver attached guard preserves live model");' if dispose else '')
with tempfile.TemporaryDirectory() as tmp:
 p=Path(tmp)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(p)],check=True)
 subprocess.run(['java','-cp',tmp,'Check'],check=True)
