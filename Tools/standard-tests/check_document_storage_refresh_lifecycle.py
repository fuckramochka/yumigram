#!/usr/bin/env python3
"""Actual document storage receiver and teardown with synthetic callbacks only.

No broadcasts, Android process, storage permissions, files, or user data are used.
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


a = source.index("private BroadcastReceiver receiver =")
if "private final Runnable storageRefreshRunnable =" in source:
    a = source.index("private final Runnable storageRefreshRunnable =")
b = source.index("public ChatAttachAlertDocumentLayout(", a)
receiver = source[a:b].strip()
destroy = method("public void onDestroy()")
hide = method("public void onHide()")

fixture = r"""
import java.util.*;
class DocumentStorageRefreshFixture {
    static int assertions;
    static void require(boolean condition,String detail){
        assertions++;if(!condition)throw new AssertionError(detail);
    }
    static final int GONE=8;
    static class File { final String id; File(String id){this.id=id;} }
    static class Context {
        int unregisters;
        boolean fail;
        BroadcastReceiver expected;
        void unregisterReceiver(BroadcastReceiver receiver){
            require(receiver==expected,"same native receiver");
            unregisters++;
            if(fail)throw new IllegalStateException("synthetic unregister failure");
        }
    }
    static class Intent {
        static final String ACTION_MEDIA_UNMOUNTED="unmounted";
        final String action;
        Intent(String action){this.action=action;}
        String getAction(){return action;}
    }
    static abstract class BroadcastReceiver { public abstract void onReceive(Context c,Intent i); }
    static class ApplicationLoader { static Context applicationContext=new Context(); }
    static class FileLog {
        static int errors;
        static void e(Exception e){errors++;}
    }
    static class ListView {
        final ArrayList<Runnable> pending=new ArrayList<>();
        final ArrayList<Long> delays=new ArrayList<>();
        int cancellations;
        boolean attached=true;
        void postDelayed(Runnable r,long delay){
            require(delay==1000,"native unmount delay unchanged");
            pending.add(r);delays.add(delay);
        }
        void removeCallbacks(Runnable r){
            cancellations++;
            for(int i=pending.size()-1;i>=0;i--){
                if(pending.get(i)==r){pending.remove(i);delays.remove(i);}
            }
        }
        void run(int index){Runnable r=pending.remove(index);delays.remove(index);r.run();}
    }
    static class Item { int visibility;void setVisibility(int v){visibility=v;} }
    static class ActionBarMenu {
        final ArrayList<Item> removed=new ArrayList<>();
        void removeView(Item v){removed.add(v);}
    }
    static class ActionBar {
        int closes;
        final ActionBarMenu menu=new ActionBarMenu();
        void closeSearchField(){closes++;}
        ActionBarMenu createMenu(){return menu;}
    }
    static class Parent { final ActionBar actionBar=new ActionBar(); }
    final Parent parentAlert=new Parent();
    final Item sortItem=new Item(),searchItem=new Item();
    ListView listView=new ListView();
    boolean receiverRegistered=true,storageRefreshDestroyed;
    File currentDir, lastDir;
    int rootCalls,fileCalls,buttonCalls;
    boolean failRefresh;
    void listRoots(){rootCalls++;if(failRefresh)throw new IllegalStateException("synthetic root failure");}
    boolean listFiles(File f){fileCalls++;lastDir=f;if(failRefresh)throw new IllegalStateException("synthetic file failure");return true;}
    void updateSearchButton(){buttonCalls++;}
RECEIVER
DESTROY
HIDE
    void signal(String action){receiver.onReceive(ApplicationLoader.applicationContext,new Intent(action));}
    static DocumentStorageRefreshFixture fresh(){
        DocumentStorageRefreshFixture p=new DocumentStorageRefreshFixture();
        ApplicationLoader.applicationContext=new Context();
        ApplicationLoader.applicationContext.expected=p.receiver;
        FileLog.errors=0;
        return p;
    }
    void expect(int roots,int files,int buttons,String detail){
        require(rootCalls==roots&&fileCalls==files&&buttonCalls==buttons,detail+" actual refresh counts "+rootCalls+"/"+fileCalls+"/"+buttonCalls);
    }
    public static void main(String[] args){
        var p=fresh();
        p.signal("mounted");p.expect(1,0,1,"ordinary immediate root refresh");
        p.currentDir=new File("dir");p.signal("checking");p.expect(1,1,2,"ordinary immediate directory refresh");
        require(p.lastDir==p.currentDir,"same directory object");
        p.signal(Intent.ACTION_MEDIA_UNMOUNTED);
        require(p.listView.pending.size()==1,"normal delayed refresh scheduled");
        p.expect(1,1,2,"no refresh until delay");
        // Delayed path keeps original current-directory-at-execution semantics.
        p.currentDir=null;p.listView.run(0);p.expect(2,1,3,"normal delayed refresh");
        p.signal(Intent.ACTION_MEDIA_UNMOUNTED);p.signal(Intent.ACTION_MEDIA_UNMOUNTED);
        require(p.listView.pending.size()==2,"multiple valid broadcasts retained");
        p.signal("mounted");p.expect(3,1,4,"immediate broadcast does not cancel older valid delayed refresh");
        p.listView.run(0);p.listView.run(0);p.expect(5,1,6,"both valid delayed refreshes");
        p.signal(Intent.ACTION_MEDIA_UNMOUNTED);
        // Only hidden/re-attached: ordinary layout hide must not retire the receiver.
        p.onHide();p.listView.attached=false;p.listView.attached=true;
        require(p.sortItem.visibility==GONE&&p.searchItem.visibility==GONE,"native hide behavior");
        p.listView.run(0);p.expect(6,1,7,"hidden then reattached valid refresh");
        p.failRefresh=true;p.signal("mounted");p.expect(7,1,7,"native refresh error path");require(FileLog.errors==1,"existing error logging");

        // Actual teardown occurs after a queued unmount but before delivery.
        p=fresh();p.signal(Intent.ACTION_MEDIA_UNMOUNTED);p.signal(Intent.ACTION_MEDIA_UNMOUNTED);
        List<Runnable> stale=new ArrayList<>(p.listView.pending);
        p.onDestroy();
        for(Runnable r:stale)r.run(); // adversarial dispatcher delivery after cancellation
        p.expect(0,0,0,"destroyed picker cannot refresh even with stale dispatch");
        require(p.listView.pending.isEmpty(),"destroy must cancel exact delayed callbacks");
        require(p.listView.cancellations==1,"one cancellation removes all owned refresh tasks");
        require(ApplicationLoader.applicationContext.unregisters==1&&!p.receiverRegistered,"native unregister");
        require(p.parentAlert.actionBar.closes==1&&p.parentAlert.actionBar.menu.removed.equals(List.of(p.sortItem,p.searchItem)),"native search/menu teardown unchanged");
        p.signal("mounted");p.signal(Intent.ACTION_MEDIA_UNMOUNTED);
        p.expect(0,0,0,"destroyed picker cannot refresh on new broadcast");
        require(p.listView.pending.isEmpty(),"destroyed receiver cannot queue more work");
        p.onDestroy();require(ApplicationLoader.applicationContext.unregisters==1,"repeat destroy does not unregister twice");

        // The lifecycle guard must still apply if native unregister throws.
        p=fresh();p.signal(Intent.ACTION_MEDIA_UNMOUNTED);Runnable staleFailure=p.listView.pending.get(0);
        ApplicationLoader.applicationContext.fail=true;p.onDestroy();require(FileLog.errors==1,"native unregister failure logged");
        staleFailure.run();p.signal("mounted");p.signal(Intent.ACTION_MEDIA_UNMOUNTED);
        p.expect(0,0,0,"failed unregister cannot leak refresh after destruction");
        require(p.listView.pending.isEmpty(),"failed unregister cannot post delayed refresh");
        // Constructor/teardown edge: no list yet; no cancellation NPE.
        p=fresh();p.listView=null;p.onDestroy();p.signal("mounted");p.expect(0,0,0,"no list guard after destroy");

        // Matrix of queued and immediate events, current root vs folder, both lifecycle paths.
        int scenarios=0;
        for(int queued=0;queued<=5;queued++)for(boolean folder:new boolean[]{false,true})
          for(boolean destroy:new boolean[]{false,true})for(int immediate=0;immediate<=3;immediate++){
            p=fresh();if(folder)p.currentDir=new File("folder");
            for(int j=0;j<queued;j++)p.signal(Intent.ACTION_MEDIA_UNMOUNTED);
            for(int j=0;j<immediate;j++)p.signal("mounted");
            List<Runnable> copied=new ArrayList<>(p.listView.pending);
            if(destroy){p.onDestroy();for(Runnable r:copied)r.run();}
            else while(!p.listView.pending.isEmpty())p.listView.run(0);
            int expected=immediate+(destroy?0:queued);
            p.expect(folder?0:expected,folder?expected:0,expected,"lifecycle transition matrix");
            require(p.listView.pending.isEmpty(),"all owned queued work consumed/cancelled");
            scenarios++;
          }
        System.out.println("Document storage refresh lifecycle: "+scenarios+" synthetic scenarios, "+assertions+" actual receiver/teardown assertions passed");
    }
"""
fixture = fixture.replace("RECEIVER", receiver).replace("DESTROY", destroy).replace("HIDE", hide)
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp, "DocumentStorageRefreshFixture.java")
    java.write_text(fixture + "\n}\n")
    subprocess.run(["java", str(java)], check=True)
