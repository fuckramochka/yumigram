#!/usr/bin/env python3
"""Independent scope/contrast/provider test for actual candidate Java, app/android host stubs."""
from pathlib import Path
import re, subprocess, sys, tempfile
checkout=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
base=checkout/'TMessagesProj/src/main/java'
component=base/'org/telegram/ui/Components/yumior'
foundation=component/'YumiorTokens.java'
controls=component/'YumiorControls.java'
row=component/'YumiorRowLayout.java'
adapter=(base/'org/telegram/ui/Components/UniversalAdapter.java').read_text()
old_abi='public void setSettingsRowSurfacesEnabled(boolean enabled)'
assert old_abi in adapter
assert 'private YumiorControls yumiTideControls;' in adapter
assert 'if (holderCreated || (listView != null && listView.isComputingLayout()))' in adapter
assert 'getRecycledViewPool().clear()' not in adapter
assert 'return yumiTideControls != null && switch (viewType)' in adapter
scope=adapter.split('private boolean shouldUseYumiTideControls(int viewType)',1)[1].split('private boolean shouldStyleAsSettingsRow',1)[0]
for excluded in ('VIEW_TYPE_CHECKRIPPLE','VIEW_TYPE_CUSTOM','VIEW_TYPE_PROFILE_CELL','VIEW_TYPE_SEARCH_MESSAGE','VIEW_TYPE_USER_CHECKBOX'):
    assert excluded not in scope, excluded
assert 'final Theme.ResourcesProvider resourcesProvider = tide ? yumiTideControls : this.resourcesProvider;' in adapter
assert 'if (!tide && settingsRowSurfacesEnabled && shouldStyleAsSettingsRow(viewType))' in adapter
assert adapter.count('item.bind.run(holder.itemView)') == 1
assert 'item.intValue == 0 ? Theme.key_switchTrack : Theme.key_fill_RedNormal' in adapter
assert 'ThemeBind.updateTree(holder.itemView, false)' in adapter
for name in ('DialogRadioCell','RadioButtonCell'):
    source=(base/f'org/telegram/ui/Cells/{name}.java').read_text()
    assert f'public {name}(Context context, boolean dialog) {{\n        this(context, dialog, null);' in source
    assert f'public {name}(Context context, boolean dialog, Theme.ResourcesProvider resourcesProvider)' in source
assert 'return Theme.getColor(key, base);' in controls.read_text()
assert 'Theme.getThemeGenerationId()' in controls.read_text()
assert 'Theme.dividerPaint' not in controls.read_text()
text_cell=(base/'org/telegram/ui/Cells/TextCell.java').read_text()
assert 'if (usesTideTextLayout()) {' in text_cell and 'YumiorRowLayout.plan(content' in text_cell
assert 'this.valueText != null ? this.valueText : valueTextView.getText()' in text_cell
assert 'tideWrappedValueView = new TextView(context);' in text_cell
assert 'tideWrappedValueView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)' in text_cell
assert 'tideWrappedValueView.setClickable(false);' in text_cell
assert 'tideWrappedValueView.setFocusable(false);' in text_cell
assert 'tideWrappedValueView.setText(valueText)' in text_cell
assert 'tideWrappedValueView.setMaxLines(TIDE_MAX_VALUE_LINES)' in text_cell
assert 'tideWrappedValueView.length() != 0) tideWrappedValueView.setText(null)' in text_cell
assert 'child == valueTextView && tideWrappedValueView != null' in text_cell
assert 'tideWrappedValueView.setAlpha(valueTextView.getAlpha())' in text_cell
assert 'if (tideWrappedValueView == null) return;' in text_cell
assert 'return valueTextView;' in text_cell

theme_real=(base/'org/telegram/ui/ActionBar/Theme.java').read_text()
roles=base/'org/telegram/messenger/yumigram/style/ThemeRoles.java'
keys=set(re.findall(r'Theme\.(key_\w+)', roles.read_text()+controls.read_text()))
for k in keys:
 assert re.search(r"\b"+k+r"\b",theme_real),k
keys.remove('key_paint_divider')
with tempfile.TemporaryDirectory() as d:
 d=Path(d)
 def put(p,s):
  f=d/p;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(s);return str(f)
 theme=put('org/telegram/ui/ActionBar/Theme.java','''package org.telegram.ui.ActionBar;
import android.graphics.Paint; import android.graphics.drawable.Drawable;
public class Theme {
public interface ResourcesProvider {int getColor(int k); default int getCurrentColor(int k){return getColor(k);} default Paint getPaint(String k){return shared;} default Drawable getDrawable(String k){return null;} default boolean isDark(){return false;} default boolean isCompactMode(){return false;} }
public static final Paint shared = new Paint(1); public static int generation=1;
public static int getColor(int k, ResourcesProvider p){ return p==null?0xff123456:p.getColor(k);}
public static int getThemeGenerationId(){return generation;}
public static Paint getThemePaint(String k){return shared;}
public static int multAlpha(int c,float a){return (Math.round((c>>>24)*a)<<24)|(c&0xffffff);}
public static final String key_paint_divider="divider";
'''+''.join('public static final int '+k+'='+str(i+1)+';\n' for i,k in enumerate(sorted(keys)))+'}')
 paint=put('android/graphics/Paint.java','''package android.graphics; public class Paint {public static final int ANTI_ALIAS_FLAG=1;public int c; public Paint(int f){} public void setColor(int x){c=x;} }''')
 draw=put('android/graphics/drawable/Drawable.java','package android.graphics.drawable;public class Drawable {}')
 view=put('android/view/View.java','package android.view;public class View {public Object tag; public int boundKey;}')
 bind=put('org/telegram/ui/ActionBar/ThemeBind.java','''package org.telegram.ui.ActionBar;import android.view.View;public class ThemeBind{public static int generation(){return Theme.generation;} public static void backgroundColor(View v,int k,Theme.ResourcesProvider p){v.tag=p;v.boundKey=k;} }''')
 test=put('Test.java','''import org.telegram.ui.Components.yumior.*; import org.telegram.ui.ActionBar.*; import java.util.*; import android.view.View;
public class Test {
static int n; static void ok(boolean b){n++;if(!b)throw new AssertionError();}
static class Provider implements Theme.ResourcesProvider {
 int bg,brand; final int fallback; Provider(int bg,int brand,int fallback){this.bg=bg;this.brand=brand;this.fallback=fallback;}
 public int getColor(int k){if(k==Theme.key_windowBackgroundWhite||k==Theme.key_dialogBackground)return bg;if(k==Theme.key_windowBackgroundWhiteBlueText)return brand; if(k==Theme.key_windowBackgroundWhiteBlackText)return 0xff889977;return fallback;}
}
public static void main(String[] x){
 Random r=new Random(442);
 for(int i=0;i<2000;i++){
   Provider p=new Provider(r.nextInt()|0xff000000,r.nextInt()|0xff000000,0xff123456);
   YumiorControls a=new YumiorControls(p), b=new YumiorControls(new Provider(0xff000000,0xffe5486b,0xffabcdef));
   int bg=a.getColor(Theme.key_windowBackgroundWhite), off=a.getColor(Theme.key_switchTrack), offthumb=a.getColor(Theme.key_switchTrackBlueThumb), checked=a.getColor(Theme.key_switchTrackChecked), checkedthumb=a.getColor(Theme.key_switchTrackBlueThumbChecked);
   ok(YumiorTokens.contrast(bg,off)>=3);ok(YumiorTokens.contrast(off,offthumb)>=3);
   ok(YumiorTokens.contrast(bg,checked)>=3);ok(YumiorTokens.contrast(checked,checkedthumb)>=3);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_windowBackgroundWhiteBlackText),bg)>=4.5);
   ok(a.getColor(-100)==0xff123456&&b.getColor(-100)==0xffabcdef);
   ok(a.getPaint(Theme.key_paint_divider)!=b.getPaint(Theme.key_paint_divider));ok(a.getPaint(Theme.key_paint_divider)!=Theme.shared);
   ok(a.getPaint("native")==Theme.shared);
   View v=new View();a.applySurface(v);ok(v.tag==a);ok(v.boundKey==Theme.key_windowBackgroundGray);
   a.applySurface(v,false);ok(v.boundKey==Theme.key_windowBackgroundGray);
   int dialog=a.getColor(Theme.key_dialogBackground);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_dialogButton),dialog)>=4.5);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_dialogTextLink),dialog)>=4.5);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_dialogTextGray3),dialog)>=4.5);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_dialogLineProgress),a.getColor(Theme.key_dialogLineProgressBackground))>=4.5);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_dialog_inlineProgress),a.getColor(Theme.key_dialog_inlineProgressBackground))>=4.5);
   ok(a.getColor(Theme.key_dialogButtonSelector)==a.getColor(Theme.key_listSelector));
   YumiorTokens current=a.getTokens();ok(current==a.getTokens());
   p.bg=0xffffffff;p.brand=0xff334455;Theme.generation++;
   ok(a.getTokens()!=current);
   ok(a.getColor(Theme.key_windowBackgroundWhite)==YumiorTokens.resolve(p).rowSurface);
   ok(a.getColor(Theme.key_windowBackgroundGray)==YumiorTokens.resolve(p).sectionSurface);
   ok(a.getColor(Theme.key_graySection)==YumiorTokens.resolve(p).sectionSurface);
   ok(a.getColor(Theme.key_graySectionText)==YumiorTokens.resolve(p).sectionInk);
   ok(a.getColor(Theme.key_dialogBackground)==YumiorTokens.resolve(p).surface);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_graySectionText),a.getColor(Theme.key_graySection))>=4.5);
   p.bg=0xff000000;p.brand=0xffbbaa99;a.refresh();
   ok(a.getColor(Theme.key_windowBackgroundWhite)==YumiorTokens.resolve(p).rowSurface);
   ok(a.getColor(Theme.key_windowBackgroundGray)==YumiorTokens.resolve(p).sectionSurface);
   ok(a.getColor(Theme.key_graySection)==YumiorTokens.resolve(p).sectionSurface);
   ok(a.getColor(Theme.key_graySectionText)==YumiorTokens.resolve(p).sectionInk);
   ok(a.getColor(Theme.key_dialogBackground)==YumiorTokens.resolve(p).surface);
   ok(YumiorTokens.contrast(a.getColor(Theme.key_graySectionText),a.getColor(Theme.key_graySection))>=4.5);
 }
 for(int i=0;i<10000;i++){
   int w=r.nextInt(2000)-20,v=r.nextInt(4000),gap=r.nextInt(80);
   float t=r.nextFloat()*4000; boolean has=r.nextBoolean();
   YumiorRowLayout p=YumiorRowLayout.plan(w,t,v,gap,has);
   int width=Math.max(1,w);
   ok(p.titleWidth>=1&&p.titleWidth<=width&&p.valueWidth>=0&&p.valueWidth<=width);
   if(!has){ok(!p.stackedValue&&!p.wrappedValue&&p.titleWidth==width&&p.valueWidth==0);}
   else if(!p.stackedValue){ok(!p.wrappedValue&&p.titleWidth+p.valueWidth+gap<=width);}
   else ok(p.titleWidth==width);
   ok(p.wrappedValue==(has&&v>width));
   YumiorRowLayout explicit=YumiorRowLayout.plan(w,t,v,gap,has,true);
   ok(explicit.wrappedValue==has);
   ok(!has||explicit.stackedValue&&explicit.titleWidth==width&&explicit.valueWidth==width);
 }
 YumiorRowLayout narrow=YumiorRowLayout.plan(120,160,350,12,true);
 ok(narrow.stackedValue&&narrow.wrappedValue&&narrow.titleWidth==120&&narrow.valueWidth==120);
 YumiorRowLayout stacked=YumiorRowLayout.plan(200,170,160,12,true);
 ok(stacked.stackedValue&&!stacked.wrappedValue&&stacked.titleWidth==200&&stacked.valueWidth==160);
 YumiorRowLayout paragraph=YumiorRowLayout.plan(200,30,40,12,true,true);
 ok(paragraph.stackedValue&&paragraph.wrappedValue&&paragraph.titleWidth==200&&paragraph.valueWidth==200);
 YumiorRowLayout wide=YumiorRowLayout.plan(500,160,120,12,true);
 ok(!wide.stackedValue&&!wide.wrappedValue&&wide.titleWidth==368&&wide.valueWidth==120);
 System.out.println("PASS Yumior controls: "+n+" assertions for scoped fallback, private divider, live generation, contrast and responsive row widths");
}}
''')
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(d),theme,paint,draw,view,bind,str(roles),str(foundation),str(controls),str(row),test],check=True)
 subprocess.run(['java','-cp',str(d),'Test'],check=True)
