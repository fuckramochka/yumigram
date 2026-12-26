#!/usr/bin/env python3
"""Exact hub-only T10 UI-policy extraction; fake account/UI, no Android rendering."""
from pathlib import Path
import os, re, subprocess, sys, tempfile
ROOT = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[1]
base = ROOT / 'TMessagesProj/src/main/java/org/telegram/ui'
src = (base / 'YumiDashboard.java').read_text()
owner = (base / 'YumiSettingsActivity.java').read_text()
def block(text, signature):
    start=text.index(signature)
    i=text.index('{',start)+1
    depth=1
    while depth:
        depth+=(text[i]=='{')-(text[i]=='}')
        i+=1
    return text[start:i]
def exact_block_end(text, signature):
    return block(text, signature)
shortcut='\n'.join(block(src,signature) for signature in (
    'static String style()', 'private String value(', 'private String compactValue(', 'private String shortcutSummary('))
fill=block(owner,'protected void fillItems(')
search_start=fill.index('        if (searching) {')
search_end=fill.index('        if (!searching) addResettableHeader',search_start)
search_body=fill[search_start:search_end]
chrome=block(owner,'private void refreshHubChrome()')
# Native navigation, real per-setting state, exact first group, no accidental
# whole-section reset operation for a filtered set of entries.
assert 'if (!header) items.add(UItem.asGraySection(getString(label)))' in search_body
assert 'addResettableHeader' not in search_body
for group in ('YumiPersonalGroup','YumiToolsGroup','YumiSystemGroup'):
    assert f'if (!searching) addResettableHeader(items, getString(R.string.{group})' in fill
assert 'if (searching) try {' in fill
assert fill.index('pluginMenuItems = java.util.Collections.emptyList();\n        if (searching) try') < fill.index('getMenuItemsForLocation(')
assert 'row.object = entry;' in search_body
assert 'nowPlayingTitle.setSingleLine(true)' in src and 'nowPlayingArtist.setSingleLine(true)' in src
assert 'nowPlayingTitle.setEllipsize(TextUtils.TruncateAt.END)' in src and 'nowPlayingArtist.setEllipsize(TextUtils.TruncateAt.END)' in src
assert 'info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(' in src
assert 'getString(R.string.YumiFavoriteRemoveAction)' in src
pin=block(src,'item.setOnLongClickListener(v -> {')
assert pin.count('toggleFavorite(entry.key)')==1 and 'refresh();' not in pin
assert 'isRenderedActionCurrent(v, actionGeneration) && isFavorite(entry.key)' in pin
long=block(owner,'protected boolean onLongClick(')
added=block(long,'if (action == 0)')
assert added.count('dashboard.toggleFavorite(entry.key)')==1 and 'showDialog' not in added
assert long.index('!finishSettingsDialog(dialog)') < long.index('if (action == 0)')
retire = block(owner, 'private boolean finishSettingsDialog(')
assert retire.index('retireSettingsDialog();') < retire.index('return dialog.isDismissed()')
assert 'ticket.dialog.dismiss();' in block(owner, 'private void retireSettingsDialog()')
assert added.count('updateSettingsList();')==1
assert 'isSettingsAccountCurrent()' in long and 'YumiSettingsRegistry.setBoolean(entry.key, after)' in long
assert 'refreshHubChrome();' in block(owner,'@Override public void onResume()')
assert 'refreshHubChrome();' in block(owner,'public void onParentTabAppear()')
# Preserve the actual chrome helper and search group loop in fake native widgets.
names=sorted(set(re.findall(r'R.string.(\w+)',shortcut+search_body+chrome)))
defs='static class R{static class string{'+''.join(f'static final int {n}={i+1};' for i,n in enumerate(names))+'}}'
java=r'''
import java.util.*;
public class HubClarity {
    enum InterfaceStyle { STANDARD_TELEGRAM, MD3_PIXEL, LIQUID_GLASS_IOS, YUMI }
    static class UiStyleManager { static InterfaceStyle current=InterfaceStyle.STANDARD_TELEGRAM; static InterfaceStyle getCurrent(){return current;} }
    static class YumiConfig {static boolean enabled,local,eq;static boolean isAiEnabled(){return enabled;}static boolean isLocalAi(){return local;}static boolean isEqualizerEnabled(){return eq;}}
    static boolean translated;
    static String getString(int x){return (translated?"de:":"en:")+x;}
    static class YumiLocale{static String getString(int x){return HubClarity.getString(x);}}
    static class YumiSettingsRegistry {
        static class Entry { String section,key; int title; boolean checked; Entry(String s,String k,int t,boolean c){section=s;key=k;title=t;checked=c;} }
        static List<Entry> all=new ArrayList<>(), results=new ArrayList<>();
        static List<Entry> entries(){return all;} static List<Entry> search(String q){return results;}
        static Boolean getBoolean(String k){return all.stream().filter(x->x.key.equals(k)).findFirst().get().checked;}
    }
    static class UItem { int id; String title,state; Object object; boolean header,reset;
        static UItem asGraySection(String title){UItem r=new UItem();r.title=title;r.header=true;return r;}
        static UItem asButton(int id,String title,String state){UItem r=new UItem();r.id=id;r.title=title;r.state=state;return r;}
        static UItem asCustom(Object dashboard){UItem r=new UItem();r.object=dashboard;return r;}
    }
    static class Dashboard {Set<String> pinned=new HashSet<>();boolean isFavorite(String key){return pinned.contains(key);}}
    Dashboard dashboard=new Dashboard();
    String settingsQuery="";
    List<UItem> SEARCH(){
        List<UItem> items=new ArrayList<>();
        boolean searching=!settingsQuery.trim().isEmpty();
        SEARCH_BODY
        return items;
    }
    static class NativeBar { String title; int writes; String getTitle(){return title;}void setTitle(CharSequence s){title=s.toString();writes++;}}
    static class NativeSearch {String hint; int writes; void setSearchFieldHint(CharSequence s){hint=s.toString();writes++;}}
    static class NativeView {CharSequence pane;int writes;}
    static class android {static class text {static class TextUtils {static boolean equals(CharSequence a,CharSequence b){return Objects.equals(a,b);}}}}
    static class androidx {static class core {static class view {static class ViewCompat {
        static CharSequence getAccessibilityPaneTitle(NativeView v){return v.pane;}
        static void setAccessibilityPaneTitle(NativeView v,CharSequence s){v.pane=s;v.writes++;}
    }}}}
    NativeBar simpleActionBar=new NativeBar(); NativeView fragmentView=new NativeView(); NativeSearch settingsSearchItem=new NativeSearch();
    String settingsSearchHint;
    CharSequence getTitle(){return translated?"Yumigram Einstellungen":"Yumigram settings";}
    CHROME
    SHORTCUT
    static int checks;
    static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        HubClarity h=new HubClarity();
        for(boolean wide:new boolean[]{false,true}) for(boolean enabled:new boolean[]{false,true}) for(boolean local:new boolean[]{false,true})
        for(InterfaceStyle style:InterfaceStyle.values()) {
            YumiConfig.enabled=enabled;YumiConfig.local=local;UiStyleManager.current=style;
            ok(!h.shortcutSummary(1,wide).isEmpty(),"AI state retained");
            ok(!h.shortcutSummary(2,wide).isEmpty(),"style state retained");
            for(int action=3;action<=5;action++)ok(h.shortcutSummary(action,wide).isEmpty(),"no technical/marketing filler");
        }
        var ai=new YumiSettingsRegistry.Entry("ai","ai",1001,true);
        var player=new YumiSettingsRegistry.Entry("player","music",1002,false);
        var interfaceSetting=new YumiSettingsRegistry.Entry("interface","interface",1003,true);
        YumiSettingsRegistry.all.addAll(List.of(interfaceSetting,player,ai));
        h.settingsQuery="some query";YumiSettingsRegistry.results.addAll(List.of(ai,player));h.dashboard.pinned.add("music");
        List<UItem> filtered=h.SEARCH();
        ok(filtered.size()==4,"exact two groups, two results");
        ok(filtered.get(0).header&&filtered.get(1).object==player&&filtered.get(1).id==101,"player path and stable entry");
        ok(filtered.get(1).state.equals(getString(R.string.YumiOff)+" · "+getString(R.string.YumiPinnedShort)),"actual pinned off status");
        ok(filtered.get(2).header&&filtered.get(3).object==ai&&filtered.get(3).id==102,"AI path and stable entry");
        ok(filtered.get(3).state.equals(getString(R.string.YumiOn)),"actual on state, no duplicated paths");
        ok(filtered.stream().noneMatch(x->x.reset),"no search section reset");
        YumiSettingsRegistry.results.clear();ok(h.SEARCH().isEmpty(),"no empty group");
        h.settingsQuery="";ok(h.SEARCH().size()==1&&h.SEARCH().get(0).object==h.dashboard,"native dashboard preserved");
        h.settingsQuery="typed query";h.refreshHubChrome();
        ok(h.simpleActionBar.title.equals(getString(R.string.Settings))&&h.settingsSearchItem.hint.equals(getString(R.string.Search)),"current language chrome");
        h.refreshHubChrome();ok(h.simpleActionBar.writes==1&&h.fragmentView.writes==1&&h.settingsSearchItem.writes==1,"unchanged language rebind no writes");
        translated=true;h.refreshHubChrome();
        ok(h.simpleActionBar.title.equals(getString(R.string.Settings))&&h.fragmentView.pane.equals("Yumigram Einstellungen")&&h.settingsSearchItem.hint.equals(getString(R.string.Search)),"locale update all visible chrome");
        ok(h.settingsQuery.equals("typed query"),"search query preserved");
        h.settingsSearchItem=null;h.refreshHubChrome();ok(h.settingsSearchHint.equals(getString(R.string.Search)),"detached search safe");
        System.out.println("PASS "+checks+" exact T10 hub shortcut, filter and localized chrome checks; no Android visual claims");
    }
}
'''
java=java.replace('SEARCH_BODY',search_body).replace('CHROME',chrome).replace('SHORTCUT',shortcut).replace('SEARCH()', 'searchRows()')
# Insert generated R at class scope.
java=java.replace('public class HubClarity {','public class HubClarity {\n'+defs,1)
with tempfile.TemporaryDirectory() as d:
    path=Path(d)/'HubClarity.java';path.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(path)],check=True)
    subprocess.run([os.environ.get('JAVA','java'),'-cp',d,'HubClarity'],check=True)

# Reset remains an owner-confirmed native action; BaseFragment owns each dialog.
reset_source = (Path(__file__).resolve().parents[1] / "TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java").read_text()
reset_block = reset_source[reset_source.index("            case ID_RESET:"):reset_source.index("            case ID_DIAGNOSTICS:", reset_source.index("            case ID_RESET:"))]
assert ").show());" not in reset_block and "}).create());" in reset_block
