#!/usr/bin/env python3
"""Exact pinned-dialog request bookkeeping + actual queue/loaded-flag lines, synthetic only.

The native success payload is count-only in this fixture. Production pin ordering/SQL
is not executed or claimed verified; the candidate only replaces pending deletion.
"""
from pathlib import Path
import subprocess,sys,tempfile,re
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java').read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
m=method(s,'public void loadPinnedDialogs(');field=re.search(r'private (?:SparseIntArray|SparseArray<Object>) loadingPinnedDialogs = new [^;]+;',s)[0]
prefix=m[:m.index('            if (response != null) {')+len('            if (response != null) {')]
qline='getMessagesStorage().getStorageQueue().postRunnable(() -> AndroidUtilities.runOnUIThread(() -> {';assert m.count(qline)==1
successline=re.search(r'(?:loadingPinnedDialogs\.delete\(folderId\)|finishLoadingPinnedDialogs\(folderId, pendingToken\));',m)[0]
loaded='getUserConfig().setPinnedDialogsLoaded(folderId, true);';save='getUserConfig().saveConfig(false);';assert m.count(loaded)==m.count(save)==1
end=m[m.index('                }));',m.index(loaded)):]
helper=method(s,'private void finishLoadingPinnedDialogs(') if 'private void finishLoadingPinnedDialogs(' in s else ''
methods=prefix+'payloadCallbacks++;'+qline+successline+'payloadUi++;receivedNewDialogId=newDialogId;receivedOrder=order;'+loaded+save+end+'\n'+helper
java='''import java.util.*;
public class PinnedPendingFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class SparseArray<T>{LinkedHashMap<Integer,T> m=new LinkedHashMap<>();int indexOfKey(int k){return m.containsKey(k)?0:-1;}T get(int k){return m.get(k);}void put(int k,T v){m.put(k,v);}void remove(int k){m.remove(k);}void clear(){m.clear();}}
 static class SparseIntArray extends SparseArray<Integer>{void delete(int k){remove(k);}}
 static class TLRPC{static class TL_messages_getPinnedDialogs{int folder_id;}}
 interface Callback{void done(Object response,Object error);}
 static String thread="ui";
 static class Queue{String name;ArrayList<Runnable> jobs=new ArrayList<>();Queue(String n){name=n;}void postRunnable(Runnable r){jobs.add(r);}void flush(){String old=thread;thread=name;var copy=new ArrayList<>(jobs);jobs.clear();for(var r:copy)r.run();thread=old;}}
 static class AndroidUtilities{static Queue ui=new Queue("ui");static void runOnUIThread(Runnable r){ui.postRunnable(r);}}
 static class Storage{Queue q=new Queue("storage");Queue getStorageQueue(){return q;}}
 static class Config{Set<Integer> loaded=new HashSet<>();int saves;boolean isPinnedDialogsLoaded(int f){return loaded.contains(f);}void setPinnedDialogsLoaded(int f,boolean b){ok(thread.equals("ui"),"loaded flag remains UI");if(b)loaded.add(f);else loaded.remove(f);}void saveConfig(boolean b){ok(thread.equals("ui")&&!b,"native config save");saves++;}}
 static class Request{TLRPC.TL_messages_getPinnedDialogs r;Callback cb;Request(TLRPC.TL_messages_getPinnedDialogs a,Callback b){r=a;cb=b;}void finish(Object response,Object error){String old=thread;thread="network";cb.done(response,error);thread=old;}}
 static class Connections{ArrayList<Request> requests=new ArrayList<>();void sendRequest(TLRPC.TL_messages_getPinnedDialogs r,Callback cb){ok(thread.equals("ui"),"native caller UI");requests.add(new Request(r,cb));}}
 Connections c=new Connections();Storage storage=new Storage();Config config=new Config();int payloadCallbacks,payloadUi;long receivedNewDialogId;ArrayList<Long> receivedOrder;
 Connections getConnectionsManager(){return c;}Storage getMessagesStorage(){return storage;}Config getUserConfig(){return config;}
'''+field+'\n'+methods+'''
 static PinnedPendingFixture fresh(){thread="ui";AndroidUtilities.ui=new Queue("ui");return new PinnedPendingFixture();}int count(){return c.requests.size();}Request req(int i){return c.requests.get(i);}boolean pending(int f){return loadingPinnedDialogs.indexOfKey(f)>=0;}Object token(int f){return loadingPinnedDialogs.get(f);}
 public static void main(String[] args){
  PinnedPendingFixture f=fresh();f.loadPinnedDialogs(0,0,null);ok(f.pending(0)&&f.count()==1&&f.req(0).r.folder_id==0,"native initial request/folder");f.loadPinnedDialogs(0,0,null);ok(f.count()==1,"in-flight duplicate blocked");f.req(0).finish(null,new Object());ok(f.pending(0)&&f.count()==1,"failure does not retry or release before UI");AndroidUtilities.ui.flush();ok(!f.pending(0)&&!f.config.isPinnedDialogsLoaded(0)&&f.config.saves==0,"failed request clears pending, loaded flag unchanged");f.loadPinnedDialogs(0,0,null);ok(f.count()==2,"next normal load permits retry");f.req(1).finish(null,null);AndroidUtilities.ui.flush();ok(!f.pending(0)&&f.count()==2,"null response without error also releases only");
  f=fresh();f.loadPinnedDialogs(0,0,null);f.loadPinnedDialogs(1,0,null);Object other=f.token(1);f.req(0).finish(null,new Object());AndroidUtilities.ui.flush();ok(!f.pending(0)&&f.pending(1)&&f.token(1)==other,"independent folder preserved");
  f=fresh();f.loadPinnedDialogs(1,0,null);Object old=f.token(1);f.req(0).finish(null,new Object());f.loadingPinnedDialogs.clear();f.loadPinnedDialogs(1,0,null);Object fresh=f.token(1);AndroidUtilities.ui.flush();ok(old!=fresh&&f.pending(1)&&f.token(1)==fresh,"late error can't clear replacement owner token");
  f=fresh();ArrayList<Long> order=new ArrayList<>(List.of(7L,2L));f.loadPinnedDialogs(1,7,order);f.req(0).finish(new Object(),null);ok(f.pending(1)&&f.payloadCallbacks==1&&f.payloadUi==0&&!f.config.isPinnedDialogsLoaded(1),"success callback keeps pending until storage/UI");f.storage.q.flush();ok(f.pending(1)&&f.payloadUi==0,"storage schedules UI but no early pending clear");AndroidUtilities.ui.flush();ok(!f.pending(1)&&f.payloadUi==1&&f.config.isPinnedDialogsLoaded(1)&&f.config.saves==1,"normal successful loaded flag and clear");ok(f.receivedNewDialogId==7&&f.receivedOrder==order,"native order arguments unchanged");f.loadPinnedDialogs(1,0,null);ok(f.count()==1,"loaded flag still skips requests");
  f=fresh();f.loadPinnedDialogs(1,0,null);old=f.token(1);f.req(0).finish(new Object(),null);f.storage.q.flush();f.loadingPinnedDialogs.clear();f.loadPinnedDialogs(1,0,null);fresh=f.token(1);AndroidUtilities.ui.flush();ok(old!=fresh&&f.pending(1)&&f.token(1)==fresh,"late success pending deletion cannot clear replacement token");ok(f.payloadUi==1&&f.config.isPinnedDialogsLoaded(1),"existing success payload/loaded behavior not suppressed");
  f=fresh();f.loadPinnedDialogs(2,0,null);f.req(0).finish(new Object(),new Object());f.storage.q.flush();AndroidUtilities.ui.flush();ok(f.payloadUi==1&&f.config.isPinnedDialogsLoaded(2),"non-null response retains native success branch regardless error value");
  f=fresh();f.config.loaded.add(3);f.loadPinnedDialogs(3,0,null);ok(f.count()==0&&!f.pending(3),"already loaded no request");
  System.out.println("PASS "+checks+" exact pinned pending/queue/loaded-flag assertions (success payload stub only)");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'PinnedPendingFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
