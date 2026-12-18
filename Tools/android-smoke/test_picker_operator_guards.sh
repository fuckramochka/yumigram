#!/usr/bin/env bash
# Offline: no ADB, emulator, Gradle, package download or source checkout.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/picker_operator_guards.sh"
fixture=$(mktemp -d)
trap 'rm -rf -- "$fixture"' EXIT
cd "$fixture"

# Ambient opt-in must never leak into native/KVM. Only the selected emulator
# process for TCG sees yes; caller environment is unchanged.
export ANDROID_I_WANT_MY_TCG=ambient
read_env() { (picker_exec_emulator "$1" bash -c 'printf "%s" "${ANDROID_I_WANT_MY_TCG-unset}"'); }
[[ $(read_env native) == unset ]]
[[ $(read_env kvm) == unset ]]
[[ $(read_env tcg) == yes ]]
[[ $ANDROID_I_WANT_MY_TCG == ambient ]]
unset ANDROID_I_WANT_MY_TCG
[[ $(read_env kvm) == unset ]]
[[ $(read_env tcg) == yes ]]
[[ ! -v ANDROID_I_WANT_MY_TCG ]]

media=TMessagesProj_Modules/media/build-logic-settings
mkdir -p "$media" Tools/analyzer TMessagesProj/jni/third_party/opus
cat > .gitmodules <<'CONFIG'
[submodule "media"]
    path = TMessagesProj_Modules/media
[submodule "opus"]
    path = TMessagesProj/jni/third_party/opus
CONFIG
! picker_check_sources snapshot 2> error
grep -q 'Missing the media settings' error
printf "// settings\n" > "$media/settings.gradle.kts"
printf "// plugin configuration\n" > "$media/build.gradle.kts"
! picker_check_sources snapshot 2> error
grep -q 'Missing the checked-in Tools/analyzer' error
printf "test fixture only\n" > Tools/analyzer/analyzer.zip
touch TMessagesProj/jni/third_party/opus/.git
! picker_check_sources snapshot 2> error
grep -q 'Missing submodule files: TMessagesProj/jni/third_party/opus' error
printf "// fixture\n" > TMessagesProj/jni/third_party/opus/opus.c
picker_check_sources snapshot

# Real Git, isolated temporary nested gitlink. An initialized source-shaped
# checkout still must not silently bypass the pinned recursive gitlink check.
export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1
git init -q
git config user.email fixture@example.invalid
git config user.name test-fixture
fake_sha=1111111111111111111111111111111111111111
git config --file .gitmodules submodule.media.url ./missing-media
git config --file .gitmodules submodule.opus.url ./missing-opus
git update-index --add --cacheinfo "160000,$fake_sha,TMessagesProj_Modules/media"
git update-index --add --cacheinfo "160000,$fake_sha,TMessagesProj/jni/third_party/opus"
rm TMessagesProj/jni/third_party/opus/.git
! picker_check_sources checkout 2> error
grep -q 'recursive submodule checkouts are missing or not at the pinned commits' error

# Exercise the real Git default-none and explicit-checkout behaviors offline.
export GIT_ALLOW_PROTOCOL=file
leaf=$fixture/leaf
parent=$fixture/parent
checkout=$fixture/checkout
git init -q "$leaf"
git -C "$leaf" -c user.name=fixture -c user.email=fixture@example.invalid commit --allow-empty -qm pinned
pin=$(git -C "$leaf" rev-parse HEAD)
git init -q "$parent"
git -C "$parent" submodule add -q --name suite "file://$leaf" tests/test262
git -C "$parent" config --file .gitmodules submodule.suite.update none
git -C "$parent" add .gitmodules
git -C "$parent" -c user.name=fixture -c user.email=fixture@example.invalid commit -qm gitlink
git clone -q "file://$parent" "$checkout"
git -C "$checkout" submodule update --init --recursive
status=$(git -C "$checkout" submodule status -- tests/test262)
[[ $status == "-$pin "* ]]
picker_materialize_ci_pin "$checkout" tests/test262
[[ $(git -C "$checkout/tests/test262" rev-parse HEAD) == "$pin" ]]
status=$(git -C "$checkout" submodule status -- tests/test262)
[[ $status == " $pin "* ]]

git -C "$checkout/tests/test262" -c user.name=fixture -c user.email=fixture@example.invalid commit --allow-empty -qm wrong
wrong=$(git -C "$checkout/tests/test262" rev-parse HEAD)
status=$(git -C "$checkout" submodule status -- tests/test262)
[[ $status == "+$wrong "* ]]
if picker_materialize_ci_pin "$checkout" tests/test262 2> error; then
    echo 'A populated, mismatched child must not be overwritten.' >&2
    exit 1
fi
grep -Fq 'Refusing to overwrite a mismatched' error
[[ $(git -C "$checkout/tests/test262" rev-parse HEAD) == "$wrong" ]]

[[ $(picker_confirm_arm_target_abi $'    primaryCpuAbi=arm64-v8a\n    secondaryCpuAbi=null') == arm64-v8a ]]
! picker_confirm_arm_target_abi $'    primaryCpuAbi=x86_64\n    secondaryCpuAbi=arm64-v8a'
! picker_confirm_arm_target_abi $'    primaryCpuAbi=arm64-v8a\n    primaryCpuAbi=x86_64'
! picker_confirm_arm_target_abi $'    secondaryCpuAbi=arm64-v8a'
echo 'Picker installed target ABI: exact arm64, host-only, ambiguous and missing cases passed'
echo 'Picker operator guards passed (offline)'
