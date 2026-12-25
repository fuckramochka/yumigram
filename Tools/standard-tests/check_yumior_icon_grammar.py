#!/usr/bin/env python3
"""Yumior TIDE-only vector identity checks; no on-device rendering claim."""
from pathlib import Path
import sys, xml.etree.ElementTree as ET
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ns='{http://schemas.android.com/apk/res/android}'
draw=root/'TMessagesProj/src/main/res/drawable'
ui=root/'TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java'
rows={'ID_MENU_INTERFACE': 'interface', 'ID_MENU_PLAYER': 'music', 'ID_MENU_FAVORITES': 'favorite', 'ID_BADGES': 'badge', 'ID_MENU_AI': 'ai', 'ID_PLUGINS': 'plugins', 'ID_MENU_UPDATE': 'update', 'ID_DIAGNOSTICS': 'diagnostics', 'ID_EXTERAGRAM_ATTRIBUTION': 'about', 'ID_BACKUPS': 'backup', 'ID_HISTORY': 'history', 'ID_RESET': 'reset'}
source=ui.read_text()
for row,name in rows.items():
    assert f'UItem.asButton({row}, R.drawable.yumior_tide_{name},' in source,(row,name)
    tree=ET.parse(draw/f'yumior_tide_{name}.xml').getroot()
    assert tree.tag=='vector'
    assert all(tree.get(ns+k)==v for k,v in [('width','24dp'),('height','24dp'),('viewportWidth','24'),('viewportHeight','24')])
    for path in tree:
        assert path.tag=='path' and path.get(ns+'pathData').startswith('M')
        assert path.get(ns+'fillColor')=='@android:color/transparent'
        assert path.get(ns+'strokeColor')=='#FFFFFFFF' and path.get(ns+'strokeWidth')=='1.7'
        assert path.get(ns+'strokeLineCap')==path.get(ns+'strokeLineJoin')=='round'
assert 'record.getIconResId() != 0 ? record.getIconResId() : R.drawable.msg_plugins' in source
assert 'R.drawable.yumior_tide_reset, getString(R.string.YumiResetAll)).red()' in source
print('PASS 12 scoped native vector assets and actual route resource IDs; external plugin icons and red reset retained')
