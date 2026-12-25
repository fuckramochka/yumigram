#!/usr/bin/env python3
"""Execute the actual drawer refresh/search/debounce/identity methods with synthetic queues."""
from pathlib import Path
import re, subprocess, sys, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
source=root if root.is_file() else root/'TMessagesProj/src/main/java/org/telegram/ui/YumiAiCopilotActivity.java'
s=source.read_text()
def method(signature):
 a=s.index(signature);b=s.index('{',a);i=b+1;depth=1
 while depth:
  depth+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
methods='\n'.join(method(n) for n in ['private void refreshConversationList()', 'private void searchConversationList(String query)', 'private void queueConversationSearch(String query)', 'private boolean conversationIdentityCurrent()', 'private boolean conversationIdentityCurrent(int account, long owner)'])
java='''import java.util.*;
public class RefreshFixture {
 static int checks; static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static class org {static class telegram {static class messenger {
  static class AndroidUtilities {
   static List<Runnable> scheduled=new ArrayList<>();
   static void cancelRunOnUIThread(Runnable r){scheduled.remove(r);}
   static void runOnUIThread(Runnable r,long delay){check(delay==250,"debounce interval");scheduled.add(r);}
   static void flush(){var copy=new ArrayList<>(scheduled);scheduled.clear();for(var r:copy)r.run();}
  }
  static class UserConfig {
   static final int MAX_ACCOUNT_COUNT=4; static int selectedAccount=0;
   static long[] owners={10,20,30,40}; final int slot;
   UserConfig(int i){slot=i;} static UserConfig getInstance(int i){return new UserConfig(i);}
   long getClientUserId(){return owners[slot];}
  }
 }}}
 static class FileLog{static int count;static void e(String s){count++;}}
 static class YumiAgentConversationStore {
  record Conversation(String id){}
  interface Callback<T>{void onResult(T r);void onError(String e);}
  record Call(int account,String query,Callback<List<Conversation>> callback){}
  static List<Call> calls=new ArrayList<>();
  static void listConversations(int a, Callback<List<Conversation>> cb){calls.add(new Call(a,null,cb));}
  static void searchConversations(int a,String q,Callback<List<Conversation>> cb){calls.add(new Call(a,q,cb));}
 }
 static class Search {String text="";String getText(){return text;}}
 static class Adapter {int deliveries;String query;List<YumiAgentConversationStore.Conversation> rows;
  void showRows(List<YumiAgentConversationStore.Conversation> r,String q){deliveries++;rows=r;query=q;}}
 boolean destroyed; int conversationAccount=0; long conversationOwner=10; int conversationSearchGeneration;
 Runnable pendingConversationSearch; Adapter conversationAdapter=new Adapter(); Search historySearch=new Search();
 ArrayList<YumiAgentConversationStore.Conversation> conversationItems=new ArrayList<>(); // baseline-only unused field
 int errors;String lastError;
 void showHistoryError(String e){errors++;lastError=e;}
''' + methods + '''
 static void reset(){YumiAgentConversationStore.calls.clear();org.telegram.messenger.AndroidUtilities.scheduled.clear();org.telegram.messenger.UserConfig.selectedAccount=0;org.telegram.messenger.UserConfig.owners=new long[]{10,20,30,40};FileLog.count=0;}
 static YumiAgentConversationStore.Call call(int i){return YumiAgentConversationStore.calls.get(i);}
 static int count(){return YumiAgentConversationStore.calls.size();}
 static List<YumiAgentConversationStore.Conversation> pinned=List.of(new YumiAgentConversationStore.Conversation("pinned"),new YumiAgentConversationStore.Conversation("newest"));
 static void result(int i){call(i).callback().onResult(pinned);}
 static void error(int i){call(i).callback().onError("failure");}
 public static void main(String[] args){
  reset();RefreshFixture f=new RefreshFixture();f.refreshConversationList();check(count()==1,"blank first call");result(0);
  check(count()==1,"duplicate full-list read after blank refresh");check("".equals(call(0).query()),"blank query");check(f.conversationAdapter.rows==pinned&&f.conversationAdapter.deliveries==1,"preserve returned order/rows");
  reset();f=new RefreshFixture();f.historySearch.text="typed";f.refreshConversationList();result(0);check(count()==1&&"typed".equals(call(0).query()),"typed refresh one query");check("typed".equals(f.conversationAdapter.query),"active typed result");
  reset();f=new RefreshFixture();f.queueConversationSearch("old");Runnable cancelled=f.pendingConversationSearch;f.historySearch.text="new";f.refreshConversationList();check(count()==1&&"new".equals(call(0).query()),"refresh consumes latest text");org.telegram.messenger.AndroidUtilities.flush();cancelled.run();check(count()==1,"cancelled timer cannot issue old query");result(0);check(f.conversationAdapter.deliveries==1,"new result once");
  reset();f=new RefreshFixture();f.historySearch.text="A";f.refreshConversationList();f.queueConversationSearch("B");result(0);error(0);check(f.conversationAdapter.deliveries==0&&f.errors==0,"typing invalidates in-flight callbacks immediately");org.telegram.messenger.AndroidUtilities.flush();check(count()==2&&"B".equals(call(1).query()),"debounce dispatches newest query");result(1);result(0);error(0);check(f.conversationAdapter.deliveries==1&&"B".equals(f.conversationAdapter.query)&&f.errors==0,"late old completion ignored");
  reset();f=new RefreshFixture();f.refreshConversationList();org.telegram.messenger.UserConfig.selectedAccount=1;result(0);error(0);check(f.conversationAdapter.deliveries==0&&f.errors==0,"switch rejects callbacks");f.refreshConversationList();check(count()==1,"old account no query after switch");f.conversationAccount=1;f.conversationOwner=20;f.refreshConversationList();check(count()==2&&call(1).account()==1,"new owner query independent");result(1);check(f.conversationAdapter.deliveries==1,"new owner result");
  reset();f=new RefreshFixture();f.refreshConversationList();f.queueConversationSearch("old owner");org.telegram.messenger.UserConfig.owners[0]=99;result(0);error(0);org.telegram.messenger.AndroidUtilities.flush();check(count()==1&&f.conversationAdapter.deliveries==0&&f.errors==0,"same-slot owner reuse rejects both callbacks and debounce");f.conversationOwner=99;f.refreshConversationList();result(1);check(count()==2&&f.conversationAdapter.deliveries==1,"replacement owner independent");
  reset();f=new RefreshFixture();f.refreshConversationList();error(0);check(count()==1&&f.errors==1&&FileLog.count==1&&"failure".equals(f.lastError),"only current query error shown and logged");
  reset();f=new RefreshFixture();f.conversationAdapter=null;f.refreshConversationList();f.queueConversationSearch("x");check(count()==0,"missing adapter suppress dispatch");f.conversationAdapter=new Adapter();f.conversationAccount=-1;f.refreshConversationList();check(count()==0,"invalid account suppress dispatch");
  reset();f=new RefreshFixture();f.refreshConversationList();f.destroyed=true;result(0);error(0);check(f.conversationAdapter.deliveries==0&&f.errors==0,"destroyed suppress callbacks");
  reset();f=new RefreshFixture();f.historySearch=null;f.refreshConversationList();result(0);check(count()==1&&"".equals(f.conversationAdapter.query),"no search widget is blank query");
  System.out.println("PASS "+checks+" actual refresh/search/debounce/owner assertions; no account data or Android UI");
 }
}
'''
with tempfile.TemporaryDirectory() as temp:
 file=Path(temp)/'RefreshFixture.java';file.write_text(java)
 subprocess.run(['java',str(file)],check=True)
# Preserve actual SQL's blank-list equivalence and pinned order without changing storage.
if not root.is_file():
 store=(root/'TMessagesProj/src/main/java/org/telegram/messenger/yumigram/ai/YumiAgentConversationStore.java').read_text()
 query='SELECT id,title,created_at,updated_at,preview,pinned FROM yumi_ai_conversations ORDER BY pinned DESC,updated_at DESC'
 assert store.count(query)>=2,'actual list and empty search SQL must agree'
 assert 'conversationItems' not in s,'dead list retention remains'
