#!/usr/bin/env python3
"""Extract production Studio page-transition control flow; synthetic ScrollView contract, not Android runtime."""
from pathlib import Path
import subprocess,sys,tempfile
p=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
if p.is_dir(): p=p/'TMessagesProj/src/main/java/org/telegram/ui/YumiInterfaceSettingsActivity.java'
s=p.read_text()
start=s.index('    private void showStudioPage(')
pos=s.index('{',start);end=pos+1;depth=1
while depth:
    depth+=(s[end]=='{')-(s[end]=='}');end+=1
method=s[start:end]
# Alias fully qualified platform classes to fixture stand-ins, preserving code.
for fq in ('org.telegram.messenger.yumigram.style.ThemeRoles', 'org.telegram.messenger.yumigram.style.StyleSpec', 'android.view.accessibility.AccessibilityEvent'):
    method=method.replace(fq,fq.rsplit('.',1)[1])
new='ScrollView pageScroll' in method
if new:
    assert s.count('showStudioPage(context, pageHost, pageScroll, tabsScroll, tabViews, selectedPage,')==2, 'Both tab and fling must use same page viewport'
call='context, host, '+('scroll, ' if new else '')+'strip, tabs, selected, page, style, colors'
harness='''import java.util.*;
public class Test {
 static final class Context {}
 static final class ThemeRoles {}
 static final class InterfaceStyle {}
 static final class AccessibilityEvent {static final int TYPE_VIEW_SELECTED=4;}
 static final class CubicBezierInterpolator {static final CubicBezierInterpolator EASE_OUT_QUINT=new CubicBezierInterpolator(); CubicBezierInterpolator(float... x){} }
 static final class StyleSpec {static final class Motion {boolean spring;} Motion motion=new Motion(); static StyleSpec of(InterfaceStyle s){return new StyleSpec();}}
 static final class UiStyleManager {static boolean reduced;static boolean isReducedMotionEnabled(){return reduced;}static long duration(InterfaceStyle s,int n){return n;}}
 static final class TextView {int selectedEvents;void sendAccessibilityEvent(int type){check(type==4,"selection event");selectedEvents++;}}
 static final class YumiorPreviewStrip {boolean attached=true;List<Runnable> posted=new ArrayList<>();int centered;boolean animate;void post(Runnable r){posted.add(r);}boolean isAttachedToWindow(){return attached;}void centerChild(TextView t,boolean a){centered++;animate=a;}void drain(){for(Runnable r:posted)r.run();posted.clear();}}
 static final class ScrollView {int y, resets;void scrollTo(int x,int y){check(x==0 && y==0,"top position");this.y=y;resets++;}}
 static final class LinearLayout {static final class LayoutParams {LayoutParams(int width,int height){}};int content=-1,removes,adds;float alpha;final Anim animator=new Anim(this);Anim animate(){return animator;}void setAlpha(float f){alpha=f;}void removeAllViews(){content=-1;removes++;}void addView(int page,LayoutParams lp){content=page;adds++;}}
 static final class Anim {LinearLayout host;int starts,cancels;float alpha;Anim(LinearLayout host){this.host=host;}void cancel(){cancels++;}Anim alpha(float a){alpha=a;return this;}Anim setDuration(long d){return this;}Anim setInterpolator(CubicBezierInterpolator i){return this;}void start(){starts++;host.alpha=alpha;}}
 final Context context=new Context();final ThemeRoles colors=new ThemeRoles();final InterfaceStyle style=new InterfaceStyle();final LinearLayout host=new LinearLayout();final ScrollView scroll=new ScrollView();final YumiorPreviewStrip strip=new YumiorPreviewStrip();final TextView[] tabs={new TextView(),new TextView(),new TextView(),new TextView(),new TextView()};final int[] selected={0};int updates;
 void updateStudioTabs(TextView[] t,int page,InterfaceStyle style,ThemeRoles colors){updates++;}
 int createStudioPage(Context c,InterfaceStyle s,int page,ThemeRoles r){return page;}
'''+method+'''
 void switchPage(int page){showStudioPage('''+call+''');}
 static int checks;
 static void check(boolean cond,String desc){checks++;if(!cond)throw new AssertionError(desc);}
 public static void main(String[] args){
  for (boolean reduced:new boolean[]{false,true}) {
   UiStyleManager.reduced=reduced;
   for (int old=0;old<5;old++) for(int next=0;next<5;next++) for(int offset:new int[]{70,0,12,250,900}){
    Test t=new Test();t.selected[0]=old;t.host.content=old;t.scroll.y=offset;
    t.switchPage(next);
    if(old==next){check(t.scroll.y==offset,"same page preserves native scroll");check(t.scroll.resets==0 && t.host.adds==0 && t.updates==0,"same page does not rebuild");continue;}
    check(t.selected[0]==next && t.host.content==next,"new selection and sample");
    check(t.scroll.y==0,"BUG: previous page scroll "+offset+" inherited by new page "+next+" (reduced="+reduced+")");
    check(t.scroll.resets==1,"new page reset once");check(t.host.removes==1 && t.host.adds==1 && t.updates==1,"exactly one rebuild");
    check(t.tabs[next].selectedEvents==1,"selection accessibility event");check(t.host.animator.cancels==1 && t.host.animator.starts==(reduced?0:1),"preserve reduced-motion behavior");
    t.strip.drain();check(t.strip.centered==1 && t.strip.animate==!reduced,"preserve tab centering");
   }
   for (int invalid:new int[]{-1,5,Integer.MIN_VALUE,Integer.MAX_VALUE}) {Test t=new Test();t.scroll.y=70;t.switchPage(invalid);check(t.scroll.y==70 && t.scroll.resets==0 && t.host.adds==0,"invalid page untouched");}
   Test rapid=new Test();rapid.scroll.y=100;rapid.switchPage(1);rapid.scroll.y=100;rapid.switchPage(2);rapid.strip.drain();check(rapid.scroll.y==0 && rapid.scroll.resets==2,"rapid switch resets position each time");check(rapid.strip.centered==1,"stale tab centering guarded");
  }
  System.out.println("PASS "+checks+" source-extracted Studio page transition checks (synthetic native scroll contract)");
 }
}
'''
with tempfile.TemporaryDirectory() as path:
    tmp=Path(path);j=tmp/'Test.java';j.write_text(harness)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',str(tmp),str(j)],check=True)
    subprocess.run(['java','-cp',str(tmp),'Test'],check=True)
