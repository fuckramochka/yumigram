#!/usr/bin/env python3
"""Execute extracted T10 native UI decision methods against synthetic data.
Source guards check Android wiring; this does not measure actual device layouts."""
from pathlib import Path
import os, subprocess, tempfile, shutil
ROOT=Path(__file__).resolve().parents[2]
UI=ROOT/'TMessagesProj/src/main/java/org/telegram/ui'
eq=(UI/'YumiEqualizerView.java').read_text()
wheel=(UI/'Components/YumiWheelPickerDialog.java').read_text()
favorites=(UI/'YumiMusicFavoritesActivity.java').read_text()
player=(UI/'YumiPlayerSettingsActivity.java').read_text()
def block(s,n):
    start=s.index(n); end=s.index('{',start)+1; depth=1
    while depth:
        depth+=(s[end]=='{')-(s[end]=='}'); end+=1
    return s[start:end]
w=block(wheel,'private void buildTideList(')
assert w.count('new ScrollView(context)')==1
assert 'root.addView(scroll' not in w and 'setCustomView(root)' not in w
assert w.index('root.addView(apply') < w.index('scroll.addView(root') < w.index('setCustomView(scroll)')
assert 'row.setMaxLines(Integer.MAX_VALUE)' in w and 'setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP))' in w
assert 'row.setChecked(checked)' in wheel and 'if (selectedIndex == option) return;' in w
assert w.index('setOnDismissListener((android.content.DialogInterface.OnDismissListener)') < w.index('listener.onSelected(index, value)') < w.index('dismiss();')
assert 'if (applied[0] || isDismissed() || !selectionAllowed.getAsBoolean()\n                    || selectedIndex < 0 || selectedIndex >= items.size()) return;' in w
assert 'selectionAllowed = () -> true' in wheel  # legacy picker remains usable; owned UI guards stale actions
assert 'options.getTop() + selected.getTop()' in w
assert 'plot = null;' in eq and 'new LinearGradient' in eq
assert 'stableGainHeight(gainLabelWidth)' in eq and 'matchesCurve(curve)' in player
assert 'removeCallbacks(dispatchReload)' in eq and 'pendingReload = null;' in eq
assert 'if (minutes < 1 || minutes > 10080)' in player
assert 'timerDialog.setDismissDialogByButtons(false)' in player
assert block(player,'private boolean startSleepTimer(').count('YumiPlayerController.startSleepTimer(minutes)')==1
r=block(favorites,'private void whenReordered(')
assert r.index('YumiMusicLibrary.saveOrder') < r.index('tracks.clear()')
assert 'if (current == null || !seen.add(documentId(current)))' in r
assert 'if (ordered.size() != tracks.size())' in r
assert 'if (!ownerCurrent())' in block(favorites,'private void reload(')
assert 'getActiveYumiFavoritesPlaylist(currentAccount, owner)' in block(favorites,'private void reload(')
assert 'documentId(playing) == documentId(track)' in block(favorites,'private PlaybackAction playbackAction(')
assert 'row.object2 = action;' in block(favorites,'protected void fillItems(')
assert 'if (item.object2 != action) { refresh(); return; }' in block(favorites,'protected void onClick(')
assert 'MessageObject current = currentFavorite(track)' in block(favorites,'protected boolean onLongClick(')

fixture=r'''
import java.util.*;
class MusicT10 {
 static int checks;
 static void check(boolean ok,String why){ checks++; if(!ok) throw new AssertionError(why); }
 WHEEL
 FIT
 static class Curve {
  int min=-1000,max=1000, edits; int[] frequency={100,500},gain={0,0}; boolean accept=true;
  boolean adjust(int i,int v){edits++;if(!accept)return false;gain[i]=v;return true;}
 }
 Curve curve=new Curve();
 boolean curveValid=true, tideSettings=true;
 int selected=-1,band=0, reloads;
 class SeekBar {int progress;boolean enabled=true;String desc; void setProgress(int i){progress=i;} void setEnabled(boolean b){enabled=b;} void setContentDescription(String s){desc=s;}}
 static class Label {String value="0.0";String getText(){return value;}void setText(String s){value=s;}}
 static class Plot {void invalidate(){}}
 Plot plot=null;
 SeekBar seek=new SeekBar();
 Label gain=new Label(),frequency=new Label();
 Runnable reload=()->{};
 String db(int i){return String.valueOf(i);}
 List<String> history=new ArrayList<>();
 void recordGainChange(int band,int before,int after){if(before!=after)history.add(before+":"+after);}
 void scheduleReload(Runnable r){reloads++;}
 MATCH
 class Listener {
  private boolean changed,tracking; private int originalGain;
  START
  STOP
  PROGRESS
 }
 static class MessageObject {
  int currentAccount;Doc doc;
  MessageObject(int a,long d){currentAccount=a;doc=new Doc(d);}
  Doc getDocument(){return doc;}
 }
 static class Doc {long id;Doc(long d){id=d;}}
 static class UserConfig {
  static int MAX_ACCOUNT_COUNT=4,selectedAccount=1; static long currentOwner=42;
  static UserConfig getInstance(int i){return new UserConfig();}
  long getClientUserId(){return currentOwner;}
 }
 int currentAccount=1; long owner=42;
 ArrayList<MessageObject> tracks=new ArrayList<>();
 FAVORITES
 public static void main(String[] args){
  // Model a very short viewport and two wrapped 2x option labels.
  int viewport=tideViewportBound(560,320,175),title=76,option=112,apply=64;
  int content=title+option*2+apply;
  check(viewport==175,"short parent bound");
  check(content-(content-viewport)==viewport,"footer can scroll fully inside viewport");
  check(title+option*2 <= content-apply,"all choices precede footer");
  check(tideViewportBound(560,800,-1)==560,"normal window max");
  check(tideViewportBound(560,160,-1)==120,"small display cap");
  check(tideViewportBound(560,800,0)==0,"zero parent");
  for(int d=1;d<=1600;d+=17)for(int parent=0;parent<900;parent+=19){
   int b=tideViewportBound(560,d,parent);
   check(b>=0 && b<=560 && b<=parent,"bounded viewport");
  }
  check(!fitsTideBand(320,90,90,8,112,2f),"2x font stacks");
  check(fitsTideBand(320,60,70,8,112,1f),"normal font horizontal");
  MusicT10 m=new MusicT10();Listener l=m.new Listener();
  l.onProgressChanged(m.seek,1000,true);check(m.curve.edits==0,"no-op slider skipped");
  l.onProgressChanged(m.seek,1300,false);check(m.curve.edits==0,"programmatic ignored");
  l.onProgressChanged(m.seek,1100,true);
  check(m.curve.gain[0]==100&&m.history.equals(List.of("0:100"))&&m.reloads==1,"keyboard commit");
  l.onStartTrackingTouch(m.seek);l.onProgressChanged(m.seek,1200,true);l.onProgressChanged(m.seek,1300,true);
  check(m.history.size()==1,"drag history deferred");
  l.onStopTrackingTouch(m.seek);check(m.history.equals(List.of("0:100","100:300"))&&m.reloads==2,"one drag history");
  Curve same=new Curve();same.gain[0]=300;check(m.matchesCurve(same),"same real curve retains focus");
  same.gain[1]=5;check(!m.matchesCurve(same),"changed curve invalidates");
  m.curve.accept=false;l.onProgressChanged(m.seek,1500,true);
  check(m.curve.gain[0]==300 && m.seek.progress==1300&&!m.seek.enabled&&!m.curveValid,"failed hardware restored");
  check(m.history.size()==2&&!m.matchesCurve(m.curve),"failed gain not persisted/history");
  MessageObject a=new MessageObject(1,10), b=new MessageObject(1,20);m.tracks.add(a);m.tracks.add(b);
  check(m.currentFavorite(new MessageObject(1,10))==a,"fresh same document identity");
  check(m.currentFavorite(new MessageObject(2,10))==null,"cross account rejected");
  check(m.currentFavorite(new MessageObject(1,30))==null,"removed favorite rejected");
  UserConfig.currentOwner=43;check(m.currentFavorite(a)==null,"slot reuse rejected");
  UserConfig.currentOwner=42;UserConfig.selectedAccount=2;check(m.currentFavorite(a)==null,"account switch rejected");
  System.out.println("PASS "+checks+" extracted UI decision assertions (synthetic; device not tested)");
 }
}
'''
replace={
 'WHEEL':block(wheel,'static int tideViewportBound('), 'FIT':block(eq,'static boolean fitsTideBand('),
 'MATCH':block(eq,'boolean matchesCurve('), 'START':block(eq,'public void onStartTrackingTouch('),
 'STOP':block(eq,'public void onStopTrackingTouch('), 'PROGRESS':block(eq,'public void onProgressChanged('),
 'FAVORITES':'\n'.join(block(favorites,n) for n in ['private long documentId(','private MessageObject currentFavorite(','private boolean ownerCurrent(']),
}
for key,value in replace.items(): fixture=fixture.replace('\n '+key+'\n','\n '+value+'\n').replace('\n  '+key+'\n','\n  '+value+'\n')
jdk=Path(os.environ.get("JAVA_HOME",str(ROOT.parent/'T8-QA/jdk')))
java=str(jdk/'bin/java') if (jdk/'bin/java').exists() else shutil.which('java')
with tempfile.TemporaryDirectory(prefix='music-t10-') as td:
    folder=Path(td); (folder/'android/text').mkdir(parents=True)
    (folder/'android/text/TextUtils.java').write_text('package android.text; public class TextUtils {public static boolean equals(CharSequence a,CharSequence b){return java.util.Objects.equals(a,b);}}')
    (folder/'MusicT10.java').write_text(fixture)
    subprocess.run([java,'-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',td,str(folder/'MusicT10.java'),str(folder/'android/text/TextUtils.java')],check=True)
    subprocess.run([java,'-cp',td,'MusicT10'],check=True)
