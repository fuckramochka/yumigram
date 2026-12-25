#!/usr/bin/env python3
"""Exact V2 pill click/session and saved-music queue methods with native-shaped stubs.
No real media, device, accounts, or requests. The separate gift lifecycle fixture
exercises actual overlay arbitration; this fixture verifies the action it reaches.
"""
from pathlib import Path
import subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
profile=(ui/'ProfileActivity.java').read_text()
music=(ui/'Components/ProfileMusicView.java').read_text()
media=(root/'TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java').read_text()
def method(src, marker):
    i=src.index(marker); j=src.index('{',i)+1; depth=1
    while depth:
        depth+=(src[j]=='{')-(src[j]=='}');j+=1
    return src[i:j]
click=profile.split('musicView.setOnClickListener(v -> {',1)[1].split('musicView.setOnLongClickListener',1)[0]
assert click.index('handleProfileV2MusicAction(v, false, musicActionAccount, musicActionOwner, musicActionPeer);') < click.index('if (savedMusicList == null)')
assert 'if (!sameList) mediaController.playMessage(savedMusicList.list.get(0));' in click
assert 'mediaController.cleanup();' in click and 'YumiMusicPlayer.open(getContext(), getResourceProvider())' in click
assert 'handleProfileV2MusicAction(v, true, musicActionAccount, musicActionOwner, musicActionPeer));' in profile
assert 'if (clicked) performClick();' in music
assert 'giftsView.setProfileV2PillHitTest((x, y) -> giftsView == boundGifts' in profile
assert 'boundMusic.hitVisibleProfileV2Pill(x, y)' in profile and 'boundBalance.hitVisibleProfileV2Pill(x, y)' in profile
methods='\n'.join(method(profile,x) for x in ('private boolean isProfileV2MusicCardCurrent(', 'private boolean isProfileV2SavedMusicListCurrent(', 'private boolean handleProfileV2MusicAction(', 'private boolean isProfileMusicTrackInScope('))
queue='\n'.join(method(media,x) for x in ('private boolean isValidProfileSavedMusicQueue(', 'private void reconcileProfileSavedMusicQueue(', 'public boolean playProfileSavedMusic(', 'private void clearPlaylist()', 'private void buildShuffledPlayList()', 'private static class SavedMusicPlaylistState {', 'private boolean saveMusicPlaylistStateIfNeeded()', 'private boolean restoreMusicPlaylistState()'))
hit='\n'.join(method(music,x) for x in ('public boolean hitVisibleProfileV2Pill(', 'private boolean hasVisibleProfileV2Pill()'))
assert 'cleanup(' not in method(media,'public boolean playProfileSavedMusic(')
assert 'playMessage(first)' in queue
assert 'loadFile(' not in methods+queue and 'sendRequest(' not in methods+queue
harness=r'''
import java.util.*;
class ProfileV2MusicActionCheck {
 static int checks,seq=1;
 static class TLRPC { static class Document {long id; Document(long id){this.id=id;}} }
 static class MessageObject {
   int currentAccount,id;long peer;TLRPC.Document doc;boolean music=true,voice,roundVideo,video;float audioProgress,forceSeekTo;int audioProgressMs,audioProgressSec;
   MessageObject(int account,long peer,TLRPC.Document doc){currentAccount=account;this.peer=peer;this.doc=doc;id=seq++;}
   int getId(){return id;} long getDialogId(){return peer;} TLRPC.Document getDocument(){return doc;} boolean isMusic(){return music;} boolean isVoice(){return voice;} boolean isRoundVideo(){return roundVideo;} boolean isVideo(){return video;}
 }
 static class MessagesController {static class SavedMusicList {
   final int currentAccount;final long dialogId;final ArrayList<MessageObject> list=new ArrayList<>(); boolean ownerCurrent=true; boolean isOwnerCurrent(){return ownerCurrent;}
   SavedMusicList(int account,long peer){currentAccount=account;dialogId=peer;}
   void setup(TLRPC.Document document){list.clear();list.add(new MessageObject(currentAccount,dialogId,document));}
   TLRPC.Document getFirstDocument(){return list.isEmpty()?null:list.get(0).getDocument();}
 }}
 static class SharedConfig {static boolean shuffleMusic;}
 static class NotificationCenter {static final int messagePlayingPlayStateChanged=1,moreMusicDidLoad=2;static int posts;static NotificationCenter getInstance(int account){return new NotificationCenter();}void postNotificationName(int n,Object... args){posts++;}}
 static class Utilities {static Random random=new Random(1);}
 static class MediaController {
   static MediaController mini;static MediaController getInstance(){return mini;}
   MessagesController.SavedMusicList currentSavedMusicList,profileScopedSavedMusicList;MessageObject playingMessageObject;boolean active,paused,downloading,fail;
   boolean customMusicQueue,currentYumiFavoritesPlaylist,forceLoopCurrentPlaylist,playMusicAgain,loadingPlaylist;
   ArrayList<MessageObject> playlist=new ArrayList<>(),shuffledPlaylist=new ArrayList<>();
   Map<Integer,MessageObject> playlistMap=new HashMap<>();
   boolean[] playlistEndReached={true,true};int[] playlistMaxId={7,9};
   int playlistClassGuid=12,currentPlaylistNum=321,plays,pauses;
   long playlistMergeDialogId=3,playlistTopicId=9;
   Object playlistGlobalSearchParams=new Object();SavedMusicPlaylistState savedMusicPlaylistState;
   MessageObject getPlayingMessageObject(){return playingMessageObject;}
   boolean isPlayingMessage(MessageObject item){return active&&!downloading&&item==playingMessageObject;}
   boolean isDownloadingCurrentMessage(){return downloading;}
   boolean isMessagePaused(){return paused||downloading;}
   boolean playMessage(MessageObject item){plays++;if(fail){active=false;playingMessageObject=null;return false;}playingMessageObject=item;active=true;paused=false;downloading=false;return true;}
   boolean pauseMessage(MessageObject item){if(item!=playingMessageObject)throw new AssertionError("wrong pause");pauses++;paused=true;return true;}boolean pauseMessage(MessageObject item,boolean stop){return pauseMessage(item);}
   QUEUE
 }
 static class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 static class UserConfig {long owner=51;long getClientUserId(){return owner;}}
 static class UserInfo {long id=7;TLRPC.Document saved_music; UserInfo(long id){saved_music=new TLRPC.Document(id);}}
 static class org {static class telegram {static class ui {static class music {static class YumiMusicPlayer {static Object open(Object c,Object p){return new Object();}}}}}}
 static class Profile {
  boolean v2=true,myProfile=false;int currentAccount=2,profileV2WalletAccount=2;long peer=7,userId=7,profileV2WalletOwner=51;Object imageUpdater;View musicView=new View();Object fragmentView=new Object();UserInfo userInfo=new UserInfo(101);
  MessagesController.SavedMusicList savedMusicList;int dialogs,refreshes;UserConfig config=new UserConfig();
  boolean isProfileV2User(){return v2;} long getDialogId(){return peer;} UserConfig getUserConfig(){return config;}
  Object getContext(){return new Object();}Object getResourceProvider(){return new Object();}
  void showDialog(Object o){dialogs++;}void updateProfileGiftsMusicState(){refreshes++;}
  METHODS
  boolean tap(){return handleProfileV2MusicAction(musicView,false,2,51,7);}
  boolean longPress(){return handleProfileV2MusicAction(musicView,true,2,51,7);}
 }
 static class Rect {int left=10,right=90,top=20,bottom=44;boolean isEmpty(){return left>=right||top>=bottom;}}
 static class RectF {boolean empty;boolean isEmpty(){return empty;}}
 static class Pill {
  boolean profileV2=true,enabled=true,clickable=true,attached=true,shown=true;float currentHeight=21,alpha=1;
  static final int VISIBLE=0;int visibility=0;RectF rect=new RectF();Rect screen=new Rect();
  boolean isEnabled(){return enabled;}boolean isClickable(){return clickable;}boolean isAttachedToWindow(){return attached;}boolean isShown(){return shown;}
  int getWindowVisibility(){return visibility;} float getAlpha(){return alpha;}
  Rect profileV2PillBoundsOnScreen(){return screen;}
  HIT
 }
 static void check(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
 static MediaController reset(){SharedConfig.shuffleMusic=false;return MediaController.mini=new MediaController();}
 static void verifyQueue(MediaController m, MessagesController.SavedMusicList list){
  check(m.currentSavedMusicList==list && m.playlist.equals(list.list),"exact saved list/ordered queue");
  check(m.playlistMap.size()==list.list.size() && m.playlistMap.get(list.list.get(0).getId())==list.list.get(0),"map rebuilt from queue");
  check(!m.forceLoopCurrentPlaylist && !m.loadingPlaylist && m.playlistClassGuid==0 && m.playlistMergeDialogId==0 && m.playlistTopicId==0,"native stale queue flags retired");
  check(m.playlistEndReached[0]==false && m.playlistEndReached[1]==false && m.playlistMaxId[0]==Integer.MAX_VALUE,"native bounds reset");
 }
 public static void main(String[] args){
  MediaController m=reset();Profile p=new Profile();
  check(p.tap(),"cold click starts native track");verifyQueue(m,p.savedMusicList);
  MessageObject first=m.playingMessageObject;check(first.doc.id==101 && first.currentAccount==2 && first.peer==7 && m.plays==1 && m.currentPlaylistNum==0,"first track correct scope/index");
  check(p.tap()&&m.pauses==1&&m.playingMessageObject==first,"matching exact track pauses");
  check(p.tap()&&m.plays==2&&m.playingMessageObject==first&&!m.paused,"matching paused track resumes");
  m.downloading=true;m.active=false;int plays=m.plays;
  check(p.tap()&&m.plays==plays&&m.playingMessageObject==first&&m.downloading,"pending native download not restarted");
  check(p.longPress()&&p.dialogs==1&&m.plays==plays,"open pending scoped player without restart");
  m.downloading=false;m.active=true;
  check(p.longPress()&&p.dialogs==2&&m.plays==plays&&m.pauses==1,"long press opens own playingMessageObject queue, not toggle");
  // Old overlay could falsely label a foreign playback with this exact SavedMusicList.
  for(int i=0;i<3;i++){
   MessageObject foreign=new MessageObject(i==0?3:2,i==1?8:7,new TLRPC.Document(777));
   m.playingMessageObject=foreign;m.active=true;m.paused=false;plays=m.plays;
   check(p.tap()&&m.playingMessageObject==first&&m.plays==plays+1,"foreign account/peer/same-peer chat song starts profile instead of toggling");
   check(m.pauses==1,"foreign track never paused through V2 toggle");
  }
  m.playingMessageObject=new MessageObject(3,8,new TLRPC.Document(333));m.active=true;plays=m.plays;
  check(p.longPress()&&m.playingMessageObject==first&&m.plays==plays+1&&p.dialogs==3,"long press starts profile, never opens unrelated player");
  // Stale visible first document changed since an empty or cached list.
  p.userInfo.saved_music=new TLRPC.Document(202);m.active=false;m.playingMessageObject=null;
  check(p.tap()&&m.playingMessageObject.doc.id==202&&p.savedMusicList!=null,"new first document refreshes stale cached list");
  p.savedMusicList.list.clear();m.active=false;m.playingMessageObject=null;
  check(p.tap()&&m.playingMessageObject.doc.id==202,"empty cached list reseeded on explicit tap");
  // Exactly same peer but wrong list owner cannot install malformed/mixed queue.
  MessagesController.SavedMusicList invalid=new MessagesController.SavedMusicList(2,7);invalid.setup(new TLRPC.Document(9));
  invalid.list.add(new MessageObject(3,7,new TLRPC.Document(10)));plays=m.plays;
  check(!m.playProfileSavedMusic(invalid)&&m.plays==plays,"mixed account rejected before any native playback");
  check(m.currentSavedMusicList==p.savedMusicList,"rejected list leaves active queue untouched");
  MessagesController.SavedMusicList list=new MessagesController.SavedMusicList(2,7);list.setup(new TLRPC.Document(90));
  list.list.add(new MessageObject(2,7,new TLRPC.Document(91)));SharedConfig.shuffleMusic=true;
  check(m.playProfileSavedMusic(list),"shuffle starts explicit first track");verifyQueue(m,list);
  check(m.shuffledPlaylist.size()==2 && m.shuffledPlaylist.get(m.currentPlaylistNum)==m.playingMessageObject && m.playingMessageObject==list.list.get(0),"shuffle current index follows explicit first");
  plays=m.plays;check(!p.handleProfileV2MusicAction(new View(),false,2,51,7)&&m.plays==plays,"retired music View rejected");
  p.musicView.attached=false;check(!p.tap(),"detached music View rejected");p.musicView.attached=true;
  p.currentAccount=3;check(!p.tap(),"stale captured viewing account rejected");p.currentAccount=2;
  p.config.owner=52;check(!p.tap(),"reused account slot owner rejected");p.config.owner=51;
  p.peer=8;check(!p.tap(),"stale captured profile peer rejected");p.peer=7;
  p.fragmentView=null;check(!p.tap(),"detached owner rejected");p.fragmentView=new Object();p.v2=false;check(!p.tap(),"legacy route isolated");p.v2=true;
  p.userInfo.saved_music=null;check(!p.tap(),"removed first song cannot start stale local data");
  p.userInfo.saved_music=new TLRPC.Document(300);m.playingMessageObject=null;m.active=false;m.fail=true;int dialogs=p.dialogs;
  check(!p.longPress()&&p.dialogs==dialogs,"failed native playback must not open unrelated player");
  // Actual asynchronous native queue replacement preserves the current track,
  // the source order and the map even when the previous index was shuffled.
  m=reset();p=new Profile();list=new MessagesController.SavedMusicList(2,7);
  list.setup(new TLRPC.Document(90));MessageObject chosen=list.list.get(0);
  MessageObject newer=new MessageObject(2,7,new TLRPC.Document(91));list.list.add(newer);
  SharedConfig.shuffleMusic=true;check(m.playProfileSavedMusic(list),"start scoped shuffled queue");
  MessageObject added=new MessageObject(2,7,new TLRPC.Document(92));list.list.add(0,added);
  plays=m.plays;m.reconcileProfileSavedMusicQueue(list,3);
  check(m.playlist.size()==2,"wrong callback account cannot alter queue");
  m.reconcileProfileSavedMusicQueue(list,2);
  check(m.playlist.equals(list.list)&&m.playlistMap.get(added.getId())==added,"pagination preserves source order and fills map");
  check(m.shuffledPlaylist.get(m.currentPlaylistNum)==chosen&&m.playingMessageObject==chosen&&m.plays==plays,"shuffle index follows actual current track, no restart");
  list.list.remove(chosen);m.downloading=true;m.reconcileProfileSavedMusicQueue(list,2);
  check(m.currentSavedMusicList==null&&m.playlist.isEmpty()&&m.playingMessageObject==chosen&&m.plays==plays,"removed seed detaches queue without restarting pending playback");
  MessagesController.SavedMusicList retired=new MessagesController.SavedMusicList(2,7);retired.setup(new TLRPC.Document(22));retired.ownerCurrent=false;
  check(!m.playProfileSavedMusic(retired),"old owner list cannot play");
  p.userInfo.id=8;check(!p.tap(),"wrong UserFull peer cannot start any track");
  p.userInfo.id=7;p.profileV2WalletOwner=0;check(!p.tap(),"retired fragment owner cannot play");
  // Native voice/round-video/video interruption saves a resume track and
  // progress; a later pagination callback must not clear that resume state.
  for(int mode=0;mode<6;mode++){
   m=reset();list=new MessagesController.SavedMusicList(2,7);list.setup(new TLRPC.Document(500));
   MessageObject track=list.list.get(0);list.list.add(new MessageObject(2,7,new TLRPC.Document(501)));
   SharedConfig.shuffleMusic=mode%2==1;check(m.playProfileSavedMusic(list),"start profile for interruption");
   track.audioProgress=.43f;track.audioProgressMs=4321;track.audioProgressSec=4;
   check(m.saveMusicPlaylistStateIfNeeded(),"native state records interruption");
   MessageObject interruption=new MessageObject(3,99,new TLRPC.Document(600));
   interruption.music=false;
   if(mode/2==0)interruption.voice=true;else if(mode/2==1)interruption.roundVideo=true;else interruption.video=true;
   m.playingMessageObject=interruption;int before=m.plays, beforePauses=m.pauses;
   MessageObject extra=new MessageObject(2,7,new TLRPC.Document(502));list.list.add(0,extra);
   m.reconcileProfileSavedMusicQueue(list,2);
   check(m.savedMusicPlaylistState!=null&&m.savedMusicPlaylistState.playingMessage==track,"pagination preserves exact interrupted music state");
   check(m.playingMessageObject==interruption&&m.plays==before&&m.pauses==beforePauses,"pagination does not start/pause active interruption");
   check(m.playlist.equals(list.list)&&m.playlistMap.get(extra.getId())==extra,"pagination updates saved playlist and index map while interrupted");
   check((SharedConfig.shuffleMusic?m.shuffledPlaylist:m.playlist).get(m.currentPlaylistNum)==track,"resume index points at exact saved track");
   track.audioProgress=0;track.audioProgressMs=0;track.audioProgressSec=0;
   check(m.restoreMusicPlaylistState()&&m.playingMessageObject==track&&m.plays==before+1&&m.pauses==beforePauses+1&&m.paused,"native restore resumes exact track paused");
   check(track.forceSeekTo==.43f&&track.audioProgress==.43f&&track.audioProgressMs==4321&&track.audioProgressSec==4,"resume restores saved position");
  }
  // Mismatched interruption must not keep a stale resume target or play a replacement.
  m=reset();list=new MessagesController.SavedMusicList(2,7);list.setup(new TLRPC.Document(700));chosen=list.list.get(0);
  check(m.playProfileSavedMusic(list)&&m.saveMusicPlaylistStateIfNeeded(),"prepare removed interrupted seed");
  MessageObject voice=new MessageObject(2,7,new TLRPC.Document(701));voice.music=false;voice.voice=true;m.playingMessageObject=voice;
  list.list.clear();list.list.add(new MessageObject(2,7,new TLRPC.Document(702)));plays=m.plays;
  m.reconcileProfileSavedMusicQueue(list,2);
  check(m.savedMusicPlaylistState==null&&m.currentSavedMusicList==null&&!m.restoreMusicPlaylistState()&&m.plays==plays&&m.playingMessageObject==voice,"removed interrupted seed cannot resume another track");
  // A slot retired after pagination must also refuse explicit restoration.
  m=reset();list=new MessagesController.SavedMusicList(2,7);list.setup(new TLRPC.Document(800));
  check(m.playProfileSavedMusic(list)&&m.saveMusicPlaylistStateIfNeeded(),"prepare owner change during interruption");
  m.playingMessageObject=voice;list.ownerCurrent=false;plays=m.plays;
  check(!m.restoreMusicPlaylistState()&&m.currentSavedMusicList==null&&m.plays==plays,"retired owner cannot resume stale music");
  // Actual visible pill bounds, including collapsed/disabled/transparent state.
  Pill pill=new Pill();check(pill.hitVisibleProfileV2Pill(10,20)&&pill.hitVisibleProfileV2Pill(89.9f,43.9f),"exact visible capsule boundary");
  check(!pill.hitVisibleProfileV2Pill(90,30)&&!pill.hitVisibleProfileV2Pill(9.9f,30)&&!pill.hitVisibleProfileV2Pill(50,44),"outside rectangle/gap never excluded");
  for(int i=0;i<9;i++){
   Pill q=new Pill();switch(i){case 0:q.profileV2=false;break;case 1:q.enabled=false;break;case 2:q.clickable=false;break;case 3:q.attached=false;break;case 4:q.shown=false;break;case 5:q.visibility=8;break;case 6:q.currentHeight=0;break;case 7:q.alpha=0;break;case 8:q.rect.empty=true;break;}
   check(!q.hitVisibleProfileV2Pill(50,30),"hidden/nonclickable capsule does not steal spin");
  }
  System.out.println("PASS: "+checks+" native-shaped V2 click/session/queue/shuffle and visible-pill assertions");
 }
}
'''.replace('QUEUE',queue).replace('METHODS',methods).replace('HIT',hit)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'ProfileV2MusicActionCheck.java';f.write_text(harness)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
 subprocess.run(['java','-cp',t,'ProfileV2MusicActionCheck'],check=True)
