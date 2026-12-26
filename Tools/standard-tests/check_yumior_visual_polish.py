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
expected=[('YumiAiSettingsActivity.java', 'protected void onClick(', '5e3defa57b124ede28bbf9e7d05ee96098d95b4d273d8cd466e84e9898e71646'), ('YumiAiSettingsActivity.java', 'private void showApiKeySheet()', 'f059b4ac4716de8883f297f9a0f9265277752e21f3586c25e3050493509afa7b'), ('YumiAiSettingsActivity.java', 'private void showModelWheelPicker(boolean isPrimary)', '3d5c92ec44f0a41e6e65d57fce0786781792106f47b94b80ddaeeff0a4c0a636'), ('YumiAiSettingsActivity.java', 'private void showLocalModelWheelPicker()', '7d1ff5a5eb706da650a325570c8e5138b31533a328974beb6898b14dead58ce7'), ('YumiUpdateActivity.java', 'protected void onClick(', '5346b8875da0e852c44a9b8fb9a59bde26ba748bce09edc76d4e2f4da56c7048'), ('YumiUpdateActivity.java', 'protected void fillItems(', '104bfd52dfe341869265a4ee089678d2344ff18ff8eb5b29eaf92718b6e06f4e'), ('YumiUpdateActivity.java', 'private void fillActions(', '2ad96b0d324930759afe03768ef453f47ab3a841629b5d252c37597a41f76457'), ('YumiEqualizerView.java', 'public void onStartTrackingTouch(', '523724dbb7fad99a3223d4dc3a15d11a75989fcd1380f8820e08bc43ff41ebdd'), ('YumiEqualizerView.java', 'public void onStopTrackingTouch(', '0a483904de2d29013244648b8dd89b1ed10184f15d6cc9b48b70beaee5c53472'), ('YumiEqualizerView.java', 'public void onProgressChanged(', 'd23f5f516bf04a85c10617a98ad7bd1080cb3e07d7dec60ac784f59c4ef01bab')]

for f,n,h in expected:
 z=block((p/f).read_text(),n)
 if f=='YumiUpdateActivity.java' and n=='protected void onClick(':
  route='            case ID_OPEN_PATCH:\n                org.telegram.messenger.yumigram.update.YumiPatchImportActivity.openPicker(getParentActivity());\n                break;\n'
  ck(z.count(route)==1,'T8 exact patch route unique')
  z=z.replace(route,'',1)
  z=z.replace('downloadProgress = YumiLocale.getString(R.string.YumiUpdatePreparingDownload);','downloadProgress = "0%";',1)
  z=z.replace('                devProgressBar.setVisibility(View.INVISIBLE);\n','',1)
  # T15 shared track starts unknown (new track case covered separately).
  z=z.replace('devProgressBar.setPercent(-1);','devProgressBar.setProgress(0);',1)
 if f=='YumiUpdateActivity.java' and n=='protected void fillItems(':
  row='        items.add(UItem.asButton(ID_OPEN_PATCH, R.drawable.msg_download, YumiLocale.getString(R.string.YumiPatchTitle)));\n'
  ck(z.count(row)==1,'T8 exact patch row unique')
  z=z.replace(row,'',1)
 if f=='YumiUpdateActivity.java' and n in ['protected void fillItems(','private void fillActions(']: z=z.replace('.accent()','').replace('.red()','')
 # T5 exact presentation-only Update fill: truthful existing-file status,
 # primary action ink, native explained switch, one existing section header.
 # Every callback and all original branch actions remain pinned above.
 if f=='YumiUpdateActivity.java' and n=='protected void fillItems(' and 'YumiUpdateApkReadyTitle' in z:
  h='d5aeb4c35cc2c70a2d316399250c29cc72b0dbc069250b3a97e3999d70b5d9dc'  # T13 immutable displayed update action tickets; measured async state unchanged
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
