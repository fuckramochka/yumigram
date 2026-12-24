#!/usr/bin/env python3
"""Check iOS ProfileActionButtonsView highlight targets and actual Android draw wiring."""
from pathlib import Path
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
components = root / "TMessagesProj/src/main/java/org/telegram/ui/Components"
actions = (components / "ProfileActionsView.java").read_text()
profile = (components.parent / "ProfileActivity.java").read_text()
# Real popup visibility, not the tap itself, controls the selected ink.
assert re.search(r"source\.toggleSubMenu\(null, actionsView\);\s*(?://[^\n]*\n\s*)*actionsView\.highlightOpenMenuAction\(ProfileActionsView\.KEY_MORE, source::isSubMenuShowing\);", profile)
assert re.search(r"public void onHideSubMenu\(\)\s*\{\s*if \(actionsView != null\) actionsView\.refreshMenuHighlight\(\);", profile)
assert re.search(r"public void onPause\(\)\s*\{\s*cancelProfileV2LayoutFix\(\);\s*profileV2NameRestTouchActive = false;\s*if \(actionsView != null\) actionsView\.resetMenuHighlight\(\);", profile)
assert re.search(r"void onDetachedFromWindow\(\)\s*\{\s*resetMenuHighlight\(\);", actions)
assert re.search(r"super\.onThemeColorsChanged\(\);\s*if \(actionsView != null\) actionsView\.refreshMenuHighlight\(\);", profile)
# Only the foreground draw uses the menu alpha; glass geometry/opacity stays unchanged.
assert actions.count("alpha *= action.getAlpha() * getMenuInkAlpha(action);") == 1
assert actions.count("getMenuInkAlpha(action)") == 1
assert "drawGlass(canvas, AndroidUtilities.rectTmp, backgroundRadius, action.getAlpha() * alphaFraction1);" in actions
assert "new AnimatedFloat(1f, ProfileActionsView.this,\n                0, 200, CubicBezierInterpolator.EASE_BOTH)" in actions

signature = "    private float getMenuInkAlpha(Action action) {"
start = actions.index(signature)
end = start + len(signature)
depth = 1
while depth:
    ch = actions[end]
    depth += (ch == "{") - (ch == "}")
    end += 1
method = actions[start:end]

fixture = """
package org.telegram.ui.Components;
public class ProfileV2MenuHighlightCheck {
    static class SharedConfig {
        static boolean enabled=true;
        static boolean animationsEnabled() { return enabled; }
    }
    static class AnimatedFloat {
        float target;
        boolean forced;
        float set(float value,boolean force){ target=value;forced=force;return value; }
    }
    static class Action {
        final int key;
        final AnimatedFloat menuInkAlpha = new AnimatedFloat();
        Action(int key){this.key=key;}
    }
    final ProfileV2MenuHighlight menuHighlight = new ProfileV2MenuHighlight();
    boolean v2=true;
    boolean isProfileV2(){return v2;}
    static void eq(float a,float b,String label){
        if (Math.abs(a-b)>.001) throw new AssertionError(label+": "+a+" != "+b);
    }
""" + method + """
    public static void main(String[] args){
        ProfileV2MenuHighlightCheck f = new ProfileV2MenuHighlightCheck();
        Action more=new Action(18), message=new Action(0);
        boolean[] first={false}, second={false};
        eq(f.getMenuInkAlpha(message),1f,"default");
        // Failed popup must never dim the row.
        f.menuHighlight.show(18,()->first[0]);
        eq(f.getMenuInkAlpha(message),1f,"failed open");
        first[0]=true;
        f.menuHighlight.show(18,()->first[0]);
        eq(f.getMenuInkAlpha(more),1f,"selected");
        eq(f.getMenuInkAlpha(message),.3f,"other icon/label");
        if (message.menuInkAlpha.forced) throw new AssertionError("normal transition not animated");
        // A theme refresh while the real popup is still open preserves highlight.
        f.menuHighlight.clearIfClosed();
        eq(f.getMenuInkAlpha(message),.3f,"theme refresh while visible");
        // Reduced motion applies new ink state directly rather than animating.
        org.telegram.messenger.yumigram.style.UiStyleManager.reduced=true;
        f.getMenuInkAlpha(message);
        if (!message.menuInkAlpha.forced) throw new AssertionError("reduced motion not honored");
        org.telegram.messenger.yumigram.style.UiStyleManager.reduced=false;
        SharedConfig.enabled=false;
        f.getMenuInkAlpha(more);
        if (!more.menuInkAlpha.forced) throw new AssertionError("animations disabled not honored");
        SharedConfig.enabled=true;
        // Visibility changes restore the row even if a dismissal callback was lost.
        first[0]=false;
        eq(f.getMenuInkAlpha(message),1f,"popup closed");
        first[0]=true;
        eq(f.getMenuInkAlpha(message),1f,"closed menu cannot relatch without new selection");
        // Old closure cannot clear a newer open menu.
        f.menuHighlight.show(18,()->first[0]);
        second[0]=true;
        f.menuHighlight.show(0,()->second[0]);
        first[0]=false;
        f.menuHighlight.clearIfClosed();
        eq(f.getMenuInkAlpha(more),.3f,"stale close");
        // Pause/detach/account/peer replacement calls clear.
        f.menuHighlight.clear();
        eq(f.getMenuInkAlpha(more),1f,"reset");
        // Legacy mode never inherits the V2 highlight.
        f.menuHighlight.show(0,()->second[0]);
        f.v2=false;
        eq(f.getMenuInkAlpha(more),1f,"legacy unchanged");
        f.v2=true;
        eq(f.getMenuInkAlpha(more),1f,"back to V2 no stale alpha");
        System.out.println("PASS: V2 menu ink (open/fail/close, current selection, theme, reduced motion, stale callback, reset, legacy)");
    }
}
"""

motion = """
package org.telegram.messenger.yumigram.style;
public final class UiStyleManager {
    public static boolean reduced;
    public static boolean isReducedMotionEnabled(){return reduced;}
}
"""

with tempfile.TemporaryDirectory() as temp:
    java = Path(temp) / "ProfileV2MenuHighlightCheck.java"
    java.write_text(fixture)
    stub = Path(temp) / "UiStyleManager.java"
    stub.write_text(motion)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", temp,
                    str(components / "ProfileV2MenuHighlight.java"), str(stub), str(java)], check=True)
    subprocess.run(["java", "-cp", temp, "org.telegram.ui.Components.ProfileV2MenuHighlightCheck"], check=True)
