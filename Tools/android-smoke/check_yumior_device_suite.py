#!/usr/bin/env python3
"""Static suite wiring and argument safety; does not start an emulator."""
from pathlib import Path
import os, re, subprocess, tempfile

root = Path(__file__).resolve().parents[2]
runner = root / 'Tools/android-smoke/run_picker_app_tests.sh'
source = runner.read_text()
classes = (
    'YumiorNativeControlsTest', 'YumiorNativeFormsTest', 'YumiorNativeGroupedRowsTest',
    'YumiorHeaderRenderingTest', 'YumiorStatusRenderingTest', 'YumiorAppearanceContrastTest', 'YumiorDisabledRowsTest', 'YumiorFormActionStatesTest',
    'YumiorNativeWheelControlsTest', 'YumiorPreviewDirectionTest', 'YumiorProgressRasterTest', 'YumiorNativeSwitchLifecycleTest',
    'YumiorDashboardRtlRowsTest', 'YumiorNativeGraySectionTest',
)
expected = ','.join('org.telegram.ui.' + c for c in classes)
assert 'native_views=' + expected in source
assert "grep -Eq '^OK \\(18 tests\\)[[:space:]]*$'" in source
assert "grep -Eq '^OK \\(7 tests\\)[[:space:]]*$'" in source
assert 'native_views=org.telegram.ui.YumiStylePickerRenderingTest,' in source
assert 'if [[ $yumior == true && $target != me.yumigram.app.web.pickerqa ]]' in source
assert source.index('Yumior acceptance does not export legacy picker renders') < source.index('sdk=${ANDROID_HOME')
assert source.index('Yumior acceptance requires the default isolated target') < source.index('avd="pickerqa_')
assert 'picker_check_sources checkout' in source and 'device shell pm list instrumentation' in source
tests = root / 'TMessagesProj_AppTests/src/androidTest/java/org/telegram/ui'
count = 0
for c in classes:
    text = (tests / (c + '.java')).read_text()
    assert 'me.yumigram.app.web.pickerqa' in text
    count += len(re.findall(r'@Test\b', text))
assert count == 18, count
subprocess.run(['bash', '-n', str(runner)], check=True)
opts = ['bash', str(runner), '--new-offline-avd', 'system-images;android-30;google_apis;x86_64', '--yumior']
with tempfile.TemporaryDirectory() as tmp:
    result = subprocess.run(opts, env={**os.environ, 'YUMI_PICKER_RENDER_DIR':tmp+'/not-created'},
                            text=True, capture_output=True)
    assert result.returncode == 2 and 'does not export legacy picker renders' in result.stderr
    assert not Path(tmp, 'not-created').exists()
print('PASS: 14 native Yumior classes / 18 cases, explicit isolated target, default legacy suite and capture guard preserved; no Android run')
