#!/usr/bin/env python3
"""Full native grouped-topic loaders with fake SQL result rows and fake pooled buffers; no database or messages."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
native=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
rel='TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java'
s=(root if root.is_file() else root/rel).read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
m='\n'.join(method(s,sig) for sig in ['public void loadGroupedMessagesForTopicUpdates(','public void loadGroupedMessagesForTopics('])
if native.is_dir():
 j=native/'TMessagesProj/src/main/java/org/telegram'
 buffer=(j/'tgnet/NativeByteBuffer.java').read_text()
 cursor=(j/'SQLite/SQLiteCursor.java').read_text()
 statement=(j/'SQLite/SQLitePreparedStatement.java').read_text()
 assert 'native_reuse(address)' in method(buffer,'public void reuse()')
 assert 'if (!reused)' in method(buffer,'protected void finalize()')
 assert 'new NativeByteBuffer(l)' in method(buffer,'public NativeByteBuffer readByteBuffer(boolean exception)')
 assert 'NativeByteBuffer.wrap(ptr)' in method(cursor,'public NativeByteBuffer byteBufferValue(int columnIndex)')
 assert 'preparedStatement.dispose()' in method(cursor,'public void dispose()')
 assert 'finalizeQuery()' in method(statement,'public void dispose()')
 assert 'catch (SQLiteException e)' in method(statement,'public void finalizeQuery()')
java='''import java.util.*;
public class GroupedTopicBufferFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class LongSparseArray<T>{TreeMap<Long,T> m=new TreeMap<>();T get(long k){return m.get(k);}void put(long k,T v){m.put(k,v);}int size(){return m.size();}long keyAt(int i){return new ArrayList<>(m.keySet()).get(i);}T valueAt(int i){return m.get(keyAt(i));}}
 static class Row{int id,mode;Row(int i,int m){id=i;mode=m;}}
 static class NativeByteBuffer{static int acquired,released,live,peak;final Row row;boolean reused;
 NativeByteBuffer(Row r){row=r;acquired++;live++;peak=Math.max(peak,live);}
 int readInt32(boolean ignored){ok(!reused,"source buffer alive during read");if(row.mode==2)throw new IllegalStateException("read");return 7;}
 void reuse(){ok(!reused,"buffer returned once");reused=true;released++;live--;}
 }
 static class UserConfig{long clientUserId=900;static UserConfig getInstance(int a){ok(a==2,"viewing account");return new UserConfig();}}
 static class TLRPC {
 static class Message{long grouped_id;int id,mode;String path;
 static Message TLdeserialize(NativeByteBuffer b,int constructor,boolean exception){ok(!b.reused&&constructor==7&&!exception,"native synchronous deserialization contract");if(b.row.mode==3)throw new IllegalArgumentException("decode");if(b.row.mode==4)return null;Message m=new Message();m.id=b.row.id;m.mode=b.row.mode;return m;}
 void readAttachPath(NativeByteBuffer b,long owner){ok(!b.reused&&owner==900,"native attach path reads live buffer for owner");if(mode==5)throw new IllegalStateException("path");path="fixture:"+id;}
 }
 static class TL_forumTopic{Message topMessage;ArrayList<MessageObject> groupedMessages;}
 }
 static class MessageObject{int id;String path;MessageObject(int account,TLRPC.Message m,boolean a,boolean b){ok(account==2&&!a&&!b,"unchanged model flags");if(m==null)throw new NullPointerException("decoded null");if(m.mode==6)throw new IllegalStateException("constructor");id=m.id;path=m.path;}}
 static class TopicsController{static class TopicUpdate{long dialogId;boolean reloadTopic,onlyCounters;TLRPC.Message topMessage;ArrayList<MessageObject> groupedMessages;}}
 static class SQLiteCursor{static int opened,closed;final ArrayList<Row> rows;int i=-1;boolean disposed;SQLiteCursor(ArrayList<Row> r){rows=r;opened++;}
 boolean next(){ok(!disposed,"live statement while stepping");++i;if(i<rows.size()&&rows.get(i).mode==7)throw new IllegalStateException("step");return i<rows.size();}
 NativeByteBuffer byteBufferValue(int index){ok(!disposed&&index==0,"native column");Row r=rows.get(i);if(r.mode==1)return null;if(r.mode==8)throw new IllegalStateException("acquire");return new NativeByteBuffer(r);}
 void dispose(){ok(!disposed,"statement disposed once");disposed=true;closed++;}}
 static class Database{ArrayList<String> queries=new ArrayList<>();Map<String,ArrayList<Row>> rows=new HashMap<>();SQLiteCursor queryFinalized(String q){queries.add(q);if(!rows.containsKey(q))throw new IllegalArgumentException("unexpected SQL");return new SQLiteCursor(rows.get(q));}}
 int currentAccount=2;Database database=new Database();ArrayList<Throwable> errors=new ArrayList<>();void checkSQLException(Throwable e){errors.add(e);}
'''+m+'''
 static GroupedTopicBufferFixture fresh(){NativeByteBuffer.acquired=NativeByteBuffer.released=NativeByteBuffer.live=NativeByteBuffer.peak=SQLiteCursor.opened=SQLiteCursor.closed=0;return new GroupedTopicBufferFixture();}
 static TLRPC.Message top(long g){TLRPC.Message m=new TLRPC.Message();m.grouped_id=g;return m;}
 static TopicsController.TopicUpdate update(long d,long g){var t=new TopicsController.TopicUpdate();t.dialogId=d;t.topMessage=top(g);return t;}
 static TLRPC.TL_forumTopic topic(long g){var t=new TLRPC.TL_forumTopic();t.topMessage=top(g);return t;}
 static String query(long d,long g){return "SELECT data FROM messages_v2 WHERE uid = "+d+" AND group_id = "+g+" ORDER BY date DESC";}
 static ArrayList<Row> rows(int count,int mode){ArrayList<Row> out=new ArrayList<>();for(int i=count;i>0;i--)out.add(new Row(i,mode));return out;}
 static void balances(int acquired,int cursors){ok(NativeByteBuffer.acquired==acquired&&NativeByteBuffer.released==acquired&&NativeByteBuffer.live==0,"all acquired source buffers returned deterministically");ok(SQLiteCursor.opened==cursors&&SQLiteCursor.closed==cursors,"all group statements closed");}
 static void order(ArrayList<MessageObject> objects,int count){ok(objects!=null&&objects.size()==count,"native grouped count");for(int i=0;i<count;i++)ok(objects.get(i).id==count-i&&objects.get(i).path.equals("fixture:"+(count-i)),"native descending row order and path");}
 public static void main(String[] args){
  for(boolean updateMode:new boolean[]{false,true}) {
   GroupedTopicBufferFixture f=fresh();ArrayList<TLRPC.TL_forumTopic> topics=new ArrayList<>();ArrayList<TopicsController.TopicUpdate> updates=new ArrayList<>();
   for(int g=100;g>=1;g--){f.database.rows.put(query(-10,g),rows(10,0));topics.add(topic(g));updates.add(update(-10,g));}
   if(updateMode)f.loadGroupedMessagesForTopicUpdates(updates);else f.loadGroupedMessagesForTopics(-10,topics);
   ok(f.errors.isEmpty()&&f.database.queries.size()==100,"100 real group queries, no extra");for(int i=0;i<100;i++){ok(f.database.queries.get(i).equals(query(-10,i+1)),"native group iteration order");order(updateMode?updates.get(i).groupedMessages:topics.get(i).groupedMessages,10);}balances(1000,100);ok(NativeByteBuffer.peak==1,"1,000 normal rows reuse before next acquire");
   f=fresh();var a=topic(8);var b=topic(8);var ua=update(-10,8);var ub=update(-10,8);f.database.rows.put(query(-10,8),rows(2,0));f.database.rows.put(query(-10,9),rows(0,0));
   var empty=topic(9);var emptyU=update(-10,9);
   var no=topic(0);var noU=update(-10,0);var nullT=topic(0);nullT.topMessage=null;var nullU=update(-10,0);nullU.topMessage=null;var skip=update(-10,77);skip.reloadTopic=true;var skip2=update(-10,78);skip2.onlyCounters=true;
   if(updateMode)f.loadGroupedMessagesForTopicUpdates(new ArrayList<>(List.of(ua,ub,emptyU,noU,nullU,skip,skip2)));else f.loadGroupedMessagesForTopics(-10,new ArrayList<>(List.of(a,b,empty,no,nullT)));
   ok(f.errors.isEmpty()&&f.database.queries.size()==2,"native group dedup and skip");ok(updateMode?ua.groupedMessages==ub.groupedMessages:a.groupedMessages==b.groupedMessages,"native shared grouped list identity");ok(updateMode?emptyU.groupedMessages==null:empty.groupedMessages==null,"native empty group remains null");balances(2,2);
   for(int mode=1;mode<=8;mode++){
    f=fresh();f.database.rows.put(query(-10,1),rows(1,0));ArrayList<Row> invalid=rows(1,0);invalid.add(new Row(2,mode));invalid.add(new Row(3,0));f.database.rows.put(query(-10,2),invalid);f.database.rows.put(query(-10,3),rows(1,0));
    var t1=topic(1);var t2=topic(2);var t3=topic(3);var u1=update(-10,1);var u2=update(-10,2);var u3=update(-10,3);
    if(updateMode)f.loadGroupedMessagesForTopicUpdates(new ArrayList<>(List.of(u1,u2,u3)));else f.loadGroupedMessagesForTopics(-10,new ArrayList<>(List.of(t1,t2,t3)));
    ok(f.errors.size()==1&&f.database.queries.size()==2,"native failure aborts later groups and reports once "+mode);order(updateMode?u1.groupedMessages:t1.groupedMessages,1);ok((updateMode?u2.groupedMessages:t2.groupedMessages)==null&&(updateMode?u3.groupedMessages:t3.groupedMessages)==null,"native partial invalid group not published");balances(mode==1||mode==7||mode==8?2:3,2);
    ok(NativeByteBuffer.peak==1,"bounded concurrent source buffers on error");
   }
   f=fresh();if(updateMode){f.loadGroupedMessagesForTopicUpdates(null);f.loadGroupedMessagesForTopicUpdates(new ArrayList<>());}else{f.loadGroupedMessagesForTopics(-10,null);f.loadGroupedMessagesForTopics(-10,new ArrayList<>());}balances(0,0);ok(f.errors.isEmpty()&&f.database.queries.isEmpty(),"null/empty native no-op");
  }
  System.out.println("PASS "+checks+" exact grouped-topic native buffer/cursor ownership assertions; 2,000 synthetic normal rows deterministic return");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'GroupedTopicBufferFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
