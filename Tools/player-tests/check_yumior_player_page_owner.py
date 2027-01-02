#!/usr/bin/env python3
"""Native player detail action admission, exact methods with isolated host UI/owner doubles.

The existing check_yumior_eq_preset_choices.py independently executes the
actual preset dialog path. Here the preset branch is replaced by an entry
counter to test the real preceding owner/conditional gate; no audio I/O.
"""
from pathlib import Path
import re, tempfile, subprocess, os

root=Path(__file__).resolve().parents[2]
src=(root/"TMessagesProj/src/main/java/org/telegram/ui/YumiPlayerSettingsActivity.java").read_text()

def block(src, needle):
    start=src.index(needle);end=src.index("{",start)+1;depth=1
    while depth:
        depth+=(src[end]=="{")-(src[end]=="}");end+=1
    return src[start:end]

methods="\n".join(block(src,s) for s in ("private boolean matchesPlayerPageOwner()", "private boolean canHandlePlayerRow("))
create=block(src,"public View createView(Context context)")
capture=create[create.index("playerPageAccount = currentAccount;"):create.index("setHasOwnBackground(true);")]
assert "UserConfig.getInstance(playerPageAccount).getClientUserId()" in capture
assert "playerPageAccount = currentAccount;" in capture
onclick=block(src,"protected void onClick(UItem item")
preset=onclick.index("case ID_PRESETS:")
end=onclick.index("case ID_EQUALIZER:",preset)
onclick=onclick[:preset]+"case ID_PRESETS: presets++; break;\n"+onclick[end:]
onclick=onclick.replace("org.telegram.messenger.yumigram.settings.YumiSettingsRegistry","YumiSettingsRegistry")
fill=block(src,"protected void fillItems(")
assert fill.index("YumiPlayerTools") < fill.index("YumiPlayerSound") < fill.index("YumiEqualizerView.forTide")
assert fill.index("YumiMusicFavorites") < fill.index("YumiEqualizerView.forTide")
assert fill.index("YumiSleepTimerRemaining") < fill.index("YumiEqualizerView.forTide")
ids="\n".join(re.findall(r"private static final int ID_[A-Z_]+\s*=\s*\d+;",src))
fixture=r'''
import java.util.*;
class UserConfig {
 static final int MAX_ACCOUNT_COUNT=16;
 static int selectedAccount=0;
 static long[] owners=new long[16];
 final int account;
 UserConfig(int a){account=a;}
 static UserConfig getInstance(int a){return new UserConfig(a);}
 long getClientUserId(){return owners[account];}
}
class Context {}
class View {boolean attached=true; boolean isAttachedToWindow(){return attached;}}
class ListView {
 final Set<View> rows=Collections.newSetFromMap(new IdentityHashMap<>());
 View findContainingItemView(View v){return rows.contains(v)?v:null;}
}
class UItem {final int id;UItem(int i){id=i;}}
class YumiConfig {
 static boolean spotify=true,dynamic=false,enhanced=false,eq=true;
 static boolean isSpotifyPlayerEnabled(){return spotify;}
 static boolean isSpotifyDynamicColorEnabled(){return dynamic;}
 static boolean isEnhancedPlayerEnabled(){return enhanced;}
 static boolean isEqualizerEnabled(){return eq;}
}
class YumiSettingsRegistry {
 static int writes;
 static void setBoolean(String k,boolean b){
  writes++;
  switch(k){
   case "spotify_player":YumiConfig.spotify=b;break;
   case "spotify_dynamic_color":YumiConfig.dynamic=b;break;
   case "enhanced_player":YumiConfig.enhanced=b;break;
   case "equalizer":YumiConfig.eq=b;break;
   default:throw new AssertionError(k);
  }
 }
}
class YumiMusicFavoritesActivity {}
public class Test {
 IDS
 int currentAccount=0,playerPageAccount=-1;
 long playerPageOwner;
 boolean isFinished,paused;
 Context context=new Context();
 View fragmentView=new View();
 ListView listView=new ListView();
 View row=new View();
 int updates,presets,sleep,favorites;
 Test(){listView.rows.add(row);bind();}
 void bind(){CAPTURE}
 boolean isPaused(){return paused;}
 Context getParentActivity(){return context;}
 void updateList(){updates++;}
 void showSleepTimerOptions(){sleep++;}
 void presentFragment(YumiMusicFavoritesActivity a){favorites++;}
 METHODS
 ONCLICK
 void tap(int id){onClick(new UItem(id),row,0,0,0);}
 static int checks;
 static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
 static void reset(){
  UserConfig.selectedAccount=0;Arrays.fill(UserConfig.owners,0);UserConfig.owners[0]=7;UserConfig.owners[1]=9;
  YumiConfig.spotify=true;YumiConfig.dynamic=false;YumiConfig.enhanced=false;YumiConfig.eq=true;YumiSettingsRegistry.writes=0;
 }
 public static void main(String[]args){
  reset();Test t=new Test();
  t.tap(ID_DYNAMIC_COLOR);check(YumiConfig.dynamic&&YumiSettingsRegistry.writes==1,"visible conditional action updates actual preference");
  t.tap(ID_SPOTIFY_PLAYER);check(!YumiConfig.spotify&&YumiSettingsRegistry.writes==2,"native master route retained");
  t.tap(ID_DYNAMIC_COLOR);check(YumiConfig.dynamic&&YumiSettingsRegistry.writes==2,"stale dynamic row cannot write after master disabled");
  t.tap(ID_ENHANCED_PLAYER);check(YumiConfig.enhanced&&YumiSettingsRegistry.writes==3,"enhanced player route retained");
  t.tap(ID_PRESETS);check(t.presets==1,"enabled preset entry permitted");
  t.tap(ID_EQUALIZER);check(!YumiConfig.eq&&YumiSettingsRegistry.writes==4,"EQ master route retained");
  t.tap(ID_PRESETS);check(t.presets==1,"stale disabled preset entry rejected");
  t.tap(ID_SLEEP_TIMER);t.tap(ID_FAVORITES);check(t.sleep==1&&t.favorites==1,"real tools route retained");
  for(int scenario=0;scenario<11;scenario++){
   reset();Test old=new Test();int writes=YumiSettingsRegistry.writes;
   switch(scenario){
    case 0:UserConfig.selectedAccount=1;break;
    case 1:UserConfig.owners[0]=8;break;
    case 2:old.currentAccount=1;UserConfig.selectedAccount=1;break;
    case 3:old.playerPageOwner=0;UserConfig.owners[0]=0;break;
    case 4:old.paused=true;break;
    case 5:old.isFinished=true;break;
    case 6:old.fragmentView.attached=false;break;
    case 7:old.row.attached=false;break;
    case 8:old.listView.rows.clear();break;
    case 9:old.context=null;break;
    case 10:old.playerPageAccount=-1;break;
   }
   for(int id:new int[]{ID_SPOTIFY_PLAYER,ID_DYNAMIC_COLOR,ID_ENHANCED_PLAYER,ID_EQUALIZER,ID_PRESETS,ID_SLEEP_TIMER,ID_FAVORITES})old.tap(id);
   check(YumiSettingsRegistry.writes==writes&&old.presets==0&&old.sleep==0&&old.favorites==0&&old.updates==0,
     "all old-owner or retired-row actions rejected "+scenario);
  }
  reset();Test recreated=new Test();View retired=recreated.row;
  recreated.currentAccount=1;UserConfig.selectedAccount=1;
  recreated.fragmentView=new View();recreated.listView=new ListView();recreated.row=new View();recreated.listView.rows.add(recreated.row);
  recreated.bind();
  recreated.onClick(new UItem(ID_SPOTIFY_PLAYER),retired,0,0,0);
  check(YumiSettingsRegistry.writes==0,"old row cannot mutate newly created page even with same fragment instance");
  recreated.tap(ID_SPOTIFY_PLAYER);check(YumiSettingsRegistry.writes==1&&!YumiConfig.spotify,"new page owner may operate own attached row");
  recreated.onClick(null,recreated.row,0,0,0);
  recreated.onClick(new UItem(ID_ENHANCED_PLAYER),null,0,0,0);
  check(YumiSettingsRegistry.writes==1,"null row or item is ignored");
  System.out.println("PASS "+checks+" actual page-owned native Player action and conditional-route checks (host doubles)");
 }
}
'''.replace(" IDS",ids).replace("CAPTURE",capture).replace(" METHODS",methods).replace(" ONCLICK",onclick)
with tempfile.TemporaryDirectory(prefix="yumior-player-page-owner-") as folder:
    p=Path(folder)/"Test.java";p.write_text(fixture)
    java=os.environ.get("JAVA","java")
    subprocess.run([java,"-m","jdk.compiler/com.sun.tools.javac.Main","-d",folder,str(p)],check=True)
    subprocess.run([java,"-cp",folder,"Test"],check=True)
