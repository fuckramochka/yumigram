#!/usr/bin/env python3
"""Exercise the actual notification icon update method with iOS ProfileModel's cases.

Reference: TelegramMessenger/Telegram-iOS, 4334a025cfdfcbf10ed5d98d5f07914797e7c19f,
ProfileModel/Sources/ProfileContent.swift (profileButtonIconPlays) and
ProfileModel/Tests/ProfileButtonIconTests.swift.
"""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileActionsView.java").read_text()
def extract(signature):
    start = source.index(signature)
    end = start + len(signature)
    depth = 1
    while depth:
        ch = source[end]
        depth += (ch == "{") - (ch == "}")
        end += 1
    return source[start:end]

method = "\n".join(extract(signature) for signature in (
    "    private boolean canPlayProfileV2MuteAnimation() {",
    "    private void discardProfileV2MuteAnimation(Action action) {",
    "    private void updateNotification(Action notificationAction, boolean animated) {",
))
# Exercise the actual gate in a minimal Java environment for the Android types.
method = method.replace("org.telegram.messenger.yumigram.style.UiStyleManager", "UiStyleManager")
# Pull the draw-time preference guard too: settings can change between notifications.
draw_guard = extract("        if (isProfileV2() && action.key == KEY_NOTIFICATION && action.drawableAnimated != null\n                && !canPlayProfileV2MuteAnimation()) {")
method += "\n    void drawMotionGuard(Action action) {\n" + draw_guard + "\n    }"


assert "updateNotification(notificationAction, animated);" in source
assert "updateNotification(newAction, false);" in source

fixture = """
public class ProfileV2MuteIconCheck {
    static class SharedConfig { static boolean animations = true; static boolean animationsEnabled() { return animations; } }
    static class UiStyleManager { static boolean reduce; static boolean isReducedMotionEnabled() { return reduce; } }
    static class RLottieDrawable {
        boolean detached, recycled;
        void setMasterParent(Object parent) { detached = parent == null; }
        void recycle(boolean uiThread) {
            if (!detached || !uiThread || recycled) throw new AssertionError("drawable release");
            recycled = true;
        }
    }
    static class TextUtils {
        static boolean equals(CharSequence a, CharSequence b) {
            return a == b || (a != null && b != null && a.toString().contentEquals(b));
        }
    }
    enum ActionButton {
        NOTIFICATION_MUTE(1,10,11), NOTIFICATION_UNMUTE(2,20,21);
        final int title, filledIcon, outlineIcon;
        ActionButton(int title,int filledIcon,int outlineIcon) {
            this.title=title; this.filledIcon=filledIcon; this.outlineIcon=outlineIcon;
        }
    }
    static class R { static class raw { static final int profile_unmuting=100, profile_muting=200; } }
    String language="en";
    String getString(int title) { return language + (title == 1 ? ": mute" : ": unmute"); }
    static final int KEY_NOTIFICATION=3;
    class Action {
        int key=KEY_NOTIFICATION;
        CharSequence accessibilityText;
        Boolean notificationEnabledState;
        RLottieDrawable drawableAnimated;
        int iconReplacements, animationPlays, labelUpdates, currentIcon, fallbackFilled, fallbackOutline;
        void setText(CharSequence label) { labelUpdates++; accessibilityText=label; }
        void setTextResource(int resource) { setText(getString(resource)); }
        void updateDrawable(int animatedRes, int filledRes, int outlineRes) {
            iconReplacements++; animationPlays++; currentIcon=animatedRes;
            drawableAnimated=new RLottieDrawable();
            fallbackFilled=filledRes; fallbackOutline=outlineRes;
        }
        void update(ActionButton button) {
            iconReplacements++; currentIcon=button.filledIcon;
            drawableAnimated=null;
            fallbackFilled=button.filledIcon; fallbackOutline=button.outlineIcon;
            setText(getString(button.title));
        }
    }
    boolean profileV2=true, isNotificationsEnabled;
    boolean isProfileV2(){ return profileV2; }
    static void check(boolean result,String message) { if (!result) throw new AssertionError(message); }
""" + method + """
    public static void main(String[] args) {
        ProfileV2MuteIconCheck m = new ProfileV2MuteIconCheck();
        Action a = m.new Action();
        m.isNotificationsEnabled=false;
        m.updateNotification(a,true);
        check(a.iconReplacements==1 && a.animationPlays==0 && a.currentIcon==20,"new muted icon must be static");
        m.updateNotification(a,false);
        check(a.iconReplacements==1 && a.labelUpdates==1,"unchanged rebind must not replace icon");
        m.isNotificationsEnabled=true;
        m.updateNotification(a,true);
        check(a.iconReplacements==2 && a.animationPlays==1 && a.currentIcon==100,"muted -> enabled animation once");
        check(a.fallbackFilled==10 && a.fallbackOutline==11,"correct enabled fallback");
        // An unrelated visible-action refresh used to replace this just-started drawable.
        m.updateNotification(a,false);
        m.updateNotification(a,true);
        check(a.iconReplacements==2 && a.animationPlays==1 && a.currentIcon==100,"same-state refresh must preserve animation");
        m.language="uk";
        m.updateNotification(a,false);
        check(a.iconReplacements==2 && a.accessibilityText.equals("uk: mute"),"localized label updates without restarting icon");
        m.isNotificationsEnabled=false;
        m.updateNotification(a,false);
        check(a.animationPlays==2 && a.currentIcon==200,"real state flip detected on rebind too");
        check(a.fallbackFilled==20 && a.fallbackOutline==21,"correct muted fallback");
        // A brand new enabled button has no old state to animate from.
        Action n = m.new Action();
        m.isNotificationsEnabled=true;
        m.updateNotification(n,true);
        check(n.animationPlays==0 && n.currentIcon==10,"new unmuted icon must be static");
        // Generic Telegram mode has exactly the old update semantics.
        m.profileV2=false;
        m.updateNotification(n,true);
        check(n.animationPlays==1 && n.notificationEnabledState==null,"legacy animation unchanged");
        m.updateNotification(n,false);
        check(n.iconReplacements==3 && n.currentIcon==10,"legacy static replacement unchanged");
        m.profileV2=true;
        m.updateNotification(n,true);
        check(n.animationPlays==1 && n.currentIcon==10,"entering V2 is a new icon state");
        // A real flip may play once; reduced motion then instantly selects its static fallback.
        m.isNotificationsEnabled=false;
        m.updateNotification(n,true);
        RLottieDrawable old = n.drawableAnimated;
        check(old != null, "flip creates lottie");
        UiStyleManager.reduce=true;
        m.updateNotification(n,false);
        check(n.drawableAnimated==null && old.recycled && n.fallbackFilled==20, "motion off releases old lottie and uses matching static glyph");
        int before=n.animationPlays;
        m.language="de";
        m.updateNotification(n,false);
        check(n.animationPlays==before && n.accessibilityText.equals("de: unmute"), "locale only while reduced");
        m.isNotificationsEnabled=true;
        m.updateNotification(n,true);
        check(n.animationPlays==before && n.currentIcon==10, "reduced-motion real flip stays static");
        UiStyleManager.reduce=false;
        SharedConfig.animations=false;
        m.isNotificationsEnabled=false;
        m.updateNotification(n,true);
        check(n.animationPlays==before && n.currentIcon==20,"global animations disabled");
        SharedConfig.animations=true;
        m.updateNotification(n,true);
        check(n.animationPlays==before,"restoring motion does not replay current state");
        m.isNotificationsEnabled=true;
        m.updateNotification(n,true);
        check(n.animationPlays==before+1 && n.drawableAnimated!=null,"next flip can animate again");
        // The next render (without a notification or refresh) must honor live system scale.
        RLottieDrawable rendering=n.drawableAnimated;
        UiStyleManager.reduce=true;
        m.drawMotionGuard(n);
        check(n.drawableAnimated==null && rendering.recycled && n.fallbackFilled==10, "draw-time guard removes animation");
        m.drawMotionGuard(n); // repeated renders cannot recycle again.
        m.profileV2=false;
        m.updateNotification(n,true);
        RLottieDrawable legacy=n.drawableAnimated;
        m.drawMotionGuard(n);
        check(n.drawableAnimated==legacy && !legacy.recycled, "legacy unaffected");
        System.out.println("PASS: V2 mute icon state/real flips, live reduced motion, resource labels, restore, legacy");
    }
}
"""

with tempfile.TemporaryDirectory() as temp:
    java = Path(temp) / "ProfileV2MuteIconCheck.java"
    java.write_text(fixture)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", temp, str(java)], check=True)
    subprocess.run(["java", "-cp", temp, "ProfileV2MuteIconCheck"], check=True)
