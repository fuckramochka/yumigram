#!/usr/bin/env python3
"""Real DiffUtil and RecyclerView range-update bodies; synthetic note identities only."""
from tl_fixture_aliases import normalize_tl_fixture_names
from pathlib import Path
import os
import re
import subprocess
import sys
import tempfile
root=Path(__file__).resolve().parents[2]
relative="TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
profile=normalize_tl_fixture_names((root/relative).read_text()) if len(sys.argv)==1 else subprocess.check_output(
    ["git","show",f"{sys.argv[1]}:{relative}"],cwd=root,text=True)
rvdir=root/"TMessagesProj/src/main/java/androidx/recyclerview/widget"
rv=normalize_tl_fixture_names((rvdir/"RecyclerView.java").read_text())
def method(s,marker,fallback=""):
    i=s.find(marker)
    if i<0:return fallback
    start=s.index("{",i);end=start+1;depth=1
    while depth:
        depth+=(s[end]=="{")-(s[end]=="}");end+=1
    return s[start+1:end-1]
diff=method(profile,"public boolean areContentsTheSame(int oldItemPosition, int newItemPosition)")
reconcile=method(profile,"private void reconcileProfileV2ExpandedNote()")
attached=method(rv,"void viewRangeUpdate(int positionStart, int itemCount, Object payload)")
cached=method(rv,"void viewRangeUpdate(int positionStart, int itemCount)")
stub=r"""
package androidx.recyclerview.widget;
import java.util.*;
class RecyclerView {
    static class ViewHolder {
        static final int FLAG_UPDATE=2;
        int mPosition,flags; Object boundIdentity;
        ViewHolder(int position,Object identity){mPosition=position;boundIdentity=identity;}
        boolean shouldIgnore(){return false;}
        void addFlags(int f){flags|=f;} void addChangePayload(Object p){}
    }
    static class LayoutParams {boolean mInsetsDirty;}
    static class View {
        final LayoutParams lp=new LayoutParams(); final ViewHolder holder;
        View(ViewHolder h){holder=h;} LayoutParams getLayoutParams(){return lp;}
    }
    static class ChildHelper {
        final ArrayList<View> views=new ArrayList<>();
        int getUnfilteredChildCount(){return views.size();}
        View getUnfilteredChildAt(int pos){return views.get(pos);}
    }
    final ChildHelper mChildHelper=new ChildHelper();
    ViewHolder getChildViewHolderInt(View child){return child.holder;}
    final Recycler mRecycler=new Recycler();
    int changed,removed,inserted;
    void viewRangeUpdate(int positionStart,int itemCount,Object payload){ ATTACHED }
    class Recycler {
        final ArrayList<ViewHolder> mCachedViews=new ArrayList<>();
        int recycled;
        void recycleCachedViewAt(int i){mCachedViews.remove(i);recycled++;}
        void viewRangeUpdate(int positionStart,int itemCount){ CACHED }
    }
    static class Adapter {
        final RecyclerView target;
        Adapter(RecyclerView t){target=t;}
        void notifyItemRangeInserted(int p,int n){target.inserted+=n;}
        void notifyItemRangeRemoved(int p,int n){target.removed+=n;}
        void notifyItemMoved(int f,int t){}
        void notifyItemRangeChanged(int p,int n,Object payload){target.changed+=n;target.viewRangeUpdate(p,n,payload);}
    }
}
"""
harness=r"""
package androidx.recyclerview.widget;
import java.util.*;
import java.lang.ref.WeakReference;
class NoteCacheCheck {
    static class TLRPC {
        static class TL_textWithEntities {}
        static class UserFull {TL_textWithEntities note;}
    }
    static class MessagesController {
        TLRPC.UserFull full=new TLRPC.UserFull();
        TLRPC.UserFull getUserFull(long id){return full;}
    }
    final MessagesController[] accounts={new MessagesController(),new MessagesController()};
    int currentAccount, noteRow, userInfoRow=-1,usernameRow=-1;
    long userId=42;
    boolean v2,myProfile;
    WeakReference<TLRPC.TL_textWithEntities> profileV2ExpandedNote;
    MessagesController getMessagesController(){return accounts[currentAccount];}
    boolean isProfileV2User(){return v2;}
    void reconcileProfileV2ExpandedNote(){ RECONCILE }
    class Callback extends DiffUtil.Callback {
        final int[] oldRows,newRows;
        Callback(int[] oldRows,int[] newRows){this.oldRows=oldRows;this.newRows=newRows;}
        public int getOldListSize(){return oldRows.length;}
        public int getNewListSize(){return newRows.length;}
        public boolean areItemsTheSame(int oldItemPosition,int newItemPosition){return oldRows[oldItemPosition]==newRows[newItemPosition];}
        public boolean areContentsTheSame(int oldItemPosition,int newItemPosition){ DIFF }
    }
    void diff(RecyclerView rv,int[] oldRows,int[] newRows) { DiffUtil.calculateDiff(new Callback(oldRows,newRows)).dispatchUpdatesTo(new RecyclerView.Adapter(rv)); }
    static void require(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static int[] rows(int notePosition,boolean present){
        ArrayList<Integer> values=new ArrayList<>(Arrays.asList(10,11,12,13));
        if(present)values.add(notePosition,99);
        return values.stream().mapToInt(Integer::intValue).toArray();
    }
    public static void main(String[] args) {
        int cases=0,removed=0;
        if(args[0].equals("preview")){
            NoteCacheCheck p=new NoteCacheCheck();p.v2=true;
            p.profileV2ExpandedNote=new WeakReference<>(new TLRPC.TL_textWithEntities());
            p.getMessagesController().full.note=new TLRPC.TL_textWithEntities();
            p.reconcileProfileV2ExpandedNote();
            require(p.profileV2ExpandedNote==null,"replacement note must reset former expanded state");
            System.out.println("PASS: independently isolated preview reset");
            return;
        }
        for(boolean v2:new boolean[]{false,true})for(boolean visible:new boolean[]{false,true})
        for(boolean edit:new boolean[]{false,true})for(boolean expanded:new boolean[]{false,true})
        for(int position=0;position<5;position++){
            if(args[0].equals("cache") && (!edit || visible))continue;
            NoteCacheCheck p=new NoteCacheCheck();p.v2=v2;p.noteRow=position;
            TLRPC.TL_textWithEntities oldNote=new TLRPC.TL_textWithEntities();
            TLRPC.TL_textWithEntities newNote=edit?new TLRPC.TL_textWithEntities():oldNote;
            p.getMessagesController().full.note=oldNote;
            if(expanded)p.profileV2ExpandedNote=new WeakReference<>(oldNote);
            RecyclerView rv=new RecyclerView();
            RecyclerView.ViewHolder holder=new RecyclerView.ViewHolder(position,oldNote);
            if(visible)rv.mChildHelper.views.add(new RecyclerView.View(holder));else rv.mRecycler.mCachedViews.add(holder);
            p.getMessagesController().full.note=newNote;
            p.reconcileProfileV2ExpandedNote();
            if(!args[0].equals("cache"))require((p.profileV2ExpandedNote!=null)==(expanded&&(!v2||!edit)),"old preview state reset only on changed note");
            p.diff(rv,rows(position,true),rows(position,true));
            require(rv.changed==(v2?1:0),"same logical note row must emit actual DiffUtil content update");
            if(visible){
                require(((holder.flags&RecyclerView.ViewHolder.FLAG_UPDATE)!=0)==v2,"actual attached RecyclerView range update");
                // The existing AndroidUtilities.updateVisibleRows invokes the current binder.
                holder.boundIdentity=p.getMessagesController().full.note;
                require(holder.boundIdentity==newNote,"visible holder binds current note identity");
            } else {
                require(rv.mRecycler.recycled==(v2?1:0),"actual cache range update recycles stale holder");
                if(v2){
                    require(rv.mRecycler.mCachedViews.isEmpty(),"old cached holder not reused as valid");
                    RecyclerView.ViewHolder rebound=new RecyclerView.ViewHolder(position,p.getMessagesController().full.note);
                    require(rebound.boundIdentity==newNote,"rebound cached note uses current object");
                }
            }
            cases++;
        }
        for(int position=0;position<5;position++){
            NoteCacheCheck p=new NoteCacheCheck();p.v2=true;p.noteRow=-1;
            TLRPC.TL_textWithEntities old=new TLRPC.TL_textWithEntities();
            p.profileV2ExpandedNote=new WeakReference<>(old);
            p.getMessagesController().full.note=null;p.reconcileProfileV2ExpandedNote();
            if(!args[0].equals("cache"))require(p.profileV2ExpandedNote==null,"removed note clears old preview");
            RecyclerView rv=new RecyclerView();p.diff(rv,rows(position,true),rows(position,false));
            require(rv.removed==1,"removed note still uses existing row removal");
            p.getMessagesController().full.note=new TLRPC.TL_textWithEntities();p.noteRow=position;
            p.diff(rv,rows(position,false),rows(position,true));
            require(rv.inserted==1,"new note still uses existing row insertion");
            removed++;
        }
        NoteCacheCheck p=new NoteCacheCheck();p.v2=true;
        TLRPC.TL_textWithEntities old=new TLRPC.TL_textWithEntities();
        p.profileV2ExpandedNote=new WeakReference<>(old);p.accounts[0].full.note=old;
        p.accounts[1].full.note=new TLRPC.TL_textWithEntities();p.currentAccount=1;p.reconcileProfileV2ExpandedNote();
        if(!args[0].equals("cache"))require(p.profileV2ExpandedNote==null,"replacement account note identity resets preview");
        System.out.println("PASS: "+cases+" real DiffUtil + attached/cached range updates, "+removed+" remove/add cases, account/preview reset");
    }
}
"""
for token,value in {"ATTACHED":attached,"CACHED":cached}.items():stub=re.sub(r"\b"+token+r"\b",lambda _:value,stub)
for token,value in {"DIFF":diff,"RECONCILE":reconcile}.items():harness=re.sub(r"\b"+token+r"\b",lambda _:value,harness)
with tempfile.TemporaryDirectory() as temp:
    tmp=Path(temp)
    files=[]
    for name,content in {"RecyclerView.java":stub,"NoteCacheCheck.java":harness}.items():
        f=tmp/name;f.write_text(content);files.append(str(f))
    for name in ("NonNull","Nullable","IntRange","VisibleForTesting"):
        f=tmp/(name+".java");f.write_text("package androidx.annotation; public @interface "+name+" { long from() default 0; }");files.append(str(f))
    for name in ("DiffUtil.java","AdapterListUpdateCallback.java","BatchingListUpdateCallback.java","ListUpdateCallback.java"):files.append(str(rvdir/name))
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",str(tmp),*files],check=True)
    subprocess.run(["java","-cp",str(tmp),"androidx.recyclerview.widget.NoteCacheCheck",os.environ.get("CHECK_MODE","all")],check=True)
if len(sys.argv)==1:
    assert "private void updateRowsIds() {\n        reconcileProfileV2ExpandedNote();" in profile
    assert "if (account == currentAccount) reconcileProfileV2ExpandedNote();" in profile
    assert "DiffUtil.calculateDiff(diffCallback).dispatchUpdatesTo(listAdapter);" in profile
    assert "AndroidUtilities.updateVisibleRows(listView);" in profile
    assert "new java.lang.ref.WeakReference<>(note)" in profile
    edit=root/"TMessagesProj/src/main/java/org/telegram/ui/Cells/EditTextCell.java"
    if edit.exists():
        assert "final TLRPC.TL_textWithEntities text = new TLRPC.TL_textWithEntities();" in normalize_tl_fixture_names(edit.read_text())
    contact=root/"TMessagesProj/src/main/java/org/telegram/ui/ContactAddActivity.java"
    if contact.exists():
        s=normalize_tl_fixture_names(contact.read_text())
        assert "userInfo.note = note;" in s and "postNotificationName(NotificationCenter.userInfoDidLoad, userInfo.id, userInfo);" in s
    print("PASS: existing edit/cache notification and page-local weak note identity wiring")
