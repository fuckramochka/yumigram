#!/usr/bin/env python3
"""Execute the actual user row allocation block on synthetic peers, then check existing type/diff/click ownership."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
s=normalize_tl_fixture_names((root/'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text())
start=s.index('if (!isBot && userInfo != null && userInfo.unofficial_security_risk)')
end=s.index('if (isBot && userInfo != null && userInfo.starref_program',start)
block=s[start:end]
assert 'else if (position == channelRow) {\n                return VIEW_TYPE_CHANNEL;' in s
assert 'else if (position == linkedCommunityRow) {\n                return VIEW_TYPE_LINKED_COMMUNITY;' in s
assert 'position == lastSectionRow || position == membersSectionRow || position == linkedCommunityDividerRow' in s
assert 'position == channelDividerRow || position == graceSuggestionSectionRow' in s
for row in ('channelRow','channelDividerRow','linkedCommunityRow','linkedCommunityDividerRow'):
 assert s.count('put(++pointer, '+row+', sparseIntArray);')==1
assert 'showDialog(new CommunitySheet(this, user.linked_community_id));' in s
assert 'args.putLong("chat_id", userInfo.personal_channel_id);' in s
assert block.count('linkedCommunityRow = rowCount++;')==2
assert 'if (isProfileV2User() && user != null && user.linked_community_id != 0)' in block
assert 'if (!isProfileV2User() && user != null && user.linked_community_id != 0)' in block
# Non-user/group branch keeps the separate stock community row.
assert s.count('linkedCommunityRow = rowCount++;')==3
source='''
import java.util.*;
class Check {
 static class User {long linked_community_id;boolean bot_has_main_app;}
 static class UserInfo {boolean unofficial_security_risk;int flags2;long personal_channel_id=42;String about;
    Object birthday,note,business_work_hours,business_location;}
 static class TL_agent {static class settings {ArrayList<Object> keys=new ArrayList<>();}}
 static class AgentController {TL_agent.settings settings;}
 static class Fetcher {boolean loaded;ArrayList<Object> messageObjects=new ArrayList<>();}
 static class TLRPC {static class Chat {boolean pub,left;}}
 static class ChatObject {
    static boolean isPublic(TLRPC.Chat c){return c.pub;}
    static boolean isNotInChat(TLRPC.Chat c){return c.left;}
 }
 static class TextUtils {static boolean isEmpty(CharSequence x){return x==null||x.length()==0;}}
 User user;UserInfo userInfo;Fetcher profileChannelMessageFetcher;TLRPC.Chat chat;
 boolean isBot,v2,hasPhone,hasInfo;String username;
 Object actionsView=new Object();long userId=2;
 boolean isProfileV2User(){return v2;}
 boolean isAgentBot(){return false;}
 AgentController getAgentController(){return new AgentController();}
 Check getMessagesController(){return this;}
 Check getUserConfig(){return this;}
 long getClientUserId(){return 1;}
 TLRPC.Chat getChat(long id){if(id!=42)throw new AssertionError();return chat;}
 int rowCount=7;
 int agentSetupRow=-1,agentProvidersStartRow=-1,agentProvidersEndRow=-1,agentAddProviderRow=-1,agentProvidersInfoRow=-1;
 int unofficialSecurityRiskRow=-1,unofficialSecurityRiskDividerRow=-1,channelRow=-1,channelDividerRow=-1,
 linkedCommunityRow=-1,linkedCommunityDividerRow=-1,infoStartRow=-1,phoneRow=-1,userInfoRow=-1,
 usernameRow=-1,birthdayRow=-1,noteRow=-1,bizHoursRow=-1,bizLocationRow=-1,notificationsRow=-1,botAppRow=-1,
 infoEndRow=-1,infoSectionRow=-1;
 void allocate(){BLOCK}
 void validate(boolean risk,boolean community,boolean channel) {
    ArrayList<String> order=new ArrayList<>();
    if(risk){order.add("risk");order.add("riskDivider");}
    if(v2&&community){order.add("community");order.add("communityDivider");}
    if(channel){order.add("channel");order.add("channelDivider");}
    int expectedInfoStart=7+order.size();
    if(!isBot&&(hasPhone||!hasInfo))order.add("phone");
    if(!v2&&userInfo!=null&&!TextUtils.isEmpty(userInfo.about))order.add("bio");
    if(user!=null&&username!=null)order.add("username");
    if(userInfo!=null){
      if(userInfo.birthday!=null)order.add("birthday");
      if(v2&&!TextUtils.isEmpty(userInfo.about))order.add("bio");
      if(v2&&!isBot&&userInfo.note!=null)order.add("note");
      if(userInfo.business_work_hours!=null)order.add("hours");
      if(userInfo.business_location!=null)order.add("location");
      if((!v2||isBot)&&userInfo.note!=null)order.add("note");
    }
    if(actionsView==null)order.add("notifications");
    if(isBot&&user!=null&&user.bot_has_main_app)order.add("app");
    int expectedInfoEnd=7+order.size()-1;
    order.add("infoSection");
    if(!v2&&community){order.add("community");order.add("communityDivider");}
    int[] positions={unofficialSecurityRiskRow,unofficialSecurityRiskDividerRow,linkedCommunityRow,linkedCommunityDividerRow,
        channelRow,channelDividerRow,phoneRow,userInfoRow,usernameRow,birthdayRow,noteRow,bizHoursRow,bizLocationRow,
        notificationsRow,botAppRow,infoSectionRow};
    String[] names={"risk","riskDivider","community","communityDivider","channel","channelDivider","phone","bio",
        "username","birthday","note","hours","location","notifications","app","infoSection"};
    if(infoStartRow!=expectedInfoStart||infoEndRow!=expectedInfoEnd||rowCount!=7+order.size())throw new AssertionError("section bounds");
    for(int i=0;i<positions.length;i++){
      int expected=order.indexOf(names[i]);
      if(positions[i]!=(expected<0?-1:expected+7))throw new AssertionError(names[i]+" "+order);
    }
 }
 public static void main(String[] args){
  int cases=0;
  for(boolean v2:new boolean[]{false,true})for(boolean isBot:new boolean[]{false,true})
  for(boolean userPresent:new boolean[]{false,true})for(boolean linked:new boolean[]{false,true})
  for(boolean risk:new boolean[]{false,true})for(int personal=0;personal<8;personal++)
  for(int bits=0;bits<128;bits++){
    Check x=new Check();x.v2=v2;x.isBot=isBot;x.hasPhone=(bits&1)!=0;x.username=(bits&2)!=0?"test":null;
    if(userPresent){x.user=new User();x.user.linked_community_id=linked?99:0;x.user.bot_has_main_app=(bits&64)!=0;}
    if(personal!=0){x.userInfo=new UserInfo();x.userInfo.unofficial_security_risk=risk;
      x.userInfo.flags2=personal==1?0:64;
      x.userInfo.about=(bits&4)!=0?"bio":null;x.userInfo.birthday=(bits&8)!=0?new Object():null;
      x.userInfo.note=(bits&16)!=0?new Object():null;
      x.userInfo.business_work_hours=(bits&32)!=0?new Object():null;
      x.userInfo.business_location=(bits&64)!=0?new Object():null;
      if(personal==3||personal==4||personal==5){
        x.profileChannelMessageFetcher=new Fetcher();x.profileChannelMessageFetcher.loaded=personal!=3;
        if(personal==5)x.profileChannelMessageFetcher.messageObjects.add(new Object());
      }
      if(personal!=6){x.chat=new TLRPC.Chat();x.chat.pub=personal==7;x.chat.left=personal==7;}
    }
    x.hasInfo=x.username!=null||x.userInfo!=null&&x.userInfo.about!=null;
    if((bits&64)==0)x.actionsView=null;
    x.allocate();
    x.validate(!isBot&&risk&&x.userInfo!=null,userPresent&&linked,
      personal==2||personal==3||personal==5||personal==7);
    cases++;
  }
  System.out.println("PASS: "+cases+" actual user row allocations, leading card order, section bounds and legacy");
 }
}
'''.replace('BLOCK',block)
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(p)],check=True)
 subprocess.run(['java','-cp',d,'Check'],check=True)
