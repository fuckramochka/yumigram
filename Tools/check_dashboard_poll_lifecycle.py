#!/usr/bin/env python3
"""Actual source-extracted dashboard poll and owner lifecycle, fake handler/view.
No Android view, account, updater files, media, network or real timing accessed.
The two native status binds are count-only; their actual bodies must be unchanged.
"""
from pathlib import Path
import os,sys,tempfile,subprocess
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
over=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else None
src=root/'TMessagesProj/src/main/java/org/telegram/ui'
s=(over/'YumiDashboard.java' if over else src/'YumiDashboard.java').read_text()
owner=(over/'YumiSettingsActivity.java' if over else src/'YumiSettingsActivity.java').read_text()
base=(src/'ActionBar/BaseFragment.java').read_text()
nav=(src/'ActionBar/ActionBarLayout.java').read_text()
def method(body,signature):
 a=body.index(signature);i=body.index('{',a)+1;d=1
 while d:d+=(body[i]=='{')-(body[i]=='}');i+=1
 return body[a:i]
assert 'public boolean isPaused()' in base
assert 'lastFragment.onPause();' in nav and 'lastFragment.onResume();' in nav
new='void updateReleaseStatusPolling(' in s
if new:
 deck_fields='private Runnable releaseStatusPoll;'
 deck_methods='\n'.join(method(s,n) for n in [
  'private boolean canPollReleaseStatus()', 'void stopReleaseStatusPolling()','void updateReleaseStatusPolling(',
  '@Override protected void onVisibilityChanged(', '@Override protected void onWindowVisibilityChanged('])
else:
 a=s.index('private final Runnable releaseStatusPoll =');b=s.index('\n    };',a)+7
 deck_fields=s[a:b];deck_methods=''
a=s.index('        addOnAttachStateChangeListener(');b=s.index('\n        });',a)+12
attach=s[a:b]
owner_methods='\n'.join(method(owner,n) for n in [
 'boolean isSettingsAccountCurrent()','public void onFragmentDestroy()','@Override public void onResume()'])
if new:
 owner_methods+='\n'+method(owner,'boolean isDashboardPollingCurrent(')+'\n'+method(owner,'@Override public void onPause()')
a=owner.index('        settingsOwner =');b=owner.index('        fragmentView = super.createView(context);',a)
construction=owner[a:b]
if over:
 orig=src/'YumiDashboard.java'
 old=orig.read_text()
 for signature in ['private void bindReleaseStatus()', 'private void bindNowPlaying()', 'private void toggleNowPlaying()', 'void refresh()']:
  assert method(s,signature)==method(old,signature),signature
source=r'''
import java.util.*;
class Check{
 static class Context{}
 static class Handler{
  long now;TreeMap<Long,List<Runnable>> tasks=new TreeMap<>();
  int posts,removes;
  void postDelayed(Runnable r,long delay){tasks.computeIfAbsent(now+delay,k->new ArrayList<>()).add(r);posts++;}
  void removeCallbacks(Runnable r){removes++;for(var l:tasks.values())l.removeIf(x->x==r);tasks.values().removeIf(List::isEmpty);}
  void step(long delta){long until=now+delta;while(!tasks.isEmpty()&&tasks.firstKey()<=until){var e=tasks.pollFirstEntry();now=e.getKey();for(Runnable r:e.getValue())r.run();}now=until;}
  int queued(){return tasks.values().stream().mapToInt(List::size).sum();}
  Runnable next(){return tasks.firstEntry().getValue().get(0);}
 }
 static class View{
  static final int VISIBLE=0,GONE=8;
  boolean attached=false,shown=true;int window=VISIBLE;
  interface OnAttachStateChangeListener{void onViewAttachedToWindow(View v);void onViewDetachedFromWindow(View v);}
  OnAttachStateChangeListener listener;
  View(){onVisibilityChanged(this,VISIBLE);onWindowVisibilityChanged(VISIBLE);}
  void addOnAttachStateChangeListener(OnAttachStateChangeListener l){listener=l;}
  boolean isAttachedToWindow(){return attached;}
  boolean isShown(){return attached&&shown;}
  int getWindowVisibility(){return window;}
  void attach(){attached=true;listener.onViewAttachedToWindow(this);}
  void detach(){attached=false;listener.onViewDetachedFromWindow(this);}
  void show(boolean yes){shown=yes;onVisibilityChanged(this,yes?VISIBLE:GONE);}
  void window(int v){window=v;onWindowVisibilityChanged(v);}
  protected void onVisibilityChanged(View v,int visibility){}
  protected void onWindowVisibilityChanged(int visibility){}
 }
 static class org{static class telegram{static class messenger{
  static class UserConfig{
   static int MAX_ACCOUNT_COUNT=4,selectedAccount;
   static long[] owners={42,77,88,99};
   int account;static UserConfig getInstance(int a){UserConfig c=new UserConfig();c.account=a;return c;}
   long getClientUserId(){return owners[account];}
  }
  static class yumigram{static class style{static class UiStyleManager{static Object getCurrent(){return new Object();}}}}
  static class NotificationCenter{
   static int pluginSettingsRegistered,pluginSettingsUnregistered;
   static NotificationCenter getGlobalInstance(){return new NotificationCenter();}
   void removeObserver(Object x,int event){}
  }
 }}}
 static class YumiDepthOrbitSession{int binds;void bindOwner(int a,long owner,Object style){binds++;}}
 static class YumiSettingsRegistry{static void beginTracking(Object owner){}static void endTracking(Object owner){}}
 static class BaseFragment{
  boolean paused=true,isFinished;int currentAccount;
  public boolean isPaused(){return paused;}
  public void onResume(){paused=false;}public void onPause(){paused=true;}
  public void onFragmentDestroy(){isFinished=true;}
 }
 static class YumiSettingsActivity extends BaseFragment{
  long settingsOwner=42;YumiDashboard dashboard;int errors,updates,chromeRefreshes;
  final YumiDepthOrbitSession depthOrbitSession=new YumiDepthOrbitSession();
  void refreshHubChrome(){chromeRefreshes++;}
  void showSettingsAccountChanged(){errors++;}
  void updateSettingsList(){updates++;}
  // Modal/backup ownership has independent native/source harnesses. This
  // scheduler fixture intentionally models no actual dialogs or documents.
  void retireSettingsDialog(){}
  void retireBackupRequest(){}
  void deliverBackupResult(){}
  void createDashboard(){Context context=new Context();CONSTRUCT}
  OWNER
 }
 static class YumiDashboard extends View{
  YumiSettingsActivity owner;final Handler releaseStatusHandler=new Handler();
  static class SnapshotResolver {void stop(){}}
  SnapshotResolver releaseSnapshots=new SnapshotResolver();
  int release,playing;Runnable reenter;
  void bindReleaseStatus(){release++;if(reenter!=null){Runnable r=reenter;reenter=null;r.run();}}
  void bindNowPlaying(){playing++;}
  // Slot-dialog retirement is independently exercised by its owner fixture.
  void retireSlotDialog(){}
  boolean orbitActive;
  void setDepthOrbitActive(boolean active){orbitActive=active;}
  void refresh(){orbitActive=owner.isDashboardPollingCurrent(this);bindReleaseStatus();bindNowPlaying();}
  YumiDashboard(Context c,YumiSettingsActivity o){owner=o;ATTACH}
  POLL_FIELDS
  POLL_METHODS
 }
 static int checks;
 static void req(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void queue(YumiDashboard d,int expected,String why){req(d.releaseStatusHandler.queued()==expected,why+" queue="+d.releaseStatusHandler.queued());}
 static YumiSettingsActivity make(boolean resumed){
  org.telegram.messenger.UserConfig.selectedAccount=0;org.telegram.messenger.UserConfig.owners[0]=42;
  YumiSettingsActivity o=new YumiSettingsActivity();
  if(resumed)o.onResume();
  o.createDashboard();return o;
 }
 public static void main(String[] args){
  YumiSettingsActivity old=make(true);YumiDashboard d=old.dashboard;d.attach();
  int before=d.release,playing=d.playing;
  old.onPause();d.releaseStatusHandler.step(60000);
  req(!d.orbitActive,"paused owner retires Depth orbit");
  System.out.println("paused attached 60s: release polls="+(d.release-before)+", now playing polls="+(d.playing-playing));
  req(d.release==before&&d.playing==playing,"paused owner does no polling");
  queue(d,0,"paused owner cancels queued work");
  if(!IS_NEW)return;
  // Attached before resume: immediate refresh comes from actual owner
  // onResume and first periodic callback waits the unchanged 1200ms.
  YumiSettingsActivity o=make(false);d=o.dashboard;d.attach();
  queue(d,0,"paused creation/attach no poll");req(d.release==1&&d.playing==1,"initial construction refresh unchanged");
  o.onResume();req(d.release==2&&d.playing==2,"resumed owner refresh one immediate bind");
  req(d.orbitActive && o.depthOrbitSession.binds==1,"resume restores host; initial session owner bound");
  queue(d,1,"exactly one resumed poll");
  d.releaseStatusHandler.step(1199);req(d.release==2,"no earlier tick");d.releaseStatusHandler.step(1);req(d.release==3&&d.playing==3,"same visible interval");
  Runnable stale=d.releaseStatusHandler.next();o.onPause();queue(d,0,"pause removes outstanding task");
  o.onResume();int count=d.release;Runnable fresh=d.releaseStatusHandler.next();
  stale.run();req(d.release==count&&d.releaseStatusHandler.next()==fresh,"stale prior resume callback cannot bind/rearm");
  o.onResume();queue(d,1,"duplicate resume no duplicate timer");
  // Both view and window visibility changes stop then rearm once.
  for(boolean window:new boolean[]{false,true}){
   int h=d.release;Runnable hiddenStale=d.releaseStatusHandler.next();
   if(window)d.window(View.GONE);else d.show(false);
   queue(d,0,"invisible attached dashboard cancels");d.releaseStatusHandler.step(60000);
   req(d.release==h,"invisible owner no hidden binds");
   if(window)d.window(View.VISIBLE);else d.show(true);
   req(d.release==h+1,"visibility recovery immediate refresh");queue(d,1,"single visibility rearm");
   hiddenStale.run();req(d.release==h+1,"stale hidden callback inert");queue(d,1,"stale hidden callback no schedule");
  }
  // A transient detach while owner remains resumed must rearm exactly once.
  int h=d.release;Runnable detached=d.releaseStatusHandler.next();d.detach();queue(d,0,"detached callback removed");
  d.releaseStatusHandler.step(5000);req(d.release==h,"no detached work");
  d.attach();req(d.release==h+1,"reattach refresh immediate");queue(d,1,"reattach exactly one");
  detached.run();req(d.release==h+1,"old attach callback inert");queue(d,1,"old attach no extra queue");
  // Stale account owner is checked before either bind, no selected-account data.
  org.telegram.messenger.UserConfig.selectedAccount=1;h=d.release;d.releaseStatusHandler.step(1200);
  req(d.release==h,"stale selected slot cannot poll");queue(d,0,"stale slot not rescheduled");
  int chrome=o.chromeRefreshes;o.onResume();req(o.errors==1,"existing stale account UX preserved");
  req(o.chromeRefreshes==chrome,"stale account does not rebind localized chrome");
  org.telegram.messenger.UserConfig.selectedAccount=0;o.onResume();queue(d,1,"current owner resume recovers");
  org.telegram.messenger.UserConfig.owners[0]=700;h=d.release;d.releaseStatusHandler.step(1200);
  req(d.release==h,"same slot replacement owner cannot poll");queue(d,0,"reused owner stopped");
  org.telegram.messenger.UserConfig.owners[0]=42;o.onResume();
  // createView replacement cancels old dashboard and identity rejects any stale visibility.
  stale=d.releaseStatusHandler.next();YumiDashboard discarded=d;o.createDashboard();d=o.dashboard;
  queue(discarded,0,"replaced dashboard canceled");h=discarded.release;
  req(!discarded.orbitActive && o.depthOrbitSession.binds==2,"replacement retires old orbit host and rebinds account owner");
  discarded.show(false);discarded.show(true);stale.run();
  req(discarded.release==h,"old dashboard identity no work");queue(discarded,0,"old dashboard can't rearm");
  d.attach();queue(d,1,"new dashboard polls");
  // Reentrant owner pause between status and player binds cannot schedule or
  // call the remaining player binder on the now obsolete polling turn.
  int playerBefore=d.playing;d.reenter=o::onPause;d.releaseStatusHandler.step(1200);
  req(d.playing==playerBefore,"pause during release bind skips stale player bind");queue(d,0,"reentrant pause no rearm");
  o.onResume();Runnable destroyStale=d.releaseStatusHandler.next();h=d.release;
  o.onFragmentDestroy();queue(d,0,"destroy cancels task even if view attached");
  req(!d.orbitActive,"destroy stops Depth orbit even attached");
  d.show(false);d.show(true);destroyStale.run();queue(d,0,"destroyed host cannot rearm");
  req(d.release==h,"destroyed stale callback no work");
  System.out.println("PASS "+checks+" exact dashboard poll/owner lifecycle assertions; synthetic");
 }
}
'''
source=source.replace('CONSTRUCT',construction).replace('  OWNER\n',owner_methods+'\n').replace('ATTACH',attach).replace('  POLL_FIELDS\n',deck_fields+'\n').replace('  POLL_METHODS\n',deck_methods+'\n').replace('IS_NEW','true' if new else 'false')
with tempfile.TemporaryDirectory() as t:
 p=Path(t)/'Check.java';p.write_text(source)
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',t,str(p)],check=True)
 subprocess.run(['java','-cp',t,'Check'],check=True)
