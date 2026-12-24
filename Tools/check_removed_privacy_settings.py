#!/usr/bin/env python3
"""Exact source parser regression for stale settings backup/import.

Parses only synthetic JSON with the production parser/BackupData and actual
interface-profile, EQ, space validation. Registry entry keys come from actual
add() calls; runtime setters/preferences are not opened or changed.
"""
from pathlib import Path
import os,re,subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
src=root/'TMessagesProj/src/main/java/org/telegram'
yumi=src/'messenger/yumigram'
registry=(yumi/'settings/YumiSettingsRegistry.java').read_text()
def method(s,needle):
 a=s.index(needle);i=s.index('{',a)+1;d=1
 while d:d+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
parse=method(registry,'public static BackupData parseBackupData(')
backup=method(registry,'public static final class BackupData')
export=method(registry,'public static String exportBackup(')
apply=method(registry,'public static void applyBackup(BackupData')
keys=re.findall(r'add\(entries,\s*R\.string\.\w+,\s*"([^"]+)"',registry)
entrylist=','.join('"'+x+'"' for x in keys)
assert len(keys)==len(set(keys))
dock=re.search(r'private static final List<String> DEFAULT_DOCK_MODULES\s*=.*?;',registry,re.S)[0]
# Additional migration helpers/constants are selected from actual final source.
helpers=[]
for needle in ['private static Entry findByKey(', 'private static int requireInteger(']:
 helpers.append(method(registry,needle))
if 'REMOVED_PRIVACY_KEYS' in registry:
 helpers.append(re.search(r'private static final Set<String> REMOVED_PRIVACY_KEYS\s*=.*?;',registry,re.S)[0])
 for needle in ['public static int[] normalizeDashboardSlots(', 'public static int[] dashboardSlots(', 'public static Set<String> activeDashboardFavorites(', 'private static List<String> activeDockModules(', 'public static Boolean getBoolean(', 'public static synchronized boolean setBoolean(', 'private static void recordSettingChange(', 'public static synchronized boolean applyBooleanChanges(', 'public static void applyBackup(Map<String, Boolean> values)']:
  helpers.append(method(registry,needle))
 load=method((src/'ui/YumiDashboard.java').read_text(),'private void loadSlots()').replace('YumiSettingsRegistry.dashboardSlots','Check.dashboardSlots')
else:
 # Baseline still executes parser proof before migration-only exhaustive test.
 load=''

source=r'''
import java.util.*;
import org.json.*;
import android.content.SharedPreferences;
import org.telegram.messenger.yumigram.style.*;
import org.telegram.messenger.yumigram.player.EqualizerCurvePlan;
class Check {
 static int checks;
 static void req(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 static int writes,history;
 static Object tracked;
 static boolean applyingBatch;
 static Map<String,Boolean> previous=new HashMap<>();
 static void recordChange(String key,boolean before,boolean after){if(before!=after)history++;}
 static class Entry{
  final String key;boolean state;
  Entry(String key){this.key=key;}
  String key(){return key;}
  java.util.function.BooleanSupplier getter=()->state;
  java.util.function.Consumer<Boolean> setter=(v)->{state=v;writes++;};
 }
 static final List<Entry> ENTRIES=new ArrayList<>();
 static{for(String k:new String[]{KEYS})ENTRIES.add(new Entry(k));}
 DOCK
 HELPERS
 BACKUP
 PARSE
 static String[] retired={"ghost_mode","hide_read","hide_typing","hide_story_views","hide_voice_listen","stay_offline","anti_delete","save_deleted_media","save_secret_media","gallery_photos","gallery_videos","send_secret_media_read","allow_secret_screenshots"};
 static JSONObject input(int schema,boolean legacy){
  JSONObject root=new JSONObject().put("format","yumigram-settings").put("schema",schema);
  JSONObject toggles=new JSONObject().put("profile_v2",true).put("spotify_player",false).put("ai_enabled",true);
  if(legacy)for(String k:retired)toggles.put(k,k.equals("ghost_mode")?true:"malformed-but-retired");
  root.put("toggles",toggles);
  if(schema>=2)root.put("interface_profiles",new JSONObject().put("yumi",new JSONObject(UiVariantProfile.defaults(InterfaceStyle.YUMI).toJson())));
  if(schema>=3){
   JSONArray f=new JSONArray();
   if(legacy)for(String k:retired)f.put(k);
   f.put("profile_v2").put("spotify_player");
   root.put("dashboard",new JSONObject().put("shortcuts",new JSONArray(new int[]{legacy?0:3,1,2})).put("favorites",f));
  }
  if(schema>=4){
   root.put("spaces",new JSONObject()).put("space_order",new JSONArray());
   if(schema>=8)root.put("space_owner","");
  }
  if(schema>=6){
   JSONArray dock=new JSONArray();
   if(legacy)dock.put("PRIVACY");
   dock.put("AI").put("MUSIC");
   root.put("action_dock",dock);
  }
  if(schema>=9)root.put("badge_motion",1);
  if(schema>=10)root.put("equalizer_curve",new JSONObject().put("1000000",250));
  return root;
 }
 static class FakePrefs implements android.content.SharedPreferences {
  final Map<String,Integer> ints=new HashMap<>();int writes;
  public int getInt(String k,int fallback){return ints.getOrDefault(k,fallback);}
  public Editor edit(){return new Editor(){public Editor putInt(String k,int v){ints.put(k,v);return this;}public void apply(){writes++;}};}
 }
 static class Dashboard {
  final FakePrefs prefs=new FakePrefs();final int[] slots=new int[3];
  LOAD
 }
 static BackupData parse(JSONObject o){return parseBackupData(o.toString());}
 static void fail(JSONObject root,String why){boolean failed=false;try{parse(root);}catch(JSONException e){failed=true;}req(failed,why);}
 public static void main(String[] args){
  for(int schema=1;schema<=11;schema++){
   boolean legacy=schema<=10;
   for(boolean malformedExtra:new boolean[]{false,true}){
    JSONObject root=input(schema,legacy);
    if(legacy&&malformedExtra){root.put("ghost_profile","ignored-retired-field");root.put("deleted_retention_days","ignored-retired-field");}
    BackupData data=parse(root);
    req(data.toggles.equals(Map.of("profile_v2",true,"spotify_player",false,"ai_enabled",true)),"only live toggle settings imported schema "+schema);
    if(schema>=2)req(data.interfaceProfiles.containsKey(InterfaceStyle.YUMI),"native style profile survives schema "+schema);
    if(schema>=3)req(data.dashboardShortcuts.equals(List.of(3,1,2))&&data.favoriteSettings.equals(Set.of("profile_v2","spotify_player")),"stable dashboard IDs and surviving favorites schema "+schema);
    if(schema>=4)req(data.spaces.isEmpty()&&data.spaceOrder.isEmpty(),"native empty space scope retained");
    if(schema>=6)req(data.dockModules.equals(List.of("AI","MUSIC")),"legacy dock privacy removed without reordering surviving modules");
    if(schema>=9)req(data.badgeMotion==1,"badge motion retained");
    if(schema>=10)req(data.equalizerCurve.equals(Map.of(1000000,250)),"EQ curve retained");
   }
   JSONObject invalid=input(schema,legacy);
   invalid.getJSONObject("toggles").put("profile_v2","malformed-live");
   fail(invalid,"invalid live toggle must still fail");
  }
  JSONObject full=input(10,true), dashboard=full.getJSONObject("dashboard");
  JSONArray all=new JSONArray();for(String k:retired)all.put(k);for(Entry e:ENTRIES)all.put(e.key());
  dashboard.put("favorites",all);
  full.put("action_dock",new JSONArray(List.of("AI","SAVED","SEARCH","MUSIC","COMPOSE","PRIVACY","UPDATES","SETTINGS")));
  BackupData data=parse(full);
  req(data.favoriteSettings.size()==ENTRIES.size(),"full historical favorites survive removal");
  req(data.dockModules.equals(List.of("AI","SAVED","SEARCH","MUSIC","COMPOSE","UPDATES","SETTINGS")),"full historical dock retained except privacy");
  JSONObject p=input(10,true);p.put("action_dock",new JSONArray(List.of("PRIVACY")));
  req(parse(p).dockModules.equals(DEFAULT_DOCK_MODULES),"only old removed module returns current default");
  JSONObject bad=input(11,false);bad.getJSONObject("dashboard").getJSONArray("favorites").put("not_a_setting");fail(bad,"unrelated unknown favorite remains invalid");
  bad=input(10,true);bad.getJSONObject("dashboard").getJSONArray("shortcuts").put(0,9);fail(bad,"unrelated invalid action remains invalid");
  bad=input(11,false);bad.put("schema",999);fail(bad,"future unknown schema still rejected");
  bad=input(11,false);bad.put("badge_motion",99);fail(bad,"invalid badge value still rejected");
  bad=input(11,false);bad.getJSONObject("equalizer_curve").put("0",250);fail(bad,"invalid EQ band still rejected");
  bad=input(11,false);bad.getJSONObject("spaces").put("4",new JSONObject().put("name","Fixture").put("icon","").put("visible",true));bad.put("space_order",new JSONArray(List.of(4)));fail(bad,"nonempty spaces still requires owner fingerprint");
  DASHBOARD_CASES
  System.out.println("PASS "+checks+" exact settings backup schema/legacy filtering/live validation assertions; synthetic");
 }
}
'''
dash_cases=r'''
  for(int a=-2;a<=8;a++)for(int b=-2;b<=8;b++)for(int c=-2;c<=8;c++){
   int[] requested={a,b,c};
   Dashboard d=new Dashboard();for(int i=0;i<3;i++)d.prefs.ints.put("shortcut"+i,requested[i]);
   d.loadSlots();Set<Integer> used=new HashSet<>();
   for(int i=0;i<3;i++){
    req(d.slots[i]>=1&&d.slots[i]<=5&&used.add(d.slots[i]),"never render retired/duplicate/invalid shortcut");
    req(d.prefs.getInt("shortcut"+i,-1)==d.slots[i],"migrated prefs match display");
   }
   used.clear();
   for(int i=0;i<3;i++)if(requested[i]>=1&&requested[i]<=5&&used.add(requested[i]))
    req(d.slots[i]==requested[i],"preserve original valid action even with retired first slot");
   int writes=d.prefs.writes;d.loadSlots();req(d.prefs.writes==writes,"migration idempotent");
  }
  Dashboard fresh=new Dashboard();fresh.loadSlots();
  req(Arrays.equals(fresh.slots,new int[]{1,2,3})&&fresh.prefs.writes==0,"new install defaults");
  req(activeDashboardFavorites(Set.of("profile_v2","ghost_mode","no_such_key")).equals(Set.of("profile_v2")),"stored favorites filtered without changing live favorite");
  req(activeDockModules("PRIVACY").equals(DEFAULT_DOCK_MODULES),"stored retired dock falls back");
  req(activeDockModules("MUSIC,PRIVACY,AI,MUSIC,UNKNOWN").equals(List.of("MUSIC","AI")),"stored dock ordered unique survivors");
  for(String key:retired){
   int before=writes,h=history;
   req(getBoolean(key)==null&&!setBoolean(key,true),"retired direct settings routes cannot read/write");
   applyBackup(Map.of(key,true));
   req(!applyBooleanChanges(Map.of("profile_v2",false,key,false),Map.of("profile_v2",true,key,true)),"mixed stale batch rejected before writes");
   req(writes==before&&history==h&&!getBoolean("profile_v2"),"removed stale routes do not mutate any current setting");
  }
  req(applyBooleanChanges(Map.of("profile_v2",false),Map.of("profile_v2",true))&&getBoolean("profile_v2"),"reviewed ordinary settings batch still applies");
  applyBackup(Map.of("spotify_player",true,"ghost_mode",true));
  req(getBoolean("spotify_player")&&getBoolean("ghost_mode")==null,"ordinary backup apply unaffected");

''' if load else ''
cp=os.environ.get('HOST_JUNIT_CLASSPATH')
if not cp:raise SystemExit('HOST_JUNIT_CLASSPATH must contain org.json JAR')
# The actual pure space sanitizer and icon choices are compiled as isolated
# source excerpts (no MessagesController/global preferences).
space=(yumi/'style/YumiSpaceLabels.java').read_text()
icons=(yumi/'style/YumiSpaceIcons.java').read_text()
icon_array=re.search(r'private static final String\[\] ICONS\s*=.*?;',icons,re.S)[0]
with tempfile.TemporaryDirectory() as tmp:
 tmp=Path(tmp)
 test=tmp/'Check.java'
 test.write_text(source.replace('KEYS',entrylist).replace('DOCK\n',dock+'\n').replace('HELPERS','\n'.join(helpers)).replace('BACKUP\n',backup+'\n').replace('PARSE\n',parse+'\n').replace('LOAD\n',load+'\n').replace('DASHBOARD_CASES',dash_cases))
 sfile=tmp/'YumiSpaceLabels.java'
 sfile.write_text('package org.telegram.messenger.yumigram.style; public final class YumiSpaceLabels { '+method(space,'public static String sanitize(')+' }')
 ifile=tmp/'YumiSpaceIcons.java'
 ifile.write_text('package org.telegram.messenger.yumigram.style; public final class YumiSpaceIcons { '+icon_array+' '+method(icons,'public static String[] choices()')+' }')
 ghost=tmp/'YumiGhostController.java'
 ghost.write_text('package org.telegram.messenger.yumigram; public class YumiGhostController { public static final int FULL=31; }')
 prefs=tmp/'SharedPreferences.java'
 prefs.write_text('package android.content; public interface SharedPreferences { int getInt(String key,int fallback); Editor edit(); interface Editor { Editor putInt(String key,int value); void apply(); } }')
 log=tmp/'FileLog.java'
 log.write_text('package org.telegram.messenger; public class FileLog {public static void e(String s,Throwable t){}}')
 sources=[test,sfile,ifile,ghost,prefs,log,yumi/'style/InterfaceStyle.java',yumi/'style/UiVariantProfile.java',yumi/'player/EqualizerCurvePlan.java']
 subprocess.run([os.environ.get('JAVAC','javac'),'-cp',cp,'-d',str(tmp),*map(str,sources)],check=True)
 subprocess.run(['java','-cp',cp+os.pathsep+str(tmp),'Check'],check=True)
# New export/apply contain no removed fields or controller hooks. Retired key
# literals are allowed only in explicit compatibility/filtering implementations.
for x in ['ghost_profile','deleted_retention_days','YumiGhostController','setDeletedRetentionDays','hasGhostProfile','hasRetention']:
 assert x not in export and x not in apply and x not in backup,x
for k in ['ghost_mode','hide_read','hide_typing','hide_story_views','hide_voice_listen','stay_offline','anti_delete','save_deleted_media','save_secret_media','gallery_photos','gallery_videos','send_secret_media_read','allow_secret_screenshots']:
 assert k not in keys,k
for k in ['ai_enabled','ai_read_chat','ai_change_settings','spotify_player','equalizer','profile_v2','hide_stories','hide_sponsored','tiktok_media','auto_check_updates']:
 assert k in keys,k
print('PASS live registry entries, no removed export/apply data fields')

retired_runtime=re.compile('|'.join([
 r'\bYumiGhostController\b',r'\bYumiGhostSettingsActivity\b',r'\bYumiGhostTileService\b',
 r'\bYumiGhostRefreshReceiver\b',r'\bYumiDeletedArchiveActivity\b',r'\bYumiGalleryStorageActivity\b',
 r'\bYumiGallery\b',r'\bGhostPreview\b',r'\b(?:is|set)GhostModeEnabled\b',
 r'\b(?:is|set)AntiDeleteEnabled\b',r'\b(?:is|set)SaveSecretMediaEnabled\b',
 r'\b(?:is|set)SaveDeletedMediaEnabled\b',r'\bshouldSendSecretMediaRead\b',
 r'\b(?:is|set)AllowScreenshotsInSecretMedia\b',r'\bYumiStorage\.isDeleted\b'
]))
found=[]
for path in src.rglob('*.java'):
 match=retired_runtime.search(path.read_text(encoding='utf-8'))
 if match:found.append((str(path.relative_to(root)),match.group()))
assert not found,found
print('PASS built-in Java source has no retired runtime classes or preference hooks; historical backup keys remain inert')
