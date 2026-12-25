#!/usr/bin/env python3
"""Independent scope/contrast/provider test for actual candidate Java, app/android host stubs."""
from pathlib import Path
import re, subprocess, sys, tempfile
checkout=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
base=checkout/"TMessagesProj/src/main/java"
foundation=base/"org/telegram/ui/Components/yumior/YumiorTokens.java"
controls=base/"org/telegram/ui/Components/yumior/YumiorControls.java"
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
   ok(a.getColor(Theme.key_settings_listSelector)==a.getColor(Theme.key_listSelector));
   ok(a.getColor(Theme.key_settings_listSelector)==Theme.multAlpha(YumiorTokens.resolve(p).accent,.16f));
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
   p.bg=0xffffffff;p.brand=0xff334455;Theme.generation++;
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
 System.out.println("PASS independent provider: "+n+" assertions for scoped fallback, private divider, live generation and contrast");
}}
''')
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(d),theme,paint,draw,view,bind,str(roles),str(foundation),str(controls),test],check=True)
 subprocess.run(['java','-cp',str(d),'Test'],check=True)
 if len(sys.argv)>2:
  sdk=Path(sys.argv[2]).resolve();sdkout=d/'sdk';sdkout.mkdir()
  Path(bind).write_text('package org.telegram.ui.ActionBar; import android.view.View; public class ThemeBind {public static int generation(){return Theme.generation;} public static void backgroundColor(View v,int k,Theme.ResourcesProvider p){}}')
  subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(sdk),'-d',str(sdkout),theme,bind,str(roles),str(foundation),str(controls)],check=True)
  print('PASS independent Android SDK signature compile: actual ThemeRoles/YumiorTokens/YumiorControls; app stubs only.')
