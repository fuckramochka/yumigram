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
echo 'Picker operator guards passed (offline)'
