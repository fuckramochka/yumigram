#!/usr/bin/env python3
"""Explicit V2 bot restart callback remains bound to the clicked account/peer."""
from pathlib import Path
import os
import re
import subprocess
import sys
import tempfile
root=Path(__file__).resolve().parents[2]
rel="TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
profile=(root/rel).read_text() if len(sys.argv)==1 else subprocess.check_output(
    ["git","show",f"{sys.argv[1]}:{rel}"],cwd=root,text=True)
marker="private void restartProfileV2Bot()"
if marker in profile:
    i=profile.index("{",profile.index(marker));j=i+1;depth=1
    while depth:
        depth+=(profile[j]=="{")-(profile[j]=="}");j+=1
    restart=profile[i+1:j-1]
else:
    # Baseline's actual mutable fragment callback.
    restart=next(line.strip() for line in profile.splitlines()
                 if "getMessagesController().unblockPeer(userId, () -> getSendMessagesHelper().sendMessage(" in line)+"\nfinishFragment();"
harness=r"""
class RestartScopeCheck {
    static class UserConfig {
        long owner;
        boolean activated=true;
        long getClientUserId(){return owner;}
        boolean isClientActivated(){return activated;}
    }
    static class MessagesController {
        int requests;
        long target=-1;
        Runnable callback;
        void unblockPeer(long id,Runnable r){requests++;target=id;callback=r;}
    }
    static class SendMessagesHelper {
        static class SendMessageParams {
            String message; long target;
            static SendMessageParams of(String message,long target,Object reply,Object top,Object web,boolean search,Object entities,Object markup,Object params,boolean notify,int date,int repeat,Object animation,boolean stickers){
                SendMessageParams p=new SendMessageParams();p.message=message;p.target=target;return p;
            }
        }
        int sends;
        SendMessageParams last;
        void sendMessage(SendMessageParams p){sends++;last=p;}
    }
    static class AccountInstance {
        final UserConfig user=new UserConfig();
        final MessagesController controller=new MessagesController();
        final SendMessagesHelper sender=new SendMessagesHelper();
        UserConfig getUserConfig(){return user;}
        MessagesController getMessagesController(){return controller;}
        SendMessagesHelper getSendMessagesHelper(){return sender;}
    }
    AccountInstance[] accounts={new AccountInstance(),new AccountInstance()};
    int currentAccount,finishes;
    long userId=42;
    AccountInstance getAccountInstance(){return accounts[currentAccount];}
    MessagesController getMessagesController(){return getAccountInstance().getMessagesController();}
    SendMessagesHelper getSendMessagesHelper(){return getAccountInstance().getSendMessagesHelper();}
    void finishFragment(){finishes++;}
    void restartProfileV2Bot(){ RESTART }
    static void require(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static void main(String[] args){
        int cases=0;
        for(int account=0;account<2;account++)for(boolean hasOwner:new boolean[]{true,false})
        for(boolean switchActive:new boolean[]{false,true})for(boolean differentOwner:new boolean[]{false,true})
        for(boolean activeAtCallback:new boolean[]{true,false})for(boolean newDialog:new boolean[]{false,true}){
            if(args[0].equals("scope") && !hasOwner)continue;
            if(args[0].equals("account") && (!hasOwner || !switchActive || differentOwner || !activeAtCallback || newDialog))continue;
            if(args[0].equals("owner") && (!hasOwner || switchActive || !differentOwner || !activeAtCallback || newDialog))continue;
            RestartScopeCheck p=new RestartScopeCheck();p.currentAccount=account;
            AccountInstance original=p.accounts[account],other=p.accounts[1-account];
            original.user.owner=hasOwner?100:0;other.user.owner=200;
            p.restartProfileV2Bot();
            if(!hasOwner){
                require(original.controller.requests==0&&p.finishes==0,"no authenticated owner: no request");
                cases++;continue;
            }
            require(original.controller.requests==1&&original.controller.target==42,"explicit action unblocks clicked peer");
            require(other.controller.requests==0&&p.finishes==1,"old route finishes once");
            require(original.sender.sends==0&&other.sender.sends==0,"no automatic send before unblock callback");
            if(switchActive)p.currentAccount=1-account;
            if(differentOwner)original.user.owner=300;
            original.user.activated=activeAtCallback;
            if(newDialog)p.userId=999;
            original.controller.callback.run();
            boolean expected=!differentOwner&&activeAtCallback;
            require(other.sender.sends==0,"callback cannot send on replacement account");
            require(original.sender.sends==(expected?1:0),"new owner/logged out slot must not receive stale send");
            if(expected)require(original.sender.last.target==42&&"/start".equals(original.sender.last.message),"exact originally clicked bot and payload");
            cases++;
        }
        System.out.println("PASS: "+cases+" scoped restart callback/account/owner/dialog cases, no real network work");
    }
}
"""
harness=re.sub(r"\bRESTART\b",lambda _:restart,harness)
with tempfile.TemporaryDirectory() as temp:
    p=Path(temp)/"RestartScopeCheck.java";p.write_text(harness)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",temp,str(p)],check=True)
    subprocess.run(["java","-cp",temp,"RestartScopeCheck",os.environ.get("CHECK_MODE","all")],check=True)
if len(sys.argv)==1:
    assert "if (!userBlocked || fromActions)" in profile
    assert "else if (isProfileV2OrdinaryBot()) {\n                restartProfileV2Bot();" in profile
    assert "onBlockContactClicked(!restart);" in profile
    assert "getMessagesController().unblockPeer(userId, () -> getSendMessagesHelper().sendMessage(" in profile
    controller=root/"TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java"
    if controller.exists():
        source=controller.read_text().split("public void unblockPeer(long id, Runnable callback)",1)[1].split("public void getBlockedPeers",1)[0]
        assert "sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread" in source and "callback.run();" in source
    print("PASS: existing stop confirmation, explicit restart path, legacy flow and asynchronous callback wiring")
