#!/usr/bin/env python3
"""Run actual retained-view language reload and action labeling method bodies."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import os

root = Path(__file__).resolve().parents[2]
src = "TMessagesProj/src/main/java/org/telegram/ui/"
def load(path):
    return (root / path).read_text() if len(sys.argv) == 1 else subprocess.check_output(
        ["git", "show", f"{sys.argv[1]}:{path}"], cwd=root, text=True)
p = load(src + "ProfileActivity.java")
a = load(src + "Components/ProfileActionsView.java")
# Verify the real broadcast and retained-view route when run in the full checkout.
if (root / (src + "LaunchActivity.java")).exists():
    launch = (root / (src + "LaunchActivity.java")).read_text()
    route = launch.split("} else if (id == NotificationCenter.reloadInterface) {", 1)[1].split("} else if", 1)[0]
    assert "if (!profileActivity.isSettings())" in route and "last = false;" in route and "rebuildAllFragments(last);" in route
    locale = (root / "TMessagesProj/src/main/java/org/telegram/messenger/LocaleController.java").read_text()
    assert "postNotificationName(NotificationCenter.reloadInterface)" in locale
    assert "NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.reloadInterface)" in p
    assert "NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.reloadInterface)" in p

def body(s, signature):
    i = s.find(signature)
    if i < 0:
        return ""
    start = s.index("{", i)
    level = 1
    end = start + 1
    while level:
        level += (s[end] == "{") - (s[end] == "}")
        end += 1
    return s[start+1:end-1]

event = p.split("} else if (id == NotificationCenter.reloadInterface) {", 1)[1].split("} else if", 1)[0]
profile = body(p, "private void refreshProfileV2Language()")
actions = body(a, "public void refreshProfileV2Language()")
resource = body(a, "private void setTextResource(")
action_update = body(a, "public void update(ActionButton button)")
notification = body(a, "private void updateNotification(Action notificationAction, boolean animated)")
if not profile:
    profile = "updateListAnimated(false);"
if not resource:
    resource = "setText(getString(resource));"
if not actions:
    actions = ""
harness = r"""
import java.util.*;
import java.lang.annotation.*;
class LanguageCheck {
    @interface StringRes {}
    static class AccessibilityEvent { static final int TYPE_WINDOW_CONTENT_CHANGED = 1; }
    static class TextUtils { static boolean equals(CharSequence a, CharSequence b) { return Objects.equals(a,b); } }
    static final class ActionButton {
        int title, animatedIcon, filledIcon, outlineIcon;
        boolean animatedIconPlays;
        ActionButton(int title) { this.title=title; }
        static final ActionButton NOTIFICATION_MUTE = new ActionButton(2);
        static final ActionButton NOTIFICATION_UNMUTE = new ActionButton(3);
    }
    static final Locale[] locales = {Locale.ENGLISH, Locale.forLanguageTag("uk"), Locale.forLanguageTag("ru"), Locale.GERMAN};
    static final String[][] labels = {
        {"Message","Mute","Unmute","More"}, {"Повідомлення","Вимкнути","Увімкнути","Ще"},
        {"Сообщение","Отключить","Включить","Ещё"}, {"Nachricht","Stumm","Ton an","Mehr"} };
    static final class R { static class raw { static final int profile_unmuting=1, profile_muting=2; } }
    int lang=0, account=0, rowCount=5, rebinds, diff, menus, header, invalidates, a11y, measureInvalidations;
    boolean v2=true, isNotificationsEnabled;
    RecyclerListView listView = new RecyclerListView();
    Adapter listAdapter = new Adapter();
    ActionView actionsView = new ActionView();
    String getString(int res) { return labels[lang][res-1]; }
    boolean isProfileV2User() { return v2; }
    void invalidateProfileV2RowMeasurements() { if(v2) measureInvalidations++; }
    void updateListAnimated(boolean online) { diff++; }
    void createActionBarMenu(boolean animated) { menus++; }
    void updateProfileData(boolean reload) { header++; }
    class RecyclerListView {
        boolean computing, attached=true;
        Runnable pending;
        boolean isComputingLayout() { return computing; }
        boolean isAttachedToWindow() { return attached; }
        void post(Runnable x) { pending=x; }
    }
    class Adapter { void notifyItemRangeChanged(int a,int n) { if(a!=0 || n!=rowCount) throw new AssertionError("range"); rebinds++; } }
    void reload() { EVENT }
    void refreshProfileV2Language() { PROFILE }
    class ActionView {
        ArrayList<Action> actions = new ArrayList<>();
        boolean isProfileV2() { return v2; }
        void invalidate() { invalidates++; }
        void sendAccessibilityEvent(int x) { a11y++; }
        void refreshProfileV2Language() { ACTIONS }
        boolean canPlayProfileV2MuteAnimation() { return true; }
        void discardProfileV2MuteAnimation(Action action) {}
        void updateNotification(Action notificationAction, boolean animated) { NOTIFICATION }
        class Action {
            int titleResource, draws;
            boolean isDeleted;
            Boolean notificationEnabledState;
            CharSequence accessibilityText, labelText;
            float lastLabelWidth;
            void updateDrawable(int... args) { draws++; }
            void updateDrawable(int a,int b,int c,boolean d) { draws++; }
            void setText(CharSequence x) { accessibilityText=x; labelText=v2?x.toString().toLowerCase(locales[lang]):x; lastLabelWidth=-1; }
            void setTextResource(int resource) { RESOURCE }
            void update(ActionButton button) { UPDATE }
        }
    }
    static void require(boolean ok,String label) { if(!ok) throw new AssertionError(label); }
    public static void main(String[] args) {
        int cases=0;
        for (boolean v2 : new boolean[]{true,false}) for (int old=0;old<4;old++) for(int next=0;next<4;next++)
        for(boolean mute : new boolean[]{true,false}) for(int acct=0;acct<2;acct++)
        for(int phase=0;phase<4;phase++) {
            if (args[0].equals("actions") && (phase!=0 || old==next)) continue;
            LanguageCheck s=new LanguageCheck(); s.v2=v2; s.lang=old; s.account=acct;
            ActionView.Action message=s.actionsView.new Action(); message.update(new ActionButton(1)); s.actionsView.actions.add(message);
            ActionView.Action more=s.actionsView.new Action(); more.update(new ActionButton(4)); s.actionsView.actions.add(more);
            ActionView.Action bell=s.actionsView.new Action(); s.isNotificationsEnabled=mute;
            s.actionsView.updateNotification(bell,false); s.actionsView.actions.add(bell);
            int oldDraws=message.draws+more.draws+bell.draws;
            if (phase>0) s.listView.computing=true;
            RecyclerListView previous=s.listView;
            s.lang=next; s.reload();
            if(v2 && phase>0) {
                require(s.rebinds==0 && s.menus==0,"no update during layout");
                require(previous.pending!=null,"locale event deferred");
                previous.computing=false;
                if(phase==2) previous.attached=false;
                if(phase==3) s.listView=s.new RecyclerListView();
                previous.pending.run();
            }
            require(s.measureInvalidations==(v2?1:0),"existing measurement cache invalidates once per locale event");
            boolean refreshed=v2 && phase<=1;
            require(s.diff==(v2&&phase>=2?0:1),"existing diff retained");
            if (!args[0].equals("actions")) require(s.rebinds==(refreshed?1:0),"cached row rebind");
            if (!args[0].equals("actions")) require(s.menus==(refreshed?1:0)&&s.header==(refreshed?1:0),"menu/header localization");
            if (!args[0].equals("actions")) require(s.a11y==(refreshed?1:0),"accessibility notified");
            int expected=refreshed?next:old;
            require(message.accessibilityText.equals(labels[expected][0]),"message title stale");
            require(more.accessibilityText.equals(labels[expected][3]),"more title stale");
            require(bell.accessibilityText.equals(labels[expected][mute?1:2]),"mute/unmute title stale");
            require(message.labelText.equals(v2?labels[expected][0].toLowerCase(locales[expected]):labels[expected][0]),"visual label/casing");
            require(message.draws+more.draws+bell.draws==oldDraws,"refresh must not recreate animation/drawable");
            require(s.account==acct,"no account changes");
            cases++;
        }
        System.out.println("PASS: "+cases+" retained-view language/action cases, incl. deferred, detached/replaced, legacy");
    }
}
"""
for token, value in {"EVENT":event,"PROFILE":profile,"ACTIONS":actions,"RESOURCE":resource,"UPDATE":action_update,"NOTIFICATION":notification}.items():
    harness = re.sub(r"\b"+token+r"\b", lambda _:value, harness)
with tempfile.TemporaryDirectory() as temp:
    path=Path(temp)/"LanguageCheck.java"
    path.write_text(harness)
    compiler=os.environ.get("JAVAC","javac")
    subprocess.run([compiler,"-d",temp,str(path)],check=True)
    subprocess.run(["java","-cp",temp,"LanguageCheck",os.environ.get("CHECK_MODE","all")],check=True)
