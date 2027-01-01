#!/bin/bash
set -euo pipefail
# Requires official pinned Rust + std for all four Android targets, and nm.
# No NDK/native linking, APK, device or app data involved.
repo=$(cd "$(dirname "$0")/../.." && pwd)
snap=${1:-$(mktemp -d "${TMPDIR:-/tmp}/yumi-rust-target-check.XXXXXX")}
mkdir -p "$snap"
snap=$(cd "$snap" && pwd)
test ! -e "$snap/receipts/summary.tsv" || { echo "Choose a fresh receipt directory" >&2; exit 2; }
rustc --version | grep -q '^rustc 1\.99\.1 ' || { echo "Use pinned Rust 1.99.1" >&2; exit 2; }
cargo --version
echo "Receipts: $snap"
mkdir -p "$snap/receipts" "$snap/core/src" "$snap/search/src" "$snap/text/src" "$snap/reducer/src" "$snap/bridge/src"
for desc in 'core:TMessagesProj/jni/yumi-core' 'search:TMessagesProj/jni/yumi-search-index' 'text:Tools/rust-migration/f07-text' 'reducer:Tools/rust-migration/i05-reducer'; do
 name=${desc%%:*}; src=${desc#*:}; cp "$repo/$src/Cargo.toml" "$repo/$src/Cargo.lock" "$snap/$name/"; cp "$repo/$src/src/"*.rs "$snap/$name/src/";
done
cp "$repo/TMessagesProj/jni/rust-bundle/src/yumi_bridge.rs" "$snap/bridge/src/"
cat > "$snap/bridge/src/lib.rs" <<'RS'
extern crate yumi_core;
mod yumi_bridge;
RS
cat > "$snap/bridge/Cargo.toml" <<'TOML'
[package]
name="yumi-bridge-check"
version="0.1.0"
edition="2024"
publish=false
[lib]
crate-type=["staticlib"]
[dependencies]
yumi-core={path="../core"}
[profile.release]
opt-level=3
codegen-units=1
lto="fat"
panic="abort"
debug=false
incremental=false
TOML
(cd "$snap/bridge" && cargo generate-lockfile --offline)
(cd "$snap" && sha256sum {core,search,text,reducer,bridge}/Cargo.{toml,lock} {core,search,text,reducer,bridge}/src/*.rs) | tee "$snap/receipts/source-shas.txt"
output="$snap/receipts/summary.tsv"; printf 'crate\tcheck\texit\tpassed_tests\tsymbol_count\n' > "$output"
run_one() { local name=$1 check=$2 trip=${3:-}; local target="$snap/target-$name" receipt="$snap/receipts/$name-$check.txt" rc=0 n='' syms=''; if [[ $check = host ]]; then CARGO_TARGET_DIR="$target" cargo test --locked --offline --manifest-path "$snap/$name/Cargo.toml" >"$receipt" 2>&1 || rc=$?; n=$(awk '/^test result:/ {total+=$4} END {print total+0}' "$receipt"); else CARGO_TARGET_DIR="$target" cargo build --locked --offline --release --lib --manifest-path "$snap/$name/Cargo.toml" --target "$trip" >"$receipt" 2>&1 || rc=$?; if [[ $name = bridge && $rc = 0 ]]; then nm -g --defined-only "$target/$trip/release/libyumi_bridge_check.a" 2>/dev/null | grep -E ' [Tt] yumi_core_(abi_version|lrc_parse_v1|free_bytes_v1|music_project_utf16_v1|waveform_accumulate_v1|waveform_pack_v1)$' >"$snap/receipts/bridge-symbols-$trip.txt" || true; syms=$(awk '{print $NF}' "$snap/receipts/bridge-symbols-$trip.txt" | sort -u | wc -l); [[ $syms = 6 ]] || rc=1; fi; fi; printf '%s\t%s\t%s\t%s\t%s\n' "$name" "$check" "$rc" "$n" "$syms" >> "$output"; echo "$name $check: $rc"; }
for name in core search text reducer; do run_one "$name" host & done; wait
for trip in aarch64-linux-android armv7-linux-androideabi i686-linux-android x86_64-linux-android; do for name in core search text reducer bridge; do run_one "$name" "$trip" "$trip" & done; wait; done
sort "$output" | tee "$snap/receipts/sorted-summary.tsv"
awk -F '\t' 'NR>1 && $3!=0 {fail=1} END {exit fail}' "$output"
