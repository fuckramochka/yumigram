"""Replay the production backup preview's warning/Apply decision with fake local data."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess

p=Path(__file__).resolve().parents[1]/"TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java"
src=p.read_text()
start=src.index("    private android.app.Dialog showBackupPreview(")
src=src[start:]
anchor=("        final boolean spacesAccountMismatch =" if "        final boolean spacesAccountMismatch =" in src else "        if (backup.hasSpaces && !YumiSettingsRegistry.spaceOwnerMatchesCurrent(backup))")
i=src.index(anchor)
j=src.index('        if (changes.length() == 0)',i)
k=src.index('        return showSettingsDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), tideProvider())\n                .setTitle(getString(R.string.YumiBackupPreview)).setMessage(changes.toString())',j)
left=src[i:j]
# Unrelated preview providers are modeled as the incoming change count.
left=left.split('        if (backup.hasBadgeMotion')[0]
right=src[j:k].replace('org.telegram.ui.ActionBar.AlertDialog','AlertDialog').replace('return showDialog(', 'showDialog(').replace('.create());', '.create());\n      return;')
t='''
 public class CASE {
  static class R { static class string { static final int YumiBackupNoChanges=1,YumiBackupSpacesAccountMismatch=2,YumiBackupPreview=3,OK=4; } }
  static String getString(int k){return "label"+k;}
  static final Object TIDE_PROVIDER=new Object();
  static Object tideProvider(){return TIDE_PROVIDER;}
  static Object getParentActivity(){return null;}
  static class AlertDialog {static class Builder {String message; Builder(Object x){} Builder(Object x,Object provider){if(provider!=TIDE_PROVIDER)throw new AssertionError("wrong scoped provider");} Builder setTitle(String s){return this;} Builder setMessage(String s){message=s;return this;} Builder setPositiveButton(String s,Object x){return this;} String create(){return message;} }}
  static String shown; static boolean canApply;
  static void showDialog(String s){shown=s;}
  record Data(boolean hasSpaces,boolean owner) {}
  static class YumiSettingsRegistry { static boolean spaceOwnerMatchesCurrent(Data b){return b.owner();} }
  static void simulate(boolean hasSpaces,boolean owner,boolean change){
    var backup=new Data(hasSpaces,owner);
    var changes=new StringBuilder(change?"changed\\n":""); shown=null; canApply=false;
    EXTRACT
    canApply=true; shown=changes.toString();
  }
  static void check(boolean hasSpaces,boolean owner,boolean change){
    simulate(hasSpaces,owner,change);
    if(canApply!=change||shown.contains("label2")!=(hasSpaces&&!owner)) throw new AssertionError("apply="+canApply+" change="+change+" warning="+shown);
  }
  public static void main(String[] ignored) {
    check(false,true,false);check(true,true,false);check(true,false,false);check(true,false,true);check(true,true,true);
    System.out.println("PASS: five no-change, warning and apply combinations");
  }
 }
'''

with TemporaryDirectory() as temp:
    fixture=Path(temp)/"BackupPreviewTest.java"
    fixture.write_text(t.replace("CASE","BackupPreviewTest")
                       .replace("EXTRACT",(left+right).replace("backup.hasSpaces ","backup.hasSpaces() ")))
    subprocess.run(["javac","-d",temp,fixture],check=True)
    subprocess.run(["java","-cp",temp,"BackupPreviewTest"],check=True)
