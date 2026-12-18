import io
import unittest
from contextlib import redirect_stdout
from zipfile import ZipFile, ZipInfo

from check_picker_pair_abis import ABI_ELF, verify


def apk(abi=None, actual=None):
    buffer = io.BytesIO()
    with ZipFile(buffer, "w") as archive:
        archive.writestr("classes.dex", b"fixture")
        if abi:
            cls, machine = ABI_ELF[actual or abi]
            header = b"\x7fELF" + bytes([cls, 1, 1]) + bytes(9) + b"\x03\x00" + machine.to_bytes(2, "little")
            archive.writestr(f"lib/{abi}/libfixture.so", header)
    buffer.seek(0)
    return buffer


class VerifyPickerPair(unittest.TestCase):
    def check(self, target, runner, guest):
        with redirect_stdout(io.StringIO()):
            return verify(target, runner, guest)

    def test_abi_neutral_runner_on_arm_bridge(self):
        self.assertEqual(self.check(apk("arm64-v8a"), apk(), {"arm64-v8a", "x86_64"})[1], {})

    def test_supported_runner_native_payload_reported(self):
        self.assertIn("arm64-v8a", self.check(apk("arm64-v8a"), apk("arm64-v8a"), {"arm64-v8a", "x86_64"})[1])

    def test_mismatched_runner(self):
        with self.assertRaisesRegex(ValueError, "no matching guest ABI"):
            self.check(apk("arm64-v8a"), apk("armeabi-v7a"), {"arm64-v8a", "x86_64"})

    def test_individually_installable_but_disjoint_runtime(self):
        with self.assertRaisesRegex(ValueError, "no common native ABI"):
            self.check(apk("arm64-v8a"), apk("x86_64"), {"arm64-v8a", "x86_64"})

    def test_wrong_elf(self):
        with self.assertRaisesRegex(ValueError, "ELF architecture disagrees"):
            self.check(apk("arm64-v8a"), apk("arm64-v8a", "x86_64"), {"arm64-v8a", "x86_64"})

    def test_target_contract_is_independent(self):
        with self.assertRaisesRegex(ValueError, "target must"):
            self.check(apk(), apk("arm64-v8a"), {"arm64-v8a"})

    def test_non_library_remains_rejected_with_safe_role_diagnostic(self):
        for role in ("target", "runner"):
            for name in ("lib/arm64-v8a/debug-helper", "lib/arm64-v8a/bad\n\x1b::%" + "z" * 180):
                with self.subTest(role=role, name=name):
                    target, runner = apk("arm64-v8a"), apk()
                    with ZipFile(target if role == "target" else runner, "a") as archive:
                        entry = ZipInfo(name)
                        entry.create_system = 3
                        entry.external_attr = 0o100755 << 16
                        archive.writestr(entry, b"do-not-print-this")
                    with self.assertRaisesRegex(ValueError, f"unexpected non-library.*role={role}") as error:
                        self.check(target, runner, {"arm64-v8a"})
                    message = str(error.exception)
                    self.assertIn(ascii(name[:160]).replace(":", "\\x3a").replace("%", "\\x25"), message)
                    self.assertIn("unix_mode=0o100755", message)
                    self.assertIn("size=17", message)
                    self.assertNotIn("do-not-print-this", message)
                    self.assertTrue(message.isascii() and message.isprintable())


if __name__ == "__main__":
    unittest.main()
