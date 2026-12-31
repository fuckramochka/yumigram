#!/usr/bin/env python3
"""Actual own username copy/edit and More callback code in synthetic public alias harness."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os,subprocess,tempfile,sys
root=Path(__file__).resolve().parents[2]
p=normalize_tl_fixture_names(Path(sys.argv[1]).read_text()) if len(sys.argv)>1 else normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text())
def method(sig,default=''):
 a=p.find(sig)
 if a<0:return default
 b=p.index('{',a)+1;d=1
 while d:
  d+=(p[b]=='{')-(p[b]=='}');b+=1
 return p[a:b]
edit=method('private boolean editRow(')
# Test only the public username row branches, never private-field branches.
capture=edit.split('        String copyButton =',1)[0].split('final ItemOptions',1)[0]
# Existing early source uses ProfileChannelCell compatibility; synthetic own row is ordinary.
row_branch=edit.split('} else if (position == usernameRow) {',1)[1].split('} else if (position == phoneRow)',1)[0]
common=edit.split('        final ItemOptions itemOptions =',1)[1].split('        if (position == bizLocationRow',1)[0]
copy=edit.split('        if (textToCopy != null) {',1)[1].split('        if (position == bizHoursRow)',1)[0]
username_edit=edit.split('} else if (position == usernameRow) {',2)[2].split('} else if (position == channelInfoRow',1)[0]
row=capture+'\n String copyButton=getString(R.string.Copy),textToCopy=null,copiedText=getString(R.string.TextCopied);\n if(position==usernameRow){'+row_branch+'}\n final ItemOptions itemOptions ='+common+'\n if(textToCopy!=null){'+copy+'\n if(position==usernameRow){'+username_edit+'}\n itemOptions.show();return true;\n}'
more=p.split('} else if (id == copy_link_profile) {',1)[1].split('} else if (id == logout)',1)[0]
scope_marker='final ActionBar publicUsernameMenuBar = actionBar;'
more_setup=p.split(scope_marker,1)[1].split('actionBar.setActionBarMenuOnItemClick',1)[0] if scope_marker in p else ''
more_setup=scope_marker+more_setup if scope_marker in p else ''
more='void bindMore(){'+more_setup+'moreListener = id -> {if(id==copy_link_profile){'+more+'}};}'
source='''
import java.util.*;
class ProfileActivity {
 static class TLRPC {static class User {long id=7;String username="old_public";}static class UserFull{}}
 static class UserObject {static String getPublicUsername(TLRPC.User u){return u==null?null:u.username;}}
 static class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}
 static class View {Object parent;boolean shown=true,attached=true;Object getParent(){return parent;}boolean isShown(){return shown;}boolean isAttachedToWindow(){return attached;}}
 static class ProfileChannelCell extends View {View dialogCell=new View();}
 static class ListAdapter {}
 static class RecyclerListView {
  ListAdapter adapter;boolean attached=true,pending,computing;int position=5;
  Object getAdapter(){return adapter;}boolean isAttachedToWindow(){return attached;}
  boolean hasPendingAdapterUpdates(){return pending;}boolean isComputingLayout(){return computing;}
  int getChildAdapterPosition(View v){return position;}Object getClipBackground(View v){return null;}
 }
 static class ActionBar {}
 static class Gravity {static final int LEFT=1;}
 static class Controller {
  String linkPrefix="t.example";
  TLRPC.User user=new TLRPC.User();TLRPC.UserFull full=new TLRPC.UserFull();
  TLRPC.User getUser(long id){return user;}
  TLRPC.UserFull getUserFull(long id){return full;}
 }
 static class UserConfig {
  static int selectedAccount;long owner=7;TLRPC.User user=new TLRPC.User();
  long getClientUserId(){return owner;}TLRPC.User getCurrentUser(){return user;}
 }
 static class AndroidUtilities {
  static String copied;static int copies;
  static boolean addToClipboard(String s){copies++;copied=s;return true;}
 }
 static class BulletinFactory {
  static BulletinFactory of(ProfileActivity p){return new BulletinFactory();}
  BulletinFactory createCopyBulletin(String s){return this;}
  BulletinFactory createCopyLinkBulletin(){return this;}void show(){}
 }
 static class ChangeUsernameActivity {}
 static class R {
  static class drawable {static final int msg_copy=1,msg_edit=2;}
  static class string {static final int Copy=3,TextCopied=4,ProfileCopyUsername=5,UsernameCopied=6,ProfileUsernameEdit=7;}
 }
 static class ItemOptions {
  ProfileActivity owner;Map<Integer,Runnable> actions=new HashMap<>();
  static ItemOptions makeOptions(ProfileActivity p,View v){ItemOptions o=new ItemOptions();o.owner=p;p.popup=o;return o;}
  void setScrimViewBackground(Object o){}void setLongPressSelectionEnabled(boolean e){}void setGravity(int v){}
  void add(int id,String s,Runnable r){actions.put(id,r);}void show(){}
  void click(int id){Runnable r=actions.get(id);if(r!=null)r.run();}
 }
 interface Menu {void click(int id);}
 static final int copy_link_profile=42,set_username=43;
 boolean v2=true,myProfile=true,fullyVisible=true,paused,transitionAnimationInProress;
 int currentAccount,usernameRow=5,rowCount=9,edits,menuUpdates;
 long userId=7,dialog=7;
 UserConfig config=new UserConfig();Controller controller=new Controller();
 TLRPC.UserFull userInfo=controller.full;
 RecyclerListView listView=new RecyclerListView();ListAdapter listAdapter=new ListAdapter();
 View fragmentView=new View(),anchor=new View();Object activity=new Object();ActionBar actionBar=new ActionBar();
 ItemOptions popup;Menu moreListener;
 ProfileActivity(){listView.adapter=listAdapter;anchor.parent=listView;UserConfig.selectedAccount=0;}
 boolean isProfileV2User(){return v2;}boolean isPaused(){return paused;}
 Object getParentActivity(){return activity;}
 UserConfig getUserConfig(){return config;}Controller getMessagesController(){return controller;}long getDialogId(){return dialog;}
 String getString(int id){return "";}void updateItemsUsername(){menuUpdates++;}
 void presentFragment(ChangeUsernameActivity f){edits++;}
 METHODS
 static void reset(){AndroidUtilities.copied=null;AndroidUtilities.copies=0;}
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void invalidate(ProfileActivity p,int n){
  switch(n){
   case 1:p.controller.user.username="new_public";break;
   case 2:p.controller.user.username=null;break;
   case 3:p.controller.user=null;break;
   case 4:p.controller.user.id=8;break;
   case 5:p.config.owner=8;break;
   case 6:p.currentAccount=1;UserConfig.selectedAccount=1;break;
   case 7:UserConfig.selectedAccount=1;break;
   case 8:p.userId=8;p.dialog=8;break;
   case 9:p.listView=new RecyclerListView();break;
   case 10:p.listAdapter=new ListAdapter();break;
   case 11:p.anchor.parent=new RecyclerListView();break;
   case 12:p.anchor.shown=false;break;
   case 13:p.listView.pending=true;break;
   case 14:p.listView.computing=true;break;
   case 15:p.usernameRow=-1;break;
   case 16:p.listView.position=4;break;
   case 17:p.fullyVisible=false;break;
   case 18:p.paused=true;break;
   case 19:p.transitionAnimationInProress=true;break;
   case 20:p.fragmentView.attached=false;break;
   case 21:p.activity=null;break;
   case 22:p.v2=false;break;
   case 23:p.myProfile=false;break;
   case 24:p.actionBar=new ActionBar();break;
  }
 }
 public static void main(String[] args){
  if(args[0].equals("baseline-row")){
   ProfileActivity p=new ProfileActivity();reset();p.editRow(p.anchor,5);
   p.controller.user.username="new_public";p.popup.click(R.drawable.msg_copy);
   req(AndroidUtilities.copies==0,"old own username popup copied stale public alias");return;
  }
  if(args[0].equals("baseline-more")){
   ProfileActivity p=new ProfileActivity();reset();p.bindMore();p.controller.user.username=null;p.moreListener.click(copy_link_profile);
   req(AndroidUtilities.copies==0,"old More copied prefix/null");return;
  }
  int rowCases=0;
  for(int action:new int[]{R.drawable.msg_copy,R.drawable.msg_edit})for(int stale=0;stale<24;stale++){
   ProfileActivity p=new ProfileActivity();reset();p.editRow(p.anchor,5);invalidate(p,stale);p.popup.click(action);
   req(AndroidUtilities.copies==(stale==0&&action==R.drawable.msg_copy?1:0),"row copy stale="+stale);
   req(p.edits==(stale==0&&action==R.drawable.msg_edit?1:0),"row edit stale="+stale);
   if(AndroidUtilities.copies>0)req("@old_public".equals(AndroidUtilities.copied),"exact fresh native handle");
   rowCases++;
  }
  int moreCases=0;
  for(int action:new int[]{copy_link_profile,set_username})for(int stale:new int[]{0,1,2,3,4,5,6,7,8,17,18,19,20,21,22,23,24}){
   ProfileActivity p=new ProfileActivity();reset();p.bindMore();invalidate(p,stale);p.moreListener.click(action);
   boolean scope=stale<=4;
   req(AndroidUtilities.copies==(action==copy_link_profile&&scope&&stale<=1?1:0),"More copy stale="+stale);
   req(p.edits==(action==set_username&&scope?1:0),"More edit stale="+stale);
   if(AndroidUtilities.copies>0)req(("t.example/"+(stale==1?"new_public":"old_public")).equals(AndroidUtilities.copied),"fresh More link format");
   moreCases++;
  }
  ProfileActivity p=new ProfileActivity();reset();p.config.user.username="stale_config";p.editRow(p.anchor,5);p.popup.click(R.drawable.msg_copy);
  req("@old_public".equals(AndroidUtilities.copied),"authoritative controller alias not stale UserConfig copy");
  ProfileActivity missing=new ProfileActivity();missing.controller.user.username=null;req(missing.editRow(missing.anchor,5)&&missing.popup==null,"stale own row consumed, no direct fallback copy");
  ProfileActivity legacy=new ProfileActivity();legacy.v2=false;reset();legacy.editRow(legacy.anchor,5);legacy.controller.user.username="new_public";legacy.popup.click(R.drawable.msg_copy);
  req("@old_public".equals(AndroidUtilities.copied),"legacy copy behavior untouched");
  System.out.println("PASS: "+rowCases+" own public row scope cases + "+moreCases+" More current-link/edit cases, stale config/missing/legacy");
 }
}
'''
methods='\n'.join(method(s) for s in ['private boolean isCurrentOwnV2PublicProfile(','private String getCurrentOwnV2PublicUsername(','private static final class ProfileV2UsernameMenuScope','private boolean isCurrentProfileV2UsernameMenu(','private ProfileV2UsernameMenuScope captureProfileV2UsernameMenu(','private boolean isProfileRowClickValid('])+row+more
source=source.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as d:
 f=Path(d)/'ProfileActivity.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
 subprocess.run(['java','-cp',d,'ProfileActivity',sys.argv[2] if len(sys.argv)>2 else 'all'],check=True)
