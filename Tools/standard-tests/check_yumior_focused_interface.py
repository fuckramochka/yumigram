#!/usr/bin/env python3
"""Execute exact focused interface row/factory/action code with synthetic widgets/settings.
This verifies native source wiring, not Android rendering or real account data.
"""
from pathlib import Path
import os, re, subprocess, tempfile

root = Path(__file__).resolve().parents[2]
src = (root / 'TMessagesProj/src/main/java/org/telegram/ui/YumiInterfaceSettingsActivity.java').read_text()

def block(marker):
    start = src.index(marker); begin = src.index('{', start); level = 1; i = begin + 1
    while level:
        level += (src[i] == '{') - (src[i] == '}'); i += 1
    return src[start:i]

fill = block('protected void fillItems(')
assert fill.index('appendFocusedSettings(items);') < fill.index('appendStyleRows(items, currentStyle, selectedStyle);')
assert re.search(r'if \(detailScope != DetailScope.FULL\) \{\s*appendFocusedSettings\(items\);\s*return;', fill)
assert 'appendChatBehavior(items, true);' in fill and 'appendTikTok(items, true);' in fill
create = block('public View createView(')
assert create.index('if (detailScope != DetailScope.FULL)') < create.index('listView.listenReorder(')
assert 'new YumiInterfaceSettingsActivity()' in block('static YumiInterfaceSettingsActivity forStylePreview(')
assert 'if (!focusedActionCurrent(item.id)) return;' in block('protected void onClick(')
assert 'if (detailScope != DetailScope.FULL) return false;' in block('protected boolean onLongClick(')
assert 'if (detailScope != DetailScope.FULL) return false;' in block('private boolean isOrdinaryTideAppearanceRoute(')
assert 'ID_TIKTOK_MEDIA' in block('static int searchFallbackItemId(')
# Existing native tab click/swipe route and selected semantics, with adaptive geometry.
studio = block('private StudioContent createStudioContent(')
assert studio.count('showStudioPage(context, pageHost, pageScroll, tabsScroll, tabViews, selectedPage,') == 2
assert 'tab.setAccessibilityDelegate(PREVIEW_BUTTON_ACCESSIBILITY)' in studio
assert 'tab.setMinWidth(AndroidUtilities.dp(48))' in studio and 'tab.setMinHeight(AndroidUtilities.dp(48))' in studio
assert 'stripRow.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT' in studio
assert 'root.addView(tabsScroll, LayoutHelper.createLinear(-1, LayoutHelper.WRAP_CONTENT))' in studio
assert 'tab.setTextSize(14)' in studio
assert 'tabs[i].setSelected(active)' in block('private void updateStudioTabs(')
assert 'tabs[i].setContentDescription(tabs[i].getText());' in block('private void updateStudioTabs(')
delegate = block('private static final View.AccessibilityDelegate PREVIEW_BUTTON_ACCESSIBILITY')
assert 'info.setClassName(android.widget.Button.class.getName())' in delegate
assert 'info.setSelected(host.isSelected())' in delegate

methods = '\n'.join(block(marker) for marker in (
    'private enum DetailScope',
    'public YumiInterfaceSettingsActivity()',
    'public YumiInterfaceSettingsActivity(String searchQuery)',
    'private YumiInterfaceSettingsActivity(String searchQuery, DetailScope detailScope)',
    'static YumiInterfaceSettingsActivity forChatBehavior()',
    'static YumiInterfaceSettingsActivity forTikTok()',
    'protected CharSequence getTitle()',
    'private void appendFocusedSettings(',
    'private void appendChatBehavior(',
    'private void appendTikTok(',
    'private boolean focusedActionCurrent(',
))
fields = '\n'.join(re.findall(r'private static final int ID_(?:HIDE_STORIES|HIDE_SPONSORED|CONFIRM_VOICE_CALL|PROFILE_V2|TIKTOK_MEDIA|TIKTOK_AUTO_CAPTION|TIKTOK_CAROUSEL_AUDIO)\s*=\s*\d+;', src))
assert fields.count('=') == 7
click_start = src.index('            case ID_HIDE_STORIES:', src.index('protected void onClick('))
click_end = src.index('\n        }\n    }', click_start)
click_cases = src[click_start:click_end]
string_keys = sorted(set(re.findall(r'R.string.(\w+)', methods)))
resources = 'static class R {static class string {' + ''.join(f'static final int {k}={i+1};' for i,k in enumerate(string_keys)) + '}}'
settings_methods = {
    'HideStories': 'hide_stories', 'HideSponsored': 'hide_sponsored', 'ConfirmVoiceCall': 'confirm_voice_call',
    'ProfileV2': 'profile_v2', 'TikTokMedia': 'tiktok_media', 'TikTokAutoCaption': 'tiktok_auto_caption',
    'TikTokCarouselAudio': 'tiktok_carousel_audio',
}
config = 'static class YumiConfig {' + ''.join(f'static boolean is{k}Enabled(){{return prefs.get("{v}");}}' for k,v in settings_methods.items()) + '}'
registry = '''package org.telegram.messenger.yumigram.settings;
public final class YumiSettingsRegistry {
 public static final java.util.Map<String,Boolean> prefs=new java.util.HashMap<>();
 public static int writes;public static boolean setBoolean(String key,boolean value){writes++;prefs.put(key,value);return true;}
}'''
java = r'''
import java.util.*;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
public class YumiInterfaceSettingsActivity {
 FIELDS
 RESOURCES
 CONFIG
 static class YumiLocale {static String getString(int k){return "L"+k;}}
 static final java.util.Map<String,Boolean> prefs=YumiSettingsRegistry.prefs;
 static class UItem {
  final int id;final String text;final String kind;boolean checked;
  UItem(int i,String t,String k){id=i;text=t;kind=k;}
  static UItem asCheck(int id,String text){return new UItem(id,text,"check");}
  static UItem asHeader(String text){return new UItem(-1,text,"header");}
  static UItem asShadow(String text){return new UItem(-2,text,"shadow");}
  UItem setChecked(boolean b){checked=b;return this;}
 }
 static class View {boolean attached=true;boolean isAttachedToWindow(){return attached;}}
 static class UserConfig {static int selectedAccount=0;static long owner=77;static UserConfig getInstance(int i){return new UserConfig();}long getClientUserId(){return owner;}}
 boolean isFinished,finishing,paused;boolean isFinishing(){return finishing;}boolean isPaused(){return paused;}
 View fragmentView=new View();int currentAccount=0;long spaceOwner=77;
 int updates;void updateList(){updates++;}
 private final String searchQuery;private final DetailScope detailScope;
 METHODS
 void click(int id){if(!focusedActionCurrent(id))return;switch(id){CASES}}
 ArrayList<UItem> rows(){ArrayList<UItem> rows=new ArrayList<>();if(detailScope==DetailScope.FULL){appendChatBehavior(rows,true);appendTikTok(rows,true);}else appendFocusedSettings(rows);return rows;}
 static int checks;static void yes(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static final String[] KEYS={"hide_stories","hide_sponsored","confirm_voice_call","profile_v2","tiktok_media","tiktok_auto_caption","tiktok_carousel_audio"};
 static final int[] IDS={ID_HIDE_STORIES,ID_HIDE_SPONSORED,ID_CONFIRM_VOICE_CALL,ID_PROFILE_V2,ID_TIKTOK_MEDIA,ID_TIKTOK_AUTO_CAPTION,ID_TIKTOK_CAROUSEL_AUDIO};
 static void values(int mask){prefs.clear();for(int i=0;i<KEYS.length;i++)prefs.put(KEYS[i],(mask&(1<<i))!=0);YumiSettingsRegistry.writes=0;}
 static List<Integer> rowIds(List<UItem> rows){return rows.stream().map(x->x.id).toList();}
 static void expected(YumiInterfaceSettingsActivity page,Integer...expected){List<UItem> rows=page.rows();yes(rowIds(rows).equals(List.of(expected)),"exact row identity "+rowIds(rows));for(UItem row:rows)if(row.id>0){int i=Arrays.binarySearch(IDS,row.id);yes(i>=0&&prefs.get(KEYS[i])==row.checked,"actual stored setting state "+row.id);}}
 static void toggle(YumiInterfaceSettingsActivity page,int i){boolean old=prefs.get(KEYS[i]);int writes=YumiSettingsRegistry.writes,updates=page.updates;page.click(IDS[i]);yes(prefs.get(KEYS[i])!=old&&YumiSettingsRegistry.writes==writes+1&&page.updates==updates+1,"exact shared setter "+KEYS[i]);}
 static void denied(YumiInterfaceSettingsActivity page,int i){Map<String,Boolean> before=new HashMap<>(prefs);int writes=YumiSettingsRegistry.writes,updates=page.updates;page.click(IDS[i]);yes(before.equals(prefs)&&YumiSettingsRegistry.writes==writes&&page.updates==updates,"no stale/cross-route setter "+KEYS[i]);}
 public static void main(String[] args){
  for(int mask=0;mask<128;mask++){
   values(mask);
   var chat=forChatBehavior();var tik=forTikTok();var all=new YumiInterfaceSettingsActivity();var search=new YumiInterfaceSettingsActivity(" TIKTOK ");
   yes(chat.getTitle().equals(YumiLocale.getString(R.string.YumiOrbitChatBehavior)),"chat title");
   yes(tik.getTitle().equals(YumiLocale.getString(R.string.YumiSectionTikTok)),"TikTok title");
   yes(all.getTitle().equals(YumiLocale.getString(R.string.YumiMenuInterface))&&search.detailScope==DetailScope.FULL&&search.searchQuery.equals("tiktok"),"legacy full/search constructors");
   expected(chat,10,11,12,-2);boolean enabled=prefs.get("tiktok_media");
   if(enabled){expected(tik,14,15,16,-2);expected(all,-1,10,11,12,13,-2,-1,14,15,16,-2);}else{expected(tik,14,-2);expected(all,-1,10,11,12,13,-2,-1,14,-2);}
   for(int i=0;i<3;i++)toggle(chat,i);for(int i=3;i<7;i++)denied(chat,i);
   for(int i=0;i<4;i++)denied(tik,i);
   if(enabled){toggle(tik,5);toggle(tik,6);}else{denied(tik,5);denied(tik,6);}
   boolean savedCaption=prefs.get("tiktok_auto_caption"),savedAudio=prefs.get("tiktok_carousel_audio");
   toggle(tik,4);yes(prefs.get("tiktok_auto_caption")==savedCaption&&prefs.get("tiktok_carousel_audio")==savedAudio,"parent never destroys saved children");
   if(enabled){denied(tik,5);denied(tik,6);expected(tik,14,-2);}else expected(tik,14,15,16,-2);
   toggle(tik,4);if(enabled)expected(tik,14,15,16,-2);else expected(tik,14,-2);
   toggle(all,3); // Profile V2 still reachable through original style studio.
  }
  values(127);
  for(int mode=0;mode<7;mode++){
   var chat=forChatBehavior();var tik=forTikTok();
   switch(mode){case 0:chat.isFinished=tik.isFinished=true;break;case 1:chat.finishing=tik.finishing=true;break;case 2:chat.paused=tik.paused=true;break;case 3:chat.fragmentView=tik.fragmentView=null;break;case 4:chat.fragmentView.attached=tik.fragmentView.attached=false;break;case 5:UserConfig.selectedAccount=1;break;case 6:UserConfig.owner=99;break;}
   denied(chat,0);denied(tik,4);UserConfig.selectedAccount=0;UserConfig.owner=77;
  }
  System.out.println("PASS "+checks+" exact focused/full interface route, conditional row and setter/owner checks (synthetic data)");
 }
}
'''
java=java.replace('FIELDS',fields).replace('RESOURCES',resources).replace('CONFIG',config).replace('METHODS',methods).replace('CASES',click_cases)
with tempfile.TemporaryDirectory() as tmp:
    tmp=Path(tmp); f=tmp/'YumiInterfaceSettingsActivity.java'; f.write_text(java)
    r=tmp/'YumiSettingsRegistry.java'; r.write_text(registry)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',str(tmp),str(f),str(r)],check=True)
    subprocess.run(['java','-cp',str(tmp),'YumiInterfaceSettingsActivity'],check=True)
print('PASS focused native callers and adaptive Studio tab role/selected/accessibility source checks')
