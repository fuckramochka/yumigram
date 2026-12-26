"""Extract the production Actions attempt methods and enforce the route boundaries."""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

root = Path(sys.argv[1])
main = root / "TMessagesProj/src/main"
ui = (main / "java/org/telegram/ui/YumiUpdateActivity.java").read_text()
manager = (main / "java/org/telegram/messenger/yumigram/update/YumiUpdateManager.java").read_text()
dev = (main / "java/org/telegram/messenger/yumigram/update/YumiDevUpdateManager.java").read_text()

def middle(source, start, end):
    return source.split(start, 1)[1].split(end, 1)[0]

fields = "    private static final long DEV_INSTALL_TIMEOUT_MS = " + middle(
    ui, "    private static final long DEV_INSTALL_TIMEOUT_MS = ", "    private LinearLayout devProgressView;")
methods = "    private void cancelDeveloperInstall()" + middle(
    ui, "    private void cancelDeveloperInstall()", "    private void showDeveloperUpdateError")
success = middle(ui, "public void onSuccess(YumiDevUpdateManager.VerifiedArtifact apk)", "public void onError")
assert success.index("activity.devOperation = null") < success.index("activity.renderDeveloperProgress()") < success.index("if (auto) activity.startDeveloperInstall(apk)")
assert "activity.canAutoInstallDeveloperResult(operation)" in success
assert "activity.devArtifactOwner = operation" in success
assert "activity.developerOwnerCurrent(activity.devArtifactOwner)" in methods
assert "YumiActionsInstalling" not in ui
assert "YumiUpdateManager.installApk(getParentActivity(), readyApkFile);" in ui
assert "cancelDeveloperInstall();" in middle(ui, "public void onFragmentDestroy()", "private boolean canUpdateDownloadUi")
assert "cancelDeveloperInstall();" in middle(ui, "public void onPause()", "private void syncDownloadState")
install = middle(dev, "public static void install(Activity", "private static long packageVersionCode")
assert install.index("matchesSha256") < install.index("runOnUIThread") < install.index("installVerifiedActionsApk")
assert "getToken()" not in install and "HttpURLConnection" not in install
assert "if (!stillCurrent.getAsBoolean()) return;" in install
assert "private VerifiedArtifact(File apk, long size, String digest)" in dev
assert "ChecksumFile checksum = readChecksum(zis)" in dev and "MAX_ARTIFACT_ENTRIES" in dev
assert "YumiUpdateApkChecks.matchesSha256(apkFile, extractedBytes, expectedDigest)" in dev
assert "launchInstaller(activity, apkFile, false, () -> true)" in manager
assert "launchInstaller(activity, artifact.apkFile(), true, stillCurrent)" in manager
assert "FLAG_GRANT_READ_URI_PERMISSION" in manager and "FLAG_GRANT_WRITE_URI_PERMISSION" not in manager
assert "Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES" in manager
assert manager.count("if (!canHandoff(activity, verifiedActions, stillCurrent))") == 3
for lang in ["values", "values-ru", "values-uk"]:
    root_res = ET.parse(main / "res" / lang / "strings.xml")
    for key in ["YumiActionsInstallUnavailable", "YumiActionsInstallRecheck", "YumiActionsInstallOlder"]:
        [entry] = root_res.findall(f"string[@name='{key}']")
        assert entry.text and len(entry.text.strip()) > 8, (lang, key)
template = Path(__file__).with_name("InstallUiFixture.java.in").read_text()
Path(sys.argv[2]).write_text(template.replace("/* FIELDS */", fields)
                            .replace("/* METHODS */", methods.replace("YumiUpdateActivity", "InstallUiFixture")))
print("PASS: verified Actions-only installer, unchanged release routing, bounded UI and EN/RU/UK outcomes")
