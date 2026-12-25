#!/usr/bin/env bash
# Pure offline checks: synthetic files and a fake installer only.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
python3 "$here/extract_ui_fixture.py" "$root" "$work/InstallUiFixture.java"
src="$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update"
"${JAVAC:-javac}" --release 17 -d "$work" "$src/YumiUpdateApkChecks.java" \
    "$here/ApkChecksTest.java" "$work/InstallUiFixture.java"
"${JAVA:-java}" -cp "$work" org.telegram.messenger.yumigram.update.ApkChecksTest
"${JAVA:-java}" -cp "$work" InstallUiFixture

bash "$here/run-delta.sh"
