#!/usr/bin/env python3
"""Actual local country search methods/UI ownership; fake clock, fake Timer/Handler/worker and country fixtures only."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
native=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
rel='TMessagesProj/src/main/java/org/telegram/ui/CountrySelectActivity.java'
s=(root if root.is_file() else root/rel).read_text()
def method(text,sig):
 a=text.index(sig);i=text.index('{',a)+1;d=1
 while d:d+=(text[i]=='{')-(text[i]=='}');i+=1
 return text[a:i]
a=s[s.index('    public class CountrySearchAdapter'):]
guard='private Runnable searchRunnable;' in a
fields='private Runnable searchRunnable; private long searchGeneration; private boolean searchDisposed;' if guard else 'private Timer searchTimer;'
m='\n'.join(method(a,sig) for sig in ['public CountrySearchAdapter(','public void search(final String query)','private void processSearch(final String query','private void updateSearchResults(final ArrayList<Country> arrCounties','public int getItemCount()','public Country getItem(int i)'])
if guard:m+='\n'+method(a,'private void cancelPendingSearch()')+'\n'+method(a,'private void disposeSearch()')
destroy=method(s,'public void onFragmentDestroy()')
create='        searchListViewAdapter = new CountrySearchAdapter(context, listViewAdapter.getCountries());'
if guard:
 create='        if (searchListViewAdapter != null) {\n            searchListViewAdapter.disposeSearch();\n        }\n'+create
assert create in s
assert 'searchListViewAdapter.search(null);' in s and 'searchListViewAdapter.search(text);' in s
if native.is_dir():
 android=(native/'TMessagesProj/src/main/java/org/telegram/messenger/AndroidUtilities.java').read_text()
 assert 'applicationHandler.postDelayed(runnable, delay)' in method(android,'public static void runOnUIThread(Runnable runnable, long delay)')
 assert 'applicationHandler.removeCallbacks(runnable)' in method(android,'public static void cancelRunOnUIThread(Runnable runnable)')
java='''import java.util.*;
public class CountrySearchFixture extends Base {
 static int checks;static boolean ui=true;static long now;static int timers,searches;static ArrayList<Task> tasks=new ArrayList<>(),uicallbacks=new ArrayList<>();static ArrayList<Runnable> workers=new ArrayList<>();
 static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static class Task{Runnable r;long due;boolean canceled;Task(Runnable x,long d){r=x;due=now+d;}void run(boolean onUi){boolean old=ui;ui=onUi;r.run();ui=old;}}
 static class TimerTask implements Runnable{public void run(){}}
 static class Timer{Task task;boolean cancelled;Timer(){timers++;}void schedule(TimerTask t,long delay,long repeat){task=new Task(t,delay);tasks.add(task);}void cancel(){cancelled=true;if(task!=null)task.canceled=true;}}
 static class AndroidUtilities{
  static void runOnUIThread(Runnable r,long delay){ok(ui,"new debounce scheduled on UI");tasks.add(new Task(r,delay));}
  static void runOnUIThread(Runnable r){uicallbacks.add(new Task(r,0));}
  static void cancelRunOnUIThread(Runnable r){ok(ui,"cancel UI callback");for(Task t:tasks)if(t.r==r)t.canceled=true;}
  static String translitSafe(String s){if(s==null)return "";return s.replace("é","e").replace("É","E");}
 }
 static class FileLog{static void e(Exception ignored){}}
 static class Utilities{static Queue searchQueue=new Queue();static class Queue{void postRunnable(Runnable r){searches++;workers.add(r);}}}
 static class TextUtils{static boolean isEmpty(CharSequence t){return t==null||t.length()==0;}}
 static class Context{}static class Country{String name,defaultName,code;Country(String n,String d,String c){name=n;defaultName=d;code=c;}}
 static class RecyclerListView{static class SelectionAdapter{int changes;void notifyDataSetChanged(){ok(ui,"publish on UI");changes++;}public int getItemCount(){return 0;}}}
 static class ListView{Object adapter;boolean fast=true;Object getAdapter(){return adapter;}void setAdapter(Object a){adapter=a;}void setFastScrollVisible(boolean b){fast=b;}}
 static class CountryAdapter{HashMap<String,ArrayList<Country>> countries=new LinkedHashMap<>();HashMap<String,ArrayList<Country>> getCountries(){return countries;}}
 CountryAdapter listViewAdapter=new CountryAdapter();CountrySearchAdapter searchListViewAdapter;ListView listView=new ListView();boolean searching=true,searchWas=true;Context context=new Context();
 public class CountrySearchAdapter extends RecyclerListView.SelectionAdapter{
 private Context mContext;private ArrayList<Country> searchResult;private List<Country> countryList=new ArrayList<>();
'''+fields+'\n'+m+'''
 }
'''+destroy+'''
 void createAdapter(){'''+create+'''}
 static CountrySearchFixture fresh(){ui=true;now=0;timers=searches=0;tasks.clear();uicallbacks.clear();workers.clear();CountrySearchFixture f=new CountrySearchFixture();f.listViewAdapter.countries.put("fixture",new ArrayList<>(List.of(new Country("Éire","Ireland","353"),new Country("Ukraine","Ukraine","380"),new Country("United States","United States","1"),new Country("Côte d'Ivoire","Ivory Coast","225"),new Country(null,null,null))));f.createAdapter();return f;}
 static void step(long time){now=time;for(Task t:new ArrayList<>(tasks)){if(!t.canceled&&t.due<=now){tasks.remove(t);t.run(timers==0);}}}
 static int pending(){int count=0;for(Task t:tasks)if(!t.canceled)count++;return count;}
 static void worker(int i){boolean old=ui;ui=false;workers.remove(i).run();ui=old;}
 static void publish(int i){uicallbacks.remove(i).run(true);}
 static void flush(){while(!workers.isEmpty())worker(0);while(!uicallbacks.isEmpty())publish(0);}
 static void results(CountrySearchAdapter a,String... n){ok(a.getItemCount()==n.length,"current result count");for(int i=0;i<n.length;i++)ok(Objects.equals(a.getItem(i).name,n[i]),"exact existing result order "+i);}
 public static void main(String[] args){
  CountrySearchFixture f=fresh();var a=f.searchListViewAdapter;a.search("uni");Task old=tasks.get(0);step(50);a.search("ukr");ok(pending()==1,"one replacement debounce");old.run(timers==0);ok(pending()==1&&workers.isEmpty(),"stale already-dispatched timer/handler cannot cancel newer or start obsolete query");step(149);ok(workers.isEmpty(),"native100ms debounce before boundary");step(150);ok(workers.size()==1,"new query begins exactly at debounce boundary");flush();results(a,"Ukraine");ok(f.listView.getAdapter()==a&&!f.listView.fast&&a.changes==1,"native search adapter update");
  f=fresh();a=f.searchListViewAdapter;for(int i=0;i<200;i++){a.search(i==199?"ire":"n"+i);step(i*0);}ok(timers==0&&pending()==1&&workers.isEmpty(),"200 keystrokes create zero Timer threads and one pending UI action");step(100);ok(searches==1,"one final local worker");flush();results(a,"Éire");
  f=fresh();a=f.searchListViewAdapter;a.search("uni");step(100);a.search("ukr");step(200);ok(workers.size()==2,"old running native queue permitted, latest scheduled");worker(1);publish(0);results(a,"Ukraine");int count=a.changes;worker(0);publish(0);results(a,"Ukraine");ok(a.changes==count,"stale old worker cannot publish over latest");
  f=fresh();a=f.searchListViewAdapter;a.search("uni");step(100);worker(0);a.search(null);f.searching=false;f.searching=true;a.search("ukr");publish(0);results(a);ok(a.changes==0,"clear/re-expand ABA blocks prior posted result");step(200);flush();results(a,"Ukraine");
  f=fresh();a=f.searchListViewAdapter;a.search("uni");Task pending=tasks.get(0);a.search(null);ok(pending()==0,"null clear cancels pending UI callback");pending.run(true);ok(workers.isEmpty(),"stale canceled runnable no work after clear");
  f=fresh();a=f.searchListViewAdapter;a.search("uni");Task closing=tasks.get(0);f.onFragmentDestroy();ok(pending()==0,"terminal destroy cancels task");closing.run(true);a.search("ukr");ok(workers.isEmpty()&&pending()==0,"retired adapter ignores callbacks and new calls");
  f=fresh();a=f.searchListViewAdapter;a.search("uni");step(100);worker(0);f.createAdapter();var next=f.searchListViewAdapter;next.search("ukr");publish(0);ok(a.changes==0&&f.listView.adapter==null,"replaced adapter cannot publish stale result");step(200);flush();results(next,"Ukraine");ok(f.listView.adapter==next,"new adapter owner active");
  f=fresh();a=f.searchListViewAdapter;String[] q={"  Ukraine  ","eire","Ireland","+38","38","states","   ","ivory"};String[][] expected={{"Ukraine"},{"Éire"},{"Éire"},{"Ukraine"},{"Ukraine"},{"United States"},{},{"Côte d'Ivoire"}};
  for(int i=0;i<q.length;i++){a.search(q[i]);step(now+100);flush();results(a,expected[i]);}
  f=fresh();a=f.searchListViewAdapter;a.search("ukr");step(100);worker(0);f.searching=false;publish(0);ok(a.changes==0,"native searching false suppresses result");
  System.out.println("PASS "+checks+" exact country search debounce/local matching/owner assertions");
 }
}
class Base {void onFragmentDestroy(){}}
'''
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'CountrySearchFixture.java';f.write_text(java);subprocess.run(['java',str(f)],check=True)
