#!/usr/bin/env python3
import binascii, io, os, struct, subprocess, tempfile, unittest, zlib
from pathlib import Path
from capture import app_crash_headers, inspect_png, summarize_ui

ROOT = Path(__file__).resolve().parent
PKG = "me.yumigram.app.web"


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", binascii.crc32(kind + data) & 0xffffffff)


class AndroidSmokeTests(unittest.TestCase):
    def test_screenshot_is_not_an_empty_file_or_truncated_adb_frame(self):
        data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 48, 32, 8, 0, 0, 0, 0))
        data += chunk(b"IDAT", zlib.compress(bytes(32 * 49))) + chunk(b"IEND", b"")
        self.assertEqual((48, 32), inspect_png(data))
        for corrupt in (b"", data[:-4], data.replace(b"IHDR", b"AHDR"), data + b"extra"):
            with self.assertRaises(ValueError):
                inspect_png(corrupt)

    def test_only_the_test_package_crash_type_is_collected(self):
        log = "E/Runtime: Process: other.app, PID: 2\nRuntimeException: SECRET\n" \
              "E/Runtime: Process: me.yumigram.app.web, PID: 3\nE/Runtime: java.lang.IllegalStateException: PRIVATE DETAILS\n"
        self.assertEqual([PKG + ": java.lang.IllegalStateException"], app_crash_headers(log, PKG))
        self.assertEqual([], app_crash_headers(">>> other.app <<<", PKG))
        self.assertEqual([PKG + ": native process crash"], app_crash_headers(">>> " + PKG + " <<<", PKG))

    def test_only_real_app_nodes_count_not_system_splash(self):
        valid = b'<hierarchy><node package="me.yumigram.app.web" clickable="true" text="PRIVATE" /></hierarchy>'
        self.assertEqual((1, 1), summarize_ui(valid, PKG))
        for bad in (valid.replace(PKG.encode(), b"android"), valid.replace(b"true", b"false"),
                    b'<!DOCTYPE x><hierarchy/>'):
            with self.assertRaises(ValueError):
                summarize_ui(bad, PKG)

    def test_disabled_invisible_or_focusable_only_placeholder_is_not_an_interactive_launch(self):
        def frame(attributes):
            return f'<hierarchy><node package="{PKG}" {attributes}/></hierarchy>'.encode()
        for spec in ('class="android.widget.FrameLayout" focusable="true"',
                     'clickable="true" enabled="false"', 'clickable="true" visible-to-user="false"',
                     'clickable="true" bounds="[10,10][10,50]"',
                     'class="android.widget.Button" clickable="false" focusable="false"'):
            with self.subTest(spec=spec), self.assertRaises(ValueError):
                summarize_ui(frame(spec), PKG)
        self.assertEqual((1, 1), summarize_ui(frame('class="android.widget.EditText" focusable="true" bounds="[2,2][44,44]"'), PKG))
        self.assertEqual((1, 1), summarize_ui(frame('scrollable="true"'), PKG))

    def test_non_emulator_and_missing_disposable_opt_in_never_call_adb(self):
        with tempfile.TemporaryDirectory() as d:
            for serial, opted_in, reason in (("physical-device", "1", "non-emulator"), ("emulator-9998", "0", "explicitly confirmed")):
                result = subprocess.run(["bash", str(ROOT / "run.sh"), serial, "/unused.apk", d + "/result"],
                                        env={**os.environ, "YUMIGRAM_DISPOSABLE_EMULATOR": opted_in, "ADB": "/never-run-this"},
                                        text=True, capture_output=True)
                self.assertNotEqual(0, result.returncode)
                self.assertIn(reason, result.stderr)
                self.assertFalse(Path(d, "result").exists())


if __name__ == "__main__":
    unittest.main()
