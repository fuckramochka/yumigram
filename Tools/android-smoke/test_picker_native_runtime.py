from pathlib import Path
import tempfile
import unittest
import warnings
from zipfile import ZipFile

from check_picker_native_runtime import EXPECTED, verify_runtime


class RuntimeTest(unittest.TestCase):
    elf = b"\x7fELF\x02\x01\x01" + bytes(9) + b"\x03\x00\xb7\x00"

    def verify(self, entries):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "test.apk"
            with ZipFile(path, "w") as archive, warnings.catch_warnings():
                warnings.filterwarnings("ignore", "Duplicate name:", UserWarning)
                for name, data in entries:
                    archive.writestr(name, data)
            verify_runtime(path)

    def test_accept_single_arm64_runtime(self):
        self.verify([(EXPECTED, self.elf)])

    def test_reject_missing_duplicate_and_other_abi(self):
        for names in ([], [EXPECTED, EXPECTED], [EXPECTED.replace("arm64-v8a", "x86_64")]):
            with self.subTest(names=names), self.assertRaisesRegex(ValueError, "exactly one"):
                self.verify([(name, self.elf) for name in names])

    def test_reject_false_arm64_header(self):
        with self.assertRaisesRegex(ValueError, "not an AArch64"):
            self.verify([(EXPECTED, self.elf[:-2] + b"\x3e\x00")])


if __name__ == "__main__":
    unittest.main()
