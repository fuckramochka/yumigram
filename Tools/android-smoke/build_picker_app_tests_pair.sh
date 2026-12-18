#!/usr/bin/env bash
# Local build step; used inside Docker or directly by the private smoke operator.
set -euo pipefail
[[ ( $# == 1 || ( $# == 2 && $2 == --source-snapshot ) ) && -d $1 && ! -L $1 && -z $(ls -A -- "$1") ]] || {
    echo "Supply a fresh, empty local directory for the APK pair." >&2; exit 2;
}
output=$(cd "$1" && pwd -P)
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
source Tools/android-smoke/picker_operator_guards.sh
source_mode=checkout
[[ ${2:-} != --source-snapshot ]] || source_mode=snapshot
picker_check_sources "$source_mode"
# Use the repository's checked-in analyzer, as the normal builder does. No tokens needed.
export EXTERA_ANALYZER_DIR="$PWD/Tools/analyzer"
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
[[ -n $sdk ]] || { echo "Set ANDROID_HOME to the preinstalled build SDK." >&2; exit 2; }
for file in platforms/android-36/android.jar ndk/27.2.12479018/source.properties cmake/3.22.1/bin/cmake; do
    [[ -f $sdk/$file ]] || { echo "Missing installed SDK component: $file" >&2; exit 2; }
done
keydir=$(mktemp -d)
trap 'rm -rf -- "$keydir"' EXIT
keytool -genkeypair -keystore "$keydir/picker-debug.p12" -storetype PKCS12 \
    -alias androiddebugkey -storepass android -keypass android \
    -keyalg RSA -keysize 2048 -validity 2 -dname 'CN=Disposable Yumigram Picker Test' >/dev/null 2>&1

# Non-signing projects and all regular signing retain their existing configuration.
./gradlew --no-daemon --max-workers=2 "-PyumigramPickerSmokeKeystore=$keydir/picker-debug.p12" \
    :TMessagesProj_AppTests:assembleAfatDebug :TMessagesProj_AppTests:assembleAfatDebugAndroidTest

# Resolve the artifacts via AGP metadata, not hardcoded APK names. Require one output per variant.
mapfile -t pair < <(python3 - <<'PY'
import json
from pathlib import Path
root = Path("TMessagesProj_AppTests/build/outputs/apk")
for suffix in (".web.pickerqa", ".web.pickerqa.test"):
    found = []
    for metadata in root.rglob("output-metadata.json"):
        data = json.loads(metadata.read_text())
        package = data.get("applicationId", "")
        if package.endswith(suffix) and len(data.get("elements", [])) == 1:
            apk = (metadata.parent / data["elements"][0]["outputFile"]).resolve()
            if apk.is_file() and apk.is_relative_to(root.resolve()):
                found.append((package, str(apk)))
    if len(found) != 1:
        raise SystemExit(f"Expected exactly one isolated APK for suffix {suffix}, got {len(found)}")
    print(*found[0], sep="\n")
PY
)
[[ ${#pair[@]} == 4 && ${pair[2]} == "${pair[0]}.test" ]] || {
    echo "Missing or mismatched AppTests APK metadata." >&2; exit 1;
}
aapt2="$sdk/build-tools/36.0.0/aapt2"
[[ -x $aapt2 ]] || { echo "Missing installed build-tools aapt2." >&2; exit 2; }
python3 Tools/android-smoke/check_picker_pair_abis.py "${pair[1]}" "${pair[3]}"
python3 Tools/android-smoke/check_picker_pair_manifests.py "$aapt2" "${pair[1]}" "${pair[3]}" "${pair[0]}"
python3 Tools/android-smoke/check_picker_native_runtime.py "${pair[1]}"
cp -- "${pair[1]}" "$output/target.apk"
cp -- "${pair[3]}" "$output/runner.apk"
printf '%s\n' "${pair[0]}" > "$output/target-package"
chmod a+r "$output/target.apk" "$output/runner.apk" "$output/target-package"
