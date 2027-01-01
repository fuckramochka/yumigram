#!/usr/bin/env python3
"""Execute actual Depth hub binding/selection/actions with fake widgets and persisted state.

No Android device, real preferences, account, native renderer, or network. The production
Panel and Session sources (and actual InterfaceStyle enum) are compiled unchanged.
"""
import os, re, subprocess, sys, tempfile
from pathlib import Path
root = Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
overlay = Path(sys.argv[2]).resolve() if len(sys.argv)>2 else root
base = root / 'TMessagesProj/src/main/java'
ui = overlay / 'TMessagesProj/src/main/java/org/telegram/ui'
panel = (ui / 'YumiDepthOrbitPanel.java').read_text()
session = (ui / 'YumiDepthOrbitSession.java').read_text()
update_check = (ui / 'YumiorOrbitUpdateCheck.java').read_text()
enum = (base / 'org/telegram/messenger/yumigram/style/InterfaceStyle.java').read_text()
dashboard = (ui / 'YumiDashboard.java').read_text()
owner = (ui / 'YumiSettingsActivity.java').read_text()
# The hub renderer remains a non-search custom row with ordinary fallback.
assert 'items.add(UItem.asCustom(dashboard));' in owner
assert 'new YumiDepthOrbitPanel(' in dashboard
assert 'owner.openShortcut(action, v)' in dashboard and 'YumiSettingsRegistry.activeDashboardFavorites(' in dashboard
assert 'ID_MENU_INTERFACE' in owner and 'ID_THEME' in owner
assert 'owner.isDepthOrbitCurrent(this)' in dashboard
assert '&& settingsQuery.trim().isEmpty()' in owner
assert 'depthOrbitPanel.setHostActive(false)' in dashboard
# Route fixture records navigation at its owner boundary. Also verify each
# real owner destination and guard, so a fake route label alone cannot pass.
def block(src, marker):
    i=src.index(marker); j=src.index('{',i)+1; depth=1
    while depth:
        depth+=(src[j]=='{')-(src[j]=='}');j+=1
    return src[i:j]
routes={
 'openOrbitChatBehavior':'YumiInterfaceSettingsActivity.forChatBehavior()',
 'openOrbitTikTok':'YumiInterfaceSettingsActivity.forTikTok()',
 'openOrbitInterfaceSettings':'new YumiInterfaceSettingsActivity()',
 'openOrbitPrivacy':'new PrivacySettingsActivity()',
 'openOrbitNotifications':'new NotificationsSettingsActivity()',
 'openOrbitAbout':'new YumiAboutActivity()',
 'openOrbitDiagnostics':'new YumiDiagnosticsActivity()',
 'openOrbitDeveloper':'YumiUpdateActivity.forDeveloperActions()',
 'openOrbitFavorites':'new YumiMusicFavoritesActivity()',
 'openThemeSettings':'new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)',
 'openDashboardUpdate':'new YumiUpdateActivity()',
 'openStylePreview':'YumiInterfaceSettingsActivity.forStylePreview(style)',
}
for name,destination in routes.items():
    method=block(owner,'void '+name+'(')
    assert 'isSettingsAccountCurrent()' in method and destination in method,name
shortcut=block(owner,'void openShortcut(')
assert 'isSettingsAccountCurrent()' in shortcut
for value,destination in [(1,'new YumiAiSettingsActivity()'),(3,'new YumiPlayerSettingsActivity()'),(4,'UserBadgeSpan.showGallery'),(5,'new PluginsActivity()')]:
    assert re.search(r'case '+str(value)+r' -> [^;]*'+re.escape(destination),shortcut),value
# Native orbit direct actions must keep the actual registry and style controls.
assert 'toggleRegistry("profile_v2")' in panel
assert 'UiStyleManager.setStyle(' in panel
names = {kind: sorted(set(re.findall(r'R\.' + kind + r'\.(\w+)', panel)))
         for kind in ('string', 'drawable')}
R = 'package org.telegram.messenger; public final class R {' + ''.join(
    'public static final class ' + kind + '{' +
    ''.join('public static final int %s=%d;' % (name, i + 1) for i, name in enumerate(values)) + '}'
    for kind, values in names.items()) + '}'
fixtures = {
'android/content/Context.java': 'package android.content; public class Context {}',
'android/view/Gravity.java': 'package android.view; public class Gravity {public static final int CENTER_VERTICAL=16;}',
'android/view/View.java': '''
package android.view;
public class View {
 public static final int VISIBLE=0,GONE=8; private int vis;
 public interface OnClickListener {void onClick(View v);}
 private OnClickListener listener; public boolean attached=true,shown=true;
 public void setOnClickListener(OnClickListener l){listener=l;}
 public void performClick(){if(listener!=null)listener.onClick(this);}
 public void setVisibility(int v){vis=v;} public int getVisibility(){return vis;}
 public boolean isAttachedToWindow(){return attached;}
 public boolean isShown(){return shown;}
 public void setFocusable(boolean v){} public void setClickable(boolean v){}
 public void setContentDescription(CharSequence v){} public void setForeground(Object v){} public void setEnabled(boolean v){} public boolean isEnabled(){return true;} protected void onDetachedFromWindow(){}
}
''',
'android/widget/LinearLayout.java': '''
package android.widget; import android.view.*; import android.content.*;
public class LinearLayout extends View {
 public static final int VERTICAL=1; public LinearLayout(Context c){}
 public final java.util.ArrayList<View> children=new java.util.ArrayList<>();
 public static class LayoutParams{public static final int MATCH_PARENT=-1,WRAP_CONTENT=-2;}
 public void setOrientation(int v){} public void addView(View v,int w,int h){children.add(v);}
}
''',
'android/widget/TextView.java': '''
package android.widget; import android.view.*; import android.content.*;
public class TextView extends View { public TextView(Context c){} public void setText(CharSequence v){}
 public void setGravity(int v){} public void setPadding(int a,int b,int c,int d){} public void setMinHeight(int v){} }
''',
'org/telegram/messenger/R.java': R,
'org/telegram/messenger/AndroidUtilities.java':
 'package org.telegram.messenger; public final class AndroidUtilities {public static int dp(float v){return Math.round(v);}}',
'org/telegram/messenger/yumigram/util/YumiLocale.java':
 'package org.telegram.messenger.yumigram.util; public final class YumiLocale {public static String getString(int v){return "L"+v;} public static String formatString(String k,int v,Object... args){return "L"+v+java.util.Arrays.toString(args);}}',
'org/telegram/messenger/yumigram/style/InterfaceStyle.java': enum,
'org/telegram/messenger/yumigram/style/UiVariantProfile.java': '''
package org.telegram.messenger.yumigram.style;
public class UiVariantProfile {public final boolean reducedMotion; public UiVariantProfile(boolean b){reducedMotion=b;}
 public UiVariantProfile withReducedMotion(boolean b){return new UiVariantProfile(b);}}
''',
'org/telegram/messenger/yumigram/style/UiStyleManager.java': '''
package org.telegram.messenger.yumigram.style;
public final class UiStyleManager {
 public static InterfaceStyle actual=InterfaceStyle.STANDARD_TELEGRAM; public static int writes,apply;
 public static UiVariantProfile p=new UiVariantProfile(false);
 public static InterfaceStyle getCurrent(){return actual;}
 public static void setStyle(InterfaceStyle target){actual=target;writes++;}
 public static UiVariantProfile profile(){return p;}
 public static void applyProfileChanges(){apply++;}
 public static float scaledTextSize(float n){return n;}
}
''',
'org/telegram/messenger/yumigram/YumiConfig.java': '''
package org.telegram.messenger.yumigram;
import org.telegram.messenger.yumigram.style.*;
public final class YumiConfig {public static void setUiVariantProfile(UiVariantProfile p){UiStyleManager.p=p;}}
''',
'org/telegram/messenger/yumigram/settings/YumiSettingsRegistry.java': '''
package org.telegram.messenger.yumigram.settings;
public final class YumiSettingsRegistry {
 public static final java.util.Map<String,Boolean> db=new java.util.HashMap<>();
 public static int writes,history; public static boolean refuse;
 static {db.put("spotify_player",true);db.put("profile_v2",false);}
 public static Boolean getBoolean(String k){return db.get(k);}
 public static boolean setBoolean(String k,boolean v){writes++;if(refuse)return false;db.put(k,v);return true;}
 public static void recordNamedChange(int title,String b,String a){history++;}
}
''',
'org/telegram/ui/Components/yumior/YumiorTokens.java': '''
package org.telegram.ui.Components.yumior;
public final class YumiorTokens { public int surface,accent; }
''',
'org/telegram/ui/Components/yumior/YumiorStyle.java': '''
package org.telegram.ui.Components.yumior; import android.widget.TextView;
import org.telegram.messenger.yumigram.style.UiStyleManager;
public final class YumiorStyle {
 public static boolean system=true;
 public static boolean motionAllowed(){return system && !UiStyleManager.profile().reducedMotion;}
 public static void text(TextView t,float size,int col,boolean strong){}
 public static Object outlineFeedback(int a,int b,int r){return null;}
}
''',
'org/telegram/ui/Components/yumior/YumiorDepthOrbitView.java': '''
package org.telegram.ui.Components.yumior; import android.view.View;import android.content.Context;
public final class YumiorDepthOrbitView extends View {
 public YumiorDepthOrbitView(Context c) {}
 public static class Item {
  public CharSequence title,subtitle,toggleLabel,detailsLabel; public int icon; public boolean active,canToggle,canDetails,routeOnly;
  public Item(CharSequence a,CharSequence b,int i,boolean active,boolean toggle,boolean details,CharSequence t,CharSequence d){this(a,b,i,active,toggle,details,t,d,false);}
  public Item(CharSequence a,CharSequence b,int i,boolean active,boolean toggle,boolean details,CharSequence t,CharSequence d,boolean route){title=a;subtitle=b;icon=i;this.active=active;canToggle=toggle;canDetails=details;routeOnly=route;toggleLabel=t;detailsLabel=d;}
 }
 public interface Listener {void onSelected(int i);void onToggle(int i);void onDetails(int i);}
 public Listener listener; public java.util.List<Item> items; public int selected,rebuilds,depth,updateStarts,updateFinishes; public boolean reduced,host,checking,updateSuccess; public Runnable back; public CharSequence backDescription,layerTitle;
 public void setListener(Listener l){listener=l;} public void setItems(java.util.List<Item> list,int i){items=list;selected=i;rebuilds++;}
 public void setLayer(java.util.List<Item> list,int i,int d,Runnable back){this.depth=d;this.back=back;setItems(list,i);}
 public void setBackAction(Runnable r){back=r;} public void setBackDescription(CharSequence d){backDescription=d;} public void setLayerTitle(CharSequence title){layerTitle=title;}
 public void setUpdateChecking(boolean checking){this.checking=checking;if(checking)updateStarts++;}
 public void finishUpdateCheck(boolean success){checking=false;updateSuccess=success;updateFinishes++;}
 public void setPalette(YumiorTokens t){} public void setReducedMotion(boolean b){reduced=b;}
 public void setHostActive(boolean b){host=b;}
 public void setItemActive(int i,boolean b){items.get(i).active=b;}
 public void setItemSubtitle(int i,CharSequence v){items.get(i).subtitle=v;}
 public void setItemCanToggle(int i,boolean b){items.get(i).canToggle=b;}
 public void setItemLabels(int i,CharSequence down,CharSequence up){items.get(i).toggleLabel=down;items.get(i).detailsLabel=up;}
}
''',
'org/telegram/ui/YumiSettingsActivity.java': '''
package org.telegram.ui;import org.telegram.messenger.yumigram.style.InterfaceStyle;
public class YumiSettingsActivity {
 public String route,updateResult;public boolean updateError;public InterfaceStyle preview; public int routeCalls, shortcut, manualUpdate,updateResults;
 void showOrbitUpdateResult(String text,boolean error){updateResult=text;updateError=error;updateResults++;}
 void openShortcut(int n,android.view.View source){shortcut=n;route="shortcut:"+n;routeCalls++;}
 void openOrbitFavorites(){route="favorites";routeCalls++;}
 void openOrbitChatBehavior(){route="chat";routeCalls++;}
 void openOrbitTikTok(){route="tiktok";routeCalls++;}
 void openOrbitInterfaceSettings(){route="interface";routeCalls++;}
 void openOrbitReset(){route="reset";routeCalls++;}
 void openOrbitDiagnostics(){route="diagnostics";routeCalls++;}
 void openOrbitAbout(){route="about";routeCalls++;}
 void openOrbitDeveloper(){route="developer";routeCalls++;}
 void openOrbitBackup(){route="backup";routeCalls++;}
 void openOrbitHistory(){route="history";routeCalls++;}
 void openDashboardUpdate(){route="update";manualUpdate++;routeCalls++;}
 void openStylePreview(InterfaceStyle s){preview=s;}
 void openSetting(String s,int t){route=s;}
 void openSetting(String s,int t,String k){route=s+":"+k;}
 void openOrbitPrivacy(){route="privacy";}
 void openOrbitNotifications(){route="notifications";}
 void openThemeSettings(){route="theme";}
}
''',
'org/telegram/messenger/yumigram/update/YumiUpdateManager.java': '''
package org.telegram.messenger.yumigram.update;
public class YumiUpdateManager {
 public static final String CURRENT_VERSION="synthetic-installed";
 public interface CheckCallback {void onSuccess(UpdateInfo info,boolean hasUpdate);void onError(String error);}
 public static class UpdateInfo {public final String tagName;public UpdateInfo(String tag){tagName=tag;}}
 public static int calls; public static CheckCallback callback;
 public static void checkUpdate(boolean manual,CheckCallback cb){if(!manual)throw new AssertionError("update must be manual");calls++;callback=cb;}
}
''',
'org/telegram/ui/YumiorOrbitUpdateCheck.java': update_check,
'org/telegram/ui/YumiDepthOrbitPanel.java': panel,
'org/telegram/ui/YumiDepthOrbitSession.java': session,
'org/telegram/ui/Check.java': '''
package org.telegram.ui;
import android.content.Context;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.messenger.yumigram.style.*;
import org.telegram.ui.Components.yumior.*;
public class Check {
 static int n;static void req(boolean x,String msg){n++;if(!x)throw new AssertionError(msg);}
 static InterfaceStyle T=InterfaceStyle.STANDARD_TELEGRAM,P=InterfaceStyle.MD3_PIXEL,G=InterfaceStyle.LIQUID_GLASS_IOS,Y=InterfaceStyle.YUMI;
 static boolean[] current={true};static int changes;
 static YumiorDepthOrbitView orbit(YumiDepthOrbitPanel p){
  for (var child:p.children) if(child instanceof YumiorDepthOrbitView) return (YumiorDepthOrbitView)child;
  throw new AssertionError("native orbit not attached");
 }
 static int active(YumiorDepthOrbitView v){int n=0;for(var i:v.items)if(i.active)n++;return n;}
 static void group(YumiorDepthOrbitView v,int index,int count,int depth){
  req(v.items.get(index).routeOnly && v.items.get(index).canToggle,"group down is route action");
  req(!v.items.get(index).active,"group is not a synthetic boolean setting");
  v.listener.onSelected(index);v.listener.onToggle(index);
  req(v.items.size()==count&&v.depth==depth,"group opens correct child orbit");
 }
 static void back(YumiorDepthOrbitView v,int count,int depth,int selected){
  req(v.back!=null,"back accessible in child");
  req(v.layerTitle!=null&&!v.layerTitle.toString().isBlank(),"contextual layer title");
  req(v.backDescription!=null&&!v.backDescription.toString().isEmpty(),"contextual Back description is available");
  v.back.run();
  req(v.items.size()==count&&v.depth==depth&&v.selected==selected,"back restores parent selection");
 }
 public static void main(String[] args){
  YumiDepthOrbitSession s=new YumiDepthOrbitSession();s.bindOwner(0,42,T);
  YumiSettingsActivity owner=new YumiSettingsActivity();YumiorTokens tokens=new YumiorTokens();
  YumiDepthOrbitPanel p=new YumiDepthOrbitPanel(new Context(),owner,s,()->current[0],()->changes++,tokens);
  YumiorDepthOrbitView v=orbit(p);var l=v.listener;
  p.setHostActive(true);
  req(v.items.size()==3&&v.selected==0&&v.depth==0,"three root categories");
  req(active(v)==0,"root categories are not active toggles");
  req(!p.closeScope(false),"root does not intercept system back");
  l.onDetails(0);req(v.items.size()==3,"up on root no-op");
  group(v,0,6,1);
  req(v.items.stream().allMatch(i->!i.active&&i.routeOnly),"function routes are not dummy settings");
  l.onToggle(0);req(owner.route.equals("shortcut:5"),"plugins opens existing plugin page");
  l.onToggle(1);req(owner.route.equals("shortcut:1"),"AI opens real AI page");
  l.onToggle(2);req(owner.route.equals("chat"),"real chat behavior settings");
  l.onToggle(3);req(owner.route.equals("tiktok"),"real TikTok settings");
  l.onToggle(4);req(owner.route.equals("privacy"),"real Telegram privacy");
  l.onToggle(5);req(owner.route.equals("notifications"),"real Telegram notifications");
  int writes=YumiSettingsRegistry.writes;
  req(writes==0,"route-only actions never mutate boolean config");
  l.onSelected(5);
  back(v,3,0,0);
  group(v,1,6,1);
  req(!v.items.get(0).routeOnly&&!v.items.get(0).active,"Profile V2 real binary initially off");
  req(!v.items.get(0).canDetails,"Profile V2 upward gesture disabled");
  int rebuild=v.rebuilds;
  String priorRoute=owner.route;
  l.onDetails(0);req(owner.route.equals(priorRoute)&&v.rebuilds==rebuild,"profile up does nothing at route boundary");
  l.onToggle(0);req(YumiSettingsRegistry.getBoolean("profile_v2")&&v.items.get(0).active,"profile down on");
  l.onToggle(0);req(!YumiSettingsRegistry.getBoolean("profile_v2")&&!v.items.get(0).active,"profile down off");
  req(v.rebuilds==rebuild,"switch updates state without resetting wheel");
  YumiSettingsRegistry.refuse=true;
  l.onToggle(0);req(!YumiSettingsRegistry.getBoolean("profile_v2")&&!v.items.get(0).active,"rejected write remains real state");
  YumiSettingsRegistry.refuse=false;
  req(!v.items.get(4).canToggle,"standard style reduced motion not overridden");
  l.onToggle(2);req(owner.route.equals("shortcut:3"),"player down opens real player settings");
  l.onToggle(3);req(owner.route.equals("theme"),"theme route");
  l.onToggle(5);req(owner.route.equals("shortcut:4"),"badges route");
  group(v,1,5,2);
  req(v.selected==0&&active(v)==1&&v.items.get(0).active&&!v.items.get(0).canToggle,"style exclusive current Standard not off-able");
  req(v.items.subList(0,4).stream().allMatch(i->i.routeOnly),"styles use explicit command semantics, no fake on/off");
  req(v.items.get(1).toggleLabel.equals("L"+R.string.YumiApplyInterfaceStyle),"inactive alternate style action says Apply");
  int styleWrites=UiStyleManager.writes;
  l.onToggle(0);req(UiStyleManager.writes==styleWrites,"active standard down no-op");
  l.onSelected(1);l.onDetails(1);req(owner.preview==P&&UiStyleManager.actual==T&&UiStyleManager.writes==styleWrites,"style up previews without mutation");
  l.onToggle(1);req(UiStyleManager.actual==P&&active(v)==1&&v.items.get(1).active,"Pixel applies exclusive");
  req(v.items.get(1).toggleLabel.equals("L"+R.string.Disable)&&v.items.get(0).toggleLabel.equals("L"+R.string.YumiApplyInterfaceStyle),"current style action label updates and standard remains Apply");
  l.onSelected(2);l.onToggle(2);req(UiStyleManager.actual==G&&active(v)==1&&v.items.get(2).active,"Glass replaces Pixel");
  l.onToggle(2);req(UiStyleManager.actual==T&&v.items.get(0).active&&active(v)==1,"repeat custom returns to Standard");
  l.onToggle(3);req(UiStyleManager.actual==Y&&active(v)==1,"Yumi style applies exclusive");
  int writesBeforeSettings=UiStyleManager.writes;
  req(v.items.get(4).routeOnly&&!v.items.get(4).canDetails,"interface settings not style");
  l.onDetails(4);req(owner.preview==P,"interface route up does not preview");
  l.onToggle(4);req(owner.route.equals("interface")&&UiStyleManager.writes==writesBeforeSettings&&active(v)==1,"fifth route opens real interface settings without mutation");
  req(p.closeScope(false)&&v.depth==2,"system back can inspect without mutation");
  req(p.closeScope(true)&&v.depth==1&&v.selected==1,"system back closes one layer");
  l.onToggle(4);req(UiStyleManager.profile().reducedMotion&&v.reduced&&UiStyleManager.apply==1,"reduced motion stored, actual view suppresses motion");
  l.onToggle(4);req(!UiStyleManager.profile().reducedMotion&&!v.reduced,"reduced motion reversible");
  YumiorStyle.system=false;group(v,1,5,2);req(v.reduced,"system reduced motion honored on layer change");YumiorStyle.system=true;
  back(v,6,1,1);
  l.onSelected(2);
  back(v,3,0,1);
  group(v,0,6,1);req(v.selected==5,"previous function selection remembered");
  back(v,3,0,0);
  group(v,1,6,1);req(v.selected==2,"previous visual selection remembered");
  back(v,3,0,1);
  group(v,2,6,1);
  l.onToggle(1);req(owner.route.equals("diagnostics"),"diagnostics route");
  l.onToggle(2);req(owner.route.equals("about"),"about route");
  l.onToggle(3);req(owner.route.equals("developer"),"developer route");
  group(v,4,2,2);
  l.onToggle(0);req(owner.route.equals("backup"),"backup route via Data");
  l.onToggle(1);req(owner.route.equals("reset"),"reset route via Data");
  l.onSelected(1);back(v,6,1,4);
  group(v,4,2,2);req(v.selected==1,"Data selection retained");
  back(v,6,1,4);
  l.onToggle(5);req(owner.route.equals("history"),"history route");
  // Actual panel and update controller, fake network only: no fabricated update signal.
  req(YumiUpdateManager.calls==0&&owner.updateResults==0,"navigation never starts update");
  l.onDetails(0);req(owner.route.equals("update")&&YumiUpdateManager.calls==0,"up opens manual update page without request");
  l.onToggle(0);req(v.checking&&YumiUpdateManager.calls==1&&owner.updateResults==0&&v.items.get(0).canToggle,"down starts real check feedback; action geometry remains stable");
  var pending=YumiUpdateManager.callback;
  l.onToggle(0);req(YumiUpdateManager.calls==1,"duplicate callback cannot dispatch duplicate request");
  pending.onSuccess(new YumiUpdateManager.UpdateInfo("synthetic-next"),true);
  req(!v.checking&&v.updateSuccess&&v.updateFinishes==1&&owner.updateResults==1&&!owner.updateError&&owner.updateResult.contains("synthetic-next"),"available result alone creates success feedback");
  req(v.items.get(0).canToggle&&"synthetic-next".contentEquals(v.items.get(0).subtitle),"true version displayed and control restored");
  pending.onError("late");req(owner.updateResults==1,"duplicate old callback suppressed");
  l.onToggle(0);YumiUpdateManager.callback.onSuccess(new YumiUpdateManager.UpdateInfo("same"),false);
  req(!v.checking&&!v.updateSuccess&&v.updateFinishes==2&&owner.updateResults==2&&!owner.updateError,"no update slows without success burst");
  l.onToggle(0);YumiUpdateManager.callback.onError("synthetic-error");
  req(!v.checking&&v.updateFinishes==2&&owner.updateResults==3&&owner.updateError&&v.items.get(0).canToggle,"failure is not reported as no update");
  l.onToggle(0);pending=YumiUpdateManager.callback;
  back(v,3,0,2);
  pending.onSuccess(new YumiUpdateManager.UpdateInfo("late"),true);
  req(owner.updateResults==3&&!v.checking,"back retires check presentation; late result cannot affect root");
  group(v,2,6,1);l.onToggle(0);pending=YumiUpdateManager.callback;
  p.setHostActive(false);pending.onSuccess(new YumiUpdateManager.UpdateInfo("late-hidden"),true);
  req(owner.updateResults==3&&!v.checking&&!v.host&&v.items.get(0).canToggle,"hidden owner retires animation and callback");
  p.setHostActive(true);
  l.onToggle(0);pending=YumiUpdateManager.callback;
  p.onDetachedFromWindow();pending.onError("late-detached");
  req(owner.updateResults==3&&!v.checking,"detach retires checking callback");
  // Visibility can retire the callback before the dashboard pause notification arrives.
  l.onToggle(0);pending=YumiUpdateManager.callback;
  p.shown=false;pending.onSuccess(new YumiUpdateManager.UpdateInfo("hidden-result"),true);
  req(owner.updateResults==3,"hidden owner suppresses actual result even before explicit pause");
  p.shown=true;p.setHostActive(true);
  req(!v.checking&&v.items.get(0).canToggle&&YumiUpdateManager.CURRENT_VERSION.contentEquals(v.items.get(0).subtitle),"retired-but-hidden result restores presentation on resume");
  current[0]=false;priorRoute=owner.route;writes=YumiSettingsRegistry.writes;
  l.onToggle(1);l.onDetails(0);l.onSelected(3);
  req(YumiSettingsRegistry.writes==writes&&owner.route.equals(priorRoute),"retired callbacks cannot mutate or open another owner");
  current[0]=true;p.setHostActive(false);req(!v.host,"lifecycle retirement reaches native orbit");
  s.bindOwner(1,99,T);req(s.depth()==0&&s.selectedIndex()==0,"replacement account resets all layers");
  s.openScope(YumiDepthOrbitSession.Scope.VISUAL,T);s.select(3,6);s.bindOwner(1,99,T);
  req(s.depth()==1&&s.selectedIndex()==3,"same owner recreation preserves layer selection");
  System.out.println("PASS "+n+" exact Layered Depth panel/session state, route and ownership assertions; synthetic widgets");
 }
}
'''
}
with tempfile.TemporaryDirectory() as d:
    d=Path(d)
    files=[]
    for name,text in fixtures.items():
        p=d/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(text);files.append(str(p))
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',str(d),*files], check=True)
    subprocess.run(['java','-cp',str(d),'org.telegram.ui.Check'],check=True)
