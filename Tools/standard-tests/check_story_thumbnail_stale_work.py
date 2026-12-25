#!/usr/bin/env python3
"""Actual story thumbnail worker/decoder/afterLoad cancellation boundaries with fake bitmaps/queue. No real media/device."""
from pathlib import Path
import sys,tempfile,subprocess,re
p=Path('TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder/GalleryListView.java');q=p.with_name('StoryEntry.java');root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2];s=(root/p).read_text()
def method(t,a):
 i=t.index(a);j=t.index('{',i)+1;d=1
 while d:d+=(t[j]=='{')-(t[j]=='}');j+=1
 return t[i:j]
def cut(t,a,b):
 i=t.index(a);return t[i:t.index(b,i)]
new=method(s,'private Pair<Bitmap, int[]> getThumbnail(Object entry, long generation)')
worker=cut(s,'            getQueue().postRunnable(loadingBitmap = () -> {','        private void afterLoad(')
read=method(s,'private Bitmap readBitmap(MediaController.PhotoEntry photoEntry, BitmapFactory.Options options)')
after=method(s,'private void afterLoad(long generation, String key, Bitmap bitmap, int[] colors)')
assert 'private volatile long bitmapLoadGeneration;' in s and 'loadingBitmap = null;' not in worker
old=new.replace('getThumbnail(Object entry, long generation)','getThumbnail(Object entry)').replace('entry == null || generation != bitmapLoadGeneration','entry == null')
for indent in [16,24,20]:
 block=' '*indent+'if (generation != bitmapLoadGeneration) {\n'+' '*(indent+4)+'return null;\n'+' '*indent+'}\n'
 if indent==16: assert old.count(block)==2
 else: assert old.count(block)==1
 old=old.replace(block,'')
old=old.replace('return generation == bitmapLoadGeneration ? new Pair<>(bitmap, colors) : null;','return new Pair<>(bitmap, colors);')
old_worker=worker.replace('''                Pair<Bitmap, int[]> result = getThumbnail(entry, generation);
                if (result == null || generation != bitmapLoadGeneration) {
                    return;
                }''','''                Pair<Bitmap, int[]> result = getThumbnail(entry);''')
if len(sys.argv)>2:
    b=(Path(sys.argv[2])/p).read_text();restored=s.replace(new,old).replace(worker,old_worker).replace('        // Workers read the UI-owned generation at safe decoder boundaries.\n        private volatile long bitmapLoadGeneration;','        private long bitmapLoadGeneration;');assert restored==b,'inverse differs from exact pre-O9 source'
assert 'generation != bitmapLoadGeneration || loadingBitmap == null' in after
scale=method((root/q).read_text(),'public static void setupScale(BitmapFactory.Options options, int reqWidth, int reqHeight)')
h=r'''
import java.util.*;
class Check {
 static int checks,decodeCalls,gradientCalls,uiPosts,retains,scaleCalls;static String stopAt;static Base active;
 static void hit(String phase){if(phase.equals(stopAt)){stopAt=null;active.supersede();}}
 static class Build{static class VERSION{static int SDK_INT;}}
 static class SharedConfig{static int PERFORMANCE_CLASS_LOW=1;static int getDevicePerformanceClass(){return 1;}}
 static class Bitmap{enum Config{ARGB_8888}final int w=200,h=100;int getWidth(){return w;}int getHeight(){return h;}boolean isRecycled(){return false;}Config getConfig(){return Config.ARGB_8888;}}
 static class BitmapFactory{static class Options{boolean inJustDecodeBounds,inScaled,inDither;int outWidth,outHeight,inDensity,inTargetDensity;Bitmap.Config inPreferredConfig;}
 static Bitmap decodeFile(String p,Options o){decodeCalls++;if(o.inJustDecodeBounds){o.outWidth=800;o.outHeight=400;hit("bounds");return null;}hit("full");return new Bitmap();}}
 static class File{String getPath(){return "synthetic";}}
 static class StoryEntry{File draftThumbFile=new File();SCALE}
 static class MediaController{static class PhotoEntry{String thumbPath;boolean isVideo,live;long imageId=1;int gradientTopColor,gradientBottomColor;boolean isLivePhoto(){return live;}}}
 static class MediaStore{static class Images{static class Thumbnails{static int MINI_KIND=1;static Bitmap getThumbnail(Object c,long id,int k,BitmapFactory.Options o){return provider(o);}}}static class Video{static class Thumbnails{static int MINI_KIND=1;static Bitmap getThumbnail(Object c,long id,int k,BitmapFactory.Options o){return provider(o);}}}}
 static Bitmap provider(BitmapFactory.Options o){decodeCalls++;if(o.inJustDecodeBounds){if(Build.VERSION.SDK_INT>=29){hit("bounds");return new Bitmap();}o.outWidth=800;o.outHeight=400;hit("bounds");return null;}hit("full");return new Bitmap();}
 static class DominantColors{static int[] getColorsSync(boolean b,Bitmap bm,boolean d){gradientCalls++;hit("gradient");return new int[]{0xff334455,0xff667788};}}
 static class AndroidUtilities{static class displaySize{static int x=900;}static ArrayList<Runnable> pending=new ArrayList<>();static void runOnUIThread(Runnable r){hit("beforeUI");uiPosts++;pending.add(r);}}
 static class Pair<A,B>{A first;B second;Pair(A a,B b){first=a;second=b;}}
 static class TextUtils{static boolean equals(Object a,Object b){return Objects.equals(a,b);}}
 static class LinearGradient{LinearGradient(int a,int b,int c,int d,int[] colors,float[] positions,Shader.TileMode m){}}
 static class Shader{enum TileMode{CLAMP}}
 static class Paint{void setShader(Object o){}}
 static class Queue{Runnable pending;void postRunnable(Runnable r){pending=r;}}
 static class Context{Object getContentResolver(){return null;}}
 static class Base{volatile long bitmapLoadGeneration=1;String currentKey="old",retainedBitmapKey;Bitmap bitmap;Runnable loadingBitmap;final Runnable newer=()->{};Queue queue=new Queue();float aspectRatio=1.4f;Paint gradientPaint=new Paint();Object gradient;
  Context getContext(){return new Context();}float dp(float x){return x;}Queue getQueue(){return queue;}void invalidate(){}void updateMatrix(){}void putBitmap(String key,Bitmap bm){retains++;}void supersede(){bitmapLoadGeneration++;currentKey="new";loadingBitmap=newer;}
  void start(Object entry,String key,long generation){throw new AssertionError();}
  READ
  AFTER
 }
 static class Old extends Base {OLD void start(Object entry,String key,long generation){OLDWORKER}}
 static class New extends Base {NEW void start(Object entry,String key,long generation){NEWWORKER}}
 static void yes(boolean x,String why){checks++;if(!x)throw new AssertionError(why);}
 static class Result{int decodes,gradients,posts,kept,scales;String retained;boolean newerIntact;int top,bottom;Bitmap bitmap;Result(Base h,Object entry){decodes=decodeCalls;gradients=gradientCalls;posts=uiPosts;kept=retains;scales=scaleCalls;retained=h.retainedBitmapKey;newerIntact=h.loadingBitmap==h.newer;bitmap=h.bitmap;if(entry instanceof MediaController.PhotoEntry e){top=e.gradientTopColor;bottom=e.gradientBottomColor;}}}
 static Object input(String route){if(route.equals("draft"))return new StoryEntry();var e=new MediaController.PhotoEntry();if(route.equals("file"))e.thumbPath="synthetic-file";if(route.equals("video"))e.isVideo=true;if(route.equals("live")){e.isVideo=true;e.live=true;}return e;}
 static Result run(boolean candidate,int api,String route,String stop){decodeCalls=gradientCalls=uiPosts=retains=scaleCalls=0;AndroidUtilities.pending.clear();stopAt=stop;Build.VERSION.SDK_INT=api;Base h=candidate?new New():new Old();active=h;Object item=input(route);h.start(item,"old",1);hit("beforeDecode");h.queue.pending.run();for(Runnable r:new ArrayList<>(AndroidUtilities.pending))r.run();AndroidUtilities.pending.clear();return new Result(h,item);}
 static void verify(){long savedDecodes=0,savedPosts=0;for(int api:new int[]{26,28,29,36})for(String route:new String[]{"file","draft","image","video","live"}){
  Result a=run(false,api,route,"never"),b=run(true,api,route,"never");yes(a.decodes==b.decodes&&a.gradients==b.gradients&&a.posts==1&&b.posts==1&&a.scales==b.scales,"active decoder path identical");yes(a.kept==1&&b.kept==1&&"old".equals(a.retained)&&"old".equals(b.retained)&&a.top==b.top&&a.bottom==b.bottom,"active matching owner/gradient identical");yes(!a.newerIntact&&!b.newerIntact&&a.bitmap!=null&&b.bitmap!=null,"active completion owns bitmap");
  for(String stop:new String[]{"beforeDecode","bounds","full","gradient","beforeUI"}){
   boolean hasFull=api<29||route.equals("file")||route.equals("draft"),hasGradient=!route.equals("draft");if(stop.equals("full")&&!hasFull||stop.equals("gradient")&&!hasGradient)continue;
   a=run(false,api,route,stop);b=run(true,api,route,stop);yes(a.kept==0&&b.kept==0&&a.retained==null&&b.retained==null,"stale UI cannot retain");yes(a.newerIntact&&b.newerIntact,"worker cannot clear newer request");yes(b.decodes<=a.decodes&&b.gradients<=a.gradients&&b.posts<=a.posts,"stale work never increases");
   if(stop.equals("beforeDecode"))yes(b.decodes==0&&b.posts==0,"no stale decoder or UI post before start");
   if(stop.equals("bounds"))yes(b.decodes==1&&b.posts==0&&b.gradients==0,"cancel after first bounds before any next decode or gradient");
   if(stop.equals("full"))yes(b.decodes==a.decodes&&b.posts==0&&b.gradients==0,"cannot interrupt entered full decoder; no continuation work");
   if(stop.equals("gradient"))yes(b.top==0&&b.bottom==0&&b.posts==0,"stale completed gradient not committed or posted");
   if(stop.equals("beforeUI"))yes(b.posts==1&&b.kept==0,"race after last worker check remains UI generation guarded");
   savedDecodes+=a.decodes-b.decodes;savedPosts+=a.posts-b.posts;
  }
 }
 java.lang.System.out.printf("PASS %,d exact worker/decoder/stale/active/cache ownership checks; synthetic supersession avoids %d decoder entries and %d UI posts across matrix%n",checks,savedDecodes,savedPosts);}
 public static void main(String[]args){verify();}
}
'''.replace('SCALE',scale.replace('        Runtime runtime = Runtime.getRuntime();','        scaleCalls++;\n        Runtime runtime = Runtime.getRuntime();')).replace('READ',read.replace('private Bitmap readBitmap','Bitmap readBitmap')).replace('AFTER',after.replace('private void afterLoad','void afterLoad')).replace('OLDWORKER',old_worker[:old_worker.rfind('        }')]).replace('NEWWORKER',worker[:worker.rfind('        }')]).replace('OLD',old).replace('NEW',new)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'Check.java';f.write_text(h);subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True);subprocess.run(['java','-cp',t,'Check'],check=True)
