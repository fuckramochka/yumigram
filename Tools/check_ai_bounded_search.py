#!/usr/bin/env python3
"""Execute actual search/owner dispatch methods against synthetic cursor and queue fixtures."""
from pathlib import Path
import subprocess, tempfile, sys, sqlite3
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
source=root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/yumigram/ai/YumiAgentConversationStore.java'
s=source.read_text()
def method(signature):
 a=s.index(signature);i=s.index('{',a)+1;depth=1
 while depth:depth+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
methods='\n'.join(method(n) for n in ['public static void searchConversations(', 'private static boolean containsFolded(', 'private static <T> void run(', 'private static boolean isCurrentOwner('])
if 'private static SQLiteCursor queryPendingConversationMessages(' in s: methods+='\n'+method('private static SQLiteCursor queryPendingConversationMessages(')
java='''import java.util.*;
public class BoundedSearchFixture {
 static final int MAX_INDEXED_SEARCH_IDS=64;static final String TAG="fixture";
 static int checks;static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class SQLiteException extends Exception{SQLiteException(String m){super(m);}}
 record Conversation(String id,String title,long createdAt,long updatedAt,String preview,boolean pinned){}
 interface Callback<T>{void onResult(T value);void onError(String error);}
 interface DatabaseAction<T>{T run(SQLiteDatabase database)throws Exception;}
 static class SQLiteCursor {
  List<Object[]> rows;int p=-1;SQLiteDatabase db;boolean messages;
  SQLiteCursor(List<Object[]> r,SQLiteDatabase d,boolean m){rows=r;db=d;messages=m;}
  boolean next()throws SQLiteException{if(messages&&db.cursorFailure)throw new SQLiteException("cursor fault");if(++p>=rows.size())return false;if(messages)db.examined++;return true;}
  String stringValue(int i){return (String)rows.get(p)[i];}long longValue(int i){return ((Number)rows.get(p)[i]).longValue();}int intValue(int i){return ((Number)rows.get(p)[i]).intValue();}
  void dispose(){db.disposed++;}
 }
 static class SQLiteDatabase {
  List<Object[]> conversations=new ArrayList<>(),messages=new ArrayList<>();int examined,disposed,messageQueries;boolean failLimit,failOther,cursorFailure;String lastMessageSql;Object[] lastArgs;
  SQLiteCursor queryFinalized(String sql,Object... args)throws SQLiteException{
   if(sql.startsWith("SELECT id,title"))return new SQLiteCursor(conversations,this,false);
   ok(sql.startsWith("SELECT conversation_id,content FROM yumi_ai_messages"),"known messages query");messageQueries++;lastMessageSql=sql;lastArgs=args;
   if(sql.contains(" WHERE ")){
    ok(sql.chars().filter(c->c=='?').count()==args.length&&args.length<=64,"bounded placeholders");
    if(failLimit)throw new SQLiteException("too many SQL variables");if(failOther)throw new SQLiteException("disk fault");
    Set<Object> ids=new HashSet<>(Arrays.asList(args));List<Object[]> subset=new ArrayList<>();for(var r:messages)if(ids.contains(r[0]))subset.add(r);return new SQLiteCursor(subset,this,true);
   }
   if(failOther)throw new SQLiteException("disk fault");return new SQLiteCursor(messages,this,true);
  }
 }
 static class org{static class telegram{static class messenger{static class UserConfig{static final int MAX_ACCOUNT_COUNT=4;static int selectedAccount=0;static long[] owner={10,20,30,40};int a;UserConfig(int x){a=x;}static UserConfig getInstance(int a){return new UserConfig(a);}long getClientUserId(){return owner[a];}}}}}
 static class Queue{List<Runnable> items=new ArrayList<>();void postRunnable(Runnable r){items.add(r);}void flush(){var copy=new ArrayList<>(items);items.clear();for(var r:copy)r.run();}}
 static class MessagesStorage{static MessagesStorage instance;SQLiteDatabase db;Queue q=new Queue();MessagesStorage(SQLiteDatabase d){db=d;}static MessagesStorage getInstance(int a){return instance;}Queue getStorageQueue(){return q;}SQLiteDatabase getDatabase(){return db;}}
 static class AndroidUtilities{static Queue ui=new Queue();static void runOnUIThread(Runnable r){ui.postRunnable(r);}}
 static class YumiLocale{static String getString(int i){return "error:"+i;}}
 static class R{static class string{static int YumiAiStoreAccountUnavailable=1,YumiAiStoreError=2;}}
 static class FileLog{static void e(String t,Throwable e){}}
 static void ensureSchema(SQLiteDatabase d){} // actual schema unmodified; only query/dispatch tested
 static class Result implements Callback<List<Conversation>>{List<Conversation> value;int successes,errors;public void onResult(List<Conversation> v){value=v;successes++;}public void onError(String e){errors++;}}
''' + methods + '''
 static void reset(SQLiteDatabase d){MessagesStorage.instance=new MessagesStorage(d);AndroidUtilities.ui=new Queue();org.telegram.messenger.UserConfig.selectedAccount=0;org.telegram.messenger.UserConfig.owner=new long[]{10,20,30,40};}
 static Result search(SQLiteDatabase d,String q){reset(d);Result r=new Result();searchConversations(0,q,r);MessagesStorage.instance.q.flush();AndroidUtilities.ui.flush();return r;}
 static SQLiteDatabase fixture(int total,int pending){SQLiteDatabase db=new SQLiteDatabase();for(int i=0;i<total;i++)db.conversations.add(new Object[]{"id"+i,i<pending?"miss":"Straße İ MATCH",0L,1000L-i,null,i<3?1:0});for(int i=pending;i<total;i++)for(int j=0;j<12;j++)db.messages.add(new Object[]{"id"+i,"irrelevant"});for(int i=0;i<pending;i++)db.messages.add(new Object[]{"id"+i,i%2==0?"mAtCh":"no"});return db;}
 static List<String> ids(Result r){return r.value.stream().map(Conversation::id).toList();}
 public static void main(String[] args){
  SQLiteDatabase db=fixture(100,4);Result r=search(db,"  MATCH  ");ok(r.successes==1&&r.errors==0,"one success");ok(db.lastArgs.length==4&&db.examined==4,"small pending only scans indexed subset");ok(ids(r).size()==98&&ids(r).subList(0,3).equals(List.of("id0","id2","id4")),"original pinned/list ordering and matching");ok(db.disposed==2,"both cursors disposed");
  db=fixture(256,64);r=search(db,"match");ok(db.lastArgs.length==64&&db.examined==64,"64 boundary supported");db=fixture(300,65);r=search(db,"match");ok(db.lastArgs.length==0&&!db.lastMessageSql.contains(" WHERE "),"65 full scan fallback");db=fixture(100,26);r=search(db,"match");ok(db.lastArgs.length==0,"dense pending fallback");db=fixture(100,25);r=search(db,"match");ok(db.lastArgs.length==25,"quarter density boundary");
  db=fixture(100,0);r=search(db,"match");ok(db.messageQueries==0&&ids(r).size()==100,"all title matches no messages scan");db=fixture(100,10);r=search(db,"  ");ok(db.messageQueries==0&&ids(r).size()==100,"blank no messages scan");
  db=fixture(12,1);db.conversations.set(0,new Object[]{"id' OR 1=1 --",null,0L,1000L,null,1});db.messages.add(new Object[]{"id' OR 1=1 --","İ mAtCh"});db.messages.add(new Object[]{"id' OR 1=1 --","match"});db.messages.add(new Object[]{"id' OR 1=1 --",null});r=search(db,"match");ok(db.lastArgs.length==1&&db.lastArgs[0].equals("id' OR 1=1 --")&&!db.lastMessageSql.contains("OR 1=1"),"ID parameterized, no interpolation");ok(ids(r).size()==12&&ids(r).get(0).startsWith("id'"),"duplicate message hits count conversation once");
  db=fixture(12,1);db.conversations.set(0,new Object[]{null,null,0L,1000L,null,1});db.messages.add(new Object[]{null,"match"});r=search(db,"match");ok(db.lastArgs.length==0&&ids(r).get(0)==null,"legacy null ID full-scan semantics");
  db=fixture(12,1);db.conversations.set(0,new Object[]{"id0",null,0L,1000L,null,1});db.messages.clear();db.messages.add(new Object[]{"id0",null});db.messages.add(new Object[]{"id0","İstanbul"});r=search(db,"i\u0307STANBUL");ok(ids(r).equals(List.of("id0")),"Java Locale.ROOT Unicode fold and null content unchanged");
  db=fixture(100,4);db.failLimit=true;r=search(db,"match");ok(r.successes==1&&db.messageQueries==2&&db.lastArgs.length==0&&ids(r).size()==98,"low variable limit only fallback");
  db=fixture(100,4);db.failOther=true;r=search(db,"match");ok(r.errors==1&&r.successes==0&&db.messageQueries==1&&db.disposed==1,"real query fault propagates once, no retry");db=fixture(100,4);db.cursorFailure=true;r=search(db,"match");ok(r.errors==1&&r.successes==0&&db.disposed==2,"cursor fault disposes both and reports");
  db=fixture(100,4);reset(db);r=new Result();searchConversations(0,"match",r);org.telegram.messenger.UserConfig.selectedAccount=1;MessagesStorage.instance.q.flush();AndroidUtilities.ui.flush();ok(db.messageQueries==0&&r.successes==0&&r.errors==0,"account switch before dispatch");
  db=fixture(100,4);reset(db);r=new Result();searchConversations(0,"match",r);MessagesStorage.instance.q.flush();org.telegram.messenger.UserConfig.owner[0]=99;AndroidUtilities.ui.flush();ok(r.successes==0&&r.errors==0,"same-slot owner reuse before delivery");
  System.out.println("PASS "+checks+" actual Java search/parameter/fallback/owner assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as temp:
 f=Path(temp)/'BoundedSearchFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
# Actual bounded SQL shape verified with in-memory SQLite and the existing index.
db=sqlite3.connect(':memory:');db.execute('CREATE TABLE yumi_ai_messages(conversation_id TEXT NOT NULL,content TEXT,created_at INTEGER)');db.execute('CREATE INDEX yumi_ai_messages_conversation ON yumi_ai_messages(conversation_id,created_at)');db.executemany('INSERT INTO yumi_ai_messages VALUES(?,?,?)',((str(i),'synthetic',j)for i in range(1000)for j in range(40)))
full='SELECT conversation_id,content FROM yumi_ai_messages';bound=full+' WHERE conversation_id IN (?,?,?,?)';args=['1','2','3','4'];assert ' WHERE conversation_id IN (' in s;assert len(db.execute(full).fetchall())==40000;assert len(db.execute(bound,args).fetchall())==160;assert 'USING INDEX yumi_ai_messages_conversation' in str(db.execute('EXPLAIN QUERY PLAN '+bound,args).fetchall());print('PASS SQLite existing-index cursor rows 40000 -> 160 (synthetic)')
