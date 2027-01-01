#!/usr/bin/env python3
"""Execute exact registry query ranking + route mappers in synthetic JVM. No preferences/device data."""
from pathlib import Path
import re,sys,json,subprocess,tempfile,xml.etree.ElementTree as E
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path.cwd()
base=root/'TMessagesProj/src/main/java/org/telegram'
s=(base/'messenger/yumigram/settings/YumiSettingsRegistry.java').read_text()
def block(src,needle):
 a=src.index(needle);i=src.index('{',a);level=1
 for j in range(i+1,len(src)):
  level+=(src[j]=='{')-(src[j]=='}')
  if not level:return src[a:j+1]
 raise AssertionError(needle)
methods='\n'.join(block(s,n) for n in ['public static List<Entry> search(','private static final class PreparedSearch','public static boolean matches(','private static boolean isSearchStopWord(','private static boolean isGenericSettingsWord(','private static boolean editDistanceAtMostOne(','private static String transliterate(','private static boolean nonEmptyTransliteration(','private static boolean matchesKeyboardQuery(','private static String swapKeyboardLayout(','private static String swapCyrillicToEnglishLayout('])
constants='\n'.join(re.findall(r'private static final String (?:ENGLISH|RUSSIAN|UKRAINIAN)_KEYBOARD = ".*?";',s))
entries=re.findall(r'add\(entries, R\.string\.(\w+), "([^"]+)", "([^"]+)", "([^"]+)", YumiConfig::',s)
assert len(entries)==20,len(entries)
def J(t):return json.dumps(t,ensure_ascii=False)
static='\n'.join('ENTRIES.add(new Entry(%d,%s,%s,%s));'%(i,J(k),J(sec),J(k.replace('_',' ')+' '+words)) for i,(title,k,sec,words) in enumerate(entries))
java='''import java.util.*;
class YumiLocale {static String[] labels;static String getString(int title){return labels[title];}}
class YumiSettingsRegistry {
 static class Entry{final int title;final String key,section,keywords;Entry(int t,String k,String s,String w){title=t;key=k;section=s;keywords=w;}}
 static final ArrayList<Entry> ENTRIES=new ArrayList<>();
 static{__ENTRIES__}
 __CONSTANTS__
 __METHODS__
}
class YumiUpdateManager {static String CURRENT_VERSION="";static Info getCachedUpdate(){return null;}static class Info{boolean isNewerThan(String s){return false;}}}
'''.replace('__ENTRIES__',static).replace('__CONSTANTS__',constants).replace('__METHODS__',methods)
routes={}
for name,sec in [('YumiAiSettingsActivity','ai'),('YumiPlayerSettingsActivity','player'),('YumiInterfaceSettingsActivity','interface'),('YumiUpdateActivity','updates')]:
 src=(base/'ui'/f'{name}.java').read_text()
 const='\n'.join(re.findall(r'private static final int ID_[A-Z0-9_]+\s*=\s*\d+;',src)).replace('private static','static')
 method=block(src,'static int searchItemIdForSetting(' if sec=='interface' else 'static int searchItemIdForQuery(').replace('org.telegram.messenger.yumigram.settings.','')
 java+='class '+name+'{\n'+const+'\n'+method+'\n}\n'
 for i,(title,key,section,words) in enumerate(entries):
  if sec!=section:continue
  m=re.search(r'UItem\.asCheck\((ID_\w+),\s*YumiLocale\.getString\(R\.string\.'+title+r'\)',src)
  assert m,(name,title)
  routes[key]=(name,m[1])
def res(locale):
 en={e.attrib.get('name'):''.join(e.itertext()) for e in E.parse(root/'TMessagesProj/src/main/res/values/strings.xml').getroot()}
 if locale!='values':
  en.update({e.attrib.get('name'):''.join(e.itertext()) for e in E.parse(root/'TMessagesProj/src/main/res'/locale/'strings.xml').getroot()})
 return [en[title] for title,*_ in entries]
hub=(base/'ui/YumiSettingsActivity.java').read_text()
exact_ai='YumiAiSettingsActivity.searchItemIdForQuery(targetKey.isEmpty() ? targetQuery : targetKey)' in hub
assert exact_ai or 'YumiAiSettingsActivity.searchItemIdForQuery(targetQuery)' in hub
cases=[]
for locale in ['values','values-uk','values-ru','values-de']:
 cases.append('YumiLocale.labels=new String[]{'+','.join(J(x) for x in res(locale))+'};')
 for title,key,section,words in entries:
  name,id=routes[key];query=key if section=='interface' or (section=='ai' and exact_ai) else key.replace('_',' ')
  method='searchItemIdForSetting' if section=='interface' else 'searchItemIdForQuery'
  cases.append('check('+J(locale)+','+J(key)+','+name+'.'+method+'('+J(query)+'),'+name+'.'+id+');')
java+='''public class RouteAudit{
 static int total,fail;static void check(String lang,String key,int actual,int expected){total++;if(actual!=expected){fail++;System.out.println("MISMATCH "+lang+" "+key+" expected "+expected+" actual "+actual);}}
 public static void main(String[]args){
 __CASES__
 System.out.println("Registry exact route checks "+(total-fail)+"/"+total+" match; "+fail+" mismatches");
 if(fail!=0)System.exit(1);
 }
}'''.replace('__CASES__','\n'.join(cases))
with tempfile.TemporaryDirectory() as tmp:
 f=Path(tmp)/'RouteAudit.java';f.write_text(java)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-d',tmp,str(f)],check=True)
 subprocess.run(['java','-cp',tmp,'RouteAudit'],check=True)
