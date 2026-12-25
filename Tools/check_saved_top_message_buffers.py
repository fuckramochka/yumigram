#!/usr/bin/env python3
"""Actual SavedMessagesController cache and last-message loaders using synthetic SQL rows, buffers and queues."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
native=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
j='TMessagesProj/src/main/java/org/telegram'
rel=j+'/messenger/SavedMessagesController.java'
s=(root if root.is_file() else root/rel).read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
m='\n'.join(method(s,sig) for sig in ['private void loadCache(Runnable whenDone)','private void updateDialogsLastMessage(ArrayList<SavedDialog> dialogs)'])
if native.is_dir():
 buffer=(native/(j+'/tgnet/NativeByteBuffer.java')).read_text()
 cursor=(native/(j+'/SQLite/SQLiteCursor.java')).read_text()
 statement=(native/(j+'/SQLite/SQLitePreparedStatement.java')).read_text()
 assert 'NativeByteBuffer.wrap(ptr)' in method(cursor,'public NativeByteBuffer byteBufferValue(int columnIndex)')
 assert 'native_reuse(address)' in method(buffer,'public void reuse()')
 assert 'if (!reused)' in method(buffer,'protected void finalize()')
 assert 'new NativeByteBuffer(l)' in method(buffer,'public NativeByteBuffer readByteBuffer(boolean exception)')
 assert 'if (isFinalized)' in method(statement,'public void finalizeQuery()')
java='''import java.util.*;
public class SavedBuffersFixture{
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static boolean ui=true;static ArrayDeque<Runnable> storageQ=new ArrayDeque<>(),uiQ=new ArrayDeque<>();static ArrayList<Throwable> logs=new ArrayList<>();
 static class FileLog{static void e(Throwable e){logs.add(e);}}
 static class AndroidUtilities{static void runOnUIThread(Runnable r){uiQ.add(r);}}
 static class TextUtils{static String join(String delimiter,Iterable<?> values){ArrayList<String> out=new ArrayList<>();for(Object v:values)out.add(v.toString());return String.join(delimiter,out);}}
 static class LongSparseArray<T>{TreeMap<Long,T> m=new TreeMap<>();void put(long k,T v){m.put(k,v);}int size(){return m.size();}long keyAt(int i){return new ArrayList<>(m.keySet()).get(i);}T valueAt(int i){return m.get(keyAt(i));}}
 static class UserConfig{static UserConfig getInstance(int a){ok(a==2,"native account");return new UserConfig();}long getClientUserId(){return 100;}}
 static class Row{long did;int mid,mode;Row(long d,int m,int e){did=d;mid=m;mode=e;}}
 static class NativeByteBuffer{static int acquired,released,live,peak;Row row;boolean reused;NativeByteBuffer(Row r){row=r;acquired++;live++;peak=Math.max(peak,live);}int readInt32(boolean exception){ok(!ui&&!reused&&exception,"native storage read");if(row.mode==2)throw new IllegalStateException("read");return 42;}void reuse(){ok(!ui&&!reused,"single storage buffer return");reused=true;released++;live--;}}
 static class TLRPC{
  static class User{long id;User(long i){id=i;}}static class Chat{long id;Chat(long i){id=i;}}static class Document{long id;Document(long i){id=i;}}
  static class Message{long did;int id,mode;static Message TLdeserialize(NativeByteBuffer b,int c,boolean exception){ok(!ui&&!b.reused&&c==42&&exception,"native true deserialization");if(b.row.mode==3)throw new IllegalStateException("decode");if(b.row.mode==4)return null;Message m=new Message();m.did=b.row.did;m.id=b.row.mid;m.mode=b.row.mode;return m;}}
 }
 static class MessageObject{int id;MessageObject(int account,TLRPC.Message m,Object a,Object b,Object c,Object d,Object e,boolean x,boolean y,int z,boolean r,boolean s,boolean saved){ok(account==2&&!x&&!y&&!r&&!s&&saved,"native MessageObject flags");if(m.mode==6)throw new IllegalStateException("constructor");id=m.id;}int getId(){return id;}}
 static class SavedDialog{long dialogId,unreadCount,readInboxMaxId,readOutboxMaxId;int localDate,top_message_id,pinnedOrder,messagesCount;boolean messagesCountLoaded,pinned;MessageObject message;}
 static class SQLiteCursor{static int opens,closes,disposeCalls;final List<Row> rows;int i=-1,kind;boolean closed;SQLiteCursor(List<Row> r,int k){rows=r;kind=k;opens++;}
 boolean next(){ok(!closed,"native cursor live");++i;return i<rows.size();}Row row(){return rows.get(i);}
 long longValue(int col){switch(col){case 0:return row().did;case 8:return 1;case 9:return 2;case 10:return 3;default:throw new AssertionError();}}
 int intValue(int col){if(kind==2&&col==0)return row().mid;switch(col){case 1:return 99;case 2:return row().mid;case 3:return 999;case 4:return 1;case 7:return 5;default:throw new AssertionError();}}
 NativeByteBuffer byteBufferValue(int col){ok((kind==1&&col==0)||(kind==2&&col==1),"native message column");return row().mode==1?null:new NativeByteBuffer(row());}
 void dispose(){disposeCalls++;if(!closed){closed=true;closes++;}}
 }
 static class SQLiteDatabase{List<Row> saved=new ArrayList<>();Map<Long,Row> byDialog=new HashMap<>();ArrayList<String> queries=new ArrayList<>();
 SQLiteCursor queryFinalized(String sql,Object... args){ok(!ui,"native storage queue SQL");queries.add(sql);if(sql.equals("SELECT did, date, last_mid, pinned, flags, folder_id, last_mid_group, count, unread_count, max_read_id, read_outbox FROM saved_dialogs WHERE forumChatId = ? ORDER BY pinned ASC, date DESC")){ok(args.length==1&&((Number)args[0]).longValue()==0,"native cache query forum scope");return new SQLiteCursor(saved,0);}
 long did=((Number)args[args.length-1]).longValue();ok(((Number)args[0]).longValue()==100,"native self scope");Row r=byDialog.get(did);
 if(sql.equals("SELECT data FROM messages_topics WHERE uid = ? AND mid = ? AND topic_id = ?")){ok(args.length==3&&(r==null||((Number)args[1]).longValue()==r.mid),"native exact top ID query");return new SQLiteCursor(r==null?List.of():List.of(r),1);}
 ok(sql.equals("SELECT mid, data FROM messages_topics WHERE uid = ? AND topic_id = ? ORDER BY mid DESC LIMIT 1")&&args.length==2,"native latest top query");return new SQLiteCursor(r==null?List.of():List.of(r),2);}
 }
 static class MessagesStorage{static MessagesStorage instance;SQLiteDatabase db=new SQLiteDatabase();static MessagesStorage getInstance(int a){ok(a==2,"native storage account");return instance;}static class Queue{void postRunnable(Runnable r){storageQ.add(r);}}Queue getStorageQueue(){return new Queue();}SQLiteDatabase getDatabase(){return db;}
 static void addUsersAndChatsFromMessage(TLRPC.Message m,ArrayList<Long> u,ArrayList<Long> c,ArrayList<Long> e){ok(!ui,"native referenced peers stage");if(m==null)throw new NullPointerException("null decoded message");if(m.mode==5)throw new IllegalStateException("references");u.add(500L+m.id);c.add(600L+m.id);e.add(700L+m.id);}
 void getUsersInternal(ArrayList<Long> ids,ArrayList<TLRPC.User> out){for(long i:ids)out.add(new TLRPC.User(i));}
 void getChatsInternal(String ids,ArrayList<TLRPC.Chat> out){for(String i:ids.split(","))out.add(new TLRPC.Chat(Long.parseLong(i)));}
 void getAnimatedEmoji(String ids,ArrayList<TLRPC.Document> out){for(String i:ids.split(","))out.add(new TLRPC.Document(Long.parseLong(i)));}}
 static class MessagesController{static MessagesController instance=new MessagesController();int users,chats;static MessagesController getInstance(int a){ok(a==2,"native UI account");return instance;}void putUsers(ArrayList<TLRPC.User> u,boolean fromCache){ok(ui&&fromCache,"native UI users");users=u.size();}void putChats(ArrayList<TLRPC.Chat> c,boolean fromCache){ok(ui&&fromCache,"native UI chats");chats=c.size();}}
 static class AnimatedEmojiDrawable{static AnimatedEmojiDrawable instance=new AnimatedEmojiDrawable();int docs;static AnimatedEmojiDrawable getDocumentFetcher(int a){ok(a==2,"native emoji account");return instance;}void processDocuments(ArrayList<TLRPC.Document> e){ok(ui,"native emoji UI");docs=e.size();}}
 int currentAccount=2;boolean loadingCache,loadedCache,loadingCacheOnly;ArrayList<SavedDialog> cachedDialogs=new ArrayList<>(),loadedDialogs=new ArrayList<>();ArrayList<Long> removed=new ArrayList<>();int cacheUpdates,updates,done;
 void updateAllDialogs(boolean nativeArg){ok(ui&&nativeArg,"native cache UI update");cacheUpdates++;}void update(){ok(ui,"native last message update");updates++;}void removeDialog(long did){ok(ui,"native removed dialog UI");removed.add(did);}
'''+m+'''
 static SavedBuffersFixture fresh(){ui=true;logs.clear();storageQ.clear();uiQ.clear();NativeByteBuffer.acquired=NativeByteBuffer.released=NativeByteBuffer.live=NativeByteBuffer.peak=SQLiteCursor.opens=SQLiteCursor.closes=SQLiteCursor.disposeCalls=0;MessagesStorage.instance=new MessagesStorage();MessagesController.instance=new MessagesController();AnimatedEmojiDrawable.instance=new AnimatedEmojiDrawable();return new SavedBuffersFixture();}
 static void worker(){ok(storageQ.size()==1,"one native storage task");ui=false;storageQ.remove().run();ui=true;}static void publish(){ok(uiQ.size()==1,"one native UI publication");uiQ.remove().run();}
 static void balance(int count,int expectedCursors){ok(NativeByteBuffer.acquired==count&&NativeByteBuffer.released==count&&NativeByteBuffer.live==0,"all acquired native buffers returned");ok(SQLiteCursor.opens==expectedCursors&&SQLiteCursor.closes==expectedCursors,"native cursor lifetime untouched");ok(NativeByteBuffer.peak<=1,"bounded fake outstanding pooled buffers");}
 static SavedDialog dialog(long did){SavedDialog d=new SavedDialog();d.dialogId=did;d.top_message_id=-10;return d;}
 static void add(long did,int mid,int mode,boolean saved){Row r=new Row(did,mid,mode);if(saved)MessagesStorage.instance.db.saved.add(r);MessagesStorage.instance.db.byDialog.put(did,r);}
 public static void main(String[] args){
  SavedBuffersFixture f=fresh();for(int i=1;i<=150;i++)add(i%2==0?-i:i,i,0,true);var first=f;f.loadCache(()->first.done++);f.loadCache(()->{throw new AssertionError("duplicate");});ok(f.loadingCache,"native loading guard");worker();balance(150,151);ok(SQLiteCursor.disposeCalls==152,"native last cursor duplicate dispose preserved");ok(f.loadingCache&&f.cachedDialogs.isEmpty(),"no publication before UI");publish();ok(!f.loadingCache&&f.loadedCache&&f.done==1&&f.cacheUpdates==1&&f.cachedDialogs.size()==150&&logs.isEmpty(),"native cache lifecycle");for(int i=1;i<=150;i++){SavedDialog d=f.cachedDialogs.get(i-1);ok(d.dialogId==(i%2==0?-i:i)&&d.top_message_id==i&&d.message.id==i&&d.messagesCount==5&&d.messagesCountLoaded&&!d.pinned,"native row/order/message flags");}ok(MessagesController.instance.users==225&&MessagesController.instance.chats==225&&AnimatedEmojiDrawable.instance.docs==150,"native peer/emoji loading");
  f=fresh();MessagesStorage.instance.db.saved.add(new Row(10,5,0));f.loadingCacheOnly=true;var missing=f;f.loadCache(()->missing.done++);worker();balance(0,2);publish();ok(f.cachedDialogs.size()==1&&f.cachedDialogs.get(0).message==null&&f.done==0,"native missing row/only-cache behavior");
  f=fresh();ArrayList<SavedDialog> input=new ArrayList<>();for(int i=1;i<=150;i++){add(i,i,0,false);input.add(dialog(i));f.cachedDialogs.add(dialog(i));f.loadedDialogs.add(dialog(i));}input.add(dialog(999));f.updateDialogsLastMessage(input);worker();balance(150,151);ok(SQLiteCursor.disposeCalls==152,"native last cursor duplicate dispose preserved");publish();ok(f.updates==1&&f.removed.equals(List.of(999L))&&logs.isEmpty(),"native missing top removes dialog");for(int i=1;i<=150;i++)ok(f.loadedDialogs.get(i-1).top_message_id==i&&f.cachedDialogs.get(i-1).message.id==i,"native new top both lists");
  for(int mode=1;mode<=6;mode++){
   f=fresh();add(1,1,0,true);add(2,2,mode,true);add(3,3,0,true);var owner=f;f.loadCache(()->owner.done++);worker();balance(mode==1?1:2,3);publish();ok(logs.size()==1&&f.cachedDialogs.size()==1&&f.cachedDialogs.get(0).dialogId==1&&f.done==1&&f.cacheUpdates==1,"native cache partial/error UI behavior "+mode);
  }
  for(int mode=1;mode<=5;mode++){
   f=fresh();add(1,1,0,false);add(2,2,mode,false);add(3,3,0,false);ArrayList<SavedDialog> ds=new ArrayList<>(List.of(dialog(1),dialog(2),dialog(3)));for(int i=1;i<=3;i++){f.cachedDialogs.add(dialog(i));f.loadedDialogs.add(dialog(i));}
   f.updateDialogsLastMessage(ds);worker();balance(mode==1?1:2,2);publish();ok(logs.size()==1&&f.updates==1&&f.cachedDialogs.get(0).top_message_id==1&&f.cachedDialogs.get(1).top_message_id==-10&&f.cachedDialogs.get(2).top_message_id==-10,"native update partial/error UI behavior "+mode);
  }
  f=fresh();add(1,1,6,false);f.cachedDialogs.add(dialog(1));f.updateDialogsLastMessage(new ArrayList<>(List.of(dialog(1))));worker();balance(1,1);boolean uiFailure=false;try{publish();}catch(IllegalStateException e){uiFailure=e.getMessage().equals("constructor");}ok(uiFailure&&logs.isEmpty()&&f.updates==0&&f.cachedDialogs.get(0).top_message_id==-10,"native UI construction exception unchanged after buffer release");
  System.out.println("PASS "+checks+" exact saved top-message buffer/native SQL/UI lifecycle assertions; 300 synthetic normal rows returned");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'SavedBuffersFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
