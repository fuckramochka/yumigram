#!/usr/bin/env python3
"""Settings-local form and secondary-dialog contracts; host fixtures, no credentials/device."""
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[2]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
ai = (ui/"YumiAiSettingsActivity.java").read_text()
iface = (ui/"YumiInterfaceSettingsActivity.java").read_text()
api = (ui/"Components/YumiApiKeyBottomSheet.java").read_text()
forms = (ui/"Components/yumior/YumiorFormControls.java").read_text()

def block(source, needle):
    start = source.index(needle)
    opening = source.index("{", start)
    level = 1
    for index in range(opening+1,len(source)):
        level += (source[index]=="{")-(source[index]=="}")
        if level==0:return source[start:index+1]
    raise AssertionError(needle)

assert "TideAgentHero" in ai
hero=block(ai,"private final class TideAgentHero")
assert "YumiTideOpenAiWorkspace" in hero and "subtitle" not in hero and "status" not in hero
assert "presentFragment(new YumiAiCopilotActivity())" in hero
assert "YumiConfig.getAiPrimaryModel" not in hero and "YumiConfig.isLocalAi" not in hero
fill=block(ai,"protected void fillItems(")
assert "TextUtils.isEmpty(YumiConfig.getAiApiKey())" in fill
assert "R.string.YumiAiKeyConfigured" in fill and "keyStatus" in fill
assert "key.substring(" not in fill and "••" not in fill
assert "YumiLocale.getString(R.string.YumiAiModeChange), modeValue" in fill
assert "downloadStatus == null" in block(ai,"private void appendLocalDownloadAction(")
assert "YumiLocalAiManager.getOperationSnapshot()" in block(ai,"private void syncModelOperationStatus(")
assert "downloadProgressLabel(operation.percent, operation.downloadedBytes, operation.totalBytes)" in ai
assert "⏳" not in ai and " ✅" not in ai
assert "setText(currentKey" in api and api.index("PasswordTransformationMethod.getInstance()") < api.index("setText(currentKey")
assert "TYPE_TEXT_VARIATION_PASSWORD" in api and "IMPORTANT_FOR_AUTOFILL_NO" in api
assert "AIzaSy" not in api and not any(glyph in api for glyph in ("🔑","📋","🔗"))
assert "ScrollView scroll = new ScrollView(context);" in api
assert "scroll.addView(root" in api and "setCustomView(scroll);" in api
assert "stacked = tide && YumiorFormControls.stackFooter(" in api
assert "YumiorFormControls.styleInput(inputField, tokens, false, true)" in api
assert "YumiorFormControls.plainAction(" in api
assert "tokens == null" in block(forms,"public static void styleInput(")
assert "setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP))" in forms
assert "technicalLtr ? View.TEXT_DIRECTION_LTR" in forms
assert "setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP" in forms
assert "setInputType(" not in forms and "setText(" not in forms
assert "if (!(provider instanceof YumiorControls)) return field;" in forms
assert iface.count("YumiorFormControls.dialogInput(input, tideDialogProvider(), false, false)") == 3
imp=block(iface,"private void showImportProfileDialog(")
assert "YumiorFormControls.dialogInput(input, tideDialogProvider(), true, true)" in imp
assert "R.string.YumiImportProfilePreviewAction" in imp
assert imp.index("UiVariantProfile.isCompatibleJson") < imp.index("dialog.dismiss();") < imp.index("if (preview.isEmpty())")
assert imp.index("dialog.dismiss();") < imp.index("previewDialog, previewWhich")
assert imp.index("previewDialog, previewWhich") < imp.index("YumiConfig.setUiVariantProfile(imported)")
assert "previewDialog.isDismissed()" in imp and "UiStyleManager.getCurrent() != current" in imp
longclick=block(iface,"protected boolean onLongClick(")
assert longclick.index("dialog.dismiss();") < longclick.index("showRenamePresetDialog(preset)")
assert "else if (which == 1)" in longclick and "deleteUiStylePreset(preset.id)" in longclick
assert longclick.index("dialog.dismiss();",longclick.index("if (action == 0)")) < longclick.index("showYumiSpaceNameDialog(filter)")
keys=["YumiTideOpenAiWorkspace","YumiAiKeyConfigured","YumiAiModeChange","YumiAiLocalModelReady","YumiAiApiKeyHint","YumiImportProfilePreviewAction",
      "YumiAiGetApiKey","YumiAiDownloadLocal","YumiAiModelDownloaded","YumiAiLocalModeEnabledAfterDownload","YumiAiApiKeyDescription","YumiAiGetFreeKey"]
for locale in ("","-uk","-ru","-de"):
    tree=ET.parse(root/f"TMessagesProj/src/main/res/values{locale}/strings.xml")
    for key in keys:
        found=tree.findall(f"./string[@name='{key}']")
        assert len(found)==1 and bool(found[0].text), (locale,key)
        assert not any(glyph in found[0].text for glyph in ("🔑","📋","🔗","📥","✅")), (locale,key)

# Execute actual button callback, actual footer policy and actual progress label
# logic. Android services are intentionally narrow host doubles; never use real
# secure storage or credentials.
save=block(api,"saveBtn.setOnClickListener(")+");"
progress=block(ai,"private static String downloadProgressLabel(").replace(
    "org.telegram.messenger.AndroidUtilities.formatFileSize", "AndroidUtilities.formatFileSize")
footer=block(forms,"public static boolean stackFooter(")
fixture="""
import java.util.function.Consumer;
public class FormReplay {
    static int n;
    static void ck(boolean value, String reason) { n++; if(!value) throw new AssertionError(reason); }
    static class R { static class string {
        static int YumiAiKeySecureStorageError=1, YumiTideDownloadingPercent=2, YumiTideDownloadingBytes=3, Downloading=4;
    }}
    static class YumiLocale {
        static String getString(int key) { return Integer.toString(key); }
        static String formatString(String name,int key,Object... args) { return key+":"+args[0]; }
    }
    static class AndroidUtilities { static String formatFileSize(long bytes) { return bytes+"B"; } }
    static class android { static class widget { static class Toast {
        static final int LENGTH_LONG=1;
        static int notices;
        static Toast makeText(Object context,String text,int dur) { ck(text.equals("1"),"secure storage error"); return new Toast(); }
        void show() { notices++; }
    }}}
    static class YumiConfig {
        static boolean accept;
        static String last;
        static int writes;
        static boolean setAiApiKey(String value) { last=value; writes++; return accept; }
    }
    static class Button {
        boolean enabled=true;
        Consumer<Button> click;
        boolean isEnabled(){return enabled;}
        void setEnabled(boolean value){enabled=value;}
        void setOnClickListener(Consumer<Button> c){click=c;}
        void fire(){click.accept(this);}
    }
    static class Field { String value=""; String getText(){return value;} }
    interface Listener { void onKeySaved(String value); }
    final Button saveBtn = new Button();
    final Field inputField = new Field();
    final Object context = new Object();
    Listener listener;
    Consumer<Object> close;
    boolean dismissRequested, closed, allowed=true;
    java.util.function.BooleanSupplier saveAllowed = () -> allowed;
    boolean isDismissed(){return dismissRequested || closed;}
    void dismiss(){dismissRequested=true;}
    void setOnDismissListener(Consumer<Object> callback){close=callback;}
    void retire(){ closed=true; if(close!=null){var cb=close;close=null;cb.accept(this);} }
    void bind(){ %SAVE% }
    %FOOTER%
    %PROGRESS%
    public static void main(String[] args){
        var f=new FormReplay();
        final int[] callbacks={0};
        f.listener=key->{ck(f.closed,"success callback after actual dialog retirement"); ck(key.equals("test-value"),"original trimmed form input");callbacks[0]++;};
        f.inputField.value="  test-value  ";
        f.bind();
        f.allowed=false; f.saveBtn.fire();
        ck(YumiConfig.writes==0&&!f.dismissRequested&&f.saveBtn.enabled,"stale owner cannot invoke secure setter");
        f.allowed=true;
        YumiConfig.accept=false; f.saveBtn.fire();
        ck(!f.dismissRequested&&f.saveBtn.enabled&&callbacks[0]==0,"secure setter failure leaves editing available");
        ck(YumiConfig.writes==1&&android.widget.Toast.notices==1,"one setter and actual failure notice");
        YumiConfig.accept=true; f.saveBtn.fire();
        ck(f.dismissRequested&&!f.saveBtn.enabled&&callbacks[0]==0,"success retires, no early callback");
        f.saveBtn.fire(); ck(YumiConfig.writes==2,"duplicate click denied");
        f.retire(); f.retire(); ck(callbacks[0]==1,"callback delivered once");
        var retired=new FormReplay();retired.bind();retired.closed=true;retired.saveBtn.fire();
        ck(YumiConfig.writes==2,"dismissed sheet cannot invoke secure setter");
        var empty=new FormReplay();empty.bind();empty.saveBtn.fire();
        ck(empty.dismissRequested&&YumiConfig.last.isEmpty(),"original empty-input clear behavior preserved");
        ck(downloadProgressLabel(42,42,100).equals("2:42"),"real percent");
        ck(downloadProgressLabel(0,0,-1).equals("4"),"unknown total no made-up percent");
        ck(downloadProgressLabel(12,50,-1).equals("3:50B"),"unknown total uses actual received bytes");
        ck(downloadProgressLabel(-1,0,100).equals("4"),"invalid progress no metric");
        ck(downloadProgressLabel(101,101,100).equals("3:101B"),"invalid total not rendered as percent");
        for(int width:new int[]{0,240,320,359,360,390,500})
            for(float scale:new float[]{1f,1.24f,1.25f,1.8f,2f,Float.NaN,Float.POSITIVE_INFINITY})
                ck(stackFooter(width,scale)==(width<360||!Float.isFinite(scale)||scale>=1.25f),"stack policy");
        System.out.println("PASS: "+n+" actual extracted form callbacks/metric/fit assertions (host synthetic)");
    }
}
""".replace("%SAVE%",save).replace("%PROGRESS%",progress).replace("%FOOTER%",footer)
with tempfile.TemporaryDirectory(prefix="yumior-form-") as tmp:
    java=Path(tmp)/"FormReplay.java"
    java.write_text(fixture)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","--release","17","-d",tmp,str(java)],check=True)
    subprocess.run(["java","-cp",tmp,"FormReplay"],check=True)
print("PASS: form source, owner/modal route, locale and no secret display guards")
