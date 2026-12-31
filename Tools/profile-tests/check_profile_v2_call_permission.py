#!/usr/bin/env python3
"""Actual source VoIPHelper permission gates + scoped V2 callback; zero Android permission/call I/O."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os,subprocess,tempfile
root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
p=normalize_tl_fixture_names((ui/'ProfileActivity.java').read_text())
h=normalize_tl_fixture_names((ui/'Components/voip/VoIPHelper.java').read_text())
def extract(source,sig):
 a=source.index(sig);b=source.index('{',a)+1;d=1
 while d:
  d+=(source[b]=='{')-(source[b]=='}');b+=1
 return source[a:b]
assert 'if (isProfileV2User()) return;' in p.split('if (requestCode == 101 || requestCode == 102)',1)[1].split('} else if (requestCode == 103)',1)[0]
for event in ['public void onFragmentDestroy()', 'public void clearViews()', 'public void onBecomeFullyHidden()']:
 assert 'profileV2CallPermission = null;' in extract(p,event)
assert 'startProfileV2Call(getMessagesController().getUser(popupPeer), false);' in p
assert 'startProfileV2Call(getMessagesController().getUser(popupPeer), true);' in p
assert 'isProfileV2CallOrigin(popupAccount, popupOwner, popupPeer, popupActivity)' in p
helper=extract(h,'public static void startCall(TLRPC.User user, boolean videoCall, boolean canVideoCall, final Activity activity, TLRPC.UserFull userFull, AccountInstance accountInstance)')+'\n'+extract(h,'public static void startCall(TLRPC.User user, boolean videoCall, boolean canVideoCall, final Activity activity, TLRPC.UserFull userFull, AccountInstance accountInstance, CallPermissionRequester permissionRequester)')
# Extract exact legacy and scoped result paths (excluding group-call 103).
raw=extract(p,'public void onRequestPermissionsResultFragment(')
start='if (requestCode >= PROFILE_V2_CALL_PERMISSION_FIRST'
route='void result(int requestCode,String[] permissions,int[] grantResults){'+start+raw.split(start,1)[1].split('} else if (requestCode == 103)',1)[0]+'}}'
assert 'if (requestCode >= PROFILE_V2_CALL_PERMISSION_FIRST &&' in route
fields=p.split('private static final int PROFILE_V2_CALL_PERMISSION_FIRST',1)[1].split('private boolean isProfileV2CallOrigin(',1)[0]
fields='private static final int PROFILE_V2_CALL_PERMISSION_FIRST'+fields
source='''
import java.util.*;
class PermissionScope {
 static class TLRPC {
  static class User {long id=7;boolean self;}
  static class UserFull {long id=7;boolean phone_calls_available=true,video_calls_available=true,phone_calls_private;}
 }
 static class UserObject {static boolean isUserSelf(TLRPC.User u){return u.self;}}
 static class UserConfig {static int selectedAccount;long owner=1;long getClientUserId(){return owner;}}
 static class PackageManager {static final int PERMISSION_GRANTED=0;}
 static class Manifest {static class permission {static final String RECORD_AUDIO="mic", CAMERA="camera";}}
 static class Activity {
  boolean mic,camera,throwRequest;int code,requests;String[] permissions;
  int checkSelfPermission(String p){return (p.equals("mic")?mic:camera)?0:-1;}
  void requestPermissions(String[] p,int c){if(throwRequest)throw new RuntimeException();permissions=p.clone();code=c;requests++;}
  Object getContentResolver(){return null;} Object getPackageManager(){return null;} void startActivity(Intent i){}
 }
 static class Intent {Intent(String s){}Object resolveActivity(Object p){return null;}}
 static class Build {static class VERSION {static final int SDK_INT=36;}}
 static class Settings {static class System {static final String AIRPLANE_MODE_ON="airplane";static int getInt(Object c,String s,int d){return d;}}static final String ACTION_AIRPLANE_MODE_SETTINGS="airplane_settings";}
 static class R {static class string {static final int VoipOfflineAirplaneTitle=1,VoipOfflineTitle=2,VoipOfflineAirplane=3,VoipOffline=4,OK=5,VoipOfflineOpenSettings=6;}}
 static class LocaleController {static String getString(int id){return "";}}
 static class AlertDialog {
  interface Listener{void run(Object d,int w);}
  static class Builder {
   Builder(Activity a){} Builder setTitle(String s){return this;} Builder setMessage(String s){return this;}
   Builder setPositiveButton(String s,Listener l){return this;} Builder setNeutralButton(String s,Listener l){return this;}
   void show(){}
  }
 }
 static class ConnectionsManager {
  static final int ConnectionStateConnected=1;static boolean online=true;
  static ConnectionsManager getInstance(int a){return new ConnectionsManager();}
  int getConnectionState(){return online?1:0;}
 }
 static class FileLog {static void e(Exception e){}}
 static class AccountFrozenAlert {static int count;static void show(int a){count++;}}
 static class AlertsCreator {static int count;static void showCallsForbidden(Activity a,int n,long uid,Object x){count++;}}
 static class MessagesController {
  TLRPC.User user=new TLRPC.User();TLRPC.UserFull full=new TLRPC.UserFull();boolean frozen;
  static MessagesController getInstance(int a){return new MessagesController();}
  boolean isFrozen(){return frozen;}
  TLRPC.User getUser(long uid){return user;}
  TLRPC.UserFull getUserFull(long uid){return full;}
 }
 static class AccountInstance {
  final MessagesController controller;final int account;
  AccountInstance(MessagesController c,int a){controller=c;account=a;}
  MessagesController getMessagesController(){return controller;}int getCurrentAccount(){return account;}
 }
 static class VoIPHelper {
  interface CallPermissionRequester {void requestPermissions(String[] permissions);}
  static int calls,denials,denialCode;static boolean video;static long peer;
  HELPER
  static void permissionDenied(Activity a,Object x,int code){denials++;denialCode=code;}
  static void initiateCall(TLRPC.User u,Object a,Object b,boolean v,boolean vv,boolean x,Object y,Activity activity,Object z,AccountInstance account){calls++;video=v;peer=u.id;}
 }
 static class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 boolean v2=true,fullyVisible=true,transitionAnimationInProress;
 View fragmentView=new View();
 int currentAccount;
 long userId=7;
 UserConfig config=new UserConfig();
 MessagesController controller=new MessagesController();
 Activity activity=new Activity();
 TLRPC.UserFull userInfo=controller.full;
 boolean isProfileV2User(){return v2;}
 UserConfig getUserConfig(){return config;}
 MessagesController getMessagesController(){return controller;}
 Activity getParentActivity(){return activity;}
 AccountInstance getAccountInstance(){return new AccountInstance(controller,currentAccount);}
 void refreshProfileV2CallActions(){}
 METHODS
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void reset(){UserConfig.selectedAccount=0;ConnectionsManager.online=true;VoIPHelper.calls=VoIPHelper.denials=0;}
 static PermissionScope fresh(){return new PermissionScope();}
 public static void main(String[] args) {
  int n=0;
  for(boolean video:new boolean[]{false,true})for(int stale=0;stale<18;stale++){
   reset();PermissionScope a=fresh(),b=fresh();b.userId=8;b.controller.user.id=8;b.controller.full.id=8;
   a.startProfileV2Call(a.controller.user,video);
   req(a.activity.requests==1&&VoIPHelper.calls==0,"actual missing permission delegates only");
   int code=a.activity.code;String[] names=a.activity.permissions;int[] granted=new int[names.length];
   req(code>=PROFILE_V2_CALL_PERMISSION_FIRST&&code<=PROFILE_V2_CALL_PERMISSION_LAST,"reserved code");
   // Current top of another pane sees the same OS callback; neither generic nor scoped result belongs to it.
   b.result(code,names,granted);b.result(video?102:101,names,granted);
   req(VoIPHelper.calls==0,"foreign pane result must not call");
   a.activity.mic=true;a.activity.camera=true;
   switch(stale){
    case 1:a.config.owner=2;break;
    case 2:a.currentAccount=1;UserConfig.selectedAccount=1;break;
    case 3:UserConfig.selectedAccount=1;break;
    case 4:a.userId=8;break;
    case 5:a.activity=new Activity();break;
    case 6:a.fullyVisible=false;break;
    case 7:a.transitionAnimationInProress=true;break;
    case 8:a.fragmentView.attached=false;break;
    case 9:a.fragmentView=null;break;
    case 10:a.v2=false;break;
    case 11:a.controller.full=null;break;
    case 12:a.controller.full.phone_calls_available=false;break;
    case 13:if(video)a.controller.full.video_calls_available=false;else a.controller.full.phone_calls_available=false;break;
    case 14:names=new String[]{"unrelated"};break;
    case 15:granted=new int[0];break;
    case 16:granted[0]=-1;break;
    case 17:a.profileV2CallPermission=null;break;
   }
   a.result(code,names,granted);a.result(code,names,granted);
   req(VoIPHelper.calls==(stale==0?1:0),"one-shot stale="+stale);
   req(VoIPHelper.denials==(stale==15||stale==16?1:0),"denial only original scope");
   if(stale==0)req(VoIPHelper.peer==7&&VoIPHelper.video==video,"exact peer/role");
   if(stale==15||stale==16)req(VoIPHelper.denialCode==(video?102:101),"native denial UX");
   n++;
  }
  // Native gates must run before any scoped permission request.
  int gates=0;
  for(boolean video:new boolean[]{false,true})for(int gate=0;gate<7;gate++){
   reset();PermissionScope a=fresh();
   if(gate==1)a.controller.frozen=true;
   if(gate==2)a.controller.full.phone_calls_private=true;
   if(gate==3)ConnectionsManager.online=false;
   if(gate==4){a.activity.mic=true;a.activity.camera=true;}
   if(gate==5)a.activity.throwRequest=true;
   if(gate==6)a.fullyVisible=false;
   a.startProfileV2Call(a.controller.user,video);
   req(a.activity.requests==(gate==0?1:0),"native gate requests="+gate);
   req((a.profileV2CallPermission!=null)==(gate==0),"pending only actual request");
   req(VoIPHelper.calls==(gate==4?1:0),"fresh direct authorized path");
   gates++;
  }
  reset();PermissionScope old=fresh(),fresh=fresh();old.startProfileV2Call(old.controller.user,false);int oldCode=old.activity.code;
  fresh.startProfileV2Call(fresh.controller.user,true);int freshCode=fresh.activity.code;
  req(oldCode!=freshCode,"unique request codes");
  fresh.activity.mic=fresh.activity.camera=true;
  fresh.result(oldCode,old.activity.permissions,new int[1]);
  req(fresh.profileV2CallPermission!=null&&VoIPHelper.calls==0,"wrong code does not consume current token");
  fresh.result(freshCode,fresh.activity.permissions,new int[2]);req(VoIPHelper.calls==1&&VoIPHelper.video,"correct new result");
  // Stock legacy path still receives 101/102 and native permission UX.
  reset();PermissionScope legacy=fresh();legacy.v2=false;
  VoIPHelper.startCall(legacy.controller.user,true,true,legacy.activity,legacy.controller.full,legacy.getAccountInstance());
  req(legacy.activity.code==102&&legacy.profileV2CallPermission==null,"native legacy request code");
  legacy.activity.mic=legacy.activity.camera=true;legacy.result(102,legacy.activity.permissions,new int[2]);req(VoIPHelper.calls==1,"legacy handler unchanged");
  reset();PermissionScope exhausted=fresh();
  nextProfileV2CallPermissionCode=PROFILE_V2_CALL_PERMISSION_LAST+1;
  exhausted.startProfileV2Call(exhausted.controller.user,false);
  req(exhausted.activity.requests==0&&exhausted.profileV2CallPermission==null&&VoIPHelper.calls==0,"never reuse exhausted request code");
  exhausted.activity.mic=true;exhausted.startProfileV2Call(exhausted.controller.user,false);
  req(VoIPHelper.calls==1,"already granted call still permitted after scoped ID exhaustion");
  System.out.println("PASS: "+n+" origin/account/peer/role/grant/deny cases, "+gates+" actual helper frozen/private/offline/permission gates + duplicate/pane/legacy checks");
 }
}
'''
methods=fields+'\n'+'\n'.join(extract(p,m) for m in ['private TLRPC.UserFull getProfileV2AvailableCallInfo(','private TLRPC.UserFull getProfileV2CallClickInfo(','private boolean isProfileV2CallOrigin(','private void startProfileV2Call(','private void handleProfileV2CallPermission('])+route
source=source.replace('METHODS',methods).replace('HELPER',helper)
with tempfile.TemporaryDirectory() as d:
 f=Path(d)/'PermissionScope.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
 subprocess.run(['java','-cp',d,'PermissionScope'],check=True)
