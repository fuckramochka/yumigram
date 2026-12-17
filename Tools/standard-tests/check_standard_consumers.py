#!/usr/bin/env python3
"""Inspect/exercise Android consumers of Standard; not an Android UI test."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
JAVA = Path("TMessagesProj/src/main/java/org/telegram/")
def read(name):
    path = JAVA / name
    if len(sys.argv)>1:
        return subprocess.check_output(["git","show",f"{sys.argv[1]}:{path}"],cwd=ROOT,text=True)
    return (ROOT/path).read_text()

def source_method(s, marker):
    at=s.index(marker); start=s.index("{",at); depth=0
    for i in range(start,len(s)):
        if s[i]=="{":depth+=1
        if s[i]=="}":
            depth-=1
            if depth==0:return s[at:i+1]
    raise AssertionError("unterminated: "+marker)

tabs=read("ui/MainTabsActivity.java")
home=read("ui/HomeComposition.java")
pager=read("ui/ViewPagerActivity.java")
dialogs=read("ui/DialogsActivity.java")
row=read("ui/Cells/DialogCell.java")
profile=read("ui/ProfileActivity.java")
create_tabs=source_method(tabs,"public View createView(Context context)")
clear=source_method(tabs,"public void clearViews()")
assert "dropSettingsPageForStyleChange();" in clear, "Standard style switch must invalidate the cached wrong-class Settings page"
drop_settings=source_method(tabs,"private void dropSettingsPageForStyleChange()")
assert "fragment = state.fragment;" in pager
assert "initialFragmentPosition = viewPager.getCurrentPosition();" in pager
assert "super.clearViews()" in clear and "yumiMiniPlayer = null;" in clear and "pixelComposeButton = null;" in clear
assert "composition = HomeComposition.create(resourceProvider);" in create_tabs
assert "tabletLayout = composition != null && composition.tabletRail;" in create_tabs
assert "VERTICAL : android.widget.LinearLayout.HORIZONTAL" in create_tabs
assert re.search(r"composition != null\s*&& composition.style == [\w.]+\.YUMI",create_tabs), "mini-player dock must remain a Yumi home-only consumer"
create_page=source_method(tabs,"protected BaseFragment createBaseFragmentAt(int position)")
assert "return new SettingsActivity(args);" in create_page and "return new YumiSettingsActivity(args);" in create_page
assert "return new CallLogActivity(args);" in create_page
stock_dialogs=source_method(dialogs,"private static boolean usesLegacyTelegramMaterial()")
row_surface=source_method(row,"private void drawInterfaceRowSurface(Canvas canvas)")
assert "drawInterfaceRowSurface(canvas);" in row
assert row_surface.index("InterfaceStyle.STANDARD_TELEGRAM")<row_surface.index("return;")<row_surface.index("canvas.draw"), "Standard must bypass the variant card before any drawing"
assert "standardInterface ? 18" in dialogs and "standardInterface ? 6.666f" in dialogs
profile_layout=source_method(profile,"private ProfileLayoutSelector.Layout getProfileLayout()")
assert "userId, chatId, isTopic, YumiConfig.isProfileV2Enabled()" in profile_layout
assert "ProfileLayoutSelector.useUserV2Actions(getProfileLayout())" in profile
assert "setActionsMode();" in profile
assert "actionsView.mode = ProfileActionsView.MODE_TOPIC" in profile and "actionsView.mode = ProfileActionsView.MODE_GROUP" in profile
assert "return null;" in source_method(profile,"private Integer getProfileV2SectionCardColor()")
# Execute the actual lightweight consumer methods with an in-memory pager.
qualifier="org.telegram.messenger.yumigram.style."
extract="\n".join((drop_settings,stock_dialogs,source_method(home,"static HomeComposition create("))).replace(qualifier,"")
harness="""
public class StandardConsumerCheck {
    enum InterfaceStyle { YUMI, MD3_PIXEL, LIQUID_GLASS_IOS, STANDARD_TELEGRAM }
    static class UiStyleManager {
        static InterfaceStyle style=InterfaceStyle.YUMI;
        static InterfaceStyle getCurrent(){return style;}
    }
    static class Theme { static class ResourcesProvider {} }
    static class AndroidUtilities { static boolean isTablet(){return false;} }
    record HomeComposition(InterfaceStyle style,Theme.ResourcesProvider colors,boolean rail){}
    static class BaseFragment {}
    static class SettingsActivity extends BaseFragment {}
    static class YumiSettingsActivity extends BaseFragment {}
    static class CallLogActivity extends BaseFragment {}
    static class ChatPage extends BaseFragment {}
    static class FragmentState {
        final BaseFragment fragment;
        FragmentState(BaseFragment f){fragment=f;}
    }
    static final int POSITION_CALLS_OR_SETTINGS=2;
    final java.util.Map<Integer,FragmentState> fragmentsArr=new java.util.HashMap<>();
    int dropped=0;
    void dropFragmentAtPosition(int at){fragmentsArr.remove(at);dropped++;}
    METHODS
    void cache(BaseFragment page){fragmentsArr.put(POSITION_CALLS_OR_SETTINGS,new FragmentState(page));}
    BaseFragment cached(){FragmentState s=fragmentsArr.get(POSITION_CALLS_OR_SETTINGS);return s!=null?s.fragment:null;}
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    public static void main(String[] args){
        var tabs=new StandardConsumerCheck();
        var chats=new FragmentState(new ChatPage());tabs.fragmentsArr.put(0,chats);
        tabs.cache(new YumiSettingsActivity());
        tabs.dropSettingsPageForStyleChange();
        check(tabs.cached() instanceof YumiSettingsActivity&&tabs.dropped==0,"same settings family reused");
        UiStyleManager.style=InterfaceStyle.STANDARD_TELEGRAM;
        tabs.dropSettingsPageForStyleChange();
        check(tabs.cached()==null&&tabs.dropped==1,"wrong Yumi Settings fragment removed on switch to Standard");
        check(tabs.fragmentsArr.get(0)==chats&&create(null)==null&&usesLegacyTelegramMaterial(),"stock navigation/list; Chats stays cached");
        tabs.cache(new SettingsActivity());tabs.dropSettingsPageForStyleChange();
        check(tabs.cached() instanceof SettingsActivity&&tabs.dropped==1,"stock already-correct page not needlessly destroyed");
        UiStyleManager.style=InterfaceStyle.MD3_PIXEL;
        tabs.dropSettingsPageForStyleChange();
        check(tabs.cached()==null&&tabs.dropped==2&&create(null)!=null&&!usesLegacyTelegramMaterial(),"stock settings replaced on switch back");
        var calls=new CallLogActivity();tabs.cache(calls);
        UiStyleManager.style=InterfaceStyle.STANDARD_TELEGRAM;
        tabs.dropSettingsPageForStyleChange();
        check(tabs.cached()==calls&&tabs.dropped==2,"Calls remains the configured page");
        System.out.println("Standard consumer wiring: stock host, rows, profile cases, and cached Settings round-trip passed");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/"StandardConsumerCheck.java"
    path.write_text(harness.replace("METHODS",extract))
    subprocess.run(["java",str(path)],check=True)
