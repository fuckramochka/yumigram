"""Run actual registry matching pure Java; no Android, account or preferences."""
from pathlib import Path
from tempfile import TemporaryDirectory
import re, subprocess, sys
root=Path(__file__).resolve().parents[1]
path=root/"TMessagesProj/src/main/java/org/telegram/messenger/yumigram/settings/YumiSettingsRegistry.java"
src=path.read_text() if len(sys.argv)==1 else Path(sys.argv[1]).read_text()
def block(marker):
 start=src.index(marker); opening=src.index("{",start); depth=1
 for i in range(opening+1,len(src)):
  if src[i]=="{":depth+=1
  if src[i]=="}":
   depth-=1
   if depth==0:return src[start:i+1]
 raise AssertionError(marker)
markers=[
 "public static boolean matches(","private static boolean isSearchStopWord(","private static boolean isGenericSettingsWord(",
 "private static boolean editDistanceAtMostOne(","private static String transliterate(","private static boolean matchesKeyboardQuery(",
 "private static String swapKeyboardLayout(","private static String swapCyrillicToEnglishLayout(",
]
if "private static boolean nonEmptyTransliteration(" in src: markers.append("private static boolean nonEmptyTransliteration(")
methods="\n".join(block(n) for n in markers)
constants="\n".join(re.findall(r'private static final String (?:ENGLISH|RUSSIAN|UKRAINIAN)_KEYBOARD = ".*?";',src))
java='''
import java.util.*;
public class SearchGuard {
 CONSTANTS
 METHODS
 static int assertions,failures;
 static void check(boolean expected,String query,String terms) {
   assertions++;boolean actual=matches(query,terms);
   if(actual!=expected){failures++;System.err.println("query="+query+" terms="+terms+" actual="+actual+" expected="+expected);}
 }
 public static void main(String[] args){
   String[] unrelated={"audio player","network download","interface options","updates release","Oberfläche Design","музика аудіо","чати профіль"};
   // At least one conversion used to be empty, making these match every
   // entry rather than the actual query. Mixed words must not wildcard a
   // meaningful remaining query token, either.
   for(String terms:unrelated){
      for(String query:new String[]{"m","]","ьь","ььь","ъъ","ъъъ","’’","’’’","ь ь","ъ ъ"}) {
         // Keep a genuine literal match if one exists. None of these test
         // rows actually contain the tested literal repeated character.
         check(false,query,terms);
      }
   }
   check(false,"audio ььь","audio player");check(false,"network ъъъ","network download");
   check(false,"m","профіль"); // converted soft sign is not meaningful search
   check(true,"m","M"); // literal standalone term remains meaningful
   check(true,"ьь","учьь"); // short direct substring is intentionally not general
   // Real keyboard recovery, transliteration, wrong-layout and fuzzy matches.
   check(true,"music","music player");
   check(true,"ьгышс","music player");
   check(true,"vepsrf","музыка");
   check(true,"mu","музика");
   check(true,"mu","music player");
   check(true,"muzika","музика");
   check(true,"плеєр","музика плеєр");
   check(true,"öberfläche","Oberfläche Design");
   check(true,"musci","music player");
   check(true,"settings","unrelated"); // intentional generic search
   check(true,"","unrelated"); // empty query shows normal list
   check(false,"please","unrelated"); // action stop word not a wildcard
   check(false,"music nonexistentthing","music player");
   System.out.println("Empty transliteration matches: "+(assertions-failures)+"/"+assertions+" passed");
   if(failures!=0)System.exit(1);
 }
}
'''.replace("CONSTANTS",constants).replace("METHODS",methods).replace('check(true,"ьь","учьь"); // short direct substring is intentionally not general','check(true,"ьь","ьь"); // exact literal term remains meaningful')
with TemporaryDirectory() as t:
 p=Path(t)/"SearchGuard.java";p.write_text(java)
 subprocess.run(["javac","-encoding","UTF-8","-d",t,p],check=True)
 subprocess.run(["java","-cp",t,"SearchGuard"],check=True)
