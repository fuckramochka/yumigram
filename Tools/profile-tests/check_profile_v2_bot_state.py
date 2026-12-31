#!/usr/bin/env python3
"""Exercise source-bound V2 bot action visibility and stale-click routing, never real sends."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

root=Path(__file__).resolve().parents[2]
def load(path):
    if len(sys.argv)>1:
        return subprocess.check_output(["git","show",f"{sys.argv[1]}:{path}"],cwd=root,text=True)
    return normalize_tl_fixture_names((root/path).read_text())
src="TMessagesProj/src/main/java/org/telegram/ui/"
profile=load(src+"ProfileActivity.java")
view=load(src+"Components/ProfileActionsView.java")
def method(s, marker, fallback=""):
    offset=s.find(marker)
    if offset<0:
        return fallback
    start=s.index("{",offset)
    end=start+1
    depth=1
    while depth:
        depth+=(s[end]=="{")-(s[end]=="}")
        end+=1
    return s[start+1:end-1]

predicate=method(profile,"private boolean isProfileV2OrdinaryBot()", "return false;")
handler=method(profile,"private void onProfileV2BotAction(boolean restart)", "onBlockContactClicked(true);")
setter=method(view,"public void setProfileV2BotRestart(boolean restart)")
visible=view.split("case MODE_BOT:",1)[1].split("break;",1)[0]
visible=[x.strip() for x in visible.splitlines() if "out.add" in x][0]
click=profile.split("case ProfileActionsView.KEY_STOP:",1)[1].split("case ProfileActionsView.KEY_SET_PHOTO:",1)[0]
click="case ProfileActionsView.KEY_STOP:"+click
menu=profile.split("actionsView.beginApplyingActions();")
menu=next((x.split("actionsView.set(ProfileActionsView.KEY_SHARE, shareAction);",1)[0]
           for x in menu if "actionsView.set(ProfileActionsView.KEY_SHARE, shareAction);" in x),"")
# The existing overflow callback preserves its original confirmation and /start behavior.
assert "if (!userBlocked || fromActions)" in profile
assert "getMessagesController().unblockPeer(userId, () -> getSendMessagesHelper().sendMessage(" in profile
assert "showDialog(dialog);" in profile
assert "NotificationCenter.blockedUsersDidLoad" in profile
assert "userBlocked = getMessagesController().blockePeers.indexOfKey(userId) >= 0;" in profile
assert "createActionBarMenu(true);" in profile
harness=r"""
import java.util.*;
class BotStateCheck {
    static class TLRPC { static class User { boolean bot, support; } }
    static class Peers { final HashSet<Long> ids=new HashSet<>(); int indexOfKey(long id){ return ids.contains(id)?0:-1; } }
    static class MessagesController {
        TLRPC.User user=new TLRPC.User();
        Peers blockePeers=new Peers();
        TLRPC.User getUser(long id) { return user; }
        static boolean isSupportUser(TLRPC.User u){ return u.support; }
    }
    static class ProfileActionsView {
        static final int KEY_STOP=13, KEY_RESTART_BOT=19, MODE_BOT=2;
        boolean v2, profileV2BotRestart, isApplying; int mode=MODE_BOT, calls, key;
        boolean isProfileV2(){ return v2; }
        int getOrCreate(int key){ return key; }
        void applyVisibleActions(){
            if(isApplying) return;
            List<Integer> out=new ArrayList<>();
            VISIBLE
            key=out.get(0); calls++;
        }
        void setProfileV2BotRestart(boolean restart){ SETTER }
    }
    MessagesController[] accounts={new MessagesController(),new MessagesController()};
    int currentAccount;
    long userId=42;
    boolean v2,isBot=true,myProfile,userBlocked;
    ProfileActionsView actionsView=new ProfileActionsView();
    MessagesController getMessagesController(){return accounts[currentAccount];}
    boolean isProfileV2User(){return v2;}
    boolean isProfileV2OrdinaryBot(){ PREDICATE }
    void createActionBarMenu(boolean animated){
        actionsView.v2=v2;
        actionsView.isApplying=true;
        MENU
        actionsView.isApplying=false;
        actionsView.applyVisibleActions();
    }
    int confirmation, restart, other;
    void onBlockContactClicked(boolean fromActions){
        TLRPC.User u=getMessagesController().getUser(userId);
        // Model the branch of the preserved real handler; never perform network actions.
        if(u==null || !isBot || u.support){ other++; return; }
        if(!userBlocked || fromActions) confirmation++; else restart++;
    }
    void onProfileV2BotAction(boolean restart){ HANDLER }
    void clicked(int key){
        switch(key){
            CLICK
        }
    }
    static void require(boolean value,String why){ if(!value) throw new AssertionError(why); }
    public static void main(String[] args){
        int count=0;
        for(boolean v2:new boolean[]{false,true}) for(boolean support:new boolean[]{false,true})
        for(boolean initial:new boolean[]{false,true}) for(boolean actual:new boolean[]{false,true})
        for(int account=0;account<2;account++) for(boolean found:new boolean[]{false,true}){
            if(args[0].equals("label") && initial!=actual)continue;
            BotStateCheck t=new BotStateCheck();t.v2=v2;t.currentAccount=account;
            t.accounts[account].user.bot=true;t.accounts[account].user.support=support;
            t.accounts[1-account].user.bot=true;
            // Opposite account differs deliberately; only current account can affect choice.
            if(!actual)t.accounts[1-account].blockePeers.ids.add(t.userId);
            if(!found)t.accounts[account].user=null;
            t.userBlocked=initial;
            if(initial)t.accounts[account].blockePeers.ids.add(t.userId);
            t.createActionBarMenu(false);
            boolean eligible=v2&&!support&&found;
            int expected=eligible&&initial?ProfileActionsView.KEY_RESTART_BOT:ProfileActionsView.KEY_STOP;
            require(t.actionsView.key==expected,"blocked bot action label/virtual key");
            if(actual)t.accounts[account].blockePeers.ids.add(t.userId);
            else t.accounts[account].blockePeers.ids.remove(t.userId);
            t.clicked(expected);
            if(eligible){
                if(initial!=actual){
                    require(t.confirmation==0&&t.restart==0,"stale stop/restart click must do nothing");
                    require(t.actionsView.key==(actual?ProfileActionsView.KEY_RESTART_BOT:ProfileActionsView.KEY_STOP),"refresh current account state");
                    t.clicked(t.actionsView.key);
                }
                require(t.confirmation==(actual?0:1),"unblocked bot still has stop confirmation");
                require(t.restart==(actual?1:0),"blocked bot uses explicit existing restart route");
            } else if(!found||support) {
                require(t.other==1&&t.restart==0,"support/missing user retains old behavior");
            } else {
                require(t.confirmation==1&&t.restart==0,"legacy retains stop confirmation");
            }
            count++;
        }
        BotStateCheck t=new BotStateCheck();t.v2=true;t.myProfile=true;
        t.accounts[0].user.bot=true;t.userBlocked=true;
        require(!t.isProfileV2OrdinaryBot(),"self excluded");
        t.myProfile=false;t.isBot=false;require(!t.isProfileV2OrdinaryBot(),"nonbot excluded");
        System.out.println("PASS: "+count+" bot/account/availability/stale-click scenarios and self/nonbot exclusions");
    }
}
"""
for marker,replacement in {"PREDICATE":predicate,"HANDLER":handler,"SETTER":setter,"VISIBLE":visible,
                           "CLICK":click,"MENU":menu}.items():
    harness=re.sub(r"\b"+marker+r"\b",lambda _:replacement,harness)
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/"BotStateCheck.java";path.write_text(harness)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",tmp,str(path)],check=True)
    subprocess.run(["java","-cp",tmp,"BotStateCheck",os.environ.get("CHECK_MODE","all")],check=True)
if len(sys.argv)==1:
    assert 'RESTART_BOT(R.string.BotRestart, R.drawable.msg_retry, R.drawable.msg_retry)' in view
    assert 'case KEY_RESTART_BOT:' in view and 'newAction = new Action(ActionButton.RESTART_BOT);' in view
    assert "action == null || action.isDeleted || action.isDeleting || action.rect.isEmpty()" in view
    assert "actionsView.setProfileV2BotRestart(isProfileV2OrdinaryBot() && userBlocked);" in profile
    for lang, expected in {"uk":"Перезапустити бота","ru":"Перезапустить бота","de":"Bot neu starten"}.items():
        xml=root/f"TMessagesProj/src/main/res/values-{lang}/strings.xml"
        vals=[x.text for x in ET.parse(xml).getroot().findall("string") if x.get("name")=="BotRestart"]
        assert vals==[expected] and "%" not in expected and len(expected.encode("utf8"))<254
    print("PASS: 4 production action/route wiring assertions and 3 exact translated XML values")
    from check_profile_action_localization import read_locale, pack_model, read_dictionary, java_hash
    for app in ("TMessagesProj_AppStandalone", "TMessagesProj_AppTests"):
        for lang, expected in {"en":"Restart bot","uk":"Перезапустити бота","ru":"Перезапустить бота","de":"Bot neu starten"}.items():
            values, counts = read_locale(("TMessagesProj", app), lang)
            assert counts.get("BotRestart") == 1, f"Duplicate or missing BotRestart: {app}/{lang}"
            assert read_dictionary(pack_model(values)).get(java_hash("BotRestart")) == expected
    print("PASS: 8 exact Restart label values in both APK-variant localization models")
