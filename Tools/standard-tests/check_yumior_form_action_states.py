#!/usr/bin/env python3
"""Exercise actual Yumior action styling and drawable-state construction on host doubles.
Native Android drawing and accessibility dispatch are separate instrumented acceptance.
No state writes or real form credentials are used.
"""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
components = root / 'TMessagesProj/src/main/java/org/telegram/ui/Components'
ym = components / 'yumior'
forms = (ym/'YumiorFormControls.java').read_text()
style = (ym/'YumiorStyle.java').read_text()
api = (components/'YumiApiKeyBottomSheet.java').read_text()

def method(text, signature):
    start = text.index(signature)
    end = text.index('{', start) + 1
    depth = 1
    while depth:
        depth += (text[end] == '{') - (text[end] == '}')
        end += 1
    return text[start:end]

assert 'YumiorFormControls.footerAction(button, tokens, primary);' in method(api, 'private static void styleTideAction(')
assert 'if (tide) styleTideAction(cancelBtn, tokens, false);' in api
assert 'if (tide) styleTideAction(saveBtn, tokens, true);' in api
assert 'if (tide) {' in api and 'YumiorFormControls.plainAction(getKeyLink, tokens);' in api
form_methods='\n'.join(method(forms, name) for name in (
    'public static void plainAction(', 'public static void footerAction(',
    'private static Drawable actionBackground(', 'private static void bindButtonRole('))
style_methods='\n'.join(method(style, name) for name in (
    'public static Drawable rounded(', 'public static Drawable choiceBackground(',
    'private static Drawable controlBackground(', 'private static GradientDrawable choiceSurface('))
fixture=r'''
import java.util.*;
import org.telegram.ui.Components.yumior.YumiorTokens;
public class FormActionReplay {
    static class android {static class R {static class attr {static final int state_enabled=1,state_pressed=2,state_focused=3;}}}
    static class Drawable {
        int fill, stroke, strokeWidth;
        Drawable resolve(int[] state){return this;}
    }
    static class GradientDrawable extends Drawable {
        void setColor(int c){fill=c;} void setCornerRadius(float r){}
        void setStroke(int w,int c){stroke=c;strokeWidth=w;}
    }
    static boolean matches(int[] desired,int[] actual){
        for(int s:desired){boolean present=false;for(int a:actual)if(a==Math.abs(s))present=true;if((s>0)!=present)return false;}return true;
    }
    static class StateListDrawable extends Drawable {
        final List<int[]> specs=new ArrayList<>();final List<Drawable> drawables=new ArrayList<>();
        void addState(int[] s,Drawable d){specs.add(s);drawables.add(d);}
        @Override Drawable resolve(int[] state){for(int i=0;i<specs.size();i++)if(matches(specs.get(i),state))return drawables.get(i).resolve(state);throw new AssertionError();}
    }
    static class ColorStateList {
        final int[][] specs;final int[] colors;
        ColorStateList(int[][]s,int[]c){specs=s;colors=c;}
        int color(int[] state){for(int i=0;i<specs.length;i++)if(matches(specs[i],state))return colors[i];throw new AssertionError();}
    }
    static class Gravity{static int CENTER=1,LEFT=2,RIGHT=3,CENTER_VERTICAL=4;}
    static int dp(float p){return (int)Math.ceil(p);}
    static class AccessibilityNodeInfo {
        String klass, text;boolean enabled,clickable;
        void setClassName(String className){klass=className;}
    }
    static class View {
        boolean enabled=true,clickable=true,focusable;
        String label="Synthetic action";
        AccessibilityDelegate delegate;
        static class AccessibilityDelegate {
            public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info){
                info.klass="android.widget.TextView";info.text=host.label;info.enabled=host.enabled;info.clickable=host.clickable;
            }
        }
        void setAccessibilityDelegate(AccessibilityDelegate d){delegate=d;}
        void setFocusable(boolean f){focusable=f;}
        AccessibilityNodeInfo getNode(){var node=new AccessibilityNodeInfo();delegate.onInitializeAccessibilityNodeInfo(this,node);return node;}
    }
    static class TextView extends View {
        int size,ink,minHeight,padding,gravity;ColorStateList color;Drawable background;
        Runnable listener=()->{};
        void setTextColor(ColorStateList c){color=c;}
        void setBackground(Drawable d){background=d;}
        void setMinimumHeight(int h){minHeight=h;}
        void setPadding(int l,int t,int r,int b){padding=l;}
        void setGravity(int g){gravity=g;}
    }
    static class YumiorStyle {
        static final int CHOICE_RADIUS_DP=14;
        static boolean isRtl(View v){return false;}
        static void text(TextView v,int sp,int color,boolean strong){v.size=sp;v.ink=color;}
        STYLE
    }
    FORM
    static int n;
    static void ck(boolean x,String reason){n++;if(!x)throw new AssertionError(reason);}
    static void compare(YumiorTokens t, int mode){
        TextView action=new TextView();Runnable original=action.listener;String originalLabel=action.label;
        if(mode==0)plainAction(action,t);else footerAction(action,t,mode==2);
        int fill=mode==0?t.surface:mode==1?t.rowSurface:t.accent;
        int disabledFill=mode==0?t.surface:t.rowSurface;
        int e=android.R.attr.state_enabled,p=android.R.attr.state_pressed,f=android.R.attr.state_focused;
        for(int[] state:new int[][]{{e},{e,f},{e,p},{e,f,p},{},{f},{p},{f,p}}){
            boolean enabled=matches(new int[]{e},state);
            Drawable d=action.background.resolve(state);
            ck(d.fill==(enabled?fill:disabledFill),"backing changes only on disabled, never press/focus");
            ck(YumiorTokens.contrast(action.color.color(state),d.fill)>=4.5,"label readable against actual fill");
            int expectedStroke=enabled?(matches(new int[]{p},state)?3:matches(new int[]{f},state)?2:0):0;
            ck(d.strokeWidth==expectedStroke,"visible focus/press outline, absent disabled/rest");
            if(expectedStroke>0)ck(YumiorTokens.contrast(d.stroke,d.fill)>=3,"outline contrast");
        }
        ck(action.focusable&&action.minHeight==48,"keyboard focus and minimum target");
        ck(action.listener==original&&action.enabled&&action.label.equals(originalLabel),"existing input behavior unchanged");
        for(boolean enabled:new boolean[]{true,false}){
            action.enabled=enabled;
            AccessibilityNodeInfo node=action.getNode();
            ck(node.klass.equals("android.widget.Button")&&node.text.equals(originalLabel)
                    &&node.enabled==enabled&&node.clickable,"native button role preserves original label, enabled and action");
        }
    }
    static void palette(YumiorTokens t){for(int m=0;m<3;m++)compare(t,m);}
    public static void main(String[] args){
        int valid=0xff767676, white=0xffffffff;
        ck(YumiorTokens.contrast(valid,white)>=4.5,"real threshold text");
        // The old footer ripple colors the full label backing by 0x26/255 ink.
        ck(YumiorTokens.contrast(valid,YumiorTokens.mix(white,valid,38.0/255))<4.5,"old valid ink became low contrast");
        Random r=new Random(1750);
        int oldFailures=0;
        for(int i=0;i<2000;i++) {
            YumiorTokens t=YumiorTokens.fromColors(r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt());
            palette(t);
            if(YumiorTokens.contrast(t.onAccent,YumiorTokens.mix(t.accent,t.onAccent,38.0/255))<4.5||
                YumiorTokens.contrast(t.ink,YumiorTokens.mix(t.rowSurface,t.ink,38.0/255))<4.5)oldFailures++;
        }
        ck(oldFailures>0,"regression reproduced using actual valid product palettes");
        palette(YumiorTokens.fromColors(white,white,valid,valid,valid,valid,0xffff4444));
        System.out.println("PASS "+n+" actual form-action host state/palette/role assertions; old ripple failed on "+oldFailures+" real palette samples");
    }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    tmp=Path(tmp)
    (tmp/'FormActionReplay.java').write_text(fixture.replace('STYLE',style_methods).replace('FORM',form_methods))
    (tmp/'Theme.java').write_text('package org.telegram.ui.ActionBar; public class Theme { public interface ResourcesProvider {} }')
    (tmp/'ThemeRoles.java').write_text('''package org.telegram.messenger.yumigram.style;
      public class ThemeRoles { public int background,surface,primaryText,secondaryText,accent,outline,error;
      public static ThemeRoles resolve(org.telegram.ui.ActionBar.Theme.ResourcesProvider provider){return null;} }''')
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(tmp),str(tmp/'FormActionReplay.java'),
          str(tmp/'Theme.java'),str(tmp/'ThemeRoles.java'),str(ym/'YumiorTokens.java')],check=True)
    subprocess.run(['java','-cp',str(tmp),'FormActionReplay'],check=True)
