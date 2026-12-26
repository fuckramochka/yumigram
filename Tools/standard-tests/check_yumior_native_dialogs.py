#!/usr/bin/env python3
"""Native Yumior dialog allocation/scope checks; optional real SDK compile of extracted UI.
The model exercises the production layout algorithm with deterministic measuring views.
It is not an Android rendering, font measurement or live dialog test.
"""
from pathlib import Path
import subprocess
import sys
import tempfile
import re

root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
sdk=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else None
java=root/'TMessagesProj/src/main/java/org/telegram/ui'
dialog=(java/'ActionBar/AlertDialog.java').read_text()
actions_path=java/'Components/yumior/YumiorDialogActions.java'
actions=actions_path.read_text()

def block(text, needle):
    start=text.index(needle)
    i=text.index('{',start)
    depth=1
    for j in range(i+1,len(text)):
        depth+=(text[j]=='{')-(text[j]=='}')
        if depth==0:return text[start:j+1]
    raise AssertionError(needle)

assert 'return resourcesProvider instanceof YumiorControls;' in block(dialog,'private boolean usesYumiorDialog()')
assert 'TypedValue.COMPLEX_UNIT_SP' in block(dialog,'private static void setInterfaceTextSize(')
assert 'TypedValue.COMPLEX_UNIT_DIP' in block(dialog,'private static void setInterfaceTextSize(')
cell=block(dialog,'public static class AlertDialogCell')
assert 'yumior = resourcesProvider instanceof YumiorControls;' in cell
assert 'setMaxLines(Integer.MAX_VALUE)' in cell and 'setSingleLine(true)' in cell
assert 'super.onMeasure(widthMeasureSpec, heightMeasureSpec);' in cell
assert 'MeasureSpec.makeMeasureSpec(dp(itemHeight), MeasureSpec.EXACTLY)' in cell
assert 'setContentDescription(text)' in cell and 'setClassName("android.widget.Button")' in cell
assert 'usesYumiorDialog()) {\n                    scrollContainer.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,\n                            LayoutHelper.WRAP_CONTENT' in dialog
assert 'scrollContainer.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));' in dialog
assert 'Math.max(0, availableHeight - reserve), MeasureSpec.AT_MOST)' in dialog
assert 'if (buttonsLayout != null && !usesYumiorDialog())' in dialog
assert 'return usesYumiorDialog() && progressViewStyle == ALERT_TYPE_MESSAGE;' in block(dialog,'private boolean hasYumiorScrollingHeader()')
header=block(dialog,'private void attachYumiorScrollingHeader()')
assert 'scrollContainer.addView(child, params)' in header
assert 'containerView.removeView(child);' in header
assert 'titleContainer, subtitleTextView' in header
assert 'scrollContainer.addView(secondTitleTextView, index' in header
assert dialog.index('attachYumiorScrollingHeader();') < dialog.index('scrollContainer.addView(messageTextView,')
assert dialog.index('YumiorDialogActions.footerHeightLimit') < dialog.index('if (!scrollingHeader && titleContainer != null)')
assert 'layoutParams.topMargin = layoutParams.bottomMargin = 0;' in dialog
assert 'scrollContainer.setPadding(0, layoutParams.topMargin, 0, layoutParams.bottomMargin)' in dialog
assert 'buttonsLayout = new YumiorDialogActions(getContext(), verticalButtons);' in dialog
assert dialog.count('addYumiorAction(textView);')==4
assert 'return ((YumiorDialogActions) buttonsLayout).actionContainer();' in dialog
assert 'setMinHeight(dp(YumiorTokens.MIN_TARGET_DP))' in block(dialog,'private void addYumiorAction(')
assert 'setMaxLines(Integer.MAX_VALUE)' in block(dialog,'private void addYumiorAction(')
assert 'usesYumiorDialog() && !YumiorStyle.motionAllowed()' in dialog
assert '!usesYumiorDialog() && (blurredNativeBackground' in dialog
assert 'contentScrollView.setVerticalScrollBarEnabled(usesYumiorDialog());' in dialog
# Native callback and dismiss order stay unchanged, including caller-controlled
# keep-open actions. The scoped path changes presentation, not business actions.
assert '''cell.setOnClickListener(v -> {
                    if (onClickListener != null) {
                        onClickListener.onClick(AlertDialog.this, (Integer) v.getTag());
                    }
                    dismiss();
                });''' in dialog
for listener,tag,dismissal in [('positiveButtonListener','Dialog.BUTTON_POSITIVE','dismiss()'),
    ('negativeButtonListener','Dialog.BUTTON_NEGATIVE','cancel()'),
    ('neutralButtonListener','Dialog.BUTTON_NEGATIVE','dismiss()'),
    ('negative2ButtonListener','Dialog.BUTTON_NEGATIVE','cancel()')]:
    assert re.search(r'if \(textView\.isLoading\(\)\) return;\s*if \('+listener+r' != null\) \{\s*'+listener+r'\.onClick\(AlertDialog\.this, '+re.escape(tag)+r'\);\s*\}\s*if \(dismissDialogByButtons\) \{\s*'+re.escape(dismissal)+r';',dialog),listener
assert 'params.flags &= ~WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;' in dialog
assert 'params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;' in dialog
assert 'super.onMeasure(widthMeasureSpec, heightMeasureSpec)' in block(actions,'protected void onMeasure(')
assert 'MeasureSpec.AT_MOST' in block(actions,'protected void onMeasure(')
assert 'OVER_SCROLL_NEVER' in actions

with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    def put(name, data):
        path=d/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_text(data);return str(path)
    javac=['java','-m','jdk.compiler/com.sun.tools.javac.Main']
    out=d/'out';out.mkdir()
    fixture=put('Test.java','''import java.util.*;
public class Test {
static int dp(int i){return i;}
static class LocaleController {static boolean isRTL;}
static class Dialog {static final int BUTTON_POSITIVE=-1;}
static class Context {}
static class MeasureSpec {
 static final int EXACTLY=0x40000000, AT_MOST=0x80000000, UNSPECIFIED=0;
 static int makeMeasureSpec(int size,int mode){return size|mode;}
 static int getSize(int spec){return spec&0x3fffffff;}
 static int getMode(int spec){return spec&0xc0000000;}
}
static class View {
 static final int GONE=8;
 int visibility, measuredWidth, measuredHeight,left,top,right,bottom,desired=80;
 Object tag;
 int getVisibility(){return visibility;} Object getTag(){return tag;}
 int getMeasuredWidth(){return measuredWidth;} int getMeasuredHeight(){return measuredHeight;}
 void measure(int w,int h){onMeasure(w,h);}
 protected void onMeasure(int w,int h){
  int space=MeasureSpec.getSize(w);
  measuredWidth=MeasureSpec.getMode(w)==MeasureSpec.EXACTLY?space:Math.min(space,desired);
  int rows=Math.max(1,(desired+Math.max(1,measuredWidth)-1)/Math.max(1,measuredWidth));
  measuredHeight=MeasureSpec.getMode(h)==MeasureSpec.EXACTLY?MeasureSpec.getSize(h):Math.max(48,rows*24+16);
 }
 void layout(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;onLayout(true,l,t,r,b);}
 protected void onLayout(boolean c,int l,int t,int r,int b){}
 void setMeasuredDimension(int w,int h){measuredWidth=w;measuredHeight=h;}
}
static class ViewGroup extends View {
 static class LayoutParams {static final int WRAP_CONTENT=-2;LayoutParams(int a,int b){}}
 ArrayList<View> children=new ArrayList<>();
 ViewGroup(Context c){}
 int getChildCount(){return children.size();} View getChildAt(int i){return children.get(i);}
 protected LayoutParams generateDefaultLayoutParams(){return null;}
}
'''+block(actions,'public static int footerHeightLimit(')+'\n'+block(actions,'static boolean shouldStack(')+'\n'+block(actions,'private static final class ActionLayout')+'''
static void ck(boolean c,String label){if(!c)throw new AssertionError(label);}
static View b(int tag,int width){View b=new View();b.tag=tag;b.desired=width;return b;}
static void layout(ActionLayout a,int w){a.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),0);a.layout(0,0,w,a.getMeasuredHeight());}
public static void main(String[] args){
 ActionLayout a=new ActionLayout(new Context(),false);
 View pos=b(-1,90),neg=b(-2,80);
 a.children.add(pos);a.children.add(neg);layout(a,320);
 ck(!a.stacked&&neg.left==0&&pos.right==320&&neg.right+8==pos.left,"horizontal order and gap");
 ck(pos.measuredHeight==neg.measuredHeight&&pos.measuredHeight>=48,"equal 48dp+ horizontal actions");
 LocaleController.isRTL=true;layout(a,320);
 ck(neg.right==320&&pos.left==0&&neg.left==pos.right+8,"RTL geometry and hit bounds");
 LocaleController.isRTL=false;
 layout(a,102);
 ck(a.stacked&&neg.top==0&&neg.left==0&&neg.right==102&&pos.top==neg.bottom+8&&pos.right==102,"narrow stack");
 pos.desired=680;layout(a,280);
 ck(a.stacked&&pos.measuredHeight>48&&a.measuredHeight==pos.bottom,"wrapped action label gets natural height");
 View third=b(-3,36);a.children.add(third);layout(a,400);
 ck(a.stacked&&third.top==neg.bottom+8&&pos.top==third.bottom+8,"3 actions stack with primary last");
 neg.visibility=View.GONE;third.visibility=View.GONE;pos.desired=90;layout(a,150);
 ck(!a.stacked&&pos.left==0&&pos.right==150&&pos.top==0,"single action fills width");
 pos.visibility=View.GONE;layout(a,150);
 ck(a.count==0&&a.measuredHeight==0,"no visible actions");
 ActionLayout forced=new ActionLayout(new Context(),true);
 forced.children.add(b(-2,40));forced.children.add(b(-1,40));layout(forced,400);
 ck(forced.stacked,"explicit vertical builder flag");
 ck(shouldStack(false,2,160,160,8)&&!shouldStack(false,2,168,160,8),"exact fit threshold");
 System.out.println("PASS 10 production ActionLayout geometry/locale/wrap/stack/retirement regressions");
 // 175dp IME/landscape budget, 2x font long title and two long actions.
 // Header is in the natural-height body; no fixed title consumes the window.
 ActionLayout tall=new ActionLayout(new Context(),false);
 tall.children.add(b(-2,820));tall.children.add(b(-1,680));layout(tall,244);
 int panel=175, footerPadding=20;
 int footer=Math.min(footerHeightLimit(panel,0,true), tall.measuredHeight+footerPadding);
 int body=panel-footer;
 View longTitle=b(0,5800);longTitle.measure(MeasureSpec.makeMeasureSpec(228,MeasureSpec.EXACTLY),0);
 int contentHeight=longTitle.getMeasuredHeight()+180;
 ck(footer-footerPadding>=48 && body>=48,"175dp: two usable native sibling viewports");
 ck(contentHeight>body && tall.measuredHeight+footerPadding>footer,"both can scroll to natural end");
 ck(footer+body==panel && tall.children.get(1).bottom==tall.measuredHeight,"bounded panel and reachable last action");
 ck(footerHeightLimit(175,8,true)==112 && footerHeightLimit(175,8,false)==167 && footerHeightLimit(6,8,true)==0,"margin accounting and clamping");
 System.out.println("PASS 4 tiny-window footer-first and unbounded body/title regression checks");
}
}''')
    subprocess.run(javac+['-d',str(out),fixture],check=True)
    subprocess.run(['java','-cp',str(out),'Test'],check=True)
    if sdk:
        files=[]
        def add(name,data):files.append(put(name,data))
        add('org/telegram/messenger/AndroidUtilities.java','package org.telegram.messenger;public class AndroidUtilities {public static int dp(float f){return (int)Math.ceil(f);}}')
        add('org/telegram/messenger/LocaleController.java','package org.telegram.messenger;public class LocaleController {public static boolean isRTL;}')
        add('org/telegram/ui/ActionBar/Theme.java','''package org.telegram.ui.ActionBar;
public class Theme {public interface ResourcesProvider {} public static final int key_dialogButtonSelector=1,key_dialogIcon=2,key_dialogTextBlack=3;
 public static android.graphics.drawable.Drawable createSelectorDrawable(int c,int i){return null;}
 public static android.graphics.drawable.Drawable getRoundRectSelectorDrawable(int r,int c){return null;}
 public static int getColor(int k,ResourcesProvider p){return 0;}}''')
        add('org/telegram/ui/ActionBar/ThemeBind.java','''package org.telegram.ui.ActionBar;public class ThemeBind {
 public static void selectorBackground(android.view.View v,android.graphics.drawable.Drawable d,Object n,Object spec,Theme.ResourcesProvider p){}
 public static Object of(int k){return null;}
 public static void colorFilter(android.widget.ImageView v,int k,Theme.ResourcesProvider p,android.graphics.PorterDuff.Mode m){}
 public static void textColor(android.widget.TextView v,int k,Theme.ResourcesProvider p){} }''')
        add('org/telegram/ui/Components/LayoutHelper.java','''package org.telegram.ui.Components;public class LayoutHelper {
 public static final int MATCH_PARENT=-1,WRAP_CONTENT=-2;
 public static android.widget.FrameLayout.LayoutParams createFrame(int width,int height,int gravity){return null;} public static android.widget.LinearLayout.LayoutParams createLinear(int w,int h,int g,int l,int t,int r,int b){return null;}}''')
        add('org/telegram/messenger/yumigram/style/InterfaceStyle.java','package org.telegram.messenger.yumigram.style;public enum InterfaceStyle {STANDARD_TELEGRAM,OTHER}')
        add('org/telegram/messenger/yumigram/style/UiStyleManager.java','''package org.telegram.messenger.yumigram.style;public class UiStyleManager {
 public static InterfaceStyle getCurrent(){return null;}
 public static float scaledTextSizePx(android.content.Context c,float sp){return sp;}
 public static Spec spec(){return null;} public static Menu shapes(){return null;}
 public static class Spec {public Menu menu;} public static class Menu {public int itemRadius,itemHeight,horizontalInset,buttonRadius;} }''')
        add('org/telegram/ui/Components/yumior/YumiorTokens.java','''package org.telegram.ui.Components.yumior;public class YumiorTokens {
 public static final int MIN_TARGET_DP=48; public int surface,ink,controlOutline;
 public static int mix(int a,int b,double p){return a;}public static int ensure(int a,int b,double r){return a;}
 public static double contrast(int a,int b){return 5;}}''')
        add('org/telegram/ui/Components/yumior/YumiorControls.java','''package org.telegram.ui.Components.yumior;public class YumiorControls implements org.telegram.ui.ActionBar.Theme.ResourcesProvider {
 public YumiorTokens getTokens(){return null;}}''')
        add('org/telegram/ui/Components/yumior/YumiorStyle.java','''package org.telegram.ui.Components.yumior;public class YumiorStyle {
 public static boolean motionAllowed(){return true;}
 public static android.graphics.drawable.Drawable choiceBackground(int f,int i,int o,boolean c){return null;}}''')
        methods='\n'.join(block(dialog, sig) for sig in (
            'private boolean usesYumiorDialog()','private boolean hasYumiorScrollingHeader()', 'private void attachYumiorScrollingHeader()', 'private Drawable yumiorActionBackground(',
            'private void applyDialogActionBackground(','private void addYumiorAction(',
            'private int dialogButtonRadius()','private static void setInterfaceTextSize('))
        add('org/telegram/ui/ActionBar/DialogSurfaceExtract.java','''package org.telegram.ui.ActionBar;
import static org.telegram.messenger.AndroidUtilities.dp;
import android.app.Dialog;import android.content.Context;import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;import android.text.TextUtils;import android.util.TypedValue;
import android.view.*;import android.view.accessibility.AccessibilityNodeInfo;import android.widget.*;
import org.telegram.messenger.LocaleController;import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.yumior.*;
public class DialogSurfaceExtract {
 Theme.ResourcesProvider resourcesProvider;
 ViewGroup buttonsLayout;
 static final int ALERT_TYPE_MESSAGE=0; int progressViewStyle;
 View topImageView,topView; TextView titleTextView,subtitleTextView,secondTitleTextView;
 FrameLayout titleContainer; LinearLayout containerView,scrollContainer;
'''+methods+'\n'+cell+'\n}')
        subprocess.run(javac+['-cp',str(sdk),'-d',str(out),*files,str(actions_path)],check=True)
        print('PASS Android API signature compile of complete YumiorDialogActions and actual AlertDialogCell/actions; app-boundary stubs')
print('PASS scoped native dialog routes, font scaling, row/button semantics, stock callback/IME guards')
