#!/usr/bin/env python3
"""Host fixture extracts exact Java release and music binders; no Android rendering."""
from pathlib import Path
import tempfile, subprocess, sys, os, re
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root/'TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java').read_text()
def method(sig):
    a=s.index(sig); i=s.index('{',a)+1; n=1
    while n:
        n+=(s[i]=='{')-(s[i]=='}');i+=1
    return s[a:i]
body='\n'.join(method(x) for x in ('private void bindReleaseStatus()', 'private void bindNowPlaying()'))
body=body.replace('org.telegram.messenger.yumigram.util.YumiLocale','YumiLocale').replace('org.telegram.messenger.audioinfo.AudioInfo','AudioInfo')
names=sorted(set(re.findall(r'R.string.(\w+)',body)))
defs='static class R {static class string {'+''.join(f'static final int {n}={i};' for i,n in enumerate(names))+'}}'
java=r'''
import java.util.*;
import org.telegram.ui.Components.yumior.YumiorDashboardLayout;
class Motion {
 static final int HORIZONTAL=0,VERTICAL=1;
 static class View {static final int VISIBLE=0,GONE=8; String desc=""; int changes,vis,width,paddingLeft,paddingRight;
   void setContentDescription(String v){desc=v;changes++;} String getContentDescription(){return desc;}
   void setVisibility(int v){vis=v;}
   int getWidth(){return width;} int getPaddingLeft(){return paddingLeft;} int getPaddingRight(){return paddingRight;}}
 static class Paint {float measureText(String x){return x.length()*6f;}}
 static class TV extends View {String txt=""; int writes; Paint paint=new Paint();
   String getText(){return txt;} void setText(String t){txt=t;writes++;} Paint getPaint(){return paint;}
   void setLayoutParams(LayoutParams p){}}
 static class Bar extends View {int progress,writes,layoutWrites; LayoutParams params=new LayoutParams(120,3);
   int getProgress(){return progress;} void setProgress(int v){progress=v;writes++;}
   LayoutParams getLayoutParams(){return params;} void setLayoutParams(LayoutParams p){params=p;layoutWrites++;}}
 static class Copy {int orientation=VERTICAL,changes;int getOrientation(){return orientation;}
   void setOrientation(int v){orientation=v;changes++;}
   int getPaddingLeft(){return 14;} int getPaddingRight(){return 14;}}
 static class LayoutParams {static final int WRAP_CONTENT=-2;int width,height;
   LayoutParams(int a,int b){width=a;height=b;} void setMarginStart(int v){}}
 static class TextUtils {static boolean equals(Object a,Object b){return Objects.equals(a,b);}static boolean isEmpty(String s){return s==null||s.isEmpty();}}
 static class AndroidUtilities {static String formatFileSize(long n){return n+" B";}}
 static class YumiUpdateManager {
 static String CURRENT_VERSION="v1.0.38";
 static class UpdateInfo {String tagName="x", sha256="x";boolean isNewerThan(String v){return true;}}
 static class DownloadSnapshot {boolean active,paused,verifying;long total,bytes;String tag="x",sha256="x";}
 static DownloadSnapshot d=new DownloadSnapshot();static UpdateInfo getCachedUpdate(){return null;}
 static DownloadSnapshot getDownloadSnapshot(){return d;}static DownloadSnapshot getDownloadSnapshot(UpdateInfo i){return d;}
 }
 static class SnapshotResolver {YumiUpdateManager.DownloadSnapshot resolve(YumiUpdateManager.UpdateInfo i,YumiUpdateManager.DownloadSnapshot d){return d;}}
 SnapshotResolver releaseSnapshots=new SnapshotResolver();
 static class YumiLocale {static String formatString(String key,int res,Object...args) {
  if(key.endsWith("Percent"))return (key.contains("Paused")?"Paused":"Downloading")+" · "+args[0]+"%";
  if(key.endsWith("Bytes"))return key+" · "+args[0];
  return key+Arrays.toString(args);}}
 static class MessageObject {int currentAccount;float audioProgress;boolean music=true;String title="Song",artist="Artist";boolean isMusic(){return music;}String getMusicTitle(){return title;}String getMusicAuthor(){return artist;}}
 static class Bitmap {boolean isRecycled(){return false;}}
 static class AudioInfo {Bitmap getCover(){return null;}}
 static class MediaController {static MediaController m=new MediaController();static MediaController getInstance(){return m;}MessageObject track; boolean paused;MessageObject getPlayingMessageObject(){return track;}AudioInfo getAudioInfo(){return null;}boolean isMessagePaused(){return paused;}}
 static class Owner {int getCurrentAccount(){return 0;}}
 static class YumiorStyle {static boolean motionAllowed(){return false;}}
 static class Glyph {boolean pause;void setPause(boolean x,boolean animated){if(animated)throw new AssertionError("reduced motion");pause=x;}}
 TV releaseStatusView=new TV(),releaseNameView=new TV(),nowPlayingArtist=new TV(),nowPlayingTitle=new TV();
 Bar releaseProgressView=new Bar(),nowPlayingProgress=new Bar();
 View releasePanel=new View(),nowPlayingPanel=new View(),nowPlayingToggle=new View();
 Copy releaseCopy=new Copy();Owner owner=new Owner();Glyph nowPlayingGlyph=new Glyph();
 MessageObject nowPlayingBoundTrack,nowPlayingSeekTrack;boolean nowPlayingSeeking,nowPlayingBoundPaused;long nowPlayingActionGeneration;
 int width=400;float scale=1;int dashboardWidthDp(){return width;}int getWidth(){return width;}
 float effectiveTextScale(){return scale;}int dp(int n){return n;}
 String getString(int id){return id==R.string.YumiTideCheckShort?"Перевірити":id==R.string.YumiNowPlaying?"Now playing":id==R.string.AccActionPlay?"Play":id==R.string.AccActionPause?"Pause":"Label"+id;}
 void setNowPlayingCover(Bitmap c){}
 static void ck(boolean x,String s){if(!x)throw new AssertionError(s);}
 void run(){
 releaseNameView.txt="v1.0.38";
 width=393;bindReleaseStatus();ck(releaseCopy.orientation==VERTICAL,"normal 393dp release reserves stacked status");
 // A measured weighted slot is narrower than the fallback screen estimate.
 // Exercise the real binder and real layout helper, including no-op rebind.
 releasePanel.width=100;releasePanel.paddingLeft=4;releasePanel.paddingRight=6;
 bindReleaseStatus();ck(releaseCopy.orientation==VERTICAL,"measured narrow release stacks");
 ck(releaseProgressView.params.width==90,"progress width fits physical slot and padding");
 int widthWrites=releaseProgressView.layoutWrites;bindReleaseStatus();
 ck(releaseProgressView.layoutWrites==widthWrites,"unchanged measured width not rewritten");
 releasePanel.width=0;releasePanel.paddingLeft=releasePanel.paddingRight=0;
 bindReleaseStatus();ck(releaseCopy.orientation==VERTICAL&&releaseProgressView.params.width==120,"fallback width recovers without changing status geometry");
 scale=1.5f;bindReleaseStatus();ck(releaseCopy.orientation==VERTICAL,"large font idle release stacks");
 scale=1;width=400;
 var d=YumiUpdateManager.d;d.active=true;d.total=1000000;
 bindReleaseStatus();int orientation=releaseCopy.orientation, orientations=releaseCopy.changes;
 for(int p=0;p<=100;p++){d.bytes=p*10000;bindReleaseStatus();ck(releaseCopy.orientation==orientation,"known progress reflow");ck(releaseProgressView.progress==p,"known progress");}
 ck(releaseCopy.changes==orientations,"no orientation writes");
 ck(releaseStatusView.txt.endsWith("100%"),"compact percent");ck(releasePanel.desc.contains("1000000 B"),"full bytes a11y");
 ck(releaseCopy.changes==0,"no status reorientation from idle into active transfer");
 int desc=releasePanel.changes;bindReleaseStatus();ck(desc==releasePanel.changes,"redundant release description");
 width=320;bindReleaseStatus();ck(releaseCopy.orientation==VERTICAL&&releaseStatusView.txt.contains("1000000 B"),"narrow");
 width=400;scale=1.5f;bindReleaseStatus();ck(releaseCopy.orientation==VERTICAL&&releaseStatusView.txt.contains("1000000 B"),"large");
 scale=1;d.total=0;bindReleaseStatus();ck(releaseStatusView.txt.contains("1000000 B")&&!releaseStatusView.txt.contains("0%")&&releaseProgressView.vis==View.GONE,"unknown size");
 d.paused=true;d.active=false;bindReleaseStatus();ck(releaseStatusView.txt.contains("Paused"),"unknown paused");
 var m=MediaController.m;m.track=new MessageObject();bindNowPlaying();int writes=nowPlayingArtist.writes,title=nowPlayingTitle.writes,pa=nowPlayingPanel.changes,pr=nowPlayingProgress.changes;
 for(int i=1;i<=10;i++){m.track.audioProgress=i/10f;bindNowPlaying();}
 ck(writes==nowPlayingArtist.writes&&title==nowPlayingTitle.writes&&pa==nowPlayingPanel.changes&&pr==nowPlayingProgress.changes,"duplicate same track binding");
 ck(nowPlayingProgress.progress==1000,"live progress");m.paused=true;bindNowPlaying();ck(nowPlayingToggle.desc.equals("Play")&&!nowPlayingGlyph.pause,"pause change");
 ck(nowPlayingTitle.txt.equals("Song")&&nowPlayingArtist.txt.equals("Artist"),"actual metadata no eyebrow");
 m.track.title="changed";bindNowPlaying();ck(nowPlayingTitle.txt.equals("changed")&&nowPlayingArtist.txt.equals("Artist"),"title metadata change");
 m.track.artist="long Artist "+"x".repeat(300);bindNowPlaying();ck(nowPlayingArtist.txt.equals(m.track.artist)&&nowPlayingPanel.desc.contains(m.track.artist),"full artist metadata retained for accessibility");
 m.track.title=null;bindNowPlaying();ck(nowPlayingTitle.txt.equals(m.track.artist)&&nowPlayingArtist.txt.isEmpty(),"artist supplies missing title without duplication");
 m.track.artist=null;bindNowPlaying();ck(nowPlayingTitle.txt.equals(getString(R.string.Music))&&nowPlayingArtist.txt.isEmpty(),"localized no-metadata fallback");
 m.track.title="Only title";bindNowPlaying();ck(nowPlayingTitle.txt.equals("Only title")&&nowPlayingArtist.txt.isEmpty(),"missing artist preserves actual title");
 nowPlayingSeeking=true;nowPlayingSeekTrack=m.track;var prior=m.track;m.track=new MessageObject();bindNowPlaying();
 ck(nowPlayingSeekTrack==null&&nowPlayingSeeking,"transition invalidates old drag");m.track=prior;bindNowPlaying();ck(nowPlayingSeekTrack==null,"A B A drag");
 System.out.println("PASS exact extracted release/motion binders: 101 progress states; full bytes in a11y and narrow/large/unknown; 10 unchanged polls; pause and track metadata/seek ownership");
 }
 public static void main(String[]a){new Motion().run();}
'''
with tempfile.TemporaryDirectory() as tmp:
 p=Path(tmp)/'Motion.java';p.write_text(java+defs+'\n'+body+'\n}')
 layout=root/'TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorDashboardLayout.java'
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(layout),str(p)],check=True)
 subprocess.run([os.environ.get('JAVA','java'),'-cp',tmp,'Motion'],check=True)
