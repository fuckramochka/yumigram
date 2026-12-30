#!/usr/bin/env python3
"""Run the real V2 music metadata methods with profile-scoped fake playback."""
from pathlib import Path
import subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
music=(ui/"Components/ProfileMusicView.java").read_text()
profile=(ui/"ProfileActivity.java").read_text()
def method(s,sig):
    a=s.index(sig); b=s.index("{", a)+1; d=1
    while d:
        d+=(s[b]=="{")-(s[b]=="}"); b+=1
    return s[a:b]
methods="\n".join(method(music,s) for s in (
    "public void setText(", "public void setMusicDocument(", "public static CharSequence getTitle(",
    "public static CharSequence getAuthor(", "public void setProfileV2(", "public void setProfilePlayback(",
    "private void updateMusicText("))
if "public boolean hasProfilePlayback()" in music:
    methods+="\n"+method(music,"public boolean hasProfilePlayback()")
scope="\n".join(method(profile,s) for s in ("private void updateProfileGiftsMusicState(", "private void updateProfileMusicProgress("))
if "private boolean isProfileMusicTrackInScope(" in profile:
    scope+="\n"+method(profile,"private boolean isProfileMusicTrackInScope(")
resume=method(profile,"public void onResume() {")
resume=resume.split("super.onResume();",1)[1].split("attachVisibleProfileAudioBeat();",1)[0]

harness=r"""
import java.util.*;
class TLRPC {
    static class Document {String fileName; List<DocumentAttribute> attributes=new ArrayList<>();}
    static class DocumentAttribute{String title,performer; boolean voice;}
    static class TL_documentAttributeAudio extends DocumentAttribute{}
}
class FileLoader {static String getDocumentFileName(TLRPC.Document d){return d.fileName;}}
class TextUtils {static boolean isEmpty(CharSequence s){return s==null||s.length()==0;}}
class Text {Text(CharSequence text,int size,Object font){}}
class AndroidUtilities {static Object bold(){return null;} static Object regular(){return null;}}
class SystemClock {static long uptimeMillis(){return 1;}}
class Utilities {static float clamp01(float f){return Math.max(0, Math.min(1,f));}}
class R {static class string {static final int AudioUnknownTitle=1, AudioUnknownArtist=2, AccDescrProfileMusic=3;}}
class MessageObject {
    final int id; final TLRPC.Document doc; float audioProgress;
    int currentAccount=2; long dialogId=7;boolean music=true;boolean isMusic(){return music;}
    MessageObject(int id,TLRPC.Document doc){this.id=id;this.doc=doc;}
    TLRPC.Document getDocument(){return doc;} int getId(){return id;}
    long getDialogId(){return dialogId;}
}
class MessagesController {static class SavedMusicList{int currentAccount;long dialogId;boolean ownerCurrent=true;boolean isOwnerCurrent(){return ownerCurrent;}ArrayList<MessageObject> list=new ArrayList<>();}}
class MediaController {
    static final MediaController instance=new MediaController();
    static MediaController getInstance(){return instance;}
    MessagesController.SavedMusicList list=new MessagesController.SavedMusicList();
    MessageObject playing; boolean paused,active=true;
    MessagesController.SavedMusicList getMusicList(){return list;}
    MessageObject getPlayingMessageObject(){return playing;}
    boolean isPlayingMessage(MessageObject m){return active && m==playing;}
    boolean isMessagePaused(){return paused;}
}
class ProfileMusicView {
    Text author,title; CharSequence authorText,titleText,trackArtistText,trackTitleText;
    boolean hasMusicDocument,profileV2,playing,touchCaptured;
    Object radialGradient;
    MessageObject profilePlaybackMessage;
    TLRPC.Document profileV2PlaybackDocument;
    float playbackProgress,playbackProgressAnchor,scrubFraction=-1;
    long playbackProgressAnchorTime;
    ProfileMusicView trailingView;
    int textUpdates,invalidates;
    void setContentDescription(String value){textUpdates++;}
    void invalidate(){invalidates++;}
    void setMusicPlaying(boolean value){playing=value;}
    void cancelProfileScrub(){scrubFraction=-1f;} // actual gesture ownership tested separately
    void retireProfileV2PillGesture(){touchCaptured=false;} // full native touch retirement tested separately
    static String getString(int id){return id==1?"Unknown Track":id==2?"Unknown Artist":"Music";}
    METHODS
}
class MusicMetadataCheck{
    static int checks;
    int currentAccount=2; long dialogId=7;boolean music=true;boolean isMusic(){return music;}
    ProfileMusicView musicView=new ProfileMusicView(),giftsView=null;
    float profileMusicBeat,profileMusicBass,profileMusicEnergy; boolean profileMusicAnalyzed;
    long getDialogId(){return dialogId;}void setProfileV2MusicNight(float f){}
    boolean isProfileV2User(){return musicView!=null&&musicView.profileV2;}boolean musicCardCurrent=true;boolean isProfileV2MusicCardCurrent(){return musicCardCurrent;}
    void refreshProfileV2NotificationAction(){} // separate R12 notification fixture tests this route
    boolean fullyVisible=true; Object fragmentView=new Object();
    void refreshProfileV2PersonalChannelFetcher(int account){} // separate R14 channel fixture tests this route
    void resume(){RESUME}

    SCOPE
    static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    static TLRPC.Document doc(String title,String artist,String filename){
        TLRPC.Document d=new TLRPC.Document();d.fileName=filename;
        TLRPC.TL_documentAttributeAudio a=new TLRPC.TL_documentAttributeAudio();a.title=title;a.performer=artist;
        d.attributes.add(a);return d;
    }
    static void label(ProfileMusicView v,String title,String artist,String why){
        check(title.contentEquals(v.authorText) && artist.contentEquals(v.titleText),why+" got "+v.authorText+v.titleText);
    }
    public static void main(String[] args){
        MusicMetadataCheck p=new MusicMetadataCheck();
        ProfileMusicView v=p.musicView, companion=new ProfileMusicView();v.trailingView=companion;
        TLRPC.Document a=doc("Saved A","Artist A","a.ogg"),b=doc("Playing B has a longer title","Artist B","b.ogg");
        MessageObject ma=new MessageObject(10,a),mb=new MessageObject(11,b);
        v.setProfileV2(true); v.setMusicDocument(a);
        label(v,"Saved A"," - Artist A","saved default");
        MediaController m=MediaController.getInstance();m.list.currentAccount=2;m.list.dialogId=7;m.list.list.add(ma);m.list.list.add(mb);m.playing=ma;
        p.updateProfileGiftsMusicState();label(v,"Saved A"," - Artist A","playing A");
        int before=companion.invalidates;m.playing=mb;p.updateProfileGiftsMusicState();
        label(v,"Playing B has a longer title"," - Artist B","playing B, not saved A");
        check(companion.invalidates==before+1,"companion position dirty on track switch");
        before=v.textUpdates; int oldCompanion=companion.invalidates;
        for(int i=0;i<500;i++)p.updateProfileMusicProgress(new Object[]{11,i/500f});
        check(v.textUpdates==before && companion.invalidates==oldCompanion,"progress does not rebuild metadata or companion");
        p.updateProfileMusicProgress(new Object[]{10,.4f});
        check(v.textUpdates==before,"old track progress ignored");
        m.paused=true;p.updateProfileGiftsMusicState();
        label(v,"Playing B has a longer title"," - Artist B","paused B");
        check(!v.playing&&v.textUpdates==before,"pause retains metadata");
        v.setMusicDocument(doc("Saved C","Artist C","c.ogg"));
        label(v,"Playing B has a longer title"," - Artist B","saved metadata rebind not overriding active B");
        m.list.dialogId=8;p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","other peer restores saved C");
        m.list.dialogId=7;m.list.currentAccount=9;p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","other account stays saved C");
        m.list.currentAccount=2;p.updateProfileGiftsMusicState();
        label(v,"Playing B has a longer title"," - Artist B","return matching scope restores B");
        v.scrubFraction=.2f;before=v.invalidates;m.playing=ma;p.updateProfileGiftsMusicState();
        label(v,"Saved A"," - Artist A","scrubbing track change");
        check(v.invalidates==before+1,"metadata dirty even when scrubbing");
        m.playing=new MessageObject(12,doc("","","named.ogg"));m.list.list.add(m.playing);p.updateProfileGiftsMusicState();
        label(v,"named.ogg"," - Unknown Artist","missing artist and title fallback");
        m.playing=new MessageObject(13,doc("",null,""));m.list.list.add(m.playing);p.updateProfileGiftsMusicState();
        label(v,"Unknown Track"," - Unknown Artist","missing both fallback");
        m.playing=new MessageObject(14,null);m.list.list.add(m.playing);p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","missing document restores saved C");
        m.playing=mb;p.updateProfileGiftsMusicState();m.active=false;p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","inactive session restores saved C");
        m.active=true;m.playing=mb;p.updateProfileGiftsMusicState();
        v.touchCaptured=true;v.setProfileV2(false);label(v,"Artist C"," - Saved C","legacy uses original format");
        check(!v.touchCaptured,"switching to legacy requests retirement");
        before=v.textUpdates;m.playing=ma;p.updateProfileGiftsMusicState();
        label(v,"Artist C"," - Saved C","legacy unaffected by playback");
        check(v.textUpdates==before,"legacy no text rebuild");
        v.setProfileV2(true);label(v,"Saved A"," - Artist A","re-enable V2 follows current playback");
        MessageObject unrelated=new MessageObject(30,doc("Not saved","Unknown","chat.ogg"));
        m.playing=unrelated;p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","same peer ordinary chat item not a saved profile track");
        m.playing=mb;m.list.ownerCurrent=false;p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","reused account slot owner hides stale playback");
        m.list.ownerCurrent=true;p.musicCardCurrent=false;p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","retired profile card hides old playback");
        p.musicCardCurrent=true;m.playing=ma;p.updateProfileGiftsMusicState();
        // The profile overlay may reassign the SavedMusicList before the
        // unrelated active player stops. The supplied actual message must also match.
        MessageObject foreign=new MessageObject(31,doc("Foreign Track","Foreign Artist","foreign.ogg"));
        foreign.currentAccount=9; m.playing=foreign;
        before=v.textUpdates; p.updateProfileMusicProgress(new Object[]{31,.6f});
        label(v,"Saved C"," - Artist C","matching list but wrong account falls back");
        check(!v.playing && v.playbackProgress==0f && v.profilePlaybackMessage==null,"wrong account no progress/playing metadata");
        check(v.textUpdates==before+1,"retained session cleared once");
        before=v.textUpdates;oldCompanion=companion.invalidates;
        for(int i=0;i<100;i++)p.updateProfileMusicProgress(new Object[]{31,i/100f});
        check(v.textUpdates==before && companion.invalidates==oldCompanion,"unrelated events do not repeatedly clear");
        foreign.currentAccount=2;foreign.dialogId=8;
        p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","matching list but wrong peer");
        m.playing=mb;p.updateProfileGiftsMusicState();
        label(v,"Playing B has a longer title"," - Artist B","matching player still supported");
        m.playing=foreign;foreign.currentAccount=9;foreign.dialogId=7;
        // No old-account reset event: the next resume must reconcile.
        p.resume();label(v,"Saved C"," - Artist C","resume reconciles cross-account stale player");
        check(v.profilePlaybackMessage==null,"resume retires old scoped item");
        v.setProfileV2(false);p.updateProfileGiftsMusicState();
        check(v.profilePlaybackMessage==foreign,"legacy scope unchanged");
        v.setProfileV2(true);p.updateProfileGiftsMusicState();
        label(v,"Saved C"," - Artist C","V2 rebuild retires legacy foreign item");
        m.playing=null;p.updateProfileGiftsMusicState();label(v,"Saved C"," - Artist C","session ended");
        p.musicView=new ProfileMusicView();p.musicView.setProfileV2(true);p.musicView.setMusicDocument(a);
        p.updateProfileGiftsMusicState();label(p.musicView,"Saved A"," - Artist A","new holder no old metadata");
        System.out.println("PASS: "+checks+" actual V2 music metadata/scope checks, 500 matching +100 unrelated progress events, companion invalidation and legacy");
    }
}
""".replace("METHODS",methods).replace("SCOPE",scope).replace("RESUME",resume)
with tempfile.TemporaryDirectory() as t:
    f=Path(t)/"MusicMetadataCheck.java";f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",t,str(f)],check=True)
    subprocess.run(["java","-cp",t,"MusicMetadataCheck"],check=True)
