#!/usr/bin/env python3
"""TIDE caption visuals; native link, text, spacer and accessibility contract."""
from pathlib import Path
import hashlib,sys
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path.cwd()
base=root/'TMessagesProj/src/main/java/org/telegram/ui'
cell=(base/'Cells/TextInfoPrivacyCell.java').read_text()
adapter=(base/'Components/UniversalAdapter.java').read_text()
checks=0
def ck(test,label):
 global checks
 assert test,label
 checks+=1
def block(s,n):
 i=s.index(n); a=s.index('{',i); level=1
 for j in range(a+1,len(s)):
  level+=(s[j]=='{')-(s[j]=='}')
  if level==0: return s[i:j+1]
 raise ValueError(n)
pins={'public void updateRTL()': '351d9702e884112a68b5e49a2833337cd6626816464914e61acfe7c227bb084d', 'protected void onMeasure(': '51684d18a7d359cf7ac111141e0fe1890dbad69a97f2463f2c317d4b16a4e963', 'public void setText(CharSequence': 'bddaefdbedfacb899aa3022142c84d969455248de921924104667532ba4e187c', 'public void setTextColor(': '6f1a366c6d7c1907eeb79589605c03e3816eb78293ad76e0d1efa8bde92ec401', 'public void setTextColorByKey(': '00e851d11f36b5bbac71510829bd3f144ed1796037b02c69ddec761aba2db661', 'public void setTextGravity(': 'f13aecd00d01d84d59524182908a249263aa48785541e3f3d35f69f4158b7f85', 'public void onInitializeAccessibilityNodeInfo(': '73f7a0cd6e5eff6ab81aa04bd7ba5da7f35f5b8a1ff63f89628c9f89ec6fff34', 'public void updateColors()': '7a220ceaa8a3fe924530f77d6a14c495aa38f105eaf44e36c56786f6fccd8069'}
for n,digest in pins.items():
 ck(hashlib.sha256(block(cell,n).encode()).hexdigest()==digest,n+' native unchanged')
ck('resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls' in cell,'explicit scoped provider')
ck('? org.telegram.ui.Components.yumior.YumiorTokens.EDGE_DP : 24, resourcesProvider)' in cell,'native caption edge vs legacy')
ck('topPadding = 6;' in cell and 'bottomPadding = 8;' in cell,'compact TIDE-only spacing')
ck('TypedValue.COMPLEX_UNIT_SP, org.telegram.ui.Components.yumior.YumiorTokens.CAPTION_SP' in cell,'real accessible caption SP')
ck('else {\n            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);' in cell,'original legacy typography')
ck('textView.setMovementMethod(LinkMovementMethod.getInstance());' in cell,'native link keyboard/touch unchanged')
ck('cell2.setFixedSize(viewType == VIEW_TYPE_LARGE_SHADOW ? 220 : 12);' in adapter,'fixed spacers untouched')
ck('cell2.setFixedSize(0);\n                        cell2.setText(item.text);' in adapter,'exact body binding')
ck('if (item.accent) { // asCenterShadow' in adapter and 'cell2.getTextView().setPadding(0, dp(17), 0, dp(17));' in adapter,'centered shadow legacy/native behavior')
ck('if (tide && !TextUtils.isEmpty(item.text))' in adapter and 'cell2.getTextView().setPadding(0, dp(6), 0, dp(8));' in adapter and 'cell2.getTextView().setPadding(0, dp(10), 0, dp(17));' in adapter,'scoped compact real text and original fallback')
print('PASS',checks,'native caption source/behavior checks')

# T19: execute the actual shadow bind and the exact cell's scoped direction
# helper using deterministic view doubles. No settings, logs, or device data.
import os, subprocess, tempfile
method=block(cell,'public void setYumiorCaptionDirection(')
start=adapter.index('case VIEW_TYPE_SHADOW_COLLAPSE_BUTTON:', adapter.index('public void onBindViewHolder('))
shadow=block(adapter[start:], 'if (viewType == VIEW_TYPE_SHADOW || viewType == VIEW_TYPE_LARGE_SHADOW)')
ck('android:supportsRtl="false"' in (root/'TMessagesProj/src/main/AndroidManifest.xml').read_text(),'explicit RTL cannot depend on framework START')
ck('final boolean localizedCaption = tide && !item.accent && !TextUtils.isEmpty(item.text);' in shadow, 'only opted-in visible plain captions')
ck('cell2.setYumiorCaptionDirection(localizedCaption, LocaleController.isRTL);' in shadow,'actual rebind and restore path')
ck('LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT' in shadow and ': Gravity.START' in shadow,'explicit physical align with native fallback')
fixture=r'''
class View {static final int TEXT_DIRECTION_FIRST_STRONG_RTL=7,TEXT_DIRECTION_FIRST_STRONG_LTR=6;}
class Gravity {static final int START=0x800003,CENTER=17,LEFT=3,RIGHT=5;}
class TextUtils {static boolean isEmpty(CharSequence text){return text==null||text.length()==0;}}
class LocaleController {static boolean isRTL;}
class AndroidUtilities {static class Size {int x=400;}static final Size displaySize=new Size();}
class HintView2 {static int cutInFancyHalf(CharSequence text,Object paint){return 150;}}
class Holder {Object itemView; Holder(Object cell){itemView=cell;}}
class UItem {CharSequence text;boolean accent;UItem(CharSequence t,boolean a){text=t;accent=a;}}
class TextView extends View {
 int nativeDirection=3, direction=nativeDirection, writes,gravity, minWidth,maxWidth,width,top,bottom;
 int getTextDirection(){return direction;}
 void setTextDirection(int value){direction=value;writes++;}
 Object getPaint(){return this;}
 void setMinWidth(int value){minWidth=value;}void setMaxWidth(int value){maxWidth=value;}
 void setWidth(int value){width=value;}
 void setPadding(int l,int t,int r,int b){top=t;bottom=b;}
}
class TextInfoPrivacyCell extends View {
 private boolean yumiorCaptionDirectionApplied;
 private int yumiorCaptionOriginalDirection;
 final TextView textView=new TextView();int fixed;CharSequence text;
 TextView getTextView(){return textView;}
 void setFixedSize(int size){fixed=size;}
 void setText(CharSequence t){text=t;}CharSequence getText(){return text;}
 void setTextGravity(int gravity){textView.gravity=gravity;}
 DIRECTION_METHOD
}
public class Test {
 static int checks;
 static final int VIEW_TYPE_SHADOW=7, VIEW_TYPE_LARGE_SHADOW=8;
 static void ck(boolean value){checks++;if(!value)throw new AssertionError("case "+checks);}
 static int dp(int n){return n;}
 static void bind(TextInfoPrivacyCell cell, boolean tide,boolean rtl,boolean accent,CharSequence text,int viewType){
  LocaleController.isRTL=rtl;Holder holder=new Holder(cell);UItem item=new UItem(text,accent);View cell3=null;
  SHADOW_BIND
  ck(cell3==cell);
 }
 static void testStock(TextInfoPrivacyCell c,boolean rtl){
  int writes=c.textView.writes;bind(c,false,rtl,false,"native metadata",VIEW_TYPE_SHADOW);
  ck(c.textView.gravity==Gravity.START&&c.textView.top==10&&c.textView.bottom==17);
  ck(c.textView.writes==writes&&c.textView.direction==c.textView.nativeDirection);
 }
 public static void main(String[] args){
  TextInfoPrivacyCell c=new TextInfoPrivacyCell();testStock(c,false);testStock(c,true);
  bind(c,true,false,false,"TIDE metadata",VIEW_TYPE_SHADOW);
  ck(c.textView.gravity==Gravity.LEFT&&c.textView.direction==View.TEXT_DIRECTION_FIRST_STRONG_LTR);
  ck(c.textView.top==6&&c.textView.bottom==8&&c.fixed==0);
  bind(c,true,true,false,"نص · SHA",VIEW_TYPE_SHADOW);
  ck(c.textView.gravity==Gravity.RIGHT&&c.textView.direction==View.TEXT_DIRECTION_FIRST_STRONG_RTL);
  int wins=c.textView.writes;bind(c,true,true,false,"new actual caption",VIEW_TYPE_SHADOW);ck(c.textView.writes==wins);
  bind(c,true,false,false,"new LTR locale",VIEW_TYPE_LARGE_SHADOW);
  ck(c.textView.gravity==Gravity.LEFT&&c.textView.direction==View.TEXT_DIRECTION_FIRST_STRONG_LTR);
  bind(c,true,true,true,"center",VIEW_TYPE_SHADOW);
  ck(c.textView.gravity==Gravity.CENTER&&c.textView.direction==c.textView.nativeDirection);
  ck(c.textView.top==17&&c.textView.bottom==17&&c.textView.width==150);
  wins=c.textView.writes;bind(c,true,false,true,"center again",VIEW_TYPE_SHADOW);ck(c.textView.writes==wins&&c.textView.gravity==Gravity.CENTER);
  bind(c,true,true,false,"normal",VIEW_TYPE_SHADOW);bind(c,true,true,false,"",VIEW_TYPE_SHADOW);
  ck(c.fixed==12&&c.textView.gravity==Gravity.START&&c.textView.direction==c.textView.nativeDirection);
  ck(c.textView.top==10&&c.textView.bottom==17);
  bind(c,true,false,false,"normal",VIEW_TYPE_LARGE_SHADOW);bind(c,true,false,false,null,VIEW_TYPE_LARGE_SHADOW);
  ck(c.fixed==220&&c.textView.direction==c.textView.nativeDirection);
  bind(c,true,true,false,"scoped",VIEW_TYPE_SHADOW);bind(c,false,true,false,"native",VIEW_TYPE_SHADOW);
  ck(c.textView.gravity==Gravity.START&&c.textView.direction==c.textView.nativeDirection);
  testStock(c,true);
  // Capture the previous direction at each admission, not only when born.
  c.textView.nativeDirection=4;c.textView.direction=4;
  bind(c,true,true,false,"metadata",VIEW_TYPE_SHADOW);bind(c,false,false,true,"centered stock",VIEW_TYPE_SHADOW);
  ck(c.textView.gravity==Gravity.CENTER&&c.textView.direction==4);
  System.out.println("PASS "+checks+" actual caption rebind/direction/legacy route assertions (view doubles)");
 }
}
'''
with tempfile.TemporaryDirectory(prefix='yumior-caption-direction-') as temp:
 p=Path(temp);test=p/'Test.java'
 test.write_text(fixture.replace('DIRECTION_METHOD',method).replace('SHADOW_BIND',shadow))
 subprocess.run([os.environ.get('JAVAC','javac'),'-d',temp,str(test)],check=True)
 subprocess.run(['java','-cp',temp,'Test'],check=True)
 # API partial compilation: direct production helper against actual Android 36
 # TextView/View signatures; separate from the behavioral host doubles.
 android_jar=Path(os.environ.get('YUMIOR_ANDROID_JAR',str(root.parent/'T8-QA/android/android.jar')))
 if android_jar.is_file():
  api=p/'CaptionApi36.java'
  api.write_text('import android.view.View; import android.view.Gravity; import android.widget.TextView; class CaptionApi36 { TextView textView; boolean yumiorCaptionDirectionApplied; int yumiorCaptionOriginalDirection; '+method+' void applyGravity(boolean rtl){textView.setGravity(rtl?Gravity.RIGHT:Gravity.LEFT);} }')
  subprocess.run([os.environ.get('JAVAC','javac'),'-classpath',str(android_jar),'-d',temp,str(api)],check=True)
  print('PASS actual Android API 36 caption direction/gravity partial compilation')
 else:
  print('SKIP Android API 36 partial compile: android.jar unavailable')
