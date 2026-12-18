"""Execute the shell entry point with synthetic SDK/ADB, never real ADB or an APK."""
import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest

TOOLS = Path(__file__).resolve().parent


class Preflight(unittest.TestCase):
    def fixture(self, work):
        def put(relative, text, mode=0o700):
            dest = work / relative
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_text(textwrap.dedent(text))
            dest.chmod(mode)
            return dest

        # Use a file for the KVM access check and ephemeral test port probes.
        # Behavioral assertions execute all unchanged startup/exit/signing gates.
        source = (TOOLS / "run_standalone_ci.sh").read_text()
        self.assertIn("/dev/kvm", source)
        source = source.replace("/dev/kvm", str(put("kvm", "")))
        source = source.replace('("127.0.0.1", 5554)', '("127.0.0.1", 0)')
        source = source.replace('("127.0.0.1", 5555)', '("127.0.0.1", 0)')
        main = put("Tools/android-smoke/run_standalone_ci.sh", source)
        put("Tools/android-smoke/standalone_offline.sh", (TOOLS / "standalone_offline.sh").read_text())
        put("Tools/android-smoke/private_adb.sh", "private_adb_start() { /bin/sleep 45 & adb_pid=$!; }\n")
        for path in ("run.sh", "verify_standalone_artifact.py"):
            put("Tools/android-smoke/" + path,
                ("#!/bin/bash\necho forbidden >>\"$QA_CALLED\"\nexit 99\n" if path.endswith(".sh") else
                 "import os\nopen(os.environ['QA_CALLED'],'a').write('forbidden')\nraise SystemExit(99)\n"))
        for path in ("aapt2", "apksigner"):
            put("sdk/build-tools/36.0.0/" + path,
                '#!/bin/bash\necho forbidden >>"$QA_CALLED"\nexit 99\n')
        put("bin/sleep", "#!/bin/bash\nexit 0\n")
        put("sdk/emulator/emulator", """\
            #!/bin/bash
            [[ $1 != -accel-check ]] || exit 0
            exec /bin/sleep 45
            """)
        put("sdk/cmdline-tools/latest/bin/avdmanager", """\
            #!/bin/bash
            while [[ $# != 0 ]]; do
                if [[ $1 == --name ]]; then printf '%s' "$2" >"$QA_AVD"; exit 0; fi
                shift
            done
            exit 2
            """)
        put("sdk/platform-tools/adb", """\
            #!/bin/bash
            shift 6
            case "$*" in
              'emu avd name') cat "$QA_AVD" ;;
              'shell getprop sys.boot_completed') echo 1 ;;
              'shell getprop ro.product.cpu.abi') echo x86_64 ;;
              'shell getprop ro.product.cpu.abilist') echo 'x86_64,arm64-v8a' ;;
              'shell getprop ro.build.version.sdk') echo 30 ;;
              'shell getprop ro.dalvik.vm.native.bridge') echo libndk_translation.so ;;
              'shell test -r /system/lib64/libndk_translation.so') ;;
              'shell cmd connectivity airplane-mode enable'|'shell svc wifi disable'|'shell svc data disable') ;;
              'shell settings get global airplane_mode_on') echo 1 ;;
              'shell settings get global wifi_on'|'shell settings get global mobile_data') echo 0 ;;
              'shell ip -4 route show table all')
                if [[ $QA_MODE == route ]]; then echo 'default via 192.0.2.43 dev private-interface table 9817'; fi ;;
              'shell ip -6 route show table all') ;;
              'shell ip -4 route get 10.0.2.2'|'shell ip -4 route get 1.1.1.1'|'shell ip -6 route get 2606:4700:4700::1111')
                echo 'RTNETLINK answers: Network is unreachable' >&2; exit 2 ;;
              *) echo forbidden >>"$QA_CALLED"; exit 99 ;;
            esac
            """)
        env = dict(os.environ, PATH=f"{work}/bin:{os.environ['PATH']}", ANDROID_HOME=str(work / "sdk"),
                   GITHUB_ACTIONS="true", GITHUB_REF="refs/heads/master", RUNNER_OS="Linux", RUNNER_TEMP=str(work),
                   GITHUB_WORKFLOW="Android interface smoke (opt-in)", GITHUB_STEP_SUMMARY=str(work / "summary"),
                   QA_AVD=str(work / "avd"), QA_MODE="offline", QA_CALLED=str(work / "forbidden"))
        return main, env

    def run_probe(self, **overrides):
        with tempfile.TemporaryDirectory() as scratch:
            work = Path(scratch)
            main, env = self.fixture(work)
            p = subprocess.run(["bash", str(main), "--isolation-only"], env=env | overrides,
                               capture_output=True, text=True, timeout=20)
            self.assertFalse((work / "forbidden").exists(), "Probe called APK/signing/unsupported operation")
            summary = work / "summary"
            return p, summary.read_text() if summary.exists() else ""

    def test_workflow_probes_guest_before_fetching_native_dependencies(self):
        workflow = (TOOLS.parents[1] / ".github/workflows/picker-android-smoke.yml").read_text()
        probe_checkout = workflow.index("name: Checkout only the exact preflight sources")
        kvm = workflow.index("name: Require Linux KVM")
        early_space = workflow.index("name: Check free workspace before provisioning the emulator")
        preflight = workflow.index("name: Check disposable guest isolation before native APK assembly")
        native_checkout = workflow.index("name: Checkout exact build sources and recursive pinned submodules")
        pins = workflow.index("picker_check_sources checkout")
        build = workflow.index("name: Build local Android SDK/NDK container")
        self.assertEqual(sorted((probe_checkout, kvm, early_space, preflight, native_checkout, pins, build)),
                         [probe_checkout, kvm, early_space, preflight, native_checkout, pins, build])
        self.assertNotIn("submodules:", workflow[probe_checkout:kvm])
        self.assertNotIn("continue-on-error", workflow[preflight:native_checkout])
        for checkout in (workflow[probe_checkout:kvm], workflow[native_checkout:pins]):
            self.assertIn("ref: ${{ github.sha }}", checkout)
            self.assertIn("persist-credentials: false", checkout)
        self.assertIn("submodules: recursive", workflow[native_checkout:pins])

    def test_offline_no_apk(self):
        p, log = self.run_probe()
        self.assertEqual(p.returncode, 0, p.stderr)
        self.assertIn("PASS (guest identity, ARM bridge, radio flags and routes; no APK)", log)

    def test_route_unknown_stays_blocked_without_leaking_raw_data(self):
        p, log = self.run_probe(QA_MODE="route")
        self.assertEqual(p.returncode, 1, p.stderr)
        self.assertIn("IPv4=1/other; IPv6=0; eth0-down=no", log)
        for sensitive in ("192.0.2.43", "private-interface", "9817"):
            self.assertNotIn(sensitive, p.stdout + p.stderr + log)

    def test_normal_mode_rejects_signer_mismatch_before_boot(self):
        with tempfile.TemporaryDirectory() as scratch:
            work = Path(scratch)
            main, env = self.fixture(work)
            (work / "Tools/android-smoke/verify_standalone_artifact.py").write_text(
                'print("fixture.apk")\n')
            (work / "Tools/android-smoke/standalone-public-signer.sha256").write_text("1" * 64 + "\n")
            (work / "sdk/build-tools/36.0.0/apksigner").write_text(
                "#!/bin/bash\necho 'Signer #1 certificate SHA-256 digest: " + "0" * 64 + "'\n")
            p = subprocess.run(["bash", str(main), "fixture-artifact-dir"], env=env | {
                "GITHUB_WORKFLOW": "Standalone Android smoke (opt-in)"}, capture_output=True,
                text=True, timeout=20)
            self.assertEqual(p.returncode, 1, p.stderr)
            self.assertIn("Unexpected APK signer.", p.stderr)
            self.assertFalse((work / "avd").exists())

    def test_wrong_workflow_or_ref_never_boots(self):
        for env in ({"GITHUB_WORKFLOW": "Build Yumigram"}, {"GITHUB_REF": "refs/heads/not-master"}):
            with self.subTest(env=env):
                p, log = self.run_probe(**env)
                self.assertEqual(p.returncode, 2, p.stderr)
                self.assertEqual(log, "")

if __name__ == "__main__":
    unittest.main()
