#!/usr/bin/env python3
"""Native immediate preset choice construction and actual guarded callback.
Synthetic native rows/controller only, no audio, files, credentials or Android runtime.
"""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
component=ui/'Components/yumior/YumiorImmediateRadioList.java'
player=(ui/'YumiPlayerSettingsActivity.java').read_text()
def block(s,n):
    start=s.index(n);end=s.index('{',start)+1;level=1
    while level:
        level+=(s[end]=='{')-(s[end]=='}');end+=1
    return s[start:end]
case=player[player.index('            case ID_PRESETS:'):player.index('            case ID_EQUALIZER:',player.index('            case ID_PRESETS:'))]
assert '✓' not in case and 'curve.presets.clone()' in case
assert case.index('if (!modal.accepts(d) || index < 0 || index >= options.length) return;') < case.index('curve.preset(index)')
assert '.setView(choices)' in case and 'modal.show(displayed[0]);' in case
assert 'showPresetFailure();' in case
assert case.index('curve.preset(index)') < case.index('recordNamedChange(')
assert 'd.dismiss();' in case
for lang in ['values','values-ru','values-uk','values-de']:
    values=root/'TMessagesProj/src/main/res'/lang/'strings.xml'
    assert 'name="YumiEventEqFailed"' in values.read_text()
source=component.read_text()
assert 'row.setChecked(checked);' in source and '@Override public void toggle() {}' in source
assert 'YumiorFormControls.radioIndicator(' in source
assert 'row.setSingleLine(false);' in source and 'row.setMaxLines(Integer.MAX_VALUE);' in source
assert 'row.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP));' in source

fixture=r'''
import java.util.*;
import android.content.Context;
import android.view.View;
import android.widget.RadioButton;
import android.widget.LinearLayout;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.yumior.*;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
class AlertDialog implements android.content.DialogInterface {
 boolean dismissed,showing;
 View body;
 java.util.function.Consumer<android.content.DialogInterface> callback;
 boolean isDismissed(){return dismissed;}boolean isShowing(){return showing;}
 public void dismiss(){if(dismissed)return;dismissed=true;if(callback!=null)callback.accept(this);showing=false;}
 static class Builder {
 AlertDialog dialog=new AlertDialog();
 Builder(Context c,Theme.ResourcesProvider p){}
 Builder setTitle(String title){return this;}
 Builder setView(View v){dialog.body=v;return this;}
 AlertDialog create(){return dialog;}
 }
}
class Handler {
 boolean post(Runnable work){work.run();return true;}
}
class YumiConfig {static boolean enabled=true;static boolean isEqualizerEnabled(){return enabled;}}
class YumiPlayerController {
 static Curve active;
 static int attempts;
 static class Curve {
  String[] presets;int currentPreset;boolean accept=true;
  Curve(String[] labels,int selected){presets=labels;currentPreset=selected;}
  boolean preset(int index){
   attempts++;
   if(!accept||active!=this)return false;
   active=new Curve(presets,index);return true;
  }
 }
 static Curve curve(){return active;}
}
class R{static class string{static final int YumiEqPresets=1,YumiEqDefault=2,YumiEqCustom=3,YumiEventEqFailed=4;}}
class YumiLocale{static String getString(int i){return switch(i){case 1->"Presets";case 2->"Default";case 3->"Custom";case 4->"Equalizer unavailable";default->"?";};}}
public class Test {
 static final int ID_PRESETS=1;
 Context activity=new Context();View fragmentView=new View(activity);boolean paused,isFinished;
 int currentAccount=1;int playerPageAccount=currentAccount;long playerPageOwner=UserConfig.owner;long playerDialogEpoch;
 AlertDialog visibleDialog;Handler timerHandler=new Handler();
 Object equalizerView=new Object();int updates;
 Theme.ResourcesProvider provider=new Theme.ResourcesProvider(){};
 Context getParentActivity(){return activity;}boolean isPaused(){return paused;}
 Theme.ResourcesProvider tideDialogProvider(){return provider;}
 void updateList(){updates++;}
 AlertDialog showDialog(AlertDialog d,java.util.function.Consumer<android.content.DialogInterface> cb){
  if(visibleDialog!=null)throw new AssertionError("nested dialog");
  visibleDialog=d;d.showing=true;d.callback=which->{cb.accept(which);if(which==visibleDialog)visibleDialog=null;};
  return d;
 }
 OWNER
 FAILURE
 void open(){switch(ID_PRESETS){__PRESET_BLOCK__}}
 final static String[] names={"Bass","Vocal","Soft"};
 static int checks;
 static void check(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
 static void reset(String[] labels,int selected){
  UserConfig.selectedAccount=1;UserConfig.owner=42;YumiConfig.enabled=true;
  YumiPlayerController.active=new YumiPlayerController.Curve(labels,selected);
  YumiPlayerController.attempts=0;YumiSettingsRegistry.count=0;android.widget.Toast.count=0;
 }
 RadioButton row(int n){return (RadioButton)((LinearLayout)visibleDialog.body).children.get(n);}
 static void initial(Test t,int checked){
  for(int i=0;i<names.length;i++){
   RadioButton b=t.row(i);
   check(b.checked==(i==checked),"truthful native checked "+i+" index "+checked);
   check(b.text.toString().equals(names[i]),"literal hardware label unchanged");
   check(b.minimum>=48&&b.min>=48&&b.maxLines==Integer.MAX_VALUE&&!b.singleLine&&b.focusable&&b.indicator,"native full-label/target/radio semantics");
  }
 }
 public static void main(String[] args){
  for(int selected:new int[]{-2,-1,0,1,2,8}){
   reset(names,selected);Test t=new Test();t.open();
   check(t.visibleDialog!=null,"one actual dialog for real options");
   initial(t,selected>=0&&selected<names.length?selected:-1);
   RadioButton requested=t.row(1);boolean oldChecked=requested.checked;
   requested.performClick();
   check(requested.checked==oldChecked,"native toggle does not preview unaccepted state");
   check(YumiPlayerController.attempts==1&&YumiSettingsRegistry.count==1&&YumiPlayerController.active.currentPreset==1,"same instant native hardware route once");
   check(t.visibleDialog==null&&t.updates==1&&android.widget.Toast.count==0,"successful selection dismisses and refreshes");
   requested.performClick();
   check(YumiPlayerController.attempts==1&&YumiSettingsRegistry.count==1,"dismissed row callback cannot apply again");
   t.open();initial(t,1);
   t.visibleDialog.dismiss();
  }
  reset(names,-1);Test fail=new Test();fail.open();RadioButton attempt=fail.row(2);
  YumiPlayerController.active.accept=false;
  attempt.performClick();
  check(!attempt.checked&&YumiPlayerController.active.currentPreset==-1,"rejected hardware never acquires check");
  check(YumiSettingsRegistry.count==0&&YumiPlayerController.attempts==1,"failed attempt no optimistic history");
  check(fail.visibleDialog==null&&fail.equalizerView==null&&fail.updates==1&&android.widget.Toast.count==1,"failed preset refresh and visible feedback");
  check("Equalizer unavailable".equals(android.widget.Toast.last),"localized failure copy");
  reset(names,0);Test replaced=new Test();replaced.open();RadioButton stale=replaced.row(1);
  replaced.fragmentView=new View(replaced.activity);stale.performClick();
  check(YumiPlayerController.attempts==0&&YumiSettingsRegistry.count==0&&(android.widget.Toast.count==0),"retired page cannot apply or show error");
  reset(names,0);Test switched=new Test();switched.open();stale=switched.row(2);UserConfig.owner=99;stale.performClick();
  check(YumiPlayerController.attempts==0&&YumiSettingsRegistry.count==0,"replacement owner cannot apply");
  reset(names,0);Test disabled=new Test();disabled.open();stale=disabled.row(1);YumiConfig.enabled=false;stale.performClick();
  check(YumiPlayerController.attempts==0&&YumiSettingsRegistry.count==0&&disabled.visibleDialog==null,
      "equalizer disabled after opening cannot receive a preset");
  reset(names,0);Test competing=new Test();competing.open();stale=competing.row(2);competing.visibleDialog=new AlertDialog();stale.performClick();
  check(YumiPlayerController.attempts==0&&YumiSettingsRegistry.count==0,"different visible dialog cannot apply");
  reset(names,0);Test retired=new Test();YumiPlayerController.active=null;retired.open();
  check(retired.visibleDialog==null&&retired.updates==1&&android.widget.Toast.count==1,"retired preset row refresh/error without modal");
  reset(new String[0],-1);Test empty=new Test();empty.open();
  check(empty.visibleDialog==null&&empty.updates==1&&android.widget.Toast.count==1,"empty device options no fabricated choice");
  reset(new String[]{"A",null,"C"},2);Test gaps=new Test();YumiorStyle.rtl=true;gaps.open();
  check(((LinearLayout)gaps.visibleDialog.body).children.size()==2&&gaps.row(1).checked&&gaps.row(1).direction==1&&gaps.row(1).rtlIndicator,"RTL row + original gapped selected index");
  gaps.row(1).performClick();check(YumiPlayerController.active.currentPreset==2,"skipped null option retains original index");
  YumiorStyle.rtl=false;
  System.out.println(checks+" actual native-choice, guarded preset, no-selected, and failed hardware scenarios passed (synthetic)");
 }
}
'''.replace(' OWNER',block(player,'private boolean matchesPlayerPageOwner()')+'\n'+block(player,'private final class PlayerDialogOwner')).replace(' FAILURE',block(player,'private void showPresetFailure(')).replace('__PRESET_BLOCK__',case)
# Host-only narrow Android widget and Telegram API stubs.
stubs={
'android/content/Context.java':'package android.content;public class Context{}',
'android/content/DialogInterface.java':'package android.content;public interface DialogInterface{void dismiss();}',
'android/view/View.java':'''package android.view;import android.content.Context;public class View{
 public static final int LAYOUT_DIRECTION_RTL=1,LAYOUT_DIRECTION_LTR=0,TEXT_DIRECTION_FIRST_STRONG_RTL=1,TEXT_DIRECTION_FIRST_STRONG_LTR=0;
 public int direction,minimum;public boolean focusable,attached=true; public View(Context c){}
 public interface OnClickListener{void onClick(View v);}OnClickListener listener;
 public void setOnClickListener(OnClickListener l){listener=l;}public boolean performClick(){if(listener!=null){listener.onClick(this);return true;}return false;}
 public boolean isAttachedToWindow(){return attached;}public void setLayoutDirection(int i){direction=i;}
 public void setTextDirection(int i){}public void setMinimumHeight(int n){minimum=n;}public void setFocusable(boolean v){focusable=v;}
 public void setBackground(Object o){}public void setPadding(int a,int b,int c,int d){}
}''',
'android/view/Gravity.java':'package android.view;public class Gravity{public static final int LEFT=3,RIGHT=5,CENTER_VERTICAL=16;}',
'android/text/Layout.java':'package android.text;public class Layout{public static final int BREAK_STRATEGY_HIGH_QUALITY=1,HYPHENATION_FREQUENCY_NONE=0;}',
'android/widget/LinearLayout.java':'''package android.widget;import android.view.View;import android.content.Context;import java.util.*;
 public class LinearLayout extends View{public LinearLayout(Context c){super(c);}public static int VERTICAL=1;public void setOrientation(int i){}
 public ArrayList<View> children=new ArrayList<>();public void addView(View v,LayoutParams p){children.add(v);}
 public static class LayoutParams{public static final int MATCH_PARENT=-1,WRAP_CONTENT=-2;public LayoutParams(int w,int h){}}}''',
'android/widget/RadioButton.java':'''package android.widget;import android.content.Context;import android.view.View;
 public class RadioButton extends View{public RadioButton(Context c){super(c);}
 public CharSequence text;public boolean checked,singleLine=true,indicator,rtlIndicator;public int maxLines,min;
 public void setText(CharSequence t){text=t;}public void setSingleLine(boolean b){singleLine=b;}public void setMaxLines(int n){maxLines=n;}
 public void setBreakStrategy(int i){}public void setHyphenationFrequency(int i){}public void setGravity(int i){}
 public void setMinHeight(int n){min=n;}public void setChecked(boolean v){checked=v;}public void toggle(){checked=!checked;}
 @Override public boolean performClick(){toggle();return super.performClick();}}''',
'android/widget/Toast.java':'''package android.widget;public class Toast{public static final int LENGTH_SHORT=0;public static int count;public static String last;
 public static Toast makeText(Object c,String s,int d){last=s;return new Toast();}public void show(){count++;}}''',
'org/telegram/messenger/AndroidUtilities.java':'package org.telegram.messenger;public class AndroidUtilities{public static int dp(int n){return n;}}',
'org/telegram/messenger/UserConfig.java':'package org.telegram.messenger;public class UserConfig{public static final int MAX_ACCOUNT_COUNT=16;public static int selectedAccount=1;public static long owner=42;public static UserConfig getInstance(int i){return new UserConfig();}public long getClientUserId(){return owner;}}',
'org/telegram/messenger/yumigram/settings/YumiSettingsRegistry.java':'package org.telegram.messenger.yumigram.settings;public class YumiSettingsRegistry{public static int count;public static void recordNamedChange(int i,String a,String b){count++;}}',
'org/telegram/ui/ActionBar/Theme.java':'package org.telegram.ui.ActionBar;public class Theme{public interface ResourcesProvider{}}',
'org/telegram/ui/Components/yumior/YumiorTokens.java':'package org.telegram.ui.Components.yumior;import org.telegram.ui.ActionBar.Theme;public class YumiorTokens{public static final int EDGE_DP=16,LABEL_SP=14,MIN_TARGET_DP=48;public int rowSurface=1,accent=2,surface=3,ink=4,controlOutline=5;public static YumiorTokens resolve(Theme.ResourcesProvider p){return new YumiorTokens();}public static int mix(int a,int b,double t){return a;}public static int ensure(int a,int b,double r){return a;}}',
'org/telegram/ui/Components/yumior/YumiorStyle.java':'package org.telegram.ui.Components.yumior;import android.view.View;import android.widget.RadioButton;public class YumiorStyle{public static boolean rtl;public static boolean isRtl(View v){return rtl;}public static void text(RadioButton v,float s,int c,boolean b){}public static Object choiceBackground(int a,int b,int c,boolean d){return new Object();}}',
'org/telegram/ui/Components/yumior/YumiorFormControls.java':'package org.telegram.ui.Components.yumior;import android.widget.RadioButton;public class YumiorFormControls{public static void radioIndicator(RadioButton r,int a,int b,boolean rtl){r.indicator=true;r.rtlIndicator=rtl;}}',
}
jdk=Path(os.environ.get('JAVA_HOME',str(root.parent/'T8-QA/jdk')))
javac=str(jdk/'bin/javac') if (jdk/'bin/javac').exists() else 'javac'
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else 'java'
def write_stubs(p,files):
    for name,code in files.items():
        f=p/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(code)
with tempfile.TemporaryDirectory(prefix='yumior-eq-preset-choice-') as td:
    p=Path(td);write_stubs(p,stubs);(p/'Test.java').write_text(fixture)
    subprocess.run([javac,'-d',td,str(component),*map(str,p.rglob('*.java'))],check=True)
    subprocess.run([java,'-cp',td,'Test'],check=True)
api=root.parent/'T8-QA/android/android.jar'
if api.exists():
    with tempfile.TemporaryDirectory(prefix='yumior-eq-radio-api36-') as td:
        p=Path(td)
        api_stubs={name:code for name,code in stubs.items() if name in [
            'org/telegram/messenger/AndroidUtilities.java','org/telegram/ui/ActionBar/Theme.java',
            'org/telegram/ui/Components/yumior/YumiorTokens.java']}
        api_stubs['org/telegram/ui/Components/yumior/YumiorStyle.java']='package org.telegram.ui.Components.yumior;import android.view.View;import android.widget.TextView;import android.graphics.drawable.Drawable;public class YumiorStyle{public static boolean isRtl(View v){return false;}public static void text(TextView v,float s,int c,boolean b){}public static Drawable choiceBackground(int a,int b,int c,boolean d){return null;}}'
        api_stubs['org/telegram/ui/Components/yumior/YumiorFormControls.java']='package org.telegram.ui.Components.yumior;import android.widget.RadioButton;public class YumiorFormControls{public static void radioIndicator(RadioButton r,int a,int b,boolean rtl){}}'
        write_stubs(p,api_stubs)
        subprocess.run([javac,'-cp',str(api),'-d',td,str(component),*map(str,p.rglob('*.java'))],check=True)
        print('Android API36 actual native immediate-radio component signature compile passed')
