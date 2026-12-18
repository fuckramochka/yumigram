"""Execute the production custom settings reveal method against a synthetic list."""
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main/java/org/telegram/ui"
page = (root / "YumiSettingsPage.java").read_text()
interface = (root / "YumiInterfaceSettingsActivity.java").read_text()
start = page.index("    final void revealSearchTarget()")
fragment = page[start:page.index("    private int locate(int title)", start)]
fields = "\n".join(re.findall(r"    private static final int ID_TIKTOK_\w+\s*=\s*\d+;", interface))
assert fields.count("=") == 3
start = interface.index("    static int searchItemIdForSetting(String key) {")
methods = interface[start:interface.index("    @Override",start)]
methods = re.sub(r'            case "(?!tiktok)[^\n]+\n', "", methods)
helper = re.search(r"    static int searchFallbackItemId\(int id\) \{[^}]+\}", interface)
t="""
import java.util.*;
public class CASE {
 static class R {static class string {static final int YumiSaveDeletedMedia=1,YumiAntiDelete=2,YumiSpotifyDynamicColor=3,YumiSpotifyPlayer=4;}}
 static class AndroidUtilities {static int dp(int n){return n;}}
 static class ListView {
   Object adapter=new Object(); Layout layoutManager=new Layout(); int highlighted=-1;
   void post(Runnable r){r.run();}
   void highlightRow(java.util.function.IntSupplier row,int time){highlighted=row.getAsInt();}
 }
 static class Layout {int pos=-1; void scrollToPositionWithOffset(int p,int o){pos=p;}}
 static class YumiSettingsPage {
  int searchItemId,searchTitle; ListView listView=new ListView();
  List<Integer> ids=new ArrayList<>();
  int locate(int label){return -1;}
  int locateId(int id){return id==0?-1:ids.indexOf(id);}
  REVEAL
 }
 static class YumiInterfaceSettingsActivity extends YumiSettingsPage {
 CONST
 MAPPING
 HELPER
 }
 static class YumiAiSettingsActivity extends YumiSettingsPage {static int searchFallbackItemId(){return 0;}}
 static class YumiPlayerSettingsActivity extends YumiSettingsPage {static int searchFallbackItemId(int id){return 0;}}
 static class YumiUpdateActivity extends YumiSettingsPage {static int searchFallbackItemId(){return 0;}}
 static void run(String key,boolean enabled,int expected) {
   var page=new YumiInterfaceSettingsActivity();
   page.ids.add(-99);
   page.ids.add(YumiInterfaceSettingsActivity.ID_TIKTOK_MEDIA);
   if(enabled) {page.ids.add(YumiInterfaceSettingsActivity.ID_TIKTOK_AUTO_CAPTION);page.ids.add(YumiInterfaceSettingsActivity.ID_TIKTOK_CAROUSEL_AUDIO);}
   page.searchItemId=YumiInterfaceSettingsActivity.searchItemIdForSetting(key);
   page.revealSearchTarget();
   if(page.listView.highlighted!=expected || page.listView.layoutManager.pos!=expected) throw new AssertionError(key+" enabled="+enabled+" actual="+page.listView.highlighted+" expected="+expected);
 }
 public static void main(String[] args) {
   run("tiktok_media",false,1);run("tiktok_auto_caption",true,2);run("tiktok_carousel_audio",true,3);
   run("tiktok_auto_caption",false,1);run("tiktok_carousel_audio",false,1);run("unknown",false,-1);
   System.out.println("PASS: six exact search reveal branches");
 }
}
"""
with TemporaryDirectory() as tmp:
    source = Path(tmp) / "SettingsSearchTest.java"
    source.write_text(t.replace("CASE", "SettingsSearchTest").replace("REVEAL", fragment)
                      .replace("CONST", fields).replace("MAPPING", methods)
                      .replace("HELPER", helper[0] if helper else ""))
    subprocess.run(["javac", "-d", tmp, source], check=True)
    subprocess.run(["java", "-cp", tmp, "SettingsSearchTest"], check=True)
