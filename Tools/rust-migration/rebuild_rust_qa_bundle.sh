#!/usr/bin/env bash
# Run only inside the existing Android builder image, before Gradle. The image
# already owns the pinned NDK; do not assume sdkmanager/rustup on the Actions host.
set -Eeuo pipefail
[[ $# == 1 ]] || { echo "usage: $0 WORK_DIR" >&2; exit 1; }
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
work=$(realpath "$1")
: "${GITHUB_SHA:?Pass the exact checked-out workflow commit}"
[[ "$(git rev-parse HEAD)" == "$GITHUB_SHA" ]] || { echo "QA source commit mismatch" >&2; exit 1; }
: "${ANDROID_HOME:?Android builder SDK missing}"
: "${ANDROID_NDK_HOME:?Android builder NDK missing}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
ndk_version=$(sed -n 's/^[[:space:]]*ndkVersion "\([^"]*\)".*$/\1/p' TMessagesProj/build.gradle | head -1)
[[ "$ndk_version" == 27.2.12479018 ]]
[[ "$(sed -n 's/^Pkg.Revision = //p' "$ANDROID_NDK_HOME/source.properties")" == "$ndk_version" ]]
[[ -x "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android21-clang" ]]
channel=$(sed -n 's/^channel = "\([^"]*\)"$/\1/p' TMessagesProj/jni/rust-bundle/rust-toolchain.toml)
export HOME="$work/home"
export CARGO_HOME="$work/cargo-home"
export CARGO_TARGET_DIR="$work/target"
export YUMI_RUST_TOOLCHAIN_ROOT="$work/toolchain"
mkdir -p "$HOME" "$CARGO_HOME"
bash Tools/rust-migration/install_pinned_rust_qa.sh "$YUMI_RUST_TOOLCHAIN_ROOT" "$work/toolchain-download"
export PATH="$YUMI_RUST_TOOLCHAIN_ROOT/bin:$PATH"
archive="$root/TMessagesProj/jni/prebuild/lib/arm64-v8a/libtgrust.a"
cp "$archive" "$work/baseline.a"
ABIS=arm64-v8a API=21 bash TMessagesProj/jni/prebuild/build_rust_bundle.sh
bash Tools/rust-migration/check_android_full_bundle.sh arm64-v8a "$work/baseline.a" "$archive" "$work/qualification"
receipt="$root/TMessagesProj/build/outputs/apk/yumigram-rust-qa-source-receipt.txt"
mkdir -p "$(dirname "$receipt")"
{
    printf 'source_commit=%s\n' "$GITHUB_SHA"
    printf 'rust_toolchain=%s\n' "$channel"
    printf 'ndk=%s\n' "$ndk_version"
    printf 'abi=arm64-v8a\n'
    printf 'archive_sha256=%s\n' "$(sha256sum "$archive" | cut -d' ' -f1)"
    cat "$work/qualification/symbol-parity.txt"
} > "$receipt"
echo 'PASS exact-source ARM64 Rust aggregate and JNI qualification in the Android builder.'
