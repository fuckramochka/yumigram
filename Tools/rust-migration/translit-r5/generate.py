import re,subprocess,json,sys
from pathlib import Path
repo=Path(sys.argv[1]).resolve()
baseline='c350160e9194215f36eabc895b7c34a916b4791c'
path='TMessagesProj/src/main/java/org/telegram/messenger/LocaleController.java'
src=subprocess.check_output(['git','show',baseline+':'+path],cwd=repo,text=True)
blob=subprocess.check_output(['git','rev-parse',baseline+':'+path],cwd=repo,text=True).strip()
assert blob=='559fa8e82e420869934a2668ac762b0916fa14f0',blob
actual=(repo/path).read_text()
print('Frozen T32 LocaleController blob',blob)
start=src.index('    public String getTranslitString(String src, boolean ru, boolean onlyEnglish)')
end=src.index('    abstract public static class PluralRules',start)
method=src[start:end]
legacy='''import java.util.*;
final class TranslitOracle {
 private HashMap<String, String> translitChars;
 private HashMap<String, String> ruTranslitChars;
'''+method+'}\n'
Path('TranslitOracle.java').write_text(legacy)
common=dict(re.findall(r'\btranslitChars\.put\("([^"\\]*)", "([^"\\]*)"\);',method))
ru=dict(re.findall(r'\bruTranslitChars\.put\("([^"\\]*)", "([^"\\]*)"\);',method))
assert len(common)==488 and len(ru)==33
multi={k:v for k,v in common.items() if len(k)!=1};assert multi=={'i\u0307':'i'}
def j(x):return json.dumps(x,ensure_ascii=False)
code='''/** Candidate: sparse immutable BMP table, exact UTF-16 behavior. */
final class TranslitFast {
    private static final String[][] COMMON = new String[256][];
    private static final String[][] RUSSIAN = new String[256][];
    private static void put(String[][] pages, char key, String value) {
        int page = key >>> 8;
        if (pages[page] == null) pages[page] = new String[256];
        pages[page][key & 255] = value;
    }
    static {
'''
for name,d in [('COMMON',common),('RUSSIAN',ru)]:
 for k,v in d.items():
  if len(k)==1:code+=f'        put({name}, (char)0x{ord(k):04x}, {j(v)});\n'
code+='''    }
    private static String lookup(char ch, boolean ru) {
        String[] page = COMMON[ch >>> 8];
        String found = page == null ? null : page[ch & 255];
        if (found == null && ru) {
            page = RUSSIAN[ch >>> 8];
            if (page != null) found = page[ch & 255];
        }
        return found;
    }
    private static String lookup(String ch, boolean ru) {
        if (ch.length() == 1) return lookup(ch.charAt(0), ru);
        return ch.equals("i\\u0307") ? "i" : null;
    }
    static String getTranslitString(String src, boolean ru, boolean onlyEnglish) {
        if (src == null) return null;
        if (!onlyEnglish) {
            StringBuilder out = null;
            int unchangedStart = 0;
            for (int i = 0; i < src.length(); i++) {
                String replacement = lookup(src.charAt(i), ru);
                if (replacement != null) {
                    if (out == null) out = new StringBuilder(src.length());
                    out.append(src, unchangedStart, i).append(replacement);
                    unchangedStart = i + 1;
                }
            }
            return out == null ? src : out.append(src, unchangedStart, src.length()).toString();
        }
'''
# Preserve the original onlyEnglish loop/body exactly; replace map lookup only.
loop=method[method.index('        StringBuilder dst'):]
loop=loop.replace('''            String tch = translitChars.get(ch);
            if (tch == null && ru) {
                tch = ruTranslitChars.get(ch);
            }''','            String tch = lookup(ch, ru);')
assert 'translitChars' not in loop and 'ruTranslitChars' not in loop
code+=loop+'}\n'
Path('TranslitFast.java').write_text(code)
rust='''// Test-only native candidate generated from exact Java BMP tables.
fn common(ch:u16)->Option<&'static[u16]>{match ch{\n'''
for k,v in common.items():
 if len(k)==1:rust+=f'0x{ord(k):04x}=>Some(&[{",".join(str(ord(c)) for c in v)}]),\n'
rust+='_=>None}}\nfn russian(ch:u16)->Option<&\'static[u16]>{match ch{\n'
for k,v in ru.items():rust+=f'0x{ord(k):04x}=>Some(&[{",".join(str(ord(c)) for c in v)}]),\n'
rust+='''_=>None}}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn test_translit(input:*const u16,n:usize,ru:u8,output:*mut u16,cap:usize)->isize{
 if n==0{return -2}
 if input.is_null()||output.is_null()||n>1_000_000||cap<n*3{return -1}
 let a=unsafe{std::slice::from_raw_parts(input,n)};
 let out=unsafe{std::slice::from_raw_parts_mut(output,cap)};
 let mut pos=0;let mut changed=false;
 for &ch in a {
  if let Some(t)=common(ch).or_else(||if ru!=0{russian(ch)}else{None}){
   out[pos..pos+t.len()].copy_from_slice(t);pos+=t.len();changed=true;
  }else{out[pos]=ch;pos+=1}
 }
 if changed{pos as isize}else{-2}
}
'''
Path('matcher.rs').write_text(rust)

# Extract exact current production methods, including the fixed key cache.
# The cached-only comparator removes only the new lazy builder branch.
a=actual.index('    private static final class TranslitKeyCache')
b=actual.index('    abstract public static class PluralRules',a)
body=actual[a:b]
assert all(x in body for x in ('translitChars.getClass() == HashMap.class','transliterateWithCachedKeys(src, ru)','new String(src)'))
cached=body.replace('        if (reuseKeys && !onlyEnglish) {\n            return transliterateWithCachedKeys(src, ru);\n        }\n','',1)
assert cached != body
for name,code in [('TranslitCached',cached),('TranslitMutable',body)]:
    Path(name+'.java').write_text('import java.util.*;\nfinal class '+name+' {\n private HashMap<String,String> translitChars;\n private HashMap<String,String> ruTranslitChars;\n'+code+'}\n')
