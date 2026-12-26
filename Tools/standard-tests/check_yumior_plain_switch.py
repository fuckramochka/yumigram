#!/usr/bin/env python3
"""Source-scoped switch geometry, contrast and Android API signatures; no device rendering."""
from pathlib import Path
import os,re,sys,subprocess,tempfile
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
base=root/'TMessagesProj/src/main/java/org/telegram/ui'
source=(base/'Components/Switch.java').read_text()
header=(base/'Cells/HeaderCell.java').read_text()
sdk=Path(sys.argv[2]) if len(sys.argv)>2 else None
core=Path(sys.argv[3]) if len(sys.argv)>3 else None
tokens=base/'Components/yumior/YumiorTokens.java'
def block(text, signature):
    a=text.index(signature);i=text.index('{',a);level=1
    for j in range(i+1,len(text)):
        level+=(text[j]=='{')-(text[j]=='}')
        if level==0:return text[a:j+1]
    raise AssertionError(signature)
gate=block(source,'private boolean usesTidePlainRenderer()')
for check in ('resourcesProvider instanceof YumiorControls','getClass() == Switch.class','drawIconType == 0','iconDrawable == null','iconAnimator == null','overrideColorProgress == 0','tidePlainColors(trackColorKey, trackCheckedColorKey, thumbColorKey, thumbCheckedColorKey)'):
    assert check in gate, check
colors=block(source,'static boolean tidePlainColors(')
for token in ('track == Theme.key_switchTrack', 'checked == Theme.key_switchTrackChecked',
              'thumb == Theme.key_switchTrackBlueThumb', 'checkedThumb == Theme.key_switchTrackBlueThumbChecked',
              'thumb == Theme.key_windowBackgroundWhite', 'checkedThumb == Theme.key_windowBackgroundWhite'):
    assert token in colors,token
adapter=(base/'Components/UniversalAdapter.java').read_text()
assert re.search(r'holder.itemView instanceof TextCheckCell check\)\s*\{\s*check.getCheckBox\(\).setColors\(Theme.key_switchTrack, Theme.key_switchTrackChecked,\s*Theme.key_switchTrackBlueThumb, Theme.key_switchTrackBlueThumbChecked\);',adapter), 'Actual scoped adapter binds the recognized plain key pair'
plain=block(source,'private void drawTidePlainSwitch(')
assert 'getMeasuredWidth(), AndroidUtilities.dpf2(36)' in plain and 'getMeasuredHeight(), AndroidUtilities.dpf2(20)' in plain
assert 'LocaleController.isRTL' in plain and 'rippleDrawable.draw(canvas)' in plain
assert 'canvas.drawRoundRect(rectF, handleCorner, handleCorner, paint)' in plain
assert 'canvas.drawCircle(tx, ty' not in plain
assert 'tideCheckProgress(p)' in plain and 'tideCheckColor(track, thumb)' in plain
assert 'Theme.key_windowBackgroundGray' in plain
assert 'setChecked(' not in plain and 'startAnimation(' not in plain and 'invalidate(' not in plain
assert 'if (usesTidePlainRenderer()) {\n            drawTidePlainSwitch(canvas);\n            return;' in source
progress_method=block(source,'public void setProgress(')
checked_method=block(source,'public void setChecked(boolean checked, int iconType')
assert 'checkAnimator != null && usesTidePlainRenderer() && !YumiorStyle.motionAllowed()' in progress_method
assert 'if (iconType == 0 && usesTidePlainRenderer()) {' in checked_method
assert 'if (checked == isChecked) setProgress(checked ? 1.0f : 0.0f);' in checked_method
assert 'info.setClassName("android.widget.Switch");' in source and 'info.setChecked(isChecked);' in source
for sig in ('tidePlain ? android.util.TypedValue.COMPLEX_UNIT_SP','height = 36;','!animated && !text2 && textColorKey == Theme.key_windowBackgroundWhiteBlueHeader','Theme.key_graySectionText','tidePlain ? LayoutHelper.WRAP_CONTENT','textView.setMaxLines(Integer.MAX_VALUE)','ViewCompat.setAccessibilityHeading(this, true)'):
    assert sig in header,sig
if len(sys.argv)>4:
    old=(Path(sys.argv[4])/'TMessagesProj/src/main/java/org/telegram/ui/Components/Switch.java').read_text()
    for sig in ('public void setProgress(','public void setChecked(boolean checked, int iconType','private void animateToCheckedState(','public void setDrawRipple(','public void setOverrideColor(','public void onInitializeAccessibilityNodeInfo('):
        old_method, new_method = block(old,sig), block(source,sig)
        # The scoped guards precede, and do not modify, the original branches.
        if sig.startswith('public void setProgress('):
            marker='\n        if (progress == value)'
            new_method=new_method[:new_method.index('{')+1]+new_method[new_method.index(marker):]
        elif sig.startswith('public void setChecked(boolean checked, int iconType'):
            marker='\n        if (checked != isChecked)'
            new_method=new_method[:new_method.index('{')+1]+new_method[new_method.index(marker):]
        assert old_method==new_method,sig
    gate_text='        if (usesTidePlainRenderer()) {\n            drawTidePlainSwitch(canvas);\n            return;\n        }\n'
    assert block(old,'protected void onDraw(')==block(source,'protected void onDraw(').replace(gate_text,'')
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    def put(name,src):
        p=d/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(src);return str(p)
    # Actual source methods are exercised against actual token mix/contrast logic.
    theme_keys=sorted(set(re.findall(r'Theme\.(key_\w+)',source+header)))
    theme=put('org/telegram/ui/ActionBar/Theme.java','package org.telegram.ui.ActionBar; public class Theme {public interface ResourcesProvider {} public interface Colorable{void updateColors();} public static int getColor(int key,ResourcesProvider provider){return 0;}'+''.join('public static final int '+key+'='+str(i+1)+';' for i,key in enumerate(theme_keys))+'}')
    roles=put('org/telegram/messenger/yumigram/style/ThemeRoles.java','package org.telegram.messenger.yumigram.style; public class ThemeRoles { public int background,surface,primaryText,secondaryText,accent,outline,error;public static ThemeRoles resolve(org.telegram.ui.ActionBar.Theme.ResourcesProvider p){return null;} }')
    methods='\n'.join(block(source,sig) for sig in ('static boolean tidePlainColors(','static float tideThumbRadius(','static float tideThumbCenter(','static int tideThumbColor(','static float tideTrackCorner(','static float tideHandleCorner(','static float tideCheckProgress(','static int tideCheckColor('))
    tests=put('Test.java','''import org.telegram.ui.Components.yumior.YumiorTokens; import org.telegram.ui.ActionBar.Theme; import java.util.Random;
public class Test {'''+methods+'''
public static void main(String[] args){Random rng=new Random(971); int checks=0;
 if(!tidePlainColors(Theme.key_switchTrack,Theme.key_switchTrackChecked,Theme.key_switchTrackBlueThumb,Theme.key_switchTrackBlueThumbChecked)
  ||!tidePlainColors(Theme.key_switchTrack,Theme.key_switchTrackChecked,Theme.key_windowBackgroundWhite,Theme.key_windowBackgroundWhite)
  ||tidePlainColors(Theme.key_fill_RedNormal,Theme.key_switchTrackChecked,Theme.key_switchTrackBlueThumb,Theme.key_switchTrackBlueThumbChecked)
  ||tidePlainColors(Theme.key_switchTrack,Theme.key_switchTrackChecked,Theme.key_switchTrackBlueThumb,Theme.key_windowBackgroundWhite))throw new AssertionError("exact actual/plain versus custom colors");
 for(int i=0;i<1000;i++){
  float w=.25f+rng.nextFloat()*100,h=.25f+rng.nextFloat()*100,inset=Math.min(3,Math.min(w,h)*.25f);
  float p=rng.nextFloat(),r=tideThumbRadius(w,h,inset),left=tideThumbCenter(w,h,inset,p,false),right=tideThumbCenter(w,h,inset,p,true);
  if(r<0||2*r>h+.01||left-r<-.01||left+r>w+.01||right-r<-.01||right+r>w+.01||Math.abs(left+right-w)>.01)throw new AssertionError("native bounds/RTL");
  int off=rng.nextInt()|0xff000000,on=rng.nextInt()|0xff000000,track=YumiorTokens.mix(off,on,p),color=tideThumbColor(rng.nextInt()|0xff000000,rng.nextInt()|0xff000000,track,p);
  if(YumiorTokens.contrast(color,track)<3)throw new AssertionError("thumb intermediate contrast");
  if(tideTrackCorner(w,h)<0||tideTrackCorner(w,h)>Math.min(w,h)*.5f||tideHandleCorner(r)<0||tideHandleCorner(r)>r)throw new AssertionError("soft square radii");
  if(YumiorTokens.contrast(tideCheckColor(track,color),color)<4.5)throw new AssertionError("visible on check contrast");
  if(tideCheckProgress(p)<0||tideCheckProgress(p)>1)throw new AssertionError("on check alpha");
  checks+=5;
 }
 if(tideThumbRadius(36,20,3)!=7||tideThumbCenter(36,20,3,0,false)!=10||tideThumbCenter(36,20,3,1,false)!=26)throw new AssertionError("36×20 geometry");
 if(tideCheckProgress(0f)!=0f||tideCheckProgress(.45f)!=0f||tideCheckProgress(1f)!=1f||tideCheckProgress(Float.NaN)!=0f)throw new AssertionError("only actual on approach gets checkmark");
 System.out.println("PASS "+checks+" Yumior outline/handle geometry, RTL and intermediate contrast assertions (native stock drawing unchanged)");}
}''')
    javac=['java','-m','jdk.compiler/com.sun.tools.javac.Main']
    out=d/'out';out.mkdir()
    subprocess.run(javac+['-d',str(out),theme,roles,str(tokens),tests],check=True)
    subprocess.run(['java','-cp',str(out),'Test'],check=True)
    motion=put('MotionTest.java', """class MotionParent { protected void onDetachedFromWindow(){} }
    public class MotionTest extends MotionParent {
    static class YumiorStyle { static boolean allowed=true; static boolean motionAllowed(){return allowed;} }
    static class Animator { boolean canceled; void cancel(){canceled=true;} }
    static class Ripple { int jumps; void jumpToCurrentState(){jumps++;} }
    Ripple rippleDrawable;
    boolean drawRipple;
    int unscheduled;
    void setDrawRipple(boolean pressed){drawRipple=pressed;}
    void unscheduleDrawable(Ripple r){if(r==rippleDrawable)unscheduled++;}
    interface OnCheckedChangeListener {void onCheckedChanged(MotionTest view,boolean checked);}
    Animator checkAnimator;
    boolean scoped=true, attachedToWindow=true, isChecked;
    float progress;
    int starts, callbacks;
    OnCheckedChangeListener onCheckedChangeListener=(view,checked)->callbacks++;
    boolean usesTidePlainRenderer(){return scoped;}
    void invalidate(){}
    void animateToCheckedState(boolean checked){starts++;checkAnimator=new Animator();}
    void setDrawIconType(int type,boolean animate){}
    """+block(source,'private void cancelCheckAnimator()')+progress_method+checked_method
    +block(source,'protected void onDetachedFromWindow()')+"""
    static void assertTrue(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] a){
      MotionTest v=new MotionTest();
      v.setChecked(true,0,true);
      assertTrue(v.starts==1&&v.callbacks==1&&v.checkAnimator!=null,"normal scoped animation");
      v.setProgress(.3f);
      Animator old=v.checkAnimator;
      YumiorStyle.allowed=false;
      v.setChecked(true,0,true);
      assertTrue(old.canceled&&v.checkAnimator==null&&v.progress==1f&&v.callbacks==1,"same-state reduced-motion rebind settles");
      v.setChecked(false,0,true);
      assertTrue(v.progress==0f&&v.starts==1&&v.callbacks==2,"reduced-motion toggle snaps");
      YumiorStyle.allowed=true;
      v.setChecked(true,0,true);v.setProgress(.2f);old=v.checkAnimator;
      YumiorStyle.allowed=false;
      v.setProgress(.4f);
      assertTrue(old.canceled&&v.checkAnimator==null&&v.progress==1f,"live reduction during animation settles");
      YumiorStyle.allowed=true;
      v.setChecked(false,0,true);old=v.checkAnimator;
      v.setChecked(true,0,true);
      assertTrue(old.canceled&&v.checkAnimator!=old&&v.starts==4,"scoped rapid retarget cancels old animator");
      old=v.checkAnimator;v.setProgress(.6f);
      v.setChecked(true,0,false);
      assertTrue(old.canceled&&v.progress==1f&&v.checkAnimator==null,"nonanimated same-state recycle");
      YumiorStyle.allowed=false;
      MotionTest stock=new MotionTest();stock.scoped=false;stock.setChecked(true,0,true);
      assertTrue(stock.starts==1&&stock.checkAnimator!=null,"unscoped behavior untouched");
      old=stock.checkAnimator;stock.setProgress(.3f);stock.setChecked(true,0,true);
      assertTrue(stock.checkAnimator==old&&!old.canceled&&stock.progress==.3f,"unscoped same state unchanged");
      MotionTest icon=new MotionTest();icon.setChecked(true,2,true);
      assertTrue(icon.starts==1&&icon.checkAnimator!=null,"nonplain requested icon unaffected");
      YumiorStyle.allowed=true;
      MotionTest detached=new MotionTest();
      detached.setChecked(true,0,true);detached.setProgress(.35f);
      Animator canceledOnReverse=detached.checkAnimator;
      detached.setChecked(false,0,true);
      assertTrue(canceledOnReverse.canceled&&detached.starts==2&&detached.callbacks==2,"true/false reversal retires prior animation");
      old=detached.checkAnimator;detached.setProgress(.23f);
      detached.rippleDrawable=new Ripple();detached.drawRipple=true;
      detached.onDetachedFromWindow();
      assertTrue(!detached.attachedToWindow&&old.canceled&&detached.checkAnimator==null
          &&detached.progress==0f&&!detached.isChecked&&detached.callbacks==2,"detach settles real off state without callback");
      assertTrue(!detached.drawRipple&&detached.rippleDrawable.jumps==1&&detached.unscheduled==1,"retire former window ripple");
      detached.setChecked(true,0,true);
      assertTrue(detached.progress==1f&&detached.checkAnimator==null&&detached.starts==2&&detached.callbacks==3,"detached rebind settles new truth immediately");
      detached.attachedToWindow=true;
      detached.setChecked(true,0,true);
      assertTrue(detached.progress==1f&&detached.callbacks==3&&detached.starts==2,"same-ID reattach without stale animation/callback");
      detached.setChecked(false,0,true);detached.setProgress(.8f);
      detached.setChecked(true,0,true);old=detached.checkAnimator;detached.setProgress(.7f);
      detached.onDetachedFromWindow();
      assertTrue(old.canceled&&detached.progress==1f&&detached.isChecked&&detached.callbacks==5,"detach during reversed on-state settles checked truth");
      stock.rippleDrawable=new Ripple();stock.drawRipple=true;old=stock.checkAnimator;
      stock.onDetachedFromWindow();
      assertTrue(old==stock.checkAnimator&&!old.canceled&&stock.progress==.3f
          &&stock.rippleDrawable.jumps==0&&stock.drawRipple&&stock.unscheduled==0,"legacy detach unchanged");
      System.out.println("PASS 16 extracted scoped switch motion/recycle/retarget/detach and stock-path checks");
    }
}""")
    subprocess.run(javac+['-d',str(out),motion],check=True)
    subprocess.run(['java','-cp',str(out),'MotionTest'],check=True)

    if sdk:
        files=[theme,roles]
        def add(name,src):files.append(put(name,src))
        add('org/telegram/messenger/AndroidUtilities.java','package org.telegram.messenger;public class AndroidUtilities {public static float density=1; public static int dp(float x){return 0;} public static float dpf2(float x){return x;}public static android.graphics.Typeface bold(){return null;}}')
        add('org/telegram/messenger/LocaleController.java','package org.telegram.messenger;public class LocaleController {public static boolean isRTL;}')
        add('org/telegram/ui/Components/yumior/YumiorStyle.java','package org.telegram.ui.Components.yumior;public class YumiorStyle {public static boolean motionAllowed(){return true;}}')
        add('org/telegram/ui/Components/yumior/YumiorControls.java','package org.telegram.ui.Components.yumior;public class YumiorControls implements org.telegram.ui.ActionBar.Theme.ResourcesProvider {}')
        add('org/telegram/ui/Cells/BaseCell.java','package org.telegram.ui.Cells;public class BaseCell {public static class RippleDrawableSafe extends android.graphics.drawable.RippleDrawable {public RippleDrawableSafe(android.content.res.ColorStateList c,android.graphics.drawable.Drawable x,android.graphics.drawable.Drawable y){super(c,x,y);}}}')
        add('org/telegram/ui/Components/CubicBezierInterpolator.java','package org.telegram.ui.Components;public class CubicBezierInterpolator{public static Object EASE_OUT_QUINT;}')
        add('me/vkryl/android/animator/BoolAnimator.java','package me.vkryl.android.animator;public class BoolAnimator {public BoolAnimator(Object a,Object b,long c,boolean d){}public void setValue(boolean a,boolean b){}public float getFloatValue(){return 0;}}')
        add('androidx/annotation/Keep.java','package androidx.annotation;public @interface Keep {}')
        add('org/telegram/ui/ActionBar/ThemeBind.java','package org.telegram.ui.ActionBar;public class ThemeBind {public static void textColor(android.view.View v,int k,Theme.ResourcesProvider p){}}')
        add('org/telegram/ui/ActionBar/SimpleTextView.java','package org.telegram.ui.ActionBar;public class SimpleTextView extends android.view.View {public SimpleTextView(android.content.Context c){super(c);}public void setTextSize(int s){}public void setGravity(int g){}public void setText(CharSequence s){}}')
        add('org/telegram/ui/Components/AnimatedTextView.java','package org.telegram.ui.Components;public class AnimatedTextView extends android.view.View{public AnimatedTextView(android.content.Context c){super(c);}public void setTextSize(int s){}public void setTextColor(int c){}public void setTypeface(android.graphics.Typeface t){}public void setGravity(int g){}public void setOnWidthUpdatedListener(Runnable r){}public void setText(CharSequence s,boolean b){}public D getDrawable(){return null;}public static class D{public void setHacks(boolean a,boolean b,boolean c){}public float getCurrentWidth(){return 0;}}}')
        add('org/telegram/ui/Components/LayoutHelper.java','package org.telegram.ui.Components;public class LayoutHelper {public static final int MATCH_PARENT=-1,WRAP_CONTENT=-2;public static android.widget.FrameLayout.LayoutParams createFrame(int w,int h,int g,float l,float t,float r,float b){return null;}}')
        add('org/telegram/messenger/yumigram/style/UiStyleManager.java','package org.telegram.messenger.yumigram.style;public class UiStyleManager{public static class Metrics{public int sectionHeaderHeight;}public static Metrics settingsMetrics(){return null;}public static float scaledTextSizePx(android.content.Context c,float f){return f;}public static int textSizeUnit(){return 0;}public static float scaledTextSize(float f){return f;}}')
        classpath=str(sdk)+(os.pathsep+str(core) if core else '')
        subprocess.run(javac+['-cp',classpath,'-d',str(out),*files,str(tokens),str(base/'Components/Switch.java'),str(base/'Cells/HeaderCell.java')],check=True)
        print('PASS actual API SDK compile of Switch/HeaderCell with app boundary stubs; no Android runtime')
