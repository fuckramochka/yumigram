#!/usr/bin/env python3
"""Synthetic execution of exact unread ID membership, loader call/mutation and classifier source."""
from pathlib import Path
import re,subprocess,tempfile,sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
source=root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java'
if root.is_file():
    if len(sys.argv) != 3:
        raise SystemExit("Usage: check_unread_counter_ids.py [source tree | MessagesStorage.java DialogObject.java]")
    classifier=Path(sys.argv[2]).resolve()
else:
    classifier=root/'TMessagesProj/src/main/java/org/telegram/messenger/DialogObject.java'
s=source.read_text();classify=classifier.read_text()
def method(text,signature):
 a=text.index(signature);i=text.index('{',a)+1;depth=1
 while depth:depth+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
m=method(s,'private void calcUnreadCounters(')
fields='\n'.join(re.search(r'[^\n]*(?:ArrayList|LinkedHashSet|HashSet)<(?:Long|Integer)> '+name+r' = new [^\n]+;',m)[0] for name in ['usersToLoad','encryptedToLoad','chatsToLoad'])
a=m.index('if (DialogObject.isEncryptedDialog(did))');b=m.index('}',m.index('chatsToLoad.add(-did);',a))+1;block=m[a:b]
loader_call=re.search(r'getUsersInternal\(([^;]+), users, true\);',m)[0]
enc_call=re.search(r'getEncryptedChatsInternal\(TextUtils.join\(",", encryptedToLoad\), encryptedChats, encUsersToLoad\);',m)[0]
loader=method(s,'public void getUsersInternal(ArrayList<Long> userIds, ArrayList<TLRPC.User> result, boolean putUnknown)')
classifier_methods='\n'.join(method(classify,x) for x in ['public static boolean isUserDialog(', 'public static boolean isEncryptedDialog(', 'public static int getEncryptedChatId(', 'public static long makeEncryptedDialogId(', 'public static boolean isFolderDialogId(', 'public static long makeFolderDialogId('])
java='''import java.util.*;
public class UnreadIdsFixture {
 static int checks;static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class DialogObject{'''+classifier_methods+'''}
 record Result(List<Long> users,List<Integer> encrypted,Set<Long> chats){}
 static Result production(long[] ids){'''+fields+'''for(long did:ids){'''+block+'''}return new Result(new ArrayList<>(usersToLoad),new ArrayList<>(encryptedToLoad),chatsToLoad);}
 static Result baseline(long[] ids){ArrayList<Long> usersToLoad=new ArrayList<>();ArrayList<Integer> encryptedToLoad=new ArrayList<>();HashSet<Long> chatsToLoad=new HashSet<>();for(long did:ids){
  if(DialogObject.isEncryptedDialog(did)){int encryptedChatId=DialogObject.getEncryptedChatId(did);if(!encryptedToLoad.contains(encryptedChatId))encryptedToLoad.add(encryptedChatId);}else if(DialogObject.isUserDialog(did)){if(!usersToLoad.contains(did))usersToLoad.add(did);}else chatsToLoad.add(-did);
 }return new Result(usersToLoad,encryptedToLoad,chatsToLoad);}
 static class TextUtils{static String join(String sep,Iterable<?> list){StringJoiner j=new StringJoiner(sep);for(Object x:list)j.add(String.valueOf(x));return j.toString();}}
 static class TLRPC{static class User{long id;Status status=new Status();User(long id){this.id=id;}static User TLdeserialize(NativeByteBuffer d,int c,boolean f){return new User(d.id);}}static class Status{int expires;}}
 static class NativeByteBuffer{long id;NativeByteBuffer(long x){id=x;}int readInt32(boolean a){return 0;}void reuse(){}}
 static class SQLiteCursor{List<Long> ids;int pos=-1;SQLiteCursor(List<Long> ids){this.ids=ids;}boolean next(){return ++pos<ids.size();}NativeByteBuffer byteBufferValue(int i){return new NativeByteBuffer(ids.get(pos));}int intValue(int i){return 77;}void dispose(){}}
 static class Database{String sql;SQLiteCursor queryFinalized(String q){sql=q;String ids=q.substring(q.indexOf('(')+1,q.indexOf(')'));List<Long> out=new ArrayList<>();for(String x:ids.split(","))out.add(Long.valueOf(x));return new SQLiteCursor(out);}}
 static class Controller{Set<Long> cached=new HashSet<>();List<Long> looked=new ArrayList<>(),stored=new ArrayList<>();TLRPC.User getUser(long id){looked.add(id);return cached.contains(id)?new TLRPC.User(id):null;}void putUser(TLRPC.User u,boolean a,boolean b){ok(a&&!b,"native putUnknown flags");stored.add(u.id);}}
 static final Database database=new Database();static final Controller controller=new Controller();static Controller getMessagesController(){return controller;}static void checkSQLException(Exception e){throw new AssertionError(e);}
'''+loader.replace('public void getUsersInternal','public static void getUsersInternal',1)+'''
 static String encryptedQuery;static void getEncryptedChatsInternal(String q,ArrayList<Object> rows,ArrayList<Long> users){encryptedQuery=q;}
 static List<Long> callLoads(long[] ids)throws Exception{'''+fields+'''for(long did:ids){'''+block+'''}ArrayList<TLRPC.User> users=new ArrayList<>();ArrayList<Object> encryptedChats=new ArrayList<>();ArrayList<Long> encUsersToLoad=new ArrayList<>();
 if(!usersToLoad.isEmpty()){'''+loader_call+'''}if(!encryptedToLoad.isEmpty()){'''+enc_call+'''}return users.stream().map(x->x.id).toList();}
 static long[] ids(int n){long[] v=new long[n*3];int i=0;for(long k=1;k<=n;k++){v[i++]=k;v[i++]=k;v[i++]=k%5==0?DialogObject.makeEncryptedDialogId(k):-k;}return v;}
 static long median(long[] a){Arrays.sort(a);return a[a.length/2];}
 public static void main(String[] args)throws Exception{
  long e=DialogObject.makeEncryptedDialogId(0xffffffffL),f=DialogObject.makeFolderDialogId(3);long[] sentinel={0,0,Long.MIN_VALUE,Long.MAX_VALUE,-1,-1,2,1,2,e,e,DialogObject.makeEncryptedDialogId(0),f,f,DialogObject.makeEncryptedDialogId(0x80000000L)};ok(production(sentinel).equals(baseline(sentinel)),"exact sentinel, duplicate and encrypted masks");ok(production(new long[0]).equals(baseline(new long[0])),"empty");
  Random random=new Random(777);for(int i=0;i<150;i++){long[] data=new long[250];for(int j=0;j<data.length;j++){int k=random.nextInt(120)-60;data[j]=j%5==0?DialogObject.makeEncryptedDialogId(k):k;}ok(production(data).equals(baseline(data)),"random ordering and dedup");}
  long[] data=ids(100);for(long x=2;x<=100;x+=2)controller.cached.add(x);List<Long> loaded=callLoads(data);List<Long> expected=new ArrayList<>();for(long x=2;x<=100;x+=2)expected.add(x);for(long x=1;x<=100;x+=2)expected.add(x);ok(loaded.equals(expected),"actual cache removal and database miss result order");ok(controller.looked.size()==100,"all 100 unique user lookups");ok(database.sql.contains("IN(1,3,5,7,")&&!database.sql.contains(",2,"),"mutated loader list contains misses only");ok(controller.stored.isEmpty(),"exact existing post-cache <=50 threshold");ok(encryptedQuery.equals("5,10,15,20,25,30,35,40,45,50,55,60,65,70,75,80,85,90,95,100"),"encrypted query first-seen join order");
  controller.cached.clear();controller.looked.clear();controller.stored.clear();data=ids(64);loaded=callLoads(data);ok(loaded.size()==64&&controller.stored.size()==64,"native putUnknown preserved when >50 misses");ok(controller.looked.size()==64,"lookup count unchanged");
  for(int n:new int[]{100,1000,5000}){data=ids(n);ok(production(data).equals(baseline(data)),"large first-seen order");long[] a=new long[21],b=new long[21],oldBytes=new long[21],newBytes=new long[21];var management=java.lang.management.ManagementFactory.getThreadMXBean();if(!(management instanceof com.sun.management.ThreadMXBean bean)||!bean.isThreadAllocatedMemorySupported()){System.out.println("Host allocation measurement unavailable; parity retained");continue;}if(!bean.isThreadAllocatedMemoryEnabled())bean.setThreadAllocatedMemoryEnabled(true);long tid=Thread.currentThread().getId();for(int j=0;j<8;j++){baseline(data);production(data);}for(int j=0;j<a.length;j++){long alloc=bean.getThreadAllocatedBytes(tid),t=System.nanoTime();baseline(data);a[j]=System.nanoTime()-t;oldBytes[j]=bean.getThreadAllocatedBytes(tid)-alloc;alloc=bean.getThreadAllocatedBytes(tid);t=System.nanoTime();production(data);b[j]=System.nanoTime()-t;newBytes[j]=bean.getThreadAllocatedBytes(tid)-alloc;}System.out.printf("synthetic %d unique users: %.3f -> %.3f ms; allocated %d -> %d bytes%n",n,median(a)/1e6,median(b)/1e6,median(oldBytes),median(newBytes));}
  System.out.println("PASS "+checks+" exact unread classifier/collector/loader assertions");
 }
}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'UnreadIdsFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
assert 'LinkedHashSet<Long> usersToLoad' in fields and 'LinkedHashSet<Integer> encryptedToLoad' in fields,'quadratic collectors still present'
assert 'getUsersInternal(new ArrayList<>(usersToLoad), users, true)'==loader_call[:-1]
