#!/usr/bin/env python3
"""Execute actual AI settings row generation and click routing on isolated host doubles.

Checks native row identity, real committed selection, disabled/stale routes and
preservation of the existing confirmation flow. Does not test Android rendering,
the real model backend, provider authentication, or real-account effects.
"""
from pathlib import Path
import re, subprocess, tempfile, os

root = Path(__file__).resolve().parents[2]
src = (root / "TMessagesProj/src/main/java/org/telegram/ui/YumiAiSettingsActivity.java").read_text()

def method(signature):
    start = src.index(signature)
    brace = src.index("{", start)
    depth = 1
    for end in range(brace + 1, len(src)):
        depth += (src[end] == "{") - (src[end] == "}")
        if not depth:
            return src[start:end + 1]
    raise AssertionError(signature)

methods = "\n".join(method(s) for s in (
    "protected void fillItems(", "private void appendAgentPermissions(",
    "private void appendEngineConfiguration(", "private void appendLocalDownloadAction(",
    "protected void onClick(", "static int searchFallbackItemId()"))
methods = methods.replace("org.telegram.messenger.yumigram.settings.YumiSettingsRegistry", "YumiSettingsRegistry")
methods = methods.replace("android.view.ViewGroup", "ViewGroup")
consts = "\n".join(re.findall(r"private static final int ID_[A-Z_]+ = [^;]+;", src))
resources = "\n".join(
    "static class " + kind + " {" + ";".join(f"static final int {name}={n}" for n, name in enumerate(
        sorted(set(re.findall(r"R\."+kind+r"\.([A-Za-z0-9_]+)", methods))), 1)) + ";}"
    for kind in ("string", "drawable", "raw")
)
code = r'''
import java.util.*;
import java.util.function.Consumer;

public class AiEngineChoices {
    CONSTS
    static class R { RESOURCES }
    static class YumiLocale { static String getString(int id){return "R"+id;} }
    static class TextUtils { static boolean isEmpty(String s){return s==null||s.isEmpty();} }
    static class Context { void startActivity(Intent i){networkLaunches++;} }
    static class View {}
    static class ViewGroup { static class LayoutParams { static int WRAP_CONTENT=-2;} }
    static class UniversalAdapter {}
    static class Intent { static String ACTION_VIEW="view"; Intent(String a, Uri u){} }
    static class Uri { static Uri parse(String s){return new Uri();} }
    static class UItem {
        int id; String kind,text,value; boolean checked,enabled=true;
        UItem(int i,String k,String t,String v){id=i;kind=k;text=t;value=v;}
        static UItem asCustomShadow(View v,int h){return new UItem(0,"hero",null,null);}
        static UItem asHeader(String t){return new UItem(0,"header",t,null);}
        static UItem asShadow(String t){return new UItem(0,"info",t,null);}
        static UItem asCheck(int i,String t){return new UItem(i,"check",t,null);}
        static UItem asRadio(int i,String t){return asRadio(i,t,null);}
        static UItem asRadio(int i,String t,String v){return new UItem(i,"radio",t,v);}
        static UItem asButton(int i,String t,String v){return new UItem(i,"button",t,v);}
        static UItem asButton(int i,int icon,String t){return asButton(i,t,null);}
        UItem setChecked(boolean c){checked=c;return this;}
        UItem setEnabled(boolean e){enabled=e;return this;}
        UItem setValue(String v){value=v;return this;}
    }
    static class YumiConfig {
        static boolean enabled=true, local=false;
        static String key="private-key-never-render",model="model1";
        static final Map<String,Boolean> flags=new HashMap<>();
        static boolean isAiEnabled(){return enabled;}
        static boolean isLocalAi(){return local;}
        static boolean isAiAgentReadChatEnabled(){return flags.getOrDefault("ai_read_chat",false);}
        static boolean isAiAgentReadSettingsEnabled(){return flags.getOrDefault("ai_read_settings",false);}
        static boolean isAiAgentSendMessagesEnabled(){return flags.getOrDefault("ai_send_messages",false);}
        static boolean isAiAgentChangeSettingsEnabled(){return flags.getOrDefault("ai_change_settings",false);}
        static boolean isAiAgentAccessFilesEnabled(){return flags.getOrDefault("ai_access_files",false);}
        static boolean isAiAgentSmartRepliesEnabled(){return flags.getOrDefault("ai_smart_replies",false);}
        static boolean isAiVoiceTranscriptionEnabled(){return flags.getOrDefault("ai_voice_transcription",false);}
        static String getAiApiKey(){return key;}
        static String getAiPrimaryModel(){return "primary";}
        static String getAiFallbackModel(){return "fallback";}
        static String getAiLocalModelId(){return model;}
        static void setAiLocalModelId(String id){model=id;}
    }
    static class YumiSettingsRegistry {
        static void setBoolean(String k,boolean b){
            writes++;
            if(k.equals("ai_enabled"))YumiConfig.enabled=b;else YumiConfig.flags.put(k,b);
        }
    }
    static class YumiLocalAiManager {
        static boolean downloaded=true,supported=true,busy=false;
        static class LocalModelInfo {String id,name="Local model",size="1 GB"; LocalModelInfo(String i){id=i;}}
        static LocalModelInfo getModelInfo(String id){return new LocalModelInfo(id);}
        static boolean isModelDownloaded(String id){return downloaded;}
        static boolean isLocalInferenceSupported(){return supported;}
        static Object getOperationSnapshot(){return busy?new Object():null;}
    }
    static class BulletinFactory {
        static BulletinFactory of(Object o){return new BulletinFactory();}
        BulletinFactory createSimpleBulletin(int icon,String s){return this;}
        void show(){notices++;}
    }
    static class AlertDialog {
        interface Callback {void run(AlertDialog d,int i);}
        Callback callback;
        void confirm(){if(callback!=null)callback.run(this,1);}
        static class Builder {
            AlertDialog d=new AlertDialog();
            Builder(Context c,Object o){}
            Builder setTitle(String s){return this;}
            Builder setMessage(String s){return this;}
            Builder setNegativeButton(String s,Object c){return this;}
            Builder setPositiveButton(String s,Callback c){d.callback=c;return this;}
            AlertDialog create(){return d;}
        }
    }
    static class AiModal {boolean consumeAlert(AlertDialog d){return ownerCurrent;}}
    static class YumiAiCopilotActivity{}
    static int writes,notices,modeWrites,updates,sheets,localPicker,cloudPicker,downloads,workspace,networkLaunches;
    static boolean ownerCurrent=true;
    boolean isFinished=false;
    int currentAccount=0;
    long downloadUiGeneration=1,settingsOwner=7;
    String downloadStatus=null, switchToLocalAfterDownloadModelId=null;
    AlertDialog pending;
    Context context=new Context();
    Context getParentActivity(){return context;}
    View getOrCreateAgentHero(Context c){return new View();}
    void syncModelOperationStatus(){downloadStatus=YumiLocalAiManager.busy?"real progress":null;}
    void refreshModelOperationStatus(){syncModelOperationStatus();updateList();}
    boolean canShowDownloadNotice(long g,int a,long o){return ownerCurrent;}
    void updateList(){updates++;}
    void presentFragment(YumiAiCopilotActivity a){workspace++;}
    void showApiKeySheet(){sheets++;}
    void showModelWheelPicker(boolean p){cloudPicker++;}
    void showLocalModelWheelPicker(){localPicker++;}
    void startLocalModelDownload(){downloads++;}
    void startLocalModelDownload(String id,boolean apply){downloads++;}
    AiModal beginAiModal(){return ownerCurrent?new AiModal():null;}
    void showAiModal(AiModal m,AlertDialog d){pending=d;}
    Object tideDialogProvider(){return new Object();}
    static void setAiModeWithHistory(String mode){modeWrites++;YumiConfig.local="local".equals(mode);}
    static void setAiModelWithHistory(int r,String before,String after,Consumer<String> setter){setter.accept(after);}
    METHODS

    static int checks;
    static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    List<UItem> rows(){ArrayList<UItem>a=new ArrayList<>();fillItems(a,new UniversalAdapter());return a;}
    UItem find(int id){return rows().stream().filter(i->i.id==id).findFirst().orElseThrow();}
    boolean has(int id){return rows().stream().anyMatch(i->i.id==id);}
    void tap(int id){onClick(new UItem(id,"tap",null,null),new View(),0,0,0);}
    void verifyRows(boolean local){
        List<UItem> rows=rows();
        Set<Integer> ids=new HashSet<>();
        for(UItem item:rows)if(item.id!=0)check(ids.add(item.id),"unique stable row ID");
        check(find(ID_AI_MODE_CLOUD).kind.equals("radio")&&find(ID_AI_MODE_LOCAL).kind.equals("radio"),"native choices");
        check(find(ID_AI_MODE_CLOUD).checked==!local && find(ID_AI_MODE_LOCAL).checked==local,"actual committed selection only");
        int mode=0, permissions=0;
        for(int i=0;i<rows.size();i++){int id=rows.get(i).id;if(id==ID_AI_MODE_CLOUD)mode=i;if(id==ID_AI_AGENT_READ_CHAT)permissions=i;}
        check(mode<permissions,"model configuration appears ahead of permission controls");
        for(int id=10;id<=16;id++)check(find(id).kind.equals("check"),"all seven permission switches retained: "+id);
        check(has(ID_AI_GET_KEY)==!local && has(ID_AI_API_KEY)==!local && has(ID_AI_PRIMARY_MODEL)==!local && has(ID_AI_FALLBACK_MODEL)==!local,"engine-specific cloud routes");
        check(has(ID_AI_LOCAL_MODEL)==local && has(ID_AI_DOWNLOAD_LOCAL)==local,"engine-specific local routes");
        if(!local)check(!find(ID_AI_API_KEY).value.contains(YumiConfig.key),"key status never reveals secret");
        check(searchFallbackItemId()==(local?ID_AI_MODE_CLOUD:ID_AI_MODE_LOCAL),"hidden engine search routes to actionable alternate mode");
    }
    void run(){
        verifyRows(false);
        tap(ID_AI_MODE_CLOUD);check(modeWrites==0 && pending==null && updates==0,"active mode click is a no-op");
        YumiLocalAiManager.busy=true;
        check(!find(ID_AI_MODE_LOCAL).enabled && "real progress".equals(find(ID_AI_MODE_LOCAL).value),"busy local choice truthfully disabled");
        tap(ID_AI_MODE_LOCAL);check(modeWrites==0 && pending==null,"stale busy tap never switches");
        YumiLocalAiManager.busy=false;YumiLocalAiManager.supported=false;
        tap(ID_AI_MODE_LOCAL);check(!YumiConfig.local && pending==null,"unsupported local remains cloud");
        YumiLocalAiManager.supported=true;YumiLocalAiManager.downloaded=false;
        tap(ID_AI_MODE_LOCAL);check(pending!=null&&!YumiConfig.local&&find(ID_AI_MODE_CLOUD).checked,"confirmation does not tentatively select");
        pending.confirm();check(downloads==1&&!YumiConfig.local,"real download action waits for completion");
        YumiLocalAiManager.downloaded=true;pending=null;
        tap(ID_AI_MODE_LOCAL);check(YumiConfig.local&&modeWrites==1,"installed local choice commits");
        tap(ID_AI_MODE_LOCAL);check(modeWrites==1,"repeated local selection no-op");
        verifyRows(true);
        tap(ID_AI_GET_KEY);tap(ID_AI_API_KEY);tap(ID_AI_PRIMARY_MODEL);tap(ID_AI_FALLBACK_MODEL);
        check(sheets==0&&networkLaunches==0&&cloudPicker==0,"stale cloud-only rows cannot launch in local mode");
        YumiConfig.key="";
        tap(ID_AI_MODE_CLOUD);check(sheets==1 && YumiConfig.local,"missing cloud key opens existing sheet, selection unchanged");
        YumiConfig.key="replacement";
        tap(ID_AI_MODE_CLOUD);check(!YumiConfig.local&&modeWrites==2,"cloud choice commits after configured key");
        tap(ID_AI_LOCAL_MODEL);tap(ID_AI_DOWNLOAD_LOCAL);
        check(localPicker==0&&downloads==1,"stale local-only rows cannot launch in cloud mode");
        tap(ID_AI_AGENT_READ_CHAT);check(YumiConfig.isAiAgentReadChatEnabled(),"real named permission action");
        ownerCurrent=false;int beforeWrites=writes;int beforeMode=modeWrites;
        for(int id:new int[]{ID_AI_MODE_LOCAL,ID_AI_ENABLED,ID_AI_AGENT_READ_CHAT,ID_AI_GET_KEY,ID_AI_OPEN_COPILOT})tap(id);
        check(writes==beforeWrites&&modeWrites==beforeMode&&networkLaunches==0&&workspace==0,"stale owner cannot dispatch any row");
        ownerCurrent=true;tap(ID_AI_ENABLED);check(!YumiConfig.enabled&&!has(ID_AI_MODE_CLOUD)&&!has(ID_AI_AGENT_READ_CHAT),"AI disabled removes conditionals");
        check(searchFallbackItemId()==ID_AI_ENABLED,"disabled search fallback");
        tap(ID_AI_AGENT_SEND_MESSAGES);tap(ID_AI_MODE_LOCAL);
        check(!YumiConfig.isAiAgentSendMessagesEnabled()&&!YumiConfig.local,"stale AI disabled routes no-op");
        tap(ID_AI_OPEN_COPILOT);check(workspace==1,"workspace routing remains available when disabled");
        tap(ID_AI_ENABLED);tap(ID_AI_MODE_LOCAL);
        YumiLocalAiManager.supported=false;
        check(!has(ID_AI_LOCAL_MODEL)&&has(ID_AI_DOWNLOAD_LOCAL),"unsupported engine retains removal of downloaded model");
        tap(ID_AI_LOCAL_MODEL);check(localPicker==0,"unsupported stale model picker no-op");
        tap(ID_AI_DOWNLOAD_LOCAL);check(downloads==2,"installed model removal route persists");
        YumiLocalAiManager.downloaded=false;
        tap(ID_AI_DOWNLOAD_LOCAL);check(downloads==2,"unsupported stale download action no-op");
    }
    public static void main(String[]args){new AiEngineChoices().run();System.out.println("PASS "+checks+" actual AI native row and route checks (host doubles)");}
}
'''
code=code.replace("CONSTS",consts).replace("RESOURCES",resources).replace("METHODS",methods)
with tempfile.TemporaryDirectory(prefix="yumior-ai-engine-choice-") as directory:
    p=Path(directory)/"AiEngineChoices.java"
    p.write_text(code)
    subprocess.run([os.environ.get("JAVA","java"),str(p)],check=True)
