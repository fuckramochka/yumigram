#!/usr/bin/env python3
"""Check real Profile V2 settings wiring; no Android view or account is emulated."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[2]
java = Path("TMessagesProj/src/main/java/org/telegram")
def read(path):
    file = java / path
    if len(sys.argv) > 1:
        return subprocess.check_output(["git", "show", f"{sys.argv[1]}:{file}"], cwd=root, text=True)
    return (root / file).read_text()

config = read("messenger/yumigram/YumiConfig.java")
style = read("messenger/yumigram/style/UiStyleManager.java")
registry = read("messenger/yumigram/settings/YumiSettingsRegistry.java")
settings = read("ui/YumiInterfaceSettingsActivity.java")
profile = read("ui/ProfileActivity.java")
actions = read("ui/Components/ProfileActionsView.java")
launch = read("ui/LaunchActivity.java")
navigation = read("ui/ActionBar/ActionBarLayout.java")
wiring = 'UiStyleManager.onUserProfileLayoutChanged()'
assert wiring in config, "Profile V2 preference mutation must schedule a fragment rebuild"
assert 'YumiConfig::isProfileV2Enabled, YumiConfig::setProfileV2Enabled' in registry
assert 'setBoolean("profile_v2", !YumiConfig.isProfileV2Enabled())' in settings
assert 'onUserProfileLayoutChanged() {\n        rebuildViews();' in style
assert 'pendingViewRebuild.incrementAndGet()' in style
assert 'isRecordingAudio()' in style and 'LaunchActivity.instance.rebuildAllFragments(true)' in style
assert 'rebuildAllFragmentViews(last, last)' in launch
assert '.clearViews();' in navigation and 'showLastFragment();' in navigation
assert 'new ProfileActionsView(context, getActionsRowHeight(),' in profile
assert 'ProfileLayoutSelector.useUserV2Actions(getProfileLayout())' in profile
assert 'this.userProfileV2 = userProfileV2;' in actions
assert 'ProfileLayoutSelector.allowGiftOrbits(userId, isBot, getProfileLayout())' in profile
for mode in ('MY_PROFILE', 'USER', 'BOT', 'TOPIC', 'GROUP'):
    assert f'actionsView.mode = ProfileActionsView.MODE_{mode};' in profile
extract = "public static boolean isProfileV2Enabled()" + config.split(
    "public static boolean isProfileV2Enabled()", 1
)[1].split("    public static boolean isSpotifyDynamicColorEnabled()", 1)[0]
extract = extract.replace("org.telegram.messenger.yumigram.style.UiStyleManager", "UiStyleManager")
scheduler = "public static void onUserProfileLayoutChanged()" + style.split(
    "public static void onUserProfileLayoutChanged()", 1
)[1].split("    public static int bubbleRadius(", 1)[0]
scheduler = scheduler.replace("org.telegram.messenger.MediaController", "MediaController")
navigation_rebuild = "public void rebuildAllFragmentViews(" + navigation.split(
    "public void rebuildAllFragmentViews(", 1
)[1].split("    @Override", 1)[0]
navigation_resume = "private void checkNeedRebuild()" + navigation.split(
    "private void checkNeedRebuild()", 1
)[1].split("        } else if", 1)[0] + "        }\n    }"
harness = """
public class ProfileToggleCheck {
    static final String KEY_PROFILE_V2="profile_v2";
    static boolean persisted=true;
    static int rebuilt=0;
    static boolean audioRecording;
    static final java.util.ArrayDeque<Runnable> posted=new java.util.ArrayDeque<>();
    static final Nav nav=new Nav();
    static class Fragment {
        final String name;
        int viewCount;
        Fragment(String name){this.name=name;}
        void clearViews(){viewCount++;}
        void setParentLayout(Nav n){}
    }
    static class Delegate { void onRebuildAllFragments(Nav nav,boolean last){} }
    static class Nav {
        boolean transitionAnimationInProgress, startedTracking, inPreviewMode;
        boolean rebuildAfterAnimation, rebuildLastAfterAnimation, showLastAfterAnimation;
        Delegate delegate;
        final java.util.List<Fragment> fragmentsStack=java.util.List.of(new Fragment("chat"),new Fragment("profile"),new Fragment("settings"));
        void showLastFragment(){rebuilt++;}
        NAV_REBUILD
        NAV_RESUME
    }
    static class AndroidUtilities {
        static void runOnUIThread(Runnable job,int millis){posted.add(job);}
    }
    static class MediaController {
        static MediaController getInstance(){return new MediaController();}
        boolean isRecordingAudio(){return audioRecording;}
    }
    static class LaunchActivity {
        static final LaunchActivity instance=new LaunchActivity();
        void rebuildAllFragments(boolean last){nav.rebuildAllFragmentViews(last,last);}
    }
    static void drain(){while(!posted.isEmpty())posted.remove().run();}
    static final class SharedPreferences {
        SharedPreferences edit(){return this;}
        boolean getBoolean(String key,boolean def){return persisted;}
        SharedPreferences putBoolean(String key,boolean value){persisted=value;return this;}
        void apply(){}
    }
    static SharedPreferences getPrefs(){return new SharedPreferences();}
    static final class UiStyleManager {
        static final java.util.concurrent.atomic.AtomicInteger pendingViewRebuild=new java.util.concurrent.atomic.AtomicInteger();
        SCHEDULER
    }
    SETTER
    static void require(boolean value,String label){if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        setProfileV2Enabled(false);
        require(!isProfileV2Enabled()&&posted.size()==1&&rebuilt==0,"persist off immediately, rebuild deferred");
        setProfileV2Enabled(false);
        require(posted.size()==1,"same saved value does not schedule");
        drain();
        require(rebuilt==1&&nav.fragmentsStack.get(1).viewCount==1,"already-open profile children rebuild");
        setProfileV2Enabled(true);
        drain();
        require(isProfileV2Enabled()&&rebuilt==2,"on rebuilds stock-derived children");

        audioRecording=true;
        setProfileV2Enabled(false);
        posted.remove().run();
        require(!isProfileV2Enabled()&&rebuilt==2&&posted.size()==1,"recording defers the rebuild without losing the toggle");
        setProfileV2Enabled(true);
        posted.remove().run();
        require(rebuilt==2&&posted.size()==1,"old recording retry must not rebuild");
        posted.remove().run();
        require(rebuilt==2&&posted.size()==1,"latest request keeps waiting for recording");
        audioRecording=false;
        nav.transitionAnimationInProgress=true;
        drain();
        require(rebuilt==2&&nav.rebuildAfterAnimation,"finishing recording hands off to navigation deferral");
        nav.transitionAnimationInProgress=false;
        nav.checkNeedRebuild();
        require(rebuilt==3&&!nav.rebuildAfterAnimation&&isProfileV2Enabled(),"navigation finishes exactly one latest rebuild");
        require(nav.fragmentsStack.stream().map(f->f.name).toList().equals(java.util.List.of("chat","profile","settings")),
                "view rebuild must preserve the fragment stack");
        System.out.println("Profile layout wiring and repeat on/off/idempotence passed");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    filename = Path(tmp) / "ProfileToggleCheck.java"
    filename.write_text(harness.replace("SETTER", extract).replace("SCHEDULER", scheduler)
        .replace("NAV_REBUILD", navigation_rebuild).replace("NAV_RESUME", navigation_resume))
    subprocess.run(["java", str(filename)], check=True)
