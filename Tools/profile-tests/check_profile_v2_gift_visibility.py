#!/usr/bin/env python3
"""Profile V2 gift visibility: actual viewing-account predicate, stale taps, live full-info changes."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os
import re
import subprocess
import sys
import tempfile

root=Path(__file__).resolve().parents[2]
def load(path):
    if len(sys.argv)>1:
        return subprocess.check_output(["git","show",f"{sys.argv[1]}:{path}"],cwd=root,text=True)
    return normalize_tl_fixture_names((root/path).read_text())
profile=load("TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java")
user_object=load("TMessagesProj/src/main/java/org/telegram/messenger/UserObject.java")
def method(s,marker,fallback=""):
    offset=s.find(marker)
    if offset<0:return fallback
    start=s.index("{",offset);end=start+1;depth=1
    while depth:
        depth+=(s[end]=="{")-(s[end]=="}");end+=1
    return s[start+1:end-1]
old_pred=method(user_object,"public static boolean areGiftsDisabled(TLRPC.UserFull userFull)")
explicit=method(user_object,"public static boolean areGiftsDisabled(TLRPC.UserFull userFull, int account)",
    "return areGiftsDisabled(userFull);")
full=method(profile,"private TLRPC.UserFull getProfileV2GiftInfo()","return userInfo;")
disabled=method(profile,"private boolean areProfileGiftsDisabled()","return UserObject.areGiftsDisabled(userInfo);")
eligibility=method(profile,"private boolean canShowProfileV2GiftItem(TLRPC.User user)","return true;")
update=method(profile,"private void updateProfileV2GiftMenuVisibility()","")
click=method(profile,"private void onGiftPermiumClicked()")
harness=r"""
class GiftVisibilityCheck {
    static class TLRPC {
        static class User { long id=42; boolean deleted,bot,self,support; }
        static class UserFull { long id=42; DisallowedGiftsSettings disallowed_stargifts; }
        static class DisallowedGiftsSettings {
            boolean disallow_limited_stargifts, disallow_unlimited_stargifts, disallow_unique_stargifts, disallow_premium_gifts;
            DisallowedGiftsSettings(int bits) {
                disallow_limited_stargifts=(bits&1)!=0; disallow_unlimited_stargifts=(bits&2)!=0;
                disallow_unique_stargifts=(bits&4)!=0; disallow_premium_gifts=(bits&8)!=0;
            }
        }
    }
    static class UserConfig {
        static int selectedAccount;
        static UserConfig[] users={new UserConfig(),new UserConfig()};
        long owner;
        long getClientUserId(){return owner;}
        static UserConfig getInstance(int account){return users[account];}
    }
    static class UserObject {
        static boolean isDeleted(TLRPC.User user){return user.deleted;}
        static boolean areGiftsDisabled(TLRPC.UserFull userFull){ OLD_PRED }
        static boolean areGiftsDisabled(TLRPC.UserFull userFull,int account){ EXPLICIT }
    }
    static class Peers { boolean blocked; int indexOfKey(long id){return blocked?0:-1;} }
    static class MessagesController {
        TLRPC.User user=new TLRPC.User(); TLRPC.UserFull full; Peers blockePeers=new Peers(); boolean purchaseBlocked;
        TLRPC.User getUser(long id){return user;}
        TLRPC.UserFull getUserFull(long id){return full;}
        boolean premiumPurchaseBlocked(){return purchaseBlocked;}
        static boolean isSupportUser(TLRPC.User user){return user.support;}
    }
    static class BuildVars {static boolean IS_BILLING_UNAVAILABLE;}
    static class Menu {
        boolean exists=true,visible=true;
        boolean hasSubItem(int id){return exists;}
        void setSubItemShown(int id,boolean show){if(exists)visible=show;}
    }
    static class R { static class raw {static int error=1;} static class string{static int UserDisallowedGifts=1;} }
    class BaseFragment {}
    static class LaunchActivity { static BaseFragment getSafeLastFragment(){return new GiftVisibilityCheck().new BaseFragment();} }
    static class BulletinFactory {
        static int warnings;
        static BulletinFactory of(BaseFragment f){return new BulletinFactory();}
        BulletinFactory createSimpleBulletin(int id,Object text){return this;}
        void show(){warnings++;}
    }
    static class AndroidUtilities {static String replaceTags(String s){return s;}}
    static class LocaleController {static String formatString(int id,String t){return t;}}
    static class DialogObject {static String getShortName(long id){return "synthetic";}}
    static class HintsController {static class Hint {static final Hint ChannelGiftHint=new Hint();void doNotShowAgain(){}}}
    static class GiftSheet {GiftSheet(Object ctx,int acc,long id,Object one,Object two){}}
    MessagesController[] accounts={new MessagesController(),new MessagesController()};
    int currentAccount,sheets;
    long userId=42;
    boolean v2=true,isBot,userBlocked;
    TLRPC.UserFull userInfo;
    Object currentEncryptedChat,currentChat;
    Menu otherItem=new Menu();
    final int gift_premium=38;
    boolean isProfileV2User(){return v2;}
    MessagesController getMessagesController(){return accounts[currentAccount];}
    UserConfig getUserConfig(){return UserConfig.getInstance(currentAccount);}
    long getDialogId(){return userId;} Object getContext(){return null;}
    void showDialog(GiftSheet sheet){sheets++;}
    TLRPC.UserFull getProfileV2GiftInfo(){ FULL }
    boolean areProfileGiftsDisabled(){ DISABLED }
    boolean canShowProfileV2GiftItem(TLRPC.User user){ ELIGIBILITY }
    void updateProfileV2GiftMenuVisibility(){ UPDATE }
    void onGiftPermiumClicked(){ CLICK }
    void fullInfoEvent(int account,long uid,TLRPC.UserFull event){
        // Actual ProfileActivity updates the menu only for matching account/user.
        // The event can be older than current controller cache.
        if(uid==userId){userInfo=event;if(account==currentAccount)updateProfileV2GiftMenuVisibility();}
    }
    static TLRPC.UserFull full(int bits,long id){
        TLRPC.UserFull f=new TLRPC.UserFull();f.id=id;f.disallowed_stargifts=new TLRPC.DisallowedGiftsSettings(bits);return f;
    }
    static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static void main(String[] args){
        int count=0;
        if(args[0].equals("visible") || args[0].equals("unknown") || args[0].equals("account")){
            GiftVisibilityCheck p=new GiftVisibilityCheck();
            UserConfig.selectedAccount=args[0].equals("account")?1:0;
            UserConfig.users[0].owner=100;UserConfig.users[1].owner=42;
            p.accounts[0].full=args[0].equals("unknown")?null:full(15,42);
            p.userInfo=p.accounts[0].full;
            if(args[0].equals("account")) require(p.areProfileGiftsDisabled(),"other viewing account still respects all disallowed flags");
            else {
                p.updateProfileV2GiftMenuVisibility();
                require(!p.otherItem.visible,"unknown or all-disallowed recipient must not expose gift entry");
            }
            System.out.println("PASS: independently isolated "+args[0]+" baseline regression");
            return;
        }
        for(int viewing=0;viewing<2;viewing++)for(int selected=0;selected<2;selected++)
        for(int bits=0;bits<16;bits++)for(int fullState=0;fullState<4;fullState++)for(int restriction=0;restriction<13;restriction++){
            GiftVisibilityCheck p=new GiftVisibilityCheck();p.currentAccount=viewing;UserConfig.selectedAccount=selected;
            UserConfig.users[viewing].owner=100;UserConfig.users[1-viewing].owner=42;
            MessagesController mc=p.accounts[viewing];TLRPC.User u=mc.user;
            mc.full=fullState==0?null:full(bits,fullState==2?99:42);
            if(fullState==3)mc.full.disallowed_stargifts=null; // known full snapshot without restrictions
            // Stale snapshot deliberately opposite to current cached data.
            p.userInfo=full(bits==15?0:15,42);
            p.accounts[1-viewing].full=full(15,42);
            BuildVars.IS_BILLING_UNAVAILABLE=false;
            switch(restriction){
                case 1:u.deleted=true;break;
                case 2:p.isBot=true;break;
                case 3:u.bot=true;break;
                case 4:u.self=true;break;
                case 5:UserConfig.users[viewing].owner=42;break;
                case 6:p.currentEncryptedChat=new Object();break;
                case 7:p.userBlocked=true;break;
                case 8:mc.blockePeers.blocked=true;break;
                case 9:BuildVars.IS_BILLING_UNAVAILABLE=true;break;
                case 10:u.support=true;break;
                case 11:mc.purchaseBlocked=true;break;
                case 12:u.id=99;break;
            }
            boolean known=fullState==1||fullState==3;
            boolean allDisallowed=fullState==1&&bits==15&&restriction!=5;
            boolean expect=restriction==0&&known&&!allDisallowed;
            require(p.areProfileGiftsDisabled()==allDisallowed,"viewing account and latest full-user disallow flags");
            require(p.canShowProfileV2GiftItem(u)==expect,"only eligible known recipient");
            p.updateProfileV2GiftMenuVisibility();
            require(p.otherItem.visible==expect,"gift menu known eligibility");
            BulletinFactory.warnings=0;
            p.onGiftPermiumClicked();
            require(p.sheets==(expect?1:0),"stale/unavailable gift tap cannot open sheet");
            require(BulletinFactory.warnings==(allDisallowed?1:0),"native disallowed warning preserved, unknown does not invent warning");
            count++;
        }
        BuildVars.IS_BILLING_UNAVAILABLE=false;
        GiftVisibilityCheck p=new GiftVisibilityCheck();UserConfig.selectedAccount=1;UserConfig.users[0].owner=100;UserConfig.users[1].owner=42;
        p.accounts[0].full=full(0,42);
        p.updateProfileV2GiftMenuVisibility();require(p.otherItem.visible,"known allowed gift visible");
        p.accounts[0].full=full(15,42);p.fullInfoEvent(0,42,full(0,42));
        require(!p.otherItem.visible,"current account change hides gift despite stale event payload");
        p.accounts[0].full=full(0,42);p.fullInfoEvent(1,42,full(0,42));
        require(!p.otherItem.visible,"foreign account event not applied");
        p.fullInfoEvent(0,99,full(0,99));require(!p.otherItem.visible,"other peer event not applied");
        p.fullInfoEvent(0,42,full(15,42));require(p.otherItem.visible,"matching latest account allows existing item to reappear");
        p.otherItem.exists=false;p.otherItem.visible=false;
        p.updateProfileV2GiftMenuVisibility();require(!p.otherItem.visible,"missing native menu item never created");
        p.currentAccount=1;p.accounts[1].full=full(15,42);UserConfig.users[1].owner=200;
        p.otherItem.exists=true;p.otherItem.visible=true;p.updateProfileV2GiftMenuVisibility();
        require(!p.otherItem.visible,"replacement account current cache governs visibility");
        p.v2=false;p.otherItem.visible=true;p.updateProfileV2GiftMenuVisibility();require(p.otherItem.visible,"legacy menu visibility unchanged");
        p.userInfo=full(15,42);UserConfig.selectedAccount=1;UserConfig.users[1].owner=42;
        require(!p.areProfileGiftsDisabled(),"legacy global-self behavior retained");
        System.out.println("PASS: "+count+" gift account/flags/unknown/entitlement/click scenarios and 9 live/menu/legacy transitions");
    }
}
"""
for k,v in {"OLD_PRED":old_pred,"EXPLICIT":explicit,"FULL":full,"DISABLED":disabled,
            "ELIGIBILITY":eligibility,"UPDATE":update,"CLICK":click}.items():
    harness=re.sub(r"\b"+k+r"\b",lambda _:v,harness)
with tempfile.TemporaryDirectory() as temp:
    path=Path(temp)/"GiftVisibilityCheck.java";path.write_text(harness)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",temp,str(path)],check=True)
    subprocess.run(["java","-cp",temp,"GiftVisibilityCheck",os.environ.get("CHECK_MODE","all")],check=True)
if len(sys.argv)==1:
    assert "return areGiftsDisabled(userFull, UserConfig.selectedAccount);" in user_object
    assert "otherItem.addSubItem(gift_premium, R.drawable.msg_gift_premium, LocaleController.getString(R.string.ProfileSendAGift));\n                        giftAction = true;\n                        updateProfileV2GiftMenuVisibility();" in profile
    assert "!(isProfileV2User() && actionsView.mode == ProfileActionsView.MODE_USER)" in profile
    event=profile.split("} else if (id == NotificationCenter.userInfoDidLoad) {",1)[1].split("} else if (id == NotificationCenter.privacyRulesUpdated) {",1)[0]
    assert "if (uid == userId)" in event and "if (account == currentAccount)" in event and "updateProfileV2GiftMenuVisibility();" in event
    assert "if (areProfileGiftsDisabled() || isProfileV2User() && getProfileV2GiftInfo() == null)" in profile
    assert "if (isProfileV2User() && getProfileV2GiftInfo() == null) return;" in profile
    controller=root/"TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java"
    if controller.exists():
        mc=normalize_tl_fixture_names(controller.read_text())
        assert "public TLRPC.UserFull getUserFull(long uid) {\n        return fullUsers.get(uid);" in mc
        pushed=mc.split("fullUsers.put(user.id, userFull);",1)[1]
        assert "getNotificationCenter().postNotificationName(NotificationCenter.userInfoDidLoad, user.id, userFull);" in pushed
        cached=mc.split("public void processUserInfo(TLRPC.User user, TLRPC.UserFull info",1)[1]
        assert "if (fullUsers.get(user.id) == null) {" in cached
        assert cached.index("fullUsers.put(user.id, info)") < cached.index("postNotificationName(NotificationCenter.userInfoDidLoad, user.id, info)")
    print("PASS: primary dedup preserved, existing More item/live full-info/birthday, controller cache and explicit-account wiring")
