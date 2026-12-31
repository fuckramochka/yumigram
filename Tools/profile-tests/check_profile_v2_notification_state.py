#!/usr/bin/env python3
"""Actual V2 action refresh + canonical native mute predicate, no account I/O."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os,subprocess,tempfile,sys
root=Path(__file__).resolve().parents[2]
p=normalize_tl_fixture_names(Path(sys.argv[1]).read_text()) if len(sys.argv)>1 else normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text())
controller=normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java').read_text())
def method(source,sig,default=None):
 a=source.find(sig)
 if a<0 and default is not None:return default
 if a<0:raise ValueError(sig)
 b=source.index('{',a)+1;d=1
 while d:
  d+=(source[b]=='{')-(source[b]=='}');b+=1
 return source[a:b]
event=p.split('} else if (id == NotificationCenter.notificationsSettingsUpdated) {',1)[1].split('} else if',1)[0] if 'id == NotificationCenter.notificationsSettingsUpdated)' in p else ''
native=method(controller,'public boolean isDialogMuted(long dialogId, long topicId)')+'\n'+method(controller,'public boolean isDialogMuted(long dialogId, long topicId, TLRPC.Chat chat)')
source='''
import java.util.*;
class NotificationState {
 static class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 static class ProfileActionsView {
  boolean enabled;int calls,changes;
  void setNotifications(boolean e){calls++;if(e!=enabled)changes++;enabled=e;}
 }
 static class ListAdapter {int changes;void notifyItemChanged(int row){changes++;}}
 static class UserConfig {static int selectedAccount;long owner=1;long getClientUserId(){return owner;}}
 static class SharedPreferences {
  Map<String,Integer> data=new HashMap<>();
  boolean contains(String k){return data.containsKey(k);}
  int getInt(String k,int fallback){return data.getOrDefault(k,fallback);}
 }
 static class NotificationsController {
  static String getSharedPrefKey(long did,long topic){return did+":"+topic;}
  boolean enabled=true;
  boolean isGlobalNotificationsEnabled(long d,boolean a,boolean b){return enabled;}
  boolean isGlobalNotificationsEnabled(long d,Boolean force,boolean a,boolean b){return enabled;}
 }
 static class TLRPC {static class Chat{boolean megagroup;}}
 static class ChatObject {static boolean isChannel(TLRPC.Chat c){return false;}}
 static class Connection {int now=100;int getCurrentTime(){return now;}}
 static class MessagesController {
  static MessagesController[] accounts=new MessagesController[2];
  SharedPreferences notificationsPreferences=new SharedPreferences();
  NotificationsController notifications=new NotificationsController();
  Connection connection=new Connection();
  static SharedPreferences getNotificationsSettings(int account){return accounts[account].notificationsPreferences;}
  NotificationsController getNotificationsController(){return notifications;}
  Connection getConnectionsManager(){return connection;}
  NATIVE
 }
 boolean v2=true,myProfile,paused,fullyVisible=true;
 int currentAccount,profileV2NotificationAccount,notificationsRow=3;
 long profileV2NotificationOwner=1,profileV2NotificationDialog=7,profileV2NotificationTopic=0;
 long dialogId=7,userId=7,chatId,topicId;
 UserConfig config=new UserConfig();
 View fragmentView=new View();ProfileActionsView actionsView=new ProfileActionsView();ListAdapter listAdapter=new ListAdapter();
 NotificationState(){MessagesController.accounts[0]=new MessagesController();MessagesController.accounts[1]=new MessagesController();UserConfig.selectedAccount=0;}
 boolean isProfileV2User(){return v2;}
 boolean isPaused(){return paused;}
 UserConfig getUserConfig(){return config;}
 MessagesController getMessagesController(){return MessagesController.accounts[currentAccount];}
 NotificationsController getNotificationsController(){return getMessagesController().notifications;}
 Connection getConnectionsManager(){return getMessagesController().connection;}
 long getDialogId(){return dialogId!=0?dialogId:userId!=0?userId:-chatId;}
 void event(int account){EVENT}
 METHODS
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args){
  if(args[0].equals("baseline")){
   var p=new NotificationState();p.updateNotifications(false);
   req(p.actionsView.enabled,"initial unmuted");
   p.getMessagesController().notificationsPreferences.data.put("notify2_7:0",2);
   p.event(0);req(!p.actionsView.enabled,"retained label stale after actual account notification event");
   return;
  }
  int checks=0;
  for(int mode:new int[]{-1,0,1,2,3})for(int until:new int[]{99,100,101,Integer.MAX_VALUE})
  for(boolean global:new boolean[]{false,true})for(long topic:new long[]{0,2})
  for(int scenario=0;scenario<13;scenario++){
   NotificationState p=new NotificationState();p.topicId=topic;p.profileV2NotificationTopic=topic;
   p.getMessagesController().notifications.enabled=global;
   var prefs=p.getMessagesController().notificationsPreferences;
   if(topic!=0)prefs.data.put("notify2_7:0",2); // native topic fallback
   if(mode!=-1)prefs.data.put("notify2_7:"+topic,mode);
   prefs.data.put("notifyuntil_7:"+topic,until);
   // Other account has opposite state but must never affect this profile.
   MessagesController.accounts[1].notifications.enabled=!global;
   p.actionsView.enabled=false;
   if(scenario==1)p.paused=true;
   if(scenario==2)p.fullyVisible=false;
   if(scenario==3)p.fragmentView=null;
   if(scenario==4)p.fragmentView.attached=false;
   if(scenario==5)p.actionsView=null;
   if(scenario==6)p.profileV2NotificationAccount=1;
   if(scenario==7)UserConfig.selectedAccount=1;
   if(scenario==8)p.config.owner=2;
   if(scenario==9)p.dialogId=8;
   if(scenario==10)p.topicId=3;
   if(scenario==11)p.v2=false;
   if(scenario==12)p.myProfile=true;
   if(scenario!=5){
    p.event(1);req(p.actionsView.calls==0,"foreign account event");
    p.event(0);
    req(p.actionsView.calls==(scenario==0?1:0),"scope scenario "+scenario);
    if(scenario==0){
     boolean expected=!p.getMessagesController().isDialogMuted(p.getDialogId(),p.topicId);
     req(p.actionsView.enabled==expected,"native label/action mismatch");
     int changes=p.actionsView.changes;p.event(0);req(p.actionsView.changes==changes,"no repeated same-state animation");
    }
   }else p.event(0);
   req(p.listAdapter.changes==0,"header update must not notify unrelated rows");
   checks++;
  }
  NotificationState p=new NotificationState();p.paused=true;p.updateNotifications(false);
  p.getMessagesController().notificationsPreferences.data.put("notify2_7:0",2);
  p.event(0);req(p.actionsView.enabled,"paused remains untouched");
  p.paused=false;p.refreshProfileV2NotificationAction();req(!p.actionsView.enabled,"resume reconciles mute");
  p.fullyVisible=false;p.getMessagesController().notificationsPreferences.data.put("notify2_7:0",3);
  p.getMessagesController().notificationsPreferences.data.put("notifyuntil_7:0",100);
  p.event(0);req(!p.actionsView.enabled,"hidden remains untouched");
  p.fullyVisible=true;p.getConnectionsManager().now=101;p.refreshProfileV2NotificationAction();
  req(p.actionsView.enabled,"reopen after actual timed expiry");
  p.v2=false;p.getConnectionsManager().now=100;
  req(p.isNotificationsEnabled(),"legacy exact boundary unchanged");
  System.out.println("PASS: "+checks+" native mute/expiry/topic/global/account/owner visibility cases + paused/resume/hidden checks");
 }
}
'''
methods='\n'.join([method(p,'private void refreshProfileV2NotificationAction()','void refreshProfileV2NotificationAction(){}'),method(p,'private void updateNotifications('),method(p,'private boolean isNotificationsEnabled()')])
source=source.replace('METHODS',methods).replace('NATIVE',native).replace('EVENT',event)
with tempfile.TemporaryDirectory() as d:
 f=Path(d)/'NotificationState.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
 subprocess.run(['java','-cp',d,'NotificationState','baseline' if len(sys.argv)>1 else 'all'],check=True)
if len(sys.argv)==1:
 assert 'getNotificationCenter().addWeakObserver(this, NotificationCenter.notificationsSettingsUpdated);' in p
 assert 'getNotificationCenter().removeObserver(this, NotificationCenter.notificationsSettingsUpdated);' in p
 assert 'profileV2NotificationDialog = getDialogId();' in p
 assert 'profileV2NotificationTopic = topicId;' in p
 assert 'refreshProfileV2NotificationAction();' in method(p,'\n    public void onResume(')
 assert 'refreshProfileV2NotificationAction();' in method(p,'\n    public void onBecomeFullyVisible(')
 for marker in ['public void onFragmentDestroy()','public void clearViews()']:
  assert 'profileV2NotificationOwner = 0;' in method(p,marker)
