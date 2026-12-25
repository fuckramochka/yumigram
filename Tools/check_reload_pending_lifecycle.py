#!/usr/bin/env python3
"""Exact native reload request/callback bookkeeping with fake network and UI queues."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java').read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
methods=method(s,'private void reloadMessages(')
if 'private void finishReloadMessages(' in s:methods+='\n'+method(s,'private void finishReloadMessages(')
java='''import java.util.*;
public class ReloadPendingFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class LongSparseArray<T>{Map<Long,T> map=new HashMap<>();T get(long k){return map.get(k);}void put(long k,T v){map.put(k,v);}void remove(long k){map.remove(k);}void clear(){map.clear();}}
 static class TLObject{}
 static class TLRPC{
  static class User{long id;}static class Chat{long id;boolean channel;}
  static class TL_channels_getMessages extends TLObject{Object channel;ArrayList<Integer> id;}
  static class TL_messages_getMessages extends TLObject{ArrayList<Integer> id;}
  static class messages_Messages extends TLObject{ArrayList<User> users=new ArrayList<>();ArrayList<Chat> chats=new ArrayList<>();ArrayList<Message> messages=new ArrayList<>();}
  static class Message{int id;long dialog_id;boolean unread,out;Peer peer_id=new Peer();Message(int i,boolean o,boolean u){id=i;out=o;unread=u;}}
  static class Peer{long channel_id;}
 }
 static class DialogObject{static boolean isChatDialog(long id){return id<0;}}
 static class ChatObject{static boolean isChannel(TLRPC.Chat c){return c!=null&&c.channel;}}
 static class ChatActivity{static final int MODE_SCHEDULED=1,MODE_SAVED=2;}
 static class MessageObject{TLRPC.Message messageOwner;MessageObject(int a,TLRPC.Message m,LongSparseArray<TLRPC.User> u,LongSparseArray<TLRPC.Chat> c,boolean x,boolean y){messageOwner=m;}int getId(){return messageOwner.id;}}
 static class AndroidUtilities{static ArrayList<Runnable> UI=new ArrayList<>();static boolean onUI=true;static void runOnUIThread(Runnable r){UI.add(r);}static void flush(){boolean old=onUI;onUI=true;var copy=new ArrayList<>(UI);UI.clear();for(var r:copy)r.run();onUI=old;}}
 interface Callback{void done(TLObject response,Object error);}
 static class Request{TLObject object;Callback callback;Request(TLObject o,Callback c){object=o;callback=c;}List<Integer> ids(){return object instanceof TLRPC.TL_channels_getMessages?((TLRPC.TL_channels_getMessages)object).id:((TLRPC.TL_messages_getMessages)object).id;}void fail(){boolean old=AndroidUtilities.onUI;AndroidUtilities.onUI=false;callback.done(null,new Object());AndroidUtilities.onUI=old;}void success(TLRPC.messages_Messages r){boolean old=AndroidUtilities.onUI;AndroidUtilities.onUI=false;callback.done(r,null);AndroidUtilities.onUI=old;}}
 static class Connections{ArrayList<Request> req=new ArrayList<>();void sendRequest(TLObject req,Callback cb){ok(AndroidUtilities.onUI,"native request called by UI path");this.req.add(new Request(req,cb));}}
 static class Storage{int reads,writes,lastMode;long lastDialog;TLRPC.messages_Messages payload;int getDialogReadMax(boolean out,long d){reads++;return out?20:10;}void putMessages(TLRPC.messages_Messages r,long d,int a,int b,boolean c,int mode,int z){ok(!AndroidUtilities.onUI,"native payload processing stays callback thread");writes++;payload=r;lastDialog=d;lastMode=mode;}}
 static class ImageLoader{static int saves;static void saveMessagesThumbs(ArrayList<TLRPC.Message> m){ok(!AndroidUtilities.onUI,"native thumb callback thread");saves++;}}
 static class NotificationCenter{static int dialogsNeedReload=1,replaceMessagesObjects=2;ArrayList<Integer> events=new ArrayList<>();void postNotificationName(int e,Object... args){ok(AndroidUtilities.onUI,"native UI notifications");events.add(e);}}
 LongSparseArray<ArrayList<Integer>> reloadingMessages=new LongSparseArray<>();LongSparseArray<Integer> dialogs_read_inbox_max=new LongSparseArray<>(),dialogs_read_outbox_max=new LongSparseArray<>();LongSparseArray<ArrayList<MessageObject>> dialogMessage=new LongSparseArray<>();Map<Integer,MessageObject> dialogMessagesByIds=new HashMap<>();
 Connections connections=new Connections();Storage storage=new Storage();NotificationCenter center=new NotificationCenter();int currentAccount=0;
 Connections getConnectionsManager(){return connections;}Storage getMessagesStorage(){return storage;}NotificationCenter getNotificationCenter(){return center;}TLRPC.Chat getChat(long id){TLRPC.Chat c=new TLRPC.Chat();c.id=id;c.channel=true;return c;}Object getInputChannel(TLRPC.Chat c){return c.id;}
'''+methods+'''
 static ReloadPendingFixture fresh(){AndroidUtilities.UI.clear();AndroidUtilities.onUI=true;ImageLoader.saves=0;return new ReloadPendingFixture();}
 static ArrayList<Integer> ids(Integer... a){return new ArrayList<>(Arrays.asList(a));}
 Request req(int i){return connections.req.get(i);}int count(){return connections.req.size();}
 static TLRPC.messages_Messages response(int mid,boolean out,boolean unread){TLRPC.messages_Messages r=new TLRPC.messages_Messages();r.messages.add(new TLRPC.Message(mid,out,unread));return r;}
 public static void main(String[] args){
  ReloadPendingFixture f=fresh();f.reloadMessages(ids(1),101,0);ok(f.count()==1,"first request");f.req(0).fail();ok(f.reloadingMessages.get(101).equals(ids(1)),"failure pending unchanged until UI callback");ok(f.count()==1,"failure no automatic retry");AndroidUtilities.flush();ok(f.reloadingMessages.get(101)==null,"failed request releases pending IDs");f.reloadMessages(ids(1),101,0);ok(f.count()==2&&f.req(1).ids().equals(ids(1)),"later native reload permits retry");
  f=fresh();f.reloadMessages(ids(1,2,2),101,0);ArrayList<Integer> owner=f.reloadingMessages.get(101);f.reloadMessages(ids(2,3),101,0);ok(f.req(0).ids().equals(ids(1,2,2))&&f.req(1).ids().equals(ids(3)),"native duplicate and in-flight filtering unchanged");f.req(0).fail();AndroidUtilities.flush();ok(f.reloadingMessages.get(101)==owner&&owner.equals(ids(3)),"failure removes only its own overlapping list IDs");f.reloadMessages(ids(1,2,3),101,0);ok(f.req(2).ids().equals(ids(1,2)),"disjoint overlap retry only released IDs");
  f=fresh();f.reloadMessages(ids(5),101,0);f.reloadMessages(ids(8),202,0);f.req(0).fail();AndroidUtilities.flush();ok(f.reloadingMessages.get(101)==null&&f.reloadingMessages.get(202).equals(ids(8)),"dialog isolation");
  f=fresh();f.reloadMessages(ids(7),101,0);owner=f.reloadingMessages.get(101);f.req(0).fail();f.reloadingMessages.clear();f.reloadMessages(ids(7),101,0);ArrayList<Integer> replacement=f.reloadingMessages.get(101);AndroidUtilities.flush();ok(replacement!=owner&&f.reloadingMessages.get(101)==replacement&&replacement.equals(ids(7)),"late error after account cleanup cannot clear replacement list");
  f=fresh();f.reloadMessages(ids(11),101,0);owner=f.reloadingMessages.get(101);var r=response(11,false,false);f.req(0).success(r);ok(f.storage.writes==1&&f.storage.payload==r&&ImageLoader.saves==1&&r.messages.get(0).unread&&r.messages.get(0).dialog_id==101,"native successful payload binding retained");ok(f.reloadingMessages.get(101)==owner,"success bookkeeping waits for UI");f.reloadingMessages.clear();f.reloadMessages(ids(11),101,0);replacement=f.reloadingMessages.get(101);AndroidUtilities.flush();ok(replacement!=owner&&f.reloadingMessages.get(101)==replacement&&replacement.equals(ids(11)),"late success pending cleanup cannot clear replacement list");ok(f.center.events.equals(ids(NotificationCenter.replaceMessagesObjects)),"old success payload notification not suppressed");
  f=fresh();f.reloadMessages(ids(21,22),101,0);f.reloadMessages(ids(23),101,0);r=response(21,true,false);f.req(0).success(r);AndroidUtilities.flush();ok(f.reloadingMessages.get(101).equals(ids(23))&&r.messages.get(0).unread,"native success release only own batch, outbox threshold");f.req(1).success(response(23,false,false));AndroidUtilities.flush();ok(f.reloadingMessages.get(101)==null&&f.storage.reads==2&&f.storage.writes==2,"normal successes clear list and reuse read max cache");
  f=fresh();f.reloadMessages(ids(41),-101,ChatActivity.MODE_SCHEDULED);ok(f.req(0).object instanceof TLRPC.TL_channels_getMessages&&((TLRPC.TL_channels_getMessages)f.req(0).object).channel.equals(101L),"native channel request shape");r=response(41,false,false);r.messages.get(0).peer_id.channel_id=101;f.req(0).success(r);AndroidUtilities.flush();ok(!r.messages.get(0).unread&&f.storage.lastMode==ChatActivity.MODE_SCHEDULED&&f.storage.lastDialog==-101,"native scheduled unread semantics and storage mode");
  f=fresh();f.reloadMessages(ids(),101,0);ok(f.count()==0,"empty no request");f.reloadMessages(ids(1),101,0);f.reloadMessages(ids(1),101,0);ok(f.count()==1,"existing inflight suppresses duplicate request");f.req(0).fail();AndroidUtilities.flush();ok(f.storage.writes==0&&ImageLoader.saves==0&&f.center.events.isEmpty(),"error cleanup only, no success notification or data writes");
  System.out.println("PASS "+checks+" exact reload pending/error/overlap/owner/thread/native success assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'ReloadPendingFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
