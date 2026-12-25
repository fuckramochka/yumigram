"""Host regression tests. Fixture ZIPs are not signed APKs and never installed."""
from __future__ import annotations

import hashlib
import random
import struct
import tempfile
import unittest
import zipfile
from pathlib import Path

import yumpatch as yp


def sha(data: bytes) -> bytes:
    return hashlib.sha256(data).digest()


def apk(path: Path, members: list[tuple[str, bytes]]) -> None:
    with zipfile.ZipFile(path, "w") as archive:
        for name, data in members:
            info = zipfile.ZipInfo(name, (2024, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            archive.writestr(info, data)


def raw_patch(base: bytes, target: bytes, ops: list[bytes], **overrides) -> bytes:
    fields = dict(
        base_size=len(base), target_size=len(target),
        base_sha256=sha(base), target_sha256=sha(target), op_count=len(ops)
    )
    fields.update(overrides)
    return yp.Header(**fields).encode() + b"".join(ops)


def copy(offset: int, length: int) -> bytes:
    return b"\0" + struct.pack(">QI", offset, length)


def add(data: bytes) -> bytes:
    return b"\1" + struct.pack(">I", len(data)) + data


class TestYumPatch(unittest.TestCase):
    def setUp(self) -> None:
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.base = self.root / "base.apk"
        self.target = self.root / "target.apk"
        self.patch = self.root / "update.yumpatch"

    def raw(self, data: bytes) -> None:
        self.patch.write_bytes(data)

    def invalid(self, data: bytes) -> None:
        self.raw(data)
        with self.assertRaises(yp.PatchError):
            yp.verify_patch(self.base, self.patch)

    def test_format_golden(self):
        base, target = b"abcdef", b"abcXYZdef"
        patch = raw_patch(base, target, [copy(0, 3), add(b"XYZ"), copy(3, 3)])
        self.assertEqual(len(patch), 130)
        self.assertEqual(patch[:28], bytes.fromhex(
            "59554d5041543031" "00000001" "0000000000000006" "0000000000000009"
        ))
        self.assertEqual(patch[28:60], sha(base))
        self.assertEqual(patch[60:92], sha(target))
        self.assertEqual(patch[92:96], b"\0\0\0\3")
        self.assertEqual(patch[96:], bytes.fromhex(
            "00" "0000000000000000" "00000003"
            "01" "00000003" "58595a"
            "00" "0000000000000003" "00000003"
        ))
        self.base.write_bytes(base)
        self.raw(patch)
        self.target.write_bytes(target)
        self.assertEqual(yp.verify_patch(self.base, self.patch, self.target).target_sha256, sha(target))

    def test_deterministic_zip_shift_and_exact_reconstruction(self):
        rng = random.Random(702)
        large = rng.randbytes(400_000)
        common = rng.randbytes(200_000)
        apk(self.base, [
            ("AndroidManifest.xml", b"manifest old"),
            ("classes.dex", b"old" + common),
            ("assets/unchanged.bin", large),
        ])
        apk(self.target, [
            ("AndroidManifest.xml", b"manifest new, shifted"),
            ("assets/inserted.bin", b"new asset" * 120),
            ("assets/unchanged.bin", large),
            ("classes.dex", b"new" + common),
        ])
        header = yp.create_patch(self.base, self.target, self.patch)
        self.assertEqual(header.base_sha256, sha(self.base.read_bytes()))
        self.assertEqual(header.target_sha256, sha(self.target.read_bytes()))
        self.assertLess(self.patch.stat().st_size, self.target.stat().st_size // 2)
        again = self.root / "again.yumpatch"
        yp.create_patch(self.base, self.target, again)
        self.assertEqual(self.patch.read_bytes(), again.read_bytes())
        reconstructed = self.root / "reconstructed.apk"
        yp.reconstruct(self.base, self.patch, reconstructed)
        self.assertEqual(reconstructed.read_bytes(), self.target.read_bytes())

    def test_identical_files_copied_in_bounded_operations(self):
        apk(self.base, [
            ("AndroidManifest.xml", b"manifest"),
            ("assets/large.bin", random.Random(42).randbytes(yp.MAX_OP_LENGTH + 100_000)),
        ])
        self.target.write_bytes(self.base.read_bytes())
        header = yp.create_patch(self.base, self.target, self.patch)
        self.assertEqual(header.op_count, 2)
        self.assertEqual(self.patch.stat().st_size, yp.HEADER.size + 2 * 13)
        yp.verify_patch(self.base, self.patch, self.target)

    def test_corrupt_or_wrong_base_and_target_rejected(self):
        self.base.write_bytes(b"abcdef")
        self.target.write_bytes(b"abcXYZdef")
        self.raw(raw_patch(b"abcdef", b"abcXYZdef", [copy(0, 3), add(b"XYZ"), copy(3, 3)]))
        yp.verify_patch(self.base, self.patch, self.target)
        self.base.write_bytes(b"abcdeg")
        with self.assertRaisesRegex(yp.PatchError, "base APK"):
            yp.verify_patch(self.base, self.patch)
        self.base.write_bytes(b"abcdef")
        self.target.write_bytes(b"abcZYXdef")
        with self.assertRaisesRegex(yp.PatchError, "provided target"):
            yp.verify_patch(self.base, self.patch, self.target)

    def test_invalid_headers(self):
        base, target = b"abcdef", b"abc"
        self.base.write_bytes(base)
        valid = raw_patch(base, target, [copy(0, 3)])
        for malformed in [
            b"WRONG!!!" + valid[8:],
            valid[:8] + struct.pack(">I", 2) + valid[12:],
            raw_patch(base, target, [copy(0, 3)], target_size=0),
            raw_patch(base, target, [copy(0, 3)], base_size=yp.MAX_APK_SIZE + 1),
            raw_patch(base, target, [copy(0, 3)], target_size=2**64 - 1),
            raw_patch(base, target, [copy(0, 3)], op_count=0),
            raw_patch(base, target, [copy(0, 3)], op_count=yp.MAX_OPS + 1),
            raw_patch(base, target, [copy(0, 3)], op_count=4),
            valid[: yp.HEADER.size - 1],
        ]:
            self.invalid(malformed)

    def test_bounds_zero_unknown_and_partial_payload(self):
        base = b"abcdef"
        self.base.write_bytes(base)
        for bad in [
            [copy(5, 3)], [copy(2**64 - 1, 1)], [copy(0, 0)],
            [copy(0, yp.MAX_OP_LENGTH + 1)], [copy(0, 4)],
            [b"\x02"], [b"\x01" + struct.pack(">I", 0)],
            [b"\x01" + struct.pack(">I", yp.MAX_OP_LENGTH + 1)],
            [b"\x01" + struct.pack(">I", 3) + b"ab"],
            [b"\x00" + struct.pack(">Q", 0)],
        ]:
            self.invalid(raw_patch(base, b"abc", bad))

    def test_target_hash_exact_total_and_eof(self):
        base = b"abcdef"
        self.base.write_bytes(base)
        valid = raw_patch(base, b"abc", [copy(0, 3)])
        for bad in [
            raw_patch(base, b"abc", [copy(1, 3)]),
            raw_patch(base, b"abc", [copy(0, 2)]),
            raw_patch(base, b"abc", [copy(0, 2), copy(2, 2)]),
            valid + b"\x00",
            valid[:-1],
            raw_patch(base, b"abc", [copy(0, 3)], target_sha256=b"\0" * 32),
        ]:
            self.invalid(bad)

    def test_creation_rejects_malformed_zip_without_writing_output(self):
        apk(self.base, [("AndroidManifest.xml", b"manifest")])
        for content in [
            b"garbage",
            self.base.read_bytes()[:-3],
        ]:
            self.target.write_bytes(content)
            with self.assertRaises((yp.PatchError, zipfile.BadZipFile)):
                yp.create_patch(self.base, self.target, self.patch)
            self.assertFalse(self.patch.exists())
        apk(self.target, [("assets/file", b"no APK manifest")])
        with self.assertRaises(yp.PatchError):
            yp.create_patch(self.base, self.target, self.patch)
        self.assertFalse(self.patch.exists())

    def test_no_existing_output_replacement_and_no_partial_failure(self):
        apk(self.base, [("AndroidManifest.xml", b"manifest")])
        apk(self.target, [("AndroidManifest.xml", b"target manifest")])
        self.patch.write_bytes(b"keep")
        with self.assertRaises(yp.PatchError):
            yp.create_patch(self.base, self.target, self.patch)
        self.assertEqual(self.patch.read_bytes(), b"keep")
        self.patch.unlink()
        yp.create_patch(self.base, self.target, self.patch)
        damaged = self.patch.read_bytes()[:-1]
        self.patch.write_bytes(damaged)
        output = self.root / "output.apk"
        with self.assertRaises(yp.PatchError):
            yp.reconstruct(self.base, self.patch, output)
        self.assertFalse(output.exists())
        self.assertEqual(list(self.root.glob(".yumpatch-*")), [])


if __name__ == "__main__":
    unittest.main()
