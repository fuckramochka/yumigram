#!/usr/bin/env python3
"""Actual music settings scoped slider tint and shared timer form regression.
Host checks are synthetic color state behavior; native API signatures compile if staged.
No audio, preferences, network or Android runtime execution.
"""
from pathlib import Path
import subprocess, tempfile, os
root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
eq=(ui/'YumiEqualizerView.java').read_text()
player=(ui/'YumiPlayerSettingsActivity.java').read_text()
forms=(ui/'Components/yumior/YumiorFormControls.java').read_text()
def block(source,sig):
    start=source.index(sig);end=source.index('{',start)+1;level=1
    while level:
        level+=(source[end]=='{')-(source[end]=='}');end+=1
    return source[start:end]
tint=block(eq,'private void applyTideSliderColors(')
colors=block(eq,'public void updateColors()')
custom=block(player,'private void showCustomSleepTimer(')
assert 'if (tideSettings) {\n                    applyTideSliderColors(seek);\n                } else {' in eq
assert 'seek.setThumbTintList(ColorStateList.valueOf(accentColor));\n                    seek.setProgressTintList(ColorStateList.valueOf(accentColor));\n                    seek.setProgressBackgroundTintList(ColorStateList.valueOf(ColorUtils.setAlphaComponent(textColor, 48)));' in eq
assert 'if (!tideSettings) return;' in colors
assert 'for (SeekBar slider : tideSliders) applyTideSliderColors(slider);' in colors
assert 'bar.setEnabled(false);' in block(eq,'public void onProgressChanged(')
assert 'YumiorFormControls.dialogInput(input, provider, false, true)' in custom
assert 'new AlertDialog.Builder(getParentActivity(), provider)' in custom and '.setView(form)' in custom
assert 'setPadding(' not in custom and 'setTextColor(' not in custom and 'setTextSize(' not in custom
assert 'input.setSingleLine(true)' in custom and 'InputType.TYPE_CLASS_NUMBER' in custom
assert 'new android.text.InputFilter.LengthFilter(5)' in custom
assert 'input.setHint(YumiLocale.getString(R.string.YumiSleepTimerCustomHint))' in custom
assert 'input.setContentDescription(YumiLocale.getString(R.string.YumiSleepTimerCustomHint))' in custom
assert 'if (!modal.accepts(dialog)) return;' in custom
assert 'if (minutes < 1 || minutes > 10080)' in custom and 'input.setError(' in custom
assert custom.index('if (!modal.accepts(dialog)) return;') < custom.index('startSleepTimer(minutes)') < custom.index('dialog.dismiss();')
assert 'timerDialog.setDismissDialogByButtons(false)' in custom
form=block(forms,'public static View dialogInput(')
style=block(forms,'public static void styleInput(')
assert 'if (!(provider instanceof YumiorControls)) return field;' in form and 'styleInput(field, tokens, multiline, technicalLtr)' in form
assert 'field.setBackground(YumiorStyle.outlinedControlBackground(' in style and 'field.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP))' in style
assert 'technicalLtr ? View.TEXT_DIRECTION_LTR' in style
fixture=r'''
import java.util.*;
class ColorStateList {
 int[][] states;int[] inks;
 ColorStateList(int[][] s,int[] c){states=s;inks=c;}
 static ColorStateList valueOf(int color){return new ColorStateList(new int[][]{new int[0]},new int[]{color});}
 int color(boolean enabled) {
  for(int i=0;i<states.length;i++){
   if(states[i].length==0)return inks[i];
   if(states[i][0]==-android.R.attr.state_enabled&&!enabled)return inks[i];
   if(states[i][0]==android.R.attr.state_enabled&&enabled)return inks[i];
  }
  return -1;
 }
}
class SeekBar {
 ColorStateList thumb, progress, background;
 void setThumbTintList(ColorStateList v){thumb=v;}
 void setProgressTintList(ColorStateList v){progress=v;}
 void setProgressBackgroundTintList(ColorStateList v){background=v;}
}
class TextView{int ink;void setTextColor(int i){ink=i;}}
class YumiorTokens {
 int ink,accent,controlOutline;
 YumiorTokens(int i,int a,int o){ink=i;accent=a;controlOutline=o;}
 static YumiorTokens current;
 static YumiorTokens resolve(Object p){return current;}
}
class Base {public void updateColors(){}}
public class Test extends Base {
 boolean tideSettings=true;
 Object tideProvider=new Object();
 int textColor,accentColor,tideOutline;
 ArrayList<TextView> tideLabels=new ArrayList<>();
 ArrayList<SeekBar> tideSliders=new ArrayList<>();
 TINT
 COLORS
 static int assertions;
 static void check(boolean ok,String reason){assertions++;if(!ok)throw new AssertionError(reason);}
 static void verify(SeekBar slider,int active,int inactive){
  check(slider.thumb.color(true)==active&&slider.progress.color(true)==active,"enabled accent");
  check(slider.thumb.color(false)==inactive&&slider.progress.color(false)==inactive,"disabled neutral");
  check(slider.background.color(true)==inactive&&slider.background.color(false)==inactive,"unfilled track remains outline");
 }
 public static void main(String[] args){
  Test t=new Test();
  t.textColor=0xffeeeeee;t.accentColor=0xffcb90ff;t.tideOutline=0xff838383;
  SeekBar first=new SeekBar();t.applyTideSliderColors(first);
  verify(first,t.accentColor,t.tideOutline);
  t.tideSliders.add(first);SeekBar second=new SeekBar();t.tideSliders.add(second);
  TextView label=new TextView();t.tideLabels.add(label);
  for(int i=0;i<500;i++){
   int accent=0xff000000|(i*16987&0xffffff),outline=0xff000000|(i*32719+11&0xffffff),ink=0xff000000|(i*32789+5&0xffffff);
   YumiorTokens.current=new YumiorTokens(ink,accent,outline);
   t.updateColors();
   for(SeekBar slider:t.tideSliders)verify(slider,accent,outline);
   check(label.ink==ink,"visible/failure labels keep readable semantic ink");
   ColorStateList stable=first.thumb;t.updateColors();
   check(first.thumb==stable,"same theme does not rebuild native selector");
  }
  t.tideSettings=false;ColorStateList old=first.thumb;int fixed=label.ink;
  YumiorTokens.current=new YumiorTokens(1,2,3);t.updateColors();
  check(old==first.thumb&&label.ink==fixed,"non-Yumior full-player colors untouched");
  System.out.println(assertions+" actual scoped EQ tint/theme-state assertions passed");
 }
}
'''.replace(' TINT',tint).replace(' COLORS','@Override '+colors)
jdk=Path(os.environ.get('JAVA_HOME',str(root.parent/'T8-QA/jdk')))
javac=str(jdk/'bin/javac') if (jdk/'bin/javac').exists() else 'javac'
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else 'java'
with tempfile.TemporaryDirectory(prefix='yumior-music-skin-') as td:
    p=Path(td);(p/'android').mkdir()
    (p/'android/R.java').write_text('package android;public class R{public static class attr{public static final int state_enabled=1;}}')
    (p/'Test.java').write_text(fixture)
    subprocess.run([javac,'-d',td,*map(str,p.rglob('*.java'))],check=True)
    subprocess.run([java,'-cp',td,'Test'],check=True)
api=root.parent/'T8-QA/android/android.jar'
if api.exists():
    with tempfile.TemporaryDirectory(prefix='yumior-music-api36-') as td:
        p=Path(td)
        stubs={
            'org/telegram/ui/ActionBar/Theme.java':'package org.telegram.ui.ActionBar;public class Theme{public interface ResourcesProvider{}}',
            'org/telegram/ui/Components/yumior/YumiorFormControls.java':'package org.telegram.ui.Components.yumior;import android.view.View;import android.widget.EditText;import org.telegram.ui.ActionBar.Theme;public class YumiorFormControls{public static View dialogInput(EditText f,Theme.ResourcesProvider p,boolean m,boolean l){return f;}}',
        }
        for name,source in stubs.items():
            f=p/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(source)
        (p/'ApiCheck.java').write_text('''
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.SeekBar;
import org.telegram.ui.ActionBar.Theme;
class AlertDialog extends android.app.Dialog {
 AlertDialog(Context c){super(c);}
 interface Action{void run(AlertDialog d,int i);}
 static class Builder{
 Builder(Context c,Theme.ResourcesProvider p){}
 Builder setTitle(String t){return this;}
 Builder setView(View v){return this;}
 Builder setNegativeButton(String t,Action a){return this;}
 Builder setPositiveButton(String t,Action a){return this;}
 AlertDialog create(){return null;}
 }
 void setDismissDialogByButtons(boolean v){}
}
class R{static class string{static int YumiSleepTimerCustomHint,YumiSleepTimerCustom,Cancel,YumiSleepTimerStart,YumiSleepTimerRange,YumiSleepTimerSaveFailed;}}
class YumiLocale{static String getString(int id){return "";}}
class ApiCheck{
 int tideOutline,accentColor;
 Context getParentActivity(){return null;}
 Theme.ResourcesProvider tideDialogProvider(){return null;}
 class PlayerDialogOwner{boolean current(){return true;}boolean accepts(AlertDialog d){return true;}void show(AlertDialog d){}}
 boolean startSleepTimer(int n){return false;}
 void updateList(){}void syncSleepTimerTick(){}
 '''+tint+'\n'+custom+'\n}')
        subprocess.run([javac,'-cp',str(api),'-d',td,*map(str,p.rglob('*.java'))],check=True)
        print('Android API36 native slider and shared numeric form signature compile passed')
