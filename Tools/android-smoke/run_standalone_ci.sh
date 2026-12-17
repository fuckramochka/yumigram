#!/usr/bin/env bash
# Own only our isolated ephemeral AVD and local ADB process; never upload evidence.
set -euo pipefail
umask 077
[[ $# == 1 && -n ${GITHUB_STEP_SUMMARY:-} && ${RUNNER_OS:-} == Linux && ${GITHUB_ACTIONS:-} == true ]] || {
    echo "Run only in the gated standalone hosted workflow." >&2; exit 2;
}
repo=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd -P)
apk=$(python3 "$repo/Tools/android-smoke/verify_standalone_artifact.py" "$1")
sdk=${ANDROID_HOME:?Missing runner Android SDK}
image='system-images;android-30;google_apis;x86_64'
adb="$sdk/platform-tools/adb"
emulator="$sdk/emulator/emulator"
avdmanager="$sdk/cmdline-tools/latest/bin/avdmanager"
aapt2="$sdk/build-tools/36.0.0/aapt2"
apksigner="$sdk/build-tools/36.0.0/apksigner"
[[ $(uname -sm) == 'Linux x86_64' && -r /dev/kvm && -w /dev/kvm ]] || { echo "Usable KVM required." >&2; exit 1; }
for tool in "$adb" "$avdmanager" "$emulator" "$aapt2" "$apksigner"; do test -x "$tool"; done
"$emulator" -accel-check
# Verify the original CI signature; do not re-sign. Compare the public signer pin.
signer=$(LC_ALL=C "$apksigner" verify --print-certs "$apk" |
    awk '/^Signer #[0-9]+ certificate SHA-256 digest: / {print $NF}')
expected_signer=$(cat "$repo/Tools/android-smoke/standalone-public-signer.sha256")
[[ "$expected_signer" =~ ^[a-f0-9]{64}$ && "$signer" == "$expected_signer" ]] || { echo "Unexpected APK signer." >&2; exit 1; }

tmp=$(mktemp -d "${RUNNER_TEMP:?}/standalone-android.XXXXXXXX")
stage="AVD provisioning"
status="FAIL"
emu_pid= adb_pid=
cleanup() {
    local result=$?
    trap - EXIT
    for pid in "$emu_pid" "$adb_pid"; do
        if [[ -n "$pid" ]]; then kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; fi
    done
    rm -rf -- "$tmp"
    # Report only controlled labels; raw provisioning, guest and app logs stay private.
    if (( result != 0 )); then
        status="FAIL ($stage; exit $result)"
        printf 'Standalone Android smoke: %s\n' "$status" >&2
    fi
    printf 'Standalone API 30 / KVM cold start: %s\n' "$status" >>"$GITHUB_STEP_SUMMARY"
    exit "$result"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
export ANDROID_SDK_ROOT="$sdk" ANDROID_USER_HOME="$tmp/android-home"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME" ANDROID_AVD_HOME="$tmp/avds"
unset ADB_SERVER_SOCKET ANDROID_SERIAL ANDROID_ADB_SERVER_ADDRESS ANDROID_PREFS_ROOT ADB_VENDOR_KEYS ADB_LOCAL_TRANSPORT_MAX_PORT
mkdir -p "$ANDROID_USER_HOME" "$ANDROID_AVD_HOME"
avd="standaloneqa_${tmp##*.}"
printf 'no\n' | "$avdmanager" create avd --name "$avd" --package "$image" --path "$tmp/device.avd" >"$tmp/avd.log" 2>&1
stage="reserved emulator port availability"
chosen_adb_port=$(python3 - <<'PY2'
import socket
with socket.socket() as adb, socket.socket() as console, socket.socket() as device:
    console.bind(("127.0.0.1", 5554))
    device.bind(("127.0.0.1", 5555))
    adb.bind(("127.0.0.1", 0))
    print(adb.getsockname()[1])
PY2
)
export ANDROID_ADB_SERVER_PORT="$chosen_adb_port"
serial=emulator-5554
source "$repo/Tools/android-smoke/private_adb.sh"
stage="private loopback ADB startup"
private_adb_start "$adb" "$chosen_adb_port" "$tmp/adb.log"
device() { timeout 8 "$adb" -H 127.0.0.1 -P "$chosen_adb_port" -s "$serial" "$@"; }
prop() { device shell getprop "$1" | tr -d '\r'; }
"$emulator" -avd "$avd" -port 5554 -no-window -no-audio -no-boot-anim \
    -no-snapshot -wipe-data -accel on -gpu swiftshader_indirect >"$tmp/emulator.log" 2>&1 &
emu_pid=$!
stage="emulator boot"
deadline=$((SECONDS + 480))
while (( SECONDS < deadline )); do
    kill -0 "$emu_pid" && kill -0 "$adb_pid" || exit 1
    if [[ $(prop sys.boot_completed 2>/dev/null || true) == 1 ]]; then break; fi
    sleep 2
done
(( SECONDS < deadline ))
stage="AVD identity and API level"
[[ $(device emu avd name | sed -n '1p' | tr -d '\r') == "$avd" ]]
[[ $(prop ro.product.cpu.abi) == x86_64 && $(prop ro.build.version.sdk) == 30 ]]
stage="guest ARM64 translation"
[[ ,$(prop ro.product.cpu.abilist), == *,arm64-v8a,* ]]
[[ $(prop ro.dalvik.vm.native.bridge) == libndk_translation.so ]]
device shell 'test -r /system/lib64/libndk_translation.so'

stage="guest network not proven offline"
device shell cmd connectivity airplane-mode enable >/dev/null
device shell svc wifi disable
device shell svc data disable
# Route lookups do not send packets. Reject a still-routed emulator host
# alias or public destination even if only a narrow route survived.
no_route() {
    local output
    if output=$(device shell ip "$1" route get "$2" 2>&1); then
        return 1
    fi
    grep -Eqi '(network is unreachable|no route to host)' <<<"$output"
}

offline=false
for attempt in {1..15}; do
    airplane=$(device shell settings get global airplane_mode_on | tr -d '\r')
    wifi=$(device shell settings get global wifi_on | tr -d '\r')
    mobile=$(device shell settings get global mobile_data | tr -d '\r')
    ipv4=$(device shell ip -4 route show table all)
    ipv6=$(device shell ip -6 route show table all)
    if [[ "$airplane:$wifi:$mobile" == 1:0:0 ]] &&
       ! grep -Eq '^((unicast )?default)([[:space:]]|$)' <<<"$ipv4"$'\n'"$ipv6" &&
       no_route -4 10.0.2.2 && no_route -4 1.1.1.1 && no_route -6 2606:4700:4700::1111; then
        offline=true
        break
    fi
    sleep 1
done
[[ "$offline" == true ]]
stage="signed-out package cold-start check"
if ! YUMIGRAM_DISPOSABLE_EMULATOR=1 YUMI_LOCAL_ADB_PORT="$chosen_adb_port" ADB="$adb" AAPT2="$aapt2" \
        bash "$repo/Tools/android-smoke/run.sh" "$serial" "$apk" "$tmp/result" >"$tmp/smoke.log" 2>&1; then
    exit 1
fi
status="PASS (foreground, stable process, interactive app-owned UI; signed-out)"
timing=$(sed -nE 's/^TotalTime: ([0-9]{1,8})[[:space:]]*$/\1/p' "$tmp/result/start.txt")
if [[ "$timing" =~ ^[0-9]{1,8}$ ]]; then
    printf 'Activity Manager TotalTime (emulator only): %s ms\n' "$timing" >>"$GITHUB_STEP_SUMMARY"
fi
