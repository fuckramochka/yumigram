#!/usr/bin/env python3
"""Exercise native read/typing/status paths after removal of custom Ghost guards.

Actual Java methods from the repository are extracted into an isolated synthetic
harness. The fake connection manager records request types only; no live account,
network, data, message, story view, or read receipt is accessed/emitted.
"""
from tl_fixture_aliases import normalize_tl_fixture_names as _normalize_tl
def normalize_tl_fixture_names(source):
    return _normalize_tl(source).replace("TLGen_InputPeer_inputPeerChannel", "TLRPC.TL_inputPeerChannel").replace("TLMethod<?>", "TLObject")
import os
import subprocess
import sys
import tempfile
from pathlib import Path

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
src=root/'TMessagesProj/src/main/java/org/telegram'
messages=normalize_tl_fixture_names((src/'messenger/MessagesController.java').read_text())
stories=normalize_tl_fixture_names((src/'ui/Stories/StoriesController.java').read_text())
engine=normalize_tl_fixture_names((src/'messenger/yumigram/ai/YumiAgentEngine.java').read_text())

def method(text,sig):
    a=text.index(sig); b=text.index('{',a)+1; d=1
    while d:
        d+=(text[b]=='{')-(text[b]=='}')
        b+=1
    return text[a:b]

m="\n".join(method(messages,s) for s in (
    'public boolean sendTyping(long dialogId, long threadMsgId, int action, String emojicon, int classGuid)',
    'private void completeReadTask(ReadTask task)',
    'public void markMessageContentAsRead(MessageObject messageObject)'
))
timer=method(messages,'public void updateTimerProc()')
start=timer.index('        if (getUserConfig().isClientActivated()) {')
end=timer.index('            if (updatesQueueChannels.size() != 0)',start)
status='void statusTick(){\n'+timer[start:end]+'\n}\n}'

story=method(stories,'public boolean markStoryAsRead(TL_stories.PeerStories userStories, TL_stories.StoryItem storyItem, boolean profile)')
ai=method(engine,'public static void confirmMarkChatRead(int account, long dialogId, int maxMessageId, AgentCallback callback)')
# Namespace aliases only for the fake runtime used by these exact methods.
ai=ai.replace('org.telegram.messenger.R','R').replace('org.telegram.messenger.DialogObject','DialogObject')
# Production native StealthMode/secret chat restrictions are outside the removed feature.
assert 'ignoreSetOnline' in status and 'getPauseTime() == 0' in status and 'ApplicationLoader.isScreenOn' in status
assert 'DialogObject.isEncryptedDialog' in ai and 'YumiConfig.isAiAgentSendMessagesEnabled()' in ai and 'canApplyWrite(account, owner, callback)' in ai
assert 'messageObject.scheduled' in m and 'chat.megagroup' in m
assert 'if (newReadId > currentReadId)' in story and 'if (!profile)' in story
harness=r"""
import java.util.*;
class Check {
 static boolean staleGhost;
 static int ghostLookups, checks, failed;
 static class YumiGhostController {
    static final int READ=1,TYPING=2,STORY=4,VOICE=8,ONLINE=16;
    static YumiGhostController forAccount(int a){ghostLookups++;return new YumiGhostController();}
    boolean suppress(int m,long d){return staleGhost;}
 }
 static class TLObject {}
 interface Callback { void done(TLObject response, Object error); }
 static class ConnectionsManager {
    static final int RequestFlagFailOnServerErrors=1;
    final ArrayList<TLObject> calls=new ArrayList<>();
    long pause;
    int getCurrentTime(){return 1000;}
    long getPauseTime(){return pause;}
    void cancelRequest(int id,boolean notify){}
    int sendRequest(TLObject req,Callback cb,int... flags){calls.add(req);return calls.size();}
    void bindRequestToGuid(int id,int guid){}
    static final ConnectionsManager[] slots={new ConnectionsManager(),new ConnectionsManager()};
    static ConnectionsManager getInstance(int i){return slots[i];}
 }
 static class TL_account {
    static class updateStatus extends TLObject {boolean offline;}
 }
 static class TLRPC {
  static class Peer {long channel_id,id;}
  static class InputPeer extends TLObject {long channel_id;}
  static class TL_inputPeerChannel extends InputPeer {}
  static class User {long id; UserStatus status;}
  static class UserStatus {int expires;}
  static class Chat {boolean megagroup=true;}
  static class EncryptedChat {byte[] auth_key={1,2}; int id=12;long access_hash=99;}
  static class TL_encryptedChat extends EncryptedChat {}
  static class TL_inputEncryptedChat extends TLObject {int chat_id;long access_hash;}
  static class TL_messages_setTyping extends TLObject {int top_msg_id,flags;InputPeer peer;Object action;}
  static class TL_messages_setEncryptedTyping extends TLObject {TL_inputEncryptedChat peer;boolean typing;}
  static class TL_sendMessageTypingAction {}
  static class TL_sendMessageRecordAudioAction {}
  static class TL_sendMessageCancelAction {}
  static class TL_sendMessageUploadDocumentAction {}
  static class TL_sendMessageUploadPhotoAction {}
  static class TL_sendMessageUploadVideoAction {}
  static class TL_sendMessageGamePlayAction {}
  static class TL_sendMessageRecordRoundAction {}
  static class TL_sendMessageUploadRoundAction {}
  static class TL_sendMessageUploadAudioAction {}
  static class TL_sendMessageChooseStickerAction {}
  static class TL_sendMessageEmojiInteractionSeen {String emoticon;}
  static class TL_messages_readDiscussion extends TLObject {int msg_id,read_max_id;InputPeer peer;}
  static class TL_messages_readSavedHistory extends TLObject {InputPeer parent_peer,peer;int max_id;}
  static class TL_channels_readHistory extends TLObject {InputPeer channel;int max_id;}
  static class TL_messages_readHistory extends TLObject {InputPeer peer;int max_id;}
  static class TL_messages_readEncryptedHistory extends TLObject {TL_inputEncryptedChat peer;int max_date;}
  static class TL_channels_readMessageContents extends TLObject {InputPeer channel;ArrayList<Integer> id=new ArrayList<>();}
  static class TL_messages_readMessageContents extends TLObject {ArrayList<Integer> id=new ArrayList<>();}
  static class TL_messages_affectedMessages extends TLObject {int pts,pts_count;}
 }
 static class TL_stories {
    static class PeerStories {TLRPC.Peer peer=new TLRPC.Peer();int max_read_id;}
    static class StoryItem {boolean justUploaded;int id;}
    static class TL_stories_readStories extends TLObject {TLRPC.InputPeer peer;int max_id;}
 }
 static class UserConfig {
    static int selectedAccount=0;
    static final int MAX_ACCOUNT_COUNT=2;
    long clientUserId;boolean activated=true;
    UserConfig(long id){clientUserId=id;}
    static UserConfig[] slots={new UserConfig(41),new UserConfig(42)};
    static UserConfig getInstance(int i){return slots[i];}
    long getClientUserId(){return clientUserId;}
    boolean isClientActivated(){return activated;}
 }
 static class DialogObject {
    static boolean isEncryptedDialog(long d){return d==99;}
    static int getEncryptedChatId(long d){return 12;}
    static long getPeerDialogId(TLRPC.Peer p){return p.id;}
 }
 static class ChatObject { static boolean sendAsSelf=true; static long getSendAsPeerId(Object c,Object f){return sendAsSelf?41:700;} }
 static class LongSparseArray<T> extends HashMap<Long,T> {}
 static class IntStore {
    final Map<Long,Integer> values=new HashMap<>();
    int get(long id){return values.getOrDefault(id,0);}
    void put(long id,int n){values.put(id,n);}
 }
 static class MessageOwner {boolean mentioned;TLRPC.Peer peer_id=new TLRPC.Peer();long random_id=77;}
 static class MessageObject {
    boolean scheduled; int id;long dialogId;MessageOwner messageOwner=new MessageOwner();
    MessageObject(int id,long dialogId){this.id=id;this.dialogId=dialogId;}
    int getId(){return id;} long getDialogId(){return dialogId;}
 }
 static class MessagesStorage {
    int mentions,reads;
    void markMentionMessageAsRead(long channel,int id,long dialog){mentions++;}
    void markMessagesContentAsRead(long d,ArrayList<Integer> ids,int a,int b){reads++;}
 }
 static class NotificationCenter {
    static final int messagesReadContent=1,storiesReadUpdated=2;
    int content,story;
    void postNotificationName(int event,Object... arg){if(event==messagesReadContent)content++;if(event==storiesReadUpdated)story++;}
    static NotificationCenter[] slots={new NotificationCenter(),new NotificationCenter()};
    static NotificationCenter getInstance(int i){return slots[i];}
 }
 static class NotificationsController {
    int read;
    static NotificationsController[] slots={new NotificationsController(),new NotificationsController()};
    static NotificationsController getInstance(int i){return slots[i];}
    void processReadStories(long d,int id){read++;}
 }
 static class ApplicationLoader {
    static boolean isScreenOn=true,mainInterfacePausedStageQueue=false;
    static long mainInterfacePausedStageQueueTime=System.currentTimeMillis()-5000;
 }
 static class AndroidUtilities {
    static void runOnUIThread(Runnable r){r.run();}
 }
 static class ReadTask {
    int maxId=55,maxDate=66;long replyId,monoForumPeerId,dialogId;
    ReadTask(long id,long reply,long mono){dialogId=id;replyId=reply;monoForumPeerId=mono;}
 }
 static class MessagesController {
    final int currentAccount;
    final LongSparseArray<LongSparseArray<Boolean>>[] sendingTypings=new LongSparseArray[12];
    final Map<Long,Boolean> onlinePrivacy=new HashMap<>();
    final MessagesStorage storage=new MessagesStorage();
    final TLRPC.Chat chat=new TLRPC.Chat();
    TLRPC.User user;
    TLRPC.EncryptedChat enc=new TLRPC.TL_encryptedChat();
    boolean missingPeer,missingChannel,ignoreSetOnline,offlineSent;
    int statusSettingState,statusRequest,secretRead,dialogReadCalls;
    long lastStatusUpdateTime;
    MessagesController(int account){currentAccount=account;}
    static MessagesController[] slots={new MessagesController(0),new MessagesController(1)};
    static MessagesController getInstance(int a){return slots[a];}
    UserConfig getUserConfig(){return UserConfig.getInstance(currentAccount);}
    ConnectionsManager getConnectionsManager(){return ConnectionsManager.getInstance(currentAccount);}
    MessagesStorage getMessagesStorage(){return storage;}
    NotificationCenter getNotificationCenter(){return NotificationCenter.getInstance(currentAccount);}
    TLRPC.Chat getChat(long id){return chat;}
    Object getChatFull(long id){return null;}
    TLRPC.User getUser(long id){return user;}
    TLRPC.InputPeer getInputPeer(long id){if(missingPeer)return null;TLRPC.InputPeer p=id<0?new TLRPC.TL_inputPeerChannel():new TLRPC.InputPeer();p.channel_id=id<0?-id:0;return p;}
    TLRPC.InputPeer getInputChannel(long id){return missingChannel?null:new TLRPC.TL_inputPeerChannel();}
    TLRPC.EncryptedChat getEncryptedChat(int id){return enc;}
    void cancelTyping(int action,long d,long tid){}
    void processNewDifferenceParams(int a,int b,int c,int d){}
    void markMessageAsRead(long d,long randomId,int min){secretRead++;}
    void markDialogAsRead(long d,int a,int b,int c,boolean e,int f,int g,boolean h,int i){dialogReadCalls++;}
    NATIVE_METHODS
    STATUS
 }
 static class StoryStorage {int reads;void updateMaxReadId(long d,int id){reads++;}}
 static class Stories {
    final int currentAccount=0;
    final IntStore dialogIdToMaxReadId=new IntStore();
    final StoryStorage storiesStorage=new StoryStorage();
    STORY_METHOD
 }
 static class AgentCallback {
    int error,response;
    void onError(String s){error++;}
    void onResponse(String s){response++;}
 }
 static class YumiConfig {
    static boolean ai=true,write=true;
    static boolean isAiEnabled(){return ai;}
    static boolean isAiAgentSendMessagesEnabled(){return write;}
 }
 static class R {static class string {
    static final int YumiAiActionPermissionDisabled=1,YumiAiMarkReadAccountChanged=2,YumiAiMarkReadUnavailable=3,YumiAiGhostReadBlocked=4,YumiAiMarkReadRequestSubmitted=5;
 }}
 static class YumiLocale {static String getString(int i){return ""+i;}}
 static class Handler {void post(Runnable r){r.run();}}
 static final Handler mainHandler=new Handler();
 static boolean ownerAllowed=true;
 static boolean canApplyWrite(int a,long owner,AgentCallback cb){if(!ownerAllowed&&cb!=null)cb.onError("owner");return ownerAllowed;}
 static boolean canReportSubmittedWrite(int a,long owner,AgentCallback cb){return ownerAllowed;}
 AI
 static void yes(boolean ok,String message){checks++;if(!ok){failed++;System.err.println("FAIL: "+message);}}
 static ConnectionsManager conn(){return ConnectionsManager.getInstance(0);}
 static MessagesController setup(){
    MessagesController c=new MessagesController(0);
    MessagesController.slots[0]=c;conn().calls.clear();conn().pause=0;
    UserConfig.selectedAccount=0;UserConfig.getInstance(0).activated=true;
    ApplicationLoader.isScreenOn=true;ApplicationLoader.mainInterfacePausedStageQueue=false;
    ApplicationLoader.mainInterfacePausedStageQueueTime=System.currentTimeMillis()-5000;
    ChatObject.sendAsSelf=true;YumiConfig.ai=YumiConfig.write=ownerAllowed=true;
    NotificationCenter.slots[0]=new NotificationCenter();NotificationsController.slots[0]=new NotificationsController();
    return c;
 }
 static boolean sent(Class<?> cls){return conn().calls.size()==1&&cls.isInstance(conn().calls.get(0));}
 static void exercise(boolean formerGhost){
    staleGhost=formerGhost;
    int priorLookups=ghostLookups;
    MessagesController c;
    // Ordinary typing and native privacy/unsupported checks.
    for(int action=0;action<12;action++){
       c=setup();yes(c.sendTyping(7,4,action,"",0)&&sent(TLRPC.TL_messages_setTyping.class),"typing route "+action+" formerGhost="+formerGhost);
       yes(!c.sendTyping(7,4,action,"",0)&&conn().calls.size()==1,"duplicate native typing gate");
    }
    c=setup();yes(!c.sendTyping(0,0,0,null,0)&&conn().calls.isEmpty(),"zero dialog blocked");
    c=setup();yes(!c.sendTyping(7,0,-1,null,0)&&conn().calls.isEmpty(),"negative action blocked");
    c=setup();yes(!c.sendTyping(41,0,0,null,0)&&conn().calls.isEmpty(),"self typing blocked");
    c=setup();ChatObject.sendAsSelf=false;yes(!c.sendTyping(-7,0,0,null,0)&&conn().calls.isEmpty(),"send-as privacy retained");
    c=setup();c.chat.megagroup=false;yes(!c.sendTyping(-7,0,0,null,0)&&conn().calls.isEmpty(),"broadcast typing blocked");
    c=setup();c.user=new TLRPC.User();c.user.id=7;c.user.status=new TLRPC.UserStatus();c.user.status.expires=100;
    yes(!c.sendTyping(7,0,0,null,0)&&conn().calls.isEmpty(),"offline native peer typing restriction retained");
    c.onlinePrivacy.put(7L,true);yes(c.sendTyping(7,0,0,null,0)&&sent(TLRPC.TL_messages_setTyping.class),"native permitted peer typing");
    c=setup();yes(c.sendTyping(99,0,0,null,0)&&sent(TLRPC.TL_messages_setEncryptedTyping.class),"valid encrypted typing");
    c=setup();yes(!c.sendTyping(99,0,1,null,0)&&conn().calls.isEmpty(),"encrypted unsupported action");
    c=setup();c.enc.auth_key=null;c.sendTyping(99,0,0,null,0);yes(conn().calls.isEmpty(),"encrypted missing key not sent");
    c=setup();c.missingPeer=true;yes(!c.sendTyping(7,0,0,null,0)&&conn().calls.isEmpty(),"missing peer typing rejected");

    // Ordinary message/content reads and original native route selection.
    c=setup();c.completeReadTask(new ReadTask(7,0,0));yes(sent(TLRPC.TL_messages_readHistory.class),"ordinary history read");
    c=setup();c.completeReadTask(new ReadTask(-7,0,0));yes(sent(TLRPC.TL_channels_readHistory.class),"channel history read");
    c=setup();c.completeReadTask(new ReadTask(-7,3,0));yes(sent(TLRPC.TL_messages_readDiscussion.class),"discussion history read");
    c=setup();c.completeReadTask(new ReadTask(-7,3,8));yes(sent(TLRPC.TL_messages_readSavedHistory.class),"saved history route");
    c=setup();c.completeReadTask(new ReadTask(99,0,0));yes(sent(TLRPC.TL_messages_readEncryptedHistory.class),"encrypted history read");
    c=setup();c.enc.auth_key=null;c.completeReadTask(new ReadTask(99,0,0));yes(conn().calls.isEmpty(),"missing encrypted key blocks read");
    c=setup();MessageObject m=new MessageObject(17,7);m.messageOwner.mentioned=true;c.markMessageContentAsRead(m);
    yes(sent(TLRPC.TL_messages_readMessageContents.class)&&c.storage.mentions==1&&c.storage.reads==1&&c.getNotificationCenter().content==1,"ordinary listened mark + local events");
    c=setup();m=new MessageObject(17,-7);m.messageOwner.peer_id.channel_id=7;c.markMessageContentAsRead(m);yes(sent(TLRPC.TL_channels_readMessageContents.class),"channel listened mark");
    c=setup();m=new MessageObject(17,-7);m.messageOwner.peer_id.channel_id=7;c.missingChannel=true;c.markMessageContentAsRead(m);yes(conn().calls.isEmpty(),"missing channel guard");
    c=setup();m=new MessageObject(-5,99);c.markMessageContentAsRead(m);yes(c.secretRead==1&&conn().calls.isEmpty(),"native negative-id secret helper");
    c=setup();m=new MessageObject(17,7);m.scheduled=true;c.markMessageContentAsRead(m);yes(conn().calls.isEmpty()&&c.storage.reads==0,"scheduled content remains untouched");

    // Story read sends only on actual new story; profile storage distinction preserved.
    c=setup();Stories s=new Stories();TL_stories.PeerStories peer=new TL_stories.PeerStories();peer.peer.id=7;
    TL_stories.StoryItem item=new TL_stories.StoryItem();item.id=8;item.justUploaded=true;
    yes(s.markStoryAsRead(peer,item,false)&&sent(TL_stories.TL_stories_readStories.class)&&!item.justUploaded&&peer.max_read_id==8&&s.storiesStorage.reads==1,"new story view route");
    yes(!s.markStoryAsRead(peer,item,false)&&conn().calls.size()==1&&s.storiesStorage.reads==1,"already-read story ignored");
    c=setup();s=new Stories();peer=new TL_stories.PeerStories();peer.peer.id=7;item=new TL_stories.StoryItem();item.id=9;
    yes(s.markStoryAsRead(peer,item,true)&&sent(TL_stories.TL_stories_readStories.class)&&s.storiesStorage.reads==0,"profile story storage behavior retained");
    c=setup();s=new Stories();yes(!s.markStoryAsRead(null,null,false)&&conn().calls.isEmpty(),"missing story rejected");

    // Native online/offline constraints, no direct startup status write.
    c=setup();c.statusTick();yes(sent(TL_account.updateStatus.class)&&!((TL_account.updateStatus)conn().calls.get(0)).offline,"foreground native online");
    c=setup();ApplicationLoader.isScreenOn=false;c.statusTick();yes(sent(TL_account.updateStatus.class)&&((TL_account.updateStatus)conn().calls.get(0)).offline,"screen-off native offline");
    c=setup();c.ignoreSetOnline=true;c.statusTick();yes(sent(TL_account.updateStatus.class)&&((TL_account.updateStatus)conn().calls.get(0)).offline,"ignoreSetOnline retained");
    c=setup();UserConfig.getInstance(0).activated=false;c.statusTick();yes(conn().calls.isEmpty(),"inactive account no status");
    c=setup();c.offlineSent=true;ApplicationLoader.isScreenOn=false;c.statusTick();yes(conn().calls.isEmpty(),"already-offline native no duplicate");

    // AI explicit confirmed path still needs account, owner, permission and valid dialog.
    c=setup();AgentCallback cb=new AgentCallback();confirmMarkChatRead(0,7,55,cb);yes(c.dialogReadCalls==1&&cb.response==1&&cb.error==0,"AI explicitly confirmed allowed read");
    c=setup();cb=new AgentCallback();YumiConfig.write=false;confirmMarkChatRead(0,7,55,cb);yes(c.dialogReadCalls==0&&cb.error==1,"AI action permission retained");
    c=setup();cb=new AgentCallback();YumiConfig.ai=false;confirmMarkChatRead(0,7,55,cb);yes(c.dialogReadCalls==0&&cb.error==1,"AI disabled gate retained");
    c=setup();cb=new AgentCallback();ownerAllowed=false;confirmMarkChatRead(0,7,55,cb);yes(c.dialogReadCalls==0&&cb.error==1,"AI current owner gate retained");
    c=setup();cb=new AgentCallback();confirmMarkChatRead(1,7,55,cb);yes(c.dialogReadCalls==0&&cb.error==1,"AI selected-account gate retained");
    c=setup();cb=new AgentCallback();confirmMarkChatRead(0,99,55,cb);yes(c.dialogReadCalls==0&&cb.error==1,"AI encrypted restriction retained");
    c=setup();cb=new AgentCallback();confirmMarkChatRead(0,7,0,cb);yes(c.dialogReadCalls==0&&cb.error==1,"AI no-message restriction retained");
    yes(ghostLookups==priorLookups,"no former custom Ghost state consulted in native entry points");
 }
 public static void main(String[] args){
    exercise(false);exercise(true);
    if(failed>0)throw new AssertionError(failed+" failures out of "+checks+" extracted native/AI checks");
    System.out.println("PASS: "+checks+" actual extracted native read/typing/story/status and AI scope checks; synthetic RPC sink");
 }
}
""".replace('NATIVE_METHODS',m).replace('    STATUS\n','    '+status+'\n').replace('    STORY_METHOD\n','    '+story+'\n').replace(' AI\n',' '+ai+'\n')
with tempfile.TemporaryDirectory() as d:
    j=Path(d)/'Check.java';j.write_text(harness)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(j)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
# Ensure deleted feature doesn't resurrect via startup/account switching.
for rel in ('messenger/MessagesController.java','ui/Stories/StoriesController.java','messenger/yumigram/ai/YumiAgentEngine.java',
            'ui/LaunchActivity.java','ui/ExternalActionActivity.java','messenger/AppStartReceiver.java','messenger/yumigram/style/UiStyleManager.java'):
    data=normalize_tl_fixture_names((src/rel).read_text())
    assert not any(x in data for x in ('YumiGhostController','YumiGhostTileService','YumiGhostRefreshReceiver')), rel
start=normalize_tl_fixture_names((src/'messenger/AppStartReceiver.java').read_text())
for required in ('Intent.ACTION_BOOT_COMPLETED','YumiPlayerController.restoreSleepTimer(context)','SharedConfig.loadConfig()',
                 'SharedConfig.appLocked = true','ApplicationLoader.startPushService()'):
    assert required in start
assert not (src/'ui/YumiGhostTileService.java').exists()
assert not (src/'messenger/yumigram/YumiGhostRefreshReceiver.java').exists()
print("PASS: startup/account switches no Ghost call; boot sleep timer/passcode/push retained")

# Exact manifest registrations: the normal boot receiver and unrelated sleep timer
# remain; only the custom Ghost tile/scheduled refresh entries are removed.
import xml.etree.ElementTree as ET
manifest=root/'TMessagesProj/src/main/AndroidManifest.xml'
ns='{http://schemas.android.com/apk/res/android}'
app=ET.parse(manifest).getroot().find('application')
assert app is not None
names={item.get(ns+'name'):item for item in app if item.get(ns+'name')}
assert 'org.telegram.ui.YumiGhostTileService' not in names
assert 'org.telegram.messenger.yumigram.YumiGhostRefreshReceiver' not in names
assert 'org.telegram.messenger.yumigram.player.YumiSleepTimerReceiver' in names
boot=names['.AppStartReceiver']
actions={v.get(ns+'name') for filt in boot.findall('intent-filter') for v in filt.findall('action')}
assert 'android.intent.action.BOOT_COMPLETED' in actions and 'org.telegram.start' in actions
assert not any(x in actions for x in ('android.intent.action.TIME_SET','android.intent.action.TIMEZONE_CHANGED','android.intent.action.DATE_CHANGED','android.intent.action.MY_PACKAGE_REPLACED'))
print("PASS: main manifest removes only Ghost components and Ghost-only nonboot filters")
