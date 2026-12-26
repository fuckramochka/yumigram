"""Exercise actual private service-restart/boot routing against synthetic Android lifecycle."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess,sys,xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
src=(Path(sys.argv[1]) if len(sys.argv)>1 else root/"TMessagesProj/src/main/java/org/telegram/messenger")
def block(text, marker):
 start=text.index(marker); i=text.index("{",start); depth=1
 for j in range(i+1,len(text)):
  if text[j]=="{":depth+=1
  if text[j]=="}":
   depth-=1
   if depth==0:return text[start:j+1]
 raise AssertionError(marker)
loader=(src/"ApplicationLoader.java").read_text()
receiver=(src/"AppStartReceiver.java").read_text()
service=(src/"NotificationsService.java").read_text()
loader_methods=block(loader,"public static void startPushService(")
if "static boolean isPushServiceEnabled(" in loader:
 loader_methods=block(loader,"static boolean isPushServiceEnabled(")+"\n"+loader_methods
receiver_method=block(receiver,"public void onReceive(").replace("org.telegram.messenger.yumigram.player.YumiPlayerController","YumiPlayerController")
service_method=block(service,"public void onDestroy()")
ns="{http://schemas.android.com/apk/res/android}"
app=ET.parse(root/"TMessagesProj/src/main/AndroidManifest.xml").getroot().find("application")
receiver_node=next(n for n in app.findall("receiver") if n.get(ns+"name")==".AppStartReceiver")
assert receiver_node.get(ns+"exported")=="false"
actions={a.get(ns+"name") for f in receiver_node.findall("intent-filter") for a in f.findall("action")}
assert actions=={"org.telegram.start","android.intent.action.BOOT_COMPLETED"}
java='''
import java.util.*;
public class RestartAudit {
 static class SharedPreferences {
   Map<String,Boolean> values=new HashMap<>();
   boolean contains(String k){return values.containsKey(k);}
   boolean getBoolean(String k,boolean fallback){return values.getOrDefault(k,fallback);}
 }
 static class UserConfig {static int selectedAccount=1;}
 static class MessagesController {
   static SharedPreferences global=new SharedPreferences(),main0=new SharedPreferences(),main1=new SharedPreferences();
   static SharedPreferences getGlobalNotificationsSettings(){return global;}
   static SharedPreferences getMainSettings(int account){return account==0?main0:main1;}
 }
 static class Intent {
   static final String ACTION_BOOT_COMPLETED="android.intent.action.BOOT_COMPLETED";
   String action,pkg;Class<?> service;
   Intent(String action){this.action=action;}
   Intent(Context ctx,Class<?> service){this.service=service;}
   String getAction(){return action;}
   Intent setPackage(String p){pkg=p;return this;}
 }
 static class Context {
   int startAttempts,stops,starts;boolean deny;
   void startService(Intent intent){if(intent.service!=NotificationsService.class)throw new AssertionError("wrong service");startAttempts++;if(deny)throw new IllegalStateException("background start denied");starts++;}
   void stopService(Intent intent){if(intent.service!=NotificationsService.class)throw new AssertionError("wrong service");stops++;}
 }
 static class ApplicationLoader {static Context applicationContext=new Context();__LOADER__}
 static class AndroidUtilities {static ArrayDeque<Runnable> queue=new ArrayDeque<>();static void runOnUIThread(Runnable r){queue.add(r);}static void drain(){while(!queue.isEmpty())queue.remove().run();}}
 static class SharedConfig {static String passcodeHash="hash";static int loads,saves;static boolean appLocked;static void loadConfig(){loads++;}static void saveConfig(){saves++;}}
 static class YumiPlayerController {static int restores;static void restoreSleepTimer(Context context){restores++;}}
 static class AppStartReceiver {static final String ACTION_RESTART_PUSH_SERVICE="org.telegram.start";__RECEIVER__}
 static class Service {int destroys;List<Intent> sent=new ArrayList<>();public void onDestroy(){destroys++;}String getPackageName(){return "app.test";}void sendBroadcast(Intent i){sent.add(i);}}
 static class NotificationsService extends Service{__SERVICE__}
 static int checks,failures;
 static void check(boolean condition,String scenario){checks++;if(!condition){failures++;System.err.println(scenario);}}
 static void setup(int explicit,int fallback){
   MessagesController.global=new SharedPreferences();MessagesController.main0=new SharedPreferences();MessagesController.main1=new SharedPreferences();
   UserConfig.selectedAccount=1;
   if(explicit>=0)MessagesController.global.values.put("pushService",explicit==1);
   if(fallback>=0)MessagesController.main1.values.put("keepAliveService",fallback==1);
   // Wrong-account fallback must never start selected account's global service.
   MessagesController.main0.values.put("keepAliveService",fallback!=1);
   ApplicationLoader.applicationContext=new Context();AndroidUtilities.queue.clear();
   SharedConfig.loads=SharedConfig.saves=YumiPlayerController.restores=0;SharedConfig.passcodeHash="hash";SharedConfig.appLocked=false;
 }
 static void starts(boolean enabled,String scenario){
   Context ctx=ApplicationLoader.applicationContext;
   check(ctx.startAttempts==(enabled?1:0)&&ctx.starts==(enabled?1:0)&&ctx.stops==(enabled?0:1),scenario);
 }
 public static void main(String... args){
   for(int explicit=-1;explicit<=1;explicit++)for(int fallback=-1;fallback<=1;fallback++){
     boolean enabled=explicit>=0?explicit==1:fallback==1;
     setup(explicit,fallback);var receiver=new AppStartReceiver();var service=new NotificationsService();
     service.onDestroy();
     check(service.destroys==1&&service.sent.size()==(enabled?1:0),"destroy uses effective prefs "+explicit+"/"+fallback);
     if(enabled&&!service.sent.isEmpty()){
        Intent event=service.sent.get(0);check("org.telegram.start".equals(event.action)&&"app.test".equals(event.pkg),"same private package action");
        receiver.onReceive(ApplicationLoader.applicationContext,event);
        AndroidUtilities.drain();
        starts(true,"service restart reaches actual start");
        check(SharedConfig.loads==0&&SharedConfig.saves==0&&YumiPlayerController.restores==0&&!SharedConfig.appLocked,"internal restart has no boot side effects");
     }
     setup(explicit,fallback);receiver.onReceive(ApplicationLoader.applicationContext,new Intent(Intent.ACTION_BOOT_COMPLETED));AndroidUtilities.drain();
     starts(enabled,"boot preference "+explicit+"/"+fallback);
     check(SharedConfig.loads==1&&SharedConfig.saves==1&&YumiPlayerController.restores==1&&SharedConfig.appLocked,"boot lock and timer preserved");
     setup(explicit,fallback);receiver.onReceive(ApplicationLoader.applicationContext,new Intent("org.telegram.start"));AndroidUtilities.drain();
     starts(enabled,"restart rechecks effective preference");
     check(SharedConfig.loads==0&&SharedConfig.saves==0&&YumiPlayerController.restores==0&&!SharedConfig.appLocked,"restart does not relock");
   }
   setup(1,1);var receiver=new AppStartReceiver();
   receiver.onReceive(ApplicationLoader.applicationContext,null);
   for(String action:new String[]{null,"android.intent.action.MY_PACKAGE_REPLACED","org.telegram.start.extra","android.intent.action.TIME_SET"})receiver.onReceive(ApplicationLoader.applicationContext,new Intent(action));
   check(AndroidUtilities.queue.isEmpty()&&ApplicationLoader.applicationContext.startAttempts==0&&YumiPlayerController.restores==0,"unrelated/null broadcasts ignored");
   setup(1,0);SharedConfig.passcodeHash="";receiver.onReceive(ApplicationLoader.applicationContext,new Intent(Intent.ACTION_BOOT_COMPLETED));AndroidUtilities.drain();
   check(SharedConfig.loads==1&&SharedConfig.saves==0&&!SharedConfig.appLocked&&YumiPlayerController.restores==1,"no passcode boot stays unlocked");
   setup(1,0);receiver.onReceive(ApplicationLoader.applicationContext,new Intent("org.telegram.start"));MessagesController.global.values.put("pushService",false);AndroidUtilities.drain();
   starts(false,"preference disabled between receipt and start");
   setup(1,0);ApplicationLoader.applicationContext.deny=true;receiver.onReceive(ApplicationLoader.applicationContext,new Intent("org.telegram.start"));AndroidUtilities.drain();
   check(ApplicationLoader.applicationContext.startAttempts==1&&ApplicationLoader.applicationContext.starts==0&&AndroidUtilities.queue.isEmpty(),"OS background refusal does not start retry loop");
   System.out.println("Push restart lifecycle checks: "+(checks-failures)+"/"+checks);
   if(failures!=0)System.exit(1);
 }
}
'''.replace("__LOADER__",loader_methods).replace("__RECEIVER__",receiver_method).replace("__SERVICE__",service_method)
with TemporaryDirectory() as t:
 p=Path(t)/"RestartAudit.java";p.write_text(java)
 subprocess.run(["javac","-encoding","UTF-8","-d",t,p],check=True)
 subprocess.run(["java","-cp",t,"RestartAudit"],check=True)
