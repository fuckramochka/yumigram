#!/usr/bin/env python3
"""Check the actual hub update-row branch and native item semantics.
Search matcher and view environment are synthetic; no Android rendering."""
from pathlib import Path
import os, re, subprocess, tempfile

root = Path(__file__).resolve().parents[1]
ui = root / 'TMessagesProj/src/main/java/org/telegram/ui'
owner = (ui / 'YumiSettingsActivity.java').read_text()
dashboard = (ui / 'YumiDashboard.java').read_text()
adapter = (ui / 'Components/UniversalAdapter.java').read_text()
cell = (ui / 'Cells/TextCell.java').read_text()

def block(text, needle):
    start = text.index(needle)
    i = text.index('{', start) + 1
    depth = 1
    while depth:
        depth += (text[i] == '{') - (text[i] == '}')
        i += 1
    return text[start:i]

fill = block(owner, 'protected void fillItems(')
query = re.search(r'boolean searching = [^;]+;', fill).group()
# T32 extends the existing real update search with patch/yumpatch.
a = fill.index('        if (matches("patch yumpatch')
b = fill.index('        if (matches("diagnostic diagnostics', a)
update = fill[a:b]
assert fill.count('UItem.asButton(ID_MENU_UPDATE,') == 1
assert 'else if (presentation.showDashboard())' in fill
assert 'items.add(UItem.asCustom(dashboard));' in fill
assert 'if (!presentation.showRows() && !searching)' in fill
assert fill.index('if (!presentation.showRows() && !searching)') < fill.index('UItem.asButton(ID_MENU_UPDATE,')
assert 'if (!orbitPresentation) {' in dashboard
assert 'else addResettableHeader(items, getString(R.string.YumiSystemGroup), "updates")' in fill
assert 'releaseNameView = text(YumiUpdateManager.CURRENT_VERSION,' in dashboard
assert 'if (isRenderedActionCurrent(v, actionGeneration)) owner.openDashboardUpdate();' in dashboard
assert 'Yumigram  " + YumiUpdateManager.CURRENT_VERSION + ", " + fullStatus' in dashboard
route = block(owner, 'protected void onClick(')
start = route.index('case ID_MENU_UPDATE:')
end = route.index('case ID_PLUGINS:', start)
update_route = route[start:end]
assert 'if (!isSettingsAccountCurrent())' in route[:start]
assert 'new YumiUpdateActivity()' in update_route
assert 'if (!settingsQuery.trim().isEmpty()) updateSettings.searchItemId = YumiUpdateActivity.searchItemIdForQuery(settingsQuery);' in update_route
assert 'presentFragment(updateSettings);' in update_route
assert 'presentFragment(new YumiUpdateActivity());' in block(owner, 'void openDashboardUpdate()')
assert 'switch (action)' in block(owner, 'void openShortcut(')
# Empty value uses the existing native single-line icon binder. The old
# value is explicitly cleared if a search holder is recycled into Home.
native = adapter[adapter.index('case VIEW_TYPE_TEXT:\n                TextCell cell'):adapter.index('case VIEW_TYPE_CHECK:\n', adapter.index('case VIEW_TYPE_TEXT:\n                TextCell cell'))]
assert 'else if (TextUtils.isEmpty(item.textValue))' in native
assert 'cell.setTextAndIcon(item.text, item.iconResId, rowDivider);' in native
assert 'cell.setTextAndValueAndIcon(item.text, item.textValue, item.iconResId, rowDivider);' in native
clear = block(cell, 'public void setTextAndIcon(CharSequence text, int resId, boolean divider)')
assert 'valueTextView.setText(valueText = null, false);' in clear and 'valueTextView.setVisibility(GONE);' in clear
assert 'rebindTideValue();' in clear
assert 'resetTideWrappedValue();' in block(cell, 'private void rebindTideValue()')
assert 'tideWrappedValueView.setText(null);' in block(cell, 'private void resetTideWrappedValue()')

# Use exact UItem factory (without unrelated native dependencies) and exact
# matching branch. Registry's search engine is exercised by its own tests;
# here the synthetic matcher covers unambiguous plain-language matches only.
factory = block((ui / 'Components/UItem.java').read_text(),
                'public static UItem asButton(int id, int iconResId, CharSequence text, CharSequence value)')
match = block(owner, 'private boolean matches(String terms, int label)')
menu_id = re.search(r'private static final int ID_MENU_UPDATE = \d+;', owner).group()

java = '''
import java.util.*;
class HomeReleaseVersion {
 static class R { static class drawable {static final int yumior_tide_update=71;}
                  static class string {static final int YumiMenuUpdate=87;} }
 static class UniversalAdapter {static final int VIEW_TYPE_TEXT=10;}
 static class UItem {int id,iconResId,type;CharSequence text,textValue;
    UItem(int t,boolean ignored){type=t;}
    FACTORY
 }
 static class YumiSettingsRegistry {
   static boolean matches(String query,String terms){
      return terms.toLowerCase(java.util.Locale.ROOT).contains(query.toLowerCase(java.util.Locale.ROOT));
   }
 }
 static class YumiUpdateManager {static String CURRENT_VERSION;}
 MENU_ID
 String settingsQuery="", label;
 String getString(int id){
   if(id!=R.string.YumiMenuUpdate)throw new AssertionError("unrelated label");
   return label;
 }
 MATCH
 List<UItem> rows(){
   List<UItem> items=new ArrayList<>();
   QUERY
   @UPDATE_BLOCK@
   return items;
 }
 static int checks;
 static void req(boolean b,String reason){checks++;if(!b)throw new AssertionError(reason);}
 void verify(String query,boolean present,boolean expectedVersion){
   settingsQuery=query;
   List<UItem> result=rows();
   req(result.size()==(present?1:0),"presence "+query);
   if(!present)return;
   UItem item=result.get(0);
   req(item.id==ID_MENU_UPDATE&&item.iconResId==R.drawable.yumior_tide_update&&item.type==UniversalAdapter.VIEW_TYPE_TEXT,"actual navigation semantics");
   req(label.contentEquals(item.text),"actual localized label");
   req(Objects.equals(item.textValue,expectedVersion?YumiUpdateManager.CURRENT_VERSION:null),"version only when dashboard absent");
 }
 void run(){
   for(String title:new String[]{"Updates & Releases","Оновлення та релізи","Обновления и релизы","Updates und Versionen"}){
      label=title;
      for(String version:new String[]{"v1.0.38","v2.0.1","v10.20.30"}){
        YumiUpdateManager.CURRENT_VERSION=version;
        verify("",true,false);verify("  ",true,false);
        verify("update",true,true);verify("version",true,true);
        verify(title,true,true);verify("zzzz-no-match",false,false);
      }
   }
   System.out.println("PASS "+checks+" exact home/search release row checks; native route, icon and recycling preserved");
 }
 public static void main(String[] args){new HomeReleaseVersion().run();}
}
'''.replace('FACTORY',factory).replace('MENU_ID',menu_id).replace('MATCH',match).replace('QUERY',query).replace('@UPDATE_BLOCK@',update)
with tempfile.TemporaryDirectory() as t:
    p = Path(t)/'HomeReleaseVersion.java'
    p.write_text(java)
    subprocess.run([os.environ.get('JAVAC','javac'), '-d',t,str(p)],check=True)
    subprocess.run([os.environ.get('JAVA','java'), '-cp',t,'HomeReleaseVersion'],check=True)
