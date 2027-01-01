#!/usr/bin/env bash
# Run inside the Android builder only after the experimental standalone APK
# succeeds. Proves packaging, exact native build identity, opt-in flags and
# signature validity. This is not a substitute for device tests.
set -Eeuo pipefail
[[ $# == 3 ]] || { echo "usage: $0 SOURCE_ROOT BUILD_RECEIPT_PATH SOURCE_RECEIPT_PATH" >&2; exit 1; }
root="$(cd "$1" && pwd)"
receipt="$2"
: "${ANDROID_HOME:?Set Android SDK path}"
: "${ANDROID_NDK_HOME:?Set Android NDK path}"
python3 - "$root" "$receipt" "$3" <<'PY'
from pathlib import Path
import hashlib
import os
import re
import subprocess
import sys
import tempfile
import zipfile

root, receipt, source_receipt = map(Path, sys.argv[1:])
ndk = Path(os.environ["ANDROID_NDK_HOME"])
sdk = Path(os.environ["ANDROID_HOME"])
tools = ndk / "toolchains/llvm/prebuilt/linux-x86_64/bin"
build_tools = sdk / "build-tools" / os.environ.get("ANDROID_BUILD_TOOLS_VERSION", "36.0.0")
nm, readelf = tools / "llvm-nm", tools / "llvm-readelf"
aapt, apksigner = build_tools / "aapt", build_tools / "apksigner"
for tool in (nm, readelf, aapt, apksigner):
    if not tool.is_file():
        raise SystemExit(f"Missing qualification tool: {tool.name}")

def check(condition, message):
    if not condition:
        raise SystemExit(message)

def run(*argv):
    return subprocess.check_output(tuple(map(str, argv)), text=True, stderr=subprocess.STDOUT)

def hash_file(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()

def symbol_names(output):
    return {match.group(1) for line in output.splitlines()
            if (match := re.search(r"\s[tT]\s+(\S+)\s*$", line))}

def build_id(path):
    matches = re.findall(r"(?im)^\s*Build ID:\s*([0-9a-f]+)\s*$", run(readelf, "--notes", path))
    check(len(matches) == 1, f"Missing/ambiguous ELF build identity for {path.name}")
    return matches[0].lower()

jni = root / "TMessagesProj"
archive = jni / "jni/prebuild/lib/arm64-v8a/libtgrust.a"
mandatory_kernels = {"yumi_core_" + suffix for suffix in (
    "abi_version", "lrc_parse_v1", "free_bytes_v1", "music_project_utf16_v1",
    "waveform_accumulate_v1", "waveform_pack_v1")}
# The prior exact-source aggregate qualification records all newly added
# ABI definitions, not only the initial six. This lets later optional kernels
# be included without claiming they were linked merely because they compile.
source = source_receipt.read_text()
source_commit = re.search(r"(?m)^source_commit=([0-9a-f]{40})$", source)
source_archive = re.search(r"(?m)^archive_sha256=([0-9a-f]{64})$", source)
parity = re.search(r"(?m)^preserved=([0-9]+) added=([0-9]+) removed=0 type_changes=0$", source)
kernel_list = re.findall(r"(?m)^yumi_core_[a-z0-9_]+$", source)
kernel_names = set(kernel_list)
check(source_commit is not None and source_archive is not None and parity is not None,
      "Missing or invalid exact-source aggregate qualification receipt")
manifest_lines = (jni / "jni/yumi-core/include/yumi_core_exports.txt").read_text().splitlines()
manifest = {}
for line in manifest_lines:
    line = line.strip()
    if not line or line.startswith("#"):
        continue
    match = re.fullmatch(r"([A-Za-z0-9_-]+)\s+(yumi_core_[a-z0-9_]+)", line)
    check(match is not None, "Invalid grouped C ABI export manifest entry")
    group, symbol = match.groups()
    check(symbol not in manifest, "Duplicate C ABI export manifest entry")
    manifest[symbol] = group
check({name for name, group in manifest.items() if group == "v1"} == mandatory_kernels,
      "Mandatory ABI v1 manifest group changed")
check(len(kernel_list) == len(kernel_names) and kernel_names == set(manifest)
      and 0 <= int(parity.group(2)) <= len(kernel_names),
      "Aggregate qualification receipt does not match exact grouped C ABI export manifest")
check(hash_file(archive) == source_archive.group(1),
      "Archive copied into Docker does not match the qualified source-built archive")
mandatory_jni = {
    "Java_org_telegram_ui_music_LrcParser_nativeParseLrc",
    "Java_org_telegram_ui_music_MusicLibraryFilter_projectNative",
}
jni_lines = [line.strip() for line in (jni / "jni/yumi-core/include/yumi_core_jni_exports.txt").read_text().splitlines()
             if line.strip() and not line.strip().startswith("#")]
jni_names = set()
for line in jni_lines:
    match = re.fullmatch(r"([A-Za-z0-9_.\-/]+\.c(?:pp)?)\s+(Java_[A-Za-z0-9_]+)", line)
    check(match is not None, "Invalid JNI source/export manifest entry")
    source_path, name = match.groups()
    check(not source_path.startswith("/") and ".." not in Path(source_path).parts,
          "Unsafe JNI source manifest path")
    check(name not in jni_names, "Duplicate JNI export manifest entry")
    jni_names.add(name)
check(mandatory_jni <= jni_names, "JNI manifest omitted mandatory JNI entry points")
check(kernel_names <= symbol_names(run(nm, "--extern-only", "--defined-only", archive)),
      "Rust aggregate lacks one or more qualified Yumi ABI definitions")

configs = list((jni / "build/generated").rglob("BuildConfig.java"))
check(any(re.search(r"\bYUMI_CORE_QA_EXPERIMENT\s*=\s*true\s*;", p.read_text(errors="replace"))
          for p in configs), "Generated Android BuildConfig does not enable the QA experiment")
cmake = [p for p in (jni / ".cxx").rglob("CMakeCache.txt")
         if p.parent.name == "arm64-v8a"]
check(any("YUMI_CORE_WAVEFORM_EXPERIMENT:BOOL=ON" in p.read_text(errors="replace").splitlines()
          for p in cmake), "Android ARM64 CMake did not enable the waveform experiment")

apks = list((root / "TMessagesProj_AppStandalone/build/outputs/apk").rglob("*.apk"))
check(len(apks) == 1, "Expected exactly one Rust QA standalone APK")
apk = apks[0]
library = "lib/arm64-v8a/libtmessages.49.so"
with tempfile.TemporaryDirectory(prefix="yumigram-rust-qa-") as tmp:
    with zipfile.ZipFile(apk) as package:
        so_entries = [n for n in package.namelist() if n.startswith("lib/") and n.endswith("/libtmessages.49.so")]
        check(so_entries == [library], f"Unexpected tmessages ABI package layout: {so_entries}")
        packaged = Path(tmp) / "libtmessages.49.so"
        with package.open(library) as source, packaged.open("wb") as dest:
            import shutil
            shutil.copyfileobj(source, dest)
    elf_header = run(readelf, "--file-header", packaged)
    check(re.search(r"(?m)^\s*Machine:\s*AArch64\s*$", elf_header), "APK native library is not ARM64")
    check(re.search(r"(?m)^\s*Class:\s*ELF64\s*$", elf_header), "APK native library is not ELF64")
    check(jni_names <= symbol_names(run(nm, "--dynamic", "--defined-only", packaged)),
          "APK native library lacks required JNI entry points")
    elf_id = build_id(packaged)
    # AGP keeps unstripped CMake outputs under intermediates/cxx before the
    # strip task. Match by build ID, not a stale cache path or filename alone.
    candidates = set()
    for native_dir in (jni / "build/intermediates/cxx", jni / ".cxx"):
        candidates.update(native_dir.rglob("libtmessages.49.so"))
    exact = []
    for candidate in candidates:
        if candidate.parent.name != "arm64-v8a":
            continue
        try:
            if build_id(candidate) == elf_id:
                exact.append(candidate)
        except (SystemExit, subprocess.CalledProcessError):
            continue
    check(bool(exact), "No unstripped CMake ARM64 library matches the APK's build ID")
    check(any(kernel_names <= symbol_names(run(nm, "--defined-only", p)) for p in exact),
          "APK-matched native library does not contain every qualified Rust implementation")

badging = run(aapt, "dump", "badging", apk)
package = re.search(r"(?m)^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", badging)
check(package is not None, "Cannot identify signed APK package/version")
props = dict(line.split("=", 1) for line in (root / "gradle.properties").read_text().splitlines()
             if re.match(r"^(APP_PACKAGE|APP_VERSION_CODE|APP_VERSION_NAME)=", line))
expected = (props["APP_PACKAGE"] + ".web", str(int(props["APP_VERSION_CODE"]) * 10 + 9), props["APP_VERSION_NAME"])
check(package.groups() == expected, f"Unexpected application identifier/version {package.groups()!r}")
sign = run(apksigner, "verify", "--verbose", "--print-certs", apk)
check("Verified using v2 scheme (APK Signature Scheme v2): true" in sign,
      "Rust QA standalone APK must verify APK v2 signature")
v3 = "Verified using v3 scheme (APK Signature Scheme v3): true" in sign
certs = re.findall(r"(?m)^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$", sign)
# This is the public signing-certificate fingerprint of the independently
# verified compatible T32 APK, not any private signing material.
t32_signer = "a08d7dc323ddf71ef3201944397e0d3cce7d40847263e11f328b68bbe19229ab"
check([digest.lower() for digest in certs] == [t32_signer],
      "Rust QA APK signing certificate does not match the verified T32 APK")
receipt.parent.mkdir(parents=True, exist_ok=True)
receipt.write_text("\n".join((
    "QA only; not a device or performance certification",
    "source_commit=" + source_commit.group(1),
    "archive_sha256=" + hash_file(archive),
    "apk_sha256=" + hash_file(apk),
    "signer_sha256=" + certs[0].lower(),
    "application_id=" + expected[0],
    "version_code=" + expected[1],
    "version_name=" + expected[2],
    "elf_build_id=" + elf_id,
    "java_qa_experiment=true",
    "cmake_waveform_experiment=true",
    "jni_entry_points=" + str(len(jni_names)),
    "matched_native_kernel_definitions=" + str(len(kernel_names)),
    "apk_v2=true",
    "apk_v3=" + str(v3).lower(),
)) + "\n")
print(f"PASS Rust QA APK: ARM64 ELF, matching native build identity, {len(kernel_names)} kernels, {len(jni_names)} JNI entry points, QA flags, package/version, v2 signature and T32 signer match")
PY
