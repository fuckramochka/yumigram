#!/usr/bin/env python3
"""Exact dialog premium membership and unchanged native user-info SQL, synthetic only."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
s=(root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java').read_text()
def method(text,signature):
 a=text.index(signature);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
dialogs=method(s,'public void getDialogs(int folderId');a=dialogs.index('                if (!dialogUsers.isEmpty()) {');b=dialogs.index('                getMessagesController().processLoadedDialogs',a);actual=dialogs[a:b]
# The sole input path is the actual user loader, which only appends non-null users;
# dialogUsers is populated solely with the primitive dialogId read from a cursor.
assert dialogs.count('getUsersInternal(usersToLoad, dialogs.users);')==1
assert dialogs.count('dialogUsers.add(dialogId);')==1
assert 'long dialogId = cursor.longValue(0);' in dialogs
loader=method(s,'public void getUsersInternal(ArrayList<Long> userIds, ArrayList<TLRPC.User> result, boolean putUnknown)')
assert loader.count('result.add(user);')==2 and loader.count('if (user != null) {')==2
load=method(s,'public ArrayList<TLRPC.UserFull> loadUserInfos(HashSet<Long> uids)').replace('public ArrayList<TLRPC.UserFull>','public static ArrayList<TLRPC.UserFull>',1)
baseline='''if (!dialogUsers.isEmpty()) {
 HashSet<Long> fullUsersToLoad=new HashSet<>();
 for(Long did:dialogUsers) for(int i=0;i<dialogs.users.size();i++)
  if(dialogs.users.get(i).id==did&&dialogs.users.get(i).premium)fullUsersToLoad.add(did);
 if(!fullUsersToLoad.isEmpty())fullUsers=loadUserInfos(fullUsersToLoad);
}'''
java='''import java.util.*;
public class PremiumMembershipFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class TLRPC{static class User{long id;boolean premium;User(long i,boolean p){id=i;premium=p;}}static class UserFull{long id;int pinned_msg_id;static UserFull TLdeserialize(NativeByteBuffer d,int c,boolean b){UserFull x=new UserFull();x.id=d.uid;return x;}}}
 static class D{ArrayList<TLRPC.User> users=new ArrayList<>();}
 static class NativeByteBuffer{long uid;NativeByteBuffer(long x){uid=x;}int readInt32(boolean b){return 0;}void reuse(){}}
 static class SQLiteCursor{List<Long> rows;int p=-1;SQLiteCursor(List<Long> r){rows=r;}boolean next(){return ++p<rows.size();}NativeByteBuffer byteBufferValue(int i){return new NativeByteBuffer(rows.get(p));}int intValue(int i){return 19;}void dispose(){}}
 static class Database{String sql;int calls;SQLiteCursor queryFinalized(String q){calls++;sql=q;String vals=q.substring(q.indexOf('(')+1,q.indexOf(')'));ArrayList<Long> ids=new ArrayList<>();for(String x:vals.split(","))ids.add(Long.valueOf(x));return new SQLiteCursor(ids);}}
 static class TextUtils{static String join(String sep,Iterable<?> list){StringJoiner j=new StringJoiner(sep);for(Object x:list)j.add(String.valueOf(x));return j.toString();}}
 static Database database=new Database();static void checkSQLException(Exception e){throw new AssertionError(e);}
'''+load+'''
 static ArrayList<TLRPC.UserFull> production(HashSet<Long> dialogUsers,D dialogs){ArrayList<TLRPC.UserFull> fullUsers=null;'''+actual+'''return fullUsers;}
 static ArrayList<TLRPC.UserFull> legacy(HashSet<Long> dialogUsers,D dialogs){ArrayList<TLRPC.UserFull> fullUsers=null;'''+baseline+'''return fullUsers;}
 record Outcome(List<Long> rows,String sql,int calls){}
 static Outcome run(boolean after,HashSet<Long> ids,D d){database=new Database();var r=after?production(ids,d):legacy(ids,d);if(r!=null)for(var x:r)ok(x.pinned_msg_id==19,"native full-info pinned binding");return new Outcome(r==null?null:r.stream().map(x->x.id).toList(),database.sql,database.calls);}
 static void parity(HashSet<Long> ids,D d){ok(run(false,ids,d).equals(run(true,ids,d)),"exact ordered info SQL/results/query count");}
 static HashSet<Long> ids(long... x){HashSet<Long> s=new HashSet<>();for(long i:x)s.add(i);return s;}
 static D users(TLRPC.User... u){D d=new D();d.users.addAll(Arrays.asList(u));return d;}
 static TLRPC.User u(long id,boolean p){return new TLRPC.User(id,p);}
 static long med(long[] a){Arrays.sort(a);return a[a.length/2];}
 public static void main(String[] args){
  parity(ids(),users(u(1,true)));parity(ids(1),users());parity(ids(1,2),users(u(1,false),u(2,false),u(3,true)));
  Outcome empty=run(true,ids(1,2),users(u(1,false),u(3,true)));ok(empty.calls==0&&empty.rows==null,"no matching premium avoids full-info query");
  HashSet<Long> signed=ids(0,-7,Long.MIN_VALUE,Long.MAX_VALUE,1,4294967296L,8589934593L);D mixed=users(u(0,false),u(1,false),u(-7,true),u(1,true),u(1,true),u(0,true),u(Long.MIN_VALUE,true),u(Long.MAX_VALUE,false),u(4294967296L,true),u(8589934593L,true),u(99,true));parity(signed,mixed);Outcome o=run(true,signed,mixed);ok(o.calls==1&&new HashSet<>(o.rows).equals(ids(0,-7,Long.MIN_VALUE,1,4294967296L,8589934593L)),"any duplicate premium, signed/zero, colliding Long hashes, non-dialog excluded");
  Random r=new Random(8871);for(int t=0;t<120;t++){HashSet<Long> set=new HashSet<>();D d=new D();for(int n=0;n<100;n++)set.add((long)(r.nextInt(180)-90));for(int n=0;n<220;n++)d.users.add(u(r.nextInt(280)-140,r.nextBoolean()));parity(set,d);}
  // Realistic 100-dialog page (100, 500, or 2000 loaded user references).
  for(int n:new int[]{100,500,2000}){HashSet<Long> set=new HashSet<>();D d=new D();for(long j=0;j<100;j++)set.add(j);for(long j=0;j<n;j++)d.users.add(u(j,j%7==0));parity(set,d);long[] a=new long[61],b=new long[61],aa=new long[61],bb=new long[61];var bean=java.lang.management.ManagementFactory.getThreadMXBean();com.sun.management.ThreadMXBean alloc=bean instanceof com.sun.management.ThreadMXBean?(com.sun.management.ThreadMXBean)bean:null;boolean canMeasure=alloc!=null&&alloc.isThreadAllocatedMemorySupported()&&alloc.isThreadAllocatedMemoryEnabled();long tid=Thread.currentThread().getId();for(int j=0;j<100;j++){legacy(set,d);production(set,d);}for(int j=0;j<a.length;j++){long bytes=canMeasure?alloc.getThreadAllocatedBytes(tid):0,t=System.nanoTime();legacy(set,d);a[j]=System.nanoTime()-t;aa[j]=canMeasure?alloc.getThreadAllocatedBytes(tid)-bytes:-1;bytes=canMeasure?alloc.getThreadAllocatedBytes(tid):0;t=System.nanoTime();production(set,d);b[j]=System.nanoTime()-t;bb[j]=canMeasure?alloc.getThreadAllocatedBytes(tid)-bytes:-1;}System.out.printf("synthetic 100 dialogs x %d users: %.3f -> %.3f us, allocated %d -> %d bytes%n",n,med(a)/1e3,med(b)/1e3,med(aa),med(bb));}
  System.out.println("PASS "+checks+" exact premium membership, ordered SQL and info result assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'PremiumMembershipFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
assert 'premiumDialogIds.contains(did)' in actual and 'for (TLRPC.User user : dialogs.users)' in actual,'nested dialog/user scan remains'
