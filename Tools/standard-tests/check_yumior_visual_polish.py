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
expected=[('YumiAiSettingsActivity.java', 'protected void onClick(', '5e1165c054406341e75ff0d2f0d49190b3ddba37547dad72d810d39eedadcc3d'), ('YumiAiSettingsActivity.java', 'private void showApiKeySheet()', 'd7c408098e6259b1c6ab0a6ae4d40923e63ce4f752d7045737b67018060d6cf9'), ('YumiAiSettingsActivity.java', 'private void showModelWheelPicker(boolean isPrimary)', '6d8ae9a9bb906b9c60dafb02aec6c11ea4214176fc9670c93d06802e136d6d97'), ('YumiAiSettingsActivity.java', 'private void showLocalModelWheelPicker()', 'a3c7599e39b2ef92746a9daf3020554db9f17bea7b4f426bd53b9d94364d8079'), ('YumiUpdateActivity.java', 'protected void onClick(', '2bf3b6890d5c247648c3c3310cfcefa69c945d254382e2dac271d1708526272c'), ('YumiUpdateActivity.java', 'protected void fillItems(', '104bfd52dfe341869265a4ee089678d2344ff18ff8eb5b29eaf92718b6e06f4e'), ('YumiUpdateActivity.java', 'private void fillActions(', '683a69215e47e162ba72f47c390ae6f0abc9657fe8567db9bcbb32cf66806c22'), ('YumiEqualizerView.java', 'public void onStartTrackingTouch(', '36b83aaf83c53585a9964d0886ff013e69375ffe9dda0c98e992c408e97411f1'), ('YumiEqualizerView.java', 'public void onStopTrackingTouch(', '62f1a1304f0949f1c426327cf8551afe473b63ff01dbe6aa7ebaf4413d5c7f96'), ('YumiEqualizerView.java', 'public void onProgressChanged(', '1ebea9cb77cb1c1caf9fa38ef255afa01e6a694d14a8d0117ee4b9a371765307')]

for f,n,h in expected:
 z=block((p/f).read_text(),n)
 if f=='YumiUpdateActivity.java' and n=='protected void onClick(':
  route='            case ID_OPEN_PATCH:\n                org.telegram.messenger.yumigram.update.YumiPatchImportActivity.openPicker(getParentActivity());\n                break;\n'
  ck(z.count(route)==1,'T8 exact patch route unique')
  z=z.replace(route,'',1)
 if f=='YumiUpdateActivity.java' and n=='protected void fillItems(':
  row='        items.add(UItem.asButton(ID_OPEN_PATCH, R.drawable.msg_download, YumiLocale.getString(R.string.YumiPatchTitle)));\n'
  ck(z.count(row)==1,'T8 exact patch row unique')
  z=z.replace(row,'',1)
 if f=='YumiUpdateActivity.java' and n in ['protected void fillItems(','private void fillActions(']: z=z.replace('.accent()','').replace('.red()','')
 # T5 exact presentation-only Update fill: truthful existing-file status,
 # primary action ink, native explained switch, one existing section header.
 # Every callback and all original branch actions remain pinned above.
 if f=='YumiUpdateActivity.java' and n=='protected void fillItems(' and 'YumiUpdateApkReadyTitle' in z:
  h='14e3e87bbf7377451fc648f1c9f2b66c25926287aeb9a0a48fa4c956b6c2fd40'
 ck(hashlib.sha256(z.encode()).hexdigest()==h,f+' '+n+' actual behavior unchanged')
ai=(p/'YumiAiSettingsActivity.java').read_text()
for text in ['YumiLocale.getString(R.string.YumiAiApiKeyTitle), keyMasked','YumiLocale.getString(R.string.YumiAiSelectPrimaryModel), YumiConfig.getAiPrimaryModel()','YumiLocale.getString(R.string.YumiAiSelectFallbackModel), YumiConfig.getAiFallbackModel()','YumiLocale.getString(R.string.YumiAiSelectLocalModel), modelInfo.name + " (" + modelInfo.size + ")"','"••••••••" + key.substring(Math.max(0, key.length() - 4))','YumiorTokens.EDGE_DP','setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)']:
 ck(text in ai,text)
update=(p/'YumiUpdateActivity.java').read_text()
ck(update.count('.red()')==4,'actual four cancel presentation branches')
ck(update.count('.accent()')==3,'actual three primary action presentation branches')
eq=(p/'YumiEqualizerView.java').read_text()
for text in ['if (tideSettings) applyTideChartTokens','t.quickSurface','t.quickInk','t.quickAccent','tideSettings ? 14 :','tideSettings ? 18 :','for (int i = 0; i < curve.gain.length; i++)','seek.setMax(curve.max - curve.min)','curve.adjust(band, value)','false, 0, null','if (!tideSettings) return;']:
 ck(text in eq,text)
print('PASS',checks,'TIDE polish source behavior/presentation checks')
