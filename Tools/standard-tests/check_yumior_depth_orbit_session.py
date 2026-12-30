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
enum = (base / 'org/telegram/messenger/yumigram/style/InterfaceStyle.java').read_text()
dashboard = (ui / 'YumiDashboard.java').read_text()
owner = (ui / 'YumiSettingsActivity.java').read_text()
# The hub renderer remains a non-search custom row with ordinary fallback.
assert 'items.add(UItem.asCustom(dashboard));' in owner
assert 'new YumiDepthOrbitPanel(' in dashboard
assert 'addAppearance();' in dashboard and 'owner.openShortcut(action, v)' in dashboard
assert 'owner.isDepthOrbitCurrent(this)' in dashboard
assert '&& settingsQuery.trim().isEmpty()' in owner
assert 'depthOrbitPanel.setHostActive(false)' in dashboard
# Restrict actual binary direct actions to these explicit real registry IDs.
assert 'toggleRegistry("spotify_player")' in panel and 'toggleRegistry("profile_v2")' in panel
assert 'owner.openStylePreview(YumiDepthOrbitSession.STYLES[index])' in panel
assert 'UiStyleManager.setStyle(target)' in panel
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
 public void setContentDescription(CharSequence v){} public void setForeground(Object v){}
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
 'package org.telegram.messenger.yumigram.util; public final class YumiLocale {public static String getString(int v){return "L"+v;}}',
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
  public CharSequence title,subtitle; public int icon; public boolean active,canToggle,canDetails;
  public Item(CharSequence a,CharSequence b,int i,boolean active,boolean toggle,boolean details,CharSequence t,CharSequence d){title=a;subtitle=b;icon=i;this.active=active;canToggle=toggle;canDetails=details;}
 }
 public interface Listener {void onSelected(int i);void onToggle(int i);void onDetails(int i);}
 public Listener listener; public java.util.List<Item> items; public int selected,rebuilds;public boolean reduced,host;
 public void setListener(Listener l){listener=l;} public void setItems(java.util.List<Item> list,int i){items=list;selected=i;rebuilds++;}
 public void setPalette(YumiorTokens t){} public void setReducedMotion(boolean b){reduced=b;}
 public void setHostActive(boolean b){host=b;}
 public void setItemActive(int i,boolean b){items.get(i).active=b;}
 public void setItemSubtitle(int i,CharSequence v){items.get(i).subtitle=v;}
 public void setItemCanToggle(int i,boolean b){items.get(i).canToggle=b;}
}
''',
'org/telegram/ui/YumiSettingsActivity.java': '''
package org.telegram.ui;import org.telegram.messenger.yumigram.style.InterfaceStyle;
public class YumiSettingsActivity {
 public String route;public InterfaceStyle preview;
 void openStylePreview(InterfaceStyle s){preview=s;}
 void openSetting(String s,int t){route=s;}
 void openSetting(String s,int t,String k){route=s+":"+k;}
 void openOrbitPrivacy(){route="privacy";}
 void openOrbitNotifications(){route="notifications";}
 void openThemeSettings(){route="theme";}
}
''',
'org/telegram/ui/YumiDepthOrbitPanel.java': panel,
'org/telegram/ui/YumiDepthOrbitSession.java': session,
'org/telegram/ui/Check.java': '''
package org.telegram.ui;
import android.content.Context;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.messenger.yumigram.style.*;
import org.telegram.ui.Components.yumior.*;
public class Check {
 static int n;static void req(boolean x,String msg){n++;if(!x)throw new AssertionError(msg);}
 static InterfaceStyle T=InterfaceStyle.STANDARD_TELEGRAM,P=InterfaceStyle.MD3_PIXEL,G=InterfaceStyle.LIQUID_GLASS_IOS,Y=InterfaceStyle.YUMI;
 static boolean[] current={true};static int changes;
 static YumiorDepthOrbitView orbit(YumiDepthOrbitPanel p){return (YumiorDepthOrbitView)p.children.get(1);}
 static int active(YumiorDepthOrbitView v){int n=0;for(var i:v.items)if(i.active)n++;return n;}
 public static void main(String[] args){
  YumiDepthOrbitSession s=new YumiDepthOrbitSession();s.bindOwner(0,42,T);
  YumiSettingsActivity owner=new YumiSettingsActivity();YumiorTokens tokens=new YumiorTokens();
  YumiDepthOrbitPanel p=new YumiDepthOrbitPanel(new Context(),owner,s,()->current[0],()->changes++,tokens);
  YumiorDepthOrbitView v=orbit(p);var l=v.listener;
  req(v.items.size()==7&&v.selected==0&&!v.items.get(0).active,"root uses exact actual standard style");
  req(v.items.get(1).active&&!v.items.get(2).active,"actual registry initial states");
  req(!v.items.get(3).canToggle&&!v.items.get(4).canToggle&&!v.items.get(6).canToggle,"route-only not fake switches");
  req(!v.items.get(5).canToggle,"standard motion not overridden");
  int rebuild=v.rebuilds;l.onSelected(1);l.onToggle(1);
  req(!YumiSettingsRegistry.getBoolean("spotify_player")&&!v.items.get(1).active,"direct Spotify switch updates actual state");
  req(v.rebuilds==rebuild,"switch state refresh preserves orbit");
  l.onToggle(2);req(YumiSettingsRegistry.getBoolean("profile_v2")&&v.items.get(2).active,"Profile V2 direct real switch");
  l.onDetails(1);req(owner.route.equals("player:spotify_player"),"real player page");
  l.onDetails(2);req(owner.route.equals("interface:profile_v2"),"real Profile V2 page");
  l.onDetails(3);req(owner.route.equals("privacy"),"real Telegram privacy");
  l.onDetails(4);req(owner.route.equals("notifications"),"real Telegram notifications");
  l.onDetails(6);req(owner.route.equals("theme"),"real native theme route");
  int writes=YumiSettingsRegistry.writes;
  l.onToggle(3);l.onToggle(4);l.onToggle(6);
  req(YumiSettingsRegistry.writes==writes,"route-only draw gestures cannot write settings");
  l.onSelected(0);l.onToggle(0);
  req(UiStyleManager.actual==Y&&v.items.get(0).active&&v.items.get(5).canToggle,"root enables previous/default custom");
  l.onToggle(5);req(UiStyleManager.profile().reducedMotion&&v.reduced&&UiStyleManager.apply==1,"motion actual profile updated");
  l.onToggle(5);req(!UiStyleManager.profile().reducedMotion&&!v.reduced,"motion toggle reverses");
  YumiorStyle.system=false;l.onToggle(0);
  req(UiStyleManager.actual==T&&v.reduced&&!v.items.get(5).canToggle,"standard and system motion preference respected");
  YumiorStyle.system=true;
  l.onDetails(0);req(v.items.size()==4&&v.selected==0&&active(v)==1&&!v.items.get(0).canToggle,"nested current standard exclusive and cannot turn off");
  int styleWrites=UiStyleManager.writes;l.onToggle(0);
  req(UiStyleManager.writes==styleWrites,"active standard down no-op");
  l.onSelected(1);l.onDetails(1);
  req(owner.preview==P&&UiStyleManager.actual==T&&UiStyleManager.writes==styleWrites,"preview is read-only");
  l.onToggle(1);
  req(UiStyleManager.actual==P&&active(v)==1&&v.items.get(1).active&&v.items.get(0).canToggle,"Pixel apply exclusive");
  l.onSelected(2);l.onToggle(2);
  req(UiStyleManager.actual==G&&active(v)==1&&v.items.get(2).active,"Glass replaces Pixel");
  l.onToggle(2);req(UiStyleManager.actual==T&&v.items.get(0).active&&!v.items.get(0).canToggle,"repeat custom toggle resets standard");
  req(p.closeScope(false)&&s.stylesOpen(),"back preview checks nested without mutation");
  req(p.closeScope(true)&&!s.stylesOpen()&&v.items.size()==7,"system back closes nested first");
  l.onToggle(0);req(UiStyleManager.actual==G,"root restores previous explicit custom within session");
  l.onDetails(0);req(v.selected==2,"reopening nested selects actual current");
  current[0]=false;writes=UiStyleManager.writes;l.onToggle(3);l.onDetails(3);
  req(UiStyleManager.writes==writes&&owner.preview==P,"retired view rejects mutations and routes");
  current[0]=true;p.setHostActive(false);req(!v.host,"lifecycle retirement reaches orbit");
  p.closeScope(true);s.bindOwner(1,99,T);
  req(!s.stylesOpen()&&s.selectedIndex()==0&&s.rootToggleTarget(T)==Y,"new account discards previous owner UI state");
  s.bindOwner(1,99,P);s.openStyles(P);s.select(3,7);s.bindOwner(1,99,P);
  req(s.stylesOpen()&&s.selectedIndex()==3,"same owner recreation retains nested selection");
  System.out.println("PASS "+n+" exact Depth panel/session state, route and ownership assertions; synthetic widgets");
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
