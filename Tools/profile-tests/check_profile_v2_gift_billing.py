#!/usr/bin/env python3
"""Actual Profile V2 birthday gift click and config-event routing, no network/purchase."""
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
def method(marker,fallback=""):
    i=profile.find(marker)
    if i<0:return fallback
    start=profile.index("{",i);end=start+1;depth=1
    while depth:
        depth+=(profile[end]=="{")-(profile[end]=="}");end+=1
    return profile[start+1:end-1]
eligible=method("private boolean isProfileV2BirthdayGiftEligible(", "return true;")
refresh=method("private void refreshProfileV2GiftAvailability()")
click=method("private void onTextDetailCellImageClicked(")
marker="} else if (id == NotificationCenter.appConfigUpdated) {"
event=profile.split(marker,1)[1].split("} else if",1)[0].strip() if marker in profile else ""
harness=r"""
class GiftBillingCheck {
    class View {
        View parent; Object tag;
        View getParent(){return parent;} Object getTag(){return tag;}
    }
    class ListAdapter {
        int changes;
        void notifyItemChanged(int p){if(p!=birthdayRow)throw new AssertionError("wrong row");changes++;}
    }
    class RecyclerListView extends View {
        ListAdapter adapter; boolean attached=true,computing;int position=5; Runnable posted;
        ListAdapter getAdapter(){return adapter;}
        boolean isComputingLayout(){return computing;}
        boolean isAttachedToWindow(){return attached;}
        int getChildAdapterPosition(View parent){return position;}
        void post(Runnable r){posted=r;}
        void runPending(){Runnable r=posted;posted=null; if(r!=null)r.run();}
    }
    static class TLRPC {
        static class Birthday {boolean today=true;}
        static class UserFull {long id=42;Birthday birthday=new Birthday();boolean disallowed;}
    }
    static class BirthdayController {static boolean isToday(TLRPC.UserFull full){return full.birthday.today;}}
    static class UserConfig {long owner=100;long getClientUserId(){return owner;}}
    static class MessagesController {boolean blocked;boolean premiumPurchaseBlocked(){return blocked;}}
    static class Bundle {void putLong(String k,long value){}}
    static class QrShareActivity{QrShareActivity(Bundle a){}}
    static class PremiumPreviewFragment{PremiumPreviewFragment(String key){}}
    static class GiftSheet{GiftSheet(Object ctx,int account,long peer,Object a,Object b){}}
    static class R{static class raw{static final int error=1;}static class string{static final int UserDisallowedGifts=1;}}
    static class LocaleController{static String formatString(int id,String peer){return peer;}}
    static class DialogObject{static String getShortName(long id){return "synthetic";}}
    static class AndroidUtilities{static String replaceTags(String s){return s;}}
    static class BulletinFactory{
        GiftBillingCheck host; BulletinFactory(GiftBillingCheck host){this.host=host;}
        static BulletinFactory of(GiftBillingCheck host){return new BulletinFactory(host);}
        BulletinFactory createSimpleBulletin(int id,String s){return this;}
        void show(){host.warnings++;}
    }
    boolean v2=true,myProfile,menuExists=true,menuVisible=true;
    int currentAccount,birthdayRow=5,usernameRow=3,rowCount=8,menuRefresh,qr,preview,sheets,warnings;
    long userId=42,chatId=0;
    View fragmentView=new View();
    MessagesController[] controllers={new MessagesController(),new MessagesController()};
    UserConfig[] users={new UserConfig(),new UserConfig()};
    TLRPC.UserFull[] full={new TLRPC.UserFull(),new TLRPC.UserFull()};
    ListAdapter listAdapter=new ListAdapter();
    RecyclerListView listView=new RecyclerListView();
    View row=new View(),image=new View();
    GiftBillingCheck(){listView.adapter=listAdapter; row.parent=listView;row.tag=birthdayRow;image.parent=row;}
    boolean isProfileV2User(){return v2;}
    MessagesController getMessagesController(){return controllers[currentAccount];}
    UserConfig getUserConfig(){return users[currentAccount];}
    long getDialogId(){return userId;}
    TLRPC.UserFull getProfileV2GiftInfo(){TLRPC.UserFull f=full[currentAccount];return f!=null&&f.id==userId?f:null;}
    boolean areProfileGiftsDisabled(){TLRPC.UserFull f=getProfileV2GiftInfo();return f!=null&&f.disallowed;}
    void updateProfileV2GiftMenuVisibility(){
        menuRefresh++;
        if(menuExists)menuVisible=!getMessagesController().premiumPurchaseBlocked()&&getProfileV2GiftInfo()!=null&&!areProfileGiftsDisabled();
    }
    Object getContext(){return null;}
    void showDialog(GiftSheet sheet){sheets++;}
    void presentFragment(Object f){if(f instanceof QrShareActivity)qr++;else if(f instanceof PremiumPreviewFragment)preview++;}
    boolean isProfileV2BirthdayGiftEligible(TLRPC.UserFull full){ ELIGIBLE }
    void refreshProfileV2GiftAvailability(){ REFRESH }
    void onTextDetailCellImageClicked(View view){ CLICK }
    void configEvent(int account){ EVENT }
    static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        if(args[0].equals("billing")){
            GiftBillingCheck p=new GiftBillingCheck();p.controllers[0].blocked=true;p.onTextDetailCellImageClicked(p.image);
            require(p.sheets==0,"stale visible birthday icon must not open GiftSheet after premiumPurchaseBlocked flip");
            System.out.println("PASS: isolated stale billing click");return;
        }
        if(args[0].equals("event")){
            GiftBillingCheck p=new GiftBillingCheck();p.controllers[0].blocked=true;p.configEvent(0);
            require(!p.menuVisible&&p.listAdapter.changes==1,"real current-account config event refreshes existing More+cached birthday row");
            System.out.println("PASS: isolated live config event");return;
        }
        int clicks=0;
        for(boolean self:new boolean[]{false,true})for(boolean blocked:new boolean[]{false,true})
        for(boolean today:new boolean[]{false,true})for(boolean known:new boolean[]{false,true})
        for(boolean disallowed:new boolean[]{false,true})for(boolean my:new boolean[]{false,true})
        for(int scope=0;scope<5;scope++){
            GiftBillingCheck p=new GiftBillingCheck();p.myProfile=my;
            if(self)p.users[0].owner=42;
            p.controllers[0].blocked=blocked;
            p.full[0].birthday.today=today;p.full[0].disallowed=disallowed;
            if(!known)p.full[0]=null;
            if(scope==1)p.listView.attached=false;
            if(scope==2)p.row.parent=p.new View();
            if(scope==3)p.listView.position=4;
            if(scope==4)p.listView.adapter=p.new ListAdapter();
            boolean enabled=!blocked&&today&&known&&!my&&scope==0;
            p.onTextDetailCellImageClicked(p.image);
            require(p.preview==(enabled&&self?1:0),"own birthday preview only when fresh native condition");
            require(p.sheets==(enabled&&!self&&!disallowed?1:0),"other birthday sheet only when fresh native condition");
            require(p.warnings==(enabled&&!self&&disallowed?1:0),"known disallowed warning preserved");
            clicks++;
        }
        GiftBillingCheck p=new GiftBillingCheck();
        p.controllers[0].blocked=true;p.configEvent(1);
        require(p.menuRefresh==0&&p.listAdapter.changes==0,"foreign account config ignored");
        p.configEvent(0); require(!p.menuVisible&&p.listAdapter.changes==1,"current billing update hides/rebinds");
        p.controllers[0].blocked=false;p.configEvent(0);require(p.menuVisible&&p.listAdapter.changes==2,"same existing item may reappear when allowed");
        p.menuExists=false;p.menuVisible=false;p.configEvent(0);require(!p.menuVisible,"absent menu item not created");
        p.v2=false;p.controllers[0].blocked=true;
        int old=p.listAdapter.changes,menus=p.menuRefresh;p.configEvent(0);
        require(p.listAdapter.changes==old&&p.menuRefresh==menus,"legacy config route untouched");
        p.onTextDetailCellImageClicked(p.image);require(p.sheets==1,"legacy birthday path unchanged");
        p.v2=true;p.row.tag=p.usernameRow;p.onTextDetailCellImageClicked(p.image);require(p.qr==1,"QR click unchanged");
        for(int stale=0;stale<7;stale++){
            GiftBillingCheck t=new GiftBillingCheck();t.listView.computing=true;
            RecyclerListView original=t.listView;ListAdapter adapter=t.listAdapter;
            t.configEvent(0);require(original.posted!=null&&t.menuRefresh==0&&adapter.changes==0,"defer while layout");
            original.computing=false;
            if(stale==1)t.listView=t.new RecyclerListView();
            if(stale==2)t.listAdapter=t.new ListAdapter();
            if(stale==3)t.currentAccount=1;
            if(stale==4)t.users[0].owner=300;
            if(stale==5)t.userId=99;
            if(stale==6)t.fragmentView=null;
            original.runPending();
            require(t.menuRefresh==(stale==0?1:0)&&adapter.changes==(stale==0?1:0),"discard stale deferred config refresh");
        }
        System.out.println("PASS: "+clicks+" birthday tap/eligibility/holder cases + live config, legacy/QR, 7 deferred ownership cases");
    }
}
"""
for token,value in {"ELIGIBLE":eligible,"REFRESH":refresh,"CLICK":click,"EVENT":event}.items():
    harness=re.sub(r"\b"+token+r"\b",lambda _:value,harness)
with tempfile.TemporaryDirectory() as temp:
    p=Path(temp)/"GiftBillingCheck.java";p.write_text(harness)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",temp,str(p)],check=True)
    subprocess.run(["java","-cp",temp,"GiftBillingCheck",os.environ.get("CHECK_MODE","all")],check=True)
if len(sys.argv)==1:
    assert "getNotificationCenter().addWeakObserver(this, NotificationCenter.appConfigUpdated);" in profile
    assert "getNotificationCenter().removeObserver(this, NotificationCenter.appConfigUpdated);" in profile
    assert "? isProfileV2BirthdayGiftEligible(userFull)" in profile
    mc=root/"TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java"
    cfg=root/"TMessagesProj/src/main/java/org/telegram/messenger/AppGlobalConfig.java"
    if mc.exists() and cfg.exists():
        m=mc.read_text();c=cfg.read_text()
        assert "public boolean premiumPurchaseBlocked() {\n        return config.premiumLocked.get();" in m
        assert 'name("premium_purchase_blocked")' in c
        assert "AndroidUtilities.runOnUIThread(loadAppConfigRunnable, 4 * 60 * 1000 + 10);" in m
        assert "getNotificationCenter().postNotificationName(NotificationCenter.appConfigUpdated);" in m
    print("PASS: actual account-config event registration/removal and existing native birthday predicate wiring")
