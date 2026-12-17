#!/usr/bin/env bash
# Export only named synthetic test-View renders from the dedicated debug package.
# This is intentionally not a general device screenshot, backup, or file browser.
set -euo pipefail
umask 077
bad() { echo "Picker render export: $*" >&2; exit 1; }
[[ $# == 5 && $1 == --loopback-guest ]] || bad "expected --loopback-guest PORT emulator-PORT isolated.package NEW_DIRECTORY"
port=$2; serial=$3; package=$4; out=$5
[[ "$port" =~ ^[1-9][0-9]{0,4}$ ]] && (( port <= 65535 )) || bad "invalid local server port"
[[ "$serial" =~ ^emulator-[0-9]+$ ]] || bad "refusing a physical or network ADB target"
[[ "$package" == me.yumigram.app.web.pickerqa ]] || bad "refusing other packages, including the normal client"
[[ ! -e "$out" && ! -L "$out" && -d "$(dirname -- "$out")" ]] || bad "destination must be a new directory under an existing parent"
[[ -z ${ADB_SERVER_SOCKET:-} && -z ${ANDROID_ADB_SERVER_ADDRESS:-} ]] || bad "refusing a remote ADB server"
adb=${ADB:-adb}
command -v "$adb" >/dev/null || bad "ADB unavailable"
ad() { timeout 90 "$adb" -H 127.0.0.1 -P "$port" -s "$serial" "$@"; }
strip() { tr -d '\r'; }
[[ "$(ad get-state | strip)" == device ]] || bad "emulator is not connected"
[[ "$(ad shell getprop ro.kernel.qemu | strip)" == 1 || "$(ad shell getprop ro.boot.qemu | strip)" == 1 ]] || bad "not a QEMU guest"
name=$(ad emu avd name | strip | sed -n '1p')
[[ "$name" =~ ^pickerqa_[A-Za-z0-9]+$ ]] || bad "not an isolated picker QA AVD"
base=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
stage=$(mktemp -d -- "$(dirname -- "$out")/.yumi-picker-renders.XXXXXXXX")
trap 'if [[ -d $stage ]]; then rm -rf -- "$stage"; fi' EXIT
for width in 320 412; do
  for style in MD3_PIXEL LIQUID_GLASS_IOS YUMI STANDARD_TELEGRAM; do
    filename="$width-$style.png"
    # The endpoint cannot choose files: only these eight predeclared test images
    # are ever requested. Host writes stay bounded even if adbd returns garbage.
    (ulimit -f 32768; ad exec-out run-as "$package" cat "files/picker-renders/$filename") >"$stage/$filename"
    python3 "$base/capture.py" png "$stage/$filename" >/dev/null
  done
done
(cd "$stage" && sha256sum -- *.png >SHA256SUMS)
printf '%s\n' 'Android software-Canvas renders of the four production style-selector cards using synthetic preview content; not screenshots of live Chats, logged-in navigation, GPU Glass, or a physical phone.' >"$stage/README.txt"
# GNU/Linux tooling used by the SDK operator; do not replace a racing destination.
mv -Tn -- "$stage" "$out"
[[ ! -d "$stage" ]] || bad "destination appeared during export; left it untouched"
echo "Exported 8 private Android picker test renders and their checksums; no files uploaded."
