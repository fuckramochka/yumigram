#!/usr/bin/env python3
"""Actual V2 call action refresh and click guards, synthetic users only (no calls)."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os,re,subprocess,tempfile
root=Path(__file__).resolve().parents[2]
p=normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text())
def method(sig):
 i=p.index(sig); j=p.index('{',i)+1;d=1
 while d:
  d+=(p[j]=='{')-(p[j]=='}');j+=1
 return p[i:j]
call=method('private void onCallClicked(').split('} else if (chatId != 0) {')[0]+'}\n}'
event=p.split('} else if (id == NotificationCenter.userInfoDidLoad) {',1)[1].split('} else if (id == NotificationCenter.privacyRulesUpdated)',1)[0]
assert 'if (account == currentAccount) refreshProfileV2CallActions();' in event
assert 'if (isOpen) refreshProfileV2CallActions();' in method('\n    public void onTransitionAnimationEnd(')
assert 'refreshProfileV2CallActions();' in method('\n    public void onBecomeFullyVisible(')
assert 'final TLRPC.UserFull callInfo = isProfileV2User() ? getProfileV2AvailableCallInfo(user) : userInfo;' in p
assert 'if (isProfileV2User()) profileV2VideoCallAvailable = videoCallItemVisible;' in p
assert 'getMessagesController().loadFullUser(getMessagesController().getUser(userId), classGuid, true);' in p
source='''
class CallState {
 static class TLRPC {
  static class User {long id=7;boolean self;}
  static class UserFull {long id=7;boolean phone_calls_available,video_calls_available,phone_calls_private;}
 }
 static class UserObject {static boolean isUserSelf(TLRPC.User user){return user.self;}}
 static class UserConfig {static int selectedAccount;}
 static class ProfileActionsView {
  static final int MODE_USER=1,KEY_CALL=5,KEY_VIDEO=6;
  int mode=MODE_USER, commits;
  boolean call,video;
  void beginApplyingActions(){}
  void set(int key,boolean value){if(key==KEY_CALL)call=value;else if(key==KEY_VIDEO)video=value;else throw new AssertionError();}
  void commitActions(){commits++;}
 }
 static class Controller {
  TLRPC.User user=new TLRPC.User();
  TLRPC.UserFull full=new TLRPC.UserFull();
  TLRPC.User getUser(long id){return user;}
  TLRPC.UserFull getUserFull(long id){return full;}
 }
 static class VoIPHelper {
  static int calls;
  static TLRPC.UserFull received;
  static boolean video,videoAvailable;
  static void startCall(TLRPC.User user,boolean v,boolean va,Object a,TLRPC.UserFull f,Object account){
   calls++;received=f;video=v;videoAvailable=va;
  }
 }
 boolean v2=true,isCallAvailable,profileV2VideoCallAvailable,openAnimationInProgress,transitionAnimationInProress;
 ProfileActionsView actionsView=new ProfileActionsView();
 long userId=7;int currentAccount;
 Controller[] controllers={new Controller(),new Controller()};
 TLRPC.UserFull userInfo=new TLRPC.UserFull();
 Object activity=new Object();
 boolean isProfileV2User(){return v2;}
 boolean isPaused(){return false;}
 // Scope and actual permission route are tested by check_profile_v2_call_permission.py.
 void startProfileV2Call(TLRPC.User user,boolean video){
   TLRPC.UserFull full=getProfileV2CallClickInfo(user,video);
   if(full==null){refreshProfileV2CallActions();return;}
   VoIPHelper.startCall(user,video,full.video_calls_available,getParentActivity(),full,getAccountInstance());
 }
 Controller getMessagesController(){return controllers[currentAccount];}
 Object getParentActivity(){return activity;}
 Object getAccountInstance(){return this;}
 METHODS
 static void require(boolean ok,String what){if(!ok)throw new AssertionError(what);}
 public static void main(String[] args){
 int count=0;
 for(boolean oldCall:new boolean[]{false,true})for(boolean oldVideo:new boolean[]{false,true})
 for(boolean phone:new boolean[]{false,true})for(boolean video:new boolean[]{false,true})
 for(int scenario=0;scenario<9;scenario++){
  CallState p=new CallState();UserConfig.selectedAccount=0;
  p.isCallAvailable=p.actionsView.call=oldCall;p.profileV2VideoCallAvailable=p.actionsView.video=oldVideo;
  TLRPC.UserFull current=p.controllers[0].full;
  current.phone_calls_available=phone;current.video_calls_available=video;
  p.userInfo.phone_calls_available=!phone;p.userInfo.video_calls_available=!video; // stale event payload
  if(scenario==1)p.controllers[0].full=null;
  if(scenario==2)current.id=8;
  if(scenario==3)p.controllers[0].user.self=true;
  if(scenario==4)p.controllers[0].user.id=8;
  if(scenario==5)p.controllers[0].user=null;
  if(scenario==6)p.openAnimationInProgress=true;
  if(scenario==7)p.transitionAnimationInProress=true;
  if(scenario==8)p.v2=false;
  boolean visible=phone&&scenario==0;
  boolean defer=scenario>=6;
  p.refreshProfileV2CallActions();
  require(p.actionsView.call==(defer?oldCall:visible),"call visibility");
  require(p.actionsView.video==(defer?oldVideo:visible&&video),"video visibility");
  int commits=p.actionsView.commits;
  p.refreshProfileV2CallActions();require(p.actionsView.commits==commits,"same-state notification must not relayout");
  if(scenario==6||scenario==7){
   p.openAnimationInProgress=false;p.transitionAnimationInProress=false;p.refreshProfileV2CallActions();
   require(p.actionsView.call==phone&&p.actionsView.video==(phone&&video),"settled refresh");
  }
  count++;
 }
 int taps=0;
 for(boolean video:new boolean[]{false,true})for(boolean phone:new boolean[]{false,true})
 for(boolean videoAvailable:new boolean[]{false,true})for(boolean privateCalls:new boolean[]{false,true})
 for(int scenario=0;scenario<8;scenario++){
   CallState p=new CallState();UserConfig.selectedAccount=0;
   TLRPC.UserFull full=p.controllers[0].full;
   full.phone_calls_available=phone;full.video_calls_available=videoAvailable;full.phone_calls_private=privateCalls;
   // Only latest viewing-account full contributes; stale legacy payload/other slot disagree.
   p.userInfo.phone_calls_available=!phone;p.userInfo.video_calls_available=!videoAvailable;
   p.controllers[1].full.phone_calls_available=!phone;p.controllers[1].full.video_calls_available=!videoAvailable;
   if(scenario==1)p.controllers[0].full=null;
   if(scenario==2)full.id=8;
   if(scenario==3)p.controllers[0].user.self=true;
   if(scenario==4)p.controllers[0].user.id=8;
   if(scenario==5)UserConfig.selectedAccount=1;
   if(scenario==6)p.activity=null;
   if(scenario==7)p.v2=false;
   VoIPHelper.calls=0;VoIPHelper.received=null;
   p.onCallClicked(video);
   boolean allowed=scenario==7||scenario==0&&phone&&(!video||videoAvailable);
   require(VoIPHelper.calls==(allowed?1:0),"native route phone="+phone+" video="+video+" scenario="+scenario);
   if(allowed){
    require(VoIPHelper.received==(scenario==7?p.userInfo:full),"fresh UserFull incl. native privacy flags");
    require(VoIPHelper.video==video&&VoIPHelper.videoAvailable==(scenario==7?!videoAvailable:videoAvailable),"native video arguments");
   }
   taps++;
 }
 System.out.println("PASS: "+count+" cached/fresh/animation call action cases + "+taps+" explicit circle availability cases; no calls");
 }
}
'''.replace('METHODS','\n'.join(method(s) for s in ['private TLRPC.UserFull getProfileV2AvailableCallInfo(','private void refreshProfileV2CallActions(','private TLRPC.UserFull getProfileV2CallClickInfo('])+call)
with tempfile.TemporaryDirectory() as d:
 f=Path(d)/'CallState.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
 subprocess.run(['java','-cp',d,'CallState'],check=True)
