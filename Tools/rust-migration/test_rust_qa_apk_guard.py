#!/usr/bin/env python3
"""Host qualification of QA build routing and APK/native fail-closed checks.

Uses actual pinned Android NDK linker, nm, readelf and strip on a synthetic
ARM64 ELF, but mocks aapt/apksigner responses. No production signing keys or
device execution are needed. Full real APK build still must pass CI.
"""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile

import yaml

ROOT = Path(__file__).resolve().parents[2]
GUARD = ROOT / "Tools/rust-migration/verify_rust_qa_apk.sh"
SIGNER = "a08d7dc323ddf71ef3201944397e0d3cce7d40847263e11f328b68bbe19229ab"
KERNEL_NAMES = ["yumi_core_" + suffix for suffix in (
    "abi_version", "lrc_parse_v1", "free_bytes_v1", "music_project_utf16_v1",
    "waveform_accumulate_v1", "waveform_pack_v1")]
JNI_NAMES = [
    "Java_org_telegram_ui_music_LrcParser_nativeParseLrc",
    "Java_org_telegram_ui_music_MusicLibraryFilter_projectNative"]
checks = 0


def ok(condition, message):
    global checks
    if not condition:
        raise AssertionError(message)
    checks += 1


def route_tests():
    workflow = yaml.load((ROOT / ".github/workflows/build.yml").read_text(), Loader=yaml.BaseLoader)
    ok(workflow["on"]["push"]["branches"] == [
        "yumigram", "master", "codex/yumigram-2-full", "optimization"], "optimization-only addition")
    ok(workflow["on"]["pull_request"]["branches"] == [
        "yumigram", "master", "codex/yumigram-2-full"], "PR triggers unchanged")
    job = workflow["jobs"]["changes"]
    selector = next(step["run"] for step in job["steps"] if step.get("id") == "paths")
    for name, event, ref, target, msg, expected in [
        ("Rust marker", "push", "refs/heads/optimization", "", "R2 [rust-qa-apk]", ("false", "rust-qa-apk")),
        ("apk marker", "push", "refs/heads/optimization", "", "R2 [apk]", ("false", "apk")),
        ("both", "push", "refs/heads/optimization", "", "R2 [apk] [rust-qa-apk]", ("false", "rust-qa-apk")),
        ("unmarked opt", "push", "refs/heads/optimization", "", "R2", None),
        ("master marker", "push", "refs/heads/master", "", "R2 [rust-qa-apk]", ("false", "apk")),
        ("PR marker", "pull_request", "refs/pull/1/merge", "", "R2 [rust-qa-apk]", ("false", "apk")),
        ("manual QA", "workflow_dispatch", "refs/heads/optimization", "rust-qa-apk", "", ("false", "rust-qa-apk")),
        ("manual APK", "workflow_dispatch", "refs/heads/optimization", "apk", "", ("false", "apk")),
        ("manual plugin", "workflow_dispatch", "refs/heads/optimization", "plugin-test", "", ("false", "plugin-test")),
        ("manual SDK", "workflow_dispatch", "refs/heads/optimization", "sdk", "", ("true", "sdk")),
        ("manual beta SDK", "workflow_dispatch", "refs/heads/optimization", "sdk-test", "", ("true", "sdk-test")),
        ("release tag", "push", "refs/tags/v1", "", "[rust-qa-apk]", ("false", "apk")),
    ]:
        with tempfile.NamedTemporaryFile() as output:
            env = dict(os.environ, EVENT=event, REF=ref, TARGET=target, HEAD_MESSAGE=msg,
                       REF_TYPE="tag" if "tags/" in ref else "branch", BASE="", GITHUB_OUTPUT=output.name)
            result = subprocess.run(["bash", "-c", selector], env=env, capture_output=True, text=True)
            if expected is None:
                ok(result.returncode != 0, name)
            else:
                ok(result.returncode == 0, f"{name}: {result.stderr}")
                values = dict(line.split("=", 1) for line in Path(output.name).read_text().splitlines())
                ok((values["sdk_only"], values["target"]) == expected, (name, values))
    for marker in ("[rust-qa-apk]", "[apk]"):
        ok(marker in job["if"], f"job guard {marker}")
        ok(marker in workflow["concurrency"]["group"], f"concurrency guard {marker}")
    ok("github.run_id" in workflow["concurrency"]["group"], "unmarked pushes isolated")
    ok("rust-qa-apk" in workflow["jobs"]["release"]["if"], "QA excluded from release")
    build_steps=workflow["jobs"]["build"]["steps"]
    names=[step.get("name") for step in build_steps]
    qa=next(step for step in build_steps if step.get("name")=="Rebuild and qualify the ARM64 Rust bundle")
    ok(names.index("Build and cache the Android builder image") < names.index(qa["name"]) < names.index("Cache native and Gradle outputs"), "exact NDK image available before rebuild and archive-sensitive cache")
    ok("yumigram-builder" in qa["run"] and "run_rust_qa_in_builder.sh" in qa["run"], "QA uses existing Android builder")
    ok("sdkmanager" not in qa["run"] and "rustup" not in qa["run"], "no host SDK or rustup requirement")


def apk_guard_tests(base):
    ndk = Path(os.environ["ANDROID_NDK_HOME"]).resolve()
    tools = ndk / "toolchains/llvm/prebuilt/linux-x86_64/bin"
    cc, ar, strip = (tools / n for n in ("aarch64-linux-android21-clang", "llvm-ar", "llvm-strip"))
    sdk = base / "sdk"
    buildtools = sdk / "build-tools/36.0.0"
    buildtools.mkdir(parents=True)
    aapt = buildtools / "aapt"
    apksigner = buildtools / "apksigner"
    aapt.write_text("""#!/bin/sh
printf "package: name='me.yumigram.app.web' versionCode='%s' versionName='13.5.0'\\n" "${TEST_CODE:-74949}"
""")
    apksigner.write_text(
        "#!/bin/sh\n"
        f'printf "Verified using v2 scheme (APK Signature Scheme v2): %s\\nVerified using v3 scheme (APK Signature Scheme v3): false\\nSigner #1 certificate SHA-256 digest: %s\\n" "${{TEST_V2:-true}}" "${{TEST_SIGNER:-{SIGNER}}}"\n'
    )
    for exe in (aapt, apksigner):
        exe.chmod(0o755)

    app = base / "app"
    jni = app / "TMessagesProj"
    archive = jni / "jni/prebuild/lib/arm64-v8a/libtgrust.a"
    archive.parent.mkdir(parents=True)
    abi_manifest = jni / "jni/yumi-core/include/yumi_core_exports.txt"
    abi_manifest.parent.mkdir(parents=True)
    jni_manifest = abi_manifest.with_name("yumi_core_jni_exports.txt")
    jni_manifest.write_text("\n".join("fixture.c " + name for name in JNI_NAMES) + "\n")
    config = jni / "build/generated/source/buildConfig/release/BuildConfig.java"
    config.parent.mkdir(parents=True)
    config.write_text("public static final boolean YUMI_CORE_QA_EXPERIMENT = true;\n")
    cmake = jni / ".cxx/RelWithDebInfo/fixture/arm64-v8a/CMakeCache.txt"
    cmake.parent.mkdir(parents=True)
    cmake.write_text("YUMI_CORE_WAVEFORM_EXPERIMENT:BOOL=ON\n")
    native = jni / "build/intermediates/cxx/RelWithDebInfo/fixture/obj/arm64-v8a/libtmessages.49.so"
    native.parent.mkdir(parents=True)
    apk = app / "TMessagesProj_AppStandalone/build/outputs/apk/afat/standalone/Yumigram-arm64-v8a.apk"
    apk.parent.mkdir(parents=True)
    (app / "gradle.properties").write_text("APP_PACKAGE=me.yumigram.app\nAPP_VERSION_CODE=7494\nAPP_VERSION_NAME=13.5.0\n")
    source_receipt = base / "source-receipt.txt"
    output = base / "build-receipt.txt"
    src = base / "probe.c"
    archive_object = base / "probe.o"
    version_script = base / "exports.map"
    version_script.write_text("{ global: Java_*; local: *; };\n")

    def build(names):
        abi_manifest.write_text("\n".join(("v1" if name in KERNEL_NAMES else "extra") + " " + name for name in names) + "\n")
        src.write_text("\n".join(f"int {name}(void) {{ return {i+1}; }}" for i, name in enumerate(names + JNI_NAMES)))
        subprocess.run([cc, "-c", "-fPIC", src, "-o", archive_object], check=True)
        archive.unlink(missing_ok=True)
        subprocess.run([ar, "rcD", archive, archive_object], check=True)
        subprocess.run([cc, "-shared", "-Wl,--build-id=sha1", f"-Wl,--version-script={version_script}",
                        archive_object, "-o", native], check=True)
        with archive.open("rb") as f:
            digest = hashlib.file_digest(f, "sha256").hexdigest()
        source_receipt.write_text("source_commit=" + "a"*40 + "\narchive_sha256=" + digest
                                  + f"\npreserved=654 added={len(names)} removed=0 type_changes=0\n"
                                  + "\n".join(names) + "\n")
        package_so(native)

    def package_so(path, extra=False):
        stripped = base / "stripped.so"
        shutil.copyfile(path, stripped)
        subprocess.run([strip, "--strip-all", stripped], check=True)
        with zipfile.ZipFile(apk, "w") as z:
            z.write(stripped, "lib/arm64-v8a/libtmessages.49.so")
            if extra:
                z.write(stripped, "lib/x86_64/libtmessages.49.so")

    def expect(success, message, match=None, extra_env=None):
        output.unlink(missing_ok=True)
        env = dict(os.environ, ANDROID_HOME=str(sdk), ANDROID_NDK_HOME=str(ndk), ANDROID_BUILD_TOOLS_VERSION="36.0.0")
        if extra_env:
            env.update(extra_env)
        proc = subprocess.run([GUARD, app, output, source_receipt], env=env, text=True, capture_output=True)
        ok((proc.returncode == 0) == success, (message, proc.returncode, proc.stdout, proc.stderr))
        ok(output.exists() == success, message + " receipt")
        if match:
            ok(match in (output.read_text() if success else proc.stderr + proc.stdout), (message, match))

    build(KERNEL_NAMES)
    expect(True, "six actual native implementations + v2", "matched_native_kernel_definitions=6")
    saved = source_receipt.read_text()
    source_receipt.write_text(saved.replace("archive_sha256=", "archive_sha256=0"))
    expect(False, "bad source receipt hash")
    source_receipt.write_text(saved.replace(KERNEL_NAMES[0] + "\n", ""))
    expect(False, "missing mandatory ABI in receipt")
    source_receipt.write_text(saved)
    original_manifest = abi_manifest.read_text()
    abi_manifest.write_text(original_manifest + "future yumi_core_missing_v1\n")
    expect(False, "receipt missing manifest symbol", "exact grouped C ABI")
    abi_manifest.write_text(original_manifest)
    source_receipt.write_text(saved.replace("added=6", "added=0"))
    expect(True, "already-qualified baseline group", "matched_native_kernel_definitions=6")
    source_receipt.write_text(saved)
    jni_manifest.write_text("\n".join("fixture.c " + name for name in JNI_NAMES + ["Java_org_telegram_missing"]) + "\n")
    expect(False, "missing declared JNI entry point", "lacks required JNI")
    jni_manifest.write_text("\n".join("fixture.c " + name for name in JNI_NAMES) + "\n")
    config.write_text("public static final boolean YUMI_CORE_QA_EXPERIMENT = false;\n")
    expect(False, "Java disabled", "BuildConfig")
    config.write_text("public static final boolean YUMI_CORE_QA_EXPERIMENT = true;\n")
    cmake.write_text("YUMI_CORE_WAVEFORM_EXPERIMENT:BOOL=OFF\n")
    expect(False, "CMake disabled", "CMake")
    cmake.write_text("YUMI_CORE_WAVEFORM_EXPERIMENT:BOOL=ON\n")
    old_native = base / "old.so"
    shutil.copyfile(native, old_native)
    build(KERNEL_NAMES + ["yumi_core_optional_test_v1"])
    expect(True, "new receipt ABI supported", "matched_native_kernel_definitions=7")
    package_so(old_native)
    expect(False, "stale packaged ELF identity", "matches the APK")
    package_so(native, extra=True)
    expect(False, "wrong ABI package", "ABI package layout")
    package_so(native)
    expect(False, "wrong signing certificate", "does not match", {"TEST_SIGNER": "0"*64})
    expect(False, "invalid v2", "verify APK v2", {"TEST_V2": "false"})
    expect(False, "wrong version", "Unexpected application", {"TEST_CODE": "74948"})
    duplicate = apk.with_name("duplicate.apk")
    shutil.copyfile(apk, duplicate)
    expect(False, "multiple APKs", "exactly one")
    duplicate.unlink()
    expect(True, "restored valid final fixture", "apk_v3=false")


if __name__ == "__main__":
    route_tests()
    with tempfile.TemporaryDirectory(prefix="yumigram-qa-guard-") as tmp:
        apk_guard_tests(Path(tmp))
    print(f"PASS {checks} routing and native APK gate assertions (synthetic ELF; signing metadata mocked)")
