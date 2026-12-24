#!/usr/bin/env python3
"""Host parity and source-wiring regression checks for the profile photo mask."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "TMessagesProj/src/main/java/org/telegram/ui"
source = (UI / "ProfileActivity.java").read_text()
gallery = (UI / "Components/ProfileGalleryView.java").read_text()

def method(signature):
    start = source.index(signature)
    brace = source.index("{", start)
    depth = 1
    end = brace + 1
    while depth:
        if source[end] == "{":
            depth += 1
        elif source[end] == "}":
            depth -= 1
        end += 1
    return source[start:end]

methods = "\n".join(method(signature) for signature in (
    "public void setProfileV2PhotoMask",
    "public void setProfileV2PhotoScreenRadius",
    "public void clearProfileV2PhotoMask",
))
fixture = """
package org.telegram.ui;
class PhotoMaskCheck {
    static int assertions;
    static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    static void near(float actual, float expected, String message) {
        check(Math.abs(actual - expected) < .002f, message + ": " + actual + " != " + expected);
    }
    static class AndroidUtilities { static float dpf2(float n) { return n; } }
    static class Avatar {
        private boolean profileV2PhotoMorph;
        private float profileV2PhotoExpand, profileV2PhotoCornerFraction, profileV2PhotoParentScale;
        private float profileV2PhotoScreenRadius;
        int currentRadius = 50, changes, invalidates;
        int getRoundRadiusForExpand() { return currentRadius; }
        void setRoundRadiusForExpand(int radius) { currentRadius = radius; changes++; invalidate(); }
        void invalidate() { invalidates++; }
        METHODS
    }
    static void radii(float width, float height, float corner, float screen, float scale, float p,
                      float top, float bottom, float[] out) {
        ProfileV2PhotoMask.fillRadii(width, height, corner, screen, scale, p, out);
        for (int i=0; i<4; i++) {
            near(out[i], top, "top corner");
            near(out[i+4], bottom, "bottom corner");
        }
    }
    public static void main(String[] args) {
        float[] out = new float[8];
        // Official iOS ProfilePhoto.swift reference: 120pt resting, 402pt expanded,
        // screen radius 62pt; at half expansion photoGrowth=.7 -> width 317.4pt.
        radii(120,120,.5f,62,1,0,60,60,out);
        radii(317.4f,317.4f,.5f,62,1,.5f,110.35f,79.35f,out);
        radii(402,402,.5f,62,1,1,62,0,out);
        // Android local view size with parent scale=1.2: use actual width, not iOS growth curve.
        radii(220,220,.5f,60,1.2f,.5f,80,55,out);
        radii(335,335,.5f,60,1.2f,1,50,0,out);
        radii(200,180,.5f,0,1,.5f,45,45,out);
        radii(200,180,.4f,120,1,.5f,72,36,out);
        radii(200,200,0,60,1,.5f,0,0,out);
        radii(200,200,.5f,60,1,-1,100,100,out);
        radii(200,200,.5f,60,1,2,60,0,out);
        radii(0,0,.5f,60,1,1,0,0,out);
        radii(200,200,.5f,60,0,1,60,0,out);
        Avatar a=new Avatar();
        a.setProfileV2PhotoScreenRadius(60);
        check(a.invalidates==0,"rest inset update does not redraw");
        a.setProfileV2PhotoMask(50,0,1.2f);
        check(!a.profileV2PhotoMorph && a.currentRadius==50,"rest keeps scalar");
        for(int i=1;i<=60;i++) {
            a.setProfileV2PhotoMask(50,i/60f,1.2f);
            check(a.currentRadius==0 && a.profileV2PhotoMorph,"only one primary round-radius change");
            float p=i/60f, w=100f+235f*p;
            radii(w,w,a.profileV2PhotoCornerFraction,a.profileV2PhotoScreenRadius,
                  a.profileV2PhotoParentScale,a.profileV2PhotoExpand,
                  w/2f+(Math.min(w/2f,50f)-w/2f)*p,w/2f*(1-p),out);
        }
        check(a.changes==1,"no receiver allocation on repeated frames");
        int before=a.invalidates;
        a.setProfileV2PhotoScreenRadius(0);
        a.setProfileV2PhotoScreenRadius(0);
        check(a.invalidates==before+1,"changed screen corner redraws once");
        for(int i=59;i>=0;i--) a.setProfileV2PhotoMask(50,i/60f,1.2f);
        check(a.changes==2 && !a.profileV2PhotoMorph && a.currentRadius==50,"reverse restores rest");
        a.setProfileV2PhotoMask(50,.5f,1.2f);
        a.clearProfileV2PhotoMask();
        check(!a.profileV2PhotoMorph,"legacy transition leaves path disabled");
        System.out.println("Profile photo mask: "+assertions+" assertions passed");
    }
}
""".replace("METHODS", methods)

# All production radius entry points route to the V2-only mask dispatcher.
dispatch = method("private void applyAvatarExpandRadius")
assert "if (isProfileV2User())" in dispatch
assert "setProfileV2PhotoMask" in dispatch and "clearProfileV2PhotoMask" in dispatch
assert "setRoundRadiusForExpand((int) AndroidUtilities.lerp" in dispatch
for entry in ("private void setAvatarExpandProgress", "private void updateAvatarRoundRadius"):
    assert "applyAvatarExpandRadius(" in method(entry)
assert "applyAvatarExpandRadius(0f);" in source
assert "applyAvatarExpandRadius(avatarAnimationProgress);" in source
assert "refreshProfileV2PhotoScreenRadius(v);" in method("private WindowInsetsCompat onApplyWindowInsets")
assert "setRoundRadius(radius, 0)" in method("private void updateProfileV2GalleryMask")
assert "profileV2GalleryMaskRadius != radius" in method("private void updateProfileV2GalleryMask")

# The path is populated once per frame, covers all photo layers and never clips the action blur tail.
draw = source[source.index("protected void onDraw(Canvas canvas)", source.index("class AvatarImageView")):]
draw = draw[:draw.index("public void setProgressToStoriesInsets")]
assert draw.index("if (shouldDrawBlur) {\n                if (isPulledDown)") < draw.index("ProfileV2PhotoMask.fillRadii")
assert draw.index("canvas.clipPath(clipPath)", draw.index("int photoClipSave")) < draw.index("animateFromImageReceiver.draw(canvas)")
assert draw.index("foregroundImageReceiver.draw(canvas)") < draw.index("canvas.restoreToCount(photoClipSave)") < draw.index("blurView.draw(canvas")
assert "new " not in draw
assert "setRoundRadius(roundTopRadius, roundTopRadius, roundBottomRadius, roundBottomRadius)" in gallery
assert "setRoundRadius(int topRadius, int bottomRadius)" in gallery
with tempfile.TemporaryDirectory() as temp:
    test = Path(temp) / "PhotoMaskCheck.java"
    test.write_text(fixture)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", temp,
                    str(UI / "ProfileV2PhotoMask.java"), str(test)], check=True)
    subprocess.run(["java", "-cp", temp, "org.telegram.ui.PhotoMaskCheck"], check=True)
