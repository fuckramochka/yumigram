#!/usr/bin/env python3
"""Offline CLI fixtures; the fake local transport does not run Android."""
import binascii
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import unittest
import zlib

TOOL = Path(__file__).resolve().with_name("collect_picker_renders.sh")
PKG = "me.yumigram.app.web.pickerqa"
FIXTURE_ADB = """#!/usr/bin/env python3
import os, sys
from pathlib import Path
args = sys.argv[1:]
if args[:6] != ["-H","127.0.0.1","-P","5088","-s","emulator-5558"]: sys.exit(9)
args = args[6:]
if args == ["get-state"]: print("device")
elif args == ["shell","getprop","ro.kernel.qemu"]: print("1")
elif args == ["emu","avd","name"]: print(os.environ.get("AVD_FIXTURE","pickerqa_Fixture88") + "\\nOK")
elif len(args) == 5 and args[:4] == ["exec-out","run-as","me.yumigram.app.web.pickerqa","cat"]:
    width, style = args[4].removeprefix("files/picker-renders/").removesuffix(".png").split("-")
    assert args[4] == "files/picker-renders/" + width + "-" + style + ".png"
    assert width in ("320","412") and style in ("MD3_PIXEL","LIQUID_GLASS_IOS","YUMI","STANDARD_TELEGRAM")
    if args[4] == os.environ.get("CORRUPT"): print("bad")
    else: sys.stdout.buffer.write(Path(os.environ["FIXTURE_PNG"]).read_bytes())
else: sys.exit(9)
"""


def png():
    def chunk(typ, body):
        return struct.pack(">I", len(body)) + typ + body + struct.pack(">I", binascii.crc32(typ + body) & 0xffffffff)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 40, 32, 8, 0, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(bytes(41*32))) + chunk(b"IEND", b"")


class RenderCollectorTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.adb = self.root / "fixture-adb"
        self.adb.write_text(FIXTURE_ADB)
        self.adb.chmod(0o700)
        self.png = self.root / "fixture.png"
        self.png.write_bytes(png())
        self.out = self.root / "result"

    def call(self, package=PKG, serial="emulator-5558", **environment):
        env = {**os.environ, "ADB":str(self.adb), "FIXTURE_PNG":str(self.png),
               "ADB_SERVER_SOCKET":"", "ANDROID_ADB_SERVER_ADDRESS":"", **environment}
        return subprocess.run(["bash",str(TOOL),"--loopback-guest","5088",serial,package,str(self.out)],
                              env=env, capture_output=True, text=True)

    def test_only_8_synthetic_renders_can_be_exported_and_not_overwritten(self):
        result = self.call()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(len(list(self.out.glob("*.png"))), 8)
        self.assertEqual(len((self.out/"SHA256SUMS").read_text().splitlines()), 8)
        self.assertTrue(all(p.stat().st_mode & 0o077 == 0 for p in self.out.iterdir()))
        self.assertNotEqual(0, self.call().returncode)

    def test_device_normal_package_other_avd_remote_server_and_bad_png_never_leave_a_result(self):
        for options in ({"package":"me.yumigram.app.web"}, {"serial":"physical"},
                        {"AVD_FIXTURE":"user_avd"}, {"ADB_SERVER_SOCKET":"tcp:remote:5555"},
                        {"CORRUPT":"files/picker-renders/412-YUMI.png"}):
            with self.subTest(options=options):
                self.assertNotEqual(0, self.call(**options).returncode)
                self.assertFalse(self.out.exists())
                self.assertFalse(list(self.root.glob(".yumi-picker-renders.*")))


if __name__ == "__main__":
    unittest.main()
