#!/usr/bin/env python3
"""Host regression for actual V2 static-photo progress and reduced motion dispatch."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "TMessagesProj/src/main/java/org/telegram/ui"
source = (UI / "ProfileActivity.java").read_text()

def extract(signature):
    start = source.index(signature)
    end = source.index("{", start) + 1
    depth = 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]

methods = "\n".join(extract(signature) for signature in (
    "private boolean usesReducedProfileV2Motion",
    "private long profileV2PhotoAnimationDuration",
    "private void configureProfileV2ReducedEntry",
    "private void setProfileV2StaticPhotoProgress",
    "private void smoothProfileV2PhotoScroll",
))
# Both stock setting routes synchronously update the cached runtime value.
shared_source = (UI.parent / "messenger/SharedConfig.java").read_text()
assert 'getBoolean("view_animations", true)' in shared_source
assert "public static boolean animationsEnabled()" in shared_source
for name in ("ThemeActivity.java", "LiteModeSettingsActivity.java"):
    settings = (UI/name).read_text()
    assert 'editor.putBoolean("view_animations", !animations)' in settings
    assert "SharedConfig.setAnimationsEnabled(!animations);" in settings
assert "!SharedConfig.animationsEnabled()" in extract("private boolean usesReducedProfileV2Motion")
assert "configureProfileV2ReducedEntry();" in extract("public View createView(Context context)")
assert "expandPhoto = false;\n                    setProfileV2StaticPhotoProgress(false);" in source
assert "setProfileV2StaticPhotoProgress(true);" in source
assert "smoothProfileV2PhotoScroll(" in extract("private boolean expandAvatar()")
assert "smoothProfileV2PhotoScroll(distance);" in extract("private void settleProfileV2Header")
assert "smoothProfileV2PhotoScroll(" in extract("private void settleHeader")
for signature in ("public void setOverlaysVisible(boolean", "public void setIndicatorVisible(boolean"):
    assert "profileV2PhotoAnimationDuration" in extract(signature)
assert source.count("expandAnimator.setDuration(profileV2PhotoAnimationDuration") == 3
assert "final int avatarScrollDuration = usesReducedProfileV2Motion() ? 1 : (int) expandAnimator.getDuration();" in source
assert source.index("listView.canStopFlinger = false;", source.index("final int avatarScrollDuration")) < source.index("expandAnimator.start()", source.index("final int avatarScrollDuration"))
fixture = """
package org.telegram.ui;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.SharedConfig;
class ReducedPhotoCheck {
    static int checks;
    static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
    static class CubicBezierInterpolator { static Object EASE_OUT_QUINT=new Object(); }
    static class ListView {
        int duration=-1,distance,calls;
        void smoothScrollBy(int x,int y,Object interpolation){distance=y;duration=-1;calls++;}
        void smoothScrollBy(int x,int y,int ms,Object interpolation){distance=y;duration=ms;calls++;}
    }
    ListView listView=new ListView();
    boolean v2=true,fragmentOpened,expandPhoto;
    int playProfileAnimation;
    float[] expandAnimatorValues={0f,1f};
    float currentExpandAnimatorValue,currentExpanAnimatorFracture;
    boolean isProfileV2User(){return v2;}
    METHODS
    public static void main(String[] args){
        ReducedPhotoCheck c=new ReducedPhotoCheck();
        UiStyleManager.reduced=true;
        c.playProfileAnimation=2;
        c.configureProfileV2ReducedEntry();
        check(c.expandPhoto&&c.playProfileAnimation==0,"reduced direct photo chooses static entry");
        c.setProfileV2StaticPhotoProgress(true);
        check(c.currentExpandAnimatorValue==1f&&c.currentExpanAnimatorFracture==1f,"static photo progress committed");
        check(ProfileV2PhotoVerticalGeometry.interpolate(270f,448f,c.currentExpandAnimatorValue)==448f,"late pill uses full photo position");
        c.setProfileV2StaticPhotoProgress(false);
        check(c.currentExpandAnimatorValue==0f&&c.currentExpanAnimatorFracture==0f,"unfit direct photo clears stale progress");
        check(ProfileV2PhotoVerticalGeometry.interpolate(270f,448f,c.currentExpandAnimatorValue)==270f,"normal pill remains at rest");
        for(long ms:new long[]{0,125,180,250,325})check(c.profileV2PhotoAnimationDuration(ms)==0,"reduce all photo layer animators");
        for(int d:new int[]{-100,0,120}) {
            c.smoothProfileV2PhotoScroll(d);
            check(c.listView.duration==1&&c.listView.distance==d,"positive asynchronous scroll even for reduction");
        }
        c=new ReducedPhotoCheck();c.playProfileAnimation=1;c.configureProfileV2ReducedEntry();
        check(!c.expandPhoto&&c.playProfileAnimation==0,"normal profile direct transition disabled");
        c=new ReducedPhotoCheck();c.fragmentOpened=true;c.playProfileAnimation=2;c.configureProfileV2ReducedEntry();
        check(c.playProfileAnimation==2&&!c.expandPhoto,"don't switch kind of already-open transition");
        c=new ReducedPhotoCheck();c.v2=false;c.playProfileAnimation=2;c.configureProfileV2ReducedEntry();
        c.setProfileV2StaticPhotoProgress(true);
        check(c.playProfileAnimation==2&&!c.expandPhoto&&c.currentExpandAnimatorValue==0f,"legacy unchanged");
        check(c.profileV2PhotoAnimationDuration(250)==250,"legacy animator unchanged");
        c.smoothProfileV2PhotoScroll(90);check(c.listView.duration==-1,"legacy flinger unchanged");
        c=new ReducedPhotoCheck();UiStyleManager.reduced=false;c.playProfileAnimation=2;
        c.configureProfileV2ReducedEntry();check(c.playProfileAnimation==2&&!c.expandPhoto,"ordinary V2 animated entry preserved");
        check(c.profileV2PhotoAnimationDuration(250)==250,"ordinary V2 duration unchanged");
        c.smoothProfileV2PhotoScroll(-90);check(c.listView.duration==-1,"ordinary V2 flinger unchanged");
        c.expandPhoto=true;c.setProfileV2StaticPhotoProgress(true);
        check(c.currentExpandAnimatorValue==1f,"global view_animations off static route fixed regardless style");
        // The stock Telegram setting can be toggled live on a retained profile.
        // Each combination must obey both independent preferences while keeping
        // the same target distance (no new scroll positioning or direct jumps).
        for (boolean v2 : new boolean[]{false,true}) {
            for (boolean global : new boolean[]{false,true}) {
                for (boolean style : new boolean[]{false,true}) {
                    c=new ReducedPhotoCheck();c.v2=v2;
                    SharedConfig.enabled=global;UiStyleManager.reduced=style;
                    boolean expected=v2&&(!global||style);
                    check(c.usesReducedProfileV2Motion()==expected,"both preferences, V2-only gate");
                    check(c.profileV2PhotoAnimationDuration(250)==(expected?0:250),"duration honors both preferences");
                    for(int d:new int[]{-74,0,155}) {
                        c.smoothProfileV2PhotoScroll(d);
                        check(c.listView.distance==d&&c.listView.duration==(expected?1:-1),"same scroll target and correct duration");
                    }
                }
            }
        }
        c=new ReducedPhotoCheck();UiStyleManager.reduced=false;SharedConfig.enabled=true;
        c.smoothProfileV2PhotoScroll(123);check(c.listView.duration==-1,"initial global enabled");
        SharedConfig.enabled=false;c.smoothProfileV2PhotoScroll(123);
        check(c.listView.duration==1&&c.listView.distance==123,"live global disable");
        SharedConfig.enabled=true;c.smoothProfileV2PhotoScroll(123);
        check(c.listView.duration==-1&&c.listView.distance==123,"live global enable restores normal");
        // A setting change must not rewrite progress or swap the kind of an
        // already-open transition. The next reversal/settle takes the new policy.
        c=new ReducedPhotoCheck();c.fragmentOpened=true;c.playProfileAnimation=2;
        c.currentExpandAnimatorValue=c.currentExpanAnimatorFracture=.4f;
        check(c.profileV2PhotoAnimationDuration(150)==150,"in-flight started normally");
        SharedConfig.enabled=false;
        c.configureProfileV2ReducedEntry();
        check(c.playProfileAnimation==2&&!c.expandPhoto,"live toggle does not replace current entry");
        check(c.profileV2PhotoAnimationDuration(100)==0,"next reverse transition reduces immediately");
        c.smoothProfileV2PhotoScroll(-38);
        check(c.listView.duration==1&&c.listView.distance==-38,"next reversal settles same target");
        check(c.currentExpandAnimatorValue==.4f&&c.currentExpanAnimatorFracture==.4f,
                "dispatcher preserves in-flight progress until existing animator resolves it");
        SharedConfig.enabled=true;
        System.out.println("Profile reduced photo motion: "+checks+" assertions passed");
    }
}
""".replace("METHODS", methods)
with tempfile.TemporaryDirectory() as tmp:
    tmp = Path(tmp)
    file = tmp/"ReducedPhotoCheck.java"
    file.write_text(fixture)
    style = tmp/"UiStyleManager.java"
    style.write_text("package org.telegram.messenger.yumigram.style; public class UiStyleManager {public static boolean reduced; public static boolean isReducedMotionEnabled(){return reduced;}}")
    shared = tmp/"SharedConfig.java"
    shared.write_text("package org.telegram.messenger; public class SharedConfig {public static boolean enabled=true; public static boolean animationsEnabled(){return enabled;}}")
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(tmp),
                    str(file),str(style),str(shared),str(UI/"ProfileV2PhotoVerticalGeometry.java")],check=True)
    subprocess.run(["java","-cp",str(tmp),"org.telegram.ui.ReducedPhotoCheck"],check=True)
