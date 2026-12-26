#!/usr/bin/env python3
"""Run actual gray-section measurement and reset-binding methods on deterministic
host views. Native text/font, input and accessibility behavior need device test.
No user prefs, stored settings, or real reset calls.
"""
from pathlib import Path
import tempfile,subprocess

root=Path(__file__).resolve().parents[2]
ui=root/'TMessagesProj/src/main/java/org/telegram/ui'
gray=(ui/'Cells/GraySectionCell.java').read_text()
style=(ui/'Components/yumior/YumiorStyle.java').read_text()
adapter=(ui/'Components/UniversalAdapter.java').read_text()
def method(source,signature):
    a=source.index(signature);b=source.index('{',a)+1;depth=1
    while depth:
        depth+=(source[b]=='{')-(source[b]=='}');b+=1
    return source[a:b]

assert 'sectionCell.setTideResetAction(item.text, item.subtext, item.object, item.clickCallback);' in adapter
assert '''else if (tide && yumiTideResetHeadersEnabled && item.clickCallback == null
                        && TextUtils.isEmpty(item.subtext)) {
                    sectionCell.setText(item.text);''' in adapter
assert 'textView.setMaxLines(Integer.MAX_VALUE);' in gray and 'textView.setEllipsize(null);' in gray
assert 'YumiorStyle.outlineFeedback(surface, ink, YumiorStyle.CHOICE_RADIUS_DP)' in gray
assert 'ThemeBind.selectorBackground(tideResetAction' not in gray
assert 'if (tideResetAction != null) updateTideResetColors();' in gray
assert 'stroke.setColor(0x00000000);' in method(style,'private static Drawable feedbackOutline(')

# The adapter marks section headings non-clickable; RecyclerListView disables
# only the parent header on attachment, not its independent Reset child.
assert 'VIEW_TYPE_GRAY_SECTION' not in method(adapter, 'public boolean isEnabled(RecyclerView.ViewHolder holder)')
recycler=(ui/'Components/RecyclerListView.java').read_text()
assert 'child.setEnabled(((SelectionAdapter) getAdapter()).isEnabled(holder));' in method(recycler,'public void onChildAttachedToWindow(View child)')

sections='\n'.join(method(gray,k) for k in (
    'protected void onMeasure(', 'private void updateTideResetColors(', 'public void setTideResetAction(CharSequence title, CharSequence action, Object scope',
    'private void hideRightLabel(', 'public void clearTideResetAction(', 'protected void onDetachedFromWindow(',
    'public void setText(CharSequence text)'))
fixture=r'''
import java.util.*;
import org.telegram.ui.Components.yumior.YumiorTokens;
class android {
 static class graphics {static class Typeface{static final int NORMAL=0;static Object create(String s,int m){return null;}}}
 static class os {static class Build{static class VERSION{static final int SDK_INT=36;}}}
 static class text {static class Layout{
   static final int HYPHENATION_FREQUENCY_NONE=0,BREAK_STRATEGY_HIGH_QUALITY=1;
   static float getDesiredWidth(CharSequence s,Object p){return s==null?0:s.length()*14f;}
 }}
}
class TypedValue {static final int COMPLEX_UNIT_SP=1;}
class Gravity {static final int LEFT=3,RIGHT=5,TOP=48,CENTER=17,CENTER_VERTICAL=16;}
class LocaleController {static boolean isRTL;}
class TextUtils {
 static boolean equals(CharSequence a,CharSequence b){return Objects.equals(a==null?null:a.toString(),b==null?null:b.toString());}
 static boolean isEmpty(CharSequence a){return a==null||a.length()==0;}
 static CharSequence concat(CharSequence...a){StringBuilder s=new StringBuilder();for(CharSequence v:a)s.append(v);return s;}
}
class Theme {static final int key_windowBackgroundWhiteGrayText=1,key_settings_listSelector=2,key_graySection=3;static Object createSelectorDrawable(int a,int b){return null;}}
class ThemeBind {static void textColor(View v,int i,Object p){}static Object of(int i){return null;}static void selectorBackground(View v,Object a,Object b,Object c,Object d){}}
class YumiorStyle {static final int CHOICE_RADIUS_DP=14;static Outline outlineFeedback(int surface,int ink,float radius){return new Outline(surface,ink);} static class Outline {int surface,ink;Outline(int s,int i){surface=s;ink=i;}}}
class MeasureSpec {
 static final int EXACTLY=0x40000000,UNSPECIFIED=0;
 static int makeMeasureSpec(int sz,int mode){return Math.max(0,sz)|mode;}
 static int getSize(int s){return s&0x3fffffff;}
}
class View {
 static final int VISIBLE=0,GONE=8,TEXT_DIRECTION_FIRST_STRONG_RTL=4,TEXT_DIRECTION_FIRST_STRONG_LTR=3;
 interface OnClickListener{void onClick(View v);}
 int visibility=VISIBLE,width,height,gravity,dir,minHeight,paddingH,paddingV,retired;
 boolean enabled=true,attached=true,clickable,pressed;
 String description,tooltip;
 Object foreground;
 void setForeground(Object d){foreground=d;}
 Object getForeground(){return foreground;}
 FrameLayout.LayoutParams params=new FrameLayout.LayoutParams();
 OnClickListener click;
 void setVisibility(int v){visibility=v;}
 int getVisibility(){return visibility;}boolean isShown(){return attached&&visibility==VISIBLE;}
 boolean isAttachedToWindow(){return attached;}boolean isEnabled(){return enabled;}
 void setEnabled(boolean v){enabled=v;}void setClickable(boolean v){clickable=v;}
 void setFocus(boolean f){}void setFocusable(boolean f){}
 void setPressed(boolean p){pressed=p;}
 void setOnClickListener(OnClickListener l){click=l;if(l!=null)clickable=true;}
 void performClick(){if(click!=null)click.onClick(this);}
 void setContentDescription(CharSequence s){description=s==null?null:s.toString();}
 void setTooltipText(CharSequence s){tooltip=s==null?null:s.toString();}
 void cancelPendingInputEvents(){retired++;}
 void setGravity(int g){gravity=g;} void setTextDirection(int d){dir=d;}
 void setMinimumHeight(int h){minHeight=h;}
 void setPadding(int l,int t,int r,int b){paddingH=l+r;paddingV=t+b;}
 FrameLayout.LayoutParams getLayoutParams(){return params;}
 void setLayoutParams(FrameLayout.LayoutParams p){params=p;}
 int getMeasuredHeight(){return height;}
 int getPaddingLeft(){return 0;} int getPaddingRight(){return 0;}
 void measure(int w,int h){onMeasure(w,h);}
 protected void onMeasure(int w,int h){width=MeasureSpec.getSize(w);height=MeasureSpec.getSize(h);}
 protected void onDetachedFromWindow(){attached=false;}
}
class FrameLayout extends View {
 static class LayoutParams {int width=-1,height=-1,leftMargin,rightMargin,topMargin,bottomMargin,gravity;}
 ArrayList<View> children=new ArrayList<>();
 void addView(View v,LayoutParams p){v.params=p;children.add(v);v.attached=attached;}
 void removeView(View v){children.remove(v);v.attached=false;}
}
class LayoutHelper{
 static final int MATCH_PARENT=-1;
 static FrameLayout.LayoutParams createFrame(int w,int h,int g,int l,int t,int r,int b){
  var p=new FrameLayout.LayoutParams();p.width=w;p.height=h;p.gravity=g;p.leftMargin=l;p.rightMargin=r;p.topMargin=t;p.bottomMargin=b;return p;
 }
}
class TextView extends View {
 CharSequence text;
 TextView(Object c){}
 public CharSequence getAccessibilityClassName(){return "TextView";}
 void setTextColor(int ink){}
 void setTextSize(int u,int s){}void setTypeface(Object t){}void setSingleLine(boolean s){}void setMaxLines(int n){}void setEllipsize(Object e){}
 void setHyphenationFrequency(int n){}void setBreakStrategy(int n){}
 void setText(CharSequence s){text=s;}void setText(CharSequence s,boolean a){text=s;}
 CharSequence getText(){return text;}Object getPaint(){return null;}
 @Override protected void onMeasure(int w,int h){
  width=MeasureSpec.getSize(w);int available=Math.max(1,width-paddingH);
  // Deterministic large-font line model: not Android font metrics.
  int rows=(int)Math.ceil(android.text.Layout.getDesiredWidth(text,null)/available);
  height=Math.max(minHeight, Math.max(1,rows)*34+paddingV);
 }
}
class Button extends TextView{Button(){super(null);}}
public class GrayReplay extends FrameLayout{
 boolean tide=true;int sectionPaddingDp=28,layerHeight=48;
 TextView textView=new TextView(null),rightTextView=new TextView(null),tideResetAction;
 Object tideResetScope,resourcesProvider;
 String tideResetTitle,tideResetLabel;
 int resetOutlineSurface,resetOutlineInk;
 Object getContext(){return null;}
 int themeGeneration;
 int getThemedColor(int k){return k+themeGeneration;}
 static int dp(int v){return v;}
 void setText(CharSequence l,CharSequence r,OnClickListener listener){textView.setText(l);rightTextView.setText(r);rightTextView.setOnClickListener(listener);rightTextView.setVisibility(VISIBLE);}
 METHODS
 static int n;
 static void ck(boolean c,String m){n++;if(!c)throw new AssertionError(m);}
 static int invokeMeasure(GrayReplay g,int width){g.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),0);return g.height;}
 public static void main(String[] args){
  GrayReplay g=new GrayReplay();
  String longLabel="Інтерфейс та оформлення";
  String reset="Abschnitt zurücksetzen";
  g.setText(longLabel);int h=invokeMeasure(g,320);
  ck(h>48&&g.textView.height+12==h,"wrapped title-only natural height");
  ck(g.rightTextView.visibility==GONE&&g.rightTextView.click==null&&!g.rightTextView.clickable,"no empty right action");
  ck(g.textView.params.leftMargin==28&&g.textView.params.rightMargin==28,"full heading width");
  LocaleController.isRTL=true;invokeMeasure(g,320);
  ck(g.textView.dir==View.TEXT_DIRECTION_FIRST_STRONG_RTL&&g.textView.params.gravity==(Gravity.RIGHT|Gravity.TOP),"direction refreshed after recycle");
  final int[] clicks={0,0};
  g.setEnabled(false); // Actual SelectionAdapter header state at attach.
  g.setTideResetAction(longLabel,reset,"A",v->clicks[0]++);
  TextView a=g.tideResetAction;View.OnClickListener delayedA=a.click;
  ck(a.getForeground() instanceof YumiorStyle.Outline,"shared outline installed instead of tint");
  YumiorStyle.Outline outline=(YumiorStyle.Outline)a.getForeground();
  ck(outline.surface==Theme.key_graySection&&outline.ink==Theme.key_windowBackgroundWhiteGrayText,"actual backing and label roles");
  g.updateTideResetColors();ck(a.getForeground()==outline,"no redundant drawable replacement on same theme");
  g.themeGeneration=1;g.updateTideResetColors();ck(a.getForeground()!=outline,"theme change refreshes outline on current binding");
  h=invokeMeasure(g,320);
  ck(a.minHeight==48&&g.textView.params.leftMargin>a.params.leftMargin&&h>=g.textView.height+12&&h>=a.height,"RTL reset separate columns and natural height");
  ck(a.params.gravity==(Gravity.LEFT|Gravity.TOP)&&a.params.height==-1,"RTL physical action side");
  g.setTideResetAction(longLabel,reset,new String("A"),v->clicks[0]++);
  ck(g.tideResetAction==a,"equivalent semantic rebind retains native focus target");
  g.setTideResetAction(longLabel,reset,"B",v->clicks[1]++);
  TextView b=g.tideResetAction;
  ck(b!=a&&!a.attached&&!a.enabled&&a.retired==1&&a.click==null,"changed scope retires actual old native child");
  a.performClick();delayedA.onClick(a);
  ck(clicks[0]==0&&clicks[1]==0,"old deferred native and captured callback cannot invoke new binding");
  ck(!g.enabled&&b.enabled,"non-clickable header and independent enabled Reset");
  b.performClick();ck(clicks[1]==1,"current intended attached child once despite disabled header");
  b.setEnabled(false);b.performClick();ck(clicks[1]==1,"disabled independent Reset rejects programmatic/stale action");
  b.setEnabled(true);
  g.setTideResetAction(longLabel,reset,"A",v->clicks[0]++);
  ck(g.tideResetAction!=a,"ABA requires fresh actual child");
  delayedA.onClick(a);ck(clicks[0]==0,"old A never resurrects");
  TextView a2=g.tideResetAction;View.OnClickListener delayedA2=a2.click;
  g.setText(longLabel);
  delayedA2.onClick(a2);a2.performClick();h=invokeMeasure(g,320);
  ck(clicks[0]==0&&g.tideResetAction==null&&g.rightTextView.visibility==GONE&&g.textView.params.leftMargin==28&&h>48,"title-only retirement, geometry restored and stale action gone");
  g.setTideResetAction(longLabel,reset,"C",v->clicks[0]++);
  LocaleController.isRTL=false;
  invokeMeasure(g,145);
  ck(g.textView.params.height>0&&g.tideResetAction.params.topMargin==g.textView.params.height&&g.tideResetAction.params.height>=48,"tiny viewport stacks, keeps real action height");
  invokeMeasure(g,480);
  ck(g.textView.params.height==-1&&g.tideResetAction.params.topMargin==0&&g.tideResetAction.params.height==-1,"wide remeasure restores side-by-side with no stale offsets");
  g.onDetachedFromWindow();ck(g.tideResetAction.retired==1,"cancel pending reset events on detach");
  GrayReplay stock=new GrayReplay();stock.tide=false;stock.layerHeight=32;
  stock.setTideResetAction(longLabel,reset,"stock",v->{});
  ck(stock.tideResetAction==null&&stock.rightTextView.visibility==VISIBLE&&invokeMeasure(stock,320)==32,"stock fixed-height legacy path untouched");
  for(int w=100;w<900;w+=7){
   g=new GrayReplay();g.setTideResetAction(longLabel,reset,"scope",v->{});
   for(boolean rtl:new boolean[]{false,true}){
    LocaleController.isRTL=rtl;h=invokeMeasure(g,w);
    ck(h>=48&&g.tideResetAction.params.width>=0,"bounded row and actual action width");
    if(g.tideResetAction.params.topMargin==0){
      ck(g.tideResetAction.params.width>=48&&g.textView.params.leftMargin+g.textView.params.rightMargin<=w,"nonstacked target and title margins fit");
    }
   }
  }
  Random random=new Random(1938);int oldFailures=0;
  for(int i=0;i<1000;i++){
    YumiorTokens t=YumiorTokens.fromColors(random.nextInt(),random.nextInt(),random.nextInt(),random.nextInt(),random.nextInt(),random.nextInt(),random.nextInt());
    ck(YumiorTokens.contrast(t.secondaryInk,t.sectionSurface)>=4.5,"untinted actual reset label backing");
    ck(YumiorTokens.contrast(YumiorTokens.ensure(t.secondaryInk,t.sectionSurface,3),t.sectionSurface)>=3,"shared visible focus outline");
    if(YumiorTokens.contrast(t.secondaryInk,YumiorTokens.mix(t.sectionSurface,t.accent,40.0/255))<4.5)oldFailures++;
  }
  ck(oldFailures>0,"old pressed selector could reduce valid label contrast");
  System.out.println("PASS "+n+" actual gray section host measurement/RTL/retirement/rebind/stock and palette assertions; old selector maximum tint failed on "+oldFailures+" synthetic palettes");
 }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    tmp=Path(tmp)
    src=tmp/'GrayReplay.java';src.write_text(fixture.replace('METHODS',sections))
    theme=tmp/'Theme.java';theme.write_text('package org.telegram.ui.ActionBar;public class Theme {public interface ResourcesProvider{}}')
    roles=tmp/'ThemeRoles.java';roles.write_text('package org.telegram.messenger.yumigram.style;public class ThemeRoles{public int background,surface,primaryText,secondaryText,accent,outline,error;public static ThemeRoles resolve(org.telegram.ui.ActionBar.Theme.ResourcesProvider p){return null;}}')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(tmp),str(src),str(theme),str(roles),str(ui/'Components/yumior/YumiorRowLayout.java'),str(ui/'Components/yumior/YumiorTokens.java')],check=True)
    subprocess.run(['java','-cp',str(tmp),'GrayReplay'],check=True)
