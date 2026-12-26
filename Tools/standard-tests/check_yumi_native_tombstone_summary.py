#!/usr/bin/env python3
"""Compile and exercise the complete production parser with synthetic traces only."""
import os
import subprocess
import tempfile
from pathlib import Path

root = Path(__file__).resolve().parents[2]
source = root / 'TMessagesProj/src/main/java/org/telegram/messenger/yumigram/YumiNativeTombstoneSummary.java'
test = Path(__file__).with_name('YumiNativeTombstoneSummaryTest.java')
java_home = os.environ.get('JAVA_HOME')
javac = str(Path(java_home) / 'bin/javac') if java_home else 'javac'
java = str(Path(java_home) / 'bin/java') if java_home else 'java'
with tempfile.TemporaryDirectory() as classes:
    subprocess.run([javac, '-d', classes, str(source), str(test)], check=True)
    subprocess.run([java, '-cp', classes, 'YumiNativeTombstoneSummaryTest'], check=True)
