#!/usr/bin/env python3
"""Actual dashboard target bindings, surface helper and production palette math.
No Android drawing, device measurements or real theme mutation."""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[1]
main=root/'TMessagesProj/src/main/java'
src=main/'org/telegram/ui/YumiDashboard.java'
style=main/'org/telegram/ui/Components/yumior/YumiorStyle.java'
source=src.read_text(); styles=style.read_text()
def method(text,signature):
    start=text.index(signature);i=text.index('{',start)+1;depth=1
    while depth:
        depth+=(text[i]=='{')-(text[i]=='}');i+=1
    return text[start:i]
binder=method(source,'private void paintTarget(View target, View feedback,')
assert 'outlineFeedback(' in binder and 'ripple(' not in binder and 'multAlpha(' not in binder
assert source.count('paintTarget(')==11
for route in (
    'paintTarget(button, () -> styleTileSurface(selected), () -> tokens.accent, YumiorStyle.CHOICE_RADIUS_DP);',
    'paintTarget(theme, () -> tokens.surface, () -> tokens.accent, 18);',
    'paintTarget(release, releaseCopy, () -> tokens.releaseSurface, () -> tokens.releaseInk, 12);',
    'paintTarget(nowPlayingToggle, this::nowPlayingToggleSurface, () -> tokens.accent, 18);',
    'paintTarget(nowPlayingPanel, () -> tokens.rowSurface, () -> tokens.accent, 24);',
    'paintTarget(edit, () -> tokens.surface, () -> tokens.accent, 12);',
    'paintTarget(tile, () -> tokens.rowSurface, () -> tokens.accent, 12);',
    'paintTarget(item, () -> tokens.surface, () -> tokens.accent, 14);',
    'int fill = styleTileSurface(selected);',
    'Theme.createRoundRectDrawable(dp(18), Theme.multAlpha(accent, .12f))',
    'if (isRenderedActionCurrent(v, actionGeneration)) owner.openStylePreview(style);',
    'if (isRenderedActionCurrent(v, actionGeneration)) owner.openThemeSettings();',
    'if (isRenderedActionCurrent(v, actionGeneration)) owner.openDashboardUpdate();',
    'bindNowPlayingAction(nowPlayingToggle, actionGeneration, true);',
    'if (isRenderedActionCurrent(v, actionGeneration)) editSlot();',
    'if (isRenderedActionCurrent(v, actionGeneration)) owner.openShortcut(action, v);',
    'tile.setOnLongClickListener',
    'tile.setOnDragListener',
    'owner.openSetting(entry.section, entry.title, entry.key);',
    'YumiorStyle.motionAllowed()',
):
    assert route in source, route
assert 'feedback.setDuplicateParentStateEnabled(true)' in binder
assert source.index('paintTarget(release, releaseCopy,') < source.index('release.addView(releaseCopy,')
assert 'YumiorTokens.ensure(ink, backingFill, 3)' in method(styles,'public static Drawable outlineFeedback(')
assert 'stroke.setColor(0x00000000)' in method(styles,'private static Drawable feedbackOutline(')
helpers='\n'.join(method(source,s) for s in ['private int styleTileSurface(','private int nowPlayingToggleSurface('])
realalpha=method((main/'org/telegram/ui/ActionBar/Theme.java').read_text(),'public static int multAlpha(')
java=r'''
import org.telegram.ui.Components.yumior.YumiorTokens;
import java.util.Random;
class DashboardContrast {
 static int checks;
 static void req(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
 static class Color{static int alpha(int c){return c>>>24;}}
 static class ColorUtils{static int setAlphaComponent(int c,int a){return (c&0xffffff)|(a<<24);}}
 static class MathUtils{static int clamp(int v,int low,int high){return Math.min(Math.max(low,v),high);}}
 static class Theme{ALPHA}
 YumiorTokens tokens;int accent;
 HELPERS
 void outline(int surface,int ink) {
    int border=YumiorTokens.ensure(ink,surface,3);
    req(YumiorTokens.contrast(border,surface)>=3,"stroke must be distinguishable against actual backing");
 }
 void palette(int bg,int dialog,int primary,int secondary,int brand,int edge,int error) {
    tokens=YumiorTokens.fromColors(bg,dialog,primary,secondary,brand,edge,error);
    accent=tokens.accent;
    req(styleTileSurface(false)==tokens.surface,"unselected tile actual base");
    req(styleTileSurface(true)==YumiorTokens.mix(tokens.surface,tokens.accent,.1),"selected actual tint");
    int tint=Theme.multAlpha(accent,.12f);
    req(nowPlayingToggleSurface()==YumiorTokens.mix(tokens.rowSurface,accent,(tint>>>24)/255.0),"toggle actual solid composite");
    outline(styleTileSurface(false),tokens.accent);
    outline(styleTileSurface(true),tokens.accent);
    outline(tokens.surface,tokens.accent);
    outline(tokens.releaseSurface,tokens.releaseInk);
    outline(nowPlayingToggleSurface(),tokens.accent);
    outline(tokens.rowSurface,tokens.accent);
    // The glyph itself keeps sufficient contrast on its real translucent backing.
    req(YumiorTokens.contrast(tokens.accent,nowPlayingToggleSurface())>=3,"toggle icon actual contrast");
    req(YumiorTokens.contrast(YumiorTokens.ensure(tokens.ink,styleTileSurface(true),4.5),styleTileSurface(true))>=4.5,"selected tile text");
    req(YumiorTokens.contrast(tokens.releaseInk,tokens.releaseSurface)>=4.5,"release label");
    req(YumiorTokens.contrast(tokens.releaseAccent,tokens.releaseSurface)>=4.5,"release status");
 }
 void run(){
    int threshold=0xff767676,white=0xffffffff;
    req(YumiorTokens.contrast(threshold,white)>=4.5,"valid previous label");
    req(YumiorTokens.contrast(threshold,YumiorTokens.mix(white,threshold,.15))<4.5,"old pressed fill broke valid label");
    palette(0xff000000,0xff101010,0xfff9f9f9,0xffaaaabb,0xffa491d5,0xff777777,0xffff4444);
    palette(0xffffffff,0xfffafafa,0xff767676,0xff767676,0xff767676,0xffaaaaaa,0xffff4444);
    Random rng=new Random(471);
    for(int i=0;i<10000;i++)palette(rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt());
    System.out.println("PASS "+checks+" exact dashboard pressed-outline palette/actual backing and route assertions");
 }
 public static void main(String[]a){new DashboardContrast().run();}
}
'''
with tempfile.TemporaryDirectory() as t:
    t=Path(t)
    (t/'DashboardContrast.java').write_text(java.replace('HELPERS',helpers).replace('ALPHA',realalpha))
    (t/'Theme.java').write_text('''package org.telegram.ui.ActionBar; public class Theme { public interface ResourcesProvider {} }''')
    (t/'ThemeRoles.java').write_text('''package org.telegram.messenger.yumigram.style; public class ThemeRoles {
      public int background,surface,primaryText,secondaryText,accent,outline,error;
      public static ThemeRoles resolve(org.telegram.ui.ActionBar.Theme.ResourcesProvider p){return null;} }''')
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',str(t),str(t/'DashboardContrast.java'),str(t/'Theme.java'),str(t/'ThemeRoles.java'),str(main/'org/telegram/ui/Components/yumior/YumiorTokens.java')],check=True)
    subprocess.run([os.environ.get('JAVA','java'),'-cp',str(t),'DashboardContrast'],check=True)
