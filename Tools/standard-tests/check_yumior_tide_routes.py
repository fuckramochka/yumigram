#!/usr/bin/env python3
"""Exercise actual TIDE staged-route factory and existing Apply/Discard blocks on JVM.
Also verify the adapter opt-in boundary. Not Android UI or permission execution.
"""
from pathlib import Path
import re, sys, subprocess, tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
base=root/"TMessagesProj/src/main/java"
ui=base/"org/telegram/ui"
style=base/"org/telegram/messenger/yumigram/style"
def block(src,needle):
    start=src.index(needle); end=src.index("{",start)+1; depth=1
    # Selected blocks contain no string/comment braces.
    while depth:
        depth+=(src[end]=="{")-(src[end]=="}");end+=1
    return src[start:end]
iface=(ui/"YumiInterfaceSettingsActivity.java").read_text()
factory=block(iface,"static YumiInterfaceSettingsActivity forStylePreview(")
discard=block(iface,"if (item.id == ID_DISCARD_INTERFACE_STYLE)")
apply=block(iface,"if (item.id == ID_APPLY_INTERFACE_STYLE)")
assert "styleSelection.stage" in factory and "UiStyleManager.setStyle" not in factory
assert "page.tideExplicitStylePreview = true;" in factory
assert "UiStyleManager.setStyle" in apply and "UiStyleManager.setStyle" not in discard
hub=(ui/"YumiSettingsActivity.java").read_text()
preview=block(hub,"void openStylePreview(")
assert "isSettingsAccountCurrent()" in preview and "YumiInterfaceSettingsActivity.forStylePreview(style)" in preview
assert "setStyle" not in preview
theme=block(hub,"void openThemeSettings()")
assert "isSettingsAccountCurrent()" in theme and "new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)" in theme
assert "setStyle" not in theme and "put" not in theme
dashboard=(ui/"YumiDashboard.java").read_text()
assert "owner.openStylePreview(style)" in dashboard and "owner.openThemeSettings()" in dashboard
adapter=(ui/"Components/UniversalAdapter.java").read_text()
assert re.search(r"private\s+YumiorControls\s+yumiTideControls\s*;",adapter)
assert "return yumiTideControls != null && switch" in adapter
assert "yumiTideControls = enabled ? new YumiorControls(resourcesProvider) : null" in adapter
allowed={"YumiSettingsActivity.java","YumiSettingsPage.java","YumiMusicFavoritesActivity.java","YumiDiagnosticsActivity.java","PluginsActivity.kt"}
callers=set()
for p in base.rglob("*"):
    if p.suffix not in {".java",".kt"}:continue
    src=p.read_text(errors="replace")
    if p.name=="UniversalAdapter.java": continue # declaration only; checked above
    if re.search(r"\bsetYumiTideControlsEnabled\s*\(",src):
        assert re.search(r"\bsetYumiTideControlsEnabled\s*\(\s*true\s*\)",src),("No dynamic scope change",p)
        callers.add(p.name)
assert callers==allowed,("Scope violation: TIDE adapter opt-ins",callers)
# Existing child page decorator is purely visual and accessibility-hidden.
decor=(ui/"Components/yumior/YumiorPageDecoration.java").read_text()
assert "YumiorStyle.isRtl(this)" in decor and "setEnabled(false)" in decor
assert "IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS" in decor and "setClickable(false)" in decor
# Compile only extracted production action blocks and actual pure selection model.
# Resource/history/UiStyleManager stubs expose side-effect counters, no app data or runtime.
source="""
import org.telegram.messenger.yumigram.style.*;
class UiStyleManager {
 static InterfaceStyle current;
 static int writes;
 static InterfaceStyle getCurrent(){return current;}
 static void setStyle(InterfaceStyle v){current=v;writes++;}
}
class R {static class string{static final int YumiStyleTitle=1;}}
class YumiLocale {static String getString(int v){return ""+v;}}
class UItem{int id; UItem(int i){id=i;}}
class YumiInterfaceSettingsActivity{
 final InterfaceStyleSelection styleSelection=new InterfaceStyleSelection();
 boolean tideExplicitStylePreview;
 static final int ID_DISCARD_INTERFACE_STYLE=55, ID_APPLY_INTERFACE_STYLE=46;
 static int history, updates, anim;
 int styleTitleResource(InterfaceStyle s){return s.ordinal();}
 void updateList(){updates++;}
 void animateStyleChange(){anim++;}
 __FACTORY__
 void click(UItem item){__DISCARD__ __APPLY__}
}
class Test {
 static int checks;
 static void require(boolean ok,String m){checks++;if(!ok)throw new AssertionError(m);}
 static void reset(InterfaceStyle active){UiStyleManager.current=active;UiStyleManager.writes=0;YumiInterfaceSettingsActivity.history=0;YumiInterfaceSettingsActivity.updates=0;YumiInterfaceSettingsActivity.anim=0;}
 static void discard(YumiInterfaceSettingsActivity p){p.click(new UItem(55));}
 static void apply(YumiInterfaceSettingsActivity p){p.click(new UItem(46));}
 public static void main(String[] args){
 for (InterfaceStyle active:InterfaceStyle.values()) for (InterfaceStyle requested:InterfaceStyle.values()){
  reset(active);
  var p=YumiInterfaceSettingsActivity.forStylePreview(requested);
  require(UiStyleManager.current==active&&UiStyleManager.writes==0,"opening preview must not write");
  require(p.styleSelection.selected(active)==requested,"requested preview staged");
  require(p.tideExplicitStylePreview,"explicit route remains style-first even when already applied");
  discard(p);
  require(UiStyleManager.current==active&&UiStyleManager.writes==0,"discard must not write");
  require(p.styleSelection.selected(active)==active,"discard clears draft");
  apply(p);require(UiStyleManager.writes==0,"discard then apply is no-op");
  reset(active);p=YumiInterfaceSettingsActivity.forStylePreview(requested);
  apply(p);
  require(UiStyleManager.current==requested,"apply commits only requested");
  require(UiStyleManager.writes==(active==requested?0:1),"exact apply write count");
  require(YumiInterfaceSettingsActivity.history==UiStyleManager.writes,"history exactly matches writes");
  require(YumiInterfaceSettingsActivity.anim==UiStyleManager.writes,"visual callback only after explicit style change");
  apply(p);require(UiStyleManager.writes==(active==requested?0:1),"repeat apply no extra write");
  reset(active);p=YumiInterfaceSettingsActivity.forStylePreview(requested);
  UiStyleManager.current=requested; // another screen already applied this style
  apply(p);require(UiStyleManager.writes==0,"draft matching external active style no-op");
  // A newly opened page must not inherit another discarded/unapplied instance's draft.
  reset(active);p=YumiInterfaceSettingsActivity.forStylePreview(requested);
  var normal=new YumiInterfaceSettingsActivity();
  require(normal.styleSelection.selected(active)==active,"picker-local draft isolation");
  require(!normal.tideExplicitStylePreview,"ordinary route does not inherit explicit preview");
  require(UiStyleManager.writes==0,"leaving page without apply never writes");
 }
 System.out.println("PASS "+checks+" source-extracted TIDE staging/apply/discard/isolation assertions; synthetic JVM");
 }
}
""".replace("__FACTORY__",factory).replace("__DISCARD__",discard).replace("__APPLY__",apply)
source=source.replace("org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(", "recordNamedChange(")
source=source.replace("static int history, updates, anim;", "static int history, updates, anim; static void recordNamedChange(int title,String old,String next){history++;}")
with tempfile.TemporaryDirectory() as tmp:
    work=Path(tmp); java=work/"Test.java"; java.write_text(source)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-source","17","-target","17","-d",tmp,str(java),str(style/"InterfaceStyle.java"),str(style/"InterfaceStyleSelection.java")],check=True)
    subprocess.run(["java","-cp",tmp,"Test"],check=True)
print("PASS explicit native TIDE settings adapter scope and staged owner-checked routes")
