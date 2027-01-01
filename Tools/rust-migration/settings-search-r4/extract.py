from pathlib import Path
import re, subprocess, json, sys, xml.etree.ElementTree as ET
repo=Path(sys.argv[1]).resolve()
BASELINE="c350160e9194215f36eabc895b7c34a916b4791c"
path="TMessagesProj/src/main/java/org/telegram/messenger/yumigram/settings/YumiSettingsRegistry.java"
def show(p,rev=BASELINE): return subprocess.check_output(["git","show",f"{rev}:{p}"],cwd=repo,text=True)
source=show(path)
blob=subprocess.check_output(["git","rev-parse",f"{BASELINE}:{path}"],cwd=repo,text=True).strip()
assert blob=="c197ee71e72914efcd6adf5f157c224c4b1a57b1", blob
candidate=(repo/path).read_text()

def j(x):return json.dumps(x,ensure_ascii=False)
rows=[]
for m in re.finditer(r'add\(entries, R\.string\.(\w+), "([^"]+)", "([^"]+)", "([^"]+)",',source):
    rows.append(m.groups())
assert len(rows)==20, len(rows)
assert rows==[m.groups() for m in re.finditer(r'add\(entries, R\.string\.(\w+), "([^"]+)", "([^"]+)", "([^"]+)",',candidate)], "registry fixtures changed; update oracle corpus explicitly"

locale_titles={}
for lang,folder in [('en','values'),('ru','values-ru'),('uk','values-uk'),('de','values-de')]:
    res=f"TMessagesProj/src/main/res/{folder}/strings.xml"
    content=(repo/res).read_text() if (repo/res).is_file() else show(res,"HEAD")
    tree=ET.fromstring(content)
    strings={x.attrib.get('name'):''.join(x.itertext()) for x in tree.findall('string')}
    locale_titles[lang] = [strings.get(r[0]) for r in rows]
assert all(x for x in locale_titles['en'])
for lang,titles in locale_titles.items():
    locale_titles[lang]=[t if t else locale_titles['en'][i] for i,t in enumerate(titles)]
print({lang:len(set(titles)) for lang,titles in locale_titles.items()})
k=source[source.index('    private static final String ENGLISH_KEYBOARD'):source.index('    private static final List<Entry> ENTRIES;')]
search=source[source.index('    public static List<Entry> search(String query)'):source.index('    public static Boolean getBoolean(String key)')]
helpers=source[source.index('    public static boolean matches(String query, String terms)'):source.rfind('}')]
content='''import java.util.*;
final class Oracle {
    static final class Entry {
        final int title;
        final String key, keywords;
        Entry(int title, String key, String keywords){this.title=title;this.key=key;this.keywords=keywords;}
    }
    static List<Entry> ENTRIES;
    static String[] titles;
    static final class YumiLocale {
        static String getString(int title){return titles[title];}
    }
    static int score(String q, Entry e){return searchScore(q,e);}
    static String tr(String x){return transliterate(x);}
    static String[] conv(String x){return new String[]{swapKeyboardLayout(x,RUSSIAN_KEYBOARD),swapKeyboardLayout(x,UKRAINIAN_KEYBOARD),swapCyrillicToEnglishLayout(x,RUSSIAN_KEYBOARD),swapCyrillicToEnglishLayout(x,UKRAINIAN_KEYBOARD)};}
    static boolean stop(String x){return isSearchStopWord(x);}
    static boolean generic(String x){return isGenericSettingsWord(x);}
    static boolean valid(String a,String b){return nonEmptyTransliteration(a,b);}
    static boolean edit(String a,String b){return editDistanceAtMostOne(a,b);}
'''
content += k+'\n'+search+'\n'+helpers+'}\n'
Path("Oracle.java").write_text(content)
f='import java.util.*;\nfinal class Fixtures {\n'
f+='static final String[] KEYS={'+','.join(j(r[1]) for r in rows)+'};\n'
f+='static final String[] ALIASES={'+','.join(j(r[1].replace('_',' ')+' '+r[3]) for r in rows)+'};\n'
f+='static final String[] LANGS={"en","ru","uk","de"};\n'
f+='static final String[][] TITLES={'+',\n'.join('{'+','.join(j(t) for t in locale_titles[lang])+'}' for lang in ['en','ru','uk','de'])+'};\n'
f+='static void use(int lang,int multiplier){\nOracle.ENTRIES=new ArrayList<>(); Oracle.titles=new String[KEYS.length*multiplier];\nfor(int i=0;i<Oracle.titles.length;i++){int base=i%KEYS.length;Oracle.titles[i]=TITLES[lang][base];Oracle.ENTRIES.add(new Oracle.Entry(i,KEYS[base],ALIASES[base]));}\n}\n}\n'
Path("Fixtures.java").write_text(f)
# Compile the actual production owner algorithm; only Entry type references
# are adapted to the frozen synthetic registry fixture.
actual_search=candidate[candidate.index("    public static List<Entry> search(String query)"):candidate.index("    public static Boolean getBoolean")]
actual_helpers=candidate[candidate.index("    public static boolean matches(String query, String terms)"):candidate.rfind("}")]
actual_constants=candidate[candidate.index("    private static final String ENGLISH_KEYBOARD"):candidate.index("    private static final List<Entry> ENTRIES;")]
adapted=re.sub(r"\bEntry\b","Oracle.Entry",actual_search)
Path("ExactCandidate.java").write_text("""import java.util.*;
final class ExactCandidate {
    static List<Oracle.Entry> ENTRIES;
    static final class YumiLocale {static String getString(int title){return Oracle.titles[title];}}
    static final class Checker {
        final PreparedSearch.Query query;
        Checker(String input){query=new PreparedSearch.Query(input);}
        boolean matches(String terms){return PreparedSearch.matches(query,terms);}
        int score(Oracle.Entry entry){return PreparedSearch.score(query,entry);}
    }
"""+actual_constants+adapted+actual_helpers+"}\n")
print("baseline",BASELINE,"blob",blob)
