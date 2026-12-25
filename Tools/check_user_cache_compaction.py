#!/usr/bin/env python3
"""Exact native cache loop and DB-loader parity with synthetic IDs and faults."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java').read_text()
def method(text,signature):
 a=text.index(signature);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
actual=method(s,'public void getUsersInternal(ArrayList<Long> userIds, ArrayList<TLRPC.User> result, boolean putUnknown)').replace('public void getUsersInternal','public static void production',1)
a=actual.index('        if (userIds.size() > 50) {');i=actual.index('{',a)+1;d=1
while d:d+=(actual[i]=='{')-(actual[i]=='}');i+=1
legacy='''        if (userIds.size() > 50) {
            for (int i = 0; i < userIds.size(); ++i) {
                long userId = userIds.get(i);
                TLRPC.User user = getMessagesController().getUser(userId);
                if (user != null) {
                    result.add(user);
                    userIds.remove(i);
                    i--;
                }
            }
        }'''
baseline=(actual[:a]+legacy+actual[i:]).replace('public static void production','public static void baseline',1)
java='''import java.util.*;
public class CacheCompactionFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class TLRPC{static class User{final long id;Status status=new Status();User(long i){id=i;}static User TLdeserialize(NativeByteBuffer d,int c,boolean b){User u=new User(d.id);if(d.id==99999)u.status=null;return u;}}static class Status{int expires;}}
 static class NativeByteBuffer{long id;NativeByteBuffer(long i){id=i;}int readInt32(boolean b){return 0;}void reuse(){}}
 static class SQLiteCursor{List<Long> ids;int pos=-1;SQLiteCursor(List<Long> x){ids=x;}boolean next(){return ++pos<ids.size();}NativeByteBuffer byteBufferValue(int i){return new NativeByteBuffer(ids.get(pos));}int intValue(int i){return 123;}void dispose(){}}
 static class Database{String sql;int calls;SQLiteCursor queryFinalized(String q){calls++;sql=q;String raw=q.substring(q.indexOf('(')+1,q.indexOf(')'));Set<Long> hits=new TreeSet<>();for(String x:raw.split(",")){if(!x.equals("null"))hits.add(Long.valueOf(x));}return new SQLiteCursor(new ArrayList<>(hits));}}
 static class Controller{Map<Long,TLRPC.User> cache;List<Long> looked=new ArrayList<>(),stored=new ArrayList<>();int lookupFault=-1;Controller(Map<Long,TLRPC.User> c,int fail){cache=c;lookupFault=fail;}TLRPC.User getUser(long id){int pos=looked.size();looked.add(id);if(pos==lookupFault)throw new IllegalStateException("lookup fault");return cache.get(id);}void putUser(TLRPC.User u,boolean a,boolean b){ok(a&&!b,"put flags unchanged");stored.add(u.id);}}
 static class TextUtils{static String join(String sep,Iterable<?> rows){StringJoiner j=new StringJoiner(sep);for(Object r:rows)j.add(String.valueOf(r));return j.toString();}}
 static class FaultResult extends ArrayList<TLRPC.User>{int fault,adds;boolean after;FaultResult(int f,boolean a){fault=f;after=a;}@Override public boolean add(TLRPC.User u){if(adds++==fault){if(after)super.add(u);throw new IllegalArgumentException("add fault");}return super.add(u);}}
 static Controller controller;static Database database;static Controller getMessagesController(){return controller;}static void checkSQLException(Exception e){throw new AssertionError(e);}
'''+actual+'\n'+baseline+'''
 record Hit(long id,Integer status){}
 record Outcome(List<Long> remaining,List<Hit> result,List<Long> looked,List<Long> stored,String sql,int calls,Class<?> error){}
 static Outcome run(boolean newPath,ArrayList<Long> src,Map<Long,TLRPC.User> cache,boolean putUnknown,int lookupFault,int addFault,boolean after){controller=new Controller(cache,lookupFault);database=new Database();ArrayList<Long> ids=new ArrayList<>(src);FaultResult result=new FaultResult(addFault,after);Class<?> err=null;try{if(newPath)production(ids,result,putUnknown);else baseline(ids,result,putUnknown);}catch(Throwable e){err=e.getClass();}return new Outcome(ids,result.stream().map(u->new Hit(u.id,u.status==null?null:u.status.expires)).toList(),controller.looked,controller.stored,database.sql,database.calls,err);}
 static void parity(ArrayList<Long> src,Map<Long,TLRPC.User> c,boolean put,int lf,int af,boolean after){Outcome a=run(false,src,c,put,lf,af,after),b=run(true,src,c,put,lf,af,after);ok(a.equals(b),"partial mutation or downstream mismatch: lookup="+lf+" add="+af+" after="+after);}
 static ArrayList<Long> ids(int n){ArrayList<Long> r=new ArrayList<>();for(long i=0;i<n;i++)r.add(i);return r;}
 public static void main(String[] args)throws Exception{
  ArrayList<Long> data=ids(80);Map<Long,TLRPC.User> cache=new HashMap<>();for(long i=0;i<80;i++)if(i%3!=0)cache.put(i,new TLRPC.User(i));cache.put(0L,new TLRPC.User(0));
  for(int i=0;i<data.size();i++){var malformed=new ArrayList<>(data);malformed.set(i,null);parity(malformed,cache,true,-1,-1,false);parity(data,cache,true,i,-1,false);}
  for(int i=0;i<cache.size();i++){parity(data,cache,true,-1,i,false);parity(data,cache,true,-1,i,true);}
  parity(data,cache,true,-1,-1,false);parity(data,cache,false,-1,-1,false);
  Outcome o=run(true,data,cache,true,-1,-1,false);ok(o.looked.size()==80&&o.remaining.size()==80-cache.size()&&o.calls==1&&o.stored.isEmpty(),"actual >50 initial threshold, <=50 misses no putUnknown");ok(o.result.get(0).id()==0,"cached self sentinel first");controller=new Controller(cache,-1);database=new Database();ArrayList<Long> ownIds=new ArrayList<>(data);ArrayList<TLRPC.User> preexisting=new ArrayList<>();TLRPC.User sentinel=new TLRPC.User(-999);preexisting.add(sentinel);production(ownIds,preexisting,true);ok(preexisting.get(0)==sentinel&&preexisting.get(1)==cache.get(0L),"existing prefix and actual cache object identity preserved");ok(ownIds.equals(o.remaining),"caller-owned list mutated to exact miss order");
  for(int n:new int[]{0,1,49,50,51,80,200}){parity(ids(n),cache,true,-1,-1,false);parity(ids(n),Map.of(),true,-1,-1,false);Map<Long,TLRPC.User> all=new HashMap<>();for(long i=0;i<n;i++)all.put(i,new TLRPC.User(i));parity(ids(n),all,true,-1,-1,false);}
  ArrayList<Long> dup=ids(80);dup.add(1,0L);dup.add(2,0L);dup.add(-7L);dup.add(Long.MAX_VALUE);dup.add(99999L);parity(dup,cache,true,-1,-1,false);Outcome d=run(true,dup,cache,true,-1,-1,false);ok(d.result.get(0).id()==0&&d.result.get(1).id()==0&&d.result.get(2).id()==0,"duplicate cached result identity/order");ok(d.remaining.contains(99999L)&&d.result.stream().anyMatch(h->h.id()==99999&&h.status()==null),"uncached DB status null semantics");
  Outcome many=run(true,ids(100),Map.of(),true,-1,-1,false);ok(many.stored.size()==100&&many.calls==1,"native putUnknown after >50 misses");Outcome small=run(true,ids(50),cache,true,-1,-1,false);ok(small.looked.isEmpty()&&small.remaining.size()==50,"small lists original direct DB path");
  Random r=new Random(765);for(int j=0;j<100;j++){var sample=new ArrayList<Long>();for(int k=0;k<100;k++)sample.add((long)r.nextInt(100));parity(sample,cache,j%2==0,-1,-1,false);}
  System.out.println("PASS "+checks+" actual native cache loop, failure state, SQL and threshold assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 p=Path(t)/'CacheCompactionFixture.java';p.write_text(java);subprocess.run(['java',str(p)],check=True)
assert 'userIds.subList(write, read).clear()' in actual and 'userIds.remove(i)' not in actual,'legacy quadratic per-hit shifting remains'
