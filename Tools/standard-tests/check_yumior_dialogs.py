#!/usr/bin/env python3
"""Portable TIDE dialog source contract. Baseline behavior hashes pinned to O19.
No app data, APK/device run or credential reads. Usage: python verify_tide_dialogs.py [repo root].
"""
from pathlib import Path
import hashlib,sys
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path.cwd()
prefix="TMessagesProj/src/main/java/"
checks=0
def ck(x,label):
 global checks
 assert x,label
 checks+=1
def src(f):return (root/f).read_text()
def method(s,needle):
 a=s.index(needle);i=s.index('{',a);level=1
 for j in range(i+1,len(s)):
  level+=(s[j]=='{')-(s[j]=='}')
  if level==0:return s[a:j+1]
 raise AssertionError(needle)
def normalize(s):
 return s.replace(', tideDialogProvider()', '').replace(', YumiorPageDecoration.providerFor(listView, getResourceProvider())','').replace(', getResourceProvider()','')
expected=[('TMessagesProj/src/main/java/org/telegram/ui/YumiInterfaceSettingsActivity.java', 'protected void onClick(', 'c557022e14f6212a97bb9ab432e75387fde986337014f914952e5a328216e159'), ('TMessagesProj/src/main/java/org/telegram/ui/YumiPlayerSettingsActivity.java', 'protected void onClick(', '12ad6ed1841475dccfb8a01f8a72346674c42008ec4543c3b5c79ac929e2d6c0'), ('TMessagesProj/src/main/java/org/telegram/ui/YumiAiSettingsActivity.java', 'protected void onClick(', '870e246640ae5480a316f9687e109d9f68c416c14f40dbe5b39489781d3ef2d5'), ('TMessagesProj/src/main/java/org/telegram/ui/YumiUpdateActivity.java', 'protected void onClick(', 'b49095423cba5c88843d781bbb786d8acb967a7dc74773650c1bb5148f64878e'), ('TMessagesProj/src/main/java/org/telegram/ui/YumiMusicFavoritesActivity.java', 'protected void onClick(', '679cbc148f00e310b8e31a178bbd450895a82a76eaad33de8add291188606afa'), ('TMessagesProj/src/main/java/org/telegram/ui/YumiDiagnosticsActivity.java', 'protected void onClick(', 'e72b587b73a7892066d69a6e610eb9810690fce563d38f24e7d88cb5dd29c02c'), ('TMessagesProj/src/main/java/org/telegram/ui/Components/YumiApiKeyBottomSheet.java', 'visibilityButton.setOnClickListener(', '04b9837dd96f8434e1639ff37eced9b37e07534337d00fd124207e14d8cc640d'), ('TMessagesProj/src/main/java/org/telegram/ui/Components/YumiApiKeyBottomSheet.java', 'pasteButton.setOnClickListener(', '498ea9c412573c4b14d9e853056fd9c6ffd50f4e1ca10c08c84b4aa794dda261'), ('TMessagesProj/src/main/java/org/telegram/ui/Components/YumiApiKeyBottomSheet.java', 'getKeyLink.setOnClickListener(', '5a0db202bcc3ed68cafc0a06357924a98b5575057c2b0290aecfd9767b9b5183'), ('TMessagesProj/src/main/java/org/telegram/ui/Components/YumiApiKeyBottomSheet.java', 'saveBtn.setOnClickListener(', 'e605d79992dd8beb738ba73c4c375a4335dfcff3be25908f63b168fa56a7fe7c'), ('TMessagesProj/src/main/java/org/telegram/ui/Components/YumiWheelPickerDialog.java', 'confirmButton.setOnClickListener(', '9d41d6d6e9d4be2a6fe15514bc6dbb6ed5a53f4658898464f0ee0fa25190757e'), ('TMessagesProj/src/main/java/org/telegram/ui/Components/YumiWheelPickerDialog.java', 'holder.itemView.setOnClickListener(', '83dc82eeb01d487bb2ee8e9963ea6722e85b2e3f8bf0b7996b6b593423ae8ee1'), ('TMessagesProj/src/main/java/org/telegram/ui/Components/YumiWheelPickerDialog.java', 'public void onScrollStateChanged(', 'a3583a9a05255b858e6fa789485c9986a7c0d3bfdaf3fc255c4d6244f2ac0c6a'), ('TMessagesProj/src/main/java/com/exteragram/messenger/badges/UserBadgeSpan.java', 'motionChoices.setOnCheckedChangeListener(', 'c03068cd230cce582ae3f4f87014a1e1d9dab6991fe6ba0e806b1befab939cac'), ('TMessagesProj/src/main/java/com/exteragram/messenger/badges/UserBadgeSpan.java', 'public void open(View host)', 'ce846d7eb2be59aac3292456b8e917e5caba57decffbee3c992ad8152694f68c')]

for f,n,digest in expected:
 body=method(src(f),n)
 if f.endswith("YumiUpdateActivity.java") and n=="protected void onClick(":
  route = '            case ID_OPEN_PATCH:\n                org.telegram.messenger.yumigram.update.YumiPatchImportActivity.openPicker(getParentActivity());\n                break;\n'
  if route in body:
   ck(body.count(route)==1,"T8 patch route unique")
   body=body.replace(route,"",1)
  body=body.replace('downloadProgress = YumiLocale.getString(R.string.YumiUpdatePreparingDownload);','downloadProgress = "0%";',1)
  body=body.replace('                devProgressBar.setVisibility(View.INVISIBLE);\n','',1)
 # T4 adds exactly one approved no-op guard for the custom choice wrapper.
 # The original action path remains pinned; the final candidate pins its entire new body.
 if f.endswith("YumiInterfaceSettingsActivity.java") and n=="protected void onClick(" and "item.view instanceof YumiorChoiceGroup" in body:
  digest="14ebf7343dde661c30ff435dbab59ef40ddc9b3a2ffe7fa10a774a40764c5232"
 ck(hashlib.sha256(normalize(body).encode()).hexdigest()==digest,f+" "+n+" dispatch/mutation unchanged")
key=src(prefix+"org/telegram/ui/Components/YumiApiKeyBottomSheet.java")
for text in ["this(context, currentKey, null, listener);","provider instanceof org.telegram.ui.Components.yumior.YumiorControls","TYPE_TEXT_VARIATION_PASSWORD","inputField.setText(currentKey != null ? currentKey : \"\");","if (!YumiConfig.setAiApiKey(key))","styleTideKeyAction(visibilityButton, tokens)","keyActions.addView(visibilityButton","keyActions.addView(pasteButton"]:
 ck(text in key,"key dialog "+text)
# T6 presentation changes must stay explicit to the TIDE provider and retain native actions.
for text in ["YumiorFormControls.styleInput", "tokens.rowSurface", "((YumiorControls) provider).getTokens()",
             "styleTideKeyAction(pasteButton, tokens)", "styleTideAction(saveBtn, tokens, true)",
             "styleTideAction(cancelBtn, tokens, false)", "YumiorStyle.isRtl(root)", "YumiorTokens.MIN_TARGET_DP",
             "YumiorStyle.CHOICE_RADIUS_DP", "inputField.setSingleLine(true);",
             "cancelBtn.setOnClickListener(v -> dismiss());", "ScrollView scroll = new ScrollView(context)",
             "YumiorFormControls.plainAction", "setOnDismissListener(dialog -> listener.onKeySaved(key))"]:
 ck(text in key,"T10 form control "+text)
ck(all(glyph not in key for glyph in ("🔑","📋","🔗")),"no ornament as icon")
wheel=src(prefix+"org/telegram/ui/Components/YumiWheelPickerDialog.java")
for text in ["this(context, title, items, initialIndex, null, listener);","provider instanceof org.telegram.ui.Components.yumior.YumiorControls","listener.onSelected(selectedIndex, items.get(selectedIndex));","Math.max(48, Math.min(112,","final int viewportDp = tide ? rowHeightDp * 3 : 174;","final int paddingDp = (viewportDp - rowHeightDp) / 2;","super(context, false, provider);","info.setChecked(host.isSelected());"]:
 ck(text in wheel,"wheel "+text)
for text in ["((YumiorControls) provider).getTokens()", "tide ? tokens.rowSurface : accent & 0x1FFFFFFF", "tide ? tokens.divider : accent",
             "YumiorStyle.ripple(tokens.accent, tokens.onAccent, YumiorTokens.PILL_RADIUS_DP)",
             "confirmButton.setMinimumHeight(dp(YumiorTokens.MIN_TARGET_DP))", "YumiorStyle.isRtl(root)",
             "text.setDuplicateParentStateEnabled(true)", "android.R.attr.state_selected", "tokens.secondaryInk",
             "float scale = tide ? 1f", "float alpha = tide ? 1f"]:
 ck(text in wheel,"TIDE wheel control "+text)
for text in ["buildTideList(context, title)", "new RadioButton(context)", "row.setMaxLines(Integer.MAX_VALUE)",
             "row.setChecked(checked)", "root.addView(apply", "scroll.addView(root", "setCustomView(scroll)",
             "tideViewportBound", "setOnDismissListener((android.content.DialogInterface.OnDismissListener)"]:
 ck(text in wheel,"T10 accessible native radio list "+text)
badge=src(prefix+"com/exteragram/messenger/badges/UserBadgeSpan.java")
for text in ["showGallery(host, null);","showInfo(host, badge, null);","public static void showGallery(View host, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider)","prefs.edit().putInt(\"badgeMotion\", next).apply();","provider instanceof org.telegram.ui.Components.yumior.YumiorControls ? 48 : 44","row.setOnClickListener(v -> showInfo(host, badgeId, provider));"]:
 ck(text in badge,"badge "+text)
page=src(prefix+"org/telegram/ui/YumiSettingsPage.java")
ck("return YumiorPageDecoration.providerFor(listView, getResourceProvider());" in page,"settings dialog scoped provider")
decor=src(prefix+"org/telegram/ui/Components/yumior/YumiorPageDecoration.java")
ck("return provider instanceof YumiorControls ? provider : fallback;" in decor,"explicit native provider boundary")
ai=src(prefix+"org/telegram/ui/YumiAiSettingsActivity.java")
for text in ["YumiConfig.getAiApiKey(), tideDialogProvider(), key ->","models, initialIndex, tideDialogProvider(), (index, value) ->","names, initialIndex, tideDialogProvider(), (index, value) ->"]:
 ck(text in ai,"AI scoped entry")
# Android platform AlertDialog.Builder has Context/int overload, not Telegram's provider.
update=src(prefix+"org/telegram/ui/YumiUpdateActivity.java")
ck("import android.app.AlertDialog;" in update,"update uses platform AlertDialog")
ck(update.count("new AlertDialog.Builder(")==1,"single platform token form, inline validation")
ck("new AlertDialog.Builder(ctx)" in update,"developer-token dialog uses platform constructor")
ck("YumiorFormControls.dialogInput(" in update and "input.setError(" in update,"inline token form error")
ck("new AlertDialog.Builder(ctx, tideDialogProvider())" not in update and "new AlertDialog.Builder(getParentActivity(), tideDialogProvider())" not in update,"no Telegram provider argument in platform dialogs")
print(f"PASS {checks} pinned behavior/ABI/explicit-provider source checks")
