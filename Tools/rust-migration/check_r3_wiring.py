#!/usr/bin/env python3
"""Verify exact R3 source wiring before producing a QA or rollback APK.

This is a source gate, not a native-link or Android runtime receipt.
The native gates compile the manifest's JNI C sources on each Android ABI.
"""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[2]
jni = root / "TMessagesProj/jni"
core = jni / "yumi-core"
bundle = jni / "rust-bundle"
cmake = (jni / "CMakeLists.txt").read_text()
rules = (root / "TMessagesProj/proguard-rules.pro").read_text()
gradle = (root / "TMessagesProj/build.gradle").read_text()

def data(path):
    return [line.split() for line in path.read_text().splitlines()
            if line.strip() and not line.lstrip().startswith("#")]

def require(ok, message):
    if not ok:
        raise SystemExit(message)

abi = data(core / "include/yumi_core_exports.txt")
manifest = data(core / "include/yumi_core_jni_exports.txt")
non_jni = {row[0] for row in data(core / "include/yumi_core_non_jni_symbols.txt")}
require(all(len(r) == 2 for r in abi + manifest), "Malformed manifest row")
expected = {symbol for _, symbol in abi}
require(len(expected) == len(abi), "Duplicate Rust ABI symbol")
require(len({symbol for _, symbol in manifest}) == len(manifest), "Duplicate JNI symbol")
require({symbol for group, symbol in abi if group == "v1"} == {
    "yumi_core_abi_version", "yumi_core_lrc_parse_v1", "yumi_core_free_bytes_v1",
    "yumi_core_music_project_utf16_v1", "yumi_core_waveform_accumulate_v1",
    "yumi_core_waveform_pack_v1"}, "Original six-symbol ABI mutated")
require(non_jni <= expected, "Unknown non-JNI symbol")
rust_srcs = list((core / "src").glob("*.rs")) + list((bundle / "src").glob("*.rs"))
for symbol in expected:
    defs = [p for p in rust_srcs if re.search(r'extern\s+"C"\s+fn\s+' + re.escape(symbol) + r'\s*\(', p.read_text())]
    require(len(defs) == 1, f"{symbol}: expected one Rust definition, found {defs}")
    owner = defs[0]
    lib = owner.parent / "lib.rs"
    if owner != lib:
        require(re.search(r'\bmod\s+'+re.escape(owner.stem)+r'\s*;', lib.read_text()),
                f"{owner.name}: Rust module is not linked")
for path, symbol in manifest:
    source = (jni / path)
    require(source.is_file(), f"Missing JNI source: {path}")
    require(cmake.count(path) == 1, f"{path}: expected one CMake entry")
    require(re.search(r'\b'+re.escape(symbol)+r'\s*\(', source.read_text()),
            f"{path}: missing {symbol}")
    # Current owners contain neither escaped underscores nor overloaded JNI names.
    owner, method = symbol.removeprefix("Java_").rsplit("_", 1)
    dotted = owner.replace("_", ".")
    java = root / "TMessagesProj/src/main/java" / (dotted.replace(".", "/") + ".java")
    require(java.is_file(), f"Missing Java owner {dotted}")
    require(re.search(r'\bnative\b[^;{}]*\b'+re.escape(method)+r'\s*\(',java.read_text()),
            f"Missing Java native method: {dotted}.{method}")
    require(dotted in rules or dotted.rsplit(".",1)[0]+".*" in rules,
            f"No exact or package native keep rule for {dotted}")
require('project.findProperty("yumiCoreExperiment") == "true"' in gradle,
        "QA selector must remain exact explicit true")
require('YUMI_CORE_WAVEFORM_EXPERIMENT "Use Rust waveform kernels where available" OFF' in cmake,
        "Ordinary native C experiment must remain off")
for symbol, define in (
        ("yumi_core_image_invert_stats_v1", "YUMI_CORE_IMAGE_INVERT_EXPERIMENT"),
        ("yumi_core_cdt_histogram_v1", "YUMI_CORE_IMAGE_CDT_EXPERIMENT"),
        ("yumi_core_rgba_region_sums_v1", "YUMI_CORE_IMAGE_AVERAGE_EXPERIMENT"),
        ("yumi_core_extract_alpha_v1", "YUMI_CORE_IMAGE_ALPHA_EXPERIMENT"),
        ("yumi_core_alpha_invert_v1", "YUMI_CORE_IMAGE_ALPHA_INVERT_EXPERIMENT"),
        ("yumi_core_rgba_multiply_v1", "YUMI_CORE_IMAGE_MULTIPLY_EXPERIMENT"),
        ("yumi_core_softlight_partial_v1", "YUMI_CORE_IMAGE_SOFTLIGHT_EXPERIMENT")):
    if symbol not in expected:
        continue
    gate = re.search(r"if\(YUMI_CORE_WAVEFORM_EXPERIMENT\)(.*?)endif\(\)", cmake, re.S)
    require(gate and define+"=1" in gate.group(1), f"{symbol}: missing explicit C QA gate")
    image = (jni / "image.cpp").read_text()
    require("#if defined("+define+")" in image and symbol in image,
            f"{symbol}: missing exact gated bitmap owner")
print(f"PASS exact production wiring: {len(expected)} Rust ABI definitions, {len(manifest)} JNI methods, {len(non_jni)} non-JNI capability probes, default-off gates")
