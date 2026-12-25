#!/usr/bin/env python3
"""Deterministic binary deltas between existing signed APK files.

YUMPAT01 is not a signature, a code loader or an APK signer. These tools
never execute an APK. Android must still validate the entire reconstructed
APK as an ordinary application update.
"""
from __future__ import annotations

import argparse
import hashlib
import os
import stat
import struct
import sys
import tempfile
import zipfile
from dataclasses import dataclass
from pathlib import Path
from typing import BinaryIO, Iterator

MAGIC = b"YUMPAT01"
VERSION = 1
HEADER = struct.Struct(">8sIQQ32s32sI")
COPY_FIELDS = struct.Struct(">QI")
ADD_FIELDS = struct.Struct(">I")
MAX_APK_SIZE = 512 * 1024 * 1024
MAX_OP_LENGTH = 4 * 1024 * 1024
MAX_OPS = 1_000_000
IO_CHUNK = 1024 * 1024
BLOCK = 16 * 1024
MAX_CENTRAL_DIR = 16 * 1024 * 1024
COPY = 0
ADD = 1


class PatchError(ValueError):
    """Input is malformed, inconsistent, or outside format limits."""


@dataclass(frozen=True)
class Header:
    base_size: int
    target_size: int
    base_sha256: bytes
    target_sha256: bytes
    op_count: int

    def encode(self) -> bytes:
        return HEADER.pack(
            MAGIC, VERSION, self.base_size, self.target_size,
            self.base_sha256, self.target_sha256, self.op_count,
        )


@dataclass(frozen=True)
class Span:
    header: int
    data: int
    end: int


@dataclass(frozen=True)
class Op:
    code: int
    offset: int  # COPY from base; ADD from the target during generation.
    length: int


def regular_size(stream: BinaryIO, limit: int) -> int:
    info = os.fstat(stream.fileno())
    if not stat.S_ISREG(info.st_mode):
        raise PatchError("input must be a regular file")
    if not 0 < info.st_size <= limit:
        raise PatchError("input size is outside format limits")
    return info.st_size


def exact(stream: BinaryIO, length: int) -> bytes:
    data = stream.read(length)
    if len(data) != length:
        raise PatchError("truncated data")
    return data


def seek_exact(stream: BinaryIO, offset: int, length: int) -> bytes:
    stream.seek(offset)
    return exact(stream, length)


def chunks(stream: BinaryIO, start: int, length: int) -> Iterator[bytes]:
    stream.seek(start)
    while length:
        data = exact(stream, min(length, IO_CHUNK))
        length -= len(data)
        yield data


def digest(stream: BinaryIO, size: int) -> bytes:
    sha = hashlib.sha256()
    for data in chunks(stream, 0, size):
        sha.update(data)
    if stream.read(1):
        raise PatchError("file size changed while reading")
    return sha.digest()


def decode_header(stream: BinaryIO) -> Header:
    magic, version, bs, ts, bh, th, count = HEADER.unpack(exact(stream, HEADER.size))
    if magic != MAGIC or version != VERSION:
        raise PatchError("unsupported YUMPATCH format")
    if not 0 < bs <= MAX_APK_SIZE or not 0 < ts <= MAX_APK_SIZE:
        raise PatchError("invalid APK sizes")
    if not 0 < count <= MAX_OPS or count > ts:
        raise PatchError("invalid operation count")
    return Header(bs, ts, bh, th, count)


def patch_size_limit(header: Header) -> int:
    # Every operation emits >=1 byte. The longest descriptor is COPY (13
    # bytes); even counting that plus every output byte is a safe upper bound.
    return HEADER.size + header.target_size + header.op_count * 13


def read_zip_spans(apk: BinaryIO, size: int) -> dict[str, Span]:
    """Bound zipfile's central-directory allocation before opening it.

    No member is decompressed, extracted, executed, or treated as trusted.
    Signed APKs can have an APK Signing Block before the central directory.
    These bounds accommodate it without rewriting any bytes.
    """
    tail_size = min(size, 22 + 65535)
    tail_start = size - tail_size
    tail = seek_exact(apk, tail_start, tail_size)
    # Match zipfile's final-signature rule exactly. Decline ambiguous
    # comments rather than letting zipfile resolve different bounds.
    pos = tail.rfind(b"PK\x05\x06")
    if pos < 0 or pos + 22 > len(tail):
        raise PatchError("not an APK-like ZIP (missing valid end record)")
    fields = struct.unpack_from("<4sHHHHIIH", tail, pos)
    if pos + 22 + fields[-1] != len(tail):
        raise PatchError("ambiguous ZIP end record")
    eocd_offset = tail_start + pos
    (_, disk, central_disk, disk_count, count, central_size, central_offset, _) = fields
    if (
        disk or central_disk or disk_count != count
        or not 0 < count < 65535
        or not 0 < central_size <= MAX_CENTRAL_DIR
        or central_offset + central_size != eocd_offset
    ):
        raise PatchError("unsupported or invalid ZIP central directory")
    # Python will otherwise honor a ZIP64 locator even when the classic
    # fields are not sentinel values, bypassing our earlier allocation cap.
    if eocd_offset >= 20 and seek_exact(apk, eocd_offset - 20, 4) == b"PK\x06\x07":
        raise PatchError("ZIP64 is not supported")

    # zipfile trusts the EOCD when locating its input; limit the total buffer
    # above, and verify that it resolved the same central directory below.
    apk.seek(0)
    spans: dict[str, Span] = {}
    with zipfile.ZipFile(apk, "r") as archive:
        infos = archive.infolist()
        if len(infos) != count or archive.start_dir != central_offset:
            raise PatchError("inconsistent ZIP directory")
        for info in infos:
            name = info.filename
            begin = info.header_offset
            if (
                not name or name in spans or info.flag_bits & 1
                or begin < 0 or begin + 30 > central_offset
                or info.compress_size < 0
            ):
                raise PatchError("invalid/duplicate/encrypted ZIP entry")
            local = seek_exact(apk, begin, 30)
            if local[:4] != b"PK\x03\x04":
                raise PatchError("invalid ZIP local header")
            filename_length, extra_length = struct.unpack_from("<HH", local, 26)
            data = begin + 30 + filename_length + extra_length
            end = data + info.compress_size
            if data > central_offset or end > central_offset:
                raise PatchError("ZIP member outside local-data region")
            # Confirm local and central filenames agree without reading body.
            name_bytes = seek_exact(apk, begin + 30, filename_length)
            if name != name_bytes.decode("utf-8" if info.flag_bits & 0x800 else "cp437"):
                raise PatchError("ZIP entry filename mismatch")
            if info.compress_type != struct.unpack_from("<H", local, 8)[0]:
                raise PatchError("ZIP entry compression mismatch")
            spans[name] = Span(begin, data, end)
    if "AndroidManifest.xml" not in spans:
        raise PatchError("not an APK-like ZIP (AndroidManifest.xml missing)")
    previous_end = 0
    for span in sorted(spans.values(), key=lambda item: item.header):
        if span.header < previous_end:
            raise PatchError("overlapping ZIP members")
        previous_end = span.end
    return spans


def same_bytes(base: BinaryIO, bo: int, target: BinaryIO, to: int, length: int) -> bool:
    while length:
        n = min(length, IO_CHUNK)
        if seek_exact(base, bo, n) != seek_exact(target, to, n):
            return False
        bo += n
        to += n
        length -= n
    return True


def zip_anchors(
    base: BinaryIO, target: BinaryIO,
    base_spans: dict[str, Span], target_spans: dict[str, Span],
) -> list[tuple[int, int, int]]:
    """A matched range is (target offset, base offset, length)."""
    anchors = []
    for name, t in sorted(target_spans.items(), key=lambda pair: pair[1].header):
        b = base_spans.get(name)
        if b is None:
            continue
        # Same local header and compressed payload? The whole span is a copy.
        t_length = t.end - t.header
        if t_length == b.end - b.header and same_bytes(
            base, b.header, target, t.header, t_length,
        ):
            anchors.append((t.header, b.header, t_length))
            continue
        # Header may have changed timestamps, padding, or attributes. Try
        # exactly the already-compressed payload (never decompress a member).
        payload = t.end - t.data
        if payload > 0 and payload == b.end - b.data and same_bytes(
            base, b.data, target, t.data, payload,
        ):
            anchors.append((t.data, b.data, payload))
    return anchors


def block_hash(data: bytes) -> bytes:
    # Hashes select candidates only; every COPY candidate is compared byte
    # for byte (the SHA-256 of the final reconstructed APK is independent).
    return hashlib.blake2b(data, digest_size=16).digest()


def base_blocks(base: BinaryIO, size: int) -> dict[bytes, int]:
    index: dict[bytes, int] = {}
    # 512 MiB / 16 KiB = 32768 entries maximum, earliest duplicate wins.
    base.seek(0)
    for offset in range(0, size - BLOCK + 1, BLOCK):
        index.setdefault(block_hash(exact(base, BLOCK)), offset)
    return index


class Plan:
    """Only bounded descriptors are resident; ADD bytes stay on disk."""
    def __init__(self) -> None:
        self.ops: list[Op] = []
        self.total = 0

    def append(self, code: int, offset: int, length: int) -> None:
        if length < 0 or offset < 0:
            raise PatchError("invalid generated span")
        while length:
            if self.ops:
                last = self.ops[-1]
                if last.code == code and last.offset + last.length == offset:
                    more = min(length, MAX_OP_LENGTH - last.length)
                    if more:
                        self.ops[-1] = Op(code, last.offset, last.length + more)
                        offset += more
                        length -= more
                        self.total += more
                        continue
            n = min(length, MAX_OP_LENGTH)
            if len(self.ops) >= MAX_OPS:
                raise PatchError("generated operation limit exceeded")
            self.ops.append(Op(code, offset, n))
            self.total += n
            offset += n
            length -= n


def gap(
    plan: Plan, base: BinaryIO, base_size: int, target: BinaryIO,
    start: int, end: int, index: dict[bytes, int],
) -> None:
    # Aligned-block matching handles non-ZIP material such as unchanged
    # signing-block pages and unchanged stretches of a changed member.
    # The ZIP anchors above handle arbitrary entry offset shifts.
    at = start
    while end - at >= BLOCK:
        value = seek_exact(target, at, BLOCK)
        old = index.get(block_hash(value))
        if old is None or seek_exact(base, old, BLOCK) != value:
            plan.append(ADD, at, BLOCK)
            at += BLOCK
            continue
        length = BLOCK
        # Extend forward in large bytewise-equal blocks. A later gap
        # iteration can handle a partial/nonmatching block independently.
        while end - at - length >= BLOCK and base_size - old - length >= BLOCK:
            n = min(IO_CHUNK, end - at - length, base_size - old - length)
            n -= n % BLOCK
            if not n or not same_bytes(base, old + length, target, at + length, n):
                break
            length += n
        plan.append(COPY, old, length)
        at += length
    if at < end:
        # Small tail may match at the unchanged absolute file offset too.
        n = end - at
        if at + n <= base_size and same_bytes(base, at, target, at, n):
            plan.append(COPY, at, n)
        else:
            plan.append(ADD, at, n)


def build_plan(
    base: BinaryIO, target: BinaryIO, base_size: int, target_size: int,
    base_spans: dict[str, Span], target_spans: dict[str, Span],
    equal_files: bool,
) -> Plan:
    plan = Plan()
    if equal_files:
        plan.append(COPY, 0, target_size)
        return plan
    index = base_blocks(base, base_size)
    cursor = 0
    for to, bo, n in zip_anchors(base, target, base_spans, target_spans):
        if to < cursor or n <= 0 or to + n > target_size or bo + n > base_size:
            raise PatchError("invalid generated anchor")
        gap(plan, base, base_size, target, cursor, to, index)
        plan.append(COPY, bo, n)
        cursor = to + n
    gap(plan, base, base_size, target, cursor, target_size, index)
    if plan.total != target_size or not plan.ops:
        raise PatchError("generated plan did not cover target exactly")
    return plan


def write_patch(
    output: BinaryIO, header: Header, plan: Plan, target: BinaryIO,
) -> None:
    output.write(header.encode())
    for op in plan.ops:
        output.write(bytes([op.code]))
        if op.code == COPY:
            output.write(COPY_FIELDS.pack(op.offset, op.length))
        else:
            output.write(ADD_FIELDS.pack(op.length))
            for data in chunks(target, op.offset, op.length):
                output.write(data)


def apply_stream(
    base: BinaryIO, patch: BinaryIO, output: BinaryIO | None = None,
) -> Header:
    """Strictly validate and reconstruct, hashing complete base and result."""
    base_size = regular_size(base, MAX_APK_SIZE)
    patch_size = regular_size(patch, HEADER.size + MAX_APK_SIZE + MAX_OPS * 13)
    patch.seek(0)
    header = decode_header(patch)
    if patch_size > patch_size_limit(header):
        raise PatchError("patch exceeds declared overhead limit")
    if base_size != header.base_size or digest(base, base_size) != header.base_sha256:
        raise PatchError("base APK does not match exact patch SHA-256/size")
    sha = hashlib.sha256()
    written = 0
    for _ in range(header.op_count):
        code = exact(patch, 1)[0]
        if code == COPY:
            offset, length = COPY_FIELDS.unpack(exact(patch, COPY_FIELDS.size))
            if offset > header.base_size or length > header.base_size - offset:
                raise PatchError("COPY is outside base APK")
            source = base
        elif code == ADD:
            length, = ADD_FIELDS.unpack(exact(patch, ADD_FIELDS.size))
            offset = patch.tell()
            source = patch
        else:
            raise PatchError("unknown operation")
        if not 0 < length <= MAX_OP_LENGTH or length > header.target_size - written:
            raise PatchError("invalid operation length or output overflow")
        for data in chunks(source, offset, length):
            sha.update(data)
            if output is not None:
                output.write(data)
        written += length
    if written != header.target_size:
        raise PatchError("reconstructed size differs from header")
    if patch.read(1):
        raise PatchError("trailing patch bytes")
    if sha.digest() != header.target_sha256:
        raise PatchError("reconstructed APK SHA-256 mismatch")
    return header


def safe_output(path: Path, write) -> None:
    """Publish atomically without replacing any existing file or symlink.

    A hard link in the same directory gives atomic, no-clobber publication.
    If the filesystem cannot provide it, fail rather than risk replacement.
    """
    if os.path.lexists(path):
        raise PatchError(f"output already exists: {path}")
    fd, tmp_name = tempfile.mkstemp(prefix=".yumpatch-", dir=path.parent)
    try:
        with os.fdopen(fd, "w+b") as stream:
            write(stream)
            stream.flush()
            os.fsync(stream.fileno())
        os.link(tmp_name, path)
    finally:
        os.unlink(tmp_name)


def create_patch(base_path: Path, target_path: Path, output_path: Path) -> Header:
    with base_path.open("rb") as base, target_path.open("rb") as target:
        bs, ts = regular_size(base, MAX_APK_SIZE), regular_size(target, MAX_APK_SIZE)
        bh, th = digest(base, bs), digest(target, ts)
        base_spans = read_zip_spans(base, bs)
        target_spans = read_zip_spans(target, ts)
        plan = build_plan(base, target, bs, ts, base_spans, target_spans, bs == ts and bh == th)
        header = Header(bs, ts, bh, th, len(plan.ops))

        def emit(output: BinaryIO) -> None:
            write_patch(output, header, plan, target)
            output.flush()
            # Verify the exact emitted bytes with the independent strict
            # parser, before exposing the patch. Check target again to guard
            # against an input changing while the plan was being encoded.
            if (apply_stream(base, output) != header
                or digest(base, bs) != bh or digest(target, ts) != th):
                raise PatchError("generated patch or target changed during creation")

        safe_output(output_path, emit)
        return header


def verify_patch(
    base_path: Path, patch_path: Path, target_path: Path | None = None,
) -> Header:
    with base_path.open("rb") as base, patch_path.open("rb") as patch:
        header = apply_stream(base, patch)
    if target_path is not None:
        with target_path.open("rb") as target:
            size = regular_size(target, MAX_APK_SIZE)
            if size != header.target_size or digest(target, size) != header.target_sha256:
                raise PatchError("provided target APK differs from reconstructed bytes")
    return header


def reconstruct(base_path: Path, patch_path: Path, output_path: Path) -> Header:
    with base_path.open("rb") as base, patch_path.open("rb") as patch:
        result: list[Header] = []

        def emit(output: BinaryIO) -> None:
            result.append(apply_stream(base, patch, output))
            output.flush()
            # This is a developer convenience, not a substitute for the
            # Android package/signature gate. Reject non-APK-like output.
            read_zip_spans(output, result[0].target_size)

        safe_output(output_path, emit)
        return result[0]


def describe(header: Header) -> str:
    return (
        f"Base:   {header.base_size:,} bytes, SHA256 {header.base_sha256.hex()}\n"
        f"Target: {header.target_size:,} bytes, SHA256 {header.target_sha256.hex()}\n"
        f"Operations: {header.op_count:,}"
    )


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    create = sub.add_parser("create", help="Create and verify a delta from two signed APK files")
    create.add_argument("base", type=Path)
    create.add_argument("target", type=Path)
    create.add_argument("patch", type=Path)
    verify = sub.add_parser("verify", help="Check complete base/patch and reconstructed digest")
    verify.add_argument("base", type=Path)
    verify.add_argument("patch", type=Path)
    verify.add_argument("--target", type=Path)
    apply = sub.add_parser("reconstruct", help="Write the exact target APK bytes for developer review")
    apply.add_argument("base", type=Path)
    apply.add_argument("patch", type=Path)
    apply.add_argument("target", type=Path)
    args = parser.parse_args(argv)
    try:
        if args.command == "create":
            header = create_patch(args.base, args.target, args.patch)
            print(f"Verified patch: {args.patch} ({args.patch.stat().st_size:,} bytes)")
        elif args.command == "verify":
            header = verify_patch(args.base, args.patch, args.target)
            print("Verified delta and reconstructed bytes")
        else:
            header = reconstruct(args.base, args.patch, args.target)
            print(f"Verified reconstructed APK bytes: {args.target}")
        print(describe(header))
        print("APK signatures/package compatibility are for the normal Android installer to validate.")
    except (PatchError, OSError, zipfile.BadZipFile, UnicodeError, struct.error) as error:
        print(f"yumpatch: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
