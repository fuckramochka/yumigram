"""Exercise the real hub's reset-intent, query-scroll and plugin dispatch code."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess

ui=Path(__file__).resolve().parents[1]/"TMessagesProj/src/main/java/org/telegram/ui"
hub=(ui/"YumiSettingsActivity.java").read_text()
presentation=(ui/"YumiSettingsPresentation.java").read_text().replace("package org.telegram.ui;","")
def block(needle):
    start=hub.index(needle)
    first=hub.index("{",start)
    depth=0
    for end in range(first,len(hub)):
        if hub[end]=="{": depth+=1
        elif hub[end]=="}":
            depth-=1
            if depth==0:return hub[start:end+1]
    raise AssertionError(needle)

click=block("protected void onClick(")
guard=click[click.index("{")+1:click.index("        if (item.object instanceof PluginSettingSearchResult result)")]
dispatch=guard+hub[hub.index("        if (item.object instanceof PluginSettingSearchResult result)"):
             hub.index("        if (item.object instanceof YumiSettingsRegistry.Entry entry)")]
assert "row.object = record" in hub
assert "row.object = result" in hub
assert "isResetSearchIntent(settingsQuery)" in hub
java=r'''
import java.util.*;
public class SearchDispatch {
 static class Plugin {
   String id; boolean enabled=true;
   Plugin(String id){this.id=id;} String getId(){return id;} boolean isEnabled(){return enabled;}
 }
 static class PluginsController {
   static PluginsController instance=new PluginsController();
   Map<String,Plugin> plugins=new HashMap<>();
   static PluginsController getInstance(){return instance;}
   Map<String,Plugin> getPlugins(){return plugins;}
 }
 static class MenuItemRecord {
   int clicks; String getText(){return "Action";}
   void executeClick(Object c){clicks++;}
   @Override public boolean equals(Object other){return other instanceof MenuItemRecord;}
 }
 static class MenuContextBuilder {
   static MenuContextBuilder from(SearchDispatch d){return new MenuContextBuilder();}
   Object build(){return this;}
 }
 static class YumiSettingsRegistry {
   static boolean matches(String q,String text){return text.contains(q);}
 }
 static class PluginSettingsActivity {
   Plugin plugin;String target;PluginSettingsActivity(Plugin p,String t){plugin=p;target=t;}
 }
 static class UItem {Object object;int id;UItem(Object object){this.object=object;id=20000;}}
 static class android {static class text {static class TextUtils {
   static boolean equals(String a,String b){return Objects.equals(a,b);}
 }}}
 static class ListView {
   boolean computing,attached=true; Layout layoutManager=new Layout();
   Runnable pending; boolean isComputingLayout(){return computing;}
   boolean isAttachedToWindow(){return attached;}
   void post(Runnable r){pending=r;}
   void drain(){if(pending!=null){Runnable r=pending;pending=null;r.run();}}
 }
 static class Layout {int calls;void scrollToPositionWithOffset(int p,int o){if(p!=0||o!=0)throw new AssertionError();calls++;}}
 static final int ID_PLUGIN_MENU_START=1000;
 List<PluginSettingSearchResult> pluginSettingResults=new ArrayList<>();
 List<MenuItemRecord> pluginMenuItems=new ArrayList<>();
 PluginSettingsActivity opened;
 String settingsQuery="Action";
 final YumiSettingsPresentation presentation=new YumiSettingsPresentation();
 SearchDispatch(){presentation.setSearchOpen(true);}
 void showSettingsAccountChanged(){}
 boolean isFinished,accountCurrent=true;ListView listView=new ListView();int updates;
 boolean isSettingsAccountCurrent(){return accountCurrent;}
 void updateSettingsList(){updates++;}
 void presentFragment(PluginSettingsActivity activity){opened=activity;}
 RESULT
 RESET
 QUERY
 void click(UItem item){DISPATCH}
 static void check(boolean pass){if(!pass)throw new AssertionError();}
 public static void main(String[] args){
   for(String word:new String[]{"settings","налаштування","настройки","Einstellungen","music","style",""})check(!isResetSearchIntent(word));
   for(String word:new String[]{"reset","restore defaults","clear configuration","скинути налаштування","відновити","сбросить","восстановить","zurücksetzen","wiederherstellen"})check(isResetSearchIntent(word));
   SearchDispatch d=new SearchDispatch();
   Plugin a=new Plugin("same"); PluginsController.getInstance().plugins.put("same",a);
   PluginSettingSearchResult stored=new PluginSettingSearchResult(a,"Action","a");
   PluginSettingSearchResult different=new PluginSettingSearchResult(a,"Action","b");
   d.pluginSettingResults.add(stored);
   d.click(new UItem(different)); check(d.opened==null);
   d.click(new UItem(stored)); check(d.opened.target.equals("a"));d.opened=null;
   a.enabled=false;d.click(new UItem(stored));check(d.opened==null);a.enabled=true;
   PluginsController.getInstance().plugins.put("same",new Plugin("same"));
   d.click(new UItem(stored));check(d.opened==null);
   var m=new MenuItemRecord();var old=new MenuItemRecord();
   d.pluginMenuItems.add(m);
   d.click(new UItem(old));check(old.clicks==0 && m.clicks==0);
   d.click(new UItem(m));check(m.clicks==1);
   d.settingsQuery="";d.click(new UItem(m));check(m.clicks==1);
   d.applySettingsQuery("first");check(d.updates==1&&d.listView.layoutManager.calls==1);
   d.applySettingsQuery("first");check(d.updates==1&&d.listView.layoutManager.calls==1);
   d.listView.computing=true;d.applySettingsQuery("second");
   d.settingsQuery="superseded";d.listView.drain();check(d.listView.layoutManager.calls==1);
   d.applySettingsQuery("third");d.accountCurrent=false;d.listView.drain();check(d.listView.layoutManager.calls==1);
   d.applySettingsQuery("fourth");check(d.settingsQuery.equals("third"));
   d.accountCurrent=true;d.applySettingsQuery("fifth");var stale=d.listView;d.listView=new ListView();stale.drain();check(stale.layoutManager.calls==1);
   d.presentation.setSearchOpen(false);d.settingsQuery="Action";int before=d.updates;
   d.applySettingsQuery("hidden");check(d.settingsQuery.equals("Action")&&d.updates==before);
   d.click(new UItem(m));check(m.clicks==1);
   d.presentation.setListMode(true);d.settingsQuery="";d.click(new UItem(m));check(m.clicks==1);
   d.presentation.setSearchOpen(true);d.settingsQuery="Action";d.click(new UItem(m));check(m.clicks==2);
   d.accountCurrent=false;d.click(new UItem(m));check(m.clicks==2);
   System.out.println("PASS: actual reset intent + query scroll + object-based plugin dispatch + presentation owner guard");
 }
}
'''.replace("RESULT",block("private static final class PluginSettingSearchResult")) \
   .replace("RESET",block("private static boolean isResetSearchIntent")) \
   .replace("QUERY",block("private void applySettingsQuery")) \
   .replace("DISPATCH",dispatch)
with TemporaryDirectory() as tmp:
    source=Path(tmp)/'SearchDispatch.java';source.write_text(java+"\n"+presentation)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(source)],check=True)
    subprocess.run(["java","-cp",tmp,"SearchDispatch"],check=True)
