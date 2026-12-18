import io
import unittest
from contextlib import redirect_stdout
from zipfile import ZipFile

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


if __name__ == "__main__":
    unittest.main()
