#!/usr/bin/env python3
"""Compile the real profile loader draw method against a minimal state/draw fixture."""

from pathlib import Path
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileActionsView.java").read_text()

# Link the rendered glyph/label ink to the loader, not a separate theme heuristic.
assert source.count("drawLoading(canvas, action, alpha, textColor);") == 1
assert re.search(r"LoadingDrawable loadingDrawable;\s+int loadingColor;", source)

signature = "    private void drawLoading(Canvas canvas, Action action, float alpha, int actionInk) {"
start = source.index(signature)
end = start + len(signature)
depth = 1
while depth:
    ch = source[end]
    depth += (ch == "{") - (ch == "}")
    end += 1
method = source[start:end]

fixture = """
public class ProfileV2LoadingTintCheck {
    static class Canvas {}
    static class Color { static final int WHITE = 0xffffffff; }
    static class Theme {
        static int multAlpha(int color, float amount) {
            return (color & 0x00ffffff) | Math.min(255, Math.max(0, (int) ((color >>> 24) * amount))) << 24;
        }
    }
    static class RectF {
        float l, top, r, b;
        RectF(float l, float t, float r, float b) { set(l, t, r, b); }
        void set(float l, float t, float r, float b) { this.l=l; this.top=t; this.r=r; this.b=b; }
        float width() { return r-l; }
        float height() { return b-top; }
        float centerX() { return (r+l)/2; }
    }
    static class AndroidUtilities { static final RectF rectTmp = new RectF(0,0,0,0); }
    static class Paint { void setStrokeWidth(float value) {} }
    static class LoadingDrawable {
        int colorCalls, alpha, fill1, fill2, stroke1, stroke2, resets, draws;
        boolean disappearing, disappeared;
        Paint strokePaint = new Paint();
        void setCallback(Object o) {}
        void setAppearByGradient(boolean gradient) {}
        void setColors(int fill1, int fill2, int stroke1, int stroke2) {
            colorCalls++; this.fill1=fill1; this.fill2=fill2; this.stroke1=stroke1; this.stroke2=stroke2;
        }
        boolean isDisappeared() { return disappeared; }
        boolean isDisappearing() { return disappearing; }
        void reset() { resets++; }
        void resetDisappear() { disappearing=disappeared=false; }
        void disappear() { disappearing=true; }
        void setBounds(RectF rect) {}
        void setRadii(float radius) {}
        void setAlpha(int alpha) { this.alpha=alpha; }
        void draw(Canvas canvas) { draws++; }
    }
    static class Action {
        int stopDelay, loadingColor;
        long startTime;
        boolean isLoading;
        RectF rect = new RectF(0, 8, 72, 80);
        LoadingDrawable loadingDrawable;
    }
    boolean profileV2;
    boolean isProfileV2() { return profileV2; }
    static int dp(float f) { return Math.round(f); }
    static float dpf2(float f) { return f; }
    float getRoundRadius() { return isProfileV2() ? 27f : 16f; }
    static void assertEquals(int expect, int actual, String label) {
        if (expect != actual) throw new AssertionError(label + ": " + Integer.toHexString(expect) + " != " + Integer.toHexString(actual));
    }
    static void assertTints(LoadingDrawable drawable, int ink) {
        assertEquals(Theme.multAlpha(ink,.1f),drawable.fill1,"fill minimum");
        assertEquals(Theme.multAlpha(ink,.3f),drawable.fill2,"fill maximum");
        assertEquals(Theme.multAlpha(ink,.35f),drawable.stroke1,"stroke minimum");
        assertEquals(Theme.multAlpha(ink,.8f),drawable.stroke2,"stroke maximum");
    }

""" + method + """
    public static void main(String[] args) {
        ProfileV2LoadingTintCheck check = new ProfileV2LoadingTintCheck();
        Action a = new Action(); a.isLoading=true; Canvas canvas=new Canvas();
        check.profileV2=true;
        // Light resting profile: dark loading ink, not white on white.
        check.drawLoading(canvas,a,1f,0xff000000);
        LoadingDrawable loader=a.loadingDrawable;
        assertTints(loader,0xff000000);
        assertEquals(1,loader.colorCalls,"first palette");
        check.drawLoading(canvas,a,.5f,0xff000000);
        assertEquals(1,loader.colorCalls,"unchanged palette");
        assertEquals(127,loader.alpha,"action alpha");
        // Change theme while the same loader is active: no recreation or stale tint.
        check.drawLoading(canvas,a,1f,0xffffffff);
        assertTints(loader,0xffffffff);
        assertEquals(2,loader.colorCalls,"theme palette");
        if (loader != a.loadingDrawable) throw new AssertionError("recreated active loader");
        // A disappearing loader must still match the transitioning icon.
        a.isLoading=false;
        check.drawLoading(canvas,a,1f,0xff888888);
        assertTints(loader,0xff888888);
        if (!loader.disappearing) throw new AssertionError("not disappearing");
        assertEquals(3,loader.colorCalls,"fade palette");
        // Re-use the same action after loading again.
        a.isLoading=true;
        check.drawLoading(canvas,a,1f,0xff000000);
        assertTints(loader,0xff000000);
        assertEquals(1,loader.resets,"reuse reset");
        assertEquals(4,loader.colorCalls,"reuse palette");
        // Legacy action row remains white independent of its foreground.
        check.profileV2=false;
        check.drawLoading(canvas,a,1f,0xff000000);
        assertTints(loader,0xffffffff);
        check.drawLoading(canvas,a,1f,0xff777777);
        assertEquals(5,loader.colorCalls,"legacy palette unchanged");
        assertEquals(7,loader.draws,"every frame rendered");
        System.out.println("PASS: Profile V2 action loading ink (light, dark/theme switch, fade, cached reuse, legacy)");
    }
}
"""

with tempfile.TemporaryDirectory() as temp:
    source_path = Path(temp) / "ProfileV2LoadingTintCheck.java"
    source_path.write_text(fixture)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", temp, str(source_path)], check=True)
    subprocess.run(["java", "-cp", temp, "ProfileV2LoadingTintCheck"], check=True)
