#!/usr/bin/env python3
"""T5 subpage compaction: native switch explanations, real EQ bands and update state only."""
from pathlib import Path
import re, subprocess, tempfile, sys

root = Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
base = root / "TMessagesProj/src/main/java/org/telegram/ui"
player = (base / "YumiPlayerSettingsActivity.java").read_text()
ai = (base / "YumiAiSettingsActivity.java").read_text()
update = (base / "YumiUpdateActivity.java").read_text()
hero = (base / "UpdateHero.java").read_text()
eq = (base / "YumiEqualizerView.java").read_text()

checks = 0
def ck(cond,label):
    global checks
    assert cond, label
    checks += 1

def block(s,needle):
    a=s.index(needle); i=s.index("{",a); d=1
    for j in range(i+1,len(s)):
        d+=(s[j]=="{")-(s[j]=="}")
        if d==0:return s[a:j+1]
    raise AssertionError(needle)

pairs = [
    (player,"ID_SPOTIFY_PLAYER","YumiSpotifyPlayer","YumiSpotifyPlayerInfo","isSpotifyPlayerEnabled"),
    (ai,"ID_AI_ENABLED","YumiAiEnabled","YumiAiEnabledInfo","isAiEnabled"),
    (ai,"ID_AI_AGENT_READ_CHAT","YumiAiAgentReadChat","YumiAiAgentReadChatInfo","isAiAgentReadChatEnabled"),
    (ai,"ID_AI_AGENT_READ_SETTINGS","YumiAiAgentReadSettings","YumiAiAgentReadSettingsInfo","isAiAgentReadSettingsEnabled"),
    (ai,"ID_AI_AGENT_SEND_MESSAGES","YumiAiAgentSendMessages","YumiAiAgentSendMessagesInfo","isAiAgentSendMessagesEnabled"),
    (ai,"ID_AI_AGENT_CHANGE_SETTINGS","YumiAiAgentChangeSettings","YumiAiAgentChangeSettingsInfo","isAiAgentChangeSettingsEnabled"),
    (ai,"ID_AI_AGENT_ACCESS_FILES","YumiAiAgentAccessFiles","YumiAiAgentAccessFilesInfo","isAiAgentAccessFilesEnabled"),
    (ai,"ID_AI_AGENT_SMART_REPLIES","YumiAiAgentSmartReplies","YumiAiAgentSmartRepliesInfo","isAiAgentSmartRepliesEnabled"),
    (ai,"ID_AI_VOICE_TRANSCRIPTION","YumiAiVoiceTranscription","YumiAiVoiceTranscriptionInfo","isAiVoiceTranscriptionEnabled"),
    (update,"ID_AUTO_CHECK","YumiUpdateAutoCheck","YumiUpdateAutoCheckInfo","isAutoCheckUpdatesEnabled"),
]
for source,identity,title,desc,getter in pairs:
    fill=block(source,"protected void fillItems(")
    pattern=rf"UItem\.asCheck\({identity}, YumiLocale\.getString\(R\.string\.{title}\)\)\s*\.setChecked\(([^\n]+)\)\s*\.setValue\(YumiLocale\.getString\(R\.string\.{desc}\)\)"
    match=re.search(pattern,fill)
    ck(match is not None,identity+" native described switch")
    actual=match.group(1)
    if identity=="ID_AI_ENABLED":
        ck(actual=="aiEnabled" and "boolean aiEnabled = YumiConfig.isAiEnabled();" in fill,identity+" real checked state")
    else:
        ck(actual==f"YumiConfig.{getter}()",identity+" real checked state")
    ck(f"UItem.asShadow(YumiLocale.getString(R.string.{desc}))" not in fill,identity+" no duplicated description row")

# Adapter scoped row rendering can be checked on an assembled candidate;
# independent extraction still checks page wiring when only these owner files are present.
adapter_path=base/"Components/UniversalAdapter.java"
if adapter_path.is_file():
    adapter=adapter_path.read_text()
    start=adapter.index("case VIEW_TYPE_CHECK:",adapter.index("public void onBindViewHolder"))
    end=adapter.index("case VIEW_TYPE_RADIO:",start)
    native=adapter[start:end]
    ck("if (tide && viewType == VIEW_TYPE_CHECK && item.text != null && !TextUtils.isEmpty(item.textValue))" in native and
       "checkCell.setTextAndValueAndCheck" in native and
       "checkCell.setTextAndCheck(item.text, item.checked, divider)" in native,
       "scoped native check explanation and plain fallback")
for folder in ["values","values-uk","values-ru","values-de"]:
    strings=(root/"TMessagesProj/src/main/res"/folder/"strings.xml").read_text()
    for _,_,title,desc,_ in pairs:
        for name in (title,desc):
            ck(f'name="{name}"' in strings,folder+" "+name)
    ck(strings.count('name="YumiUpdateApkReadyTitle"')==1,folder+" real localized readiness")

ck("R.drawable.yumior_tide_ai" in ai and "R.drawable.msg_arrowright" in ai and
   "mark.setBackground(" not in ai and "mark.setColorFilter(t.quickAccent," in ai and
   "applyDirection(org.telegram.messenger.LocaleController.isRTL);" in ai and
   "if (rtl != org.telegram.messenger.LocaleController.isRTL)" in ai and
   "arrow.setScaleX(rtl ? -1f : 1f);" in ai and
   "if (rtl && getLayoutDirection() != View.LAYOUT_DIRECTION_RTL)" in ai and
   "child.layout(width - child.getRight(), child.getTop(), width - child.getLeft(), child.getBottom());" in ai,
   "native brand, locale refresh, mirrored chevron and explicit RTL fallback")
ck('setOnClickListener(v -> presentFragment(new YumiAiCopilotActivity()))' in ai,"existing workspace route")
ck("boolean ready = available && downloadStateKnown && readyApkFile != null;" in update and
    "if (readyApkFile != null && readyApkFile.exists())" in update and
    "ready ? UpdateHero.State.READY" in update and
    "if (ready) {\n                    buttonText = YumiLocale.getString(R.string.YumiUpdateInstallNow)" in update and
    "case READY -> R.string.YumiUpdateApkReadyTitle;" in update,"truthful ready status")
ck("items.add(available ? check : check.accent());" in update and
   "items.add(withUpdateTicket(UItem.asButton(ID_DOWNLOAD_INSTALL" in update and
   ".accent().setEnabled(downloadStateKnown), updateInfo, false)" in update,
   "actual primary action hierarchy and current displayed release ticket")
ck("headerRow.addView(icon, dp(32), dp(32));" in hero and
   "headerRow.addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));" in hero,
   "compact real status card, no large vertical hero")
ck("statusCard.addView(detail, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)" in hero and
   "statusCard.addView(track, trackParams)" in hero, "full-width transfer metadata and rail below compact identity")
ck("track.setVisibility(!transfer ? GONE : shownPercent >= 0 ? VISIBLE : INVISIBLE)" in hero,"honest measured progress")
ck("setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)" in hero and
   "detail.setVisibility(transfer ? VISIBLE : GONE)" in hero,"accessible status text and real transfer details")
ck("new TideBandLayout(context, frequency, seek, gain," in eq and
   "seek.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP))" in eq,"one real native seek per band")
ck("seek.setMax(curve.max - curve.min)" in eq and "curve.adjust(band, value)" in eq,
   "actual hardware gain bounds/action")
ck("seek.setContentDescription(frequency.getText() + \", \" + gain.getText())" in eq,
   "full band accessibility description")
ck("setMeasuredDimension(width, Math.max(target, labelHeight))" in eq and
   "setMeasuredDimension(width, labelHeight + target)" in eq,"responsive physical target")
ck("final int sLeft = (rtl ? gw : fw) + gap" in eq and
   "seek.layout(0, labelHeight, width, labelHeight + sh)" in eq,"RTL row and stacked fallback")
measure=block(eq,"@Override protected void onMeasure(")
ck("new String[]{db(curve.min), db(curve.max), db(0)}" in eq and
   "for (String bound : gainBounds)" in measure and
   "gain.getPaint().measureText(bound)" in measure and
   "gain.getCompoundPaddingLeft() + gain.getCompoundPaddingRight()" in measure,
   "reserved gain extrema and compound padding, never current dB width as drag moves")
ck("gain.measure(MeasureSpec.makeMeasureSpec(gainWidth, MeasureSpec.EXACTLY), natural)" in measure and
   "width - frequency.getMeasuredWidth() - gainWidth - gap * 2" in measure and
   "Math.max(1f, UiStyleManager.scaledTextSize(1f))" in measure,
   "stable physical slider width and effective interface scale")
fit=block(eq,"static boolean fitsTideBand(")
harness='''class EqBandFitCheck {
FIT
 static int checks;
 static void check(boolean value) { checks++; if(!value)throw new AssertionError("band fit"); }
 public static void main(String[] args) {
   check(fitsTideBand(226,48,50,8,112,1f));
   // 45px current '+0.0 dB' versus 60px legal max '-15.0 dB'.
   // Reserve 60 throughout a sweep: threshold never toggles, rail remains stable.
   for(int value=-1500;value<=1500;value+=10) {
       check(!fitsTideBand(225,48,60,8,112,1f));
       check(fitsTideBand(236,48,60,8,112,1f));
   }

   check(!fitsTideBand(225,48,50,8,112,1f));
   check(!fitsTideBand(600,48,50,8,112,1.31f));
   check(fitsTideBand(600,48,50,8,112,1.30f));
   check(!fitsTideBand(220,150,160,8,112,1f));
   check(!fitsTideBand(0,0,0,0,112,1f));
   check(!fitsTideBand(300,-1,1,0,112,1f));
   check(!fitsTideBand(300,1,1,0,0,1f));
   check(!fitsTideBand(Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE,8,112,1f));
   check(!fitsTideBand(300,1,1,8,112,Float.NaN));
   check(!fitsTideBand(300,1,1,8,112,Float.POSITIVE_INFINITY));
   for(int width:new int[]{180,240,288,360,480})
    for(int[] labels:new int[][]{{44,50},{80,90},{120,140}})
       for(float scale:new float[]{1f,1.30f,2f}) {
         boolean expected=scale<=1.30f && width>=labels[0]+labels[1]+16+112;
         check(fitsTideBand(width,labels[0],labels[1],8,112,scale)==expected);
       }
   System.out.println("PASS "+checks+" real-fit JVM checks");
 }
}
'''.replace("FIT",fit)
with tempfile.TemporaryDirectory() as tmp:
    file=Path(tmp)/"EqBandFitCheck.java"
    file.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(file)],check=True)
    subprocess.run(["java","-cp",tmp,"EqBandFitCheck"],check=True)
print("PASS",checks,"source/localized subpage checks (not an Android screenshot)")
