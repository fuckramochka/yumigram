#!/usr/bin/env python3
"""Offline tests for exact-build standalone APK artifact acceptance."""
from hashlib import sha256
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from verify_standalone_artifact import APK, CI_PREFIX, verify


class ArtifactTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.relative = "afat/standalone/" + APK
        self.apk = self.root / self.relative
        self.apk.parent.mkdir(parents=True)
        self.apk.write_bytes(b"fixture build bytes")
        self.sidecar = self.apk.with_suffix(".apk.sha256")
        self.record = f"{sha256(self.apk.read_bytes()).hexdigest()}  {CI_PREFIX}{self.relative}\n"
        self.sidecar.write_text(self.record)

    def test_exact_ci_pair(self):
        self.assertEqual(verify(self.root), self.apk)

    def test_tampered_apk(self):
        self.apk.write_bytes(b"different bytes")
        with self.assertRaisesRegex(ValueError, "SHA-256 mismatch"):
            verify(self.root)

    def test_wrong_or_extra_apk(self):
        (self.root / "another.apk").touch()
        with self.assertRaisesRegex(ValueError, "exactly one"):
            verify(self.root)

    def test_arbitrary_sidecar_path(self):
        self.sidecar.write_text(self.record.replace(CI_PREFIX + self.relative, "/elsewhere.apk"))
        with self.assertRaisesRegex(ValueError, "invalid CI sidecar"):
            verify(self.root)

    def test_symlink(self):
        self.sidecar.unlink()
        self.sidecar.symlink_to(self.apk)
        with self.assertRaisesRegex(ValueError, "symbolic link"):
            verify(self.root)


if __name__ == "__main__":
    unittest.main()
