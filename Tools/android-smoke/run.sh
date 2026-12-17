#!/usr/bin/env bash
# Cold-launch a local arm64 standalone APK on an explicitly selected, disposable emulator.
set -euo pipefail
umask 077
if [[ $# != 3 ]]; then
  echo "usage: YUMIGRAM_DISPOSABLE_EMULATOR=1 ADB=adb AAPT2=aapt2 bash Tools/android-smoke/run.sh <emulator-PORT> <Yumigram.apk> <new-output-directory>" >&2
  exit 2
fi
serial=$1 apk=$2 out=$3
package=me.yumigram.app.web
adb_bin=${ADB:-adb}; aapt2=${AAPT2:-aapt2}
die() { printf 'Android smoke: %s\n' "$*" >&2; exit 1; }
[[ "$serial" =~ ^emulator-[0-9]+$ ]] || die "refusing a non-emulator serial"
[[ "${YUMIGRAM_DISPOSABLE_EMULATOR:-}" == 1 ]] || die "a clean, disposable emulator must be explicitly confirmed"
port=${YUMI_LOCAL_ADB_PORT:-5037}
[[ "$port" =~ ^[1-9][0-9]{0,4}$ ]] && (( port <= 65535 )) || die "invalid local ADB port"
[[ -z "${ADB_SERVER_SOCKET:-}" && -z "${ANDROID_ADB_SERVER_ADDRESS:-}" ]] || die "refusing a remote ADB server"
[[ -r "$apk" && -f "$apk" ]] || die "APK is not a readable local file"
[[ ! -e "$out" ]] || die "output directory already exists; choose a fresh path"
command -v "$adb_bin" >/dev/null || die "ADB is unavailable"
command -v "$aapt2" >/dev/null || die "AAPT2 is unavailable"
# Ignore any caller-selected transport: every ADB call is local and explicitly scoped.
unset ANDROID_SERIAL
ad() { timeout 75 "$adb_bin" -H 127.0.0.1 -P "$port" -s "$serial" "$@"; }
prop() { ad shell getprop "$1" | tr -d '\r'; }
[[ "$(ad get-state)" == device ]] || die "selected emulator is not connected"
[[ "$(prop ro.kernel.qemu)" == 1 || "$(prop ro.boot.qemu)" == 1 ]] || die "target did not identify itself as an emulator"
[[ "$(prop sys.boot_completed)" == 1 ]] || die "Android has not completed boot"
abi=$(prop ro.product.cpu.abilist)
[[ ",$abi," == *,arm64-v8a,* ]] || die "guest does not advertise arm64-v8a ($abi)"
badging=$("$aapt2" dump badging "$apk")
[[ "$badging" == *"package: name='$package'"* ]] || die "unexpected APK package"
before=$(ad shell pm list packages --user 0 "$package" | tr -d '\r')
! grep -Fxq "package:$package" <<<"$before" || die "refusing to replace an installed app; use a fresh emulator"
mkdir -pm 700 "$out"
sha256sum "$apk" | awk '{print $1}' >"$out/apk.sha256"
printf 'package=%s\nserial=%s\napi=%s\nabis=%s\n' "$package" "$serial" "$(prop ro.build.version.sdk)" "$abi" >"$out/context.txt"
# The signed-out smoke needs no network or dangerous grants. Fail closed before
# installation if the disposable guest cannot confirm airplane mode.
ad shell cmd connectivity airplane-mode enable >/dev/null
ad shell svc wifi disable >/dev/null
ad shell svc data disable >/dev/null
# Check all three settings: an emulator may explicitly retain Wi-Fi in airplane mode.
network_off=0
for unused in {1..12}; do
  offline=$(ad shell settings get global airplane_mode_on | tr -d '\r')
  wifi=$(ad shell settings get global wifi_on | tr -d '\r')
  mobile=$(ad shell settings get global mobile_data | tr -d '\r')
  if [[ "$offline:$wifi:$mobile" == "1:0:0" ]]; then network_off=1; break; fi
  sleep 1
done
(( network_off == 1 )) || die "guest did not confirm airplane mode and disabled Wi-Fi/mobile data"
ad install --no-streaming "$apk" | tee "$out/install.txt"
grep -Fxq Success "$out/install.txt" || die "Android package manager did not confirm installation"
activity=$(ad shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER "$package" | tr -d '\r' | tail -n1)
[[ "$activity" =~ ^me\.yumigram\.app\.web/[a-zA-Z0-9_.$]+$ ]] || die "could not resolve a launcher activity"
printf 'activity=%s\n' "$activity" >>"$out/context.txt"
ad shell input keyevent KEYCODE_WAKEUP >/dev/null
ad shell wm dismiss-keyguard >/dev/null 2>&1 || true
started_at=$(ad shell "date '+%m-%d %H:%M:%S.000'" | tr -d '\r')
[[ "$started_at" =~ ^[0-9]{2}-[0-9]{2}[[:space:]][0-9]{2}:[0-9]{2}:[0-9]{2}\.000$ ]] || die "could not read guest log timestamp"
ad shell am force-stop --user 0 "$package"
ad shell am start -W --user 0 -n "$activity" | tee "$out/start.txt"
grep -Eq '^Status: ok[[:space:]]*$' "$out/start.txt" || die "activity manager did not confirm launch"
# Require a stable process and an interactive activity, not just an installed package
# or a successful launch intent. Never copy an entire device log or hierarchy.
foreground() {
  ad shell dumpsys activity activities | tr -d '\r' | grep -E '(topResumedActivity|mResumedActivity|ResumedActivity:)' | grep -F "$package/" | head -c 1200 || true
}
deadline=$((SECONDS + 65)); stable=0; previous=
while (( SECONDS < deadline )); do
  pid=$(ad shell pidof -s "$package" 2>/dev/null | tr -d '\r' || true)
  resumed=$(foreground)
  if [[ "$pid" =~ ^[0-9]+$ && -n "$resumed" ]]; then
    if [[ "$pid" == "$previous" ]]; then stable=$((stable+1)); else stable=1; fi
    if (( stable >= 4 )); then break; fi
  else
    stable=0
  fi
  previous=$pid
  sleep 2
done
ad logcat -b crash -d -v brief -T "$started_at" | python3 "$(dirname -- "$0")/capture.py" crash "$package" >"$out/app-crash.txt"
[[ ! -s "$out/app-crash.txt" ]] || die "the guest recorded an app crash; see short app-only diagnostic"
(( stable >= 4 )) || die "app did not retain a foreground activity and stable PID"
printf 'pid=%s\nforeground=%s\n' "$pid" "$resumed" >>"$out/context.txt"
ad exec-out screencap -p >"$out/startup.png"
python3 "$(dirname -- "$0")/capture.py" png "$out/startup.png"
# Count visible/actionable nodes, never retain UI text or dump an account to disk.
ui_file="/data/local/tmp/yumi-startup-$$.xml"
trap 'ad shell rm -f "$ui_file" >/dev/null 2>&1 || true' EXIT
if ! ad shell uiautomator dump "$ui_file" >/dev/null 2>&1; then
  die "foreground and screenshot captured; Android UI hierarchy was unavailable"
fi
ad exec-out cat "$ui_file" | python3 "$(dirname -- "$0")/capture.py" ui "$package" | tee "$out/ui-summary.txt"
echo "Android smoke passed: app foreground, stable PID, app-owned UI controls and PNG. No signed-in feature or frame-time claim."
