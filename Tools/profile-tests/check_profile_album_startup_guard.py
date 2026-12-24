#!/usr/bin/env python3
"""Replay the actual guarded V2 album startup dispatcher and owner predicate."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "TMessagesProj/src/main/java/org/telegram/ui"
src = (UI / "ProfileStoriesCollectionTabs.java").read_text()
media = (UI / "Components/SharedMediaLayout.java").read_text()
profile = (UI / "ProfileActivity.java").read_text()

def extract(signature, text=src):
    start = text.index(signature)
    end = text.index("{", start) + 1
    depth = 1
    while depth:
        depth += (text[end] == "{") - (text[end] == "}")
        end += 1
    return text[start:end]

methods = "\n".join(extract(sig) for sig in (
    "public void setGuardedInitialTabId",
    "private void scheduleGuardedInitialAlbumSelection",
    "public void cancelGuardedInitialAlbumSelection",
    "public void setInitialTabId",
    "protected void onAttachedToWindow",
    "protected void onDetachedFromWindow",
    "private void onCollectionsUpdate",
    "public void scrollToAlbumId",
))
startup = extract("if (storiesContainer != null && initialStoryAlbumId > 0)", media)
foreground = extract("public boolean isProfileV2AlbumStartupActive()", profile)
# Resolved album links create their own profile via ordinary presentation;
# a MainTabs profile is a child of the top pager, not a separate stack entry.
launch = (UI / "LaunchActivity.java").read_text()
resolved = launch[launch.index('args.putInt("open_story_album_id", storyAlbumId);'):]
assert "presentFragment(fragment);" in resolved[:250]
navigator = (UI / "ActionBar/ActionBarLayout.java").read_text()
present = extract("public boolean presentFragment(NavigationParams params)", navigator)
assert present.index("fragmentsStack.add(fragment);") < present.index("fragment.onResume();")
pager = (UI / "ViewPagerActivity.java").read_text()
assert "fragment.setParentLayout(getParentLayout());" in pager
assert "public BaseFragment getCurrentVisibleFragment()" in pager
assert "return state != null ? state.fragment : null;" in pager
assert "owner > 0 && profile.isProfileV2AlbumStartupActive()" in startup
assert "cancelGuardedInitialAlbumSelection();" in src[src.index("tabsView.setPreTabClick"):src.index("tabsView.setOnTabLongClick")]
assert "cancelGuardedInitialAlbumSelection();" in extract("public void onUserTabClick(int page)", media)
assert "cancelGuardedInitialAlbumSelection();" in extract("private boolean prepareForMoving(", media)
assert "cancelGuardedInitialAlbumSelection();" in extract("protected void onDetachedFromWindow")
assert "position >= 0 && allowed.getAsBoolean()" in methods
fixture = """
import java.util.*;
import java.util.function.BooleanSupplier;
class AlbumStartupCheck {
    static int checks;
    static void check(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    static class AndroidUtilities {
        static ArrayList<Runnable> jobs=new ArrayList<>();
        static void runOnUIThread(Runnable r,long delay){check(delay==500,"existing delayed timing");jobs.add(r);}
        static void cancelRunOnUIThread(Runnable r){jobs.remove(r);}
        static void run(){var todo=new ArrayList<>(jobs);jobs.clear();for(Runnable r:todo)r.run();}
    }
    static class View {
        boolean attached;
        boolean isAttachedToWindow(){return attached;}
        protected void onAttachedToWindow(){attached=true;}
        protected void onDetachedFromWindow(){attached=false;}
    }
    static class NotificationCenter {
        static final int storyAlbumsCollectionsUpdate=1;
        static NotificationCenter getInstance(int a){return new NotificationCenter();}
        void addWeakObserver(Object observer,int id){}
        void removeObserver(Object observer,int id){}
    }
    static class CollectionsModel {
        List<Integer> collections=new ArrayList<>();
        int currentAccount=0;
        boolean canCreateNewAlbum(){return true;}
        Integer findById(int id){return collections.contains(id)?id:null;}
    }
    static class Adapter {
        CollectionsModel model;
        boolean canCreateNewAlbum;
        Adapter(CollectionsModel model){this.model=model;}
        int getItemPosition(int id){return id==0?0:model.collections.contains(id)?1+model.collections.indexOf(id):-1;}
    }
    static class UserConfig {
        static int selectedAccount;
        long owner=10;
        long getClientUserId(){return owner;}
    }
    static class Tabs {
        int current=0,scrolls,position;
        void scrollToTab(int id,int p){check(p>=0,"never route invalid tab index");scrolls++;current=id;position=p;}
        int getCurrentTabId(){return current;}
    }
    static class Pager { void fillTabs(boolean animated){} }
    static class ProfileStoriesCollectionTabs extends View {
        final CollectionsModel collections=new CollectionsModel();
        final Adapter adapter=new Adapter(collections);
        final Pager viewPager=new Pager();
        final Tabs tabsView=new Tabs();
        boolean visibilityValue;
        void setVisibility(boolean v,boolean a,boolean f){visibilityValue=v;}
        int initialAlbumId;
        private BooleanSupplier guardedInitialAlbumAllowed;
        private Runnable guardedInitialAlbumSelection;
        METHODS
    }
    static class BaseFragment {}
    interface INavigationLayout { BaseFragment getLastFragment(); }
    static class NavigationLayout implements INavigationLayout {
        BaseFragment top;
        public BaseFragment getLastFragment(){return top;}
    }
    static class MainTabsActivity extends BaseFragment {
        BaseFragment visible;
        BaseFragment getCurrentVisibleFragment(){return visible;}
    }
    static class ProfileActivity extends BaseFragment {
        int account;
        final UserConfig user=new UserConfig();
        long dialog=42;
        SharedMediaLayout sharedMediaLayout;
        View list=new View();
        NavigationLayout layout=new NavigationLayout();
        boolean hasMainTabs,paused,v2=true;
        ProfileActivity(){list.attached=true;layout.top=this;}
        int getCurrentAccount(){return account;}
        UserConfig getUserConfig(){return user;}
        long getDialogId(){return dialog;}
        View getListView(){return list;}
        INavigationLayout getParentLayout(){return layout;}
        boolean isPaused(){return paused;}
        boolean isProfileV2User(){return v2;}
        FOREGROUND
    }
    static class SharedMediaLayout extends View {
        static final int TAB_STORIES=8;
        ProfileStoriesCollectionTabs storiesContainer=new ProfileStoriesCollectionTabs();
        ProfileActivity parent=new ProfileActivity();
        boolean explicitV2Stories=true,startedTracking,tabsAnimationInProgress;
        Tabs scrollSlidingTextTabStrip=new Tabs();
        int initialStoryAlbumId=7;
        SharedMediaLayout(){attached=true;parent.sharedMediaLayout=this;scrollSlidingTextTabStrip.current=TAB_STORIES;}
        void startup(){STARTUP}
    }
    static SharedMediaLayout known(){
        SharedMediaLayout f=new SharedMediaLayout();
        UserConfig.selectedAccount=0;
        f.storiesContainer.collections.collections.add(7);
        f.startup();
        f.storiesContainer.onAttachedToWindow();
        return f;
    }
    public static void main(String[] args){
        SharedMediaLayout f=known();
        check(AndroidUtilities.jobs.size()==1,"known album schedules once after attachment");
        f.storiesContainer.onCollectionsUpdate();
        check(AndroidUtilities.jobs.size()==1,"updates do not duplicate callback");
        AndroidUtilities.run();
        check(f.storiesContainer.tabsView.current==7&&f.storiesContainer.tabsView.scrolls==1,"unchanged owner selects resolved album");
        f.storiesContainer.onCollectionsUpdate();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==1,"album entry consumed once");

        f=new SharedMediaLayout();
        f.startup();
        f.storiesContainer.onAttachedToWindow();
        check(AndroidUtilities.jobs.isEmpty(),"missing album waits for collection update");
        f.storiesContainer.collections.collections.add(7);
        f.storiesContainer.onCollectionsUpdate();
        check(AndroidUtilities.jobs.size()==1,"late album schedules once");
        AndroidUtilities.run();check(f.storiesContainer.tabsView.current==7,"late resolved album selected");

        f=known();
        f.storiesContainer.collections.collections.clear();
        AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0&&f.storiesContainer.initialAlbumId==0,"removed album does not enter position -1");

        f=known();f.scrollSlidingTextTabStrip.current=2;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"outer page changed to Files");
        f=known();f.startedTracking=true;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"in-flight horizontal gesture prevents callback");
        f=known();f.tabsAnimationInProgress=true;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"in-flight page animation prevents callback");

        f=known();
        Runnable old=AndroidUtilities.jobs.get(0);
        f.storiesContainer.cancelGuardedInitialAlbumSelection();
        f.scrollSlidingTextTabStrip.current=SharedMediaLayout.TAB_STORIES; // leave then return quickly
        old.run();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"explicit selection cancellation invalidates already posted callback");

        f=known();old=AndroidUtilities.jobs.get(0);
        f.storiesContainer.onDetachedFromWindow();old.run();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0&&f.storiesContainer.initialAlbumId==0,"detach invalidates request");
        f.storiesContainer.onAttachedToWindow();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"reattach cannot revive stale request");

        f=known();old=AndroidUtilities.jobs.get(0);
        f.storiesContainer.collections.collections.add(8);
        f.storiesContainer.setGuardedInitialTabId(8,()->true);
        old.run();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==1&&f.storiesContainer.tabsView.current==8,"replacement request wins even if old Runnable executes");

        f=known();f.parent.account=1;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"profile account changed");
        f=known();UserConfig.selectedAccount=1;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"selected account changed");
        f=known();f.parent.user.owner=99;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"same slot owner changed");
        f=known();f.parent.dialog=77;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"dialog changed");
        f=known();f.parent.sharedMediaLayout=new SharedMediaLayout();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"replacement media view");
        f=known();f.parent.list.attached=false;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"removed list");
        f=known();f.attached=false;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"media detached");
        f=known();ProfileStoriesCollectionTabs oldTabs=f.storiesContainer;
        f.storiesContainer=new ProfileStoriesCollectionTabs();AndroidUtilities.run();
        check(oldTabs.tabsView.scrolls==0,"replacement inner tabs");

        // A retained outgoing profile can still be attached under the next
        // fragment. Only the current own pane (or active MainTabs child) qualifies.
        f=known();f.parent.layout.top=new BaseFragment();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"covered outgoing profile rejected before detach");
        f=known();f.parent.paused=true;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"paused profile rejected");
        f=known();f.parent.layout=null;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"removed parent navigation rejected");
        f=new SharedMediaLayout();f.parent.user.owner=0;
        f.storiesContainer.collections.collections.add(7);f.startup();f.storiesContainer.onAttachedToWindow();
        AndroidUtilities.run();check(f.storiesContainer.tabsView.scrolls==0,"no signed-in owner cannot select");
        f=known();f.parent.v2=false;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"V2 disabled before callback");
        f=known();
        NavigationLayout anotherPane=new NavigationLayout();anotherPane.top=new BaseFragment();
        check(anotherPane.top!=f.parent,"independent tablet pane can have a different top");
        AndroidUtilities.run();check(f.storiesContainer.tabsView.current==7,"direct profile uses own pane top");
        f=known();MainTabsActivity tabs=new MainTabsActivity();tabs.visible=f.parent;
        f.parent.hasMainTabs=true;f.parent.layout.top=tabs;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.current==7,"active MainTabs child accepted");
        f=known();tabs=new MainTabsActivity();tabs.visible=new BaseFragment();
        f.parent.hasMainTabs=true;f.parent.layout.top=tabs;AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==0,"inactive retained MainTabs child rejected");

        f=new SharedMediaLayout();f.explicitV2Stories=false;
        f.storiesContainer.collections.collections.add(7);f.startup();
        check(AndroidUtilities.jobs.size()==1,"legacy schedules the original callback even before attach");
        f.storiesContainer.cancelGuardedInitialAlbumSelection();AndroidUtilities.run();
        check(f.storiesContainer.tabsView.scrolls==1,"legacy cancellation no-op preserves stock route");
        System.out.println("Profile guarded album startup: "+checks+" assertions passed");
    }
}
""".replace("METHODS",methods).replace("STARTUP",startup).replace("FOREGROUND",foreground)
with tempfile.TemporaryDirectory() as out:
    file = Path(out)/"AlbumStartupCheck.java"
    file.write_text(fixture)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",out,str(file)],check=True)
    subprocess.run(["java","-cp",out,"AlbumStartupCheck"],check=True)
