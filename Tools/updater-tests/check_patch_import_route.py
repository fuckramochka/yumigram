#!/usr/bin/env python3
"""Static boundary checks, in addition to executable parser/admission tests. No device claim."""
from pathlib import Path
from xml.etree import ElementTree as ET
root=Path(__file__).resolve().parents[2]
base=root/'TMessagesProj/src/main'
ns='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(base/'AndroidManifest.xml').getroot()
activity=next(e for e in manifest.iter('activity') if e.get(ns+'name')=='org.telegram.messenger.yumigram.update.YumiPatchImportActivity')
assert activity.get(ns+'exported')=='true'
filters=activity.findall('intent-filter'); assert len(filters)==3
def actions(f): return {e.get(ns+'name') for e in f.findall('action')}
def types(f): return {e.get(ns+'mimeType') for e in f.findall('data') if e.get(ns+'mimeType')}
assert actions(filters[0])==actions(filters[1])=={'android.intent.action.VIEW'}
assert actions(filters[2])=={'android.intent.action.SEND'}
assert all({d.get(ns+'scheme') for d in f.findall('data') if d.get(ns+'scheme')}=={'content'} for f in filters[:2])
assert all(not any(d.get(ns+x) for x in ('host','path','pathPattern','pathPrefix','pathSuffix')) for f in filters for d in f.findall('data'))
assert types(filters[0])=={'application/vnd.yumigram.patch'}
assert types(filters[1])=={'application/octet-stream','application/x-yumpatch','application/yumpatch'}
assert types(filters[2])==types(filters[0])|types(filters[1])
assert all(d.get(ns+'scheme') is None for d in filters[2].findall('data'))
assert all([c.get(ns+'name') for c in f.findall('category')]==['android.intent.category.DEFAULT'] for f in filters)
# Octet-stream must match opaque provider paths; no wildcard subscription for images,
# videos, APKs or arbitrary unrelated MIME types. The activity still gates on user
# confirmation, content URI, format, base digest, and ordinary Android installer.
# A valid patch could reconstruct successfully but fail at handoff if the
# existing package installer permission or private FileProvider route regresses.
assert any(e.get(ns+'name')=='android.permission.REQUEST_INSTALL_PACKAGES' for e in manifest.findall('uses-permission'))
provider=next(e for e in manifest.iter('provider') if e.get(ns+'authorities')=='${applicationId}.provider')
assert provider.get(ns+'exported')=='false' and provider.get(ns+'grantUriPermissions')=='true'
paths=next(e for e in provider.findall('meta-data') if e.get(ns+'name')=='android.support.FILE_PROVIDER_PATHS')
assert paths.get(ns+'resource')=='@xml/provider_paths'
provider_paths=ET.parse(base/'res/xml/provider_paths.xml').getroot()
assert any(e.get('path')=='.' for e in provider_paths.findall('cache-path'))
package=base/'java/org/telegram/messenger/yumigram/update'
ui=(package/'YumiPatchImportActivity.java').read_text(); importer=(package/'YumiPatchImporter.java').read_text(); manager=(package/'YumiUpdateManager.java').read_text(); settings=(base/'java/org/telegram/ui/YumiUpdateActivity.java').read_text()
assert '"content".equals(source.getScheme())' in ui
utilities=(base/'java/org/telegram/messenger/AndroidUtilities.java').read_text()
assert 'openOrdinaryYumiPatch(message, f, activity)' in utilities and 'if (!restrict && openOrdinaryYumiPatch' in utilities
assert 'message.messageOwner.noforwards' in utilities and 'isPeerNoForwards(message.getDialogId())' in utilities and 'message.isSecretMedia()' in utilities
assert 'FileProvider.getUriForFile(activity, activity.getPackageName() + ".provider", file)' in ui
assert 'intent.setClass(activity, YumiPatchImportActivity.class)' in ui and 'intent.setDataAndType(source, MIME)' in ui
assert 'name.toLowerCase(Locale.ROOT).endsWith(".yumpatch")' in ui
assert 'Intent.ACTION_SEND.equals(incoming.getAction())'  in ui and 'Intent.EXTRA_STREAM' in ui
assert 'pickerIntent(Intent.ACTION_OPEN_DOCUMENT)' in ui and 'pickerIntent(Intent.ACTION_GET_CONTENT)' in ui
assert 'setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)' in ui
assert 'state.putBoolean(PICK_PENDING, awaitingPicker)' in ui and 'awaitingPicker = state.getBoolean(PICK_PENDING, false)' in ui
assert 'if (!awaitingPicker) finish();' in ui and 'if (request != PICK || !awaitingPicker) return;' in ui
assert 'if (error instanceof YumiDeltaPatch.BaseMismatchException)' in ui and 'error instanceof YumiDeltaPatch.UnsupportedFormatException' in ui
assert settings.count('items.add(UItem.asButton(ID_OPEN_PATCH,')==2
assert 'return ID_OPEN_PATCH;' in settings
assert 'setPositiveButton(text(R.string.YumiPatchVerify), (d, w) -> importPatch(source))' in ui
assert 'setPositiveButton(text(R.string.YumiUpdateInstallNow), (d, w) -> install())' in ui
assert 'installVerifiedLocalPatch(this, candidate,' in ui and 'handedOff = true' in ui
assert 'YumiUpdateApkChecks.matchesSha256(candidate.apk, candidate.targetSize, candidate.targetSha256)' in ui
assert 'PERMISSION_SETTINGS_OPENED' in ui and 'showReady(true)' in ui
assert 'new File(basePath)' in importer and 'YumiDeltaPatch.apply' in importer
assert 'YumiPatchInstallPolicy.accepts' in importer and 'YumiUpdateManager.hasMatchingSigner(installed, target)' in importer
assert 'hasCompatibleNativeLibrary(published)' in importer and 'getCanonicalFile().equals(directory)' in importer
assert 'launchInstaller(activity, patch.apk, true' in manager and 'patch.stillCurrent(activity)' in manager
assert 'ID_OPEN_PATCH = 11' in settings and 'YumiPatchImportActivity.openPicker(getParentActivity())' in settings
keys={'YumiPatchTitle','YumiPatchConfirm','YumiPatchVerify','YumiPatchProcessing','YumiPatchReady','YumiPatchReadyInfo','YumiPatchPermission','YumiPatchFailed','YumiPatchChooserTitle','YumiPatchPickerUnavailable','YumiPatchCannotOpen','YumiPatchWrongBase','YumiPatchWrongFormat'}
for locale in ('values','values-uk','values-ru','values-de'):
    strings=ET.parse(base/'res'/locale/'strings.xml').getroot(); hits=[e for e in strings if e.get('name') in keys]
    assert len(hits)==len(keys) and {e.get('name') for e in hits}==keys and all(e.text and e.text.strip() for e in hits), locale
print('PASS local patch URI associations, two explicit user actions, private path, real signer/ABI checks, existing installer and 52 localized labels')
