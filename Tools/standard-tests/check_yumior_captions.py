#!/usr/bin/env python3
"""TIDE caption visuals; native link, text, spacer and accessibility contract."""
from pathlib import Path
import hashlib,sys
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path.cwd()
base=root/'TMessagesProj/src/main/java/org/telegram/ui'
cell=(base/'Cells/TextInfoPrivacyCell.java').read_text()
adapter=(base/'Components/UniversalAdapter.java').read_text()
checks=0
def ck(test,label):
 global checks
 assert test,label
 checks+=1
def block(s,n):
 i=s.index(n); a=s.index('{',i); level=1
 for j in range(a+1,len(s)):
  level+=(s[j]=='{')-(s[j]=='}')
  if level==0: return s[i:j+1]
 raise ValueError(n)
pins={'public void updateRTL()': '351d9702e884112a68b5e49a2833337cd6626816464914e61acfe7c227bb084d', 'protected void onMeasure(': '51684d18a7d359cf7ac111141e0fe1890dbad69a97f2463f2c317d4b16a4e963', 'public void setText(CharSequence': 'bddaefdbedfacb899aa3022142c84d969455248de921924104667532ba4e187c', 'public void setTextColor(': '6f1a366c6d7c1907eeb79589605c03e3816eb78293ad76e0d1efa8bde92ec401', 'public void setTextColorByKey(': '00e851d11f36b5bbac71510829bd3f144ed1796037b02c69ddec761aba2db661', 'public void setTextGravity(': 'f13aecd00d01d84d59524182908a249263aa48785541e3f3d35f69f4158b7f85', 'public void onInitializeAccessibilityNodeInfo(': '73f7a0cd6e5eff6ab81aa04bd7ba5da7f35f5b8a1ff63f89628c9f89ec6fff34', 'public void updateColors()': '7a220ceaa8a3fe924530f77d6a14c495aa38f105eaf44e36c56786f6fccd8069'}
for n,digest in pins.items():
 ck(hashlib.sha256(block(cell,n).encode()).hexdigest()==digest,n+' native unchanged')
ck('resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls' in cell,'explicit scoped provider')
ck('? org.telegram.ui.Components.yumior.YumiorTokens.EDGE_DP : 24, resourcesProvider)' in cell,'native caption edge vs legacy')
ck('topPadding = 6;' in cell and 'bottomPadding = 8;' in cell,'compact TIDE-only spacing')
ck('TypedValue.COMPLEX_UNIT_SP, org.telegram.ui.Components.yumior.YumiorTokens.CAPTION_SP' in cell,'real accessible caption SP')
ck('else {\n            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);' in cell,'original legacy typography')
ck('textView.setMovementMethod(LinkMovementMethod.getInstance());' in cell,'native link keyboard/touch unchanged')
ck('cell2.setFixedSize(viewType == VIEW_TYPE_LARGE_SHADOW ? 220 : 12);' in adapter,'fixed spacers untouched')
ck('cell2.setFixedSize(0);\n                        cell2.setText(item.text);' in adapter,'exact body binding')
ck('if (item.accent) { // asCenterShadow' in adapter and 'cell2.getTextView().setPadding(0, dp(17), 0, dp(17));' in adapter,'centered shadow legacy/native behavior')
ck('if (tide && !TextUtils.isEmpty(item.text))' in adapter and 'cell2.getTextView().setPadding(0, dp(6), 0, dp(8));' in adapter and 'cell2.getTextView().setPadding(0, dp(10), 0, dp(17));' in adapter,'scoped compact real text and original fallback')
print('PASS',checks,'native caption source/behavior checks')
