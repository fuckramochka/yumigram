#!/usr/bin/env python3
"""Exercise extracted native detail row direction and accessibility methods (synthetic JVM, not Android)."""
from pathlib import Path
import subprocess, sys, tempfile

root = Path(sys.argv[1]) if len(sys.argv)>1 else Path.cwd()
src = root/'TMessagesProj/src/main/java/org/telegram/ui'
hero = (src/'YumiAiSettingsActivity.java').read_text()
radio = (src/'Cells/DialogRadioCell.java').read_text()

def block(s, signature):
    start = s.index(signature)
    body = s.index('{', start)
    depth = 1
    for n in range(body+1, len(s)):
        depth += (s[n]=='{') - (s[n]=='}')
        if depth == 0: return s[start:n+1]
    raise AssertionError(signature)

assert 'applyDirection(org.telegram.messenger.LocaleController.isRTL);' in hero
assert 'setContentDescription(title.getText()' in hero
assert 'presentFragment(new YumiAiCopilotActivity())' in hero
assert 'subtitle.setGravity' not in block(hero,'private void applyDirection(') and 'status.setGravity' not in block(hero,'private void applyDirection(')
assert 'android:supportsRtl="false"' in (root/'TMessagesProj/src/main/AndroidManifest.xml').read_text()
assert 'private final boolean tideText;' in radio
for child in ('textView', 'valueTextView', 'radioButton'):
    assert child+'.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);' in radio
java = '''
class View {
 static final int LAYOUT_DIRECTION_LTR=0,LAYOUT_DIRECTION_RTL=1,TEXT_DIRECTION_FIRST_STRONG_LTR=6,TEXT_DIRECTION_FIRST_STRONG_RTL=7,VISIBLE=0,GONE=8;
 int l,t,r,b,visibility=VISIBLE,dx,gravity; float scale=1;
 void layout(int l,int t,int r,int b){this.l=l;this.t=t;this.r=r;this.b=b;}
 int getLeft(){return l;} int getRight(){return r;} int getTop(){return t;} int getBottom(){return b;}
 void setScaleX(float v){scale=v;} int getVisibility(){return visibility;}
}
class TextView extends View {
 CharSequence text=""; int maxLines=1; Object ellipsize=TextUtils.TruncateAt.END; boolean singleLine=true;
 CharSequence getText(){return text;} void setGravity(int g){gravity=g;} void setTextDirection(int d){dx=d;}
 void setSingleLine(boolean b){singleLine=b;} void setTextSize(int u,float v){}
 void setMaxLines(int n){maxLines=n;} void setEllipsize(Object e){ellipsize=e;}
}
class Gravity {static final int LEFT=3,RIGHT=5;}
class YumiorStyle {static int dp(int n){return n;}}
class LinearLayout extends View {
 int direction,leftPadding,rightPadding; boolean frameworkRtl; View[] children={new View(),new View(),new View()};
 void setLayoutDirection(int d){direction=d;} int getLayoutDirection(){return frameworkRtl?direction:0;}
 void setPadding(int l,int t,int r,int b){leftPadding=l;rightPadding=r;}
 int getChildCount(){return children.length;} View getChildAt(int i){return children[i];}
 protected void onMeasure(int w,int h){}
 protected void onLayout(boolean changed,int left,int top,int right,int bottom){
   int[][] bounds={{10,42},{52,200},{206,226}}; int w=right-left;
   for(int i=0;i<children.length;i++) {int a=bounds[i][0],b=bounds[i][1]; children[i].layout(getLayoutDirection()==1?w-b:a,9,getLayoutDirection()==1?w-a:b,53);}
 }
}
class Hero extends LinearLayout {
 final LinearLayout labels=new LinearLayout();
 final TextView title=new TextView(),subtitle=new TextView(),status=new TextView();
 final View arrow=children[2]; boolean rtl;
 __HERO__
}
class AccessibilityNodeInfo {
 CharSequence className="default",text="default"; boolean checkable,checked;
 void setClassName(CharSequence c){className=c;} void setText(CharSequence t){text=t;} void setCheckable(boolean b){checkable=b;} void setChecked(boolean b){checked=b;}
}
class Base extends View {public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){}}
class TextUtils {
 enum TruncateAt {END}
 static boolean isEmpty(CharSequence c){return c==null||c.length()==0;}
 static CharSequence concat(CharSequence... parts){StringBuilder b=new StringBuilder();for(CharSequence s:parts)b.append(s);return b;}
}
class Indicator {boolean checked; boolean isChecked(){return checked;}}
class TypedValue {static final int COMPLEX_UNIT_SP=2,COMPLEX_UNIT_DIP=1;}
class UiStyleManager {static int textSizeUnit(){return 2;}static float scaledTextSize(int s){return s*1.3f;}}
class Radio extends Base {
 boolean tideText=true,scalableText,tideGroupedRow; final TextView textView=new TextView(),valueTextView=new TextView(); final Indicator radioButton=new Indicator();
 void updateLayout(){}
 __RADIO__
}
public class Test {
 static int checks;
 static void ck(boolean pass,String why){if(!pass)throw new AssertionError(why);checks++;}
 static void geometry(Hero h,int[] starts,int[] ends){
   for(int i=0;i<3;i++)ck(h.children[i].getLeft()==starts[i]&&h.children[i].getRight()==ends[i]&&h.children[i].getTop()==9,"child geometry "+i);
 }
 public static void main(String[] args){
   for(boolean nativeRtl:new boolean[]{false,true}) {
    Hero h=new Hero();h.frameworkRtl=nativeRtl;
    org.telegram.messenger.LocaleController.isRTL=true;h.onMeasure(240,62);h.onLayout(true,40,20,280,82);
    geometry(h,new int[]{198,40,14},new int[]{230,188,34});
    h.onLayout(false,40,20,280,82);geometry(h,new int[]{198,40,14},new int[]{230,188,34});
    ck(h.labels.leftPadding==6&&h.labels.rightPadding==10&&h.arrow.scale==-1,"physical rtl padding/arrow");
    ck(h.title.gravity==Gravity.RIGHT&&h.title.dx==View.TEXT_DIRECTION_FIRST_STRONG_RTL,"rtl title");
    org.telegram.messenger.LocaleController.isRTL=false;h.onMeasure(240,62);h.onLayout(true,40,20,280,82);
    geometry(h,new int[]{10,52,206},new int[]{42,200,226});ck(h.labels.leftPadding==10&&h.labels.rightPadding==6&&h.arrow.scale==1,"ltr restored");
    ck(h.title.gravity==Gravity.LEFT&&h.title.dx==View.TEXT_DIRECTION_FIRST_STRONG_LTR,"ltr label");
   }
   Radio r=new Radio();r.textView.text="Style";r.valueTextView.text="Telegram";r.radioButton.checked=true;
   AccessibilityNodeInfo n=new AccessibilityNodeInfo();r.onInitializeAccessibilityNodeInfo(n);
   ck(n.className.equals("android.widget.RadioButton")&&n.checkable&&n.checked&&n.text.toString().equals("Style\\nTelegram"),"checked radio with visible value");
   r.radioButton.checked=false;r.valueTextView.visibility=View.GONE;n=new AccessibilityNodeInfo();r.onInitializeAccessibilityNodeInfo(n);
   ck(n.checkable&&!n.checked&&n.text.toString().equals("Style"),"unchecked and recycled hidden value omitted");
   r.valueTextView.visibility=View.VISIBLE;r.valueTextView.text="";n=new AccessibilityNodeInfo();r.onInitializeAccessibilityNodeInfo(n);
   ck(n.text.toString().equals("Style"),"no empty separator");
   r.setScalableText(true);ck(r.textView.maxLines==Integer.MAX_VALUE&&r.textView.ellipsize==null&&!r.textView.singleLine,"fallback permits wrapping");
   r.setScalableText(false);ck(r.textView.maxLines==1&&r.textView.ellipsize==TextUtils.TruncateAt.END&&r.textView.singleLine,"recycled ordinary line limit restored");
   r.tideGroupedRow=true;r.setScalableText(false);ck(r.textView.maxLines==Integer.MAX_VALUE&&!r.textView.singleLine,"grouped radio always measures natural label");
   r.tideGroupedRow=false;r.setScalableText(false);
   ck(r.textView.maxLines==1&&r.textView.ellipsize==TextUtils.TruncateAt.END,"grouped to flat scoped recycle restores line limit");
   // tideText is final in the actual cell; a stock holder is a new instance.
   Radio stock=new Radio();stock.tideText=false;n=new AccessibilityNodeInfo();stock.onInitializeAccessibilityNodeInfo(n);
   ck(n.className.equals("default")&&!n.checkable&&n.text.equals("default"),"non-TIDE semantics unchanged");
   stock.setScalableText(true);ck(stock.textView.maxLines==1&&stock.textView.ellipsize==TextUtils.TruncateAt.END,"non-TIDE new cap logic inactive");
   System.out.println("PASS "+checks+" native extracted detail methods (synthetic JVM)");
 }
}
'''.replace('__HERO__', '\n'.join(block(hero,sig) for sig in ('private void applyDirection(', 'protected void onMeasure(', 'protected void onLayout('))).replace('__RADIO__','\n'.join(block(radio,sig) for sig in ('public void setScalableText(', 'public void onInitializeAccessibilityNodeInfo(')))
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    sources = {'Test.java':java, 'android/widget/RadioButton.java':'package android.widget; public class RadioButton{}', 'org/telegram/messenger/LocaleController.java':'package org.telegram.messenger; public class LocaleController{ public static boolean isRTL; }'}
    paths=[]
    for name, body in sources.items():
        f=d/name; f.parent.mkdir(parents=True,exist_ok=True); f.write_text(body);paths.append(str(f))
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',tmp,*paths],check=True)
    subprocess.run(['java','-cp',tmp,'Test'],check=True)
