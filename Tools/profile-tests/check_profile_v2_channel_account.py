#!/usr/bin/env python3
"""Actual embedded channel account and current-cache guards; synthetic identities, no lookup I/O."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os,subprocess,tempfile,sys
root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
p=normalize_tl_fixture_names((ui/'ProfileActivity.java').read_text())
c=normalize_tl_fixture_names((ui/'Cells/ProfileChannelCell.java').read_text())
d=normalize_tl_fixture_names((ui/'Cells/DialogCell.java').read_text())
a=normalize_tl_fixture_names((ui/'Components/ChatAvatarContainer.java').read_text())
if len(sys.argv)>1:
 c=normalize_tl_fixture_names(Path(sys.argv[1]).read_text())
def method(s,sig,default=''):
 i=s.find(sig)
 if i<0:return default
 j=s.index('{',i)+1;depth=1
 while depth:
  depth+=(s[j]=='{')-(s[j]=='}');j+=1
 return s[i:j]
# Exact constructor statements around native DialogCell binding.
constructor=c.split('dialogCell = new DialogCell(',1)[1].split('dialogCell.setBackgroundColor(0);',1)[0]
scope=method(c,'private boolean isCurrentProfileV2ChannelOwner()','boolean isCurrentProfileV2ChannelOwner(){return true;}')+method(c,'private boolean isCurrentProfileV2ChannelStoryScope(','boolean isCurrentProfileV2ChannelStoryScope(BaseFragment f){return true;}')
setmethod=method(c,'public void set(TLRPC.Chat channel, ArrayList<MessageObject> messageObjects)')
preload=method(p,'public void setUserInfo(').split('        userInfo = value;',1)[0]+'acceptedPreloads++;}'
nav=p.split('} else if (position == channelRow) {',1)[1].split('} else if (position == birthdayRow)',1)[0]
source='''
import java.util.*;
class Scope {
 static class UserConfig {
  static int selectedAccount;static UserConfig[] slots={new UserConfig(11),new UserConfig(22)};
  long uid;UserConfig(long uid){this.uid=uid;}
  static UserConfig getInstance(int slot){return slots[slot];}
  long getClientUserId(){return uid;}
 }
 static class Context {}
 static class BaseFragment {
  int account;boolean paused;
  BaseFragment(int account){this.account=account;}
  int getCurrentAccount(){return account;}
  UserConfig getUserConfig(){return UserConfig.getInstance(account);}
  boolean isPaused(){return paused;}
 }
 static class ImageReceiver {
  int currentAccount=UserConfig.selectedAccount;
  void setCurrentAccount(int value){currentAccount=value;}
 }
 static class SwapAnimatedEmojiDrawable extends ImageReceiver {}
 static class TLRPC {
  static class Chat {long id;int participants_count;Chat(long id){this.id=id;}}
  static class UserFull {long id=7,personal_channel_id=9;int flags2=64,personal_channel_message=11;}
 }
 static class MessageObject {
  int currentAccount;long did;
  static class Message {int date=0;}
  final Message messageOwner=new Message();
  MessageObject(int account,long did){currentAccount=account;this.did=did;}
  long getDialogId(){return did;}
 }
 static class DialogCell {
  int currentAccount;long currentDialogId;int visibility;ArrayList<MessageObject> groupMessages;
  ImageReceiver avatarImage=new ImageReceiver();
  ImageReceiver[] thumbImage={new ImageReceiver(),new ImageReceiver(),new ImageReceiver()};
  SwapAnimatedEmojiDrawable emojiStatus=new SwapAnimatedEmojiDrawable(),botVerification=new SwapAnimatedEmojiDrawable();
  DialogCell(Object parent,Context context,boolean needCheck,boolean three,int account,Object resources){currentAccount=account;}
  void setVisibility(int v){visibility=v;}
  long getDialogId(){return currentDialogId;}
  void setDialog(long did,MessageObject m,int date,boolean b,boolean animated){currentDialogId=did;}
  void setDialog(long did,MessageObject m,ArrayList<MessageObject> group,int date,boolean b,boolean animated){currentDialogId=did;groupMessages=group;}
  BIND_ACCOUNT
  STORY_ACCOUNT
 }
 static class Animation {
  Animation alpha(float v){return this;}Animation scaleX(float v){return this;}Animation scaleY(float v){return this;}
  Animation setDuration(int d){return this;}Animation setInterpolator(Object o){return this;}void start(){}
 }
 static class AnimatedTextView {
  void cancelAnimation(){}void setPivotX(int x){}int getWidth(){return 100;}
  Animation animate(){return new Animation();}
  void setAlpha(float a){}void setScaleX(float s){}void setScaleY(float s){}
  void setText(CharSequence t,boolean a){}
 }
 static class Header {void requestLayout(){}void setSubscribersShown(boolean shown){}}
 static class TextView {String text="";String getText(){return text;}void setText(String value){text=value;}}
 static class TextUtils {static boolean equals(Object a,Object b){return Objects.equals(a,b);}}
 static class R {static class string {static final int ProfileChannel=1;}}
 static class AnimatedFloat {void set(boolean b,boolean force){}}
 static class CubicBezierInterpolator {static final Object EASE_OUT_QUINT=new Object();}
 static class AndroidUtilities {static boolean isAccessibilityScreenReaderEnabled(){return false;}}
 static class LocaleController {
  static boolean isRTL=false;static String getString(int id){return "Personal channel";}
  static String formatShortNumber(int n,int[] r){r[0]=n;return Integer.toString(n);}
  static String formatPluralString(String s,int n){return n+" Subscribers";}
 }
 static class ProfileChannelCell {
  final Object resourcesProvider=null;
  int profileV2Account;long profileV2Owner;
  Header profileV2Header;TextView headerView=new TextView();
  DialogCell dialogCell;
  boolean set,loading,attached=true;
  static final int VISIBLE=0,INVISIBLE=4;
  AnimatedTextView subscribersView=new AnimatedTextView();
  AnimatedFloat loadingAlpha=new AnimatedFloat();
  ProfileChannelCell(BaseFragment fragment,boolean profileV2){
    Context context=new Context();
    profileV2Account=fragment.getCurrentAccount();profileV2Owner=fragment.getUserConfig().getClientUserId();
    profileV2Header=profileV2?new Header():null;
    CONSTRUCTOR
  }
  boolean isAttachedToWindow(){return attached;}void invalidate(){}
  SCOPE
  SET
  static class ChannelMessageFetcher {
    final int currentAccount;long channel_id=9;int message_id=11,fetches;
    boolean loaded,loading;
    Runnable callback;
    ArrayList<MessageObject> messageObjects=new ArrayList<>();
    ChannelMessageFetcher(int account){currentAccount=account;}
    void fetch(TLRPC.UserFull full){fetches++;channel_id=full.personal_channel_id;message_id=full.personal_channel_message;loading=true;loaded=false;messageObjects.clear();}
    void subscribe(Runnable r){callback=r;}
    void complete(){loading=false;loaded=true;if(callback!=null)callback.run();}
  }
 }
 static class ProfileBirthdayEffect {static class BirthdayEffectFetcher{}}
 static class Bundle {
  Map<String,Long> data=new HashMap<>();
  long getLong(String k,long d){return data.getOrDefault(k,d);}
  void putLong(String k,long v){data.put(k,v);}
 }
 static class YumiConfig {static boolean isProfileV2Enabled(){return true;}}
 static class Controller {
  TLRPC.UserFull full=new TLRPC.UserFull();TLRPC.Chat chat=new TLRPC.Chat(9);
  TLRPC.UserFull getUserFull(long id){return full;}
  TLRPC.Chat getChat(long id){return chat!=null&&chat.id==id?chat:null;}
 }
 static class ChatActivity {Bundle args;ChatActivity(Bundle a){args=a;}}
 boolean v2=true,fullyVisible=true,paused;long userId=7;
 int currentAccount=0,acceptedPreloads,routes,profileV2ChannelAccount,updates;long routedId,profileV2ChannelOwner=11;
 static class ProfileView {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 ProfileView fragmentView=new ProfileView();
 boolean isPaused(){return paused;}
 void captureOriginalOwner(){CAPTURE_OWNER}
 Bundle arguments=new Bundle();
 Controller controller=new Controller();
 TLRPC.UserFull userInfo=controller.full;
 ProfileChannelCell.ChannelMessageFetcher profileChannelMessageFetcher=new ProfileChannelCell.ChannelMessageFetcher(0);
 boolean isProfileV2User(){return v2;}
 Controller getMessagesController(){return controller;}
 UserConfig getUserConfig(){return UserConfig.getInstance(currentAccount);}
 boolean isSettings(){return false;}
 void updateListAnimated(boolean b){updates++;}
 void presentFragment(ChatActivity f){routes++;routedId=f.args.getLong("chat_id",0);}
 void nav(Object view){NAV}
 HELPERS
 PRELOAD
 static void req(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args){
  if(args[0].equals("baseline")){
   UserConfig.selectedAccount=1;
   ProfileChannelCell c=new ProfileChannelCell(new BaseFragment(0),true);
   req(c.dialogCell.currentAccount==0,"baseline embedded channel resolves selected slot, not viewing account");
   return;
  }
  int binds=0;
  for(int account=0;account<2;account++)for(int selected=0;selected<2;selected++)for(boolean v2:new boolean[]{false,true}){
   UserConfig.selectedAccount=selected;BaseFragment f=new BaseFragment(account);
   ProfileChannelCell c=new ProfileChannelCell(f,v2);
   int expected=v2?account:selected;
   req(c.dialogCell.currentAccount==expected,"native model account");
   req(c.dialogCell.avatarImage.currentAccount==expected,"avatar account");
   for(var thumb:c.dialogCell.thumbImage)req(thumb.currentAccount==expected,"thumbnail account");
   req(c.dialogCell.emojiStatus.currentAccount==expected&&c.dialogCell.botVerification.currentAccount==expected,"emoji account");
   req(c.dialogCell.canUseProfileChannelStoryAccount()==(!v2||account==selected),"story account gate");
   if(v2){
    req(c.isCurrentProfileV2ChannelStoryScope(f)==(account==selected),"delegate account scope");
    f.paused=true;req(!c.isCurrentProfileV2ChannelStoryScope(f),"paused story delegate");f.paused=false;
    TLRPC.Chat chat=new TLRPC.Chat(9);
    var group=new ArrayList<MessageObject>();group.add(new MessageObject(account,-9));
    c.set(chat,group);req(c.dialogCell.currentDialogId==-9&&c.dialogCell.groupMessages==group,"actual fresh group");
    c.set(new TLRPC.Chat(10),null);req(c.dialogCell.currentDialogId==-10&&c.dialogCell.groupMessages==null,"reuse clears old group");
    c.set(null,null);req(c.dialogCell.visibility==4&&c.dialogCell.currentDialogId==0,"missing channel hides and clears");
    c.set(chat,group);req(c.dialogCell.visibility==0,"fresh row after cache return");
    long owner=UserConfig.getInstance(account).uid;UserConfig.getInstance(account).uid=99;
    c.set(chat,group);req(c.dialogCell.visibility==4&&!c.isCurrentProfileV2ChannelStoryScope(f)&&!c.dialogCell.canUseProfileChannelStoryAccount(),"old owner hidden");
    UserConfig.getInstance(account).uid=owner;
   }
   binds++;
  }
  int identities=0;
  for(int stale=0;stale<12;stale++){
   UserConfig.selectedAccount=0;Scope p=new Scope();
   var f=p.profileChannelMessageFetcher;
   f.messageObjects.add(new MessageObject(0,-9));
   var cell=new ProfileChannelCell(new BaseFragment(0),true);
   cell.set(p.controller.chat,f.messageObjects);
   if(stale==1)p.profileChannelMessageFetcher=new ProfileChannelCell.ChannelMessageFetcher(1);
   if(stale==2)f.channel_id=10;
   if(stale==3)f.message_id=12;
   if(stale==4)f.messageObjects.add(new MessageObject(1,-9));
   if(stale==5)f.messageObjects.add(new MessageObject(0,-10));
   if(stale==6)p.controller.full=null;
   if(stale==7)p.controller.full.id=8;
   if(stale==8)p.controller.full.flags2=0;
   if(stale==9)p.controller.full.personal_channel_id=10;
   if(stale==10)UserConfig.selectedAccount=1;
   if(stale==11)p.controller.chat=null;
   boolean valid=stale==0||stale==10||stale==11;
   req((p.getProfileV2ChannelPreviewMessages(p.getProfileV2ChannelInfo())!=null)==valid,"fetcher identity stale="+stale);
   p.nav(cell);
   req(p.routes==(stale<=5?1:0),"native navigation scope stale="+stale);
   if(p.routes==1)req(p.routedId==9,"exact current channel");
   identities++;
  }
  Scope p=new Scope();p.arguments.putLong("user_id",7);p.userId=0;p.v2=false;
  p.setUserInfo(p.controller.full,new ProfileChannelCell.ChannelMessageFetcher(1),null);
  req(p.acceptedPreloads==0,"foreign preloader rejected before ID assignment");
  p.setUserInfo(p.controller.full,new ProfileChannelCell.ChannelMessageFetcher(0),null);
  req(p.acceptedPreloads==1,"matching preloader retained");
  p.arguments.putLong("topic_id",1);p.setUserInfo(p.controller.full,new ProfileChannelCell.ChannelMessageFetcher(1),null);
  req(p.acceptedPreloads==2,"non-user/legacy preloader unchanged");
  Scope rebuilt=new Scope();rebuilt.v2=false;rebuilt.profileV2ChannelOwner=0;rebuilt.captureOriginalOwner();
  rebuilt.v2=true;req(rebuilt.getProfileV2ChannelInfo()!=null,"retained legacy -> V2 original owner");
  rebuilt.v2=false;req(rebuilt.getProfileV2ChannelInfo()==null,"legacy ignores V2 scope");
  rebuilt.v2=true;UserConfig.slots[0].uid=99;req(rebuilt.getProfileV2ChannelInfo()==null,"same slot retired owner");
  UserConfig.slots[0].uid=11;
  Scope snapshot=new Scope();snapshot.profileChannelMessageFetcher.messageObjects.add(new MessageObject(0,-9));
  var messages=snapshot.getProfileV2ChannelPreviewMessages(snapshot.getProfileV2ChannelInfo());
  req(messages!=snapshot.profileChannelMessageFetcher.messageObjects&&messages.size()==1,"defensive album copy");
  snapshot.profileChannelMessageFetcher.messageObjects.clear();req(messages.size()==1,"old holder list independent of new fetch");
  int refreshCases=0;
  for(int scenario=0;scenario<13;scenario++){
   UserConfig.selectedAccount=0;Scope next=new Scope();var old=next.profileChannelMessageFetcher;
   old.loaded=true;
   switch(scenario){
    case 1:next.controller.full.personal_channel_id=10;break;
    case 2:next.controller.full.personal_channel_message=12;break;
    case 3:next.profileChannelMessageFetcher=new ProfileChannelCell.ChannelMessageFetcher(1);break;
    case 4:next.profileChannelMessageFetcher=null;break;
    case 5:next.controller.full=null;break;
    case 6:UserConfig.selectedAccount=1;break;
    case 7:next.profileV2ChannelOwner=99;break;
    case 8:next.controller.full.id=8;break;
    case 9:next.controller.full.flags2=0;break;
    case 10:next.fullyVisible=false;break;
    case 11:next.paused=true;break;
    case 12:next.fragmentView.attached=false;break;
   }
   next.refreshProfileV2PersonalChannelFetcher(1);req(old.fetches==0,"foreign event no fetch");
   next.refreshProfileV2PersonalChannelFetcher(0);
   boolean expect=scenario>=1&&scenario<=4;
   var f=next.profileChannelMessageFetcher;
   req((f!=null&&f.fetches==1)==expect,"fresh selected view fetch scenario="+scenario);
   if(expect){
    req(f.currentAccount==0,"never foreign fetch");
    next.refreshProfileV2PersonalChannelFetcher(0);req(f.fetches==1,"same-loading identity no repeat");
    f.complete();req(next.updates==1,"actual latest scoped completion updates");
    next.controller.full.personal_channel_message++;
    next.refreshProfileV2PersonalChannelFetcher(0);
    next.controller.full.personal_channel_message++;
    f.complete();req(next.updates==1,"obsolete completion ignored");
   }
   refreshCases++;
  }
  Scope resume=new Scope();resume.profileChannelMessageFetcher.loaded=true;resume.controller.full.personal_channel_message=12;
  UserConfig.selectedAccount=1;resume.paused=true;resume.refreshProfileV2PersonalChannelFetcher(0);
  req(resume.profileChannelMessageFetcher.fetches==0,"foreign hidden skip");
  UserConfig.selectedAccount=0;resume.paused=false;resume.refreshProfileV2PersonalChannelFetcher(0);
  req(resume.profileChannelMessageFetcher.fetches==1,"resume correct owner reconciles identity");
  resume.refreshProfileV2PersonalChannelFetcher(0);req(resume.profileChannelMessageFetcher.fetches==1,"resumed same identity no-op");
  System.out.println("PASS: "+binds+" selected/viewed account constructor+receiver paths, "+identities+" fetcher/peer/navigation identity cases + holder reuse/empty/owner/preloader and "+refreshCases+" fresh/stale/no-op fetch routes");
 }
}
'''
capture_owner='profileV2ChannelAccount = currentAccount;\nprofileV2ChannelOwner = getUserConfig().getClientUserId();'
assert capture_owner.replace('\n','\n        ') in p
source=source.replace('CAPTURE_OWNER',capture_owner).replace('BIND_ACCOUNT',method(d,'public void bindProfileChannelPreviewAccount()')).replace('STORY_ACCOUNT','boolean profileChannelAccountScoped;long profileChannelPreviewOwner;'+method(d,'private boolean isProfileChannelPreviewOwnerCurrent()')+method(d,'private boolean canUseProfileChannelStoryAccount()')).replace('CONSTRUCTOR','dialogCell = new DialogCell('+constructor).replace('SCOPE',scope).replace('SET',setmethod).replace('NAV',nav).replace('HELPERS',method(p,'private TLRPC.UserFull getProfileV2ChannelInfo()')+method(p,'private void refreshProfileV2PersonalChannelFetcher(')+method(p,'private ArrayList<MessageObject> getProfileV2ChannelPreviewMessages(')).replace('PRELOAD',preload)
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'Scope.java';f.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'Scope','baseline' if len(sys.argv)>1 else 'all'],check=True)
if len(sys.argv)==1:
 assert 'if (profileV2 && !isCurrentProfileV2ChannelStoryScope(fragment)) return;' in c
 assert d.count('if (!canUseProfileChannelStoryAccount()) {')==4 # draw + three native gesture entry points
 assert 'parentFragment.getCurrentAccount() == fragment.getCurrentAccount()' in a
 assert 'new ProfileChannelCell(ProfileActivity.this, isProfileV2User())' in p
 assert 'getProfileV2ChannelPreviewMessages(full)' in p
