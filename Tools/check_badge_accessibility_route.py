#!/usr/bin/env python3
"""Regression on the actual Android chat-node routing logic, without Android UI."""

from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
source_dir = "TMessagesProj/src/main/java/org/telegram/ui/Cells/"

def read(name):
    file = source_dir + name + ".java"
    if len(sys.argv) > 1:
        return subprocess.check_output(["git", "show", f"{sys.argv[1]}:{file}"], cwd=root, text=True)
    return (root / file).read_text()

provider = read("ChatMessageAccessibilityNodeProvider")
chat = read("ChatMessageCell")
registration = "if (isBadgeActionNode(virtualViewId)) cell.addYumigramBadgeAccessibilityAction(info);"
host_branch = provider.split("if (virtualViewId == HOST_VIEW_ID) {", 1)[1].split("final boolean unread", 1)[0]
assert registration in host_branch, "API 24+ message host must advertise the action"
profile_branch = provider.split("if (virtualViewId == PROFILE) {", 1)[1].split("else if (virtualViewId >= RICH_MEDIA_START)", 1)[0]
assert registration in profile_branch, "legacy author must advertise the action on its reachable node"
routing = "private static boolean isBadgeActionNode" + provider.split(
    "private static boolean isBadgeActionNode", 1
)[1].split("    @Override", 1)[0]
dispatch = provider.split("public boolean performAction(int virtualViewId, int action, Bundle arguments) {", 1)[1].split(
    "        if (virtualViewId == HOST_VIEW_ID)", 1
)[0]
author = "private static boolean hasBadgeAuthor" + chat.split(
    "private static boolean hasBadgeAuthor", 1
)[1].split("    CharSequence getYumigramBadgeAccessibilityTitle", 1)[0]
binding = "private boolean hasVisibleYumigramAuthorBadge" + chat.split(
    "private boolean hasVisibleYumigramAuthorBadge", 1
)[1].split("    private static boolean hasBadgeAuthor", 1)[0]

harness = """
public class RouteCheck {
    static final int HOST_VIEW_ID=-1, PROFILE=12;
    static final class Build { static class VERSION { static int SDK_INT=24; } static class VERSION_CODES { static final int N=24; } }
    static final class TLRPC {
        static class User { long id=31; boolean deleted; }
        static class TL_messageService {}
    }
    static final class MessageObject { Object messageOwner=new Object(); }
    static final class UserObject {
        static final long VERIFY=489000,OAUTH=489001;
        static boolean isDeleted(TLRPC.User u){return u.deleted;}
        static boolean isAnonymous(TLRPC.User u){return u.id==2666000;}
        static boolean isReplyUser(TLRPC.User u){return u.id==1271266957;}
        static boolean isService(long id){return id==777000;}
    }
    static final boolean AUDIO_ROUTED = LOCAL_AUDIO_AVAILABLE;
    static final class ChatMessageCell {
        static boolean isLocalAudioMarkAccessibilityAction(int action){return action==81;}
    }
    static final class UserBadgeSpan {
        static boolean isBadgeAccessibilityAction(int action){return action==42;}
        long id=31;
        boolean assigned=true;
        boolean isCurrentFor(long owner){return assigned&&id==owner;}
    }
    static final class Tap {
        boolean visible=true;
        boolean isDrawn(UserBadgeSpan b){return visible&&b!=null;}
    }
    final RouteCheck cell=this;
    TLRPC.User currentUser=new TLRPC.User();
    MessageObject currentMessageObject=new MessageObject();
    UserBadgeSpan yumigramAuthorBadge=new UserBadgeSpan();
    Tap yumigramBadgeTap=new Tap();
    boolean drawNameLayout=true;
    Object nameLayout=new Object();
    int opened=0, sought=0;
    boolean canSeek=true;
    boolean performLocalAudioMarkAccessibilityAction(int action){
        if(!canSeek||action!=81)return false;
        sought++;
        return true;
    }
    ROUTING
    AUTHOR
    BINDING
    boolean advertise(int virtualViewId){return isBadgeActionNode(virtualViewId)&&hasVisibleYumigramAuthorBadge();}
    boolean performYumigramBadgeAccessibilityAction(int action){
        if(!hasVisibleYumigramAuthorBadge())return false;
        opened++;
        return true;
    }
    boolean perform(int virtualViewId,int action){
        DISPATCH
        return false;
    }
    static void require(boolean pass,String msg){if(!pass)throw new AssertionError(msg);}
    public static void main(String[] args){
        RouteCheck view=new RouteCheck();
        for(int api:new int[]{24,26,34,36}){
            Build.VERSION.SDK_INT=api;
            require(view.advertise(HOST_VIEW_ID)&&view.perform(HOST_VIEW_ID,42),"host works at supported API " + api);
            require(!view.advertise(PROFILE)&&!view.perform(PROFILE,42),"no duplicate on obsolete virtual node");
        }
        Build.VERSION.SDK_INT=23;
        require(!view.advertise(HOST_VIEW_ID)&&!view.perform(HOST_VIEW_ID,42),"legacy only uses PROFILE");
        require(view.advertise(PROFILE)&&view.perform(PROFILE,42),"legacy route preserved");
        Build.VERSION.SDK_INT=34;
        require(!view.perform(HOST_VIEW_ID,16),"ordinary click not claimed by the badge");
        if(AUDIO_ROUTED){
            require(view.perform(HOST_VIEW_ID,81),"local audio action routed on the real host");
            require(!view.perform(PROFILE,81),"local audio action cannot route through author node");
            view.canSeek=false;
            require(!view.perform(HOST_VIEW_ID,81),"host forwards the action outcome, not unconditional success");
            require(view.sought==1,"only the approved host action reached the audio route");
        }
        for(long id:new long[]{0,2666000,777000,489000,489001,1271266957}){
            view.currentUser.id=id;
            view.yumigramAuthorBadge.id=id;
            require(!view.advertise(HOST_VIEW_ID)&&!view.perform(HOST_VIEW_ID,42),"no action for synthetic/system user, even with assigned ID");
        }
        view.currentUser.id=view.yumigramAuthorBadge.id=31;
        view.currentMessageObject.messageOwner=new TLRPC.TL_messageService();
        require(!view.advertise(HOST_VIEW_ID)&&!view.perform(HOST_VIEW_ID,42),"no action for service messages with a real sender");
        view.currentMessageObject.messageOwner=new Object();
        view.yumigramBadgeTap.visible=false;
        require(!view.advertise(HOST_VIEW_ID)&&!view.perform(HOST_VIEW_ID,42),"no action when badge was not drawn");
        view.yumigramBadgeTap.visible=true;
        view.currentUser.id=57;
        require(!view.perform(HOST_VIEW_ID,42),"old badge cannot open after rebind");
        view.currentUser.id=31;
        view.yumigramAuthorBadge.assigned=false;
        require(!view.advertise(HOST_VIEW_ID)&&!view.perform(HOST_VIEW_ID,42),"revocation suppresses advertisement and stale clicks");
        require(view.opened==5,"only valid paths actually invoked the badge");
        System.out.println("Badge accessibility route: real provider host branch, API 24+ dispatch, legacy path, rebind, system and revocation passed");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    test = Path(tmp) / "RouteCheck.java"
    text = harness.replace("ROUTING", routing).replace("AUTHOR", author).replace("BINDING", binding).replace("DISPATCH", dispatch)
    text = text.replace("LOCAL_AUDIO_AVAILABLE", str("isLocalAudioMarkAccessibilityAction" in dispatch).lower())
    test.write_text(text)
    subprocess.run(["java", str(test)], check=True)
