#!/usr/bin/env python3
"""Run the actual page-local AI hero cache/binding methods on host view doubles.

Native focus/measurement remains an Android-device acceptance gate.
"""
from pathlib import Path
import subprocess, tempfile, os

root = Path(__file__).resolve().parents[2]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
s = (ui / "YumiAiSettingsActivity.java").read_text()

def block(src, needle):
    start = src.index(needle)
    end = src.index("{", start) + 1
    depth = 1
    while depth:
        depth += (src[end] == "{") - (src[end] == "}")
        end += 1
    return src[start:end]

create = block(s, "public View createView(Context context)")
destroy = block(s, "public void onFragmentDestroy()")
fill = block(s, "protected void fillItems(")
assert create.index("retireAgentHero();") < create.index("super.createView(context)")
assert destroy.index("retireAgentHero();") < destroy.index("super.onFragmentDestroy();")
assert "UItem.asCustomShadow(getOrCreateAgentHero(context)," in fill
assert "createAgentHero(context)" not in fill.replace("getOrCreateAgentHero(context)", "")
hero = block(s, "private final class TideAgentHero")
assert "final long generation = downloadUiGeneration;" in hero
assert "final long owner = settingsOwner;" in hero
assert "canShowDownloadNotice(generation, account, owner)" in hero
# The adapter's actual custom-row identity comparison is part of the reason
# repeated allocation caused a remove+insert and potential focus loss.
uitem = (ui / "Components/UItem.java").read_text()
assert "view == item.view" in block(uitem, "public boolean itemEquals(UItem item)")

methods = "\n".join(block(s, name) for name in (
    "private void retireAgentHero()", "private View getOrCreateAgentHero(",
    "private View createAgentHero("))
bind = block(hero, "void bindWorkspace()")
fixture=r'''
import java.util.*;
class Context {}
class View {
 static final int IMPORTANT_FOR_ACCESSIBILITY_NO=2;
 final Context context;
 View(Context c){context=c;}
 Context getContext(){return context;}
 void setPaddingRelative(int a,int b,int c,int d){}
 void setClickable(boolean b){}
 void setFocusable(boolean b){}
 void setImportantForAccessibility(int a){}
}
class android {
 static class widget {
  static class FrameLayout extends View {
   Object child;
   FrameLayout(Context c){super(c);}
   static class LayoutParams { LayoutParams(int a,int b){} }
   void addView(View v,LayoutParams p){child=v;}
  }
 }
}
class org {
 static class telegram {
  static class messenger {
   static class LocaleController {static boolean isRTL;}
  }
 }
}
class YumiorStyle {static int dp(int n){return n;}}
class YumiorTokens {static final int EDGE_DP=16;}
class R {static class string{static final int YumiTideOpenAiWorkspace=1;}}
class YumiLocale {static String label="Open workspace";static String getString(int s){return label;}}
class TextUtils {static boolean equals(Object a,Object b){return Objects.equals(a,b);}}
class TextView {
 String text=YumiLocale.label;
 int writes;
 String getText(){return text;}
 void setText(String s){text=s;writes++;}
}
public class Test {
 View agentHeroView;
 TideAgentHero agentHeroContent;
 int serial;
 METHODS
 class TideAgentHero extends View {
  final int id=++serial;
  final TextView title=new TextView();
  boolean rtl=org.telegram.messenger.LocaleController.isRTL;
  int colorBinds,layoutRequests,descWrites;
  String description=YumiLocale.label;
  TideAgentHero(Context c){super(c);}
  void setContentDescription(String s){description=s;descWrites++;}
  void applyDirection(boolean r){rtl=r;}
  void requestLayout(){layoutRequests++;}
  void updateColors(){colorBinds++;}
  BIND
 }
 static int count;
 static void check(boolean b,String label){count++;if(!b)throw new AssertionError(label);}
 public static void main(String[]args){
  Test t=new Test();Context page=new Context();
  View first=t.getOrCreateAgentHero(page);
  TideAgentHero child=t.agentHeroContent;
  check(((android.widget.FrameLayout)first).child==child,"one genuine workspace child");
  for(int n=0;n<500;n++){
   check(t.getOrCreateAgentHero(page)==first&&t.agentHeroContent==child,"native view identity preserved across refills");
  }
  check(t.serial==1&&child.title.writes==0&&child.descWrites==0&&child.layoutRequests==0,
    "unchanged render never replaces focus target or writes label");
  YumiLocale.label="Відкрити ШІ";
  org.telegram.messenger.LocaleController.isRTL=true;
  check(t.getOrCreateAgentHero(page)==first&&child.title.text.equals(YumiLocale.label)
      &&child.description.equals(YumiLocale.label)&&child.rtl&&child.layoutRequests==1,
      "language, accessibility label and RTL bind in place");
  check(t.getOrCreateAgentHero(page)==first&&child.title.writes==1&&child.descWrites==1
      &&child.layoutRequests==1,"repeated locale binds do not churn");
  Context replacement=new Context();
  View next=t.getOrCreateAgentHero(replacement);
  check(next!=first&&t.agentHeroContent!=child&&t.serial==2&&next.getContext()==replacement,
      "context replacement creates fresh owner view");
  t.retireAgentHero();
  check(t.agentHeroView==null&&t.agentHeroContent==null,"retirement releases cached view and child");
  check(t.getOrCreateAgentHero(replacement)!=next&&t.serial==3,"new generation cannot adopt retired hero");
  System.out.println("PASS "+count+" actual cached AI hero lifecycle/identity/localized binding checks (host doubles)");
 }
}
'''.replace(" METHODS",methods).replace("  BIND",bind)
with tempfile.TemporaryDirectory(prefix="yumior-ai-hero-cache-") as temp:
    p=Path(temp)/"Test.java";p.write_text(fixture)
    java=os.environ.get("JAVA","java")
    subprocess.run([java,"-m","jdk.compiler/com.sun.tools.javac.Main","-d",temp,str(p)],check=True)
    subprocess.run([java,"-cp",temp,"Test"],check=True)
