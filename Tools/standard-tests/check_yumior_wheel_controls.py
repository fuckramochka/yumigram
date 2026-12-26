#!/usr/bin/env python3
"""Scoped native radio indicator and wheel footer state tests. Host doubles only;
Android drawing, native radio accessibility and window attachment are separate acceptance.
"""
from pathlib import Path
import subprocess
import tempfile

root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
base=ui/'Components/yumior'
forms=(base/'YumiorFormControls.java').read_text()
wheel=(ui/'Components/YumiWheelPickerDialog.java').read_text()
badges=(ui.parents[2]/'com/exteragram/messenger/badges/UserBadgeSpan.java').read_text()
manifest=(root/'TMessagesProj/src/main/AndroidManifest.xml').read_text()

def method(text, signature):
    a=text.index(signature); b=text.index('{',a)+1; depth=1
    while depth:
        depth+=(text[b]=='{')-(text[b]=='}');b+=1
    return text[a:b]

native=method(wheel,'private void buildTideList(')
assert 'android:supportsRtl="false"' in manifest
assert 'if (tide) {\n            buildTideList(context, title);\n            return;' in wheel
assert 'YumiorFormControls.radioIndicator(row, checkedInk, uncheckedInk, rtl);' in native
assert 'YumiorFormControls.footerAction(apply, tokens, true);' in native
assert 'apply.setEnabled(selectedIndex >= 0);' in native
assert native.index('apply.setEnabled(selectedIndex >= 0)') < native.index('apply.setOnClickListener')
assert 'v.setEnabled(false)' in native and 'row.setOnClickListener' in native
assert 'if (selectedIndex == option) return;' in native
assert 'row.setChecked(checked);' in method(wheel,'private void styleOption(')
assert 'YumiorFormControls.radioIndicator' not in wheel[:wheel.index('private void buildTideList(')]
assert 'YumiorFormControls.radioIndicator(choice, tokens.accent, tokens.controlOutline, rtl);' in badges
assert 'row.setOnClickListener(v -> showInfo(host, badgeId, provider));' in badges

fixture=r'''
import org.telegram.ui.Components.yumior.YumiorTokens;
class NativeIndicatorReplay {
 static class android {static class R {static class attr {static final int state_checked=1;}}}
 static int dp(int n){return n;}
 static class ColorStateList {
  int[][] specs; int[] colors;
  ColorStateList(int[][]s,int[]c){specs=s;colors=c;}
  int get(boolean checked){return colors[checked?0:1];}
 }
 static class Drawable {
  ColorStateList tint; int mutated;
  Drawable mutate(){mutated++;return this;}
  void setTintList(ColorStateList t){tint=t;}
 }
 static class RadioButton {
  Drawable button=new Drawable(),right,left;ColorStateList tint;
  int padding, ID; boolean checked,enabled=true;
  Runnable click=()->{};
  Drawable getButtonDrawable(){return button;}
  void setButtonTintList(ColorStateList t){tint=t;if(button!=null)button.tint=t;}
  void setButtonDrawable(Drawable d){button=d;}
  void setCompoundDrawablesWithIntrinsicBounds(Drawable l,Drawable top,Drawable r,Drawable bot){left=l;right=r;}
  void setCompoundDrawablePadding(int p){padding=p;}
 }
 STATIC_RADIO
 static int n;
 static void check(boolean ok,String reason){n++;if(!ok)throw new AssertionError(reason);}
 static void verify(YumiorTokens t, boolean rtl, boolean wheel, boolean initialChecked){
  RadioButton view=new RadioButton();Drawable mark=view.button;view.checked=initialChecked;view.ID=75;
  Runnable original=view.click;
  int checkedFill=wheel?YumiorTokens.mix(t.rowSurface,t.accent,.10):t.rowSurface;
  int uncheckedFill=wheel?t.surface:t.rowSurface;
  int checkedInk=YumiorTokens.ensure(t.accent,checkedFill,3);
  int uncheckedInk=YumiorTokens.ensure(t.controlOutline,uncheckedFill,3);
  radioIndicator(view,checkedInk,uncheckedInk,rtl);
  check(rtl?view.button==null&&view.right==mark&&mark.mutated==1&&view.padding==8:
          view.button==mark&&view.right==null&&mark.mutated==0,"same original native mark on intended physical side");
  check(view.left==null,"no duplicate mark");
  check(view.checked==initialChecked&&view.click==original&&view.ID==75&&view.enabled,"native action and state untouched");
  for(boolean checked:new boolean[]{false,true}){
   view.checked=checked;
   check(mark.tint.get(view.checked)==(checked?checkedInk:uncheckedInk),"state tint reflects actual native checked status");
   check(YumiorTokens.contrast(mark.tint.get(checked),checked?checkedFill:uncheckedFill)>=3,"mark contrast against actual backing");
  }
 }
 public static void main(String[] args){
  java.util.Random r=new java.util.Random(381);
  for(int i=0;i<2500;i++){
   YumiorTokens t=YumiorTokens.fromColors(r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt());
   for(boolean rtl:new boolean[]{false,true})for(boolean checked:new boolean[]{false,true})for(boolean wheel:new boolean[]{false,true})verify(t,rtl,wheel,checked);
  }
  RadioButton unavailable=new RadioButton();unavailable.button=null;radioIndicator(unavailable,0xff00ff00,0xff000000,true);
  check(unavailable.right==null,"no invented mark if native theme supplies none");
  System.out.println("PASS "+n+" actual indicator source binding/side/state/color assertions (host model)");
 }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    tmp=Path(tmp)
    (tmp/'NativeIndicatorReplay.java').write_text(fixture.replace('STATIC_RADIO',method(forms,'public static void radioIndicator(')))
    (tmp/'Theme.java').write_text('package org.telegram.ui.ActionBar; public class Theme { public interface ResourcesProvider {} }')
    (tmp/'ThemeRoles.java').write_text('''package org.telegram.messenger.yumigram.style;
      public class ThemeRoles { public int background,surface,primaryText,secondaryText,accent,outline,error;
      public static ThemeRoles resolve(org.telegram.ui.ActionBar.Theme.ResourcesProvider provider){return null;} }''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(tmp),str(tmp/'NativeIndicatorReplay.java'),
        str(tmp/'Theme.java'),str(tmp/'ThemeRoles.java'),str(base/'YumiorTokens.java')],check=True)
    subprocess.run(['java','-cp',str(tmp),'NativeIndicatorReplay'],check=True)
