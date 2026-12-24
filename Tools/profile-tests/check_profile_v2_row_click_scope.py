#!/usr/bin/env python3
"""Retained V2 ProfileActivity row-click ownership and delayed-click cancellation."""
from pathlib import Path
import os
import re
import subprocess
import sys
import tempfile

root=Path(__file__).resolve().parents[2]
relative="TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
profile=(root/relative).read_text() if len(sys.argv)==1 else subprocess.check_output(
    ["git","show",f"{sys.argv[1]}:{relative}"],cwd=root,text=True)
def method(s,marker,fallback):
    offset=s.find(marker)
    if offset<0:return fallback
    start=s.index("{",offset);end=start+1;depth=1
    while depth:
        depth+=(s[end]=="{")-(s[end]=="}");end+=1
    return s[start+1:end-1]
guard=method(profile,"private boolean isProfileRowClickValid(","return true;")
cancel=method(profile,"private void cancelProfileV2PendingRowClick()","")
observer=profile.split("new ProfileV2RowMeasurementObserver(() -> {",1)[1].split("});",1)[0]
harness=r"""
class RowClickScopeCheck {
    class UserConfig {
        long owner;
        long getClientUserId(){return owner;}
    }
    UserConfig[] users={new UserConfig(),new UserConfig()};
    int currentAccount=0,rowCount=12;
    boolean v2=true;
    long dialog=42;
    class View {
        RecyclerListView parent;
        int adapterPosition=3;
        RecyclerListView getParent(){return parent;}
    }
    class RecyclerListView {
        ListAdapter adapter;
        boolean attached=true,pendingClick=true;
        int cancels;
        ListAdapter getAdapter(){return adapter;}
        boolean isAttachedToWindow(){return attached;}
        int getChildAdapterPosition(View view){return view.adapterPosition;}
        void cancelClickRunnables(boolean uncheck){pendingClick=false;cancels++;}
    }
    static class ProfileV2RowMeasurementObserver {
        final Runnable callback;
        ProfileV2RowMeasurementObserver(Runnable callback){this.callback=callback;}
        void onChanged(){callback.run();}
    }
    class ListAdapter {
        final ProfileV2RowMeasurementObserver profileV2MeasurementObserver = new ProfileV2RowMeasurementObserver(() -> { OBSERVER });
    }
    RecyclerListView listView=new RecyclerListView();
    ListAdapter listAdapter=new ListAdapter();
    int invalidations;
    boolean isProfileV2User(){return v2;}
    UserConfig getUserConfig(){return users[currentAccount];}
    long getDialogId(){return dialog;}
    void invalidateProfileV2RowMeasurements(){invalidations++;}
    void cancelProfileV2PendingRowClick(){ CANCEL }
    boolean isProfileRowClickValid(boolean wasV2,RecyclerListView source,ListAdapter adapter,int account,long owner,long dialog,View view,int position){ GUARD }
    static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] ignored){
        int clicks=0, notifications=0;
        for(boolean wasV2:new boolean[]{false,true}) for(boolean nowV2:new boolean[]{false,true})
        for(boolean sameList:new boolean[]{false,true}) for(boolean sameAdapter:new boolean[]{false,true})
        for(boolean attached:new boolean[]{false,true}) for(boolean accountSame:new boolean[]{false,true})
        for(boolean ownerSame:new boolean[]{false,true}) for(boolean dialogSame:new boolean[]{false,true})
        for(boolean parentSame:new boolean[]{false,true}) for(int actualPosition:new int[]{-1,3,4})
        for(boolean inRange:new boolean[]{false,true}){
            RowClickScopeCheck p=new RowClickScopeCheck();p.v2=nowV2;p.users[0].owner=100;p.users[1].owner=200;
            RecyclerListView source=p.listView;ListAdapter adapter=p.listAdapter;source.adapter=adapter;
            View view=p.new View();view.parent=source;source.attached=attached;
            if(!sameList)p.listView=p.new RecyclerListView();
            if(!sameAdapter){p.listAdapter=p.new ListAdapter();p.listView.adapter=p.listAdapter;}
            if(!accountSame)p.currentAccount=1;
            p.users[p.currentAccount].owner=ownerSame?100:300;
            if(!dialogSame)p.dialog=99;
            if(!parentSame)view.parent=p.new RecyclerListView();
            view.adapterPosition=actualPosition;
            p.rowCount=inRange?12:2;
            boolean expected=(!wasV2&&!nowV2)||(wasV2&&nowV2&&sameList&&sameAdapter&&attached&&accountSame&&ownerSame&&dialogSame&&parentSame&&actualPosition==3&&inRange);
            require(p.isProfileRowClickValid(wasV2,source,adapter,0,100,42,view,3)==expected,"old row/adapter/account must not dispatch");
            clicks++;
        }
        for(boolean v2:new boolean[]{false,true})for(boolean sameAdapter:new boolean[]{false,true})for(boolean sameListAdapter:new boolean[]{false,true}){
            RowClickScopeCheck p=new RowClickScopeCheck();p.v2=v2;
            ListAdapter original=p.listAdapter;
            if(!sameAdapter)p.listAdapter=p.new ListAdapter();
            p.listView.adapter=sameListAdapter?original:p.new ListAdapter();
            original.profileV2MeasurementObserver.onChanged();
            boolean canceled=v2&&sameAdapter&&sameListAdapter;
            require(p.listView.pendingClick!=canceled,"only current V2 list's queued click canceled on dataset change");
            require(p.invalidations==(sameAdapter?1:0),"old adapter never invalidates replacement");
            require(p.listView.cancels==(canceled?1:0),"no cancellation of unrelated list");
            notifications++;
        }
        RowClickScopeCheck detached=new RowClickScopeCheck();
        detached.cancelProfileV2PendingRowClick();
        require(!detached.listView.pendingClick,"V2 clear/destroy cancels current delayed click");
        detached.v2=false;detached.listView.pendingClick=true;
        detached.cancelProfileV2PendingRowClick();
        require(detached.listView.pendingClick,"legacy unchanged");
        System.out.println("PASS: "+clicks+" delayed-row ownership cases, "+notifications+" adapter notification cases, lifecycle/legacy cancellation");
    }
}
"""
for k,v in {"GUARD":guard,"CANCEL":cancel,"OBSERVER":observer}.items():
    harness=re.sub(r"\b"+k+r"\b",lambda _:v,harness)
with tempfile.TemporaryDirectory() as temp:
    path=Path(temp)/"RowClickScopeCheck.java";path.write_text(harness)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",temp,str(path)],check=True)
    subprocess.run(["java","-cp",temp,"RowClickScopeCheck"],check=True)
if len(sys.argv)==1:
    assert "final RecyclerListView profileClickList = listView;" in profile
    assert "final ListAdapter profileClickAdapter = listAdapter;" in profile
    assert profile.count("!isProfileRowClickValid(profileClickV2,") == 2
    for signature in ("public void clearViews()", "public void onFragmentDestroy()"):
        assert "cancelProfileV2PendingRowClick();" in method(profile,signature,"")
    list_source=root/"TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java"
    if list_source.exists():
        list_text=list_source.read_text()
        assert "final int position = currentChildPosition;" in list_text
        assert "AndroidUtilities.runOnUIThread(clickRunnable = new Runnable()" in list_text
        assert "AndroidUtilities.cancelRunOnUIThread(clickRunnable);" in list_text
        assert "cancelClickRunnables(" not in method(list_text,"protected void onDetachedFromWindow()","")
    print("PASS: actual captured-list/account/holder listener, notification, and lifecycle wiring")
