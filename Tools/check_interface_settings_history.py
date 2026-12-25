"""Replay the production settings-history route on synthetic pages."""
from pathlib import Path
from tempfile import TemporaryDirectory
import re
import subprocess

ui=Path(__file__).resolve().parents[1]/"TMessagesProj/src/main/java/org/telegram/ui"
a=(ui/"YumiSettingsActivity.java").read_text()
b=(ui/"YumiInterfaceSettingsActivity.java").read_text()
ids='\n'.join(re.findall(r'    private static final int ID_(?:DENSITY_COMPACT|TEXT_SCALE_COMPACT|AVATAR_DEFAULT)\s*=\s*\d+;',b))
assert ids.count('=')==3
t="""
import java.util.*;
public class CASE {
 static class android {static class text {static class TextUtils {static boolean isEmpty(String s){return s==null||s.isEmpty();}}}}
 static class R {static class string {static final int YumiChatListDensity=1,YumiInterfaceTextSize=2,YumiReducedMotion=3; RESOURCES}}
 static class YumiSettingsRegistry {record Entry(String ignored){static String key="x";} static List<Entry> entries(){return List.of();}}
 enum InterfaceStyle { STANDARD_TELEGRAM, YUMI, MD3_PIXEL, LIQUID_GLASS_IOS }
 static class UiStyleManager {
   static InterfaceStyle current=InterfaceStyle.YUMI;
   static InterfaceStyle getCurrent(){return current;}
 }
 static class YumiSettingsPage {int searchItemId,searchTitle;}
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
 DISPATCH
 static boolean current=true;
 static String opened;
 static int row;
 boolean isSettingsAccountCurrent(){return current;}
 void showSettingsAccountChanged(){opened="wrong-account";}
 void openTarget(String section,int title,String query){
   opened=section; row=pageForSearch(section,title,query).searchItemId;
 }
 static final Object TIDE_PROVIDER=new Object();
 Object tideProvider(){return TIDE_PROVIDER;}
 Object getParentActivity(){return null;}
 String getString(int title){return "";}
 void showDialog(Object dialog){opened="details";}
 static class org { static class telegram { static class ui { static class ActionBar {
   static class AlertDialog {
     static class Builder {
       Builder(Object x){}
       Builder(Object x,Object provider){if(provider!=TIDE_PROVIDER)throw new AssertionError("wrong scoped provider");}
       Builder setTitle(String x){return this;}
       Builder setMessage(String x){return this;}
       Builder setPositiveButton(String x,Object y){return this;}
       Object create(){return new Object();}
     }
   }
 }}}}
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
   if(pageForSearch("privacy", R.string.YumiInterfaceTextSize,"")!=null)
      throw new AssertionError("retired privacy page must not route to unrelated settings");
   var history=new CASE();
   for (var style : List.of(InterfaceStyle.YUMI,InterfaceStyle.MD3_PIXEL,InterfaceStyle.LIQUID_GLASS_IOS)) {
     UiStyleManager.current=style;
     history.openNamedHistoryTarget(R.string.YumiAvatarShape,"previous → current");
     if(!"interface".equals(opened)||row!=YumiInterfaceSettingsActivity.ID_AVATAR_DEFAULT)
       throw new AssertionError("avatar history destination="+opened+" row="+row+" style="+style);
     run("interface",R.string.YumiAvatarShape,"avatar",0);
   }
   UiStyleManager.current=InterfaceStyle.STANDARD_TELEGRAM;
   history.openNamedHistoryTarget(R.string.YumiAvatarShape,"previous → current");
   if(!"details".equals(opened)) throw new AssertionError("Standard must keep opening history details");
   run("interface",R.string.YumiAvatarShape,"",0);
   UiStyleManager.current=InterfaceStyle.YUMI;
   history.openNamedHistoryTarget(999,"unknown");
   if(!"details".equals(opened)) throw new AssertionError("unknown history route changed");
   current=false;
   history.openNamedHistoryTarget(R.string.YumiAvatarShape,"previous → current");
   if(!"wrong-account".equals(opened)) throw new AssertionError("account gate bypassed");
   System.out.println("PASS: exact settings history row routing");
 }
}
"""

x=a.index('    static YumiSettingsPage pageForSearch(String section, int title, String query)')
y=a.index('    private void openTarget',x)
h=re.search(r"    static int searchItemIdForHistoryTitle\(int title\) \{[^}]+\}",b)
variant=b.split("else if (currentStyle != InterfaceStyle.STANDARD_TELEGRAM) {",1)[1]
for name in ("ID_DENSITY_COMPACT", "ID_TEXT_SCALE_COMPACT", "ID_AVATAR_DEFAULT"):
    assert len(re.findall(r"radioStyle\("+name+r",",b))==1
    assert re.search(r"radioStyle\("+name+r",",variant.split("private void markSearchTarget",1)[0])
start=a.index("    private void openNamedHistoryTarget(")
dispatch=a[start:a.index("\n    }",start)+6]
resource_names=sorted(set(re.findall(r"R\.string\.(\w+)",dispatch))
                      - {"YumiChatListDensity","YumiInterfaceTextSize","YumiReducedMotion"})
resource_names=sorted(set(resource_names)|{"YumiAvatarShape"})
resources=" ".join(f"static final int {name}={index};"
                   for index,name in enumerate(resource_names,10))
with TemporaryDirectory() as temp:
    source=Path(temp)/"SettingsHistoryTest.java"
    source.write_text(t.replace("CASE","SettingsHistoryTest").replace("IDS",ids)
                      .replace("HELPER",h[0] if h else "").replace("ROUTE",a[x:y])
                      .replace("DISPATCH",dispatch).replace("RESOURCES",resources))
    subprocess.run(["javac","-d",temp,source],check=True)
    subprocess.run(["java","-cp",temp,"SettingsHistoryTest"],check=True)
