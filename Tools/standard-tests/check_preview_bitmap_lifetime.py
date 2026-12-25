#!/usr/bin/env python3
"""Exact native scrub setProgress/close/load methods with synthetic task-owned bitmap and software Canvas traces.
No Android/media/file execution. Test historical disposal failures and O18 local release, not broader session ownership.
"""
from pathlib import Path
import subprocess,tempfile,sys
rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Components/VideoSeekPreviewImage.java")
candidate=(Path(sys.argv[1])/rel).read_text()
old_resize='                try {\n                    Bitmap backgroundBitmap = Bitmaps.createBitmap(width, height, Bitmap.Config.ARGB_8888);\n                    dstR.set(0, 0, width, height);\n                    Canvas canvas = new Canvas(backgroundBitmap);\n                    canvas.drawBitmap(bitmap, null, dstR, paint);\n                    canvas.setBitmap(null);\n                    bitmap = backgroundBitmap;\n                } catch (Throwable ignore) {\n                    bitmap = null;\n                }'
new_resize='                // getFrameAtTime returns a fresh caller-owned bitmap, not a decoder buffer.\n                final Bitmap decodedBitmap = bitmap;\n                Bitmap backgroundBitmap = null;\n                try {\n                    backgroundBitmap = Bitmaps.createBitmap(width, height, Bitmap.Config.ARGB_8888);\n                    dstR.set(0, 0, width, height);\n                    Canvas canvas = new Canvas(backgroundBitmap);\n                    try {\n                        canvas.drawBitmap(decodedBitmap, null, dstR, paint);\n                    } finally {\n                        canvas.setBitmap(null);\n                    }\n                    bitmap = backgroundBitmap;\n                } catch (Throwable ignore) {\n                    bitmap = null;\n                    if (backgroundBitmap != null && backgroundBitmap != decodedBitmap && !backgroundBitmap.isRecycled()) {\n                        backgroundBitmap.recycle();\n                    }\n                } finally {\n                    if (decodedBitmap != bitmap && !decodedBitmap.isRecycled()) {\n                        decodedBitmap.recycle();\n                    }\n                }'
old_guard='                if (closeGeneration != previewCloseGeneration) {\n                    return;\n                }'
new_guard='                if (closeGeneration != previewCloseGeneration) {\n                    if (bitmapFinal != null && !bitmapFinal.isRecycled()) {\n                        bitmapFinal.recycle();\n                    }\n                    return;\n                }'
assert candidate.count(new_resize)==candidate.count(new_guard)==1
legacy=candidate.replace(new_resize,old_resize).replace(new_guard,old_guard)
if len(sys.argv)>2:
    assert legacy==(Path(sys.argv[2])/rel).read_text(),"non-lifetime edit detected"
s=candidate
def block(a):
 i=s.index(a); j=s.index("{",i)+1; n=1
 while n:
  n+=(s[j]=="{")-(s[j]=="}");j+=1
 return s[i:j]
java=r'''
import java.util.*;
class PreviewRepro {
 static boolean guarded; static final int VISIBLE=0,INVISIBLE=4;static int frames,allocs,decodes;
 static int failure,w=640,h=480;static boolean alias;static Bitmap decoded,scaled;
 static int detachCalls,rawDisposals,scaledDisposals;static java.util.List<String> trace=new java.util.ArrayList<>();
 static class Ui {static ArrayDeque<Runnable> events=new ArrayDeque<>();}
 static class AndroidUtilities {static void runOnUIThread(Runnable r){Ui.events.add(r);} static String formatShortDuration(int n){return ""+n;}}
 static class Queue {ArrayDeque<Runnable> tasks=new ArrayDeque<>();void cancelRunnable(Runnable r){tasks.remove(r);}void postRunnable(Runnable r){tasks.add(r);}}
 static class Utilities {static Queue globalQueue=new Queue();static int parseInt(String s){return Integer.parseInt(s);}static long parseLong(String s){return Long.parseLong(s);}static byte[] hexToBytes(String s){return new byte[0];}}
 static class MessageObject{int currentAccount;MessageObject(int a){currentAccount=a;}MessageObject(){this(0);}}
 static class TLRPC{
  static class Document{long access_hash,id,size;int dc_id;String mime_type;byte[] file_reference;ArrayList<Object> attributes=new ArrayList<>();}
  static class TL_document extends Document{}
  static class TL_documentAttributeFilename{String file_name;}
  static class TL_documentAttributeVideo{}
 }
 static class Uri {String path;int account;Uri(String p,int a){path=p;account=a;}String getScheme(){return "file";}String getPath(){return path;}String getQueryParameter(String k){return k.equals("account")?""+account:"0";}}
 static class File{String path;File(String a){path=a;}File(File a,String b){path=a.path+"/"+b;}String getAbsolutePath(){return path;}}
 static class VideoPlayer{static class VideoUri{Uri uri;TLRPC.Document document=new TLRPC.Document();boolean cached=true;VideoUri(Uri u){uri=u;}boolean isCached(){return cached;}}}
 static class UserConfig{static int selectedAccount;}
 static class FileLog{static void e(Exception e){}}
 static class FileLoader{static final int PRIORITY_NORMAL=1,MEDIA_DIR_CACHE=2;static FileLoader getInstance(int a){return new FileLoader();}Object getParentObject(int r){return null;}static String getAttachFileName(TLRPC.Document d){return "stub";}boolean isLoadingFile(String s){return false;}static File getDirectory(int a){return new File("cache");}File getPathToAttach(TLRPC.Document d,boolean b){return new File("stub");}}
 static class PhotoViewerWebView{String key;PhotoViewerWebView(String k){key=k;}long getVideoDuration(){return 100000;}String getYoutubeStoryboard(int p){return key;}int getYoutubeStoryboardImageCount(int p){return 25;}int getYoutubeStoryboardImageIndex(int p){return p%25;}}

 static class Drawable{} static class ImageLocation{static Object getForDocument(Object d){return d;}}
 static class ImageReceiver {
   interface Delegate{void got(ImageReceiver r,boolean set,boolean thumb,boolean memCache);}
   Delegate delegate;String key;int guid;boolean loaded;
   void setDelegate(Delegate d){delegate=d;}
   void setImage(Object... a){String k=String.valueOf(a[0]);if(!Objects.equals(key,k)){key=k;guid++;loaded=false;}if(delegate!=null)delegate.got(this,loaded,false,false);}
   void setImageBitmap(Drawable d){key=null;guid++;loaded=false;if(delegate!=null)delegate.got(this,false,true,false);}
   void complete(String k,int g){if(key==null||!key.equals(k)||g!=guid)return;loaded=true;if(delegate!=null)delegate.got(this,true,false,false);}
   int getBitmapWidth(){return 500;}int getBitmapHeight(){return 500;}
 }
 static class StoryBoardFrame{double pts;int left,top;StoryBoardFrame(double p,int l,int t){pts=p;left=l;top=t;}}

 static class Bitmap{static class Config{static final Config ARGB_8888=new Config();}int frame;int w,h;boolean recycled;boolean raw;int releaseCount;
   Bitmap(int w,int h,int f){this.w=w;this.h=h;frame=f;}int getWidth(){return w;}int getHeight(){return h;}boolean isRecycled(){return recycled;}void recycle(){must(!recycled,"no double recycle");recycled=true;releaseCount++;if(raw)rawDisposals++;else scaledDisposals++;}}
 static class Bitmaps{static Bitmap createBitmap(int w,int h,Bitmap.Config c){allocs++;trace.add("alloc:"+w+":"+h);if(failure==1)throw new IllegalStateException("create");scaled=alias?decoded:new Bitmap(w,h,0);return scaled;}}
 static class AnimatedFileDrawable{static List<AnimatedFileDrawable> all=new ArrayList<>();String path;boolean recycled,returnNull;AnimatedFileDrawable(){this(new File("initial"));}
 AnimatedFileDrawable(File file,Object... ignored){path=file.path;all.add(this);}void resetStream(boolean b){}void recycle(){recycled=true;}long getDurationMs(){return 100000;}Bitmap getFrameAtTime(long t,boolean b){decodes++;if(returnNull)return null;decoded=new Bitmap(w,h,(int)t);decoded.raw=true;trace.add("decode:"+t+":"+w+":"+h);return decoded;}}
 static class RectF {void set(int a,int b,int c,int d){trace.add("rect:"+a+":"+b+":"+c+":"+d);}}
 static class Paint {void setShader(BitmapShader s){}}
 static class Canvas{Bitmap target;Canvas(Bitmap b){if(failure==2)throw new IllegalStateException("canvas");target=b;}void drawBitmap(Bitmap b,Object x,RectF r,Paint p){must(!b.recycled&&!target.recycled,"copy before release");trace.add("draw");if(failure==3)throw new IllegalStateException("draw");target.frame=b.frame;}void setBitmap(Bitmap b){detachCalls++;trace.add("detach");must(!decoded.recycled&&!target.recycled,"detach before release");if(failure==4)throw new IllegalStateException("detach");target=b;}}
 static class Matrix{}
 static class BitmapShader{BitmapShader(Bitmap b,Shader.TileMode x,Shader.TileMode y){must(!b.recycled,"admit live scaled output");}void setLocalMatrix(Matrix m){}}
 static class Shader{enum TileMode{CLAMP}}
 static class ViewGroup{static class LayoutParams{int width,height;}}
 static class TextPaint{float measureText(String t){return t.length();}}
 PhotoViewerWebView webView;Uri videoUri;ArrayList<StoryBoardFrame> storyBoardMap;boolean isYoutube,drawStoryBoard,isQualities;
 int ytImageX,ytImageY,ytImageWidth,ytImageHeight,storyBoardFrameWidth=100,storyBoardFrameHeight=100;
 int onReadyCalls;Runnable delegateReady=()->onReadyCalls++; interface Ready{void onReady();} Ready delegate=()->onReadyCalls++;

 long duration=100000,storyBoardPictureDocId,storyBoardMapDocId;String downloadingStoryBoardMapFilename;
 Object downloadingStoryboardMapDocument;double lastPosition;ImageReceiver storyBoardsReceiver=new ImageReceiver();
 Runnable progressRunnable,loadRunnable;float pendingProgress;int pixelWidth,currentPixel=-1;
 AnimatedFileDrawable fileDrawable=new AnimatedFileDrawable();Bitmap bitmapToDraw,bitmapToRecycle;BitmapShader bitmapShader;
 Matrix matrix=new Matrix();RectF dstR=new RectF();Paint paint=new Paint(),bitmapPaint=new Paint();
 TextPaint textPaint=new TextPaint();String frameTime;int timeWidth;
 volatile long previewCloseGeneration;int visibility=INVISIBLE;ViewGroup.LayoutParams params=new ViewGroup.LayoutParams();boolean ready=true,open=true;
 void invalidate(){}void requestLayout(){}int getVisibility(){return visibility;}void setVisibility(int v){visibility=v;}
 ViewGroup.LayoutParams getLayoutParams(){return params;}void listen(int n){}int dp(int n){return n;}
 TLRPC.Document findDocumentById(MessageObject m,long id){return id==77?new TLRPC.Document():null;}
 PreviewRepro(boolean empty){if(empty){fileDrawable=null;ready=false;open=false;}installStoryboardDelegate();}
 PreviewRepro(){this(false);}

'''
java+=block("public void setProgress(MessageObject messageObject, float progress, int w)")+"\n"+block("public void close()")+"\n"+block("public void setProgressForYouTube(")+"\n"+block("public void open(MessageObject messageObject, Uri uri)")+"\n"+block("public void open(MessageObject messageObject, VideoPlayer.VideoUri qualityUri)")
delegate=block("storyBoardsReceiver.setDelegate((imageReceiver, set, thumb, memCache) ->")
java+="void installStoryboardDelegate(){"+delegate+");}"
java+=r'''
 static int checks;
 static void must(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 static void reset(){Utilities.globalQueue.tasks.clear();Ui.events.clear();decoded=scaled=null;trace.clear();detachCalls=rawDisposals=scaledDisposals=0;failure=0;alias=false;}
 static void worker(){Utilities.globalQueue.tasks.remove().run();}
 static void event(){Ui.events.remove().run();}
 static java.util.List<String> scenario(boolean variant,int f,int width,int height,boolean same,boolean close){
    reset();failure=f;w=width;h=height;alias=same;var v=new PreviewRepro();var m=new MessageObject();
    v.setProgress(m,.2f,500);worker();must(decoded!=null,"decoded fresh local");
    boolean success=f==0;
    if(same&&success)must(!decoded.recycled,"aliased accepted output not released prematurely");
    else must(decoded.recycled==variant&&decoded.releaseCount==(variant?1:0),"raw local released");
    if(f>=2&&!same)must(scaled!=null&&scaled.recycled==variant&&scaled.releaseCount==(variant?1:0),"failed distinct output released");
    if(f==1)must(scaled==null,"create failed before output");
    if(f==3)must(detachCalls==(variant?1:0),"draw failure attempts detach only candidate");
    else if(f==2||f==1)must(detachCalls==0,"canvas not constructed");
    else must(detachCalls==1,"normal/detach error attempts detach");
    if(close){v.close();var newer=v.progressRunnable;event();must(v.progressRunnable==newer&&v.bitmapToDraw==null&&v.visibility==INVISIBLE,"existing close guard no admission/mutation");
      if(success)must(scaled.recycled==variant&&scaled.releaseCount==(variant?1:0),"unadmitted close-epoch output cleanup");}
    else {event();
      if(success){must(v.bitmapToDraw==scaled&&!scaled.recycled&&v.visibility==VISIBLE,"active accepted output retained");must(scaled.frame==20000,"copied frame content");}
      else must(v.bitmapToDraw==null&&v.visibility==INVISIBLE,"failure original null result");
      if(same&&f>0)must(rawDisposals==(variant?1:0)&&scaledDisposals==0,"alias failure exactly once");
    }
    return trace.stream().filter(t->!t.equals("detach")).toList();
 }
 public static void main(String[] args){
   boolean variant=Boolean.parseBoolean(args[0]);
   for(int i=0;i<16;i++)for(int[] dims:new int[][]{{640,480},{480,640},{1000,1000},{50,100}})for(int f=0;f<5;f++)for(boolean close:new boolean[]{false,true})for(boolean same:new boolean[]{false,true}){
     if(same&&f==1)continue;
     var t=scenario(variant,f,dims[0],dims[1],same,close);
     int side=200,ww=dims[0],hh=dims[1];if(ww>hh){float s=ww/(float)side;ww=side;hh/=s;}else{float s=hh/(float)side;hh=side;ww/=s;}
     must(t.contains("decode:20000:"+dims[0]+":"+dims[1])&&t.contains("alloc:"+ww+":"+hh),"exact decode time and scaled dimensions");
     if(f!=1)must(t.contains("rect:0:0:"+ww+":"+hh),"exact destination rect");
   }
   reset();var v=new PreviewRepro();v.fileDrawable.returnNull=true;v.setProgress(new MessageObject(),.3f,500);worker();event();
   must(decoded==null&&scaled==null&&rawDisposals==0&&scaledDisposals==0,"null decoder no disposal or admission");
   // Close rejection never touches already admitted bitmap or newer request.
   reset();v=new PreviewRepro();var m=new MessageObject();v.setProgress(m,.1f,500);worker();event();Bitmap admitted=v.bitmapToDraw;
   v.setProgress(m,.2f,500);worker();Bitmap oldOutput=scaled;v.close();v.setProgress(m,.3f,500);Runnable newRequest=v.progressRunnable;event();
   must(!admitted.recycled&&v.progressRunnable==newRequest&&oldOutput.recycled==variant,"old unadmitted only, no new token/old admitted release");
   System.out.println((variant?"PASS candidate ":"PASS historical ")+checks+" exact scrub bitmap ownership/geometry/close/failure assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    p=Path(td)/"PreviewRepro.java";p.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(p)],check=True)
    subprocess.run(["java","-cp",td,"PreviewRepro","true"],check=True)
    s=candidate
    new_method=block("public void setProgress(MessageObject messageObject, float progress, int w)")
    s=legacy
    old_method=block("public void setProgress(MessageObject messageObject, float progress, int w)")
    assert java.count(new_method)==1
    p.write_text(java.replace(new_method,old_method,1))
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(p)],check=True)
    subprocess.run(["java","-cp",td,"PreviewRepro","false"],check=True)
