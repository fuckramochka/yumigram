#!/usr/bin/env python3
"""Exact native unread-mark request/callback bookkeeping with synthetic network/UI only."""
from pathlib import Path
import subprocess,sys,tempfile,re
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java').read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
m=method(s,'public void loadUnreadDialogs()');field=re.search(r'private (?:boolean|Object) loadingUnreadDialogs;',s)[0]
cleanup=re.search(r'loadingUnreadDialogs = (?:false|null);',method(s,'public void cleanup()'))[0]
pending='loadingUnreadDialogs' if 'boolean' in field else 'loadingUnreadDialogs != null'
java='''import java.util.*;
public class UnreadPendingFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class Vector{ArrayList<Object> objects=new ArrayList<>();}
 static class TLRPC{
  static class TL_messages_getDialogUnreadMarks{}
  static class DialogPeer{}
  static class TL_dialogPeer extends DialogPeer{Peer peer=new Peer();}
  static class Peer{long user_id,chat_id,channel_id;}
  static class Dialog{boolean unread_mark;int unread_count;}
 }
 interface Callback{void done(Object response,Object error);}
 static class Request{Callback callback;Request(Callback c){callback=c;}void finish(Object r,Object e){boolean old=AndroidUtilities.onUI;AndroidUtilities.onUI=false;callback.done(r,e);AndroidUtilities.onUI=old;}}
 static class AndroidUtilities{static boolean onUI=true;static ArrayList<Runnable> queue=new ArrayList<>();static void runOnUIThread(Runnable r){queue.add(r);}static void flush(){boolean old=onUI;onUI=true;var copy=new ArrayList<>(queue);queue.clear();for(var r:copy)r.run();onUI=old;}}
 static class Connections{ArrayList<Request> requests=new ArrayList<>();void sendRequest(TLRPC.TL_messages_getDialogUnreadMarks q,Callback c){ok(AndroidUtilities.onUI,"native normal load UI path");requests.add(new Request(c));}}
 static class Config{boolean unreadDialogsLoaded;int saves;void saveConfig(boolean b){ok(AndroidUtilities.onUI&&!b,"native config save thread");saves++;}}
 static class Storage{ArrayList<Long> marks=new ArrayList<>();void setDialogUnread(long d,boolean v){ok(AndroidUtilities.onUI&&v,"native mark storage route");marks.add(d);}}
 static final int UPDATE_MASK_READ_DIALOG_MESSAGE=123;
 static class NotificationCenter{static int updateInterfaces=1;int notifications;void postNotificationName(int e,int mask){ok(AndroidUtilities.onUI&&e==updateInterfaces&&mask==UPDATE_MASK_READ_DIALOG_MESSAGE,"native notification unchanged");notifications++;}}
 Connections connections=new Connections();Config config=new Config();Storage storage=new Storage();NotificationCenter center=new NotificationCenter();Map<Long,TLRPC.Dialog> dialogs_dict=new HashMap<>();Set<Long> muted=new HashSet<>();int unreadUnmutedDialogs;
 Connections getConnectionsManager(){return connections;}Config getUserConfig(){return config;}Storage getMessagesStorage(){return storage;}NotificationCenter getNotificationCenter(){return center;}boolean isDialogMuted(long id,int topic){return muted.contains(id);}
'''+field+'\n'+m+'''
 void cleanupSynthetic(){'''+cleanup+'''}boolean pending(){return '''+pending+''';}int count(){return connections.requests.size();}Request req(int i){return connections.requests.get(i);}
 static UnreadPendingFixture fresh(){AndroidUtilities.queue.clear();AndroidUtilities.onUI=true;return new UnreadPendingFixture();}
 static TLRPC.TL_dialogPeer peer(long u,long g,long c){var p=new TLRPC.TL_dialogPeer();p.peer.user_id=u;p.peer.chat_id=g;p.peer.channel_id=c;return p;}
 public static void main(String[] args){
  UnreadPendingFixture f=fresh();f.loadUnreadDialogs();f.loadUnreadDialogs();ok(f.count()==1&&f.pending(),"native duplicate suppressed");f.req(0).finish(null,new Object());ok(f.pending()&&f.count()==1,"failed callback waits for UI and no automatic retry");AndroidUtilities.flush();ok(!f.pending()&&!f.config.unreadDialogsLoaded&&f.config.saves==0&&f.storage.marks.isEmpty()&&f.center.notifications==0,"failure clears only pending, no mark/config/notification");f.loadUnreadDialogs();ok(f.count()==2,"later normal dialog load may retry");f.req(1).finish(new Object(),null);AndroidUtilities.flush();ok(!f.pending()&&f.count()==2&&!f.config.unreadDialogsLoaded,"unexpected non-Vector no retry or loaded flag");
  f=fresh();f.loadUnreadDialogs();f.req(0).finish(null,new Object());f.cleanupSynthetic();f.loadUnreadDialogs();AndroidUtilities.flush();ok(f.count()==2&&f.pending(),"late error must not clear replacement pending token");
  f=fresh();f.loadUnreadDialogs();Vector v=new Vector();v.objects.add(peer(11,0,0));v.objects.add(peer(0,22,0));v.objects.add(peer(0,0,33));v.objects.add(new TLRPC.DialogPeer());for(long d:new long[]{11,-22,-33})f.dialogs_dict.put(d,new TLRPC.Dialog());f.muted.add(-22L);f.dialogs_dict.get(-33L).unread_count=1;f.req(0).finish(v,null);ok(f.pending()&&f.storage.marks.isEmpty(),"native success waits for UI");AndroidUtilities.flush();ok(!f.pending()&&f.config.unreadDialogsLoaded&&f.config.saves==1&&f.center.notifications==1,"native success loaded/save/notification");ok(f.storage.marks.equals(List.of(11L,-22L,-33L))&&f.unreadUnmutedDialogs==1,"native user/chat/channel mark and muted/unread counter semantics");for(var d:f.dialogs_dict.values())ok(d.unread_mark,"native mark applies");f.loadUnreadDialogs();ok(f.count()==1,"already loaded still skips");
  f=fresh();f.loadUnreadDialogs();v=new Vector();v.objects.add(peer(11,0,0));f.req(0).finish(v,null);f.cleanupSynthetic();f.loadUnreadDialogs();AndroidUtilities.flush();ok(f.pending()&&f.count()==2,"late success pending mutation cannot clear replacement");ok(f.config.unreadDialogsLoaded&&f.storage.marks.equals(List.of(11L))&&f.center.notifications==1,"old success payload deliberately unchanged");
  f=fresh();f.loadUnreadDialogs();v=new Vector();f.req(0).finish(v,new Object());AndroidUtilities.flush();ok(!f.pending()&&f.config.unreadDialogsLoaded,"native Vector response wins irrespective error flag");
  f=fresh();f.config.unreadDialogsLoaded=true;f.loadUnreadDialogs();ok(f.count()==0&&!f.pending(),"existing loaded flag eligibility unchanged");
  System.out.println("PASS "+checks+" exact unread pending/error/owner/native mark assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'UnreadPendingFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
