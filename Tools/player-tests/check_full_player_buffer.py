#!/usr/bin/env python3
"""Execute full-player buffer identity and cached-file completion without a device."""
import argparse
import os
import pathlib
import subprocess
from tempfile import TemporaryDirectory

def pick(s,a,b):
    return s[s.index(a):s.index(b,s.index(a))]
def generate(s, name):
    identity = pick(s,'    private void updateBufferIdentity','    private void checkIfMusicDownloaded') if 'private void updateBufferIdentity' in s else ''
    order = pick(s,'            boolean cached = getMusicCacheFile' if 'checkIfMusicDownloaded(messageObject, cached)' in s else '            checkIfMusicDownloaded(messageObject);','            org.telegram.messenger.yumigram.player.YumiSpotifyPlayer.applySpotifyStyle(')
    progress = pick(s[s.index('private void updateProgress(MessageObject messageObject, boolean'):],'                float bufferedProgress;\n                if (currentAudioFinishedLoading)', '                if (updateRewinding) {').replace('FileLoader.getInstance(currentAccount).getBufferedProgressFromPosition(messageObject.audioProgress, currentFile)','query(currentFile)')
    cover = pick(s,'        if (audioInfo != null && audioInfo.getCover() != null)', '            String artworkUrl =').splitlines()
    art = '\n'.join(x for x in cover if 'currentFile' in x or 'currentAudioFinishedLoading' in x or 'Document document =' in x)
    events = pick(s,'        } else if (id == NotificationCenter.fileLoaded)', '                MessageObject messageObject = MediaController.getInstance().getPlayingMessageObject();\n').splitlines()
    loaded='\n'.join(events[2:5 if 'account == currentAccount' in events[2] else 6])
    return f"""static class {name} extends Fixture {{
      void onTitle(MessageObject messageObject) {{ boolean sameMessageObject=false; {order} }}
      void updateCover(MessageObject messageObject, boolean animated) {{ if (messageObject.art) {{ {art.split('TLRPC.Document')[0].split('currentFile = FileLoader')[0].split('currentAudioFinishedLoading = false')[0] if 'currentFile = null' in art else ''} }} else {{ {'TLRPC.Document document ='+art.split('TLRPC.Document document =')[1] if 'TLRPC.Document document =' in art else ''} }} }}
      void updateProgress(MessageObject messageObject,boolean animated) {{ {progress} }}
      void loaded(String name, int account) {{ int currentAccount=0; {loaded} }}
      {identity}
    }}"""
head="""class Replay {
static class TextUtils { static boolean equals(String a,String b){return java.util.Objects.equals(a,b);} }
static class TLRPC { record Document(String name){} }
static class FileLoader { static String getAttachFileName(TLRPC.Document x){return x.name();} }
record MessageObject(String file, boolean cached, boolean art) {TLRPC.Document getDocument(){return new TLRPC.Document(file);} }
record Cache(boolean exists){}
static class Spring { float value; Spring getSpring(){return this;} void setFinalPosition(float v){value=v/1000;} void start(){} void cancel(){} void setStartValue(float v){value=v/1000;} }
static class SystemClock {static long elapsedRealtime(){return 1000;}}
static class MediaController {static MediaController getInstance(){return new MediaController();} boolean isStreamingCurrentAudio(){return true;} }
static class Seek { void setBufferedProgress(float x){} }
abstract static class Fixture {
 String currentFile; boolean currentAudioFinishedLoading; long lastBufferedPositionCheck;
 int queryCount; String queried;
 Spring seekBarBufferSpring=new Spring(); Seek seekBarView=new Seek();
 MessageObject track;
 float query(String file){queryCount++; queried=file; return "B".equals(file)?0.125f:0;}
 void checkIfMusicDownloaded(MessageObject x){} void checkIfMusicDownloaded(MessageObject x,boolean cached){} Cache getMusicCacheFile(MessageObject x){return new Cache(x.cached());}
 void updateTitle(boolean x){onTitle(track);} void bind(MessageObject m){track=m;onTitle(m);} abstract void onTitle(MessageObject m);
}
"""
tail = """
static void require(boolean result, String reason) {
    if (!result) throw new AssertionError(reason);
}
public static void main(String[] args) {
    var cachedA = new MessageObject("A", true, true);
    var streamB = new MessageObject("B", false, false);
    var player = new Current();
    player.bind(cachedA);
    player.bind(streamB);
    require(player.seekBarBufferSpring.value == 0.125f && "B".equals(player.queried),
            "stream B must not inherit cached A buffer; actual " + player.seekBarBufferSpring.value);

    int samples = player.queryCount;
    player.loaded("A", 0);
    require(!player.currentAudioFinishedLoading && player.queryCount == samples,
            "stale different file must not update the current buffer");
    player.track = new MessageObject("B", true, false);
    player.loaded("B", 1);
    require(!player.currentAudioFinishedLoading && player.queryCount == samples,
            "same filename on another account must not complete current buffer");
    player.track = streamB;
    player.loaded("B", 0);
    require(!player.currentAudioFinishedLoading,
            "completion event alone must not claim that the file is present");
    player.track = new MessageObject("B", true, false);
    player.loaded("B", 0);
    require(player.currentAudioFinishedLoading && player.seekBarBufferSpring.value == 1,
            "matching completion redraws completed local file");
    player.bind(new MessageObject("B", true, true));
    require(player.currentAudioFinishedLoading && player.queryCount == samples && "B".equals(player.currentFile),
            "same-file artwork/title update must not reset completion");
    player.bind(new MessageObject("B", false, true));
    require(!player.currentAudioFinishedLoading && player.queryCount == samples + 1 &&
            player.seekBarBufferSpring.value == 0.125f,
            "same-file cache eviction must restart the buffered position query");
    System.out.println("PASS: seven full-player buffer cases including source and cache changes");
}}
"""

root = pathlib.Path(__file__).resolve().parents[2]
relative = "TMessagesProj/src/main/java/org/telegram/ui/Components/AudioPlayerAlert.java"
parser = argparse.ArgumentParser()
parser.add_argument("--activity", type=pathlib.Path, default=root / relative)
source = parser.parse_args().activity.read_text()
with TemporaryDirectory(prefix="yumi-full-buffer-host-") as path:
    compiled = pathlib.Path(path) / "Replay.java"
    compiled.write_text(head + generate(source, "Current") + tail)
    subprocess.run([os.environ.get("JAVAC", "javac"), "-d", path, str(compiled)], check=True)
    subprocess.run([os.environ.get("JAVA", "java"), "-cp", path, "Replay"], check=True)
