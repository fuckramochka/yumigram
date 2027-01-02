#!/usr/bin/env python3
"""Execute actual Activity presentation/search/back methods and Dashboard owner guard
with synthetic views. No Android rendering, account, prefs, release backend or network."""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
src=(ui/'YumiSettingsActivity.java').read_text()
dashboard=(ui/'YumiDashboard.java').read_text()
presentation=(ui/'YumiSettingsPresentation.java').read_text().replace('package org.telegram.ui;','')
def block(s,marker):
    i=s.index(marker)
    j=s.index('{',i)+1
    d=1
    while d:
        d+=(s[j]=='{')-(s[j]=='}')
        j+=1
    return s[i:j]
methods='\n'.join(block(src,m) for m in (
    'private void setSettingsSearchOpen(', 'boolean isOrbitPresentation()', 'void toggleSettingsPresentation(',
    'private void scrollSettingsToTop()', 'boolean isDashboardPollingCurrent(', 'boolean isDepthOrbitCurrent(',
    'public boolean onBackPressed(', 'private void bindMediaNotifications()', 'private void retireMediaNotifications()',
    'public void didReceivedNotification('
)).replace('org.telegram.messenger.NotificationCenter','NotificationCenter')
dashboard_methods='\n'.join(block(dashboard,m) for m in (
    'protected void onAttachedToWindow()', 'protected void onDetachedFromWindow()',
    'void setDepthOrbitActive(', 'private boolean isCurrentDashboard()',
    'private boolean canPollReleaseStatus()', 'void onPlaybackChanged()'
))
refresh=block(dashboard,'void refresh()')
# Rendering-source guard: the mode gate must hide duplicate lists, all real
# routes are tested by check_yumior_search_sections.py, and the mode button
# must go through current owner rather than mutating presentation directly.
assert 'owner.isOrbitPresentation()' in refresh
assert 'owner.toggleSettingsPresentation(this)' in refresh
assert 'isRenderedActionCurrent(v, actionGeneration)' in refresh
assert 'depthOrbitPanel.setHostActive(false)' in refresh
assert 'setMinimumHeight(dp(48))' in refresh
assert refresh.index('if (orbitPresentation)') < refresh.index('new YumiDepthOrbitPanel(')
assert 'if (!orbitPresentation)' in refresh
assert refresh.index('if (orbitPresentation) {\n            // Actual current music') < refresh.index('activeDashboardFavorites(')
assert 'stopReleaseStatusPolling()' in refresh
assert 'presentation.bindOwner(currentAccount, settingsOwner)' in block(src,'public View createView(')
assert 'depthOrbitSession.bindOwner(currentAccount, settingsOwner,' in block(src,'public View createView(')
assert 'bindMediaNotifications();' in block(src,'public View createView(')
assert 'retireMediaNotifications();' in block(src,'public void onFragmentDestroy()')
java=r'''
import java.util.*;
class Base {
 boolean baseBack=true;int baseBackCalls;
 public boolean onBackPressed(boolean invoked){baseBackCalls++;return baseBack;}
}
public class OwnerAudit extends Base {
 final YumiSettingsPresentation presentation=new YumiSettingsPresentation();
 String settingsQuery="";
 boolean isFinished,paused,accountCurrent=true;
 int mediaNotificationAccount=-1,currentAccount;
 static class NotificationCenter {
    static final int messagePlayingDidStart=1,messagePlayingPlayStateChanged=2,messagePlayingDidReset=3,pluginSettingsRegistered=4,pluginSettingsUnregistered=5;
    static Map<Integer,NotificationCenter> all=new HashMap<>();
    static NotificationCenter getInstance(int account){return all.computeIfAbsent(account,k->new NotificationCenter());}
    final Map<Integer,Set<Object>> byId=new HashMap<>();int adds,removes;
    void addObserver(Object o,int id){adds++;if(!byId.computeIfAbsent(id,k->new HashSet<>()).add(o))throw new AssertionError("duplicate observer");}
    void removeObserver(Object o,int id){removes++;if(!byId.computeIfAbsent(id,k->new HashSet<>()).remove(o))throw new AssertionError("wrong account observer");}
    int uses(Object o){int n=0;for(Set<Object> set:byId.values())if(set.contains(o))n++;return n;}
 }
 static class View {static final int VISIBLE=0;boolean attached=true,shown=true;boolean isAttachedToWindow(){return attached;}boolean isShown(){return shown;}}

 Bar simpleActionBar=new Bar();
 static class Bar {boolean visible; boolean isSearchFieldVisible(){return visible;}}
 static class LM {int scrolls; void scrollToPositionWithOffset(int a,int b){if(a!=0||b!=0)throw new AssertionError("non-top scroll");scrolls++;}}
 static class FakeList {
    boolean attached=true,computing; LM layoutManager=new LM();ArrayList<Runnable> tasks=new ArrayList<>();
    boolean isAttachedToWindow(){return attached;} boolean isComputingLayout(){return computing;}void post(Runnable r){tasks.add(r);}
    void flush(){for(var r:new ArrayList<>(tasks))r.run();tasks.clear();}
 }
 FakeList listView=new FakeList();
 class DashboardBase {
    boolean attached=true,shown=true;int windowVisibility=View.VISIBLE;
    boolean isAttachedToWindow(){return attached;} boolean isShown(){return shown;} int getWindowVisibility(){return windowVisibility;}
    protected void onAttachedToWindow(){attached=true;}
    protected void onDetachedFromWindow(){attached=false;}
 }
 class YumiDashboard extends DashboardBase {
    final OwnerAudit owner=OwnerAudit.this;
    boolean orbitActive=true;
    int refreshes,stops,activations,closes,depth=2,playbackChanges,pollRequests,clearedCovers;
    View releasePanel,nowPlayingPanel;
    Object nowPlayingBoundTrack=new Object(),nowPlayingSeekTrack=new Object(),nowPlayingIcon=new Object();
    boolean nowPlayingSeeking=true;long nowPlayingActionGeneration=42;
    void setNowPlayingCover(Object bitmap){if(bitmap==null)clearedCovers++;}
    void bindNowPlaying(){playbackChanges++;}
    void updateReleaseStatusPolling(boolean immediate){pollRequests++;}

    ArrayList<Runnable> tasks=new ArrayList<>();
    class Orbit {void setHostActive(boolean active){activations++;orbitActive=active;}}
    Orbit depthOrbitPanel=new Orbit();
    void post(Runnable r){tasks.add(r);}
    void flush(){for(var r:new ArrayList<>(tasks))r.run();tasks.clear();}
    DASHMETHODS
    void refresh(){refreshes++;orbitActive=isDepthOrbitCurrent(this);}
    void stopReleaseStatusPolling(){stops++;}
    boolean closeDepthScope(boolean invoked){closes++;if(depth==0)return false;if(invoked)depth--;return true;}
 }
 YumiDashboard dashboard=new YumiDashboard();
 boolean isPaused(){return paused;} boolean isSettingsAccountCurrent(){return accountCurrent;}
 int updates;
 void updateSettingsList(){updates++;}
 METHODS
 static int checks;
 static void yes(boolean condition,String why){checks++;if(!condition)throw new AssertionError(why);}
 static void noChange(OwnerAudit f, YumiDashboard candidate) {
   boolean mode=f.presentation.isListMode();int updates=f.updates,refreshes=candidate.refreshes;
   f.toggleSettingsPresentation(candidate);
   yes(f.presentation.isListMode()==mode&&f.updates==updates&&candidate.refreshes==refreshes,"stale/disabled mode action does nothing");
 }
 public static void main(String... ignored) {
   for(int mask=0;mask<128;mask++){
     OwnerAudit f=new OwnerAudit();
     if((mask&1)!=0)f.paused=true;
     if((mask&2)!=0)f.accountCurrent=false;
     if((mask&4)!=0)f.isFinished=true;
     if((mask&8)!=0)f.presentation.setSearchOpen(true);
     if((mask&16)!=0)f.dashboard.attached=false;
     if((mask&32)!=0)f.dashboard.shown=false;
     YumiDashboard candidate=(mask&64)!=0?f.new YumiDashboard():f.dashboard;
     if(mask==0) {
       f.toggleSettingsPresentation(candidate);
       yes(f.presentation.isListMode()&&!f.dashboard.orbitActive&&f.updates==1&&candidate.refreshes==1,"current mode switch");
     } else noChange(f,candidate);
   }
   for(boolean list:new boolean[]{false,true}){
     OwnerAudit f=new OwnerAudit();f.presentation.setListMode(list);
     f.dashboard.orbitActive=!list;
     f.settingsQuery="stale query";
     f.simpleActionBar.visible=true;f.setSettingsSearchOpen(true);
     yes(f.presentation.isSearchOpen()&&f.settingsQuery.isEmpty()&&!f.dashboard.orbitActive,"open search resets query and retires orbit");
     yes(f.dashboard.stops==1&&f.updates==1&&f.dashboard.refreshes==0,"search opening no unnecessary dashboard rebuild");
     yes(!f.isDepthOrbitCurrent(f.dashboard),"search inactive orbit even empty");
     f.settingsQuery="visible";f.setSettingsSearchOpen(true);
     yes(f.settingsQuery.equals("visible")&&f.updates==1,"duplicate open preserves typing");
     noChange(f,f.dashboard);
     int depth=f.dashboard.depth;
     yes(f.onBackPressed(true)&&f.dashboard.depth==depth,"search cannot consume an orbit layer");
     f.simpleActionBar.visible=false;f.setSettingsSearchOpen(false);
     yes(f.presentation.isListMode()==list&&f.settingsQuery.isEmpty(),"collapse restores selected mode and clears query");
     yes(f.dashboard.refreshes==1&&f.dashboard.orbitActive==!list&&f.updates==2,"collapse rebuilds current mode once");
     f.setSettingsSearchOpen(false);yes(f.updates==2,"duplicate collapse is no-op");
     if(list){
       yes(f.onBackPressed(true)&&f.dashboard.depth==depth,"list does not consume orbit layer");
       f.toggleSettingsPresentation(f.dashboard);
       yes(f.isOrbitPresentation()&&f.dashboard.depth==depth,"return to Orbit keeps old navigation");
     }
     yes(!f.onBackPressed(false)&&f.dashboard.depth==depth,"predictive Back no mutation");
     yes(!f.onBackPressed(true)&&f.dashboard.depth==depth-1,"actual Back pops one layer");
     f.dashboard.depth=0;yes(f.onBackPressed(true),"root Back exits normally");
     f.baseBack=false;f.dashboard.depth=1;
     yes(!f.onBackPressed(true)&&f.dashboard.depth==1,"base already handled Back");
   }
   for(int gate=0;gate<5;gate++){
     OwnerAudit f=new OwnerAudit(); FakeList old=f.listView;old.computing=true;
     f.scrollSettingsToTop();
     yes(old.layoutManager.scrolls==0&&old.tasks.size()==1,"layout busy defers scroll");
     switch(gate){
      case 1:f.listView=new FakeList();break;
      case 2:old.attached=false;break;
      case 3:f.isFinished=true;break;
      case 4:f.accountCurrent=false;break;
     }
     old.flush();yes(old.layoutManager.scrolls==(gate==0?1:0),"delayed scroll respects host/owner "+gate);
   }
   // RecyclerView can detach/re-attach the same custom dashboard without
   // fragment onResume. A deferred attach must reactivate the current orbit,
   // and never resurrect a stale, hidden, paused, search or list owner.
   for(int gate=0;gate<8;gate++){
     OwnerAudit a=new OwnerAudit();YumiDashboard old=a.dashboard;
     old.onDetachedFromWindow();
     yes(!old.orbitActive&&!old.attached&&old.stops==1,"detached dashboard retires orbit and polling");
     yes(old.nowPlayingActionGeneration==43&&!old.nowPlayingSeeking&&old.nowPlayingBoundTrack==null&&old.nowPlayingSeekTrack==null&&old.clearedCovers==1,"detach retires old track/action/cover ownership");
     old.onAttachedToWindow();
     yes(old.attached&&old.tasks.size()==1&&!old.orbitActive,"dashboard attach defers activation until child attach");
     switch(gate){
      case 1:a.dashboard=a.new YumiDashboard();break;
      case 2:a.isFinished=true;break;
      case 3:a.accountCurrent=false;break;
      case 4:a.paused=true;break;
      case 5:a.presentation.setListMode(true);break;
      case 6:a.presentation.setSearchOpen(true);break;
      case 7:old.shown=false;break;
     }
     old.flush();
     yes(old.orbitActive==(gate==0),"deferred attach owner/mode guard "+gate);
     yes(old.playbackChanges==((gate==0||gate==5)?1:0),"deferred playback guarded "+gate);
   }
   for(int account=0;account<16;account++){
     OwnerAudit n=new OwnerAudit();n.currentAccount=account;n.bindMediaNotifications();
     NotificationCenter center=NotificationCenter.getInstance(account);yes(center.uses(n)==3,"account-scoped playback observers");
     int adds=center.adds;n.bindMediaNotifications();yes(center.adds==adds,"view recreation same account does not duplicate observers");
     n.currentAccount=(account+1)%16;n.bindMediaNotifications();
     NotificationCenter next=NotificationCenter.getInstance(n.currentAccount);
     yes(center.uses(n)==0&&next.uses(n)==3,"rebind retires captured old account");
     n.didReceivedNotification(NotificationCenter.messagePlayingDidStart,account);
     yes(n.dashboard.playbackChanges==0,"old account callback ignored");
     n.didReceivedNotification(NotificationCenter.messagePlayingDidStart,n.currentAccount);
     n.didReceivedNotification(NotificationCenter.messagePlayingPlayStateChanged,n.currentAccount);
     n.didReceivedNotification(NotificationCenter.messagePlayingDidReset,n.currentAccount);
     yes(n.dashboard.playbackChanges==3&&n.dashboard.pollRequests==3,"current account media reactions reach native binder");
     n.presentation.setSearchOpen(true);n.didReceivedNotification(NotificationCenter.messagePlayingDidStart,n.currentAccount);
     yes(n.dashboard.playbackChanges==3,"search blocks dashboard media callback");
     n.didReceivedNotification(NotificationCenter.pluginSettingsRegistered,n.currentAccount);
     yes(n.updates==1,"legacy plugin settings callback still refreshes rows");
     n.retireMediaNotifications();int removed=next.removes;n.retireMediaNotifications();
     yes(next.uses(n)==0&&next.removes==removed&&n.mediaNotificationAccount==-1,"destroy idempotently removes captured account observers");
   }
   for(int mask=0;mask<256;mask++){
      OwnerAudit p=new OwnerAudit();YumiDashboard d=p.dashboard;
      if((mask&1)!=0)d.attached=false;
      if((mask&2)!=0)d.shown=false;
      if((mask&4)!=0)d.windowVisibility=8;
      if((mask&8)!=0)p.presentation.setSearchOpen(true);
      if((mask&16)!=0){d.releasePanel=new View();d.releasePanel.shown=(mask&32)==0;}
      if((mask&64)!=0){d.nowPlayingPanel=new View();d.nowPlayingBoundTrack=(mask&128)==0?new Object():null;}
      boolean expected=(mask&15)==0&&(((mask&16)!=0&&(mask&32)==0)||((mask&64)!=0&&(mask&128)==0));
      yes(d.canPollReleaseStatus()==expected,"idle/release/music/visibility polling gate "+mask);
   }
   OwnerAudit f=new OwnerAudit();f.scrollSettingsToTop();
   yes(f.listView.layoutManager.scrolls==1&&f.listView.tasks.isEmpty(),"idle list scrolls immediately");
   System.out.println("PASS "+checks+" actual Activity mode/search/back/scroll owner assertions (synthetic views)");
 }
}
'''.replace('DASHMETHODS',dashboard_methods).replace('METHODS',methods)
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'OwnerAudit.java';f.write_text(java+'\n'+presentation)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
    subprocess.run(['java','-cp',d,'OwnerAudit'],check=True)
