from pathlib import Path
import subprocess,tempfile,sys
rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Components/VideoSeekPreviewImage.java")
candidate=(Path(sys.argv[1])/rel).read_text()
edits=[
 ("    private Runnable progressRunnable;\n    private volatile long previewCloseGeneration;", "    private Runnable progressRunnable;"),
 ("        final long closeGeneration = previewCloseGeneration;\n        webView = null;", "        webView = null;"),
 ("""                // A cancelled in-flight seek can finish after closing or reopening the preview.
                if (closeGeneration != previewCloseGeneration) {
                    return;
                }
""",""),
 ("    public void close() {\n        previewCloseGeneration++;","    public void close() {")]
# O18 adds only disposal of the unadmitted output to the existing rejection.
# Remove that disposal with the historical close guard when reconstructing O13.
if "if (bitmapFinal != null && !bitmapFinal.isRecycled())" in candidate:
    edits[2] = (edits[2][0].replace("                    return;", """                    if (bitmapFinal != null && !bitmapFinal.isRecycled()) {
                        bitmapFinal.recycle();
                    }
                    return;"""), edits[2][1])
legacy=candidate
for new,old in edits:
    assert legacy.count(new)==1
    legacy=legacy.replace(new,old)
if len(sys.argv)>2:
    assert legacy==(Path(sys.argv[2])/rel).read_text(),"non-guard changes found"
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

 static class Bitmap{static class Config{static final Config ARGB_8888=new Config();}int frame;int w,h;boolean recycled;
   Bitmap(int w,int h,int f){this.w=w;this.h=h;frame=f;}int getWidth(){return w;}int getHeight(){return h;}boolean isRecycled(){return recycled;}void recycle(){recycled=true;}}
 static class Bitmaps{static Bitmap createBitmap(int w,int h,Bitmap.Config c){allocs++;return new Bitmap(w,h,0);}}
 static class AnimatedFileDrawable{static List<AnimatedFileDrawable> all=new ArrayList<>();String path;boolean recycled,returnNull;AnimatedFileDrawable(){this(new File("initial"));}
 AnimatedFileDrawable(File file,Object... ignored){path=file.path;all.add(this);}void resetStream(boolean b){}void recycle(){recycled=true;}long getDurationMs(){return 100000;}Bitmap getFrameAtTime(long t,boolean b){decodes++;return returnNull?null:new Bitmap(640,480,(int)t);}}
 static class RectF {void set(int a,int b,int c,int d){}}
 static class Paint {void setShader(BitmapShader s){}}
 static class Canvas{Bitmap target;Canvas(Bitmap b){target=b;}void drawBitmap(Bitmap b,Object x,RectF r,Paint p){target.frame=b.frame;}void setBitmap(Bitmap b){target=b;}}
 static class Matrix{}
 static class BitmapShader{BitmapShader(Bitmap b,Shader.TileMode x,Shader.TileMode y){}void setLocalMatrix(Matrix m){}}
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
 static void must(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static void reset(){Utilities.globalQueue.tasks.clear();Ui.events.clear();}
 static void worker(){Utilities.globalQueue.tasks.remove().run();}
 static void event(){Ui.events.remove().run();}
 static PreviewRepro open(MessageObject m, Uri u,boolean quality){
    PreviewRepro v=new PreviewRepro(true);
    if(quality)v.open(m,new VideoPlayer.VideoUri(u));else v.open(m,u);
    worker();event();must(v.ready&&v.open,"actual native ready");return v;
 }
 static void run(boolean variant){
  guarded=variant;var m=new MessageObject(0);var uri=new Uri("same-uri",0);
  for(boolean quality:new boolean[]{false,true})for(int i=0;i<16;i++){
    reset();var v=open(m,uri,quality);v.setProgress(m,.2f,500);worker();
    must(Ui.events.size()==1,"old decoder posted");
    v.close();must(v.bitmapToDraw==null&&v.visibility==INVISIBLE&&!v.ready,"close state");
    event();must(variant?v.bitmapToDraw==null&&v.visibility==INVISIBLE:v.bitmapToDraw.frame==20000&&v.visibility==VISIBLE,"late callback close behavior");
    reset();v=open(m,uri,quality);v.setProgress(m,.2f,500);worker();Runnable late=Ui.events.remove();
    v.close(); // old cleanup already queued
    if(quality)v.open(m,new VideoPlayer.VideoUri(uri));else v.open(m,uri);
    worker();worker();event();must(v.ready,"same source reopened");
    // Same URI/source and same progress pixel must not permit old result.
    v.setProgress(m,.2f,500);Runnable live=v.progressRunnable;
    must(live!=null&&Utilities.globalQueue.tasks.contains(live),"new same pixel job");
    if(i%2==0){
      late.run();
      must(variant?v.progressRunnable==live&&v.bitmapToDraw==null:v.progressRunnable==null&&v.bitmapToDraw.frame==20000,"old callback before new frame");
      worker();event();
    } else {
      worker();event();Bitmap latest=v.bitmapToDraw;late.run();
      must(variant?v.bitmapToDraw==latest:v.bitmapToDraw!=latest,"old callback after accepted new frame");
    }
    must(v.bitmapToDraw!=null&&v.bitmapToDraw.frame==20000&&v.visibility==VISIBLE,"new accepted remains visible");
    reset();v=open(m,uri,quality);int dec=decodes,al=allocs;
    v.setProgress(m,.3f,500);worker();event();Bitmap accepted=v.bitmapToDraw;
    v.setProgress(m,.301f,500);must(Utilities.globalQueue.tasks.isEmpty(),"same-session same-pixel no-op");
    must(v.bitmapToDraw==accepted&&decodes==dec+1&&allocs==al+1,"same accepted and no duplicate decode");
    v.setProgress(m,.4f,500);worker();event();must(v.bitmapToDraw.frame==40000,"distinct current pixel");
    v.close();
  }
  // Even a null-result callback used to clear the newer task unconditionally.
  reset();var n=open(m,uri,false);n.fileDrawable.returnNull=true;n.setProgress(m,.2f,500);worker();Runnable nullLate=Ui.events.remove();
  n.close();n.close();n.open(m,uri);worker();worker();worker();event();n.setProgress(m,.2f,500);Runnable live=n.progressRunnable;
  nullLate.run();must(variant?n.progressRunnable==live:n.progressRunnable==null,"null-result late callback and repeated close");worker();event();
  must(n.bitmapToDraw!=null&&n.visibility==VISIBLE,"new valid result after null stale result");
  // Closed storyboard receiver cannot retain its old WebView/cache or
  // resurrect the invisible preview. Reopen the same URL to test ABA keys.
  reset();var sb=new PreviewRepro(true);var web=new PhotoViewerWebView("same-storyboard");
  sb.setProgressForYouTube(web,.3f,500);int oldGuid=sb.storyBoardsReceiver.guid;
  sb.storyBoardsReceiver.complete("same-storyboard",oldGuid);
  must(sb.visibility==VISIBLE&&sb.drawStoryBoard,"actual storyboard delegate admitted initial image");
  sb.close();must(sb.webView==null&&!sb.drawStoryBoard&&!sb.isYoutube&&sb.storyBoardsReceiver.key==null
      &&!sb.storyBoardsReceiver.loaded,"retire YouTube view and receiver cache");
  sb.storyBoardsReceiver.complete("same-storyboard",oldGuid);
  must(sb.visibility==INVISIBLE&&!sb.drawStoryBoard,"retired image callback cannot reopen preview");
  sb.setProgressForYouTube(web,.3f,500);int newGuid=sb.storyBoardsReceiver.guid;
  must(newGuid!=oldGuid,"new same URL request owns a fresh image identity");
  sb.storyBoardsReceiver.complete("same-storyboard",oldGuid);
  must(sb.visibility==INVISIBLE&&!sb.drawStoryBoard,"old same-key completion rejected after reopen");
  sb.storyBoardsReceiver.complete("same-storyboard",newGuid);
  must(sb.visibility==VISIBLE&&sb.drawStoryBoard,"new storyboard completion accepted");
  sb.close();
  // Existing same-session stale result remains unchanged; this narrow guard is not a request token.
  reset();var v=open(m,uri,false);v.setProgress(m,.2f,500);worker();
  v.setProgress(m,.4f,500);Runnable newer=v.progressRunnable;event();
  must(v.progressRunnable==null&&Utilities.globalQueue.tasks.contains(newer),"same-session limitation unchanged");
  System.out.println((variant?"PASS candidate ":"PASS historical ")+checks+" close/reopen ABA, actual seek/load, same pixel, same-session parity checks");
 }
 public static void main(String[] args){run(Boolean.parseBoolean(args[0]));}
}

'''
with tempfile.TemporaryDirectory() as td:
    p=Path(td)/"PreviewRepro.java";p.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(p)],check=True)
    subprocess.run(["java","-cp",td,"PreviewRepro","true"],check=True)
    oldJava=java
    for signature in ("public void setProgress(MessageObject messageObject, float progress, int w)", "public void close()"):
        s=candidate
        new_method=block(signature)
        s=legacy
        old_method=block(signature)
        assert oldJava.count(new_method)==1
        oldJava=oldJava.replace(new_method,old_method,1)
    assert "closeGeneration != previewCloseGeneration" not in oldJava
    assert "previewCloseGeneration++" not in oldJava
    p.write_text(oldJava)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(p)],check=True)
    subprocess.run(["java","-cp",td,"PreviewRepro","false"],check=True)
