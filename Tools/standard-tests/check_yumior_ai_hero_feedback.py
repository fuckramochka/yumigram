#!/usr/bin/env python3
"""Run actual AI hero palette update + shared native control state logic on host."""
from pathlib import Path
import re, subprocess, tempfile, os

repo=Path(__file__).resolve().parents[2]
ui=repo/'TMessagesProj/src/main/java/org/telegram/ui'
components=ui/'Components/yumior'
source=(ui/'YumiAiSettingsActivity.java').read_text()
style=(components/'YumiorStyle.java').read_text()
tokens=components/'YumiorTokens.java'


def block(s, signature):
    start=s.index(signature);i=s.index('{',start)+1;depth=1
    while depth:
        depth+=(s[i]=='{')-(s[i]=='}');i+=1
    return s[start:i]


hero=block(source,'private final class TideAgentHero')
update=block(hero,'public void updateColors()')
assert 'setBackground(YumiorStyle.choiceBackground(t.quickSurface, t.quickInk, t.controlOutline, false));' in update
assert 'YumiorStyle.ripple' not in update
assert 'presentFragment(new YumiAiCopilotActivity());' in hero
assert 'isAttachedToWindow() && !isFinished && canShowDownloadNotice(generation, account, owner)' in hero
assert 'final long generation = downloadUiGeneration;' in hero
assert 'final int account = currentAccount;' in hero
assert 'final long owner = settingsOwner;' in hero
assert 'setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);' in hero
assert 'setContentDescription(title.getText());' in hero
assert 'info.setClassName(android.widget.Button.class.getName());' in hero
assert '0x26000000' in block(style,'public static Drawable ripple(')  # former real state tint
methods='\n'.join(block(style,s) for s in ('public static Drawable choiceBackground(',
    'private static Drawable controlBackground(','private static GradientDrawable choiceSurface(',
    'public static void text('))
radius=re.search(r'(?:public\s+)?static\s+final\s+(?:float|int)\s+CHOICE_RADIUS_DP\s*=\s*([^;]+);',style)
assert radius, 'shared choice radius declaration'
code=r'''
import java.util.*;
import org.telegram.ui.Components.yumior.YumiorTokens;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.messenger.yumigram.style.ThemeRoles;
class AiHeroFeedback {
 static class android {
  static class R {static class attr {static int state_pressed=1,state_focused=2;}}
  static class graphics {static class PorterDuff {enum Mode{SRC_IN}}}
 }
 static class TypedValue {static int COMPLEX_UNIT_SP=2;}
 static class Typeface {static int NORMAL=0;static Typeface DEFAULT=new Typeface();static Typeface create(String x,int f){return new Typeface();}}
 static class TextView {int color,updates;void setTextSize(int unit,float sp){}void setTextColor(int c){color=c;updates++;}void setTypeface(Typeface f){}}
 static class ImageView {int color;void setColorFilter(int c,android.graphics.PorterDuff.Mode m){color=c;}}
 static class Drawable {}
 static class GradientDrawable extends Drawable {
  int fill,stroke,weight;float radius;
  void setColor(int c){fill=c;}void setCornerRadius(float r){radius=r;}void setStroke(int w,int c){weight=w;stroke=c;}
 }
 static class StateListDrawable extends Drawable {
  ArrayList<GradientDrawable> states=new ArrayList<>();ArrayList<int[]> specs=new ArrayList<>();
  void addState(int[] spec,Drawable d){specs.add(spec);states.add((GradientDrawable)d);}
 }
 static class YumiorStyle {
  static final float CHOICE_RADIUS_DP=RADIUS;
  static int dp(float n){return (int)Math.ceil(n);}
  METHODS
 }
 static class Hero {
  boolean colored;int previousSurface,previousInk,previousAccent,previousSecondary,previousOutline;
  final ImageView mark=new ImageView(),arrow=new ImageView();final TextView title=new TextView();
  StateListDrawable background;int backgroundWrites;
  Theme.ResourcesProvider getResourceProvider(){return null;}
  void setBackground(Drawable d){background=(StateListDrawable)d;backgroundWrites++;}
  UPDATE
 }
 static int checks,oldFailures;static void ck(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static void palette(Hero hero,int bg,int dialog,int primary,int secondary,int brand,int outline,int error){
  ThemeRoles next=new ThemeRoles();next.background=bg;next.surface=dialog;next.primaryText=primary;next.secondaryText=secondary;next.accent=brand;next.outline=outline;next.error=error;
  ThemeRoles.current=next;hero.updateColors();
  YumiorTokens t=YumiorTokens.resolve(null);
  ck(hero.background.states.size()==3,"three actual native visual states");
  ck(hero.background.specs.get(0)[0]==android.R.attr.state_pressed && hero.background.specs.get(1)[0]==android.R.attr.state_focused && hero.background.specs.get(2).length==0,"native state precedence");
  for(int i=0;i<3;i++){
   GradientDrawable state=hero.background.states.get(i);
   ck(state.fill==t.quickSurface,"no ink layer over threshold text");
   ck(YumiorTokens.contrast(hero.title.color,state.fill)>=4.5,"readable actual title");
   ck(YumiorTokens.contrast(hero.mark.color,state.fill)>=4.5,"readable actual mark");
   ck(YumiorTokens.contrast(hero.arrow.color,state.fill)>=4.5,"readable actual chevron");
   ck(state.radius==YumiorStyle.dp(YumiorStyle.CHOICE_RADIUS_DP),"reuse existing corner geometry");
   ck(state.weight==(i==0?3:i==1?2:0),"visible focus/press only, no fake selection");
   if(i<2)ck(YumiorTokens.contrast(state.stroke,state.fill)>=3,"actual outline visible");
  }
  int formerPressedFill=YumiorTokens.mix(t.quickSurface,t.quickInk,38d/255d);
  if(YumiorTokens.contrast(t.quickInk,formerPressedFill)<4.5)oldFailures++;
  int writes=hero.backgroundWrites,titleWrites=hero.title.updates;
  StateListDrawable bound=hero.background;
  hero.updateColors();
  ck(hero.background==bound&&hero.backgroundWrites==writes&&hero.title.updates==titleWrites,"unchanged palette leaves native states intact");
 }
 public static void main(String[]args){
  Hero hero=new Hero();
  palette(hero,0xffffffff,0xffeeeeee,0xff767676,0xff767676,0xff777777,0xff777777,0xffa00000);
  int prevOutline=hero.previousOutline, prevWrites=hero.backgroundWrites;
  palette(hero,0xffffffff,0xffeeeeee,0xff767676,0xff767676,0xff777777,0xff333333,0xffa00000);
  ck(hero.previousOutline!=prevOutline&&hero.backgroundWrites==prevWrites+1,"outline-only theme update rebinds cached native focus states");
  palette(hero,0xff000000,0xff101010,0xff888888,0xff777777,0xff8050ff,0xff555555,0xffff7777);
  Random rng=new Random(19);
  for(int i=0;i<5000;i++)palette(hero,rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt());
  ck(oldFailures>0,"proven former ripple contrast failure on legal palette");
  System.out.println("PASS "+checks+" exact AI hero palette/focus/press assertions; former ink tint fails "+oldFailures+" legal palettes (synthetic)");
 }
}
'''.replace('METHODS',methods).replace('UPDATE',update).replace('RADIUS',radius.group(1))
with tempfile.TemporaryDirectory(prefix='yumior-ai-hero-feedback-') as tmp:
    p=Path(tmp)
    files={
      'AiHeroFeedback.java':code,
      'org/telegram/ui/ActionBar/Theme.java':'package org.telegram.ui.ActionBar; public class Theme {public interface ResourcesProvider {}}',
      'org/telegram/messenger/yumigram/style/ThemeRoles.java':'package org.telegram.messenger.yumigram.style; import org.telegram.ui.ActionBar.Theme; public class ThemeRoles {public static ThemeRoles current; public int background,surface,primaryText,secondaryText,accent,outline,error; public static ThemeRoles resolve(Theme.ResourcesProvider p){return current;}}',
    }
    for name,body in files.items():
        f=p/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(body)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',tmp,*map(str,p.rglob('*.java')),str(tokens)],check=True)
    subprocess.run([os.environ.get('JAVA','java'),'-cp',tmp,'AiHeroFeedback'],check=True)
