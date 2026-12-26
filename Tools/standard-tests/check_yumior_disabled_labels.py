#!/usr/bin/env python3
"""Actual grouped text provider + source routing; no Android runtime or data."""
from pathlib import Path
import subprocess
import sys
import tempfile

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
pkg=ui/'Components/yumior'
helper=pkg/'YumiorGroupedLabelColors.java'
def block(text, needle):
    start=text.index(needle);i=text.index('{',start);depth=1
    for j in range(i+1,len(text)):
        depth+=(text[j]=='{')-(text[j]=='}')
        if not depth:return text[start:j+1]
    raise AssertionError(needle)

text,check,radio=[(ui/'Cells'/f'{name}.java').read_text() for name in ['TextCell','TextCheckCell','DialogRadioCell']]
for source in [text,check,radio]:
    assert 'YumiorGroupedLabelColors.wrap(resourcesProvider,' in source
    assert '() -> tideGroupedRow && !isEnabled()' in source
    assert 'ThemeBind.textColor(textView,' in source and ', groupedLabelProvider);' in source
    assert '.72f' not in block(source, 'public void setEnabled(boolean '+('enabled, boolean animated)' if source==text else 'value, boolean animated)' if source==radio else 'enabled)'))
assert 'final float disabledAlpha = tideGroupedRow ? 1f : .5f;' in text
assert '(1f - drawLoadingProgress)' in text
assert 'setAlpha(valueTextView.getAlpha())' in text
assert 'restoreGroupedLabelColors();' in block(text,'private void applyColorKeys()')
assert 'if (textKeyColors) ThemeBind.textColor(textView, titleKey, groupedLabelProvider)' in text
assert 'if (!tideGroupedRow) textView.setTextColor' in block(text,'public void setColors(int icon, int text)')
assert 'if (tideGroupedRow) {' in block(radio,'public void setEnabled(boolean value, ArrayList<Animator> animators)')
for source, needle, indicator in [(check,'private void applyGroupedEnabled(','checkBox'),(radio,'public void setEnabled(boolean value, boolean animated)','radioButton')]:
    state=block(source,needle)
    assert 'textView.setAlpha(1f)' in state and 'valueTextView.setAlpha(1f)' in state
    assert 'ThemeBind.update(textView)' in state and 'ThemeBind.update(valueTextView)' in state
    assert f'{indicator}.setAlpha(' in state and '.55f' in state
    assert f'{indicator}.setEnabled(' in state
assert '.5f' in block(check,'public void setEnabled(boolean value, ArrayList<Animator> animators)')
assert 'if (usesTideTextLayout()) checkBox.setEnabled(value)' in block(check,'public void setEnabled(boolean value, ArrayList<Animator> animators)')
assert 'if (tideText) radioButton.setEnabled(value)' in block(radio,'public void setEnabled(boolean value, boolean animated)')
assert '.5f' in block(radio,'public void setEnabled(boolean value, boolean animated)')
assert 'return provider;' in helper.read_text()
assert 'scoped.getTokens().disabledInk : scoped.getColor(key)' in helper.read_text()

with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    def put(name,script):
        p=d/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(script);return str(p)
    theme=put('org/telegram/ui/ActionBar/Theme.java','''package org.telegram.ui.ActionBar;
public class Theme{public interface ResourcesProvider{int getColor(int key);
 default boolean isCompactMode(){return false;}default boolean isDark(){return false;}}}''')
    roles=put('org/telegram/messenger/yumigram/style/ThemeRoles.java','''package org.telegram.messenger.yumigram.style;
import org.telegram.ui.ActionBar.Theme;
public class ThemeRoles{public int background,surface,primaryText,secondaryText,accent,outline,error;
 public static ThemeRoles resolve(Theme.ResourcesProvider p){throw new AssertionError("unneeded");}}''')
    scoped=put('org/telegram/ui/Components/yumior/YumiorControls.java','''package org.telegram.ui.Components.yumior;
import org.telegram.ui.ActionBar.Theme;
public class YumiorControls implements Theme.ResourcesProvider{
 public YumiorTokens tokens;public YumiorTokens getTokens(){return tokens;}
 public int getColor(int k){return k==1?tokens.ink:k==2?tokens.accent:k==3?tokens.error:tokens.secondaryInk;}
 public boolean isDark(){return tokens.dark;}
}''')
    test=put('Test.java','''import org.telegram.ui.Components.yumior.*;import org.telegram.ui.ActionBar.Theme;
import java.util.Random;
public class Test{
 static int n;static void ck(boolean c){n++;if(!c)throw new AssertionError(n);}
 public static void main(String[] args){
   Theme.ResourcesProvider stock=k->0xff123456;
   ck(YumiorGroupedLabelColors.wrap(stock,()->true)==stock);
   ck(YumiorGroupedLabelColors.wrap(null,()->true)==null);
   YumiorControls scoped=new YumiorControls(); boolean[] grouped={true},enabled={true};
   Theme.ResourcesProvider label=YumiorGroupedLabelColors.wrap(scoped,()->grouped[0]&&!enabled[0]);
   Random rng=new Random(3471);
   for(int i=0;i<5000;i++){
    scoped.tokens=YumiorTokens.fromColors(rng.nextInt()|0xff000000,rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt());
    enabled[0]=true;grouped[0]=true;
    for(int key=1;key<=4;key++)ck(label.getColor(key)==scoped.getColor(key));
    enabled[0]=false;
    for(int key=1;key<=4;key++){
      int ink=label.getColor(key);
      ck(ink==scoped.tokens.disabledInk&&(ink>>>24)==255);
      ck(YumiorTokens.contrast(ink,scoped.tokens.sectionSurface)>=4.5);
      ck(YumiorTokens.contrast(ink,scoped.tokens.rowSurface)>=4.5);
    }
    ck(!label.isCompactMode()&&label.isDark()==scoped.tokens.dark);
    grouped[0]=false; // same disabled holder reused outside explicit group
    for(int key=1;key<=4;key++)ck(label.getColor(key)==scoped.getColor(key));
   }
   // Refresh while disabled, then restore the *current* accent/error rather than a cached original.
   grouped[0]=true;enabled[0]=false;
   scoped.tokens=YumiorTokens.fromColors(0xff000000,0xff000000,0xffffffff,0xffaaaaaa,0xff00ffff,0xff555555,0xffff7777);
   ck(label.getColor(2)==scoped.tokens.disabledInk);
   scoped.tokens=YumiorTokens.fromColors(0xffffffff,0xffeeeeee,0xff111111,0xff666666,0xff333399,0xff999999,0xffb30000);
   ck(label.getColor(3)==scoped.tokens.disabledInk);
   enabled[0]=true;ck(label.getColor(2)==scoped.tokens.accent&&label.getColor(3)==scoped.tokens.error);
   System.out.println("PASS "+n+" actual grouped label provider role/contrast/theme/recycle checks");
 }
}''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(d),theme,roles,scoped,str(pkg/'YumiorTokens.java'),str(helper),test],check=True)
    subprocess.run(['java','-cp',str(d),'Test'],check=True)
# Reproduce the actual adapter overload after grouped-disabled -> flat-enabled.
# Synthetic views expose state; the extracted overloads are the production code.
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    java=d/'Rebind.java'
    checkMethod=block(check,'public void setEnabled(boolean value, ArrayList<Animator> animators)')
    radioMethod=block(radio,'public void setEnabled(boolean value, boolean animated)')
    radioArray=block(radio,'public void setEnabled(boolean value, ArrayList<Animator> animators)')
    java.write_text('''import java.util.*;
public class Rebind{
 static class Animator{}
 static class ObjectAnimator extends Animator{
   static ObjectAnimator ofFloat(Object v,Object p,float a){return new ObjectAnimator();}
 }
 static class View{
   static final int VISIBLE=0;static final String ALPHA="alpha";
   boolean enabled=true;float alpha=1f;
   void setEnabled(boolean b){enabled=b;}void setAlpha(float a){alpha=a;}
   int getVisibility(){return VISIBLE;}
   View animate(){return this;}void cancel(){}View alpha(float a){alpha=a;return this;}void start(){}
 }
 static class ThemeBind{static void update(View v){}}
 static class Check extends View{
   boolean tideGroupedRow=true,scoped=true;
   View textView=new View(),valueTextView=new View(),checkBox=new View();
   boolean usesTideTextLayout(){return scoped;}
   void applyGroupedEnabled(boolean v){checkBox.setEnabled(v);}
'''+checkMethod+'''
 }
 static class Radio extends View{
   boolean tideGroupedRow=true,tideText=true;
   View textView=new View(),valueTextView=new View(),radioButton=new View();
'''+radioMethod+'\n'+radioArray+'''
 }
 static void ck(boolean yes,String m){if(!yes)throw new AssertionError(m);}
 public static void main(String[] args){
   Check c=new Check();c.setEnabled(false,(ArrayList<Animator>)null);
   ck(!c.checkBox.enabled,"grouped disabled real switch");
   c.tideGroupedRow=false;c.setEnabled(true,(ArrayList<Animator>)null);
   ck(c.enabled&&c.checkBox.enabled,"flat reused enabled switch restored");
   Radio r=new Radio();r.setEnabled(false,false);
   ck(!r.radioButton.enabled,"grouped disabled real radio");
   r.tideGroupedRow=false;r.setEnabled(true,false);
   ck(r.enabled&&r.radioButton.enabled,"flat reused enabled radio restored");
   r.setEnabled(false,(ArrayList<Animator>)null);r.setEnabled(true,(ArrayList<Animator>)null);
   ck(r.enabled&&r.radioButton.enabled,"scoped alternate overload restored");
   c.scoped=false;c.checkBox.enabled=false;c.setEnabled(true,(ArrayList<Animator>)null);
   ck(!c.checkBox.enabled,"stock switch overload unchanged");
   r.tideText=false;r.radioButton.enabled=false;r.setEnabled(true,false);
   ck(!r.radioButton.enabled,"stock radio overload unchanged");
   System.out.println("PASS 7 extracted actual child enabled/rebind/stock regression cases");
 }
}
''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(d),str(java)],check=True)
    subprocess.run(['java','-cp',str(d),'Rebind'],check=True)
print('PASS actual grouped native label source, scoped stock/alpha/disabled indicator routing')
