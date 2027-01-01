#!/usr/bin/env bash
# Link the original six R1/R2 optional JNI ABI symbols against a standalone
# archive of the pinned Rust ABI module and yumi-core for all Android ABIs.
# For expanded R3+ export groups use check_android_full_bundle.sh with an
# actual full tgrust rebuild; this historical slice intentionally does not
# pretend to qualify the added production wrappers.
set -Eeuo pipefail

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
ndk=${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}
: "${ndk:?Set ANDROID_NDK_HOME to the pinned Android NDK}"
ndk=$(cd "$ndk" && pwd)
api=${YUMI_ANDROID_LINK_API:-21}
[[ "$api" =~ ^[0-9]+$ ]] && ((api >= 21)) || {
    echo "YUMI_ANDROID_LINK_API must be an Android API level >= 21" >&2; exit 1;
}
tool_host=${YUMI_NDK_TOOL_HOST:-linux-x86_64}
bin="$ndk/toolchains/llvm/prebuilt/$tool_host/bin"
for tool in ld.lld llvm-objcopy llvm-ar llvm-nm llvm-readelf; do
    [[ -x "$bin/$tool" ]] || { echo "Missing NDK tool: $bin/$tool" >&2; exit 1; }
done
cargo=${CARGO:-cargo}
rustc=${RUSTC:-rustc}
source_rev=${YUMI_LINK_SOURCE_REV:-}

if [[ -n "${YUMI_LINK_RECEIPT_DIR:-}" ]]; then
    out="$YUMI_LINK_RECEIPT_DIR"
    mkdir -p "$out"
    out=$(cd "$out" && pwd)
    [[ -z "$(ls -A "$out")" ]] || {
        echo "Receipt directory must be empty: $out" >&2; exit 1;
    }
else
    out=$(mktemp -d)
    trap 'rm -rf "$out"' EXIT
fi
mkdir -p "$out/source" "$out/bridge/src"

# Use a committed source tree when a revision is explicitly given; otherwise
# take an exact snapshot of the checked-out source, including local edits.
# Receipts include the byte digests, not only a Git commit label.
paths=(TMessagesProj/jni/yumi-core TMessagesProj/jni/rust-bundle/src/yumi_bridge.rs
       TMessagesProj/jni/rust-bundle/rust-toolchain.toml TMessagesProj/jni/exports.map
       TMessagesProj/jni/CMakeLists.txt TMessagesProj/build.gradle)
if [[ -n "$source_rev" ]]; then
    source_rev=$(git -C "$root" rev-parse --verify "$source_rev^{commit}")
    git -C "$root" archive "$source_rev" -- "${paths[@]}" | tar -xf - -C "$out/source"
    printf 'committed source %s\n' "$source_rev" > "$out/source-revision.txt"
else
    for path in "${paths[@]}"; do
        mkdir -p "$out/source/$(dirname "$path")"
        if [[ "$path" == TMessagesProj/jni/yumi-core ]]; then
            mkdir -p "$out/source/$path"
            (cd "$root/$path" && tar --exclude='./target' -cf - .) |
                tar -xf - -C "$out/source/$path"
        else
            cp -a "$root/$path" "$out/source/$path"
        fi
    done
    printf 'working source snapshot; HEAD=%s\n' "$(git -C "$root" rev-parse HEAD)" > "$out/source-revision.txt"
fi
(
    cd "$out/source"
    # The only relevant crate files are tracked source, manifest, lock and headers.
    find TMessagesProj -type f -print0 | sort -z | xargs -0 sha256sum
) > "$out/source-sha256.txt"

jni="$out/source/TMessagesProj/jni"
if [[ -f "$jni/yumi-core/include/yumi_core_exports.txt" ]]; then
    actual_v1=$(awk '!/^[[:space:]]*($|#)/ { print $0 }' \
        "$jni/yumi-core/include/yumi_core_exports.txt" | awk '{$1=$1; print}' | LC_ALL=C sort)
    expected_v1=$(printf 'v1 yumi_core_%s\n' abi_version lrc_parse_v1 free_bytes_v1 music_project_utf16_v1 \
        waveform_accumulate_v1 waveform_pack_v1 | LC_ALL=C sort)
    if [[ "$actual_v1" != "$expected_v1" ]]; then
        echo "This standalone qualification supports only original R1/R2 ABI v1." >&2
        echo "Use YUMI_LINK_SOURCE_REV with a committed R2 revision, or rebuild the full archive" >&2
        echo "and run Tools/rust-migration/check_android_full_bundle.sh for the expanded ABI." >&2
        exit 1
    fi
fi
pin=$(sed -n 's/^channel = "\(.*\)"$/\1/p' "$jni/rust-bundle/rust-toolchain.toml")
ndk_pin=$(sed -n 's/^[[:space:]]*ndkVersion "\([^"]*\)".*$/\1/p' "$out/source/TMessagesProj/build.gradle" | head -1)
ndk_actual=$(sed -n 's/^Pkg.Revision = //p' "$ndk/source.properties")
[[ -n "$pin" && "$("$rustc" --version | cut -d' ' -f2)" == "$pin" ]] || {
    echo "Expected pinned Rust $pin" >&2; exit 1;
}
[[ -n "$ndk_pin" && "$ndk_actual" == "$ndk_pin" ]] || {
    echo "Expected pinned Android NDK $ndk_pin, got $ndk_actual" >&2; exit 1;
}
grep -q -- '-z,max-page-size=16384' "$jni/CMakeLists.txt"
grep -q -- '-z,common-page-size=16384' "$jni/CMakeLists.txt"
{
    cat "$out/source-revision.txt"
    cat "$ndk/source.properties"
    "$rustc" --version
    "$cargo" --version
    "$bin/ld.lld" --version
    printf 'explicit Android API: %s\n' "$api"
} > "$out/toolchain.txt"

# Exact production ABI module, same release/LTO profile, dependency-free
# yumi-core only. Other tgrust dependencies deliberately not claimed.
cp "$jni/rust-bundle/src/yumi_bridge.rs" "$out/bridge/src/yumi_bridge.rs"
cat > "$out/bridge/src/lib.rs" <<'RUST'
extern crate yumi_core;
mod yumi_bridge;
RUST
cat > "$out/bridge/Cargo.toml" <<'TOML'
[package]
name = "yumi-bridge-check"
version = "0.1.0"
edition = "2024"
publish = false
[lib]
crate-type = ["staticlib"]
[dependencies]
yumi-core = { path = "../source/TMessagesProj/jni/yumi-core" }
[profile.release]
opt-level = 3
codegen-units = 1
lto = "fat"
panic = "abort"
debug = false
incremental = false
TOML
if [[ -n "${YUMI_ABI_ARCHIVE_ROOT:-}" ]]; then
    # Supplied archive bytes must come with the corresponding standalone
    # build's source snapshot (core/ and bridge/src/). Compare those exact
    # bytes before using them; the recorded archive/source hashes still
    # distinguish this mode from rebuilding in this script.
    : "${YUMI_ABI_ARCHIVE_SOURCE_DIR:?Supply the existing archive build source snapshot}"
    cmp "$jni/yumi-core/Cargo.toml" "$YUMI_ABI_ARCHIVE_SOURCE_DIR/core/Cargo.toml"
    cmp "$jni/yumi-core/Cargo.lock" "$YUMI_ABI_ARCHIVE_SOURCE_DIR/core/Cargo.lock"
    diff -r "$jni/yumi-core/src" "$YUMI_ABI_ARCHIVE_SOURCE_DIR/core/src"
    cmp "$jni/rust-bundle/src/yumi_bridge.rs" "$YUMI_ABI_ARCHIVE_SOURCE_DIR/bridge/src/yumi_bridge.rs"
    echo "Supplied standalone archive source snapshot matches the selected production Rust source bytes." \
        > "$out/prebuilt-source-binding.txt"
fi
export CARGO_TARGET_DIR="$out/target"
"$cargo" generate-lockfile --offline --manifest-path "$out/bridge/Cargo.toml" > "$out/cargo-lock.log" 2>&1

# A strong synthetic existing export is inserted into the same prelinked
# object as all actual Rust kernels. A live JNI probe references that anchor
# and the public waveform header so --gc-sections cannot erase the weak
# waveform calls solely because production audio.c is not part of this slice.
# The production two C JNI entry points are compiled unchanged.
cat > "$out/existing.c" <<'C'
int yumi_test_existing_anchor(void) { return 1; }
C
cat > "$out/probe.c" <<'C'
#include <jni.h>
#include "yumi_waveform.h"
extern int yumi_test_existing_anchor(void);
/* The full application's JNI_OnLoad/Unload bodies are not in this slice.
 * These explicit fixture providers let the unmodified production export map
 * require those named globals under LLD's strict version-script mode. */
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)vm; (void)reserved; return JNI_VERSION_1_6;
}
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm, void *reserved) {
    (void)vm; (void)reserved;
}
JNIEXPORT jint JNICALL Java_org_telegram_ui_music_YumiAbiLinkProbe_nativeLinkProbe(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    int anchor = yumi_test_existing_anchor();
    if (!yumi_core_abi_version || yumi_core_abi_version() != 1 ||
        !yumi_core_waveform_accumulate_v1 || !yumi_core_waveform_pack_v1) return anchor;
    YumiWaveformState state = {0};
    int16_t pcm[] = {0, 100, -100};
    uint8_t result[63] = {0};
    if (yumi_core_waveform_accumulate_v1(&state, 1, pcm, 3) != 0 ||
        yumi_core_waveform_pack_v1(&state, 2500, result) != 0) return -1;
    return anchor + 1;
}
C
# The incompatible fixture has callable symbols but reports ABI 2.
# A runtime call through the wrong version would abort (not executed here).
cat > "$out/incompatible.c" <<'C'
#include <stddef.h>
#include <stdint.h>
#include <stdlib.h>
#include "yumi_waveform.h"
int yumi_test_existing_anchor(void) { return 1; }
uint32_t yumi_core_abi_version(void) { return 2; }
int32_t yumi_core_lrc_parse_v1(const uint8_t *a, size_t b, uint8_t **c, size_t *d) {
    (void)a; (void)b; (void)c; (void)d; abort();
}
void yumi_core_free_bytes_v1(uint8_t *a, size_t b) { (void)a; (void)b; abort(); }
ptrdiff_t yumi_core_music_project_utf16_v1(const uint16_t *a,size_t b,const int32_t *c,
    size_t d,const int32_t *e,const uint8_t *f,const uint16_t *g,size_t h,int32_t i,
    int32_t j,int32_t *k,size_t l) {
    (void)a;(void)b;(void)c;(void)d;(void)e;(void)f;(void)g;(void)h;(void)i;(void)j;(void)k;(void)l;
    abort();
}
int32_t yumi_core_waveform_accumulate_v1(YumiWaveformState *a, uint32_t b,
     const int16_t *c, size_t d) { (void)a;(void)b;(void)c;(void)d; abort(); }
int32_t yumi_core_waveform_pack_v1(const YumiWaveformState *a, uint16_t b,
     uint8_t *c) { (void)a;(void)b;(void)c; abort(); }
C

symbols=(abi_version lrc_parse_v1 free_bytes_v1 music_project_utf16_v1 waveform_accumulate_v1 waveform_pack_v1)
printf 'ABI\tRust target\tAPI\tmode\tELF machine\tLOAD segments\tmin LOAD alignment\tJNI exports\tABI defs/local\tweak undef\tSHA256\n' > "$out/summary.tsv"
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
    case "$abi" in
        arm64-v8a) rust_target=aarch64-linux-android; triple=aarch64-linux-android; machine=AArch64 ;;
        armeabi-v7a) rust_target=armv7-linux-androideabi; triple=armv7a-linux-androideabi; machine=ARM ;;
        x86) rust_target=i686-linux-android; triple=i686-linux-android; machine='Intel 80386' ;;
        x86_64) rust_target=x86_64-linux-android; triple=x86_64-linux-android; machine='Advanced Micro Devices X86-64' ;;
    esac
    clang="$bin/$triple$api-clang"
    [[ -x "$clang" ]] || { echo "Missing NDK clang API wrapper: $clang" >&2; exit 1; }
    dir="$out/$abi"
    mkdir -p "$dir"
    "$clang" --version > "$dir/clang-version.txt"
    target_key=$(printf '%s' "$rust_target" | tr '[:lower:]-' '[:upper:]_')
    export "CARGO_TARGET_${target_key}_LINKER=$clang"
    # Native prebuild uses target compiler and release profile; no C deps in this crate.
    # Existing archive may optionally be linked directly if a prebuilt receipt
    # has already bound every archive to the selected exact source snapshot.
    if [[ -n "${YUMI_ABI_ARCHIVE_ROOT:-}" ]]; then
        archive="$YUMI_ABI_ARCHIVE_ROOT/$rust_target/release/${YUMI_ABI_ARCHIVE_NAME:-libyumi_bridge_check.a}"
        [[ -f "$archive" ]] || { echo "Missing supplied archive $archive" >&2; exit 1; }
        printf 'Externally built archive (matching source bytes verified): %s\n' "$archive" > "$dir/cargo.log"
    else
        "$cargo" build --offline --locked --release --target "$rust_target" \
            --manifest-path "$out/bridge/Cargo.toml" > "$dir/cargo.log" 2>&1
        archive="$out/target/$rust_target/release/libyumi_bridge_check.a"
    fi
    sha256sum "$archive" > "$dir/source-archive-sha256.txt"

    cflags=(-std=c11 -DANDROID -D_LARGEFILE_SOURCE=1 -fPIC -O3 -ffunction-sections -fdata-sections
            -fvisibility=hidden -flto=full -ffast-math -funroll-loops -fno-strict-aliasing -fno-math-errno
            -Wall -Wextra -Werror)
    "$clang" "${cflags[@]}" -I"$jni/yumi-core/include" \
        -c "$jni/yumi-core/bridge/yumi_core_jni.c" -o "$dir/jni.o"
    "$clang" "${cflags[@]}" -I"$jni/yumi-core/include" \
        -c "$out/probe.c" -o "$dir/probe.o"
    # The prelinked archive must be ELF, not LLVM bitcode. The synthetic strong
    # symbol is added before prelink, matching a single existing aggregate member.
    "$clang" -fPIC -O2 -c "$out/existing.c" -o "$dir/existing.o"
    "$clang" -std=c11 -fPIC -O2 -DYUMI_CORE_WAVEFORM_STRONG=1 -I"$jni/yumi-core/include" \
        -c "$out/incompatible.c" -o "$dir/incompatible.o"
    "$bin/ld.lld" -r --whole-archive "$archive" --no-whole-archive "$dir/existing.o" \
        -o "$dir/tgrust-present.o" > "$dir/prelink.log" 2>&1
    "$bin/llvm-objcopy" --wildcard --keep-global-symbol='yumi_core_*' \
        --keep-global-symbol='yumi_test_existing_anchor' "$dir/tgrust-present.o"
    "$bin/llvm-nm" --extern-only --defined-only "$dir/tgrust-present.o" > "$dir/prelinked-symbols.txt"
    for suffix in "${symbols[@]}"; do
        grep -Eq " T yumi_core_${suffix}$" "$dir/prelinked-symbols.txt" || {
            echo "Missing export $suffix from $abi prelinked archive" >&2; exit 1;
        }
    done
    "$bin/llvm-ar" rcD "$dir/libtgrust-present.a" "$dir/tgrust-present.o"
    "$bin/llvm-ar" rcD "$dir/libtgrust-absent.a" "$dir/existing.o"
    "$bin/llvm-ar" rcD "$dir/libtgrust-incompatible.a" "$dir/incompatible.o"

    for mode in present absent incompatible; do
        result="$dir/libyumi-abi-link-$mode.so"
        "$clang" -shared -flto=full -Wl,--no-undefined -Wl,--gc-sections \
            -Wl,--version-script="$jni/exports.map" \
            -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 \
            -o "$result" "$dir/jni.o" "$dir/probe.o" "$dir/libtgrust-$mode.a" -ldl -lm -llog \
            > "$dir/link-$mode.log" 2>&1 || { cat "$dir/link-$mode.log" >&2; exit 1; }
        "$bin/llvm-readelf" --file-header --program-headers --symbols --dyn-syms --dynamic --wide "$result" \
            > "$dir/elf-$mode.txt"
        # Verify actual ELF class/machine, LOAD layout, export visibility and
        # optional-symbol linkage from the linked Android shared object.
        python3 - "$dir/elf-$mode.txt" "$result" "$mode" "$machine" "$abi" "$rust_target" "$api" <<'PY' >> "$out/summary.tsv"
import hashlib, pathlib, re, sys
receipt, binary, mode, expected_machine, abi, target, api = sys.argv[1:]
data = pathlib.Path(receipt).read_text()
machine = re.search(r"(?m)^\s*Machine:\s*(.+)$", data).group(1).strip()
assert machine == expected_machine, (machine, expected_machine)
elf_class = re.search(r"(?m)^\s*Class:\s*(\S+)", data).group(1)
assert elf_class == ("ELF64" if abi in ("arm64-v8a", "x86_64") else "ELF32"), elf_class
assert re.search(r"(?m)^\s*Type:\s*DYN\b", data), "not a shared ELF"
loads = []
for line in data.splitlines():
    if re.match(r"\s*LOAD\s+", line):
        fields = line.split()
        offset, vaddr, align = int(fields[1],16), int(fields[2],16), int(fields[-1],16)
        assert align >= 16384 and offset % 16384 == vaddr % 16384, line
        loads.append(align)
assert loads, "no PT_LOAD"
assert not re.search(r"(?m)^.*\(TEXTREL\)", data), "unexpected text relocation"
needed = re.findall(r"(?m)^.*\(NEEDED\).*Shared library: \[([^\]]+)\]", data)
assert needed and set(needed) <= {"libc.so", "libdl.so", "libm.so", "liblog.so"}, needed
tables = {}
current = None
for line in data.splitlines():
    m = re.match(r"Symbol table '(\.\w+)' contains", line)
    if m:
        current = m.group(1)
        tables[current] = {}
        continue
    fields = line.split()
    if current and len(fields) >= 8 and re.fullmatch(r"\d+:", fields[0]):
        # Num Value Size Type Bind Vis Ndx Name
        tables[current][fields[7].split('@')[0]] = fields[3:7]
dyn = tables[".dynsym"]
sym = tables[".symtab"]
def defined(row):
    return row[3] != "UND"
jni = {
    "Java_org_telegram_ui_music_LrcParser_nativeParseLrc",
    "Java_org_telegram_ui_music_MusicLibraryFilter_projectNative",
    "Java_org_telegram_ui_music_YumiAbiLinkProbe_nativeLinkProbe",
}
exports = {name for name,row in dyn.items() if name.startswith("Java_") and defined(row)}
assert exports == jni, (exports,jni)
assert all(dyn[name][1:3] == ["GLOBAL","DEFAULT"] for name in jni)
assert all(name in dyn and defined(dyn[name]) and dyn[name][1:3] == ["GLOBAL","DEFAULT"]
    for name in ("JNI_OnLoad","JNI_OnUnload")), "missing fixture lifecycle export"
names = ["yumi_core_" + s for s in ("abi_version", "lrc_parse_v1", "free_bytes_v1",
    "music_project_utf16_v1", "waveform_accumulate_v1", "waveform_pack_v1")]
assert not any(name in dyn and defined(dyn[name]) for name in names), "public Rust export"
if mode == "absent":
    assert all(name in dyn and dyn[name][1] == "WEAK" and not defined(dyn[name]) for name in names), [
        (name,dyn.get(name)) for name in names]
    definitions, weak = 0, len(names)
else:
    assert all(name in sym and defined(sym[name]) and sym[name][1] == "LOCAL" for name in names), [
        (name,sym.get(name)) for name in names]
    assert not any(name in dyn and not defined(dyn[name]) for name in names), "unresolved optional symbol"
    definitions, weak = len(names), 0
digest = hashlib.sha256(pathlib.Path(binary).read_bytes()).hexdigest()
print("\t".join(map(str,[abi,target,api,mode,machine,len(loads),hex(min(loads)),len(exports),definitions,weak,digest])))
PY
        printf 'PASS %s %s Android API%s native link\n' "$abi" "$mode" "$api"
    done
done
cat "$out/toolchain.txt"
cat "$out/summary.tsv"
echo "PASS 12 actual NDK shared-object link/ELF checks; not an Android execution or full APK build"
