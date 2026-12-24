#!/usr/bin/env python3
"""Exercise exact native read/delete and story receipt methods on fake objects.

No real accounts, media, Android, network or storage. Other large controller
branches are checked by native-source invariants. Baseline can be replayed
with --native-only to prove the removed preference guards previously interfered.
"""
from pathlib import Path
import os, re, subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 and not sys.argv[1].startswith('--') else Path(__file__).resolve().parents[1]
native_only='--native-only' in sys.argv
src=root/'TMessagesProj/src/main/java/org/telegram'
chat=(src/'ui/ChatActivity.java').read_text()
viewer=(src/'ui/SecretMediaViewer.java').read_text()
messages=(src/'messenger/MessagesController.java').read_text()
stories=(src/'ui/Stories/StoriesController.java').read_text()
def method(s,needle):
 a=s.index(needle);b=s.index('{',a);i=b+1;d=1
 while d:
  d+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
read=method(chat,'private Runnable sendSecretMessageRead(')
delete=method(chat,'private Runnable sendSecretMediaDelete(')
story=method(stories,'public boolean markStoryAsRead(TL_stories.PeerStories userStories, TL_stories.StoryItem storyItem, boolean profile)')
source=r'''
import java.util.*;
class Check{
 static int checks;
 static void req(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 // Historical values deliberately contradictory; no removed preference may
 // interfere with a valid native receipt/expiry even after restoring old data.
 static class org {static class telegram {static class messenger {static class yumigram {static class YumiConfig{
  static boolean oldSave=true, oldRead=false;
  static boolean shouldSendSecretMediaRead(){return oldRead;}
  static boolean isSaveSecretMediaEnabled(){return oldSave;}
 }}}}}
 static class YumiGhostController{
  static final int STORY=1;static boolean old=true;
  static YumiGhostController forAccount(int a){return new YumiGhostController();}
  boolean suppress(int bit,long dialog){return old;}
 }
 static class MessageObject{
  static class Owner{int destroyTime,ttl;long random_id=42L,destroyTimeMillis;}
  final Owner messageOwner=new Owner();
  boolean out,secret=true,forceExpired,outOwner,round,voice;
  MessageObject(int ttl){messageOwner.ttl=ttl;}
  boolean isOut(){return out;}boolean isSecretMedia(){return secret;}boolean isOutOwner(){return outOwner;}
  boolean isRoundOnce(){return round;}boolean isVoiceOnce(){return voice;}int getId(){return 10;}
 }
 static class Controller{
  int reads,encryptedReads,create,execute,ttl;boolean delete;
  void markMessageAsRead(long did,long random,int t){encryptedReads++;ttl=t;}
  void markMessageAsRead2(long did,int id,Object reply,int t,int x,boolean d){reads++;ttl=t;delete=d;}
  long createDeleteShowOnceTask(long did,int id){create++;return 100;}
  void doDeleteShowOnceTask(long task,long did,int id){req(task==100&&did==12&&id==10,"same task identity");execute++;}
 }
 static class ConnectionsManager{
  static int storyRequests;
  static ConnectionsManager getInstance(int a){return new ConnectionsManager();}
  int getCurrentTime(){return 1000;}long getCurrentTimeMillis(){return 1000000;}
  void sendRequest(TL_stories.TL_stories_readStories req,Object callback){req(req.max_id>0&&req.peer!=null,"native story request retains actual input peer/read id");storyRequests++;}
 }
 static class Chat{
  long dialog_id=12;Object currentEncryptedChat;Controller c=new Controller();int refreshed;
  Controller getMessagesController(){return c;}
  ConnectionsManager getConnectionsManager(){return new ConnectionsManager();}
  void updateMessages(ArrayList<MessageObject> objects,boolean force){req(force&&objects.size()==1,"native one-time reload");refreshed++;}
  READ
  DELETE
 }
 static class TL_stories{
  static class PeerStories{Object peer=new Object();int max_read_id;}
  static class StoryItem{boolean justUploaded=true;int id=9;}
  static class TL_stories_readStories{Object peer;int max_id;}
 }
 static class DialogObject{static long getPeerDialogId(Object p){return 12;}}
 static class MessagesController{static MessagesController getInstance(int a){return new MessagesController();}Object getInputPeer(long id){return new Object();}}
 static class NotificationsController{
  static int read;static NotificationsController getInstance(int a){return new NotificationsController();}
  void processReadStories(long id,int readId){read++;}
 }
 static class NotificationCenter{
  static int updated;static final int storiesReadUpdated=1;
  static NotificationCenter getInstance(int a){return new NotificationCenter();}
  void postNotificationName(int name){updated++;}
 }
 static class StoriesStorage{int updated;void updateMaxReadId(long did,int id){updated++;}}
 static class ReadMap{Map<Long,Integer> m=new HashMap<>();int get(long k){return m.getOrDefault(k,0);}void put(long k,int v){m.put(k,v);}}
 static class Stories{
  int currentAccount=1;
  final StoriesStorage storiesStorage=new StoriesStorage();final ReadMap dialogIdToMaxReadId=new ReadMap();
  STORY
 }
 public static void main(String[] args){
  for(boolean staleSave:new boolean[]{false,true})for(boolean staleRead:new boolean[]{false,true}){
   org.telegram.messenger.yumigram.YumiConfig.oldSave=staleSave;
   org.telegram.messenger.yumigram.YumiConfig.oldRead=staleRead;
   for(boolean encrypted:new boolean[]{false,true})for(boolean readNow:new boolean[]{false,true})
   for(int ttl:new int[]{1,30,Integer.MAX_VALUE}){
    Chat c=new Chat();if(encrypted)c.currentEncryptedChat=new Object();
    MessageObject m=new MessageObject(ttl);
    Runnable deferred=c.sendSecretMessageRead(m,readNow);
    req((deferred==null)==readNow,"native receipt returned correct immediate/deferred mode");
    if(!readNow){req(c.c.reads+c.c.encryptedReads==0&&m.messageOwner.destroyTime==0,"deferred view has not fired yet");deferred.run();}
    int expectedTtl=ttl==Integer.MAX_VALUE?0:ttl;
    req(c.c.reads==(encrypted?0:1)&&c.c.encryptedReads==(encrypted?1:0),"stale privacy prefs must not suppress native receipt");
    req(m.messageOwner.destroyTime==1000+expectedTtl&&c.c.ttl==expectedTtl,"native expiry timer uses same TTL");
    if(!encrypted)req(c.c.delete==(ttl!=Integer.MAX_VALUE),"native once/delete mode");
    if(!readNow)req(m.messageOwner.destroyTimeMillis==1000000L+expectedTtl*1000L,"deferred expiry millisecond precision");
   }
   for(int kind=0;kind<5;kind++){
    Chat c=new Chat();MessageObject m=new MessageObject(30);
    if(kind==0)m=null;else if(kind==1)m.out=true;else if(kind==2)m.secret=false;else if(kind==3)m.messageOwner.destroyTime=1;else m.messageOwner.ttl=0;
    req(c.sendSecretMessageRead(m,true)==null&&c.sendSecretMessageRead(m,false)==null&&c.c.reads+c.c.encryptedReads==0,"existing invalid/read native guard preserved");
   }
   for(boolean round:new boolean[]{false,true})for(boolean voice:new boolean[]{false,true})for(boolean owner:new boolean[]{false,true}){
    Chat c=new Chat();MessageObject m=new MessageObject(Integer.MAX_VALUE);m.round=round;m.voice=voice;m.outOwner=owner;
    Runnable task=c.sendSecretMediaDelete(m);
    req(task!=null&&m.forceExpired&&c.c.create==1&&c.c.execute==0,"stale save flag cannot prevent native expiry/deletion task");
    req(c.refreshed==(owner||!round&&!voice?1:0),"native refresh eligibility preserved");
    task.run();req(c.c.execute==1,"deferred native deletion fired");
   }
   for(int kind=0;kind<4;kind++){
    Chat c=new Chat();MessageObject m=new MessageObject(Integer.MAX_VALUE);
    if(kind==0)m=null;else if(kind==1)m.out=true;else if(kind==2)m.secret=false;else m.messageOwner.ttl=30;
    req(c.sendSecretMediaDelete(m)==null&&c.c.create==0&&c.c.execute==0,"existing non-once/invalid delete guard preserved");
   }
  }
  for(boolean staleGhost:new boolean[]{false,true})for(boolean profile:new boolean[]{false,true}){
   YumiGhostController.old=staleGhost;
   Stories s=new Stories();TL_stories.PeerStories p=new TL_stories.PeerStories();TL_stories.StoryItem i=new TL_stories.StoryItem();
   int calls=ConnectionsManager.storyRequests, n=NotificationCenter.updated;
   req(!s.markStoryAsRead(null,i,profile)&&!s.markStoryAsRead(p,null,profile),"native null story guard");
   req(s.markStoryAsRead(p,i,profile),"first native story read");
   req(ConnectionsManager.storyRequests==calls+1&&NotificationCenter.updated==n+1,"stale ghost preference cannot suppress native story receipt");
   req(p.max_read_id==9&&!i.justUploaded&&s.storiesStorage.updated==(profile?0:1),"native story cache/profile semantics");
   req(!s.markStoryAsRead(p,i,profile)&&ConnectionsManager.storyRequests==calls+1,"duplicate story read no duplicate request");
  }
  System.out.println("PASS "+checks+" exact native one-time read/delete and story receipt checks; synthetic only");
 }
}
'''
with tempfile.TemporaryDirectory() as tmp:
 p=Path(tmp)/'Check.java';p.write_text(source.replace('READ',read).replace('DELETE',delete).replace('STORY\n',story+'\n'))
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(p)],check=True)
 subprocess.run(['java','-cp',tmp,'Check'],check=True)
if not native_only:
 # Positive native behavior stays; removed hooks cannot be present in these
 # large runtime methods because no fake preference can reach them anymore.
 for text,name in [(messages,'MessagesController'),(stories,'StoriesController')]:
  assert 'YumiGhostController' not in text,name
 for needle in [
  'if (!ignoreSetOnline && getConnectionsManager().getPauseTime() == 0 && ApplicationLoader.isScreenOn && !ApplicationLoader.mainInterfacePausedStageQueue)',
  'if (action < 0 || action >= sendingTypings.length || dialogId == 0)',
  'getMessagesStorage().markMessagesContentAsRead(dialogId, arrayList, 0, 0);',
  'TLRPC.TL_messages_readMessageContents req = new TLRPC.TL_messages_readMessageContents();',
  'TLRPC.TL_messages_readDiscussion req = new TLRPC.TL_messages_readDiscussion();',
  'TLRPC.TL_channels_readHistory request = new TLRPC.TL_channels_readHistory();'
 ]: assert needle in messages,needle
 assert 'TL_stories.TL_stories_readStories req = new TL_stories.TL_stories_readStories();' in story
 for key in ['shouldSendSecretMediaRead','isSaveSecretMediaEnabled','isAllowScreenshotsInSecretMedia','YumiGallery']:
  assert key not in chat and key not in viewer,key
 assert 'windowLayoutParams.flags |= WindowManager.LayoutParams.FLAG_SECURE;' in viewer or 'WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS |\n                WindowManager.LayoutParams.FLAG_SECURE' in viewer
 for x in ['saveCurrentMedia','autoSaveWaitTimeout','autoSaveSecretMediaPending','saveAction','NotificationCenter.fileLoaded','saveTrustedAppMediaFile']:
  assert x not in viewer,x
 for x in ['NotificationCenter.messagesDeleted','NotificationCenter.updateMessageMedia','NotificationCenter.didCreatedNewDeleteTask','videoPlayer.preparePlayer(Uri.fromFile(file), "other");']:
  assert x in viewer,x
 assert chat.count('if (!selectedObject.needDrawBluredPreview())') >= 2
 assert 'if (type == 4 && !noforwardsOrPaidMedia && !selectedObject.hasRevealedExtendedMedia() && !selectedObject.needDrawBluredPreview())' in chat or 'if (type == 4 && !noforwardsOrPaidMedia && !selectedObject.hasRevealedExtendedMedia() && (!selectedObject.needDrawBluredPreview()))' in chat
 for key in ['R.string.SaveToGallery','R.string.ShareFile','R.string.SaveToDownloads','R.string.SaveToMusic','OPTION_YUMI_MUSIC','isVoiceOnce()','isRoundOnce()']:
  assert key in chat,key
 media=(src/'messenger/MediaController.java').read_text()
 export=method(media,'public static void saveFile(String fullPath, Context context, final int type, final String name, final String mime,\n                                final Utilities.Callback<Uri> onSaved, boolean showProgress,')
 assert 'saveTrustedAppMediaFile' not in media and 'allowInternalSource' not in media
 assert 'if (!file.exists() || AndroidUtilities.isInternalUri(Uri.fromFile(file)))' in export
 assert 'if (AndroidUtilities.isInternalUri(fdint))' in export
 assert 'Environment.DIRECTORY_PICTURES' in export and 'Environment.DIRECTORY_MOVIES' in export
 assert 'onFinished.run(' in export and 'onSaved.run(' in export
 print('PASS native online/read/typing/playback/story wiring, secure window, protected menu guards and ordinary export/menu routes; retired internal-source bypass absent')
