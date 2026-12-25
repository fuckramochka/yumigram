#!/usr/bin/env python3
"""Actual choice-group Android API signature check and pure geometry/ID fixture.

No Android rendering or text measurement is claimed: StaticLayout is exercised on-device only.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

source=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
sdk=Path(sys.argv[2]).resolve() if len(sys.argv)>2 else None
helper=source/"TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorChoiceGroup.java"
metrics=helper.with_name("YumiorChoiceGroupMetrics.java")
text=helper.read_text()
assert "extends RadioButton" in text and "button.setChecked(id == selectedId)" in text
assert "button.setId(id)" in text and "onSelected.accept(id)" in text
assert "@Override public void toggle() {}" in text
assert "button.setContentDescription(this.fullLabels[i])" in text
assert "setMaxLines(Integer.MAX_VALUE)" in text and "setEllipsize" not in text
assert "StaticLayout.Builder.obtain" in text and "layout.getLineEnd" in text
assert "setMaxLines(LABEL_LINES + 1)" in text
assert "LocaleController.isRTL" in text and "params.setMarginStart" in text
assert "horizontal && rtl && getLayoutDirection() != View.LAYOUT_DIRECTION_RTL" in text
assert "width - b.getRight()" in text
assert "boolean nextHorizontal = fits(getContext(), width, visibleLabels);" in text
assert "b.setText(horizontal ? visibleLabels[i] : fullLabels[i]);" in text
assert "params.width = horizontal ? 0 : LayoutParams.MATCH_PARENT;" in text
assert "params.height = horizontal ? LayoutParams.MATCH_PARENT : LayoutParams.WRAP_CONTENT;" in text
assert "if (nextHorizontal != horizontal)" in text
assert "YumiorTokens.MIN_TARGET_DP" in text
assert "enum MarkerMode { RADIO, DENSITY, TEXT_SIZE, AVATAR }" in text
assert "itemIds, selectedId, MarkerMode.RADIO, onSelected" in text
assert "new OptionMarker(markerMode, i, ink, fill, checked)" in text
assert "case DENSITY ->" in text and "case TEXT_SIZE ->" in text and "case AVATAR ->" in text
assert "STYLE_DEFAULT follows whichever style is applied" in text
assert "if (index == 1)" in text and "canvas.drawRoundRect" in text
assert "if (checked)" in text and "canvas.drawCircle(bx, by, radius, paint)" in text

assert "boolean densityRail = horizontal && markerMode == MarkerMode.DENSITY;" in text
assert "new InsetDrawable(rail," in text and "button.setCompoundDrawables(null, null, null, null);" in text
assert "new SculptedMarker(markerMode, i, t.ink, t.accent, t.onAccent," in text
assert "marker.setBounds(0, 0, YumiorStyle.dp(48), YumiorStyle.dp(44));" in text
assert "b.setIncludeFontPadding(!horizontal);" in text
assert "markerMode != MarkerMode.DENSITY" in text
assert "YumiConfig" not in text and "SharedPreferences" not in text

with tempfile.TemporaryDirectory() as tmp:
    root=Path(tmp)
    def put(path, source):
        f=root/path
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text(source)
        return str(f)
    theme=put("org/telegram/ui/ActionBar/Theme.java", """package org.telegram.ui.ActionBar;
public class Theme { public interface ResourcesProvider {} public interface Colorable { void updateColors(); } }""")
    locale=put("org/telegram/messenger/LocaleController.java", "package org.telegram.messenger; public class LocaleController { public static boolean isRTL; }")
    tokens=put("org/telegram/ui/Components/yumior/YumiorTokens.java", """package org.telegram.ui.Components.yumior; import org.telegram.ui.ActionBar.Theme;
public class YumiorTokens { public int surface,accent,ink,onAccent,controlOutline,divider; public static final int MIN_TARGET_DP=48;
public static YumiorTokens resolve(Theme.ResourcesProvider p){return new YumiorTokens();} }""")
    style=put("org/telegram/ui/Components/yumior/YumiorStyle.java", """package org.telegram.ui.Components.yumior; import android.graphics.drawable.Drawable; import android.view.View; import android.widget.TextView;
public class YumiorStyle { public static int dp(float d){return (int)Math.ceil(d);} public static boolean isRtl(View v){return false;}
public static void text(TextView v,float s,int c,boolean b){} public static Drawable rounded(int c,float r){return null;} }""")
    main=put("org/telegram/ui/Components/yumior/ChoiceTest.java", """package org.telegram.ui.Components.yumior;
import java.util.Random;
public class ChoiceTest {
 static int n=0; static void ok(boolean yes){n++;if(!yes)throw new AssertionError("check "+n);}
 public static void main(String[] args){
     Random rng=new Random(47201);
     for(int i=0;i<20000;i++){
        int width=rng.nextInt(10000)-200,edge=rng.nextInt(200),gap=rng.nextInt(100);
        int col=YumiorChoiceGroupMetrics.columnWidth(width,edge,gap);
        ok(col>=0);ok(3L*col<=Math.max(0,width-2L*edge-2L*gap));
        float d=.75f+rng.nextFloat()*5, scale=.8f+rng.nextFloat()*1.2f;
        boolean fit=YumiorChoiceGroupMetrics.fitsGeometry(width,d,scale);
        if(fit){ok(width>=Math.ceil(360d*d));ok(scale<1.3f);}
        else if(scale>=1.3f||width<Math.ceil(360d*d)){ok(!fit);}
        int id=rng.nextInt(100000)+1;
        ok(YumiorChoiceGroupMetrics.validIds(new int[]{id,id+1,id+2},id+1));
        ok(!YumiorChoiceGroupMetrics.validIds(new int[]{id,id,id+2},id));
        ok(!YumiorChoiceGroupMetrics.validIds(new int[]{id,id+1,id+2},id+3));
     }
     ok(YumiorChoiceGroupMetrics.fitsGeometry(393,1,1));
     ok(!YumiorChoiceGroupMetrics.fitsGeometry(320,1,1));
     ok(!YumiorChoiceGroupMetrics.fitsGeometry(393,1,1.3f));
     ok(!YumiorChoiceGroupMetrics.fitsGeometry(393,1,2f));
     ok(YumiorChoiceGroupMetrics.columnWidth(393,20,6)==113);
     ok(!YumiorChoiceGroupMetrics.validIds(null,1));ok(!YumiorChoiceGroupMetrics.validIds(new int[]{0,1,2},2));
     System.out.println("PASS TIDE choice group "+n+" pure width, font threshold, and unique existing ID checks");
 }
}
""")
    out=root/"classes"
    out.mkdir()
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(out),str(metrics),main],check=True)
    subprocess.run(["java","-cp",str(out),"org.telegram.ui.Components.yumior.ChoiceTest"],check=True)
    if sdk:
        subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-cp",str(sdk),"-d",str(out),theme,locale,tokens,style,str(metrics),str(helper)],check=True)
        print("PASS actual API SDK compile for native RadioButton / StaticLayout / responsive measurement helper (app stubs only)")
