#!/usr/bin/env bash
# Offline/private picker smoke. Never attaches to an already-running device.
set -euo pipefail
unset ANDROID_I_WANT_MY_TCG

if [[ ${1:-} == --help && $# == 1 ]]; then
    cat <<'HELP'
Usage: Tools/android-smoke/run_picker_app_tests.sh --new-offline-avd IMAGE \
    [--docker-builder EXISTING_LOCAL_IMAGE] [--allow-tcg] [--yumior]
Supported image: system-images;android-30;google_apis;x86_64 (Linux x86_64 KVM;
--allow-tcg explicitly permits slower software acceleration if KVM is absent).
Native arm64-v8a system images at API 30+ are also supported.
--docker-builder uses the repository's existing Dockerfile image for APK build
only. The host runs a new AVD; test APKs never leave the local job.
--yumior selects the explicit Yumior native acceptance suite instead of the
legacy picker suite; it requires the default isolated target and no render collection.
Set YUMI_PICKER_RENDER_DIR to optionally retain the eight offscreen renders
in a private host directory after a passing test (default: no capture).
HELP
    exit 0
fi
[[ $# -ge 2 && $1 == --new-offline-avd ]] || {
    echo "Refusing without --new-offline-avd and a supported installed image. See --help." >&2
    exit 2
}
image=$2
shift 2
docker_builder=
allow_tcg=false
yumior=false
while (( $# )); do
    case $1 in
        --allow-tcg)
            [[ $allow_tcg == false ]] || exit 2
            allow_tcg=true; shift ;;
        --yumior)
            [[ $yumior == false ]] || exit 2
            yumior=true; shift ;;
        --docker-builder)
            [[ $# -ge 2 && -z $docker_builder && $2 != -* && -n $2 ]] || exit 2
            docker_builder=$2; shift 2 ;;
        *) echo "Unknown option: $1" >&2; exit 2 ;;
    esac
done
if [[ $yumior == true && -n ${YUMI_PICKER_RENDER_DIR:-} ]]; then
    echo "Yumior acceptance does not export legacy picker renders." >&2
    exit 2
fi
x86=false
if [[ $image == 'system-images;android-30;google_apis;x86_64' ]]; then
    x86=true
    [[ $(uname -sm) == 'Linux x86_64' ]] || { echo "The x86_64 image requires an x86_64 Linux host." >&2; exit 2; }
elif [[ $image =~ ^system-images\;android-([0-9]+)\;[[:alnum:]_-]+\;arm64-v8a$ ]]; then
    (( 10#${BASH_REMATCH[1]} >= 30 )) || { echo "Use API 30+ for offline controls." >&2; exit 2; }
    [[ $allow_tcg == false ]] || { echo "--allow-tcg is only for the supported x86_64 image." >&2; exit 2; }
else
    echo "Unsupported Android system image." >&2
    exit 2
fi

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
[[ -n $sdk ]] || { echo "Set ANDROID_HOME to the preinstalled SDK." >&2; exit 2; }
sdk=$(cd "$sdk" && pwd -P)
avdmanager="$sdk/cmdline-tools/latest/bin/avdmanager"
adb="$sdk/platform-tools/adb"
emulator="$sdk/emulator/emulator"
apksigner="$sdk/build-tools/36.0.0/apksigner"
for tool in "$avdmanager" "$adb" "$emulator" "$apksigner"; do
    [[ -x $tool ]] || { echo "Missing SDK tool: $tool" >&2; exit 2; }
done
for tool in java python3 timeout; do
    command -v "$tool" >/dev/null || { echo "Missing tool: $tool" >&2; exit 2; }
done
[[ -f $sdk/${image//;/\/}/source.properties ]] || { echo "System image is not installed." >&2; exit 2; }
boot_seconds=480
emulation=native
acceleration=()
if [[ $x86 == true ]]; then
    if [[ -c /dev/kvm && -r /dev/kvm && -w /dev/kvm ]] && "$emulator" -accel-check; then
        emulation=kvm
        acceleration=(-accel on)
    elif [[ $allow_tcg == true ]]; then
        emulation=tcg
        acceleration=(-accel off)
        boot_seconds=1200
        echo "KVM is unavailable; using explicitly requested TCG (up to 20 min for boot)." >&2
    else
        echo "Usable KVM is required. Use --allow-tcg only to explicitly accept software emulation." >&2
        exit 2
    fi
fi

repo=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd -P)
cd "$repo"
source Tools/android-smoke/picker_operator_guards.sh
picker_check_sources checkout
tmp=$(mktemp -d "${TMPDIR:-/tmp}/yumi-picker-avd.XXXXXXXX")
chmod 700 "$tmp"
emu_pid=
adb_pid=
cleanup() {
    if [[ -n $emu_pid ]]; then
        kill "$emu_pid" 2>/dev/null || true
        wait "$emu_pid" 2>/dev/null || true
    fi
    if [[ -n $adb_pid ]]; then
        kill "$adb_pid" 2>/dev/null || true
        wait "$adb_pid" 2>/dev/null || true
    fi
    rm -rf -- "$tmp"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

export ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk"
export ANDROID_USER_HOME="$tmp/android-home" ANDROID_EMULATOR_HOME="$tmp/android-home" ANDROID_AVD_HOME="$tmp/avds"
# Do not inherit routing or credentials pointing at an existing guest/adb server.
unset ADB_SERVER_SOCKET ANDROID_SERIAL ANDROID_ADB_SERVER_ADDRESS ANDROID_PREFS_ROOT ADB_VENDOR_KEYS ADB_LOCAL_TRANSPORT_MAX_PORT
mkdir -p "$ANDROID_USER_HOME" "$ANDROID_AVD_HOME"

mkdir -m 700 "$tmp/pair"
if [[ -n $docker_builder ]]; then
    command -v docker >/dev/null || { echo "Docker is not installed." >&2; exit 2; }
    docker image inspect "$docker_builder" >/dev/null || { echo "Build the existing builder image locally first." >&2; exit 2; }
    docker run --rm --pull never \
        --mount "type=bind,source=$repo,target=/home/source,readonly" \
        --mount "type=bind,source=$tmp/pair,target=/picker-pair" \
        "$docker_builder" bash -euo pipefail -c '
            cd /home/gradle
            tar -C /home/source --exclude=./.git --exclude=.cxx --exclude=build \
                --exclude=.gradle --exclude=./local.properties -cf - . | tar -xf -
            bash Tools/android-smoke/build_picker_app_tests_pair.sh /picker-pair --source-snapshot
        '
else
    bash Tools/android-smoke/build_picker_app_tests_pair.sh "$tmp/pair"
fi
target=$(cat "$tmp/pair/target-package")
[[ $target =~ ^[[:alnum:]_.]+\.web\.pickerqa$ ]] || { echo "Unexpected APK target." >&2; exit 1; }
if [[ $yumior == true && $target != me.yumigram.app.web.pickerqa ]]; then
    echo "Yumior acceptance requires the default isolated target." >&2
    exit 2
fi
runner="$target.test"
render_dir=${YUMI_PICKER_RENDER_DIR:-}
capture_args=()
if [[ -n $render_dir ]]; then
    [[ $target == me.yumigram.app.web.pickerqa ]] || {
        echo "Render collection is limited to the default isolated test package." >&2; exit 2;
    }
    capture_args=(-e yumiCapturePicker true)
fi
target_apk="$tmp/pair/target.apk"
runner_apk="$tmp/pair/runner.apk"
cert() {
    "$apksigner" verify --print-certs "$1" | awk '/^Signer #1 certificate SHA-256 digest: / {print $NF}'
}
target_cert=$(cert "$target_apk")
runner_cert=$(cert "$runner_apk")
[[ -n $target_cert && $target_cert == "$runner_cert" ]] || {
    echo "APK signer mismatch; refusing to install." >&2; exit 1;
}

avd="pickerqa_${tmp##*.}"
printf 'no\n' | "$avdmanager" create avd --name "$avd" --package "$image" --path "$tmp/device.avd"
# Reserve a loopback port for our isolated server and choose an unused even emulator console port.
read -r chosen_adb_port emu_port < <(python3 - <<'PY'
import socket
with socket.socket() as adb:
    adb.bind(("127.0.0.1", 0))
    for port in range(5554, 5584, 2):
        try:
            with socket.socket() as console, socket.socket() as device:
                console.bind(("127.0.0.1", port))
                device.bind(("127.0.0.1", port + 1))
                print(adb.getsockname()[1], port)
                break
        except OSError:
            continue
    else:
        raise SystemExit("No free loopback console port")
PY
)
export ANDROID_ADB_SERVER_PORT="$chosen_adb_port"
source "$repo/Tools/android-smoke/private_adb.sh"
private_adb_start "$adb" "$chosen_adb_port" "$tmp/adb.log"
serial="emulator-$emu_port"
device_timeout=8
device() { timeout "$device_timeout" "$adb" -H 127.0.0.1 -P "$chosen_adb_port" -s "$serial" "$@"; }
picker_exec_emulator "$emulation" "$emulator" -avd "$avd" -port "$emu_port" -no-window -no-audio -no-boot-anim \
    -no-snapshot -wipe-data "${acceleration[@]}" >"$tmp/emulator.log" 2>&1 &
emu_pid=$!
deadline=$((SECONDS + boot_seconds))
while (( SECONDS < deadline )); do
    kill -0 "$emu_pid" 2>/dev/null && kill -0 "$adb_pid" 2>/dev/null || {
        tail -40 "$tmp/emulator.log" >&2; exit 1;
    }
    if [[ $(timeout 5s "$adb" -H 127.0.0.1 -P "$chosen_adb_port" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; then break; fi
    sleep 2
done
(( SECONDS < deadline )) || { echo "Private emulator boot timed out." >&2; exit 1; }
[[ $(device emu avd name | head -1 | tr -d '\r') == "$avd" ]] || {
    echo "ADB returned a different AVD. No install attempted." >&2; exit 1;
}
guest_abis=$(device shell getprop ro.product.cpu.abilist | tr -d '\r')
[[ $guest_abis =~ ^[a-zA-Z0-9,_-]+$ && ,$guest_abis, == *,arm64-v8a,* ]] || {
    echo "Guest does not advertise arm64-v8a." >&2; exit 1;
}
if [[ $x86 == true ]]; then
    guest_abi=$(device shell getprop ro.product.cpu.abi | tr -d '\r')
    guest_api=$(device shell getprop ro.build.version.sdk | tr -d '\r')
    guest_bridge=$(device shell getprop ro.dalvik.vm.native.bridge | tr -d '\r')
    [[ $guest_abi == x86_64 && $guest_api == 30 && $guest_bridge == libndk_translation.so ]] || {
        echo "Guest is not the approved API 30 x86_64 image with active ARM translation. No install attempted." >&2
        exit 1
    }
fi
# Both runners enforce the same fail-closed radio and routing evidence.
source "$repo/Tools/android-smoke/standalone_offline.sh"
isolation_mode=never
if [[ $x86 == true ]]; then isolation_mode=qemu-api30-eth0; fi
stage="verify isolated guest"
if ! standalone_require_offline 30 "$isolation_mode"; then
    printf 'Guest offline verification failed (%s%s). No install attempted.\n' \
        "$stage" "${isolation_detail:+; $isolation_detail}" >&2
    exit 1
fi
printf 'Verified picker guest ABIs: %s\n' "$guest_abis"
python3 Tools/android-smoke/check_picker_pair_abis.py "$target_apk" "$runner_apk" --guest-abis "$guest_abis"
for pkg in "$target" "$runner"; do
    [[ -z $(device shell pm path "$pkg") ]] || {
        echo "Test package already exists on guest; refusing to replace it." >&2; exit 1;
    }
done
device_timeout=120
printf 'Installing isolated picker target (%s)\n' "$target"
device install "$target_apk"
runner_abi_args=()
if [[ $x86 == true ]]; then
    # The test process instruments the actual installed ARM library target, not
    # a separate host-ISA app. Select its verified ABI only on the pinned bridge.
    target_package_state=$(device shell dumpsys package "$target" | tr -d '\r')
    process_abi=$(picker_confirm_arm_target_abi "$target_package_state") || {
        echo 'Installed picker target did not report primary arm64 ABI. Runner install not attempted.' >&2; exit 1;
    }
    runner_abi_args=(--abi "$process_abi")
fi
printf 'Installing isolated picker test runner (%s)\n' "$runner"
device install "${runner_abi_args[@]}" "$runner_apk"
component="$runner/androidx.test.runner.AndroidJUnitRunner"
device shell pm list instrumentation | grep -Fq "instrumentation:$component (target=$target)"
# An explicit allowlist avoids running the unrelated network/broadcast instrumentations.
# Exercise these actual Android View implementations with one target install.
native_views=org.telegram.ui.YumiStylePickerRenderingTest,org.telegram.ui.YumiDockHubAccessibilityTest,org.telegram.ui.YumiSeekBarInputTest,org.telegram.ui.YumiTabletRailLayoutTest,org.telegram.ui.YumiStyleStudioLayoutTest,com.exteragram.messenger.badges.UserBadgeNameLayoutTest
if [[ $yumior == true ]]; then
    native_views=org.telegram.ui.YumiorNativeControlsTest,org.telegram.ui.YumiorNativeFormsTest,org.telegram.ui.YumiorNativeGroupedRowsTest,org.telegram.ui.YumiorHeaderRenderingTest,org.telegram.ui.YumiorStatusRenderingTest,org.telegram.ui.YumiorAppearanceContrastTest,org.telegram.ui.YumiorDisabledRowsTest,org.telegram.ui.YumiorFormActionStatesTest,org.telegram.ui.YumiorNativeWheelControlsTest,org.telegram.ui.YumiorPreviewDirectionTest,org.telegram.ui.YumiorProgressRasterTest,org.telegram.ui.YumiorNativeSwitchLifecycleTest,org.telegram.ui.YumiorDashboardRtlRowsTest,org.telegram.ui.YumiorNativeGraySectionTest
fi
timeout 10m "$adb" -H 127.0.0.1 -P "$chosen_adb_port" -s "$serial" shell am instrument -w -r \
    -e class "$native_views" "${capture_args[@]}" "$component" | tee "$tmp/result.txt"
if [[ $yumior == true ]]; then
    grep -Eq '^OK \(18 tests\)[[:space:]]*$' "$tmp/result.txt"
else
    grep -Eq '^OK \(7 tests\)[[:space:]]*$' "$tmp/result.txt"
fi
if [[ -n $render_dir ]]; then
    ADB="$adb" bash Tools/android-smoke/collect_picker_renders.sh \
        --loopback-guest "$chosen_adb_port" "$serial" "$target" "$render_dir"
fi
