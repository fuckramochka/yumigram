#!/usr/bin/env bash
# Build exact R1 from a specified commit and current R2 in isolated host snapshots.
# No Android APK/link/performance claim. Both use production Rust shim and C JNI.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
base=${LRC_R1_REV:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
rustc=${RUSTC:-rustc}; cargo=${CARGO:-cargo}; javac=${JAVAC:-javac}; java=${JAVA:-java}
cc=${CC:-cc}; ld=${LD:-ld}; objcopy=${OBJCOPY:-objcopy}; ar=${AR:-ar}
header_root=${JNI_INCLUDE_ROOT:-${JAVA_HOME:-}/include}
header_platform=${JNI_INCLUDE_PLATFORM:-$header_root/linux}
if [[ ! -f "$header_root/jni.h" || ! -f "$header_platform/jni_md.h" ]]; then
    echo "Set JNI_INCLUDE_ROOT and JNI_INCLUDE_PLATFORM to actual OpenJDK JNI headers" >&2
    exit 1
fi
jni=TMessagesProj/jni
music=TMessagesProj/src/main/java/org/telegram/ui/music
tests="$root/Tools/player-tests"
pin=$(sed -n 's/^channel = "\(.*\)"$/\1/p' "$root/$jni/rust-bundle/rust-toolchain.toml")
[[ $("$rustc" --version | cut -d' ' -f2) == "$pin" ]]
echo "Exact R1: $(git -C "$root" rev-parse "$base^{commit}")"
echo "Current LRC candidate hashes:"
sha256sum "$root/$jni/yumi-core/src/lrc.rs" "$root/$music/LrcParser.java"
snapshot() {
  local mode=$1 dst="$scratch/$1"
  mkdir -p "$dst"
  local files=("$jni/rust-bundle/src/yumi_bridge.rs" "$jni/exports.map" "$music/LrcParser.java"
      "Tools/rust-migration/lrc_wire_oracle.rs")
  mapfile -t core < <(git -C "$root" ls-tree -r --name-only "$base" "$jni/yumi-core")
  files+=("${core[@]}")
  local path
  for path in "${files[@]}"; do
      mkdir -p "$dst/$(dirname "$path")"
      if [[ $mode == r1 ]]; then
          git -C "$root" show "$base:$path" > "$dst/$path"
      else
          cp "$root/$path" "$dst/$path"
      fi
  done
}
build_host() {
  local mode=$1 dst="$scratch/$1"
  mkdir -p "$dst/bundle/src" "$dst/classes"
  cat > "$dst/bundle/Cargo.toml" <<TOML
[package]
name="lrc-r2-host"
version="0.1.0"
edition="2024"
[lib]
crate-type=["staticlib"]
[dependencies]
yumi-core={path="$dst/$jni/yumi-core"}
[profile.release]
opt-level=3
codegen-units=1
lto="fat"
panic="abort"
TOML
  cat > "$dst/bundle/src/lib.rs" <<RUST
extern crate yumi_core;
#[path="$dst/$jni/rust-bundle/src/yumi_bridge.rs"]
mod yumi_bridge;
#[unsafe(no_mangle)] pub extern "C" fn yumi_test_existing_anchor()->i32{1}
RUST
  echo 'extern int yumi_test_existing_anchor(void); int use_existing(void){return yumi_test_existing_anchor();}' > "$dst/anchor.c"
  CARGO_TARGET_DIR="$dst/target" "$cargo" generate-lockfile --offline --manifest-path "$dst/bundle/Cargo.toml"
  CARGO_TARGET_DIR="$dst/target" "$cargo" build --offline --locked --release --manifest-path "$dst/bundle/Cargo.toml"
  "$ld" -r --whole-archive "$dst/target/release/liblrc_r2_host.a" -o "$dst/tgrust.o"
  "$objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_test_existing_anchor' "$dst/tgrust.o"
  "$ar" rcD "$dst/libtgrust.a" "$dst/tgrust.o"
  "$cc" -std=c11 -O3 -Wall -Wextra -Werror -fPIC -I"$header_root" -I"$header_platform" \
    -c "$dst/$jni/yumi-core/bridge/yumi_core_jni.c" -o "$dst/jni.o"
  "$cc" -fPIC -c "$dst/anchor.c" -o "$dst/anchor.o"
  "$cc" -shared -Wl,--no-undefined -Wl,--version-script="$dst/$jni/exports.map" \
    -o "$dst/native.so" "$dst/jni.o" "$dst/anchor.o" "$dst/libtgrust.a" -ldl -lpthread -lm
  "$rustc" --edition=2024 -O "$dst/Tools/rust-migration/lrc_wire_oracle.rs" -o "$dst/oracle"
  "$javac" --release 17 -d "$dst/classes" "$dst/$music/LrcParser.java" "$tests/LrcRustWireCompatibilityTest.java" \
    "$tests/LrcRustHostBenchmark.java" "$tests/LrcRustWireAllocationProbe.java"
}
snapshot r1
snapshot r2
# Build in parallel but check both exit statuses.
build_host r1 & p1=$!
build_host r2 & p2=$!
wait "$p1"
wait "$p2"
"$javac" --release 17 -cp "$scratch/r2/classes" -d "$scratch/r2/classes" \
    "$tests/LrcRustDifferentialTest.java"
for mode in r1 r2; do
  "$java" -Xcheck:jni -Xmx1g -cp "$scratch/r2/classes" org.telegram.ui.music.LrcRustDifferentialTest \
    "$scratch/$mode/oracle" "$scratch/$mode/native.so" present
done
"$java" -Xcheck:jni -cp "$scratch/r1/classes" org.telegram.ui.music.LrcRustWireCompatibilityTest "$scratch/r1/native.so" 1 accept
"$java" -Xcheck:jni -cp "$scratch/r1/classes" org.telegram.ui.music.LrcRustWireCompatibilityTest "$scratch/r2/native.so" 2 fallback
"$java" -Xcheck:jni -cp "$scratch/r2/classes" org.telegram.ui.music.LrcRustWireCompatibilityTest "$scratch/r1/native.so" 1 accept
"$java" -Xcheck:jni -cp "$scratch/r2/classes" org.telegram.ui.music.LrcRustWireCompatibilityTest "$scratch/r2/native.so" 2 accept
mkdir -p "$scratch/driver"
"$javac" --release 17 -d "$scratch/driver" "$tests/LrcRustWirePairedBenchmark.java"
"$java" -Xms768m -Xmx768m -cp "$scratch/driver" LrcRustWirePairedBenchmark \
    "$scratch/r1/classes" "$scratch/r1/native.so" "$scratch/r2/classes" "$scratch/r2/native.so"
