#!/usr/bin/env bash
# Static qualification for a production prelinked Rust bundle archive.
# Compares ALL old exported API symbols against the candidate, then links the
# unchanged JNI bridge against real old/new full aggregates. No Android/device
# execution, full libtmessages C++ link or APK certification is implied.
set -Eeuo pipefail
if [[ $# != 4 ]]; then
    echo "usage: $0 ANDROID_ABI BASELINE_LIBTGRUST.A CANDIDATE_LIBTGRUST.A RECEIPT_DIR" >&2
    exit 1
fi
root=$(cd "${YUMI_FULL_GATE_SOURCE_ROOT:-$(dirname "${BASH_SOURCE[0]}")/../..}" && pwd)
abi=$1
baseline=$(realpath "$2")
candidate=$(realpath "$3")
out=$(realpath -m "$4")
ndk=${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}
: "${ndk:?Set ANDROID_NDK_HOME}"
ndk=$(cd "$ndk" && pwd)
ndk_pin=$(sed -n 's/^[[:space:]]*ndkVersion "\([^"]*\)".*$/\1/p' "$root/TMessagesProj/build.gradle" | head -1)
ndk_actual=$(sed -n 's/^Pkg.Revision = //p' "$ndk/source.properties")
[[ "$ndk_pin" == "$ndk_actual" && -n "$ndk_pin" ]] || { echo "Wrong NDK $ndk_actual (expected $ndk_pin)" >&2; exit 1; }
api=${YUMI_ANDROID_LINK_API:-21}
[[ "$api" =~ ^[0-9]+$ ]] && (( api >= 21 )) || { echo "Android API must be >=21" >&2; exit 1; }
case "$abi" in
    arm64-v8a) triple=aarch64-linux-android; machine=AArch64; class=ELF64 ;;
    armeabi-v7a) triple=armv7a-linux-androideabi; machine=ARM; class=ELF32 ;;
    x86) triple=i686-linux-android; machine='Intel 80386'; class=ELF32 ;;
    x86_64) triple=x86_64-linux-android; machine='Advanced Micro Devices X86-64'; class=ELF64 ;;
    *) echo "unsupported ABI: $abi" >&2; exit 1 ;;
esac
bin="$ndk/toolchains/llvm/prebuilt/${YUMI_NDK_TOOL_HOST:-linux-x86_64}/bin"
clang="$bin/$triple$api-clang"
for tool in "$clang" "$bin/llvm-nm" "$bin/llvm-ar" "$bin/llvm-readelf"; do
    [[ -x "$tool" ]] || { echo "missing tool $tool" >&2; exit 1; }
done
[[ -f "$baseline" && -f "$candidate" && "$baseline" != "$candidate" ]]
mkdir -p "$out"
[[ -z "$(ls -A "$out")" ]] || { echo "Receipt directory must be empty" >&2; exit 1; }
jni="$root/TMessagesProj/jni"
rust_manifest="$jni/yumi-core/include/yumi_core_exports.txt"
jni_manifest="$jni/yumi-core/include/yumi_core_jni_exports.txt"
non_jni_manifest="$jni/yumi-core/include/yumi_core_non_jni_symbols.txt"
sha256sum "$baseline" "$candidate" "$jni/yumi-core/include/yumi_core_bridge.h" \
    "$jni/yumi-core/include/yumi_waveform.h" "$jni/exports.map" "$rust_manifest" "$jni_manifest" \
    "$non_jni_manifest" > "$out/sha256.txt"
{
    cat "$ndk/source.properties"
    "$clang" --version
    printf 'ABI=%s Android API=%s\n' "$abi" "$api"
} > "$out/toolchain.txt"

# The original and new production scripts localize the symbols in one
# relocatable object. Compare types as well as names; an exported datum must
# not silently turn into a function or vice versa.
for mode in baseline candidate; do
    archive="$baseline"
    [[ "$mode" != candidate ]] || archive="$candidate"
    "$bin/llvm-ar" t "$archive" > "$out/$mode-members.txt"
    [[ "$(cat "$out/$mode-members.txt")" == tgrust.o ]] || {
        echo "$mode archive is not one prelinked tgrust.o" >&2; exit 1;
    }
    "$bin/llvm-nm" --extern-only --defined-only "$archive" > "$out/$mode-nm.txt"
done
python3 -I - "$out" "$rust_manifest" "$jni_manifest" "$non_jni_manifest" "$jni" <<'PY'
from pathlib import Path
import re, sys
out = Path(sys.argv[1])
rust_manifest,jni_manifest,non_jni_manifest,jni_root = map(Path,sys.argv[2:])
def records(path, arity):
    for number, line in enumerate(path.read_text().splitlines(), 1):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        fields = line.split()
        assert len(fields) == arity, (path, number, fields)
        yield fields
def exports(mode):
    result = {}
    for line in (out / f"{mode}-nm.txt").read_text().splitlines():
        match = re.fullmatch(r'\s*[0-9a-fA-F]+\s+(\w)\s+(\S+)\s*', line)
        if match is None:
            if line and line != 'tgrust.o:':
                raise AssertionError(f"unrecognized symbol listing: {line}")
            continue
        typ, name = match.groups()
        assert name not in result, f"duplicate symbol {name}"
        result[name] = typ
    assert result
    return result
old, new = exports("baseline"), exports("candidate")
removed = sorted(old.keys() - new.keys())
added = sorted(new.keys() - old.keys())
changed = sorted(name for name in old.keys() & new.keys() if old[name] != new[name])
required_v1 = {"yumi_core_" + suffix for suffix in (
    "abi_version", "lrc_parse_v1", "free_bytes_v1", "music_project_utf16_v1",
    "waveform_accumulate_v1", "waveform_pack_v1")}
groups = {}
expected = set()
for group,name in records(rust_manifest,2):
    assert re.fullmatch(r"[a-z0-9][a-z0-9-]*",group), group
    assert re.fullmatch(r"yumi_core_[A-Za-z0-9_]+",name) and name not in expected, name
    groups.setdefault(group,set()).add(name)
    expected.add(name)
assert groups.get("v1") == required_v1, "immutable ABI v1 group changed"
present_before = expected & old.keys()
for group,names in groups.items():
    present = names & present_before
    assert not present or present == names, f"baseline has partial Yumi ABI group {group}: {sorted(present)}"
assert all(not name.startswith("yumi_core_") or name in expected for name in old), "unknown original Yumi ABI symbol"
assert not removed, f"old ABI symbols missing: {removed}"
assert not changed, f"old ABI symbol types changed: {changed}"
assert added == sorted(expected - present_before), f"unexpected added ABI symbols: {added}"
assert all(new[n] == "T" for n in expected)
print(f"PASS preserved {len(old)} prior exports with identical symbol types; added exactly {len(added)} optional kernels")
(out / "symbol-parity.txt").write_text(f"preserved={len(old)} added={len(added)} removed=0 type_changes=0\n" + "\n".join(sorted(expected)) + "\n")
(out / "added-symbols.txt").write_text("".join(name + "\n" for name in added))
(out / "baseline-symbols.txt").write_text("".join(name + "\n" for name in sorted(present_before)))
# Exact JNI sources and exports: no basename assumption or implicit wildcard.
sources = set()
jni_names = set()
for source,name in records(jni_manifest,2):
    p = Path(source)
    assert not p.is_absolute() and ".." not in p.parts and p.suffix == ".c", source
    assert re.fullmatch(r"[A-Za-z0-9_./-]+",source), source
    assert (jni_root / p).is_file() and (jni_root / p).resolve().is_relative_to(jni_root.resolve()), source
    assert re.fullmatch(r"Java_[A-Za-z0-9_]+",name) and name not in jni_names, name
    sources.add(source)
    jni_names.add(name)
assert {
    "Java_org_telegram_ui_music_LrcParser_nativeParseLrc",
    "Java_org_telegram_ui_music_MusicLibraryFilter_projectNative",
} <= jni_names, "original JNI bridge entries missing"
(out / "jni-sources.txt").write_text("".join(name+"\n" for name in sorted(sources)))
(out / "jni-exports.txt").write_text("".join(name+"\n" for name in sorted(jni_names)))
# An explicit non-JNI owner list documents the only symbols for which we
# cannot compile the real production call boundary in this isolated slice.
# Address-only weak fixture references preserve link-time coverage, not
# runtime/ABI-call correctness.
non_jni = set()
for (name,) in records(non_jni_manifest,1):
    assert name in expected and name not in required_v1 and name not in non_jni, name
    non_jni.add(name)
(out / "non-jni-symbols.txt").write_text("".join(name+"\n" for name in sorted(non_jni)))
with (out / "non-jni-probe.h").open("w") as f:
    for i,name in enumerate(sorted(non_jni)):
        f.write(f'extern char yumi_gate_addr_{i}[] __asm__("{name}") __attribute__((weak));\n')
    f.write("static int yumi_gate_non_jni_addresses(void) {\n    int observed = 0;\n")
    for i in range(len(non_jni)):
        f.write(f"    observed += (yumi_gate_addr_{i} != 0);\n")
    f.write("    return observed;\n}\n")
PY

# Use a real pre-existing strong tlottie API reference. It extracts the
# aggregate archive member in precisely the same way as the production app.
# The JNI bridge is compiled unchanged; the lifecycle and waveform probe are
# fixture providers (production audio.c and app lifecycle are separate).
cat > "$out/probe.c" <<'C'
#include <jni.h>
#include "yumi_waveform.h"
#include "non-jni-probe.h"
extern unsigned int tlottie_width(const void *anim);
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)vm; (void)reserved; return JNI_VERSION_1_6;
}
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm, void *reserved) {
    (void)vm; (void)reserved;
}
JNIEXPORT jint JNICALL Java_org_telegram_ui_music_YumiFullBundleProbe_nativeProbe(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    int anchor = (int)tlottie_width(0) + yumi_gate_non_jni_addresses();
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
cflags=(-std=c11 -DANDROID -D_LARGEFILE_SOURCE=1 -fPIC -O3 -ffunction-sections -fdata-sections
        -fvisibility=hidden -flto=full -ffast-math -funroll-loops -fno-strict-aliasing
        -fno-math-errno -Wall -Wextra -Werror)
jni_objects=()
while IFS= read -r source; do
    object="$out/jni-${#jni_objects[@]}.o"
    sha256sum "$jni/$source" >> "$out/sha256.txt"
    "$clang" "${cflags[@]}" -I"$jni/yumi-core/include" -I"$jni" -c "$jni/$source" -o "$object"
    jni_objects+=("$object")
done < "$out/jni-sources.txt"
"$clang" "${cflags[@]}" -I"$jni/yumi-core/include" -c "$out/probe.c" -o "$out/probe.o"
for mode in baseline candidate; do
    archive="$baseline"
    [[ "$mode" != candidate ]] || archive="$candidate"
    so="$out/$mode.so"
    "$clang" -shared -flto=full -Wl,--no-undefined -Wl,--gc-sections \
        -Wl,--version-script="$jni/exports.map" -Wl,-z,max-page-size=16384 \
        -Wl,-z,common-page-size=16384 -o "$so" "${jni_objects[@]}" "$out/probe.o" "$archive" \
        -ldl -lm -llog -landroid > "$out/$mode-link.txt" 2>&1 || { cat "$out/$mode-link.txt" >&2; exit 1; }
    "$bin/llvm-readelf" --file-header --program-headers --dynamic --symbols --dyn-syms --wide "$so" > "$out/$mode-elf.txt"
    python3 -I - "$out/$mode-elf.txt" "$mode" "$machine" "$class" "$out" <<'PY'
from pathlib import Path
import re, sys
file, mode, machine, elfclass, out = sys.argv[1:]
out = Path(out)
data = Path(file).read_text()
assert re.search(r"(?m)^\s*Machine:\s*(.+)$", data).group(1).strip() == machine
assert re.search(r"(?m)^\s*Class:\s*(\S+)", data).group(1) == elfclass
assert re.search(r"(?m)^\s*Type:\s*DYN\b", data), "not a shared ELF"
loads = []
for line in data.splitlines():
    if re.match(r"\s*LOAD\s+", line):
        f = line.split()
        offset, vaddr, align = int(f[1], 16), int(f[2], 16), int(f[-1], 16)
        assert align >= 16384 and align & (align-1) == 0 and offset % align == vaddr % align, line
        loads.append(align)
assert loads and "(TEXTREL)" not in data
needed = set(re.findall(r"(?m)^.*\(NEEDED\).*Shared library: \[([^\]]+)\]", data))
assert needed and needed <= {"libc.so","libdl.so","libm.so","liblog.so","libandroid.so"}, needed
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
        tables[current][fields[7].split("@")[0]] = fields[3:7]
dyn, sym = tables[".dynsym"], tables[".symtab"]
def defined(row):
    return row[3] != "UND"
expected = set((out / "jni-exports.txt").read_text().splitlines()) | {
    "Java_org_telegram_ui_music_YumiFullBundleProbe_nativeProbe",
    "JNI_OnLoad", "JNI_OnUnload",
}
exports = {name for name, row in dyn.items() if defined(row) and row[1] != "LOCAL"}
assert exports == expected, (exports, expected)
assert all(dyn[name][1:3] == ["GLOBAL","DEFAULT"] for name in expected)
assert "tlottie_width" in sym and defined(sym["tlottie_width"]), "real aggregate anchor missing"
assert sym["tlottie_width"][1] == "LOCAL"
names = set((out / "symbol-parity.txt").read_text().splitlines()[1:])
present = names if mode == "candidate" else set((out / "baseline-symbols.txt").read_text().splitlines())
absent = names - present
assert all(n in dyn and dyn[n][1] == "WEAK" and not defined(dyn[n]) for n in absent), [
    (n,dyn.get(n)) for n in absent]
assert all(n in sym and defined(sym[n]) and sym[n][1] == "LOCAL" and n not in dyn for n in present), [
    (n,sym.get(n),dyn.get(n)) for n in present]
print(f"PASS {mode}: {machine} {elfclass}, {len(loads)} 16-KiB aligned LOAD segments, "
      f"{len(exports)} JNI entries, {len(absent)} optional kernels weak absent, {len(present)} localized")
PY
done
sha256sum "$out/baseline.so" "$out/candidate.so" >> "$out/sha256.txt"
echo "PASS full aggregate symbol and NDK JNI link qualification for $abi (not full app/device)"
