#!/usr/bin/env python3
"""Retired Yumigram custom privacy routes, actual dock parser and search IDs; no device/account."""
from pathlib import Path
import os,re,subprocess,tempfile,sys,xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[2]
if len(sys.argv)>1: root=Path(sys.argv[1])
java=root/'TMessagesProj/src/main/java/org/telegram/ui'
def src(file):return (java/file).read_text()
def block(p,s):
    start=p.index(s)
    i=p.index('{',start)+1; depth=1
    while depth:
        depth+=(p[i]=='{')-(p[i]=='}');i+=1
    return p[start:i]
dock=src('YumiActionDock.java')
enum=block(dock,'private enum Module')
# R references carry only labels/icons; replace with synthetic integers.
enum=re.sub(r'R\.(string|drawable)\.[A-Za-z0-9_]+','0',enum)
if 'effectiveModules(String saved)' in dock:
    parser=block(dock,'private static ArrayList<Module> effectiveModules(String saved)')
else:
    # Original constructor code extracted, preserving its actual enum resolution.
    old=block(dock,'YumiActionDock(MainTabsActivity host)')
    a=old.index('for (String key : preferences.getString')
    b=old.index('if (modules.isEmpty())',a)
    end=old.index(';',b)+1
    body=old[a:end].replace('preferences.getString("order", "")','saved').replace('modules','result')
    parser='private static ArrayList<Module> effectiveModules(String saved) {ArrayList<Module> result=new ArrayList<>(); '+body+' return result;}'
harness=r'''
import java.util.*;
class Check{
 ENUM
 PARSER
 static void eq(List<Module> a,List<String>b,String s){
   ArrayList<String> actual=new ArrayList<>();for(Module m:a)actual.add(m.name());
   if(!actual.equals(b))throw new AssertionError(s+" "+actual+" want "+b);
 }
 public static void main(String[] args){
   List<String> defaults=Arrays.asList("AI","SAVED","SEARCH","MUSIC","COMPOSE","UPDATES","SETTINGS");
   eq(effectiveModules("PRIVACY"),defaults,"retired-only fallback");
   eq(effectiveModules(""),defaults,"empty fallback");
   eq(effectiveModules("PRIVACY,PRIVATE_OBSOLETE"),defaults,"unknown-only fallback");
   int cases=3;
   for(int mask=0;mask<128;mask++) for(boolean reverse:new boolean[]{false,true}){
     ArrayList<String> expected=new ArrayList<>();
     for(int j=0;j<7;j++)if((mask&(1<<j))!=0)expected.add(defaults.get(j));
     if(reverse)Collections.reverse(expected);
     ArrayList<String> value=new ArrayList<>();value.add("PRIVACY");
     for(String k:expected){value.add(k);value.add("PRIVACY");value.add(k);value.add("REMOVED_UNKNOWN");}
     eq(effectiveModules(String.join(",",value)),expected.isEmpty()?defaults:expected,"retain order, dedupe, skip retired");
     cases++;
   }
   System.out.println("PASS: "+cases+" actual dock parser cases");
 }
}
'''.replace('ENUM',enum).replace('PARSER',parser)
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'Check.java';f.write_text(harness)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
    subprocess.run(['java','-cp',d,'Check'],check=True)
assert 'case PRIVACY:' not in dock and 'Module.PRIVACY' not in dock
assert 'modules.addAll(effectiveModules(preferences.getString("order", "")))' in dock
assert 'join(",", effectiveModules(saved))' in dock
assert 'join(",", effectiveModules(oldOrder))' in dock
assert 'for (Module module : effectiveModules(value))' in dock
hub=block(src('HomeComposition.java'),'View createHub(Context context, Runnable open)')
assert 'setOnClickListener(v -> open.run())' in hub and 'setOnLongClickListener' not in hub and 'setLongClickable(true)' not in hub
assert 'composition.createHub(context, this::showYumiActions);' in src('MainTabsActivity.java')
ai=src('YumiAiCopilotActivity.java')
settings=block(ai,'public void onOpenSettings(String section)')
assert 'YumiGhostSettingsActivity' not in ai and 'YumiGhostController' not in ai
assert 'new PrivacySettingsActivity()' in settings and 'new ArchiveSettingsActivity()' in settings
assert settings.index('YumiSettingsNoResults')<settings.index('YumiAiOpenSettings')
read=block(ai,'public void onMarkChatRead(String chatName)')
assert 'YumiAgentConfirmationSheet.showForAccount' in read and 'conversationIdentityCurrent(account, requestOwner)' in read
assert 'YumiAgentEngine.confirmMarkChatRead' in read
assert 'isAiAgentSendMessagesEnabled()' in read
# Execute the actual retired-section predicate against synthetic menu labels.
a=settings.index('if (normalized.contains("ghost")')
b=settings.index('{',a)
cond=settings[a+4:b].strip()
assert cond.endswith(')')
cond=cond[:-1].strip()
code=r'''import java.util.*;
class CheckAI {
 static boolean retired(String section){
  String normalized=section==null ? "" : section.toLowerCase(Locale.ROOT);
  return COND;
 }
 public static void main(String[] args){
   String[] retired={"Ghost Mode & Privacy","Режим привида та приватність","Режим призрака","Geistermodus","Deleted messages archive","Архів видалених повідомлень","Архив удалённых сообщений","Archiv gelöschter Nachrichten","View-Once Media","Одноразові медіа","Одноразовые медиа","Medien zur einmaligen Ansicht","One-time media","Yumigram gallery storage","Місце в галереї Yumigram","Место в галерее Yumigram","Galeriespeicher von Yumigram"};
   String[] ordinary={"privacy","приватність","archive","архив","архів","delete account","видалення акаунта","удаление аккаунта","gallery","settings","notification","player","profile","plugins"};
   for(String s:retired)if(!retired(s))throw new AssertionError(s+" retired");
   for(String s:ordinary)if(retired(s))throw new AssertionError(s+" native");
   System.out.println("PASS: "+(retired.length+ordinary.length)+" actual AI retired menu matcher cases");
 }
}'''.replace('COND',cond)
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'CheckAI.java';f.write_text(code)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',d,str(f)],check=True)
    subprocess.run(['java','-cp',d,'CheckAI'],check=True)
profile=src('ProfileActivity.java')
assert 'YumiDeletedArchiveActivity' not in profile and 'YumiGalleryStorageActivity' not in profile
section=profile[profile.index('String badgesTitle = getString(R.string.YumigramBadgeTitle)'):profile.index('String pluginsTitle = getString(R.string.YumiSectionPlugins)')]
# The two old page IDs remain allocated but never register SearchResults.
tokens=re.findall(r'while \(!usedYumiIds.add\(pageGuid\)\) pageGuid--;|\bpageGuid--;',section)
expected=['while (!usedYumiIds.add(pageGuid)) pageGuid--;','pageGuid--;','while (!usedYumiIds.add(pageGuid)) pageGuid--;','while (!usedYumiIds.add(pageGuid)) pageGuid--;']
assert tokens==expected,tokens
def replay(tokens,used):
    n=100
    for op in tokens:
        if op.startswith('while'):
            while n in used:n-=1
            used.add(n)
        else:n-=1
    return n,used
for mask in range(128):
    used={100}|{99-i for i in range(7) if mask&(1<<i)}
    old=replay(expected,set(used))
    got=replay(tokens,set(used))
    assert got==old
assert 'YumiStorage.isDeleted(' not in src('Cells/ChatMessageCell.java')
assert 'YumiMenuGhost' not in src('YumiInterfaceSettingsActivity.java')
diag=src('YumiDiagnosticsActivity.java')
assert 'YumiSectionSecretMedia' not in diag and 'YumiEventMediaExport' not in diag
assert diag.index('if (row.event.component == Component.MEDIA) continue;')<diag.index('int group = row.event.component.ordinal()+1;')
assert 'YumiGalleryStorageActivity.java' not in [x.name for x in java.iterdir()]
values=root/'TMessagesProj/src/main/res'
for suffix in ('','-uk','-ru','-de'):
    e=ET.parse(values/f'values{suffix}'/'strings.xml')
    m={x.attrib['name']:''.join(x.itertext()) for x in e.findall('.//string') if 'name' in x.attrib}
    for key in ('YumiHubAccessibility','YumiSettingsInfo','YumiBackupDescription'):
        val=m[key].lower()
        assert all(x not in val for x in ('ghost','привид','призрак','невидим','geistermodus')), (suffix,key,val)
print("PASS: 128 stable legacy search-GUID scenarios, hub/AI/native gate/UI/diagnostics and four locale source checks")
