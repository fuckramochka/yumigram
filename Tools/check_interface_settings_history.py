"""Replay the production settings-history route on synthetic pages."""
from pathlib import Path
from tempfile import TemporaryDirectory
import re
import subprocess

ui=Path(__file__).resolve().parents[1]/"TMessagesProj/src/main/java/org/telegram/ui"
a=(ui/"YumiSettingsActivity.java").read_text()
b=(ui/"YumiInterfaceSettingsActivity.java").read_text()
ids='\n'.join(re.findall(r'    private static final int ID_(?:DENSITY_COMPACT|TEXT_SCALE_COMPACT)\s*=\s*\d+;',b))
assert ids.count('=')==2
t="""
import java.util.*;
public class CASE {
 static class android {static class text {static class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}}}
 static class R {static class string {static final int YumiChatListDensity=1,YumiInterfaceTextSize=2,YumiReducedMotion=3;}}
 static class YumiSettingsRegistry {record Entry(String ignored){static String key="x";} static List<Entry> entries(){return List.of();}}
 static class YumiSettingsPage {int searchItemId,searchTitle;}
 static class YumiGhostSettingsActivity extends YumiSettingsPage {YumiGhostSettingsActivity(String q){} static int searchItemIdForSetting(String s){return 0;}}
 static class YumiInterfaceSettingsActivity extends YumiSettingsPage {
   YumiInterfaceSettingsActivity(String q){}
   static int searchItemIdForSetting(String s){return 0;}
   IDS
   HELPER
 }
 static class YumiAiSettingsActivity extends YumiSettingsPage {static int searchItemIdForQuery(String s){return 0;}}
 static class YumiPlayerSettingsActivity extends YumiSettingsPage {static int searchItemIdForQuery(String s){return 0;}}
 static class YumiUpdateActivity extends YumiSettingsPage {static int searchItemIdForQuery(String s){return 0;}}
 ROUTE
 static void run(String section,int title,String q,int expected){
   var p=pageForSearch(section,title,q);
   if(p.searchTitle!=title||p.searchItemId!=expected)
     throw new AssertionError("title "+title+" row "+p.searchItemId+" expected "+expected);
 }
 public static void main(String[] ignored){
   run("interface",R.string.YumiChatListDensity,"", YumiInterfaceSettingsActivity.ID_DENSITY_COMPACT);
   run("interface",R.string.YumiInterfaceTextSize,"", YumiInterfaceSettingsActivity.ID_TEXT_SCALE_COMPACT);
   run("interface",R.string.YumiReducedMotion,"",0);
   run("interface",R.string.YumiInterfaceTextSize,"font",0);
   run("privacy",R.string.YumiInterfaceTextSize,"",0);
   System.out.println("PASS: exact settings history row routing");
 }
}
"""

x=a.index('    static YumiSettingsPage pageForSearch(String section, int title, String query)')
y=a.index('    private void openTarget',x)
h=re.search(r"    static int searchItemIdForHistoryTitle\(int title\) \{[^}]+\}",b)
variant=b.split("else if (currentStyle != InterfaceStyle.STANDARD_TELEGRAM) {",1)[1]
for name in ("ID_DENSITY_COMPACT", "ID_TEXT_SCALE_COMPACT"):
    assert len(re.findall(r"radioStyle\("+name+r",",b))==1
    assert re.search(r"radioStyle\("+name+r",",variant.split("private void markSearchTarget",1)[0])
with TemporaryDirectory() as temp:
    source=Path(temp)/"SettingsHistoryTest.java"
    source.write_text(t.replace("CASE","SettingsHistoryTest").replace("IDS",ids)
                      .replace("HELPER",h[0] if h else "").replace("ROUTE",a[x:y]))
    subprocess.run(["javac","-d",temp,source],check=True)
    subprocess.run(["java","-cp",temp,"SettingsHistoryTest"],check=True)
