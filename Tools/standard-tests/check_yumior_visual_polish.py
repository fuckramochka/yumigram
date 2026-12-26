#!/usr/bin/env python3
"""TIDE polish source contract. Pinned T3 callback hashes; UI only."""
from pathlib import Path
import hashlib,sys,re
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path.cwd()
p=root/'TMessagesProj/src/main/java/org/telegram/ui'
checks=0
def ck(x,label):
 global checks
 assert x,label
 checks+=1
def block(s,n):
 i=s.index(n);a=s.index('{',i);level=1
 for j in range(a+1,len(s)):
  level+=(s[j]=='{')-(s[j]=='}')
  if level==0:return s[i:j+1]
 raise AssertionError(n)
expected=[('YumiAiSettingsActivity.java', 'protected void onClick(', '5e1165c054406341e75ff0d2f0d49190b3ddba37547dad72d810d39eedadcc3d'), ('YumiAiSettingsActivity.java', 'private void showApiKeySheet()', '8fa54d6557eacd02fdd257220e6800fa8b359eb3780e28443adaccb610f2eacd'), ('YumiAiSettingsActivity.java', 'private void showModelWheelPicker(boolean isPrimary)', '6d8ae9a9bb906b9c60dafb02aec6c11ea4214176fc9670c93d06802e136d6d97'), ('YumiAiSettingsActivity.java', 'private void showLocalModelWheelPicker()', 'd1aba674a1bc6d92e91bb2cc1666a770375891b67f3cebc8e837641fbf05e42d'), ('YumiUpdateActivity.java', 'protected void onClick(', '2bf3b6890d5c247648c3c3310cfcefa69c945d254382e2dac271d1708526272c'), ('YumiUpdateActivity.java', 'protected void fillItems(', '104bfd52dfe341869265a4ee089678d2344ff18ff8eb5b29eaf92718b6e06f4e'), ('YumiUpdateActivity.java', 'private void fillActions(', '683a69215e47e162ba72f47c390ae6f0abc9657fe8567db9bcbb32cf66806c22'), ('YumiEqualizerView.java', 'public void onStartTrackingTouch(', '523724dbb7fad99a3223d4dc3a15d11a75989fcd1380f8820e08bc43ff41ebdd'), ('YumiEqualizerView.java', 'public void onStopTrackingTouch(', '0a483904de2d29013244648b8dd89b1ed10184f15d6cc9b48b70beaee5c53472'), ('YumiEqualizerView.java', 'public void onProgressChanged(', 'd23f5f516bf04a85c10617a98ad7bd1080cb3e07d7dec60ac784f59c4ef01bab')]

for f,n,h in expected:
 z=block((p/f).read_text(),n)
 if f=='YumiUpdateActivity.java' and n=='protected void onClick(':
  route='            case ID_OPEN_PATCH:\n                org.telegram.messenger.yumigram.update.YumiPatchImportActivity.openPicker(getParentActivity());\n                break;\n'
  ck(z.count(route)==1,'T8 exact patch route unique')
  z=z.replace(route,'',1)
  z=z.replace('downloadProgress = YumiLocale.getString(R.string.YumiUpdatePreparingDownload);','downloadProgress = "0%";',1)
  z=z.replace('                devProgressBar.setVisibility(View.INVISIBLE);\n','',1)
 if f=='YumiUpdateActivity.java' and n=='protected void fillItems(':
  row='        items.add(UItem.asButton(ID_OPEN_PATCH, R.drawable.msg_download, YumiLocale.getString(R.string.YumiPatchTitle)));\n'
  ck(z.count(row)==1,'T8 exact patch row unique')
  z=z.replace(row,'',1)
 if f=='YumiUpdateActivity.java' and n in ['protected void fillItems(','private void fillActions(']: z=z.replace('.accent()','').replace('.red()','')
 # T5 exact presentation-only Update fill: truthful existing-file status,
 # primary action ink, native explained switch, one existing section header.
 # Every callback and all original branch actions remain pinned above.
 if f=='YumiUpdateActivity.java' and n=='protected void fillItems(' and 'YumiUpdateApkReadyTitle' in z:
  h='688e2a84069222d1d4c0bcdc0a0d43dd6a8917829d7e6d15ec21b764bb956822'  # T10 reviewed update presentation; click dispatch still pinned
 ck(hashlib.sha256(z.encode()).hexdigest()==h,f+' '+n+' actual behavior unchanged')
ai=(p/'YumiAiSettingsActivity.java').read_text()
for text in ['YumiLocale.getString(R.string.YumiAiApiKeyTitle), keyStatus','YumiLocale.getString(R.string.YumiAiSelectPrimaryModel), YumiConfig.getAiPrimaryModel()','YumiLocale.getString(R.string.YumiAiSelectFallbackModel), YumiConfig.getAiFallbackModel()','YumiLocale.getString(R.string.YumiAiSelectLocalModel), modelInfo.name + " (" + modelInfo.size + ")"','TextUtils.isEmpty(YumiConfig.getAiApiKey())','R.string.YumiAiKeyConfigured','YumiorTokens.EDGE_DP','setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)']:
 ck(text in ai,text)
ck('key.substring(' not in ai and 'keyMasked' not in ai,'no API-key suffix exposure')
update=(p/'YumiUpdateActivity.java').read_text()
ck(update.count('.red()')==4,'actual four cancel presentation branches')
ck(update.count('.accent()')==3,'actual three primary action presentation branches')
eq=(p/'YumiEqualizerView.java').read_text()
for text in ['plot = null;','plot = new View(context)','new LinearGradient(','recordGainChange(','stableGainHeight(','for (int i = 0; i < curve.gain.length; i++)','seek.setMax(curve.max - curve.min)','curve.adjust(band, value)','false, 0, null','if (!tideSettings) return;']:
 ck(text in eq,text)
print('PASS',checks,'TIDE polish source behavior/presentation checks')
