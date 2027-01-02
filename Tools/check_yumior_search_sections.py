"""Drive actual hub fillItems route/group construction; synthetic metadata only."""
from pathlib import Path
from tempfile import TemporaryDirectory
import re,subprocess
ui=Path(__file__).resolve().parents[1]/"TMessagesProj/src/main/java/org/telegram/ui"
src=(ui/"YumiSettingsActivity.java").read_text()
presentation=(ui/"YumiSettingsPresentation.java").read_text().replace("package org.telegram.ui;","")
def block(marker):
 start=src.index(marker); i=src.index("{",start); depth=1
 for j in range(i+1,len(src)):
  if src[j]=="{":depth+=1
  if src[j]=="}":
   depth-=1
   if depth==0:return src[start:j+1]
 raise AssertionError(marker)
fill=block("protected void fillItems(").replace("com.exteragram.messenger.plugins.models.SettingItem","SettingItem")
methods=fill+"\n"+block("private static void insertSearchSectionHeader(")+"\n"+block("private static boolean isResetSearchIntent(")+"\n"+block("private void addResettableHeader(")
click=block("protected void onClick(")
click_guard=click[click.index('{')+1:click.index("        if (item.object instanceof PluginSettingSearchResult result)")]
reset_case=click[click.index('case ID_RESET:'):click.index('case ID_CHAT_BEHAVIOR:')]
methods+="\nvoid clickReset(UItem item){"+click_guard+"switch(item.id){"+reset_case+"}}"

constants="\n".join(re.findall(r"private static final int ID_\w+[^;]*;",src))
def res(kind):
 names=sorted(set(re.findall(r"R\."+kind+r"\.(\w+)",methods)))
 return "static class "+kind+" {"+"".join(f"static final int {name}={i+1};" for i,name in enumerate(names))+"}"
r="static class R {"+res("string")+res("drawable")+"}"
java='''
import java.util.*;
public class HubSections {
 CONSTANTS
 RESOURCES
 static String getString(int label){return "s"+label;}
 static class YumiLocale {static String getString(int label){return HubSections.getString(label);}}
 static class UniversalAdapter {}
 static class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 static class UItem {
   int id,icon;String text,value;Object object;boolean header,reset,shadow,red;
   java.util.function.Consumer<View> callback;
   static UItem asGraySection(CharSequence title,CharSequence action,java.util.function.Consumer<View> callback){var r=asGraySection(title.toString());r.reset=true;r.callback=callback;return r;}
   static UItem asGraySection(String title){var r=new UItem();r.text=title;r.header=true;return r;}
   static UItem asButton(int id,String title,String value){var r=new UItem();r.id=id;r.text=title;r.value=value;return r;}
   static UItem asButton(int id,int icon,String title){return asButton(id,icon,title,null);}
   static UItem asButton(int id,int icon,String title,String value){var r=asButton(id,title,value);r.icon=icon;return r;}
   static UItem asCustom(Object object){var r=new UItem();r.object=object;return r;}
   static UItem asShadow(String title){var r=new UItem();r.text=title;r.shadow=true;return r;}
   UItem red(){red=true;return this;}
 }
 static class YumiSettingsRegistry {
   record EntryData() {}
   static class Entry{final String section,key;final int title;Entry(String section,int i){this.section=section;key=section+i;title=1000+i;}}
   static final List<Entry> all=List.of(new Entry("interface",0),new Entry("player",1),new Entry("ai",2),new Entry("updates",3));
   static List<Entry> matches=new ArrayList<>();
   static List<Entry> entries(){return all;}
   static List<Entry> search(String q){return matches;}
   static Boolean getBoolean(String k){return !k.equals("player1");}
   static boolean matches(String q,String terms){return terms.contains("HIT");}
 }
 static class YumiDashboard {static String style(){return "current";}boolean isFavorite(String k){return k.equals("player1");}}
 static class YumiUpdateManager {static String CURRENT_VERSION="exact-version";}
 static class MenuItemRecord {String text;MenuItemRecord(String s){text=s;}String getText(){return text;}int getIconResId(){return 0;}}
 static class Plugin {
   String name;boolean enabled;Plugin(String n,boolean e){name=n;enabled=e;}String getName(){return name;}boolean isEnabled(){return enabled;}
 }
 static class SettingItem {String title;SettingItem(String s){title=s;}}
 static class PluginsConstants {static class MenuItemTypes {static final int MAIN_MENU=1;}}
 static class MenuContextBuilder {static MenuContextBuilder from(Object o){return new MenuContextBuilder();}Object build(){return this;}}
 static class PluginsController {
   static final PluginsController instance=new PluginsController();
   List<MenuItemRecord> menu=new ArrayList<>();
   Map<String,Plugin> plugins=new LinkedHashMap<>();
   Map<String,List<SettingItem>> settings=new LinkedHashMap<>();
   int menuReads,settingReads;
   static PluginsController getInstance(){return instance;}
   List<MenuItemRecord> getMenuItemsForLocation(int where,Object scope){menuReads++;return menu;}
   Map<String,Plugin> getPlugins(){return plugins;}
   Map<String,List<SettingItem>> getSettings(){settingReads++;return settings;}
 }
 record PluginSettingSearchResult(Plugin plugin,String title,String target){}
 String settingsQuery="";
 YumiSettingsPresentation presentation=new YumiSettingsPresentation();
 YumiDashboard dashboard=new YumiDashboard();
 List<MenuItemRecord> pluginMenuItems=new ArrayList<>();
 List<PluginSettingSearchResult> pluginSettingResults=new ArrayList<>();
 Set<Integer> routeMatches=new HashSet<>();
 boolean matches(String terms,int label){return settingsQuery.trim().isEmpty()||routeMatches.contains(label);}
 String getPluginSettingTitle(SettingItem s){return s.title;}
 String getPluginSettingDetails(SettingItem s){return "";}
 String getPluginSettingTarget(SettingItem s){return "target:"+s.title;}
 String getPluginSettingCurrentValue(Plugin p,SettingItem s){return null;}
 void recordPluginIndexFailure(String reason){throw new AssertionError(reason);}
 boolean accountCurrent=true;int resetSectionCalls,resetAllCalls;
 boolean isSettingsAccountCurrent(){return accountCurrent;}
 void showSettingsAccountChanged(){}
 void confirmResetSection(String scope){resetSectionCalls++;}
 void openOrbitReset(){resetAllCalls++;}
 METHODS
 static int checks;
 static void check(boolean okay,String msg){checks++;if(!okay)throw new AssertionError(msg);}
 static List<Integer> contents(ArrayList<UItem> list){return list.stream().filter(i->!i.header&&!i.shadow).map(i->i.id).toList();}
 static void group(ArrayList<UItem> expected,int label,int... ids){
   expected.add(UItem.asGraySection(getString(label)));
   for(int id:ids){var i=new UItem();i.id=id;expected.add(i);}
 }
 static void compare(ArrayList<UItem> actual,ArrayList<UItem> expected,String where){
   check(actual.size()==expected.size(),where+" size "+actual.size()+" expected "+expected.size());
   for(int i=0;i<actual.size();i++){
      UItem a=actual.get(i),e=expected.get(i);
      check(a.header==e.header && a.shadow==e.shadow && a.id==e.id && (!e.header||a.text.equals(e.text)),where+" row "+i+" label "+a.text+" id "+a.id);
      check(!a.reset,where+" no reset action in search");
      if(a.header)check(i+1<actual.size()&&!actual.get(i+1).header,where+" no empty group");
   }
 }
 public static void main(String[] args){
   int[] matchHeaders={R.string.YumiMenuInterface,R.string.YumiMusicShort,R.string.YumiMenuAI,R.string.YumiMenuUpdate};
   // Exhaust all independent present/absent registry and navigation/plugin groups.
   for(int mask=0;mask<512;mask++){
      var h=new HubSections();h.presentation.setSearchOpen(true);h.settingsQuery="query";
      var ctl=PluginsController.instance;
      ctl.menu.clear();ctl.settings.clear();ctl.plugins.clear();ctl.menuReads=ctl.settingReads=0;
      YumiSettingsRegistry.matches.clear();
      for(int i=0;i<4;i++)if((mask&(1<<i))!=0)YumiSettingsRegistry.matches.add(YumiSettingsRegistry.all.get(i));
      if((mask&16)!=0){h.routeMatches.add(R.string.YumiMenuInterface);h.routeMatches.add(R.string.YumiMusicFavorites);}
      if((mask&32)!=0){h.routeMatches.add(R.string.YumiMenuAI);h.routeMatches.add(R.string.YumiSectionPlugins);}
      if((mask&64)!=0){h.routeMatches.add(R.string.YumiMenuUpdate);h.routeMatches.add(R.string.YumiStorageBackup);}
      var excluded=new MenuItemRecord("other");
      var menu=new MenuItemRecord("menu HIT");
      ctl.menu.add(excluded);if((mask&128)!=0)ctl.menu.add(menu);
      var active=new Plugin("active",true);var disabled=new Plugin("disabled",false);
      ctl.plugins.put("active",active);ctl.plugins.put("disabled",disabled);
      var pluginHit=new SettingItem("setting HIT");
      ctl.settings.put("active",(mask&256)!=0?List.of(new SettingItem("other"),pluginHit):List.of(new SettingItem("other")));
      ctl.settings.put("disabled",List.of(new SettingItem("never HIT")));
      ArrayList<UItem> actual=new ArrayList<>(),expected=new ArrayList<>();
      h.fillItems(actual,new UniversalAdapter());
      for(int i=0;i<4;i++)if((mask&(1<<i))!=0)group(expected,matchHeaders[i],100+i);
      if((mask&16)!=0)group(expected,R.string.YumiPersonalGroup,ID_MENU_INTERFACE,ID_MENU_FAVORITES);
      if((mask&32)!=0)group(expected,R.string.YumiToolsGroup,ID_MENU_AI,ID_PLUGINS);
      if((mask&384)==384)group(expected,R.string.YumiSectionPlugins,ID_PLUGIN_MENU_START+1,ID_PLUGIN_SETTING_START);
      else if((mask&128)!=0)group(expected,R.string.YumiSectionPlugins,ID_PLUGIN_MENU_START+1);
      else if((mask&256)!=0)group(expected,R.string.YumiSectionPlugins,ID_PLUGIN_SETTING_START);
      if((mask&64)!=0)group(expected,R.string.YumiSystemGroup,ID_MENU_UPDATE,ID_BACKUPS);
      if(mask==0)expected.add(UItem.asShadow(getString(R.string.YumiSettingsNoResults)));
      compare(actual,expected,"mask "+mask);
      for(UItem a:actual){
         if(a.id>=100&&a.id<104)check(a.object==YumiSettingsRegistry.all.get(a.id-100),"registry identity");
         if(a.id==ID_PLUGIN_MENU_START+1)check(a.object==menu,"menu identity/index preserved");
         if(a.id==ID_PLUGIN_SETTING_START)check(a.object instanceof PluginSettingSearchResult r&&r.plugin==active&&r.target.equals("target:setting HIT"),"actual plugin result identity");
         if(a.id==ID_MENU_UPDATE)check(YumiUpdateManager.CURRENT_VERSION.equals(a.value),"search release version still shown");
      }
   }
   var h=new HubSections();h.presentation.setSearchOpen(true);h.settingsQuery="reset";
   h.routeMatches.add(R.string.YumiResetAll);
   var ctl=PluginsController.instance;ctl.menu.clear();ctl.settings.clear();YumiSettingsRegistry.matches.clear();
   var list=new ArrayList<UItem>();h.fillItems(list,new UniversalAdapter());
   check(list.size()==2&&list.get(0).text.equals(getString(R.string.YumiSystemGroup))&&!list.get(0).reset&&list.get(1).id==ID_RESET&&list.get(1).red,"deliberate reset search only");
   h.settingsQuery="query";list.clear();h.fillItems(list,new UniversalAdapter());check(list.size()==1&&list.get(0).shadow,"no accidental reset for generic search");
   // New searchable native routes use exact IDs, real labels and grouping.
   int[] labels={R.string.YumiTideAccentTheme,R.string.YumiOrbitChatBehavior,R.string.YumiSectionTikTok,R.string.PrivacySettings,R.string.NotificationsAndSounds,R.string.YumiActionsTitle};
   int[] ids={ID_THEME,ID_CHAT_BEHAVIOR,ID_TIKTOK,ID_NATIVE_PRIVACY,ID_NATIVE_NOTIFICATIONS,ID_DEVELOPER_BUILDS};
   int[] groups={R.string.YumiPersonalGroup,R.string.YumiToolsGroup,R.string.YumiToolsGroup,R.string.YumiToolsGroup,R.string.YumiToolsGroup,R.string.YumiSystemGroup};
   h.settingsQuery="native";YumiSettingsRegistry.matches.clear();
   for(int mask=1;mask<64;mask++){
      h.routeMatches.clear();list.clear();ArrayList<UItem> expected=new ArrayList<>();
      for(int i=0;i<labels.length;i++)if((mask&(1<<i))!=0)h.routeMatches.add(labels[i]);
      int previous=-1;
      for(int i=0;i<ids.length;i++)if((mask&(1<<i))!=0){if(groups[i]!=previous){expected.add(UItem.asGraySection(getString(groups[i])));previous=groups[i];}var row=new UItem();row.id=ids[i];expected.add(row);}
      h.fillItems(list,new UniversalAdapter());compare(list,expected,"native route mask "+mask);
   }
   List<Integer> rows=List.of(ID_MENU_INTERFACE,ID_MENU_PLAYER,ID_MENU_FAVORITES,ID_THEME,ID_BADGES,ID_MENU_AI,ID_PLUGINS,ID_CHAT_BEHAVIOR,ID_TIKTOK,ID_NATIVE_PRIVACY,ID_NATIVE_NOTIFICATIONS,ID_MENU_UPDATE,ID_DIAGNOSTICS,ID_DEVELOPER_BUILDS,ID_EXTERAGRAM_ATTRIBUTION,ID_BACKUPS,ID_HISTORY,ID_RESET);
   List<Integer> safeRows=rows.subList(0,rows.size()-1);
   h.settingsQuery="";list.clear();ctl.menuReads=ctl.settingReads=0;h.fillItems(list,new UniversalAdapter());
   check(list.stream().noneMatch(i->i.object==h.dashboard),"empty visible search never retains active dashboard");
   check(contents(list).equals(safeRows),"empty search retains ordinary routes, no destructive Reset All");
   check(list.stream().filter(i->i.header&&i.reset).count()==0,"empty search no destructive reset sections");
   h.presentation.setSearchOpen(false);list.clear();h.fillItems(list,new UniversalAdapter());
   check(list.size()==1&&list.get(0).object==h.dashboard,"orbit home contains only actual dashboard");
   check(h.pluginMenuItems.isEmpty()&&h.pluginSettingResults.isEmpty(),"compact home retires stale plugin search results");
   check(h.presentation.setListMode(true),"explicit All settings switch");
   list.clear();h.fillItems(list,new UniversalAdapter());
   check(list.get(0).object==h.dashboard,"All settings retains legacy dashboard/pins");
   check(list.stream().filter(i->i.header&&i.reset).count()==3&&list.stream().filter(i->i.header).count()==3,"normal reset groups unchanged in fallback");
   List<Integer> full=new ArrayList<>();full.add(0);full.addAll(rows);
   check(contents(list).equals(full),"normal old+new route order preserved in fallback");
   check(ctl.menuReads==0&&ctl.settingReads==0,"empty and normal home doesn't enumerate plugins");
   var header=list.stream().filter(i->i.header&&i.reset).findFirst().orElseThrow();
   var reset=list.stream().filter(i->i.id==ID_RESET).findFirst().orElseThrow();
   var view=new View();
   header.callback.accept(view);h.clickReset(reset);
   check(h.resetSectionCalls==1&&h.resetAllCalls==1,"full list real reset routes admitted");
   view.attached=false;header.callback.accept(view);check(h.resetSectionCalls==1,"detached stale header rejected");
   view.attached=true;h.accountCurrent=false;header.callback.accept(view);h.clickReset(reset);
   check(h.resetSectionCalls==1&&h.resetAllCalls==1,"stale account reset routes rejected");
   h.accountCurrent=true;h.presentation.setListMode(false);header.callback.accept(view);h.clickReset(reset);
   check(h.resetSectionCalls==1&&h.resetAllCalls==1,"Orbit rejects stale list reset routes");
   h.presentation.setListMode(true);
   h.presentation.setSearchOpen(true);list.clear();h.fillItems(list,new UniversalAdapter());
   header.callback.accept(view);h.clickReset(reset);
   check(h.resetSectionCalls==1&&h.resetAllCalls==1,"empty search rejects stale reset");
   h.settingsQuery="reset";h.clickReset(reset);header.callback.accept(view);
   check(h.resetAllCalls==2&&h.resetSectionCalls==1,"explicit reset query only allows confirmed Reset All route");
   h.settingsQuery="";
   check(contents(list).equals(safeRows)&&list.stream().noneMatch(i->i.object==h.dashboard),"search over list temporarily hides dashboard");
   h.presentation.setSearchOpen(false);list.clear();h.fillItems(list,new UniversalAdapter());
   check(contents(list).equals(full),"collapse restores All settings list");
   System.out.println("PASS: "+checks+" exact hub grouping, navigation identity and normal-home assertions");
 }
}
'''.replace("CONSTANTS",constants).replace("RESOURCES",r).replace("METHODS",methods)
with TemporaryDirectory() as t:
 p=Path(t)/"HubSections.java";p.write_text(java+"\n"+presentation)
 subprocess.run(["javac","-encoding","UTF-8","-d",t,p],check=True)
 subprocess.run(["java","-cp",t,"HubSections"],check=True)
