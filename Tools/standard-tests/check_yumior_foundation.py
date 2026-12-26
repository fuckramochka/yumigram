#!/usr/bin/env python3
"""Host color and live control fixtures; optional Android SDK compile (not an Android renderer)."""
import argparse
from pathlib import Path
import subprocess
import tempfile

PARSER = argparse.ArgumentParser()
PARSER.add_argument("checkout", type=Path)
PARSER.add_argument("--android-jar", type=Path)
args = PARSER.parse_args()
java = args.checkout.resolve() / "TMessagesProj/src/main/java"
foundation = java / "org/telegram/ui/Components/yumior"
style_source = (foundation / "YumiorStyle.java").read_text()
assert "LocaleController.isRTL || view.getLayoutDirection()" in style_source, "Telegram locale RTL must not depend on framework supportsRtl"
form_source = (foundation / "YumiorFormControls.java").read_text()
assert "YumiorStyle.outlinedControlBackground(tokens.rowSurface, tokens.ink, tokens.controlOutline)" in form_source
control_background = style_source.split("private static Drawable controlBackground(", 1)[1].split("private static GradientDrawable choiceSurface",1)[0]
assert "RippleDrawable" not in control_background
assert "choiceSurface(fill, focusedOutline, 3f)" in control_background
assert "choiceSurface(fill, focusedOutline, 2f)" in control_background
assert "choiceSurface(fill, restingOutline, restingStroke)" in control_background
assert "return controlBackground(fill, ink, outline, 1f);" in style_source
assert "checked ? 1.5f : 0f" in style_source
assert control_background.index("state_pressed") < control_background.index("state_focused")
assert "YumiorTokens.MIN_TARGET_DP" in form_source
plain = form_source.split("public static void plainAction(", 1)[1].split("public static boolean stackFooter(", 1)[0]
assert "YumiorStyle.choiceBackground(tokens.surface, ink, tokens.controlOutline, false)" in plain
assert "YumiorTokens.ensure(tokens.accent, tokens.surface, 4.5)" in plain
assert "-android.R.attr.state_enabled" in plain and "tokens.disabledInk, ink" in plain
assert "setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP))" in plain
assert "setFocusable(true)" in plain and "setOnClickListener" not in plain and "setEnabled(" not in plain
sheet = (java / "org/telegram/ui/Components/YumiApiKeyBottomSheet.java").read_text()
assert "root.setBackgroundColor(tide ? tokens.surface : Theme.getColor" in sheet
assert "if (tide) {\n            YumiorFormControls.plainAction(getKeyLink, tokens);" in sheet
assert "if (tide) {\n            styleTideKeyAction(visibilityButton, tokens);" in sheet
assert "if (tide) {\n            styleTideKeyAction(pasteButton, tokens);" in sheet
assert "if (!tide) {\n            inputContainer.setBackground(inputBg)" in sheet
with tempfile.TemporaryDirectory() as temp:
    temp = Path(temp)
    def put(path, src):
        p = temp / path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(src)
        return str(p)
    theme = put("org/telegram/ui/ActionBar/Theme.java", """package org.telegram.ui.ActionBar;
public class Theme { public interface ResourcesProvider {}
public static int getColor(int key, ResourcesProvider p) { return 0xff554433; }
public static final int key_windowBackgroundWhite=1,key_dialogBackground=2,key_windowBackgroundWhiteInputField=3,key_windowBackgroundWhiteBlackText=4,key_windowBackgroundWhiteGrayText=5,key_windowBackgroundWhiteBlueText=6,key_windowBackgroundWhiteGrayText4=7,key_chat_inBubbleSelected=8,key_text_RedRegular=9,key_chat_messagePanelBackground=10,key_chat_inBubble=11,key_chat_outBubble=12; }""")
    theme_roles = str(java / "org/telegram/messenger/yumigram/style/ThemeRoles.java")
    main = put("Test.java", """import java.util.*;
import org.telegram.ui.Components.yumior.*;
public class Test {
static int checks;
static void ok(boolean condition,String m){checks++; if(!condition)throw new AssertionError(m);}
static void contrast(int a,int b,double ratio){ok(YumiorTokens.contrast(a,b)>=ratio,"contrast");}
static void tokens(int bg,int d,int ink,int muted,int a,int o,int e) {
  YumiorTokens t=YumiorTokens.fromColors(bg,d,ink,muted,a,o,e);
  contrast(t.ink,t.surface,4.5); contrast(t.secondaryInk,t.surface,4.5);
  contrast(t.ink,t.rowSurface,4.5); contrast(t.secondaryInk,t.rowSurface,4.5);
  double common=Math.max(Math.min(YumiorTokens.contrast(0xff000000,t.surface),YumiorTokens.contrast(0xff000000,t.rowSurface)),Math.min(YumiorTokens.contrast(0xffffffff,t.surface),YumiorTokens.contrast(0xffffffff,t.rowSurface)));
  if(common>=5){contrast(t.secondaryInk,t.surface,5);contrast(t.secondaryInk,t.rowSurface,5);}
  contrast(t.accent,t.surface,4.5); contrast(t.accent,t.rowSurface,4.5); contrast(t.onAccent,t.accent,4.5);
  contrast(t.heroInk,t.hero,4.5); contrast(t.heroAccent,t.hero,4.5);
  // Plain action has the sheet's solid surface across rest, press, focus and
  // disabled states; shared drawable changes only the border. Accent and
  // disabled ink remain real native color states.
  int actionInk=YumiorTokens.ensure(t.accent,t.surface,4.5);
  contrast(actionInk,t.surface,4.5); contrast(t.disabledInk,t.surface,4.5);
  contrast(YumiorTokens.ensure(actionInk,t.surface,3),t.surface,3);
  contrast(t.quickInk,t.quickSurface,4.5); contrast(t.quickAccent,t.quickSurface,4.5);
  contrast(t.releaseInk,t.releaseSurface,4.5); contrast(t.releaseAccent,t.releaseSurface,4.5);
  // The input is rowSurface on body surface; a solid stroke must contrast
  // with BOTH, not just its own fill. Focus uses primary ink.
  int boundary=YumiorTokens.ensure(t.controlOutline,t.rowSurface,3);
  int focus=YumiorTokens.ensure(t.ink,t.rowSurface,3);
  contrast(boundary,t.rowSurface,3); contrast(boundary,t.surface,3);
  contrast(focus,t.rowSurface,3); contrast(focus,t.surface,3);
  // Choice label/check use the actual selected tint, not the body palette.
  int selectedFill=YumiorTokens.mix(t.rowSurface,t.accent,.10);
  contrast(YumiorTokens.ensure(t.ink,selectedFill,4.5),selectedFill,4.5);
  contrast(YumiorTokens.ensure(t.accent,selectedFill,4.5),selectedFill,4.5);
  int selectedOutline=YumiorTokens.ensure(t.accent,selectedFill,3);
  contrast(selectedOutline,selectedFill,3); contrast(selectedOutline,t.rowSurface,3); contrast(selectedOutline,t.surface,3);
  contrast(t.controlOutline,t.surface,3); contrast(t.disabledInk,t.surface,4.5); contrast(t.error,t.surface,4.5);
  contrast(t.controlOutline,t.rowSurface,3); contrast(t.disabledInk,t.rowSurface,4.5); contrast(t.error,t.rowSurface,4.5); contrast(t.sectionInk,t.sectionSurface,4.5);
  ok(t.dark==(YumiorTokens.luminance(bg)<.28),"dark");
  ok((t.hero>>>24)==255 && (t.surface>>>24)==255 && (t.rowSurface>>>24)==255 && (t.headerSurface>>>24)==255,"opaque backgrounds");
}
public static void main(String[] a) {
  Random rng=new Random(275);
  // Reproduce the old overlay failure with a valid threshold text color:
  // previously the pressed choice composited an 11% ink ripple on its fill.
  int thresholdInk=0xff767676, white=0xffffffff;
  contrast(thresholdInk,white,4.5);
  ok(YumiorTokens.contrast(thresholdInk,YumiorTokens.mix(white,thresholdInk,28.0/255))<4.5,
     "old choice press overlay lowered valid text contrast");
  // Current state drawables preserve fill in all states (source assertions
  // above); increased stroke width signals press and focus without this loss.
  tokens(0xff000000,0xff101010,0xffe9e9e9,0xffc0c0c0,0xfff3a4cb,0xff555555,0xffe9444c);
  tokens(0xffffffff,0xfff5f4f4,0xff111111,0xff808080,0xfff3a4cb,0xffbbbbbb,0xffff0000);
  for(int i=0;i<5000;i++) tokens(rng.nextInt()|0xff000000,rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt(),rng.nextInt());
  YumiorTokens oled=YumiorTokens.fromColors(0xff000000,0xff000000,0xffffffff,0xff888888,0xffe5486b,0xff555555,0xffaabbcc);
  ok(oled.oled && oled.hero==0xff000000,"OLED hero");ok(oled.surface!=oled.hero,"distinct OLED hero and content surfaces");
  System.out.println("PASS "+checks+" assertions: theme contrast/OLED and live control state palette.");
}
}""")
    out = temp / "classes"
    out.mkdir()
    common = [theme, theme_roles, str(foundation / "YumiorTokens.java")]
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(out),*common,main],check=True)
    subprocess.run(["java","-cp",str(out),"Test"],check=True)
    if args.android_jar:
        android_utils = put("org/telegram/messenger/AndroidUtilities.java", """package org.telegram.messenger; public class AndroidUtilities { public static int dp(float v){return (int)Math.ceil(v);} }""")
        shared = put("org/telegram/messenger/SharedConfig.java", """package org.telegram.messenger; public class SharedConfig { public static boolean animationsEnabled(){return true;} }""")
        style = put("org/telegram/messenger/yumigram/style/UiStyleManager.java", """package org.telegram.messenger.yumigram.style; public class UiStyleManager { public static boolean isReducedMotionEnabled(){return false;} }""")
        locale = put("org/telegram/messenger/LocaleController.java", """package org.telegram.messenger; public class LocaleController { public static boolean isRTL; }""")
        controls_stub = put("org/telegram/ui/Components/yumior/YumiorControls.java", """package org.telegram.ui.Components.yumior; public class YumiorControls implements org.telegram.ui.ActionBar.Theme.ResourcesProvider { public YumiorTokens getTokens(){return null;} }""")
        sdkout=temp/"sdk";sdkout.mkdir()
        subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-cp",str(args.android_jar),"-d",str(sdkout),*common,android_utils,shared,style,locale,controls_stub,str(foundation/"YumiorStyle.java"),str(foundation/"YumiorFormControls.java")],check=True)
        print("PASS Android SDK signature compile of palette, state drawables and native form helpers (app dependency stubs).")
