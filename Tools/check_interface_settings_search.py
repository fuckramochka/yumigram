"""Execute the production custom settings reveal method against a synthetic list."""
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main/java/org/telegram/ui"
page = (root / "YumiSettingsPage.java").read_text()
interface = (root / "YumiInterfaceSettingsActivity.java").read_text()
start = page.index("    /** Interface raw-query matches")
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
 static class R {static class string {static final int YumiSpotifyDynamicColor=3,YumiSpotifyPlayer=4;}}
 static class AndroidUtilities {static int dp(int n){return n;}}
 static class UserConfig {
   static int selectedAccount=0;static long owner=42;
   static UserConfig getInstance(int account){return new UserConfig();}
   long getClientUserId(){return owner;}
 }
 static class UItem {int id;UItem(int id){this.id=id;}}
 static class Adapter {
   List<Integer> ids;Adapter(List<Integer> ids){this.ids=ids;}
   UItem getItem(int i){return new UItem(ids.get(i));}
 }
 static class UniversalRecyclerView {
   Adapter adapter; Layout layoutManager=new Layout(); int highlighted=-1;boolean attached=true;
   Runnable pending;java.util.function.IntSupplier highlight;
   UniversalRecyclerView(List<Integer> ids){adapter=new Adapter(ids);}
   boolean isAttachedToWindow(){return attached;}
   void post(Runnable r){pending=r;}
   void drain(){Runnable r=pending;pending=null;if(r!=null)r.run();}
   void highlightRow(java.util.function.IntSupplier row,int time){highlight=row;highlighted=row.getAsInt();}
   void removeHighlightRow(){highlight=null;highlighted=-1;}
 }
 static class Layout {int pos=-1; void scrollToPositionWithOffset(int p,int o){pos=p;}}
 static class Base {public void onPause(){}}
 static class YumiSettingsPage extends Base {
  int searchItemId,searchTitle,currentAccount;boolean isFinished,paused,finishing;
  List<Integer> ids=new ArrayList<>();
  UniversalRecyclerView listView=new UniversalRecyclerView(ids);
  boolean isPaused(){return paused;} boolean isFinishing(){return finishing;}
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
   page.listView.drain();
   if(page.listView.highlighted!=expected || page.listView.layoutManager.pos!=expected) throw new AssertionError(key+" enabled="+enabled+" actual="+page.listView.highlighted+" expected="+expected);
 }
 public static void main(String[] args) {
   run("tiktok_media",false,1);run("tiktok_auto_caption",true,2);run("tiktok_carousel_audio",true,3);
   run("tiktok_auto_caption",false,1);run("tiktok_carousel_audio",false,1);run("unknown",false,-1);
   // The adapter changes before and after the pending native highlight lookup.
   var page=new YumiInterfaceSettingsActivity();
   page.ids.add(101);page.ids.add(YumiInterfaceSettingsActivity.ID_TIKTOK_MEDIA);
   page.searchItemId=YumiInterfaceSettingsActivity.ID_TIKTOK_MEDIA;
   page.revealSearchTarget(); page.ids.add(0,102); page.listView.drain();
   if(page.listView.highlighted!=2 || page.listView.layoutManager.pos!=2)throw new AssertionError("changed prior to post");
   page.ids.remove(0);
   if(page.listView.highlight.getAsInt()!=1)throw new AssertionError("stable row identity");
   page.ids.remove(1);
   if(page.listView.highlight.getAsInt()!=-1)throw new AssertionError("removed target");
   page.onPause();if(page.listView.highlight!=null)throw new AssertionError("pause clears pending highlight");
   for(int mode=0;mode<5;mode++){
     var stale=new YumiInterfaceSettingsActivity();stale.ids.add(YumiInterfaceSettingsActivity.ID_TIKTOK_MEDIA);
     stale.searchItemId=YumiInterfaceSettingsActivity.ID_TIKTOK_MEDIA;
     stale.revealSearchTarget();
     var view=stale.listView;
     if(mode==0) UserConfig.owner=99;
     if(mode==1) UserConfig.selectedAccount=1;
     if(mode==2) stale.isFinished=true;
     if(mode==3) view.attached=false;
     if(mode==4) stale.listView=new UniversalRecyclerView(stale.ids);
     view.drain();
     if(view.highlighted!=-1 || view.layoutManager.pos!=-1)throw new AssertionError("stale post "+mode);
     UserConfig.selectedAccount=0;UserConfig.owner=42;
   }
   System.out.println("PASS: six route branches + stable delayed identity/removal/pause + five stale post guards");
 }
}
"""
with TemporaryDirectory() as tmp:
    source = Path(tmp) / "SettingsSearchTest.java"
    source.write_text(t.replace("CASE", "SettingsSearchTest").replace("REVEAL", fragment)
                      .replace("CONST", fields).replace("MAPPING", methods)
                      .replace("HELPER", helper[0] if helper else ""))
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp, source], check=True)
    subprocess.run(["java", "-cp", tmp, "SettingsSearchTest"], check=True)
