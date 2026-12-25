#!/usr/bin/env python3
"""Exact Story TimelineView.VideoThumbsLoader load/retrieve/receive/destroy.
Synthetic theme/UI queues, owned fake bitmaps only. No actual media/files/Android renderer.
"""
from pathlib import Path
import subprocess,tempfile,sys
rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder/TimelineView.java")
src=(Path(sys.argv[1])/rel).read_text()
old='''        private void receiveFrame(Bitmap bitmap) {
            if (!loading || destroyed) {
                return;
            }'''
new='''        private void receiveFrame(Bitmap bitmap) {
            if (!loading || destroyed) {
                // retrieveFrame creates this result; it has not been admitted to frames.
                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
                return;
            }'''
assert src.count(new)==1
legacy=src.replace(new,old)
if len(sys.argv)>2:
    assert legacy==(Path(sys.argv[2])/rel).read_text(),"non-lifetime edit found"
def method(s,sig,start=0):
    a=s.index(sig,start);b=s.index("{",a)+1;n=1
    while n:n+=(s[b]=="{")-(s[b]=="}");b+=1
    return s[a:b]
def extract(s):
    start=s.index("private class VideoThumbsLoader {")
    a=method(s,"public void load()",start);b=method(s,"private void retrieveFrame()",start);c=method(s,"private void receiveFrame(",start);d=method(s,"public void destroy()",start)
    assert b.count("receiveFrame(finalBitmap)")==1
    assert s.count("receiveFrame(finalBitmap)")==1 and s.count("private void receiveFrame(")==1
    assert s.count("receiveFrame(")==3  # sole call, declaration, one lifecycle comment
    return "\n".join((a,b,c,d))
java=r'''
import java.util.*;
class StoryTimelineFixture {
 static int checks,decodes,allocs,recycles,releaseCalls,mode;
 static int rawW=640,rawH=480;
 static Bitmap raw,scaled;static List<String> trace=new ArrayList<>();
 static void check(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 static class Queue{
    Deque<Runnable> tasks=new ArrayDeque<>();
    void cancelRunnable(Runnable r){tasks.remove(r);} // method refs are not assumed identical
    void postRunnable(Runnable r){tasks.add(r);}
 }
 static class Utilities{static Queue themeQueue=new Queue();}
 static class AndroidUtilities{static Queue ui=new Queue();static void runOnUIThread(Runnable r){ui.tasks.add(r);}}
 static class Bitmap {
   static class Config{static final Config ARGB_8888=new Config();}
   int w,h;boolean recycled;int releases;
   Bitmap(int w,int h){this.w=w;this.h=h;}
   int getWidth(){return w;}int getHeight(){return h;}
   boolean isRecycled(){return recycled;}
   void recycle(){check(!recycled,"one owner recycle");recycled=true;releases++;recycles++;}
   static Bitmap createBitmap(int w,int h,Config c){trace.add("allocate:"+w+":"+h);allocs++;if(mode==2)throw new IllegalStateException("scale");return scaled=new Bitmap(w,h);}
 }
 static class Paint{static final int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2;Paint(int f){}}
 record Rect(int l,int t,int r,int b){}
 static class Path{
   enum Direction{CW} void rewind(){}void addCircle(float x,float y,float r,Direction d){trace.add("circle:"+x+":"+y+":"+r);}
 }
 static class Canvas{
    Bitmap dst;Canvas(Bitmap b){dst=b;}
    void clipPath(Path p){trace.add("clip");}
    void drawBitmap(Bitmap b,Rect s,Rect d,Paint p){check(!b.recycled&&!dst.recycled,"draw live");trace.add("draw:"+s+":"+d);if(mode==3)throw new IllegalStateException("draw");}
 }
 static class MediaMetadataRetriever {
    static final int OPTION_CLOSEST_SYNC=2;boolean released;
    Bitmap getFrameAtTime(long t,int o){decodes++;trace.add("decode:"+t+":"+o);if(mode==1)return null;if(mode==4)throw new IllegalStateException("decode");return raw=new Bitmap(rawW,rawH);}
    void release(){releaseCalls++;released=true;}
 }
 static class FileLog{static void e(Exception e){trace.add("log:"+e.getMessage());}}
 static class BitmapFrame{Bitmap bitmap;BitmapFrame(Bitmap b){bitmap=b;}}
 interface Owner {
   void load();void destroy();void retrieve();void notLoading();int count();int redraws();Bitmap frame();boolean loading();boolean destroyed();
 }
'''
common=r'''
 long duration=10000,frameIterator=1000,nextFrame=-1000;int count=10,frameWidth=90,frameHeight=38;
 ArrayList<BitmapFrame> frames=new ArrayList<>();MediaMetadataRetriever metadataRetriever=new MediaMetadataRetriever();
 boolean isRound,destroyed,loading;int invalidates;final Paint bitmapPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);Path clipPath;
 void invalidate(){invalidates++;}
 public void retrieve(){retrieveFrame();}public void notLoading(){loading=false;}public int count(){return frames.size();}
 public Bitmap frame(){return frames.isEmpty()?null:frames.get(0).bitmap;}
 public int redraws(){return invalidates;}public boolean loading(){return loading;}public boolean destroyed(){return destroyed;}
'''
java+="static class Old implements Owner{Old(boolean r){isRound=r;}"+common+extract(legacy)+"}\n"
java+="static class New implements Owner{New(boolean r){isRound=r;}"+common+extract(src)+"}\n"
java+=r'''
 static void reset(int m){mode=m;raw=scaled=null;decodes=allocs=recycles=releaseCalls=0;trace.clear();Utilities.themeQueue.tasks.clear();AndroidUtilities.ui.tasks.clear();}
 static void worker(){Utilities.themeQueue.tasks.remove().run();}
 static void event(){AndroidUtilities.ui.tasks.remove().run();}
 static Owner make(boolean n,boolean round){return n?new New(round):new Old(round);}
 static List<String> scenario(boolean variant,boolean round,int m,int close){
   reset(m);Owner v=make(variant,round);v.load();mustQueued(v);worker();
   Bitmap result=m==1||m==4?null:m==0?scaled:raw;
   check(AndroidUtilities.ui.tasks.size()==1,"one local output posted");
   if(close==1)v.destroy();else if(close==2)v.notLoading();
   boolean reject=close!=0;
   event();
   if(reject){
     check(v.count()==0&&v.redraws()==0,"late rejection no admission/render");
     if(result!=null)check(result.recycled==variant&&result.releases==(variant?1:0),"unadmitted fresh result disposed only candidate");
     if(close==1)check(releaseCalls==1&&v.destroyed(),"destroy route unchanged");
     else check(releaseCalls==0&&!v.destroyed()&&!v.loading(),"nonloading route unchanged");
   } else {
     check(v.count()==1&&v.frame()==result&&v.redraws()==1&&!v.loading(),"normal admission unchanged");
     if(result!=null)check(!result.recycled,"accepted live");
     v.destroy();if(result!=null)check(result.recycled&&result.releases==1,"existing admitted destroy releases once");
   }
   if(m==0)check(raw.recycled&&raw.releases==1,"source raw existing normal disposal");
   if(m==3)check(scaled!=null&&!scaled.recycled,"preexisting failed-scale scratch outside scope");
   return new ArrayList<>(trace);
 }
 static void mustQueued(Owner o){check(o.loading()&&Utilities.themeQueue.tasks.size()==1,"native queue schedule");}
 public static void main(String[] args)throws Exception{
   for(boolean round:new boolean[]{false,true})for(int[] dims:new int[][]{{640,480},{480,640},{1000,1000}})for(int i=0;i<16;i++)
   for(int m=0;m<5;m++)for(int reject=0;reject<3;reject++){
     rawW=dims[0];rawH=dims[1];
     var old=scenario(false,round,m,reject);var candidate=scenario(true,round,m,reject);
     check(old.equals(candidate),"decode/scale/round clip/geometry/error trace parity");
   }
   // Track replacement: old callback cannot touch fresh new owner's accepted result.
   reset(0);Owner old=make(true,false),next=make(true,true);old.load();worker();Bitmap stale=scaled;Runnable delayed=AndroidUtilities.ui.tasks.remove();
   old.destroy();next.load();worker();Bitmap live=scaled;event();delayed.run();
   check(stale.recycled&&stale.releases==1&&!live.recycled&&next.frame()==live&&old.count()==0,"retired loader cannot release another loader's accepted bitmap");
   next.destroy();check(live.recycled&&live.releases==1,"new owner existing cleanup");
   // Defensive already-recycled/null late inputs do not double release (real producer always fresh).
   New guard=new New(false);guard.destroy();Bitmap already=new Bitmap(1,1);already.recycle();
   var receive=New.class.getDeclaredMethod("receiveFrame",Bitmap.class);receive.setAccessible(true);
   receive.invoke(guard,already);receive.invoke(guard,(Object)null);
   check(already.releases==1&&guard.count()==0&&guard.redraws()==0,"defensive rejected input guards");
   System.out.println("PASS "+checks+" exact story timeline late rejection/owner/clip/queue assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"StoryTimelineFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"StoryTimelineFixture"],check=True)
