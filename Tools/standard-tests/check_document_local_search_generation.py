#!/usr/bin/env python3
"""Exercise actual document local-search scheduling and completion, with synthetic metadata.

No real files, remote requests, personal data or Android process are used.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertDocumentLayout.java").read_text()


def method(sig):
    a = source.index(sig)
    b = source.index("{", a) + 1
    d = 1
    while d:
        d += (source[b] == "{") - (source[b] == "}")
        b += 1
    return source[a:b]


actual = "\n".join(method(sig) for sig in (
    "public void search(final String query, boolean reset)",
    "private void updateSearchResults(final ArrayList<ListItem> result,"
))
# Native collapse clears the local search via the same entry point.
assert "searchAdapter.search(null, true);" in method("public void onSearchCollapse()")
assert "searchAdapter.search(searchItem.getSearchField().getText().toString(), false);" in method("public void onSearchFilterCleared(")

fixture = r"""
import java.util.*;
class DocumentLocalSearchFixture {
    static int checks;
    static void require(boolean condition,String detail){
        checks++;if(!condition)throw new AssertionError(detail);
    }
    static class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}
    static class LocaleController {
        static LocaleController getInstance(){return new LocaleController();}
        String getTranslitString(String s){return s.replace("é","e");}
    }
    static class File {
        final boolean dir;
        File(boolean d){dir=d;}
        boolean isDirectory(){return dir;}
    }
    static class ListItem {
        final String title;
        final File file;
        ListItem(String title,File file){this.title=title;this.file=file;}
    }
    static class ListAdapter {
        final ArrayList<ListItem> items=new ArrayList<>(),recentItems=new ArrayList<>();
        final ArrayList<Object> history=new ArrayList<>();
    }
    static class ListView {
        Object adapter;
        int switches;
        Object getAdapter(){return adapter;}
        void setAdapter(Object a){adapter=a;switches++;}
    }
    static class AndroidUtilities {
        static final ArrayList<Runnable> delayed=new ArrayList<>(),ui=new ArrayList<>();
        static void cancelRunOnUIThread(Runnable r){delayed.remove(r);ui.remove(r);}
        static void runOnUIThread(Runnable r,long delay){require(delay==300,"native local delay");delayed.add(r);}
        static void runOnUIThread(Runnable r){ui.add(r);}
    }
    static class Utilities {
        static final Queue searchQueue=new Queue();
        static class Queue {
            final ArrayList<Runnable> work=new ArrayList<>();
            void postRunnable(Runnable r){work.add(r);}
        }
    }
    static class TLRPC {
        static class User{long id;User(long id){this.id=id;}}
        static class Chat{long id;Chat(long id){this.id=id;}}
    }
    static class FiltersView {
        static final int FILTER_TYPE_CHAT=1,FILTER_TYPE_DATE=2;
        static class DateData{long minDate,maxDate;}
        static class MediaFilterData{
            int filterType;Object chat;DateData dateData;
        }
        static final MediaFilterData[] filters={null,null,new MediaFilterData()};
    }
    final ListAdapter listAdapter=new ListAdapter();
    final ListView listView=new ListView();
    final DocumentLocalSearchFixture searchAdapter=this;
    final ArrayList<FiltersView.MediaFilterData> currentSearchFilters=new ArrayList<>();
    ArrayList<ListItem> searchResult=new ArrayList<>();
    Runnable localSearchRunnable;
    long localSearchGeneration;
    boolean searching=true,canSelectOnlyImageFiles;
    int notifications,globalCalls;
    long remoteDialog,remoteMin,remoteMax;
    Object remoteFilter;
    String remoteQuery;
    boolean remoteReset;
    void notifyDataSetChanged(){notifications++;}
    void searchGlobal(long dialog,long min,long max,FiltersView.MediaFilterData filter,String query,boolean reset){
        globalCalls++;remoteDialog=dialog;remoteMin=min;remoteMax=max;remoteFilter=filter;remoteQuery=query;remoteReset=reset;
    }
    static void delayed(int i){AndroidUtilities.delayed.remove(i).run();}
    static void worker(int i){Utilities.searchQueue.work.remove(i).run();}
    static void deliver(int i){AndroidUtilities.ui.remove(i).run();}
    void reset(){
        AndroidUtilities.delayed.clear();AndroidUtilities.ui.clear();Utilities.searchQueue.work.clear();
        listAdapter.items.clear();listAdapter.recentItems.clear();listAdapter.history.clear();currentSearchFilters.clear();
        listView.adapter=listAdapter;listView.switches=0;
        searchResult=new ArrayList<>();notifications=globalCalls=0;searching=true;
        canSelectOnlyImageFiles=false;
    }
    static ListItem file(String title){return new ListItem(title,new File(false));}
    void expect(String detail,ListItem... items){
        require(searchResult.size()==items.length,detail+" result count "+searchResult.size());
        for(int i=0;i<items.length;i++)require(searchResult.get(i)==items[i],detail+" identity/order "+i);
    }
    void stale(int uiIndex,String detail){
        int notificationsBefore=notifications, switchesBefore=listView.switches;
        Object adapterBefore=listView.adapter,resultBefore=searchResult;
        deliver(uiIndex);
        require(notifications==notificationsBefore,detail+" stale must not notify");
        require(listView.switches==switchesBefore&&listView.adapter==adapterBefore,detail+" stale must not switch adapter");
        require(searchResult==resultBefore,detail+" stale must not replace rows");
    }
    void runQuery(String q){search(q,false);delayed(0);worker(0);}
    public static void main(String[] args){
        var p=new DocumentLocalSearchFixture();
        ListItem a=file("Alpha"),b=file("Beta"),c=file("Alpha new"),d=file("delta"),e=file("eclair");
        var skipDir=new ListItem("Alpha folder",new File(true));
        var skipNull=new ListItem("Alpha header",null);
        p.reset();p.listAdapter.items.addAll(List.of(a,b,skipDir,skipNull));
        // A worker completes, user types B before A's UI callback.
        p.runQuery("alpha");p.search("beta",false);
        p.stale(0,"A before B worker");
        require(p.listView.adapter==p.listAdapter,"old query cannot open search adapter");
        delayed(0);worker(0);deliver(0);p.expect("valid B",b);
        require(p.listView.adapter==p.searchAdapter&&p.notifications==1,"latest callback opens adapter once");
        require(p.globalCalls==2&&"beta".equals(p.remoteQuery),"global search calls unchanged");

        // Reverse worker and UI delivery, so B publishes before A.
        p.reset();p.listAdapter.items.addAll(List.of(a,b));
        p.search("alpha",false);delayed(0);p.search("beta",false);delayed(0);
        worker(1);worker(0);deliver(0);p.expect("newer B before older A",b);p.stale(0,"older A after B");
        // ABA query equality cannot admit an old snapshot.
        p.reset();p.listAdapter.items.add(a);p.runQuery("alpha");
        p.search("beta",false);delayed(0);
        p.listAdapter.items.clear();p.listAdapter.items.add(c);p.search("alpha",false);delayed(0);
        worker(1);worker(0); // latest alpha worker then beta worker
        p.stale(0,"old alpha even though current query text alpha");
        deliver(0);p.expect("latest alpha snapshot",c);p.stale(0,"middle beta after alpha");
        // Collapse/clear: root adapter and empty result must not be repopulated.
        p.reset();p.listAdapter.items.add(a);p.runQuery("alpha");p.searching=false;p.search(null,true);
        require(p.listView.adapter==p.listAdapter&&p.searchResult.isEmpty(),"native clear restores list");
        p.stale(0,"collapse then old result");require(p.globalCalls==2&&p.remoteQuery==null&&p.remoteReset,"native global reset unchanged");
        // Search temporarily inactive without a new request should not admit queued local rows.
        p.reset();p.listAdapter.items.add(a);p.runQuery("alpha");p.searching=false;
        p.stale(0,"inactive search callback");
        // Still-active resumed search keeps valid latest result.
        p.reset();p.listAdapter.items.add(a);p.runQuery("alpha");deliver(0);p.expect("active latest",a);
        // Filter-only changes with identical query text invalidate local unfiltered rows.
        p.reset();p.listAdapter.items.add(a);p.runQuery("alpha");
        var chat=new FiltersView.MediaFilterData();chat.filterType=FiltersView.FILTER_TYPE_CHAT;chat.chat=new TLRPC.Chat(42);
        var date=new FiltersView.MediaFilterData();date.filterType=FiltersView.FILTER_TYPE_DATE;date.dateData=new FiltersView.DateData();date.dateData.minDate=11;date.dateData.maxDate=22;
        p.currentSearchFilters.add(chat);p.currentSearchFilters.add(date);p.search("alpha",false);delayed(0);worker(0);
        p.stale(0,"older unfiltered local query");deliver(0);p.expect("latest filtered search intentionally has no local files");
        require(p.remoteDialog==-42&&p.remoteMin==11&&p.remoteMax==22&&p.remoteFilter==FiltersView.filters[2],"native remote filters unchanged");
        p.currentSearchFilters.clear();p.runQuery("alpha");deliver(0);p.expect("filter clear latest local",a);
        // Debounced pre-worker cancellation still works.
        p.reset();p.listAdapter.items.addAll(List.of(a,b));p.search("alpha",false);p.search("beta",false);
        require(AndroidUtilities.delayed.size()==1&&Utilities.searchQueue.work.isEmpty(),"old native debounce cancellation");
        delayed(0);worker(0);deliver(0);p.expect("debounced B",b);
        // Matching still respects recent-root vs in-folder, transliteration, whitespace and excluded rows.
        p.reset();p.listAdapter.items.addAll(List.of(e,skipDir,skipNull,d));p.listAdapter.recentItems.add(a);
        p.runQuery(" ALPHA ");deliver(0);p.expect("root recent",a);
        p.runQuery("ÉCLAIR");deliver(0);p.expect("transliteration",e);
        p.listAdapter.history.add(new Object());int oldRemote=p.globalCalls;
        p.runQuery("alpha");deliver(0);p.expect("inside folder excludes recent");
        require(p.globalCalls==oldRemote,"remote not invoked inside folder");
        p.runQuery("   ");deliver(0);p.expect("whitespace empty");
        p.listAdapter.history.clear();p.canSelectOnlyImageFiles=true;oldRemote=p.globalCalls;
        p.runQuery("delta");deliver(0);p.expect("image-only local result",d);
        require(p.globalCalls==oldRemote,"image-only remote guard unchanged");
        System.out.println("Document local search generation: "+checks+" actual callback/queue assertions passed");
    }
"""
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp, "DocumentLocalSearchFixture.java")
    java.write_text(fixture + actual + "\n}\n")
    subprocess.run(["java", str(java)], check=True)
