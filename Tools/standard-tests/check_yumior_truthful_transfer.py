#!/usr/bin/env python3
"""Verify measured transfer labels, bounded progress, and concise diagnostic overview."""
from pathlib import Path
import os, subprocess, tempfile, xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
update=(ui/"YumiUpdateActivity.java").read_text()
hero=(ui/"UpdateHero.java").read_text()
diag=(ui/"YumiDiagnosticsActivity.java").read_text()
assert update.count("YumiTransferPresentation.percent(")>=4
assert 'downloadProgress = "0%"' not in update
assert 'downloadProgress = YumiLocale.getString(R.string.YumiUpdatePreparingDownload)' in update
assert 'formatTransferBytes(state.bytes, state.total, percent)' in update
assert 'formatTransferBytes(pausedState.bytes, pausedState.total, percent)' in update
assert 'formatTransferBytes(operation.bytes, operation.total, measuredPercent)' in update
assert 'operation.bytes = downloaded;' in update and 'operation.total = total;' in update
assert 'YumiTransferPresentation.percent(operation.bytes, operation.total)' in update
assert 'devProgressBar.setPercent(measuredPercent)' in update
assert 'devProgressBar.setVisibility(measuredPercent >= 0 ? View.VISIBLE : View.INVISIBLE)' in update
assert 'YumiUpdateDownloadInstallPlain' in update
assert 'ValueAnimator' not in hero and 'drawCircle' not in hero and 'postInvalidateOnAnimation' not in hero
assert 'track.setVisibility(!transfer ? GONE : shownPercent >= 0 ? VISIBLE : INVISIBLE)' in hero
track=(ui/'Components/yumior/YumiorProgressTrack.java').read_text()
assert 'if (percent < 0 || getWidth() <= 0 || getHeight() <= 0) return;' in track
assert 'title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE)' in hero
assert 'detail.setMinLines(2)' in hero
assert 'int shownPercent = state == State.VERIFYING ? -1 : percent;' in hero
assert 'state != State.VERIFYING && info != null' in hero
assert 'report.append("\\n").append(trace);' in diag
assert 'if (!query.isEmpty() && trace.toLowerCase(Locale.ROOT).contains(query)) items.add(UItem.asShadow(trace));' in diag
assert 'DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM,' in diag
for lang in ('','-uk','-ru','-de'):
    res=ET.parse(root/f"TMessagesProj/src/main/res/values{lang}/strings.xml").getroot()
    keys=("YumiUpdateDownloadInstallPlain","YumiUpdatePreparingDownload","YumiUpdateDifferentDownload","YumiUpdateDifferentPaused","YumiLogPolicy")
    for key in keys:
        entries=[e for e in res if e.attrib.get("name")==key]
        assert len(entries)==1 and entries[0].text,(lang,key)
        if key.startswith("YumiUpdateDifferent"):
            assert "%1$s" in entries[0].text and "%2$s" in entries[0].text and "%3" not in entries[0].text
with tempfile.TemporaryDirectory() as tmp:
    p=Path(tmp)/"Test.java"
    p.write_text("""package org.telegram.ui;
import java.util.Random;
public class Test {
 static int count;
 static void check(boolean b){count++;if(!b)throw new AssertionError(count);}
 public static void main(String[] args){
  check(YumiTransferPresentation.percent(0,0)==-1);
  check(YumiTransferPresentation.percent(125,-1)==-1);
  check(YumiTransferPresentation.percent(0,100)==0);
  check(YumiTransferPresentation.percent(-10,100)==0);
  check(YumiTransferPresentation.percent(500,100)==100);
  check(YumiTransferPresentation.percent(Long.MAX_VALUE-1,Long.MAX_VALUE)==99);
  check(YumiTransferPresentation.percent(Long.MAX_VALUE/2,Long.MAX_VALUE)==50 || YumiTransferPresentation.percent(Long.MAX_VALUE/2,Long.MAX_VALUE)==49);
  check(YumiTransferPresentation.safeBytes(Long.MIN_VALUE)==0);
  Random r=new Random(774);
  for(int i=0;i<10000;i++){
   long total=1+r.nextInt(1_000_000_000), b=r.nextInt((int)total);
   check(YumiTransferPresentation.percent(b,total)==(int)(b*100/total));
  }
  System.out.println("PASS "+count+" measured transfer assertions");
 }
}""")
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",tmp,str(ui/"YumiTransferPresentation.java"),str(p)],check=True)
    subprocess.run(["java","-cp",tmp,"org.telegram.ui.Test"],check=True)
print("PASS actual known/unknown update routes, trace report preservation, four-locale labels")
