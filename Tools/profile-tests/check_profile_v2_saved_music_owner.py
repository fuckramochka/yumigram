#!/usr/bin/env python3
"""Exact saved-music list constructor/owner/load methods; fake request/UI queues only."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import subprocess, tempfile, sys
root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = normalize_tl_fixture_names((root / 'TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java').read_text())
source = source.split('public static class SavedMusicList {', 1)[1].split('private SavedMusicIds savedMusicIds;',1)[0]
def method(marker):
    i=source.index(marker); j=source.index('{',i)+1; d=1
    while d:
        d+=(source[j]=='{')-(source[j]=='}'); j+=1
    return source[i:j]
methods='\n'.join(method(x) for x in ['public SavedMusicList(', 'public boolean isOwnerCurrent(', 'public void load()'])
harness=r'''
import java.util.*;
class SavedMusicOwnerCheck {
 static int checks;
 static class UserConfig {
  long id=51;static final UserConfig u=new UserConfig();
  static UserConfig getInstance(int a){return u;} long getClientUserId(){return id;}
 }
 static class TLRPC {
  static class Document {long id;Document(long id){this.id=id;}}
  static class TL_getSavedMusic {Object id;int offset,limit;}
  static class TL_savedMusic {List<Document> documents=new ArrayList<>();int count;}
 }
 static class MessageObject {
  TLRPC.Document doc;MessageObject(TLRPC.Document d){doc=d;}TLRPC.Document getDocument(){return doc;}
 }
 static class MessagesController {
  static MessagesController getInstance(int a){return new MessagesController();}
  Object getInputUser(long did){return did;}
 }
 interface Callback {void call(Object r,Object err);}
 static class ConnectionsManager {
  int requests;Callback request;
  static final ConnectionsManager c=new ConnectionsManager();
  static ConnectionsManager getInstance(int a){return c;}
  void sendRequest(Object req,Callback cb){requests++;request=cb;}
 }
 static class AndroidUtilities {
  static ArrayDeque<Runnable> queue=new ArrayDeque<>();
  static void runOnUIThread(Runnable r){queue.add(r);}
  static void drain(){while(!queue.isEmpty())queue.remove().run();}
 }
 static class NotificationCenter {
  static final int musicListLoaded=1;static int posts;
  static NotificationCenter getInstance(int a){return new NotificationCenter();}
  void postNotificationName(int e,Object o){posts++;}
 }
 static class SavedMusicList {
  public final int currentAccount;public final long dialogId;private final long ownerUserId;
  public final ArrayList<MessageObject> list=new ArrayList<>();int totalCount,converted;boolean loading,endReached;
  MessageObject toMessageObject(TLRPC.Document d){converted++;return new MessageObject(d);}
  METHODS
 }
 static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
 public static void main(String[] args){
  var u=UserConfig.u;var c=ConnectionsManager.c;
  TLRPC.TL_savedMusic result=new TLRPC.TL_savedMusic();result.documents.add(new TLRPC.Document(8));result.count=1;
  SavedMusicList old=new SavedMusicList(2,7);u.id=52;old.load();
  check(c.requests==0&&!old.loading,"retired owner never sends");
  u.id=51;SavedMusicList mid=new SavedMusicList(2,7);mid.load();check(c.requests==1&&mid.loading,"valid request");
  u.id=52;c.request.call(result,null);AndroidUtilities.drain();
  check(mid.converted==0&&mid.list.isEmpty()&&!mid.loading&&NotificationCenter.posts==0,"owner retired before response conversion");
  u.id=51;SavedMusicList late=new SavedMusicList(2,7);late.load();c.request.call(result,null);
  check(late.converted==1&&late.list.isEmpty(),"converted before queued UI delivery");
  u.id=52;AndroidUtilities.drain();check(late.list.isEmpty()&&!late.loading&&NotificationCenter.posts==0,"owner retired before UI delivery");
  SavedMusicList current=new SavedMusicList(2,7);current.load();c.request.call(result,null);AndroidUtilities.drain();
  check(current.list.size()==1&&current.endReached&&NotificationCenter.posts==1,"valid current list receives native callback");
  System.out.println("PASS: "+checks+" exact saved-music owner/network/UI lifecycle checks");
 }
}
'''.replace('METHODS',methods)
with tempfile.TemporaryDirectory() as t:
    f=Path(t)/'SavedMusicOwnerCheck.java';f.write_text(harness)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
    subprocess.run(['java','-cp',t,'SavedMusicOwnerCheck'],check=True)
