#!/usr/bin/env python3
"""Actual native story continuation and retired-owner a11y guards, synthetic callbacks only."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os,subprocess,tempfile,sys
root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
story=normalize_tl_fixture_names(Path(sys.argv[1]).read_text()) if len(sys.argv)>1 else normalize_tl_fixture_names((ui/'Stories/StoriesUtilities.java').read_text())
dialog=normalize_tl_fixture_names((ui/'Cells/DialogCell.java').read_text())
def method(s,sig,default=''):
 a=s.find(sig)
 if a<0:return default
 b=s.index('{',a)+1;depth=1
 while depth:
  depth+=(s[b]=='{')-(s[b]=='}');b+=1
 return s[a:b]
operation=method(story,'public static class UserStoriesLoadOperation')
binding=method(dialog,'public void setDialog(long dialog_id, MessageObject messageObject, int date, boolean useMe, boolean animated)')
binding=binding.split('        if (currentDialogId != dialog_id) {',1)[1].split('        lastDialogChangedTime',1)[0]
binding='void bindDialog(long dialog_id){if(currentDialogId != dialog_id){'+binding+'}'
assert dialog.count('if (profileChannelAccountScoped) storyParams.reset();')==2
avatar=method(story,'public static class AvatarStoryParams')
reset_story=method(avatar,'public void reset()')
defaults='\n'.join(method(story,k,fallback) for k,fallback in [
 ('public boolean usesScopedStoryLoadContinuation()','public boolean usesScopedStoryLoadContinuation(){return false;}'),
 ('public boolean isStoryLoadOwnerCurrent(int account)','public boolean isStoryLoadOwnerCurrent(int account){return true;}'),
 ('public boolean canContinueStoryLoad(int account, boolean canceled)','public boolean canContinueStoryLoad(int account,boolean canceled){return true;}')])
overrides='\n'.join(method(dialog,k) for k in [
 'public boolean usesScopedStoryLoadContinuation()', 'public boolean isStoryLoadOwnerCurrent(int account)',
 'public boolean canContinueStoryLoad(int account, boolean canceled)'])
node=method(dialog,'public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info)').split('if (isFolderCell()',1)[0]
node=node.replace('super.onInitializeAccessibilityNodeInfo(info);','superNode(info);')+'}'
event=method(dialog,'public void onPopulateAccessibilityEvent(AccessibilityEvent event)').split('if (!isProfileChannelPreviewOwnerCurrent())',1)[1].split('}',1)[0]
event='void populate(AccessibilityEvent event){superEvent(event);if(!isProfileChannelPreviewOwnerCurrent())'+event+'} }'
init=method(dialog,'public void onInitializeAccessibilityEvent(AccessibilityEvent event)').replace('super.onInitializeAccessibilityEvent(event);','superEvent(event);')
click=method(dialog,'public boolean performAccessibilityAction(int action, Bundle arguments)').split('if (!isProfileChannelPreviewOwnerCurrent()) return false;',1)[0]+'if(!isProfileChannelPreviewOwnerCurrent())return false;return true;}'
source='''
import java.util.*;
class Scope {
 static class UserConfig {
  static int selectedAccount;static UserConfig[] slots={new UserConfig(11),new UserConfig(22)};
  long owner;UserConfig(long o){owner=o;}long getClientUserId(){return owner;}
  static UserConfig getInstance(int slot){return slots[slot];}
 }
 static class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}void invalidate(){}}
 static class AccessibilityEvent {
  List<String> text=new ArrayList<>();String desc;boolean enabled=true;
  List<String> getText(){return text;}
  void setContentDescription(CharSequence s){desc=s==null?null:s.toString();}
  void setEnabled(boolean e){enabled=e;}
 }
 static class AccessibilityNodeInfo {
  static class AccessibilityAction {}
  List<AccessibilityAction> actions=new ArrayList<>();
  boolean visible=true,enabled=true,clickable=true,longClickable=true,focusable=true;String text,desc;
  void setText(CharSequence s){text=s==null?null:s.toString();}
  void setContentDescription(CharSequence s){desc=s==null?null:s.toString();}
  void setVisibleToUser(boolean b){visible=b;}void setEnabled(boolean b){enabled=b;}
  void setClickable(boolean b){clickable=b;}void setLongClickable(boolean b){longClickable=b;}void setFocusable(boolean b){focusable=b;}
  List<AccessibilityAction> getActionList(){return actions;}void removeAction(AccessibilityAction a){actions.remove(a);}
 }
 static class Bundle {}
 static class DialogCell extends View {
  boolean profileChannelAccountScoped=true;long profileChannelPreviewOwner=11;int currentAccount;
  String content="synthetic old content";long currentDialogId=-9;int lastStatusDrawableParams;
  BIND_DIALOG
  String getContentDescription(){return content;}void setContentDescription(CharSequence s){content=s==null?null:s.toString();}
  void superNode(AccessibilityNodeInfo i){i.setText(content);i.setContentDescription(content);i.actions.add(new AccessibilityNodeInfo.AccessibilityAction());}
  void superEvent(AccessibilityEvent e){if(content!=null)e.getText().add(content);e.setContentDescription(content);}
  OWNER_METHOD
  STORY_METHOD
  CLEAR_A11Y
  NODE
  EVENT
  INIT
  CLICK
  AvatarStoryParams storyParams=new AvatarStoryParams(){
    OVERRIDES
  };
 }
 static class TLRPC {
  static class User {long id;boolean stories_unavailable;}
  static class Chat {long id;boolean stories_unavailable;}
 }
 static class TL_stories {
  static class TL_stories_getPeerStories {long peer;}
  static class PeerStories {List<Object> stories=new ArrayList<>();PeerStories(){stories.add(new Object());}}
  static class TL_stories_peerStories {Object users,chats;PeerStories stories=new PeerStories();}
 }
 static class StoriesController {
  int writes,loadingTrue,loadingFalse;void setLoading(long did,boolean loading){if(loading)loadingTrue++;else loadingFalse++;}
  void putStories(long did,TL_stories.PeerStories s){writes++;}
 }
 static class MessagesController {
  static MessagesController[] instances={new MessagesController(),new MessagesController()};
  StoriesController stories=new StoriesController();int writes;
  static MessagesController getInstance(int account){return instances[account];}
  StoriesController getStoriesController(){return stories;}
  long getInputPeer(long did){return did;}
  void putUsers(Object users,boolean cache){writes++;}void putChats(Object chats,boolean cache){writes++;}
  TLRPC.User getUser(long did){return null;}TLRPC.Chat getChat(long did){return null;}
  void putUser(TLRPC.User u,boolean b){writes++;}void putChat(TLRPC.Chat c,boolean b){writes++;}
 }
 static class MessagesStorage {
  static MessagesStorage getInstance(int a){return new MessagesStorage();}
  void putUsersAndChats(Object u,Object c,boolean a,boolean b){}
 }
 static class ConnectionsManager {
  interface Callback{void onResult(Object response,Object error);}
  static ConnectionsManager[] instances={new ConnectionsManager(),new ConnectionsManager()};
  int requests,cancels;List<Callback> callbacks=new ArrayList<>();
  static int generateClassGuid(){return 17;}
  static ConnectionsManager getInstance(int a){return instances[a];}
  int sendRequest(Object req,Callback c){requests++;callbacks.add(c);return requests;}
  void cancelRequest(int id,boolean notify){cancels++;}
  void reply(int i){callbacks.get(i).onResult(new TL_stories.TL_stories_peerStories(),null);}
 }
 static class AndroidUtilities {
  static List<Runnable> delayed=new ArrayList<>();
  static void runOnUIThread(Runnable r){r.run();}
  static void runOnUIThread(Runnable r,long delay){delayed.add(r);}
 }
 static int mediaReads,mediaAccount;static Runnable mediaReady;
 static void ensureStoryFileLoaded(TL_stories.PeerStories stories,Runnable r){mediaReads++;mediaAccount=UserConfig.selectedAccount;mediaReady=r;}
 static class AvatarStoryParams {
  UserStoriesLoadOperation operation;int opens;
  Object buttonBounce;boolean pressed;
  RESET_STORY
  DEFAULTS
  void openStory(long did,Runnable r){opens++;}
 }
 OPERATION
 static void reset(){
  UserConfig.selectedAccount=0;UserConfig.slots[0].owner=11;UserConfig.slots[1].owner=22;
  MessagesController.instances=new MessagesController[]{new MessagesController(),new MessagesController()};
  ConnectionsManager.instances=new ConnectionsManager[]{new ConnectionsManager(),new ConnectionsManager()};
  mediaReads=0;mediaAccount=-1;mediaReady=null;AndroidUtilities.delayed.clear();
 }
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void delayed(){ArrayList<Runnable> all=new ArrayList<>(AndroidUtilities.delayed);AndroidUtilities.delayed.clear();for(var r:all)r.run();}
 public static void main(String[] args){
  if(args[0].equals("baseline")){
   reset();DialogCell c=new DialogCell();new UserStoriesLoadOperation().load(-9,c,c.storyParams);
   UserConfig.selectedAccount=1;ConnectionsManager.getInstance(0).reply(0);
   req(mediaReads==0,"old callback enters global media lookup in wrong selected slot");return;
  }
  int count=0;
  for(int stale=0;stale<7;stale++){
   reset();DialogCell c=new DialogCell();var owner=c.storyParams;
   if(stale==1)UserConfig.selectedAccount=1;
   UserStoriesLoadOperation op=new UserStoriesLoadOperation();op.load(-9,c,owner);
   if(stale==1){req(ConnectionsManager.getInstance(1).requests==0,"mismatch before load");continue;}
   req(ConnectionsManager.getInstance(0).requests==1&&owner.operation==op,"actual origin load");
   if(stale==2)UserConfig.selectedAccount=1;
   if(stale==3)UserConfig.slots[0].owner=99;
   if(stale==4)op.cancel();
   if(stale==5)c.attached=false;
   if(stale==6){UserConfig.slots[0].owner=99;op.cancel();req(ConnectionsManager.getInstance(0).cancels==0,"retired slot no cancel");}
   ConnectionsManager.getInstance(0).reply(0);
   req(mediaReads==(stale==0?1:0),"response continuation stale="+stale);
   req(MessagesController.getInstance(0).writes==(stale==0?2:0),"own cache writes only valid scope");
   req(MessagesController.getInstance(0).stories.loadingFalse==(stale==3||stale==6||stale==0?0:stale==4?2:1),"old owner no cleanup writes");
   if(stale==0){req(mediaAccount==0,"original media account");mediaReady.run();mediaReady.run();req(owner.opens==1&&owner.operation==op,"one-shot before delayed cleanup");delayed();req(owner.opens==1&&owner.operation==null,"fresh native open and cleanup");}
   else req(owner.opens==0,"stale never opens");
   count++;
  }
  int completionCases=0;
  for(int stale=0;stale<4;stale++){
   reset();DialogCell c=new DialogCell();var op=new UserStoriesLoadOperation();op.load(-9,c,c.storyParams);
   ConnectionsManager.getInstance(0).reply(0);req(mediaReads==1&&mediaAccount==0,"valid initial media stage");
   if(stale==1)UserConfig.selectedAccount=1;
   if(stale==2)UserConfig.slots[0].owner=99;
   if(stale==3)op.cancel();
   mediaReady.run();delayed();
   req(c.storyParams.opens==(stale==0?1:0),"stale media completion must not open");
   if(stale==2)req(MessagesController.getInstance(0).stories.loadingFalse==0,"retired owner no loading cleanup");
   completionCases++;
  }
  reset();DialogCell c=new DialogCell();var old=new UserStoriesLoadOperation();old.load(-9,c,c.storyParams);
  var next=new UserStoriesLoadOperation();next.load(-9,c,c.storyParams);
  int clears=MessagesController.getInstance(0).stories.loadingFalse;
  ConnectionsManager.getInstance(0).reply(0);
  req(c.storyParams.operation==next&&mediaReads==0&&MessagesController.getInstance(0).stories.loadingFalse==clears,"older callback cannot clear newer load");
  ConnectionsManager.getInstance(0).reply(1);mediaReady.run();delayed();req(c.storyParams.opens==1,"latest opens");
  reset();DialogCell recycled=new DialogCell();var pending=new UserStoriesLoadOperation();
  pending.load(-9,recycled,recycled.storyParams);
  recycled.bindDialog(-9);req(recycled.storyParams.operation==pending&&!pending.canceled,"same channel no cancellation");
  recycled.bindDialog(-10);req(pending.canceled&&recycled.storyParams.operation==null,"new channel cancels before draw");
  ConnectionsManager.getInstance(0).reply(0);req(mediaReads==0&&recycled.storyParams.opens==0,"recycled channel old response suppressed");
  reset();DialogCell recycledReady=new DialogCell();var oldMedia=new UserStoriesLoadOperation();
  oldMedia.load(-9,recycledReady,recycledReady.storyParams);ConnectionsManager.getInstance(0).reply(0);
  recycledReady.bindDialog(-10);mediaReady.run();delayed();req(recycledReady.storyParams.opens==0,"recycled channel old media callback suppressed");
  reset();var legacy=new AvatarStoryParams();new UserStoriesLoadOperation().load(-9,new View(),legacy);
  UserConfig.selectedAccount=1;ConnectionsManager.getInstance(0).reply(0);req(mediaReads==1&&mediaAccount==1,"unscoped native default unchanged");
  mediaReady.run();mediaReady.run();delayed();req(legacy.opens==2,"legacy native callback behavior unchanged");
  int accessibility=0;
  for(int scope=0;scope<3;scope++){
   reset();DialogCell cell=new DialogCell();
   if(scope==1)UserConfig.selectedAccount=1; // same original owner, static preview content still accessible
   if(scope==2)UserConfig.slots[0].owner=99;
   AccessibilityNodeInfo node=new AccessibilityNodeInfo();cell.onInitializeAccessibilityNodeInfo(node);
   AccessibilityEvent e=new AccessibilityEvent();cell.onInitializeAccessibilityEvent(e);cell.populate(e);
   req((node.text!=null)==(scope!=2)&&(node.desc!=null)==(scope!=2),"retired owner node text");
   req(node.visible==(scope!=2)&&node.clickable==(scope!=2)&&!node.actions.isEmpty()==(scope!=2),"retired owner action visibility");
   req(!e.getText().isEmpty()==(scope!=2)&&(e.desc!=null)==(scope!=2),"retired owner event text");
   req(cell.performAccessibilityAction(16,new Bundle())==(scope!=2),"retired owner direct accessibility click");
   accessibility++;
  }
  System.out.println("PASS: "+count+" response scopes + "+completionCases+" media completion scopes + pre-load mismatch, same-channel no-op/rebind/cancel/duplicate/legacy and "+accessibility+" owner a11y modes");
 }
}
'''
source=source.replace('BIND_DIALOG',binding).replace('RESET_STORY',reset_story).replace('DEFAULTS',defaults).replace('OVERRIDES',overrides).replace('OPERATION',operation).replace('OWNER_METHOD',method(dialog,'private boolean isProfileChannelPreviewOwnerCurrent()')).replace('STORY_METHOD',method(dialog,'private boolean canUseProfileChannelStoryAccount()')).replace('CLEAR_A11Y',method(dialog,'private void clearRetiredProfileChannelAccessibilityEvent(')).replace('NODE',node).replace('EVENT',event).replace('INIT',init).replace('CLICK',click)
# Exact anonymous-class outer instance qualifier comes from production DialogCell.
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'Scope.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'Scope','baseline' if len(sys.argv)>1 else 'all'],check=True)
