#!/usr/bin/env python3
"""Static integration checks for the inline preview; not device layout tests."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main"
badge_package = root / "java/com/exteragram/messenger/badges"
span = (badge_package / "UserBadgeSpan.java").read_text()
animator = (badge_package / "YumiBadgeAnimator.java").read_text()
card = span.split("public static void showInfo(", 1)[1].split("public static void showGallery(", 1)[0]
append = span.split("public static CharSequence append(", 1)[1].split("private static CharSequence withInlineMark(", 1)[0]
assert "withInlineMark(name, span)" in append
assert "withInlineMark(exampleName" in card and "new UserBadgeSpan(null, 0, badge)" in card
assert "new YumiBadgeDrawable(this.badge)" in span and "if (!inlinePreview) startAnimationIfNeeded();" in span
assert "new YumiBadgeAnimator(host.getContext(), badge)" in card and "v -> preview.replay()" in card
assert "UiStyleManager.isReducedMotionEnabled()" in animator
assert "example.setContentDescription(exampleName)" in card
assert "View.TEXT_DIRECTION_RTL" in card and "setPaddingRelative(" in card
assert "YumigramBadgeReplayAction" in card and ".setView(content)" in card
assert all(unwanted not in card for unwanted in ("badgeFor(", "setUser(", "openProfile(", "example.setOnClickListener"))
keys = ("YumigramBadgeInlineLabel", "YumigramBadgeExampleName", "YumigramBadgeReplayAction")
for locale in ("values", "values-ru", "values-uk"):
    resource = ET.parse(root / "res" / locale / "yumigram_badges.xml")
    for key in keys:
        elements = resource.findall(f"./string[@name='{key}']")
        assert len(elements) == 1 and elements[0].text.strip(), (locale, key)
print("Badge preview: shared inline span, settled unassigned sample, original replay, accessibility labels and EN/RU/UK resources verified")

# Scoped badge gallery: real native controls, no duplicate details/announcements,
# and a single dialog window through the gallery -> detail -> gallery route.
import hashlib
import subprocess
import tempfile

gallery_source = span.split("public static void showGallery(View host, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider)", 1)[1].split("public int width(", 1)[0]
assert "final boolean tide = provider instanceof YumiorControls;" in gallery_source
assert "row.setOnClickListener(v -> requestBadgeDetail(gallery[0], pendingBadge, badgeId));" in gallery_source
assert "labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);" in gallery_source
assert "preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);" in gallery_source
assert "if (!tide || !rtl) row.addView(preview, previewParams);" in gallery_source
assert "if (rtl) row.addView(preview, previewParams);" in gallery_source
assert "row.setBackground(YumiorStyle.choiceBackground(tokens.rowSurface, tokens.ink, tokens.controlOutline, false))" in gallery_source
assert "choice.setMaxLines(Integer.MAX_VALUE)" in gallery_source and "choice.setSingleLine(false)" in gallery_source
assert "YumiorFormControls.radioIndicator(choice, tokens.accent, tokens.controlOutline, rtl);" in gallery_source
radio_forms=(root / "java/org/telegram/ui/Components/yumior/YumiorFormControls.java").read_text()
assert "radio.setCompoundDrawablesWithIntrinsicBounds(null, null, indicator, null)" in radio_forms
assert "radio.setButtonDrawable((Drawable) null)" in radio_forms
assert "row.setOnClickListener(v -> showInfo(host, badgeId, provider));" in gallery_source  # legacy route preserved
assert gallery_source.index("continue;") < gallery_source.index("TextView description = new TextView")
assert "afterBadgeDialogDismissed(host, (AlertDialog) dialog, onClosed)" in card
assert "YumiorFormControls.plainAction(replay, tokens)" in card
assert "preview.setClickable(false)" in card

def block(source, signature):
    start = source.index(signature)
    body = source.index('{', start)
    depth = 1
    for i in range(body + 1, len(source)):
        depth += (source[i] == '{') - (source[i] == '}')
        if depth == 0:
            return source[start:i + 1]
    raise AssertionError(signature)

# Preserve the original immediate setting write/history/replay semantics exactly.
assert hashlib.sha256(block(span, "motionChoices.setOnCheckedChangeListener(").encode()).hexdigest() == "c03068cd230cce582ae3f4f87014a1e1d9dab6991fe6ba0e806b1befab939cac"

methods = "\n".join(block(span, signature) for signature in (
    "private static void requestBadgeDetail(", "private static boolean canPresentBadgeDialog(",
    "private static void afterBadgeDialogDismissed("))
dismiss_body = block(gallery_source, "builder.setOnDismissListener(dialog -> {").split("->", 1)[1]
test = '''import java.util.*;
class View {
    boolean attached=true; android.app.Activity activity=new android.app.Activity();
    boolean isAttachedToWindow(){return attached;}
    android.app.Activity getContext(){return activity;}
}
class AlertDialog {
    boolean showing=true,dismissed=false; int calls;
    boolean isShowing(){return showing;}
    boolean isDismissed(){return dismissed;}
    void dismiss(){calls++;dismissed=true;}
}
class AndroidUtilities {
    static final ArrayDeque<Runnable> queue=new ArrayDeque<>();
    static android.app.Activity findActivity(android.app.Activity a){return a;}
    static void runOnUIThread(Runnable r){queue.add(r);}
    static void flush(){while(!queue.isEmpty())queue.remove().run();}
}
public class BadgeRoute {
    int[] pendingBadge={0}; AlertDialog[] gallery={new AlertDialog()}; View host=new View(); Object provider=new Object();
    static int detailCount,galleryCount,lastBadge; static Runnable onClosed;
    static void showInfo(View host,int badge,Object provider,Runnable next){detailCount++;lastBadge=badge;onClosed=next;}
    static void showGallery(View host,Object provider){galleryCount++;}
    __METHODS__
    void onGalleryDismissed(AlertDialog dialog) __DISMISS__
    static int n; static void check(boolean ok){n++;if(!ok)throw new AssertionError(n);}
    public static void main(String[] args) {
      BadgeRoute route=new BadgeRoute(); AlertDialog old=route.gallery[0];
      requestBadgeDetail(null,route.pendingBadge,1);
      requestBadgeDetail(old,route.pendingBadge,0);requestBadgeDetail(old,route.pendingBadge,4);
      check(old.calls==0 && route.pendingBadge[0]==0);
      requestBadgeDetail(old,route.pendingBadge,2);
      requestBadgeDetail(old,route.pendingBadge,3);
      check(old.calls==1 && route.pendingBadge[0]==2);
      old.showing=false;
      route.onGalleryDismissed(old);route.onGalleryDismissed(old);
      check(detailCount==0 && route.pendingBadge[0]==0 && route.gallery[0]==null);
      AndroidUtilities.flush();check(detailCount==1&&lastBadge==2);
      AlertDialog detail=new AlertDialog();detail.dismiss();
      afterBadgeDialogDismissed(route.host,detail,onClosed);
      AndroidUtilities.flush();check(galleryCount==0); // still showing -> no nested modal
      detail.showing=false;afterBadgeDialogDismissed(route.host,detail,onClosed);
      check(galleryCount==0);AndroidUtilities.flush();check(galleryCount==1);
      BadgeRoute canceled=new BadgeRoute();AlertDialog dismissed=canceled.gallery[0];
      dismissed.showing=false;canceled.onGalleryDismissed(dismissed);AndroidUtilities.flush();
      check(detailCount==1);
      BadgeRoute detached=new BadgeRoute();AlertDialog from=detached.gallery[0];
      requestBadgeDetail(from,detached.pendingBadge,1);from.showing=false;detached.onGalleryDismissed(from);
      detached.host.attached=false;AndroidUtilities.flush();check(detailCount==1);
      detached.host.attached=true;detached.host.activity.finishing=true;
      afterBadgeDialogDismissed(detached.host,from,()->galleryCount++);AndroidUtilities.flush();check(galleryCount==1);
      detached.host.activity.finishing=false;detached.host.activity.destroyed=true;
      afterBadgeDialogDismissed(detached.host,from,()->galleryCount++);AndroidUtilities.flush();check(galleryCount==1);
      detached.host.activity=null;afterBadgeDialogDismissed(detached.host,from,()->galleryCount++);AndroidUtilities.flush();check(galleryCount==1);
      check(!canPresentBadgeDialog(null));
      check(old.calls==1);
      System.out.println("Badge gallery: "+n+" actual modal-route checks; one-shot selection, deferred transition, dismiss and detached owner");
    }
}
'''.replace("__METHODS__", methods).replace("__DISMISS__", dismiss_body)
with tempfile.TemporaryDirectory(prefix="yumior-badge-route-") as td:
    d = Path(td)
    source = d / "BadgeRoute.java"
    source.write_text(test)
    activity = d / "android/app/Activity.java"
    activity.parent.mkdir(parents=True)
    activity.write_text("package android.app; public class Activity { public boolean finishing,destroyed; public boolean isFinishing(){return finishing;} public boolean isDestroyed(){return destroyed;} }")
    subprocess.run(["javac", "-d", td, str(source), str(activity)], check=True)
    subprocess.run(["java", "-cp", td, "BadgeRoute"], check=True)

for key in ("YumigramBadgeAboutAction", "YumiBadgeStill", "YumiBadgeSoft", "YumiBadgeFull") + keys:
    for locale in ("values", "values-ru", "values-uk", "values-de"):
        values = ET.parse(root / "res" / locale / "yumigram_badges.xml")
        assert len(values.findall(f"./string[@name='{key}']")) == 1, (locale, key)
print("Yumior badge gallery: native wrapping radio choices, explicit replay and EN/UK/RU/DE labels checked")
