#!/usr/bin/env python3
"""Actual PhotoPicker text/teardown and result-token admission with fake queues.

The network response content parser/provider is unchanged; the fixture executes
the exact admission prefix and uses synthetic results after acceptance. No actual
history, media, network, files or Android process is accessed.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/PhotoPickerActivity.java").read_text()


def method(sig):
    a = source.index(sig)
    b = source.index("{", a) + 1
    d = 1
    while d:
        d += (source[b] == "{") - (source[b] == "}")
        b += 1
    return source[a:b]


text_change = method("public void onTextChanged(EditText editText)")
destroy = method("public void onFragmentDestroy()")
process = method("private void processSearch(EditText editText)")
search_images = method("private void searchImages(boolean gif, final String query, final String offset, boolean searchUser)")
search_prefix = search_images[search_images.index("{")+1:search_images.index("TLObject object =")]
scroll = method("public void onScrolled(RecyclerView recyclerView, int dx, int dy)")
submit = method("public void onSearchPressed(EditText editText)")
resolver = method("private void searchBotUser(boolean gif)")
active_query = method("private boolean isCurrentImageSearch(String query)") if "private boolean isCurrentImageSearch(" in source else "private boolean isCurrentImageSearch(String query){return true;}"


a = source.index("final int token = ++lastSearchToken;", source.index("private void searchImages("))
b = source.index("int addedCount = 0;", a)
admission = source[a:b]
# Response parsing/provider construction and resolver account-cache writes stay unchanged.
# Assert a whole-file inverse if supplied the exact prior source.
if len(sys.argv) > 2:
    baseline = (Path(sys.argv[2]) / "TMessagesProj/src/main/java/org/telegram/ui/PhotoPickerActivity.java").read_text()
    restored = source.replace(
        "    private boolean searchResultsDestroyed;\n    private boolean imageSearchDebouncing;\n", "", 1
    ).replace(
        "        // A response may already be posted to the UI even after request cancellation.\n        searchResultsDestroyed = true;\n        lastSearchToken++;\n", "", 1
    ).replace(
        "                    // Retire results for the previous text now, before the next search debounce.\n                    lastSearchToken++;\n                    imageSearchDebouncing = editText.getText().length() != 0;\n                    if (!imageSearchDebouncing) {", "                    if (editText.getText().length() == 0) {", 1
    ).replace(
        "if (!imageSearchEndReached && isCurrentImageSearch(lastSearchString)) {", "if (!imageSearchEndReached) {", 1
    ).replace(
        active_query + "\n\n    ", "", 1
    ).replace(
        "        imageSearchDebouncing = false;\n        String text", "        String text", 1
    ).replace(
        """                    if (isCurrentImageSearch(str)) {
                        searchImages(gif, str, "", false);
                    }""", """                    searchImages(gif, str, "", false);""", 1
    ).replace(
        "if (searchResultsDestroyed || editText.getText().length() == 0) {", "if (editText.getText().length() == 0) {", 1
    ).replace(
        "    private void searchImages(boolean gif, final String query, final String offset, boolean searchUser) {\n        if (searchResultsDestroyed) {\n            return;\n        }", "    private void searchImages(boolean gif, final String query, final String offset, boolean searchUser) {", 1
    ).replace(
        """            if (searchResultsDestroyed || token != lastSearchToken) {
                return;
            }
            addToRecentSearches(query);""",
        """            addToRecentSearches(query);
            if (token != lastSearchToken) {
                return;
            }""", 1
    )
    assert restored == baseline, "unrelated provider/response/history code changed"

fixture = r"""
import java.util.*;
class FixtureBase {
    int destroyedCalls;
    public void onFragmentDestroy(){destroyedCalls++;}
}
class PickerSearchTokenFixture extends FixtureBase {
    static int assertions;
    static void require(boolean condition,String detail){
        assertions++;if(!condition)throw new AssertionError(detail);
    }
    static class EditText {
        String text="";
        CharSequence getText(){return text;}
    }
    static class TextUtils {
        static boolean isEmpty(CharSequence s){return s==null||s.length()==0;}
        static boolean equals(CharSequence a,CharSequence b){return a==null?b==null:b!=null&&a.toString().contentEquals(b);}
    }
    static class SearchItem {
        EditText field;
        SearchItem(EditText field){this.field=field;}
        EditText getSearchField(){return field;}
    }
    static class RecyclerView {static final int NO_POSITION=-1;}
    static class LayoutManager {
        int first=0,last=3,count=4;
        int findFirstVisibleItemPosition(){return first;}
        int findLastVisibleItemPosition(){return last;}
        int getItemCount(){return count;}
    }
    static class R {static class string {static final int NoRecentSearches=1,NoResultFoundFor=2;}}
    static class LocaleController {static String getString(int id){return "No recent searches";}static String formatString(String name,int id,String query){return name+query;}}
    static class Label {String text;void setText(String text){this.text=text;}}
    static class EmptyView {
        final Label title=new Label();int progressCalls;
        void showProgress(boolean show){progressCalls++;}
    }
    static class CommentView {int destroys;void onDestroy(){destroys++;}}
    static class NotificationCenter {
        static final int closeChats=1;
        static final NotificationCenter instance=new NotificationCenter();
        int removes;
        static NotificationCenter getInstance(int account){return instance;}
        void removeObserver(Object owner,int id){require(id==closeChats,"native observer");removes++;}
    }
    static class AndroidUtilities {
        static final ArrayList<Runnable> ui=new ArrayList<>(),delayed=new ArrayList<>();
        static void runOnUIThread(Runnable r){ui.add(r);}
        static void runOnUIThread(Runnable r,long delay){require(delay==1200,"native debounce duration");delayed.add(r);}
        static void cancelRunOnUIThread(Runnable r){delayed.remove(r);ui.remove(r);}
    }
    static class Response {final String synthetic;Response(String s){synthetic=s;}}
    interface Callback {void done(Object response,Object error);}
    static class TLRPC {
        static class TL_contacts_resolveUsername {String username;}
        static class TL_contacts_resolvedPeer {Object users=new Object(),chats=new Object();}
    }
    static boolean botResolved=true;
    static class MessagesController {
        static final MessagesController instance=new MessagesController();
        String gifSearchBot="gif",imageSearchBot="images";
        int users,chats;
        static MessagesController getInstance(int account){return instance;}
        void putUsers(Object users,boolean cache){this.users++;botResolved=true;}
        void putChats(Object chats,boolean cache){this.chats++;}
    }
    static class MessagesStorage {
        static final MessagesStorage instance=new MessagesStorage();
        int writes;
        static MessagesStorage getInstance(int account){return instance;}
        void putUsersAndChats(Object users,Object chats,boolean a,boolean b){writes++;}
    }
    static class ConnectionsManager {
        static final ConnectionsManager instance=new ConnectionsManager();
        int next,cancels;
        final Map<Integer,Callback> callbacks=new HashMap<>();
        static ConnectionsManager getInstance(int account){return instance;}
        int sendRequest(Object req,Callback callback){callbacks.put(++next,callback);return next;}
        void cancelRequest(int id,boolean notify){require(id>0&&notify,"native cancel");cancels++;}
        void complete(int id,String synthetic){Callback c=callbacks.get(id);require(c!=null,"known synthetic request");c.done(synthetic==null?null:new Response(synthetic),synthetic==null?new Object():null);}
        void resolve(int id){Callback c=callbacks.get(id);require(c!=null,"known synthetic resolver");c.done(new TLRPC.TL_contacts_resolvedPeer(),null);}
    }

    int currentAccount=0,lastSearchToken,imageReqId,type=0;
    boolean searchResultsDestroyed,imageSearchDebouncing,searchingUser;
    boolean imageSearchEndReached=true,searching;
    String lastSearchString,lastSearchImageString,nextImagesSearchOffset="next";
    Object selectedAlbum;
    final LayoutManager layoutManager=new LayoutManager();
    final ArrayList<String> searchResult=new ArrayList<>(),history=new ArrayList<>();
    final HashMap<String,String> searchResultKeys=new HashMap<>();
    final EmptyView emptyView=new EmptyView();
    final CommentView commentTextView=new CommentView();
    final EditText editText=new EditText();
    SearchItem searchItem=new SearchItem(editText);
    int interfaceUpdates,acceptedResponses;
    void addToRecentSearches(String query){history.add(query);} // synthetic record of the actual admitted history call
    void updateSearchInterface(){interfaceUpdates++;}
    final Runnable updateSearch=()->processSearch(editText);
PROCESS
ACTIVE_QUERY
SCROLL
SUBMIT
RESOLVER
    // Exact production request-entry/cancellation/pending-query prefix, fake provider only.
    void searchImages(boolean gif,String query,String offset,boolean searchUser){
SEARCH_PREFIX
        if(!botResolved){
            if(searchUser)searchBotUser(gif);
            return;
        }
        issueForFixture(query);
    }
    // Synthetic-only forced request, to test a post-teardown matching token too.
    void issueForFixture(String query){
        Object req=new Object();
ADMISSION
            // Stub only the unchanged result parsing after the exact token guard.
            acceptedResponses++;
            if(response!=null){String row=((Response)response).synthetic;searchResult.add(row);searchResultKeys.put(row,row);}
            searching=false;
        }));
    }
TEXT_CHANGE
DESTROY
    static PickerSearchTokenFixture fresh(){
        var p=new PickerSearchTokenFixture();
        AndroidUtilities.ui.clear();AndroidUtilities.delayed.clear();
        ConnectionsManager.instance.callbacks.clear();ConnectionsManager.instance.next=0;ConnectionsManager.instance.cancels=0;
        NotificationCenter.instance.removes=0;
        MessagesController.instance.users=MessagesController.instance.chats=MessagesStorage.instance.writes=0;botResolved=true;
        return p;
    }
    void type(String s){editText.text=s;onTextChanged(editText);}
    void debounce(){AndroidUtilities.delayed.remove(0).run();}
    void complete(int id,String result){ConnectionsManager.instance.complete(id,result);}
    static void deliver(int i){AndroidUtilities.ui.remove(i).run();}
    void stale(int index,String detail){
        int accepted=acceptedResponses,historyCount=history.size();
        List<String> rows=new ArrayList<>(searchResult);
        Map<String,String> keys=new HashMap<>(searchResultKeys);
        deliver(index);
        require(acceptedResponses==accepted,detail+" stale response must not be accepted");
        require(history.size()==historyCount,detail+" stale response must not write recent history");
        require(searchResult.equals(rows)&&searchResultKeys.equals(keys),detail+" stale response must not replace local rows");
    }
    void scroll(){onScrolled(new RecyclerView(),0,1);}
    void pageAvailable(){searching=false;imageSearchEndReached=false;}
    static void resolverCache(String detail){
        require(MessagesController.instance.users==1&&MessagesController.instance.chats==1&&MessagesStorage.instance.writes==1,detail+" native account cache writes preserved");
    }
    static void paginationAndResolver(){
        // Actual onScrolled: no stale query can mint a new response token during debounce (including ABA).
        var p=fresh();p.type("A");p.debounce();int old=p.imageReqId;p.complete(old,"A1");deliver(0);p.pageAvailable();
        p.scroll();require(ConnectionsManager.instance.next==2,"active A pagination unchanged");p.complete(p.imageReqId,"A2");deliver(0);p.pageAvailable();
        p.type("B");p.scroll();require(ConnectionsManager.instance.next==2,"stale A pagination cannot mint token during B debounce");
        p.type("A");p.scroll();require(ConnectionsManager.instance.next==2,"ABA pending debounce cannot mint old A page");
        p.onSearchPressed(p.editText);require(ConnectionsManager.instance.next==3&&!p.imageSearchDebouncing,"keyboard submit now processes active A");
        p.complete(p.imageReqId,"A-new");deliver(0);p.pageAvailable();p.scroll();require(ConnectionsManager.instance.next==4,"valid submitted A pagination");
        p.type("");p.scroll();require(ConnectionsManager.instance.next==4,"clear cannot dispatch old page");
        p=fresh();p.type("A");p.debounce();p.complete(p.imageReqId,"A1");deliver(0);p.pageAvailable();p.searchItem=null;p.scroll();
        require(ConnectionsManager.instance.next==1,"null search field pagination conservative");

        // Actual resolver callback: preserve account cache, then only dispatch current processed text.
        p=fresh();botResolved=false;p.type("A");p.debounce();int resolverId=ConnectionsManager.instance.next;require(resolverId==1,"native unresolved A resolver request");
        p.type("B");ConnectionsManager.instance.resolve(resolverId);deliver(0);resolverCache("stale A resolver");
        require(ConnectionsManager.instance.next==1&&p.lastSearchImageString==null,"stale resolver A before B debounce cannot dispatch");
        p.debounce();require(ConnectionsManager.instance.next==2&&"B".equals(p.lastSearchImageString),"B debounce uses cached bot normally");
        p.complete(p.imageReqId,"B-result");deliver(0);require(p.history.equals(List.of("B")),"only B accepted");
        // B actually processed while original resolver is pending: latest B continuation is valid.
        p=fresh();botResolved=false;p.type("A");p.debounce();resolverId=ConnectionsManager.instance.next;
        p.type("B");p.debounce();require(ConnectionsManager.instance.next==1&&"B".equals(p.lastSearchImageString),"pending resolver reused for latest B");
        ConnectionsManager.instance.resolve(resolverId);deliver(0);resolverCache("latest B resolver");
        require(ConnectionsManager.instance.next==2&&"B".equals(p.lastSearchImageString),"valid B continuation dispatched");
        p.complete(p.imageReqId,"B-result");deliver(0);require(p.history.equals(List.of("B")),"valid B results");
        // Same text ABA filter: matching raw text is insufficient while debounce is pending.
        p=fresh();botResolved=false;p.type("A");p.debounce();resolverId=ConnectionsManager.instance.next;p.type("B");p.type("A");
        ConnectionsManager.instance.resolve(resolverId);deliver(0);resolverCache("ABA resolver");
        require(ConnectionsManager.instance.next==1,"ABA pending old A continuation rejected");
        p.debounce();require(ConnectionsManager.instance.next==2&&"A".equals(p.lastSearchImageString),"new A dispatched after actual debounce");
        // Valid same-query resolution remains unchanged, including exact case/whitespace query.
        p=fresh();botResolved=false;p.type(" A ");p.debounce();resolverId=ConnectionsManager.instance.next;
        ConnectionsManager.instance.resolve(resolverId);deliver(0);resolverCache("same raw query");
        require(ConnectionsManager.instance.next==2&&" A ".equals(p.lastSearchImageString),"native exact raw query continuation");
        // Clearing or terminal destruction must not turn resolver result into new request.
        p=fresh();botResolved=false;p.type("A");p.debounce();resolverId=ConnectionsManager.instance.next;p.type("");
        ConnectionsManager.instance.resolve(resolverId);deliver(0);resolverCache("clear resolver");
        require(ConnectionsManager.instance.next==1&&p.history.isEmpty()&&p.lastSearchImageString==null,"clear blocks resolver continuation");
        p=fresh();botResolved=false;p.type("A");p.debounce();resolverId=ConnectionsManager.instance.next;p.onFragmentDestroy();
        ConnectionsManager.instance.resolve(resolverId);deliver(0);resolverCache("terminal resolver");
        require(ConnectionsManager.instance.next==1&&p.history.isEmpty(),"terminal suppresses continuation");
        p=fresh();botResolved=false;p.type("A");p.debounce();resolverId=ConnectionsManager.instance.next;p.searchItem.field=null;
        ConnectionsManager.instance.resolve(resolverId);deliver(0);resolverCache("null field resolver");
        require(ConnectionsManager.instance.next==1,"null field conservative");
    }
    public static void main(String[]args){
        // Response posted before clear must be rejected even if native cancel cannot retract it.
        var p=fresh();p.searchImages(false,"old","",true);int old=p.imageReqId;p.complete(old,"old-row");
        p.type("");require(p.imageReqId==0&&p.searchResult.isEmpty()&&!p.searching,"native clear state");
        p.stale(0,"already-posted after clear");
        require(ConnectionsManager.instance.cancels==1&&p.interfaceUpdates==1&&p.emptyView.progressCalls==1,"native clear cancel/interface behavior");
        // A result must not be admitted during the 1200ms debounce for changed text.
        p=fresh();p.searchImages(false,"A","",true);old=p.imageReqId;p.complete(old,"A-old");
        p.type("B");require(AndroidUtilities.delayed.size()==1,"native B debounce");
        p.stale(0,"A during B debounce");p.debounce();int latest=p.imageReqId;
        p.complete(latest,"B-new");deliver(0);
        require(p.history.equals(List.of("B"))&&p.searchResult.equals(List.of("B-new"))&&p.acceptedResponses==1,"latest B valid result/history");
        // ABA exact same text: old request's token must not survive the two edits.
        p=fresh();p.searchImages(false,"A","",true);old=p.imageReqId;p.complete(old,"A-old");
        p.type("B");p.type("A");require(AndroidUtilities.delayed.size()==1,"native debounce cancels B");
        p.debounce();latest=p.imageReqId;p.complete(latest,"A-new");
        deliver(1);p.stale(0,"old A after newest A");
        require(p.history.equals(List.of("A"))&&p.searchResult.equals(List.of("A-new")),"latest ABA history/results");
        // Accepted valid failure retains native history behavior, stale errors do not.
        p=fresh();p.searchImages(false,"valid-error","",true);p.complete(p.imageReqId,null);deliver(0);
        require(p.history.equals(List.of("valid-error"))&&p.acceptedResponses==1&&p.searchResult.isEmpty(),"native valid error still writes history");
        p.searchImages(false,"old-error","",true);old=p.imageReqId;p.complete(old,null);p.type("new");
        p.stale(0,"stale error");
        // Active same-query pagination still accepts each newly requested token.
        p=fresh();p.searchImages(false,"page","",true);int first=p.imageReqId;p.complete(first,"page1");deliver(0);
        p.searchImages(false,"page","",true);int second=p.imageReqId;p.complete(second,"page2");deliver(0);
        require(p.searchResult.equals(List.of("page1","page2"))&&p.history.equals(List.of("page","page"))&&p.acceptedResponses==2,"native latest pagination admits both pages");
        p.complete(first,"duplicate-old");p.stale(0,"previous page duplicate response");
        // Clearing while a debounce is pending retains original processSearch empty guard.
        p=fresh();p.type("queued");p.type("");p.debounce();
        require(ConnectionsManager.instance.next==0,"cleared text debounce does not create request");
        // Native final teardown preserves cancellation/observer/view lifecycle, but rejects queued result.
        p=fresh();p.searchImages(false,"destroy","",true);old=p.imageReqId;p.complete(old,"row");
        p.onFragmentDestroy();require(p.destroyedCalls==1&&p.commentTextView.destroys==1&&NotificationCenter.instance.removes==1&&ConnectionsManager.instance.cancels==1,"native teardown unchanged");
        p.stale(0,"posted result after destroy");
        // A matching newer token cannot publish after terminal teardown, even if forced.
        p.issueForFixture("forced");old=p.imageReqId;p.complete(old,"forced-row");p.stale(0,"matching token after destroy");
        // Existing delayed listener and unresolved-bot continuation entry must not issue a new request.
        p=fresh();p.type("debounced");require(AndroidUtilities.delayed.size()==1,"queued native listener");
        p.onFragmentDestroy();p.debounce();require(ConnectionsManager.instance.next==0,"destroyed fragment delayed processSearch blocked");
        p.searchImages(false,"resolver-continuation","",false);
        require(ConnectionsManager.instance.next==0,"destroyed owner cannot start unresolved-bot continuation");
        paginationAndResolver();
        System.out.println("Picker search result token: "+assertions+" actual text/teardown/admission/pagination/resolver assertions passed");
    }
"""
fixture = fixture.replace("ADMISSION",admission).replace("TEXT_CHANGE",text_change).replace("DESTROY",destroy).replace("PROCESS",process).replace("ACTIVE_QUERY",active_query).replace("SCROLL",scroll).replace("SUBMIT",submit).replace("RESOLVER",resolver).replace("SEARCH_PREFIX",search_prefix)
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp,"PickerSearchTokenFixture.java")
    java.write_text(fixture + "\n}\n")
    # Source launcher invokes the first class, so compile explicitly and call fixture.
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(java)],check=True)
    subprocess.run(["java","-cp",tmp,"PickerSearchTokenFixture"],check=True)
