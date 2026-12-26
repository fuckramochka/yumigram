#!/usr/bin/env python3
"""Verify actual background service/connection UI routes and canonical readers.

All preference maps, activated slots, native connections and services are fake;
no application records, credentials, network or real Android service are used.
"""
from pathlib import Path
import os, subprocess, tempfile
root=Path(__file__).resolve().parents[2]
java=root/'TMessagesProj/src/main/java/org/telegram'
ui=(java/'ui/NotificationsSettingsActivity.java').read_text()
cm=(java/'tgnet/ConnectionsManager.java').read_text()
app=(java/'messenger/ApplicationLoader.java').read_text()
mc=(java/'messenger/MessagesController.java').read_text()

def block(source, key, occurrence=0, include_header=True):
    start=-1
    for i in range(occurrence+1):start=source.index(key,start+1)
    opening=source.index('{',start);depth=1
    for end in range(opening+1,len(source)):
        depth+=(source[end]=='{')-(source[end]=='}')
        if depth==0:return source[start:end+1] if include_header else source[opening+1:end]
    raise AssertionError(key)

connection_toggle=block(ui,'else if (position == notificationsServiceConnectionRow)',include_header=False)
service_toggle=block(ui,'else if (position == notificationsServiceRow)',include_header=False)
connection_bind=block(ui,'else if (position == notificationsServiceConnectionRow)',1,False)
service_bind=block(ui,'else if (position == notificationsServiceRow)',1,False)
connection_policy=block(cm,'public boolean isPushConnectionEnabled()')
service_policy=block(app,'public static boolean isPushServiceEnabled()')
service_entry=block(app,'public static void startPushService()')
settings_getters='\n'.join(block(mc,k) for k in ('public static SharedPreferences getNotificationsSettings(', 'public static SharedPreferences getGlobalNotificationsSettings()', 'public static SharedPreferences getMainSettings('))
assert 'return getInstance(0).notificationsPreferences;' in settings_getters
assert 'MessagesController.getGlobalNotificationsSettings()' in connection_toggle and 'MessagesController.getGlobalNotificationsSettings()' in service_toggle
assert 'getNotificationsSettings(currentAccount)' not in connection_toggle+service_toggle+connection_bind+service_bind
assert 'getNotificationsSettings(currentAccount)' in block(ui,'else if (position == contactJoinedRow)')
assert 'getNotificationsSettings(currentAccount)' in block(ui,'else if (position == androidAutoAlertRow)')
assert 'editor.putBoolean("pushConnection", !enabled)' in connection_toggle and 'editor.putBoolean("pushService", !enabled)' in service_toggle
assert 'remove(' not in connection_toggle+service_toggle and 'clear(' not in connection_toggle+service_toggle
fixture=r'''
import java.util.*;
class SharedPreferences {
 final Map<String,Boolean> map=new HashMap<>();int writes;
 boolean contains(String key){return map.containsKey(key);}
 boolean getBoolean(String key,boolean fallback){return map.getOrDefault(key,fallback);}
 Editor edit(){return new Editor();}
 class Editor {String key;boolean value;Editor putBoolean(String k,boolean v){key=k;value=v;return this;}
 boolean commit(){map.put(key,value);writes++;return true;}}
}
class UserConfig {
 static final int MAX_ACCOUNT_COUNT=4;static int selectedAccount;
 static final UserConfig[] slots={new UserConfig(true),new UserConfig(false),new UserConfig(true),new UserConfig(false)};
 boolean active; UserConfig(boolean a){active=a;}boolean isClientActivated(){return active;}
 static UserConfig getInstance(int account){return slots[account];}
}
class MessagesController {
 final SharedPreferences notificationsPreferences=new SharedPreferences(),mainPreferences=new SharedPreferences();
 static final MessagesController[] accounts={new MessagesController(),new MessagesController(),new MessagesController(),new MessagesController()};
 static MessagesController getInstance(int account){return accounts[account];}
 GETTERS
}
class ConnectionsManager {
 static final ConnectionsManager[] accounts={new ConnectionsManager(),new ConnectionsManager(),new ConnectionsManager(),new ConnectionsManager()};
 static ConnectionsManager getInstance(int a){return accounts[a];}
 boolean live;int calls;
 void setPushConnectionEnabled(boolean value){calls++;live=value;}
 CONNECTION_POLICY
}
class NotificationsService {}
class Intent {Intent(Object context,Class<?> cls){if(cls!=NotificationsService.class)throw new AssertionError();}}
class ApplicationLoader {
 static final FakeContext applicationContext=new FakeContext();static class FakeContext {int starts,stops;void startService(Intent i){starts++;}void stopService(Intent i){stops++;}}
 SERVICE_POLICY
 SERVICE_ENTRY
}
class R {static class string {static final int NotificationsService=1,NotificationsServiceInfo=2,NotificationsServiceConnection=3,NotificationsServiceConnectionInfo=4;}}
class TextCheckCell {boolean checked;void setTextAndValueAndCheck(String name,String info,boolean value,boolean multiline,boolean divider){checked=value;}}
public class Test {
 static int checks;int currentAccount;
 static void ck(boolean b){checks++;if(!b)throw new AssertionError("case "+checks);}
 static String getString(String id,int r){return id;}
 void selectPage(int account){currentAccount=account;UserConfig.selectedAccount=account;}
 boolean readConnection(){TextCheckCell checkCell=new TextCheckCell();CONNECTION_BIND return checkCell.checked;}
 boolean readService(){TextCheckCell checkCell=new TextCheckCell();SERVICE_BIND return checkCell.checked;}
 boolean toggleConnection(){boolean enabled;CONNECTION_TOGGLE return !enabled;}
 boolean toggleService(){boolean enabled;SERVICE_TOGGLE return !enabled;}
 static void mainCheck(Test t,boolean connection,boolean service){
  ck(t.readConnection()==connection);ck(t.readService()==service);
  ck(ConnectionsManager.getInstance(t.currentAccount).isPushConnectionEnabled()==connection);
  ck(ApplicationLoader.isPushServiceEnabled()==service);
 }
 public static void main(String[] args){
  Test t=new Test();SharedPreferences global=MessagesController.getGlobalNotificationsSettings(),oldSecondary=MessagesController.getNotificationsSettings(2);
  var fallback0=MessagesController.getMainSettings(0);var fallback2=MessagesController.getMainSettings(2);
  // Different legacy per-account values do not become an accidental migration.
  oldSecondary.map.put("pushConnection",true);oldSecondary.map.put("pushService",true);oldSecondary.map.put("EnableInAppSounds",false);
  t.selectPage(2);mainCheck(t,false,false);ck(global.writes==0&&oldSecondary.writes==0);
  fallback2.map.put("backgroundConnection",true);fallback2.map.put("keepAliveService",true);
  mainCheck(t,true,true);t.selectPage(0);mainCheck(t,false,false);
  // Selected-account fallback is canonical even when a retained page's current account is old.
  UserConfig.selectedAccount=2;mainCheck(t,true,true);ck(global.writes==0);
  t.selectPage(2);fallback2.map.put("backgroundConnection",false);fallback2.map.put("keepAliveService",false);
  ck(t.toggleConnection());ck(t.toggleService());mainCheck(t,true,true);
  ck(global.contains("pushConnection")&&global.contains("pushService")&&global.writes==2);
  ck(ConnectionsManager.accounts[0].live&&ConnectionsManager.accounts[2].live);
  ck(ConnectionsManager.accounts[0].calls==1&&ConnectionsManager.accounts[2].calls==1);
  ck(ConnectionsManager.accounts[1].calls==0&&ConnectionsManager.accounts[3].calls==0);
  ck(ApplicationLoader.applicationContext.starts==1&&ApplicationLoader.applicationContext.stops==0);
  // Reopen settings / initialize a different slot: explicit global choices dominate fallback.
  t.selectPage(0);mainCheck(t,true,true);ck(!t.toggleConnection());ck(!t.toggleService());mainCheck(t,false,false);
  ck(!ConnectionsManager.accounts[0].live&&!ConnectionsManager.accounts[2].live);
  ck(ConnectionsManager.accounts[0].calls==2&&ConnectionsManager.accounts[2].calls==2);
  ck(ConnectionsManager.accounts[1].calls==0&&ConnectionsManager.accounts[3].calls==0);
  ck(ApplicationLoader.applicationContext.starts==1&&ApplicationLoader.applicationContext.stops==1);
  // Explicit disabled must win over selected-account fallback after an account switch.
  fallback0.map.put("backgroundConnection",true);fallback0.map.put("keepAliveService",true);
  fallback2.map.put("backgroundConnection",true);fallback2.map.put("keepAliveService",true);
  t.selectPage(2);mainCheck(t,false,false);t.selectPage(0);mainCheck(t,false,false);
  ck(global.writes==4&&oldSecondary.writes==0&&oldSecondary.map.size()==3);
  ck(oldSecondary.getBoolean("pushConnection",false)&&oldSecondary.getBoolean("pushService",false)&&!oldSecondary.getBoolean("EnableInAppSounds",true));
  ck(fallback2.writes==0&&fallback0.writes==0);
  System.out.println("PASS "+checks+" actual global background toggle/bind/fallback/active-account assertions (synthetic)");
 }
}
'''
for token,value in [('GETTERS',settings_getters),('CONNECTION_POLICY',connection_policy),('SERVICE_POLICY',service_policy),('SERVICE_ENTRY',service_entry),('CONNECTION_BIND',connection_bind),('SERVICE_BIND',service_bind),('CONNECTION_TOGGLE',connection_toggle),('SERVICE_TOGGLE',service_toggle)]:
    fixture=fixture.replace(token,value)
with tempfile.TemporaryDirectory(prefix='yumi-background-settings-') as temp:
    p=Path(temp)/'Test.java';p.write_text(fixture)
    subprocess.run([os.environ.get('JAVAC','javac'),'-d',temp,str(p)],check=True)
    subprocess.run(['java','-cp',temp,'Test'],check=True)
