#!/usr/bin/env python3
"""Exact story thumbnail decoder routing and gradient source with fake MediaStore/File results. No actual media, file access, or Android device."""
from pathlib import Path
import sys,subprocess,tempfile
p=Path('TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder/GalleryListView.java');q=p.with_name('StoryEntry.java');root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
s=(root/p).read_text()
def method(t,anchor):
 i=t.index(anchor);j=t.index('{',i)+1;d=1
 while d:d+=(t[j]=='{')-(t[j]=='}');j+=1
 return t[i:j]
new=method(s,'private Pair<Bitmap, int[]> getThumbnail(Object entry, long generation)')
read=method(s,'private Bitmap readBitmap(MediaController.PhotoEntry photoEntry, BitmapFactory.Options options)')
old_block='''                opts.inJustDecodeBounds = true;
                readBitmap(photoEntry, opts);

                StoryEntry.setupScale(opts, rw, rh);
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                opts.inDither = true;
                opts.inJustDecodeBounds = false;
                bitmap = readBitmap(photoEntry, opts);'''
new_block='''                opts.inJustDecodeBounds = true;
                Bitmap boundsBitmap = readBitmap(photoEntry, opts);

                // Android Q+ MediaStore MINI_KIND routes through loadThumbnail,
                // which may return the entire bitmap and ignore decode bounds.
                // Only reuse a complete result with untouched bounds and the
                // same requested config; preserve the original second pass for
                // files, older/OEM bounds-aware decoders and failed results.
                if (Build.VERSION.SDK_INT >= 29 && photoEntry.thumbPath == null
                        && boundsBitmap != null && !boundsBitmap.isRecycled()
                        && opts.outWidth == 0 && opts.outHeight == 0
                        && boundsBitmap.getConfig() == Bitmap.Config.ARGB_8888) {
                    bitmap = boundsBitmap;
                } else {
                    boundsBitmap = null;
                    StoryEntry.setupScale(opts, rw, rh);
                    opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                    opts.inDither = true;
                    opts.inJustDecodeBounds = false;
                    bitmap = readBitmap(photoEntry, opts);
                }'''
# The O9 worker and decoder stale guards have their own full-source inverse regression.
# Reconstruct the original O8 method only for active-generation decoder parity.
normalized=new.replace('getThumbnail(Object entry, long generation)','getThumbnail(Object entry)').replace('entry == null || generation != bitmapLoadGeneration','entry == null')
for indent in [16,24,20]:
    block=' '*indent+'if (generation != bitmapLoadGeneration) {\n'+' '*(indent+4)+'return null;\n'+' '*indent+'}\n'
    assert normalized.count(block)==(2 if indent==16 else 1)
    normalized=normalized.replace(block,'')
normalized=normalized.replace('return generation == bitmapLoadGeneration ? new Pair<>(bitmap, colors) : null;','return new Pair<>(bitmap, colors);')
assert normalized.count(new_block)==1
old=normalized.replace(new_block,old_block)
if len(sys.argv)>2:
    baseline=(Path(sys.argv[2])/p).read_text();assert old==method(baseline,'private Pair<Bitmap, int[]> getThumbnail(Object entry)'), 'inverse differs from exact pre-O8 decoder';assert read==method(baseline,'private Bitmap readBitmap(MediaController.PhotoEntry photoEntry, BitmapFactory.Options options)')
assert 'boundsBitmap.recycle(' not in new and 'bitmap.recycle(' not in new
setup_scale=method((root/q).read_text(),'public static void setupScale(BitmapFactory.Options options, int reqWidth, int reqHeight)')
h=r'''
import java.util.*;
class Check {
 static int checks,providerCalls,fileCalls,created,dominantCalls,scaleCalls; static long signature;
 static int mode,width,height;static ArrayList<String> requests=new ArrayList<>();
 static class Build{static class VERSION{static int SDK_INT;}}
 static class SharedConfig{static int PERFORMANCE_CLASS_LOW=1;static int getDevicePerformanceClass(){return 1;}}
 static class Bitmap{enum Config{ARGB_8888,RGB_565,HARDWARE,RGBA_F16}final int w,h;final Config c;final long pixels;boolean recycled;Bitmap(int w,int h,Config c,long p){this.w=w;this.h=h;this.c=c;pixels=p;created++;}int getWidth(){return w;}int getHeight(){return h;}Config getConfig(){return c;}boolean isRecycled(){return recycled;}}
 static class BitmapFactory{static class Options{boolean inJustDecodeBounds,inDither,inScaled;int outWidth,outHeight,inDensity,inTargetDensity;Bitmap.Config inPreferredConfig;}
  static Bitmap decodeFile(String p,Options o){fileCalls++;requests.add("file:"+p);if(o.inJustDecodeBounds){o.outWidth=width*4;o.outHeight=height*4;return null;}if(o.inPreferredConfig!=Bitmap.Config.ARGB_8888||!o.inDither)throw new AssertionError("file full-decode options");return new Bitmap(width,height,Bitmap.Config.ARGB_8888,signature);}}
 static class File{final String path;File(String p){path=p;}String getPath(){return path;}}
 static class StoryEntry{File draftThumbFile;StoryEntry(File f){draftThumbFile=f;}
  SCALE
 }
 static class MediaController{static class PhotoEntry{String thumbPath;boolean isVideo,live;long imageId=17;int gradientTopColor,gradientBottomColor;boolean isLivePhoto(){return live;}}}
 static class MediaStore{static class Images{static class Thumbnails{static final int MINI_KIND=1;static Bitmap getThumbnail(Object cr,long id,int kind,BitmapFactory.Options o){return provider("image-external",id,kind,o);}}}static class Video{static class Thumbnails{static final int MINI_KIND=1;static Bitmap getThumbnail(Object cr,long id,int kind,BitmapFactory.Options o){return provider("video-external",id,kind,o);}}}}
 static Bitmap provider(String table,long id,int kind,BitmapFactory.Options o){providerCalls++;requests.add(table+":"+id+":"+kind);if(kind!=1)throw new AssertionError("thumbnail kind");
  if(o.inJustDecodeBounds){switch(mode){
   case 1: o.outWidth=width;o.outHeight=height;return null; // bounds-aware OEM
   case 2: return null; // transient failure, needed second attempt
   case 3:{Bitmap b=new Bitmap(width,height,Bitmap.Config.ARGB_8888,signature);b.recycled=true;return b;}
   case 4: o.outWidth=width;return new Bitmap(width/2,height/2,Bitmap.Config.ARGB_8888,signature+1); // changed bound/pixels
   case 5: return new Bitmap(width,height,Bitmap.Config.RGB_565,signature+1);
   case 6: return new Bitmap(width,height,null,signature+1);
   case 7: o.outHeight=height;return new Bitmap(width/2,height/2,Bitmap.Config.ARGB_8888,signature+1);
   case 8: o.outWidth=-1;o.outHeight=-1;return new Bitmap(width,height,Bitmap.Config.ARGB_8888,signature+1);
   case 9: return new Bitmap(width,height,Bitmap.Config.HARDWARE,signature);
   case 10: return new Bitmap(width,height,Bitmap.Config.RGBA_F16,signature);
   case 11: return null;
   default: return new Bitmap(width,height,Bitmap.Config.ARGB_8888,signature); // AOSP ignores all Options
  }}
  if(mode!=0&&(o.inPreferredConfig!=Bitmap.Config.ARGB_8888||!o.inDither))throw new AssertionError("fallback full-decode config");
  if(mode==11)return null;return new Bitmap(width,height,Bitmap.Config.ARGB_8888,signature);
 }
 static class DominantColors{static int[] getColorsSync(boolean a,Bitmap b,boolean c){if(!a||!c||b.recycled)throw new AssertionError("gradient source");dominantCalls++;return new int[]{(int)(b.pixels|0xff000000),(int)((b.pixels+23)|0xff000000)};}}
 static class AndroidUtilities{static class displaySize{static int x=900;}}
 static class Pair<A,B>{A first;B second;Pair(A a,B b){first=a;second=b;}}
 Object getContext(){return new Object(){Object getContentResolver(){return null;}};} // replaced with typed StubContext below
 float dp(float p){return p;}float aspectRatio;long bitmapLoadGeneration=0;
 READ
 OLD
 NEW
 static void require(boolean yes,String m){checks++;if(!yes)throw new AssertionError(m);}
 static void reset(){providerCalls=fileCalls=created=dominantCalls=scaleCalls=0;requests.clear();}
 static final class Result{final Pair<Bitmap,int[]> value;final int provider,file,bitmaps,dominant,scale;final ArrayList<String> req;Result(Pair<Bitmap,int[]> v){value=v;provider=providerCalls;file=fileCalls;bitmaps=created;dominant=dominantCalls;scale=scaleCalls;req=new ArrayList<>(requests);}}
 static Result run(boolean candidate,Object input,float aspect){reset();Check c=new Check();c.aspectRatio=aspect;return new Result(candidate?c.candidateThumbnail(input,0):c.getThumbnail(input));}
 static MediaController.PhotoEntry photo(int route,boolean cached){var e=new MediaController.PhotoEntry();e.isVideo=route==1||route==2;e.live=route==2;if(route==3)e.thumbPath="synthetic-thumb-file";if(cached){e.gradientTopColor=0xff112233;e.gradientBottomColor=0xff445566;}return e;}
 static void same(Result a,Result b){require((a.value==null)==(b.value==null),"null value parity");if(a.value==null)return;Bitmap x=a.value.first,y=b.value.first;require((x==null)==(y==null),"bitmap null parity");if(x!=null){require(x.w==y.w&&x.h==y.h,"dimensions");require(x.c==y.c,"config");require(x.pixels==y.pixels,"synthetic pixel signature");require(x.recycled==y.recycled,"lifetime");}require(Arrays.equals(a.value.second,b.value.second),"gradient colors");require(a.dominant==b.dominant,"same gradient extraction count");}
 static void verify(){long op=0,np=0,ob=0,nb=0;int reuse=0;
 for(int api:new int[]{26,28,29,30,36})for(int m=0;m<=11;m++)for(int route=0;route<4;route++)for(boolean cached:new boolean[]{false,true})for(int[] size:new int[][]{{180,320},{320,180},{480,480}}){Build.VERSION.SDK_INT=api;mode=m;width=size[0];height=size[1];signature=0x445566;var old=photo(route,cached);var candidate=photo(route,cached);Result a=run(false,old,1.4f),b=run(true,candidate,1.4f);same(a,b);require(old.gradientTopColor==candidate.gradientTopColor&&old.gradientBottomColor==candidate.gradientBottomColor,"cached entry colors identical");boolean reusePath=api>=29&&route!=3&&mode==0;
 require(a.provider==(route==3?0:2)&&b.provider==(route==3?0:reusePath?1:2),"provider requests");require(a.file==(route==3?2:0)&&a.file==b.file,"file decoder unchanged");require(a.scale==b.scale+(reusePath?1:0),"setupScale skipped on known complete result only");require(a.req.size()==2&&a.req.get(0).equals(a.req.get(1)),"same exact URI/kind or file path in original");require(b.req.get(0).equals(a.req.get(0))&&(!reusePath?b.req.equals(a.req):b.req.size()==1),"same actual request route");if(reusePath){reuse++;require(a.bitmaps==2&&b.bitmaps==1,"one avoided bitmap allocation");}else require(a.bitmaps==b.bitmaps,"fallback allocation behavior");op+=a.provider;np+=b.provider;ob+=a.bitmaps;nb+=b.bitmaps;}
 for(int api:new int[]{28,29,36}){Build.VERSION.SDK_INT=api;mode=0;for(File f:new File[]{null,new File("synthetic-draft-file")}){Result a=run(false,new StoryEntry(f),1.4f),b=run(true,new StoryEntry(f),1.4f);same(a,b);require(a.file==b.file&&a.req.equals(b.req)&&a.provider==0&&b.provider==0&&a.scale==b.scale,"draft unchanged");}same(run(false,null,1.2f),run(true,null,1.2f));}
 System.out.printf(Locale.ROOT,"PASS %,d exact fake decoder, dimensions/config, gradient and request assertions; %,d approved reuse cases; all mixed synthetic provider requests %,d→%,d, bitmap creations %,d→%,d%n",checks,reuse,op,np,ob,nb);}
 public static void main(String[]args){verify();}
}
'''.replace('Object getContext(){return new Object(){Object getContentResolver(){return null;}};}','static class StubContext {Object getContentResolver(){return null;}} StubContext getContext(){return new StubContext();}').replace('READ',read).replace('OLD',old).replace('NEW',new.replace('getThumbnail(', 'candidateThumbnail(',1)).replace('SCALE',setup_scale.replace('        Runtime runtime = Runtime.getRuntime();','        scaleCalls++;\n        Runtime runtime = Runtime.getRuntime();'))
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'Check.java';f.write_text(h)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
 subprocess.run(['java','-cp',t,'Check'],check=True)
