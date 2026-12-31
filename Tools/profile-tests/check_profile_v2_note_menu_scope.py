#!/usr/bin/env python3
"""Execute actual note popup/confirmation routing against synthetic identity-only stubs."""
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
source='''
import java.util.*;
class ProfileActivity {
 static class TLRPC {
  static class TL_textWithEntities {}
  static class UserFull {long id=7;int flags2=1<<22;TL_textWithEntities note=new TL_textWithEntities();}
  static class TL_updateContactNote {long id;TL_textWithEntities note;}
 }
 static class TLObject {static final int FLAG_22=1<<22;}
 static class UserConfig {static int selectedAccount;long uid=1;long getClientUserId(){return uid;}}
 static class View {
  Object parent;boolean attached=true,shown=true;
  Object getParent(){return parent;}
  boolean isAttachedToWindow(){return attached;}
  boolean isShown(){return shown;}
 }
 static class ListAdapter {
  int removed;
  void notifyItemRemoved(int position){removed++;}
 }
 static class RecyclerListView {
  ListAdapter adapter;boolean attached=true,pending,computing;int position=5;
  ListAdapter getAdapter(){return adapter;}
  boolean isAttachedToWindow(){return attached;}
  boolean hasPendingAdapterUpdates(){return pending;}
  boolean isComputingLayout(){return computing;}
  int getChildAdapterPosition(View anchor){return position;}
  Object getClipBackground(View view){return null;}
 }
 static class Controller {
  TLRPC.UserFull full=new TLRPC.UserFull();
  TLRPC.UserFull getUserFull(long peer){return full;}
  long getInputUser(long peer){return peer;}
 }
 static class MessageObject {static CharSequence formatTextWithEntities(TLRPC.TL_textWithEntities n,boolean b){
  if(n==null)throw new AssertionError("attempt to format missing note");AndroidUtilities.copiedIdentity=n;return "synthetic";}}
 static class AndroidUtilities {
  static int copies;static TLRPC.TL_textWithEntities copiedIdentity;
  static void addToClipboard(CharSequence s){copies++;}
 }
 static class BulletinFactory {
  static BulletinFactory of(ProfileActivity p){return new BulletinFactory();}
  BulletinFactory createCopyBulletin(String s){return this;}
  void show(){}
 }
 static class R {
  static class drawable {static final int msg_copy=1,msg_edit=2,msg_delete=3;}
  static class string {static final int Copy=4,TextCopied=5,Edit=6,Remove=7,ProfileNotesRemoveTitle=8,ProfileNotesRemoveText=9,Delete=10,Cancel=11;}
 }
 static class LocaleController {static String getString(int n){return "";}}
 static class Bundle {long user;boolean focus;void putLong(String k,long v){user=v;}void putBoolean(String k,boolean v){focus=v;}}
 static class ContactAddActivity {Bundle args;ContactAddActivity(Bundle b,Object provider){args=b;}}
 static class ItemOptions {
  ProfileActivity owner;Map<Integer,Runnable> actions=new HashMap<>();
  static ItemOptions makeOptions(ProfileActivity p,View v){ItemOptions o=new ItemOptions();o.owner=p;p.popup=o;return o;}
  void setScrimViewBackground(Object b){}
  void setLongPressSelectionEnabled(boolean e){}
  void addIf(boolean condition,int icon,String text,Runnable r){if(condition)actions.put(icon,r);}
  void add(int icon,String t,Runnable r){actions.put(icon,r);}
  void add(int icon,String t,boolean red,Runnable r){actions.put(icon,r);}
  void show(){}
  void click(int icon){Runnable r=actions.get(icon);if(r!=null)r.run();}
 }
 static class AlertDialog {
  static final int BUTTON_POSITIVE=1;
  interface Listener{void onClick(Object d,int which);}
  static class Builder {
   ProfileActivity owner;Listener positive;
   Builder(Object p,Object provider){owner=(ProfileActivity)p;}
   Builder setTitle(String s){return this;}
   Builder setMessage(String s){return this;}
   Builder setPositiveButton(String s,Listener l){positive=l;return this;}
   Builder setNegativeButton(String s,Listener l){return this;}
   Builder makeRed(int n){return this;}
   void show(){owner.confirmation=positive;}
  }
 }
 boolean v2=true,myProfile,fullyVisible=true,paused;
 int currentAccount,rowCount=9,noteRow=5,edits,stores,requests,diffs,rows,ratingRefreshes;
 long userId=7,dialog=7,requestPeer;
 UserConfig config=new UserConfig();
 RecyclerListView listView=new RecyclerListView();ListAdapter listAdapter=new ListAdapter();
 View fragmentView=new View(),anchor=new View();Object activity=new Object(),resourcesProvider;
 Controller controller=new Controller();TLRPC.UserFull userInfo=controller.full;
 ItemOptions popup;AlertDialog.Listener confirmation;
 ProfileActivity(){listView.adapter=listAdapter;anchor.parent=listView;UserConfig.selectedAccount=0;}
 boolean isProfileV2User(){return v2;}boolean isPaused(){return paused;}
 Object getParentActivity(){return activity;}Object getContext(){return this;}
 UserConfig getUserConfig(){return config;}Controller getMessagesController(){return controller;}long getDialogId(){return dialog;}
 String getString(int id){return "";}
 ProfileActivity getMessagesStorage(){return this;}void updateUserInfo(TLRPC.UserFull info,boolean existing){stores++;}
 ProfileActivity getConnectionsManager(){return this;}void sendRequest(TLRPC.TL_updateContactNote req,Object callback){requests++;requestPeer=req.id;}
 void presentFragment(ContactAddActivity f){if(!f.args.focus||f.args.user!=userId)throw new AssertionError();edits++;}
 void refreshProfileRating(){ratingRefreshes++;}
 void updateListAnimated(boolean b){diffs++;updateRowsIds();}
 void updateRowsIds(){rows++;if(userInfo.note==null)noteRow=-1;}
 METHODS
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void reset(){AndroidUtilities.copies=0;AndroidUtilities.copiedIdentity=null;}
 static void invalidate(ProfileActivity p,int stale){
  switch(stale){
   case 1:p.controller.full.note=new TLRPC.TL_textWithEntities();break;
   case 2:p.controller.full.note=null;break;
   case 3:p.controller.full=null;break;
   case 4:p.config.uid=2;break;
   case 5:p.currentAccount=1;UserConfig.selectedAccount=1;break;
   case 6:UserConfig.selectedAccount=1;break;
   case 7:p.userId=8;p.dialog=8;break;
   case 8:p.listView=new RecyclerListView();break;
   case 9:p.listAdapter=new ListAdapter();break;
   case 10:p.listView.attached=false;break;
   case 11:p.fragmentView.attached=false;break;
   case 12:p.fullyVisible=false;break;
   case 13:p.paused=true;break;
   case 14:p.activity=null;break;
   case 15:p.noteRow=-1;break;
   case 16:p.controller.full.id=8;break;
   case 17:p.userInfo=new TLRPC.UserFull();break;
   case 18:p.anchor.parent=new RecyclerListView();break;
   case 19:p.anchor.shown=false;break;
   case 20:p.listView.pending=true;break;
   case 21:p.listView.computing=true;break;
   case 22:p.listView.position=4;break;
   case 23:p.v2=false;break;
  }
 }
 public static void main(String[] args){
  if(args[0].equals("baseline")){
   ProfileActivity p=new ProfileActivity();reset();p.editNotes(p.anchor,5);
   p.controller.full.note=new TLRPC.TL_textWithEntities();
   p.popup.click(R.drawable.msg_copy);req(AndroidUtilities.copies==0,"old menu copied replacement note");
   return;
  }
  if(args[0].equals("baseline-delete")){
   ProfileActivity p=new ProfileActivity();p.editNotes(p.anchor,5);p.popup.click(3);
   var replacement=new TLRPC.TL_textWithEntities();p.controller.full.note=replacement;
   p.confirmation.onClick(null,0);
   req(p.requests==0&&p.controller.full.note==replacement,"old confirmation deleted replacement note");
   return;
  }
  int cases=0;
  for(int action:new int[]{1,2,3})for(int stale=0;stale<24;stale++){
   ProfileActivity p=new ProfileActivity();reset();var original=p.controller.full.note;
   req(p.editNotes(p.anchor,5),"initial popup");
   invalidate(p,stale);p.popup.click(action);
   req(AndroidUtilities.copies==(stale==0&&action==1?1:0),"copy stale="+stale);
   if(AndroidUtilities.copies>0)req(AndroidUtilities.copiedIdentity==original,"exact original identity");
   req(p.edits==(stale==0&&action==2?1:0),"edit stale="+stale);
   req((p.confirmation!=null)==(stale==0&&action==3),"remove confirmation stale="+stale);
   req(p.requests==0&&p.stores==0,"menu never mutates before confirmation");
   cases++;
  }
  for(int stale=0;stale<24;stale++){
   ProfileActivity p=new ProfileActivity();p.editNotes(p.anchor,5);p.popup.click(3);
   invalidate(p,stale);
   // Changes in row/anchor layout alone are permitted during confirmation, not identity or owner.
   if(stale==18||stale==19||stale==20||stale==21||stale==22){p.noteRow=6;p.listView.position=6;}
   boolean allowed=stale==0||stale>=18&&stale<=22;
   p.confirmation.onClick(null,0);
   req(p.requests==(allowed?1:0)&&p.stores==(allowed?1:0),"confirm stale="+stale);
   req(p.diffs==(allowed?1:0)&&p.listAdapter.removed==0,"V2 current diff, never captured old position");
   req(p.ratingRefreshes==(allowed?1:0),"V2 current rating refreshed exactly once on confirmation");
   if(allowed){
    req(p.controller.full.note==null&&p.requestPeer==7,"exact original delete");
    p.confirmation.onClick(null,0);req(p.requests==1&&p.ratingRefreshes==1,"duplicate confirmation");
   }
   cases++;
  }
  ProfileActivity cancel=new ProfileActivity();cancel.editNotes(cancel.anchor,5);cancel.popup.click(3);
  req(cancel.controller.full.note!=null&&cancel.requests==0,"cancel/no positive keeps note");
  ProfileActivity missing=new ProfileActivity();missing.controller.full.note=null;
  req(!missing.editNotes(missing.anchor,5)&&missing.popup==null,"missing note no stale menu");
  ProfileActivity legacy=new ProfileActivity();legacy.v2=false;legacy.editNotes(legacy.anchor,5);legacy.popup.click(3);
  legacy.confirmation.onClick(null,0);
  req(legacy.requests==1&&legacy.listAdapter.removed==1&&legacy.diffs==0&&legacy.ratingRefreshes==0,"legacy existing path unchanged");
  System.out.println("PASS: "+cases+" actual popup/confirmation scope cases + row moves, fresh/cancel/missing/duplicate/legacy");
 }
}
'''
methods='\n'.join(method(m) for m in ['private static final class ProfileV2NoteMenuScope','private TLRPC.UserFull getCurrentProfileV2NoteMenuInfo(','private ProfileV2NoteMenuScope captureProfileV2NoteMenu(','private boolean isProfileRowClickValid(','private boolean editNotes('])
source=source.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as d:
 f=Path(d)/'ProfileActivity.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
 subprocess.run(['java','-cp',d,'ProfileActivity',sys.argv[2] if len(sys.argv)>2 else 'baseline' if len(sys.argv)>1 else 'all'],check=True)
