#!/usr/bin/env python3
"""Execute exact locale selection/catalog methods with synthetic Android/MTProto boundaries.

The test compiles the production pure policy and method bodies from LocaleController.
It deliberately makes no live request or Android/device-runtime claim.
"""
from pathlib import Path
import re
import subprocess
import tempfile
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[2]
MAIN = ROOT / "TMessagesProj/src/main/java/org/telegram/messenger"
locale = (MAIN / "LocaleController.java").read_text()
policy = MAIN / "yumigram/util/YumiLanguagePolicy.java"


def method(signature):
    start = locale.index(signature)
    opening = locale.index("{", start)
    depth = 1
    pos = opening + 1
    while depth:
        depth += (locale[pos] == "{") - (locale[pos] == "}")
        pos += 1
    return locale[start:pos]


assert "USE_OFFICIAL_CLOUD_STRINGS = true;" in policy.read_text()
apply = method("public int applyLanguage(final LocaleInfo localeInfo,")
apply_short = method("public int applyLanguage(LocaleInfo localeInfo,")
bundled = method("private boolean canApplyBundledLanguage(")
catalog = method("public void loadRemoteLanguages(final int currentAccount, boolean applyCurrent)")
config_change = method("public void onDeviceConfigurationChange(Configuration newConfig)")
locale_string = method("private String getLocaleString(Locale locale)")
lookup = method("public LocaleInfo getLanguageFromDict(String key)")
save = method("private void saveRemoteLocaleStrings(LocaleInfo localeInfo,")
remote = method("private int applyRemoteLanguage(LocaleInfo localeInfo,")
assert "languageOverride =" not in save and 'putString("language"' not in save
assert save.count("currentLocaleInfo == localeInfo") >= 3
assert "if (localeInfo != null && currentLocaleInfo == localeInfo)" in save
assert "YumiLanguagePolicy.officialOverlay(valuesToSet, localeInfo.isRemote())" in save
assert "YumiLanguagePolicy.officialOverlay(localeValues, localeInfo.isRemote())" in apply
assert "applyLanguage(currentLocaleInfo, languageOverride != null, false, currentAccount)" in catalog
assert "AndroidUtilities.runOnUIThread(() -> loadingRemoteLanguages = false)" in catalog
assert "if (YumiLanguagePolicy.USE_OFFICIAL_CLOUD_STRINGS)" in method("private String getStringV2(")
assert "YumiLanguagePolicy.USE_OFFICIAL_CLOUD_STRINGS ?" in method("public static String formatPluralStringComma(String key, int plural, char symbol, Object... args)")
# Execute the actual guarded global language assignment without making remote calls.
guard = re.search(r"if \(currentLocaleInfo == localeInfo\)\s*\{\s*ConnectionsManager\.setLangCode\(localeInfo\.getLangCode\(\)\);\s*\}", remote).group(0)
assert remote.count("ConnectionsManager.setLangCode(") == 1
brand = {x.get("name"): x.text for x in ElementTree.parse(ROOT / "TMessagesProj/src/main/res/values-de/strings.xml").getroot() if x.get("name") in {"AppName", "AppNameBeta"}}
assert brand == {"AppName": "Yumigram", "AppNameBeta": "Yumigram Beta"}

HARNESS = r'''
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import android.content.res.Configuration;
import org.telegram.messenger.yumigram.util.YumiLanguagePolicy;

public class LanguageHarness {
    static int checks;
    static void check(boolean condition, String what) { checks++; if (!condition) throw new AssertionError(what); }
    static class BuildVars { static boolean LOGS_ENABLED = false; }
    static class DateFormat { static boolean is24HourFormat(Context ctx){return true;} }
    static class UserConfig { static int selectedAccount; }
    static class TextUtils { static boolean isEmpty(String s) { return s == null || s.isEmpty(); } }
    static class LocalizationUtils { static String getLocalizationAsset(Locale l) { return "localization_" + l.getLanguage() + ".bin"; } }
    static class Assets {
        final Set<String> missing = new HashSet<>();
        InputStream open(String a) throws IOException {
            if (missing.contains(a)) throw new IOException("synthetic missing asset");
            return new ByteArrayInputStream(new byte[]{1});
        }
    }
    static class Resources {
        Locale locale;
        void updateConfiguration(android.content.res.Configuration c, Object metrics) { locale = c.locale; }
        Object getDisplayMetrics() { return null; }
    }
    static class Context {
        Assets assets = new Assets(); Resources resources = new Resources();
        Assets getAssets() { return assets; } Resources getResources() { return resources; }
    }
    static class ApplicationLoader { static Context applicationContext = new Context(); }
    static class FileLog { static void d(String s) {} static void e(Exception e) { throw new AssertionError(e); } }
    static class NotificationCenter {
        static final int reloadInterface = 1, suggestedLangpack = 2;
        static final NotificationCenter self = new NotificationCenter();
        int reloads, suggestions;
        static NotificationCenter getGlobalInstance() { return self; }
        void postNotificationName(int which) { if (which == reloadInterface) reloads++; else if (which == suggestedLangpack) suggestions++; }
    }
    static class RestrictedLanguagesSelectActivity { static void invalidateRestrictedLanguages() {} }
    static class SharedPreferences {
        final HashMap<String,String> saved = new HashMap<>();
        class Editor { Editor putString(String k, String v) { saved.put(k,v); return this; } boolean commit(){ return true; } }
        Editor edit() { return new Editor(); }
    }
    static class MessagesController { static SharedPreferences settings = new SharedPreferences(); static SharedPreferences getGlobalMainSettings(){return settings;} }
    static class MediaDataController { static MediaDataController getInstance(int i){return new MediaDataController();} void loadAttachMenuBots(boolean a,boolean b){} }
    static class AndroidUtilities {
        static final ArrayDeque<Runnable> queue = new ArrayDeque<>();
        static void runOnUIThread(Runnable r) { queue.add(r); }
        static void drain() { while (!queue.isEmpty()) queue.remove().run(); }
    }
    static class ConnectionsManager {
        static final int RequestFlagWithoutLogin = 1;
        static final ConnectionsManager self = new ConnectionsManager();
        static String language, systemLanguage;
        static void setSystemLangCode(String code) { systemLanguage=code; }
        static int catalogRequests;
        static BiConsumer<Object,Object> callback;
        static void setLangCode(String code) { language = code; }
        static ConnectionsManager getInstance(int account) { return self; }
        int sendRequest(Object req, BiConsumer<Object,Object> cb, int flags) { catalogRequests++; callback = cb; return catalogRequests; }
        static void completeCatalog(Object result) { var cb = callback; callback = null; cb.accept(result, null); AndroidUtilities.drain(); }
    }
    static class TLRPC {
        static class TL_langpack_getLanguages {}
        static class TL_langPackLanguage {
            String name, native_name, lang_code, base_lang_code, plural_code; boolean rtl;
            TL_langPackLanguage(String code) { name=code; native_name=code; lang_code=code; plural_code=code; }
        }
    }
    static class Vector { final ArrayList<Object> objects = new ArrayList<>(); Vector(String code) {objects.add(new TLRPC.TL_langPackLanguage(code));} }
    static class LocaleInfo {
        String name, nameEnglish, shortName, pathToFile, pluralLangCode, baseLangCode;
        int serverIndex = Integer.MAX_VALUE; boolean isRtl, builtIn;
        File file, base;
        boolean isBuiltIn(){return builtIn;}
        boolean isRemote(){return "remote".equals(pathToFile);}
        boolean isUnofficial(){return "unofficial".equals(pathToFile);}
        boolean isLocal(){return pathToFile != null && !isRemote() && !isUnofficial();}
        boolean hasBaseLang(){return isUnofficial() && !TextUtils.isEmpty(baseLangCode) && !baseLangCode.equals(shortName);}
        String getKey(){return isLocal()?"local_"+shortName:isUnofficial()?"unofficial_"+shortName:shortName;}
        String getLangCode(){return shortName;}
        File getPathToFile(){ if (pathToFile == null) return null; if (file == null) file = new File(temp,"absent_"+getKey()); return file; }
        File getPathToBaseFile(){return base;}
    }
    static class Localization {
        final HashMap<String,String> map;
        static final Localization EMPTY = new Localization(new HashMap<>());
        Localization(HashMap<String,String> map){this.map = map;}
        static class Builder { HashMap<String,String> map; Builder addLocalization(HashMap<String,String> m){map = new HashMap<>(m);return this;} Localization build(){return new Localization(map);} }
    }
    static class PluralRules_None {}
    static File temp;
    LocaleInfo currentLocaleInfo; Locale currentLocale, systemDefaultLocale; Object currentPluralRules;
    String currentSystemLocale; boolean is24HourFormat;
    String getSystemLocaleStringIso639() {return systemDefaultLocale.toLanguageTag();}
    void checkLocalizationInternal() {}
    String languageOverride; boolean reloadLastFile, changingConfiguration, loadingRemoteLanguages;
    int localizationExternalSize;
    Localization localizationExternal = Localization.EMPTY;
    final HashMap<String,Object> allRules = new HashMap<>();
    final HashMap<String,LocaleInfo> languagesDict = new HashMap<>(), remoteLanguagesDict = new HashMap<>();
    final ArrayList<LocaleInfo> languages = new ArrayList<>(), remoteLanguages = new ArrayList<>(), unofficialLanguages = new ArrayList<>();
    final HashMap<File, HashMap<String,String>> cached = new HashMap<>();
    final ArrayList<Runnable> remoteCallbacks = new ArrayList<>();
    final ArrayList<LocaleInfo> remoteOwners = new ArrayList<>();
    final ArrayList<Integer> remoteAccounts = new ArrayList<>();
    /* production dictionary lookup is extracted below */
    void saveOtherLanguages(){}
    boolean hasMalformedCopy(File file){return false;}
    boolean shouldReinstallLangpack(String name){return false;}
    void reloadCurrentRemoteLocale(int account,String code,boolean force,Runnable done){}
    int calculateTranslatedCount(HashMap<String,String> map){return map.size();}
    HashMap<String,String> getLocaleFileStrings(File file){return new HashMap<>(cached.getOrDefault(file,new HashMap<>()));}
    void recreateFormatters(){}
    int applyRemoteLanguage(LocaleInfo info,String code,boolean force,int account,Runnable done){remoteOwners.add(info);remoteAccounts.add(account);remoteCallbacks.add(done);return 42;}
    LocaleInfo add(String code,boolean builtIn,String path) {
        LocaleInfo i = new LocaleInfo(); i.shortName = i.pluralLangCode = code; i.builtIn=builtIn; i.pathToFile=path; languages.add(i);languagesDict.put(i.getKey(),i); allRules.put(code,new Object());return i;
    }
    void nativeLanguageGuard(LocaleInfo localeInfo) { /*GUARD*/ }
    void deviceLocale(Locale locale) { Configuration c=new Configuration(); c.locale=locale; onDeviceConfigurationChange(c); }
    /*METHODS*/
    static LanguageHarness fresh() {
        YumiLanguagePolicy.USE_OFFICIAL_CLOUD_STRINGS=true; NotificationCenter.self.reloads=0; NotificationCenter.self.suggestions=0;
        AndroidUtilities.queue.clear(); ApplicationLoader.applicationContext=new Context(); MessagesController.settings=new SharedPreferences();
        ConnectionsManager.language=null; ConnectionsManager.systemLanguage=null; UserConfig.selectedAccount=0; ConnectionsManager.catalogRequests=0; ConnectionsManager.callback=null;
        return new LanguageHarness();
    }
    static void testDeviceChanges() throws Exception {
        LanguageHarness h=fresh();
        LocaleInfo uk=h.add("uk",true,"remote"), de=h.add("de",true,"remote"), en=h.add("en",true,null);
        uk.file=Files.createTempFile(temp.toPath(),"uk","xml").toFile();
        de.file=Files.createTempFile(temp.toPath(),"de","xml").toFile();
        h.cached.put(uk.file,new HashMap<>(Map.of("Chats","UK-cloud")));
        h.cached.put(de.file,new HashMap<>(Map.of("Chats","DE-cloud")));
        h.applyLanguage(uk,false,false,false,false,0,null);h.currentSystemLocale="uk-UA";
        check(h.localizationExternal.map.get("Chats").equals("UK-cloud"),"system UK baseline");
        UserConfig.selectedAccount=2;h.deviceLocale(Locale.forLanguageTag("de-DE"));
        check(h.currentLocaleInfo==de,"system language change retires stale UK descriptor");
        check(h.localizationExternal.map.equals(Map.of("Chats","DE-cloud")),"change switches official overlay");
        check(h.currentPluralRules==h.allRules.get("de"),"current plural family switched");
        check("de".equals(ConnectionsManager.language),"MTProto app language switched");
        check("de-DE".equals(ConnectionsManager.systemLanguage),"system locale code switched");
        h.nativeLanguageGuard(uk);check("de".equals(ConnectionsManager.language),"late UK request cannot restore app language");
        check(h.languageOverride==null && MessagesController.settings.saved.isEmpty(),"system language change does not create explicit preference");
        check(h.remoteOwners.isEmpty(),"cached locale does not redownload");
        int reloads=NotificationCenter.self.reloads;
        h.deviceLocale(Locale.forLanguageTag("de-AT"));
        check(h.currentLocaleInfo==de && h.localizationExternal.map.equals(Map.of("Chats","DE-cloud")),"region-only same locale retains cloud map");
        check(NotificationCenter.self.reloads==reloads,"region-only config avoids full reload");
        h.deviceLocale(Locale.forLanguageTag("en-US"));
        check(h.currentLocaleInfo==en && h.localizationExternal.map.isEmpty(),"switch to bundled en clears former cloud overlay");
        check("en".equals(ConnectionsManager.language),"bundled MTProto language switched");
        h.deviceLocale(Locale.forLanguageTag("zz-ZZ"));
        check(h.currentLocaleInfo==en && h.localizationExternal.map.isEmpty(),"unlisted language keeps known fallback pack");
        h=fresh();uk=h.add("uk",true,"remote");de=h.add("de",true,"remote");
        uk.file=Files.createTempFile(temp.toPath(),"u2","xml").toFile();
        h.cached.put(uk.file,new HashMap<>(Map.of("Chats","UK-cloud")));
        h.applyLanguage(uk,false,false,false,false,0,null);
        UserConfig.selectedAccount=3;h.deviceLocale(Locale.GERMAN);
        check(h.currentLocaleInfo==de && h.localizationExternal.map.isEmpty(),"cold system DE switch cannot show prior UK overlay");
        check(h.remoteOwners.size()==1 && h.remoteOwners.get(0)==de && h.remoteCallbacks.get(0)==null,"cold system DE fetches new pack without blocking");
        check(h.remoteAccounts.equals(List.of(3)),"new cloud fetch uses currently selected account");
        check(h.languageOverride==null && MessagesController.settings.saved.isEmpty(),"cold switch stays system-selected");
        h=fresh();uk=h.add("uk",true,"remote");de=h.add("de",true,"remote");
        uk.file=Files.createTempFile(temp.toPath(),"u3","xml").toFile();h.cached.put(uk.file,new HashMap<>(Map.of("Chats","UK-cloud")));
        h.applyLanguage(uk,true,false,false,false,0,null);h.deviceLocale(Locale.GERMAN);
        check(h.currentLocaleInfo==uk && h.localizationExternal.map.equals(Map.of("Chats","UK-cloud")),"explicit override preserved");
        check("uk".equals(MessagesController.settings.saved.get("language")),"explicit preference preserved");
    }
    static void test() throws Exception {
        for (String code : new String[]{"en","uk","ru","de"}) {
            // Cold, offline, built-in descriptor: selection does not wait for catalog.
            LanguageHarness h=fresh(); LocaleInfo l=h.add(code,true,null); int[] done={0};
            check(h.applyLanguage(l,true,false,false,true,0,()->done[0]++)==0,"offline token "+code);
            check(done[0]==1 && NotificationCenter.self.reloads==1,"offline completion "+code);
            check(h.currentLocaleInfo==l && code.equals(h.currentLocale.getLanguage()),"offline selected locale "+code);
            check(code.equals(MessagesController.settings.saved.get("language")) && h.remoteOwners.isEmpty(),"offline preference "+code);
            // Cold built-in official pack: immediate selection and a separate, nonblocking fetch.
            h=fresh(); l=h.add(code,true,"remote"); done[0]=0;
            check(h.applyLanguage(l,true,false,false,true,0,()->done[0]++)==0,"cold remote token "+code);
            check(h.remoteOwners.size()==1 && h.remoteOwners.get(0)==l && h.remoteCallbacks.get(0)==null,"background fetch "+code);
            check(done[0]==1 && NotificationCenter.self.reloads==1 && h.currentLocaleInfo==l,"cold immediate "+code);
            // Cached official strings are used for all core keys; app-owned names are removed before hashing.
            h=fresh(); l=h.add(code,true,"remote"); l.file=Files.createTempFile(temp.toPath(),code,".xml").toFile();
            var values = new HashMap<String,String>(); values.put("ChatSettings","Core-"+code);values.put("YumiTitle","cloud");values.put("YuMiCount_one","cloud plural");values.put("YumigramBadge","cloud badge");values.put("AppName","Telegram");values.put("AppNameBeta","Telegram Beta");
            h.cached.put(l.file,values); done[0]=0;
            check(h.applyLanguage(l,true,false,false,false,0,()->done[0]++)==0 && done[0]==1,"cached complete "+code);
            check(h.localizationExternal.map.equals(Map.of("ChatSettings","Core-"+code)),"cached core only "+code);
            check(values.size()==6 && h.localizationExternalSize==6,"cache retained "+code);
            YumiLanguagePolicy.USE_OFFICIAL_CLOUD_STRINGS=false; h.applyLanguage(l,true,false,false,true,0,null);
            check(h.localizationExternal==Localization.EMPTY && h.remoteOwners.isEmpty(),"bundled-only explicit opt out "+code);
        }
        LanguageHarness h=fresh(); LocaleInfo l=h.add("it",true,"remote"); int[] done={0};
        check(h.applyLanguage(l,true,false,false,true,1,()->done[0]++)==42,"unbundled token preserved");
        check(done[0]==0 && NotificationCenter.self.reloads==0 && h.remoteCallbacks.get(0)!=null,"unbundled waits");
        h.remoteCallbacks.get(0).run();check(done[0]==1,"unbundled callback");
        h=fresh();l=h.add("uk",true,"remote");ApplicationLoader.applicationContext.assets.missing.add("localization_uk.bin"); done[0]=0;
        check(h.applyLanguage(l,true,false,false,true,0,()->done[0]++)==42 && done[0]==0,"absent asset not falsely instant");
        h=fresh();l=h.add("uk",true,"remote");l.pluralLangCode="ru"; done[0]=0;
        check(h.applyLanguage(l,true,false,false,true,0,()->done[0]++)==42 && done[0]==0,"mismatched effective locale not falsely instant");
        h=fresh();l=h.add("uk",true,"unofficial");l.file=Files.createTempFile(temp.toPath(),"custom",".xml").toFile();var custom=new HashMap<String,String>();custom.put("YumiTitle","intentional custom");h.cached.put(l.file,custom);
        check(h.applyLanguage(l,true,false,false,false,0,null)==0 && h.localizationExternal.map.equals(custom),"unofficial override preserved");
        var original = new HashMap<String,String>();original.put("YumiTitle","Yumi"); original.put("Chats","Chats");
        check(YumiLanguagePolicy.officialOverlay(original,false)==original,"custom map untouched");
        check(YumiLanguagePolicy.officialOverlay(original,true).equals(Map.of("Chats","Chats")) && original.size()==2,"official copy-on-filter");
        var coreOnly=new HashMap<String,String>();coreOnly.put("Chats","Chats");check(YumiLanguagePolicy.officialOverlay(coreOnly,true)==coreOnly,"no needless copy");
        // User/system-selected, first catalog arrives after offline apply, no explicit override created.
        h=fresh(); l=h.add("uk",true,null);h.applyLanguage(l,false,false,false,false,0,null);
        check(h.languageOverride==null && MessagesController.settings.saved.isEmpty(),"system selection not stored");
        h.loadRemoteLanguages(2,false);check(h.loadingRemoteLanguages && ConnectionsManager.catalogRequests==1,"catalog started");
        ConnectionsManager.completeCatalog(null);check(!h.loadingRemoteLanguages,"failed catalog unwedged");
        h.loadRemoteLanguages(2,false);check(ConnectionsManager.catalogRequests==2,"catalog retry");
        ConnectionsManager.completeCatalog(new Vector("uk"));
        check(l.isRemote() && h.currentLocaleInfo==l && h.remoteOwners.size()==1,"first catalog refreshes current bundled selection");
        check(h.languageOverride==null && MessagesController.settings.saved.isEmpty(),"catalog preserves system default");
        // Explicit selection remains the same; stale language request cannot replace global MTProto locale.
        h=fresh();LocaleInfo old=h.add("ru",true,"remote"), current=h.add("de",true,"remote");h.applyLanguage(old,true,true,false,true,0,null);h.applyLanguage(current,true,false,false,true,0,null);
        h.nativeLanguageGuard(old);check("de".equals(ConnectionsManager.language),"stale remote native language rejected");
        h.nativeLanguageGuard(current);check("de".equals(ConnectionsManager.language),"active native language allowed");
        AndroidUtilities.drain();check(h.currentLocaleInfo==current && "de".equals(MessagesController.settings.saved.get("language")),"queued init cannot change selection");
        // Picker-open catalog refresh honors whichever user selection is current at response time.
        h=fresh();old=h.add("ru",true,null);current=h.add("de",true,null);h.applyLanguage(old,true,false,false,false,0,null);h.loadRemoteLanguages(0,false);h.applyLanguage(current,true,false,false,false,0,null);ConnectionsManager.completeCatalog(new Vector("ru"));
        check(h.currentLocaleInfo==current && h.remoteOwners.isEmpty(),"stale catalog doesn't fetch old selected locale");
        check("de".equals(h.languageOverride) && "de".equals(MessagesController.settings.saved.get("language")),"explicit selection preserved");
    }
    public static void main(String[] args) throws Exception { temp=new File(args[0]);test();testDeviceChanges();System.out.println("Yumi cloud language native-source host assertions: "+checks+" PASS"); }
}
'''

with tempfile.TemporaryDirectory() as work:
    temporary = Path(work)
    path = temporary / "LanguageHarness.java"
    config = temporary / "android/content/res/Configuration.java"
    config.parent.mkdir(parents=True)
    config.write_text("package android.content.res; public class Configuration { public java.util.Locale locale; }")
    path.write_text(HARNESS.replace("/*GUARD*/", guard).replace("/*METHODS*/", "\n".join((apply_short, bundled, apply, catalog, config_change, locale_string, lookup))))
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", work, str(policy), str(path), str(config)], check=True)
    subprocess.run(["java", "-cp", work, "LanguageHarness", work], check=True)
print("Exact locale-source contract and German branding checks PASS")
