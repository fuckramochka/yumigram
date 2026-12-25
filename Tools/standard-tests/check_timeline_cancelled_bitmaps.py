#!/usr/bin/env python3
"""Exact two native timeline reloadFrames/task methods; fake owned bitmaps/retriever and AsyncTask finish.
No Android execution, actual media, GPU or user files. Actual source inverse preserves successful render/scheduling.
"""
from pathlib import Path
import subprocess,tempfile,sys
rel=Path("TMessagesProj/src/main/java/org/telegram/ui/Components")
root=Path(sys.argv[1])
names=["VideoTimelineView.java","VideoTimelinePlayView.java"]
after_old='''                    bitmap = mediaMetadataRetriever.getFrameAtTime(frameTimeOffset * frameNum * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    if (isCancelled()) {
                        return null;
                    }'''
after_new='''                    bitmap = mediaMetadataRetriever.getFrameAtTime(frameTimeOffset * frameNum * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    if (isCancelled()) {
                        if (bitmap != null && !bitmap.isRecycled()) {
                            bitmap.recycle();
                        }
                        return null;
                    }'''
cancel='''            @Override
            protected void onCancelled(Bitmap bitmap) {
                // This result was produced by this task and was never admitted to frames.
                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
            }

'''
def block(s,sig):
    a=s.index(sig);b=s.index("{",a)+1;n=1
    while n:n+=(s[b]=="{")-(s[b]=="}");b+=1
    return s[a:b]
sources={}
for name in names:
    s=(root/rel/name).read_text()
    assert s.count(after_new)==s.count(cancel)==1
    old=s.replace(after_new,after_old).replace(cancel,"")
    if len(sys.argv)>2:
        assert old==(Path(sys.argv[2])/rel/name).read_text()
    sources[name]=(block(s,"private void reloadFrames(int frameNum)"),block(old,"private void reloadFrames(int frameNum)"))
java=r'''
import java.util.*;
class TimelineFixture {
 static int checks,calls,allocations,recycles,cancelTiming;
 static List<Bitmap> fresh=new ArrayList<>(),scaled=new ArrayList<>();
 static AsyncTask<Integer,Integer,Bitmap> running;
 static List<String> trace=new ArrayList<>();
 static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class AsyncTask<P,U,R> {
    static final Object THREAD_POOL_EXECUTOR=new Object();
    P[] params;boolean cancelled;boolean done;R result;int executions,posts,cancels;
    protected R doInBackground(P... p){return null;}
    protected void onPostExecute(R r){}
    protected void onCancelled(R r){}
    boolean isCancelled(){return cancelled;}
    void cancel(boolean b){cancelled=true;}
    void executeOnExecutor(Object pool,P... p){check(pool==THREAD_POOL_EXECUTOR,"same executor");params=p;executions++;}
    void work(){running=(AsyncTask<Integer,Integer,Bitmap>)this;result=doInBackground(params);done=true;running=null;}
    // AOSP AsyncTask.finish invokes exactly one branch according to cancellation.
    void finish(){check(done,"worker completed");if(cancelled){cancels++;onCancelled(result);}else{posts++;onPostExecute(result);}}
 }
 static class Bitmap{
   int w,h,config; boolean recycled,shared;
   Bitmap(int w,int h,int config){this.w=w;this.h=h;this.config=config;}
   static Bitmap createBitmap(int w,int h,int config){if(cancelTiming==8)throw new IllegalStateException("scale");allocations++;var b=new Bitmap(w,h,config);scaled.add(b);trace.add("allocate:"+w+":"+h+":"+config);return b;}
   int getWidth(){return w;}int getHeight(){return h;}int getConfig(){return config;}
   boolean isRecycled(){return recycled;}
   void recycle(){check(!recycled&&!shared,"task-owned recycle exactly once");recycled=true;recycles++;}
 }
 static class Canvas{
   Bitmap target;Canvas(Bitmap b){target=b;}
   void drawBitmap(Bitmap b,Rect src,Rect dst,Paint p){
     check(!b.recycled&&!target.recycled,"both live during scaling");trace.add("draw:"+src+":"+dst+":"+(p!=null));
     if(cancelTiming==3)running.cancel(true);
   }
 }
 static class Paint{static final int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2;Paint(int f){}}
 record Rect(int a,int b,int c,int d){}
 static class AndroidUtilities{static int dp(float v){return (int)Math.ceil(v);}}
 static int dp(float v){return AndroidUtilities.dp(v);}
 static class Utilities{static float clamp(float v,float max,float min){return Math.max(min,Math.min(max,v));}}
 static class MediaMetadataRetriever{
   static final int OPTION_CLOSEST_SYNC=2;
   Bitmap getFrameAtTime(long t,int o){
     calls++;trace.add("decode:"+t+":"+o);
     if(cancelTiming==7)throw new IllegalStateException("decode");
     if(cancelTiming==6)return null;
     Bitmap b=new Bitmap(1920,1080,1);fresh.add(b);
     if(cancelTiming==2)running.cancel(true);
     return b;
   }
 }
 static class FileLog{static void e(Exception e){trace.add("log:"+e.getMessage());}}
 static class BitmapFrame{Bitmap bitmap;BitmapFrame(Bitmap b){bitmap=b;}}
 interface Owner{
   AsyncTask<Integer,Integer,Bitmap> task();void start(int n);int count();Bitmap frame();int redraws();boolean retainedShared();
 }
'''
common=r'''
 MediaMetadataRetriever mediaMetadataRetriever=new MediaMetadataRetriever();
 int frameWidth,frameHeight,framesToLoad;long frameTimeOffset,videoLength=10000;
 int videoWidth=1920,videoHeight=1080;boolean isRoundFrames,framesLoaded;int invalidates;
 AsyncTask<Integer,Integer,Bitmap> currentTask;
 int getMeasuredWidth(){return 248;}void invalidate(){invalidates++;}
 public AsyncTask<Integer,Integer,Bitmap> task(){return currentTask;}
 public void start(int n){reloadFrames(n);}public int count(){return frames.size();}
 public int redraws(){return invalidates;}
'''
for name,(new,old) in sources.items():
    play="Play" in name
    fields=("ArrayList<BitmapFrame> frames=new ArrayList<>(); public Bitmap frame(){return frames.isEmpty()?null:frames.get(0).bitmap;} public boolean retainedShared(){return true;}"
            if play else "ArrayList<Bitmap> frames=new ArrayList<>(),keyframes=new ArrayList<>(); public Bitmap frame(){return frames.isEmpty()?null:frames.get(0);} public boolean retainedShared(){return true;}")
    for kind,method in [("Old",old),("New",new)]:
        clazz=kind+("Play" if play else "Voice")
        java+="static class "+clazz+" implements Owner{"+common+fields+method+"}\n"
java+=r'''
 static void reset(int timing){calls=allocations=recycles=0;cancelTiming=timing;fresh.clear();scaled.clear();trace.clear();}
 static Owner make(boolean play,boolean candidate){return play?(candidate?new NewPlay():new OldPlay()):(candidate?new NewVoice():new OldVoice());}
 static List<String> scenario(boolean play,boolean candidate,int timing){
    reset(timing);Owner v=make(play,candidate);v.start(0);var t=v.task();check(t.executions==1,"one queued task");
    if(timing==1||timing==5)t.cancel(true);if(timing==5)t.done=true;else t.work();
    if(timing==4||timing==8)t.cancel(true); // scaled result returned before UI admission
    t.finish();
    if(timing==1||timing==5){check(calls==0&&recycles==0&&v.count()==0,"cancel before decode or worker creation");}
    else if(timing==2){
      check(fresh.size()==1&&allocations==0&&v.count()==0&&t.cancels==1,"cancel after fresh decode");
      check(fresh.get(0).recycled==candidate&&recycles==(candidate?1:0),"post-decode ownership");
    } else if(timing==3||timing==4){
      check(fresh.size()==1&&scaled.size()==1&&fresh.get(0).recycled,"normal original recycling");
      check(scaled.get(0).recycled==candidate&&recycles==(candidate?2:1),"unadmitted scaled cancellation");
      check(v.count()==0&&v.redraws()==0&&t.cancels==1&&v.task()==t,"cancel no new frame/next task");
    } else if(timing==8){
      check(fresh.size()==1&&scaled.isEmpty()&&v.count()==0&&t.cancels==1,"scale throws, returned raw result canceled");
      check(fresh.get(0).recycled==candidate&&recycles==(candidate?1:0),"task-owned raw fallback not admitted");
    } else {
      check(v.count()==1&&v.redraws()==1&&t.posts==1&&v.task()!=t,"native success or null admission and chain");
      if(timing==6||timing==7)check(v.frame()==null&&recycles==0,"null/error native semantics");
      else check(v.frame()==scaled.get(0)&&!v.frame().recycled&&fresh.get(0).recycled&&recycles==1,"accepted scaled frame live, original released");
    }
    return new ArrayList<>(trace);
 }
 public static void main(String[] args){
   for(boolean play:new boolean[]{false,true})for(int i=0;i<32;i++)for(int t:new int[]{0,1,2,3,4,5,6,7,8}){
      var old=scenario(play,false,t);var next=scenario(play,true,t);check(old.equals(next),"exact decoder/allocation/draw trace unchanged");
   }
   // Existing shared keyframes path returns before AsyncTask construction; not recycled by new hooks.
   reset(0);NewVoice v=new NewVoice();Bitmap shared=new Bitmap(40,40,1);shared.shared=true;v.keyframes.add(shared);v.start(0);
   check(v.task()==null&&v.count()>0&&v.frame()==shared&&!shared.recycled&&calls==0&&recycles==0,"shared keyframe untouched");
   System.out.println("PASS "+checks+" timeline task ownership/cancel/native geometry and scheduling assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"TimelineFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"TimelineFixture"],check=True)
