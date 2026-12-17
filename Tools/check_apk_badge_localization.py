#!/usr/bin/env python3
"""Offline badge-role localization check for a local standalone Yumigram APK."""
import argparse
from io import BytesIO
from pathlib import Path
from struct import Struct
import sys
from zipfile import BadZipFile, ZIP_DEFLATED, ZipFile
from zlib import error as DeflateError

# Match UserBadgeSpan: accessibility action, sample name, preview caption, replay.
KEYS = tuple("YumigramBadge" + suffix for suffix in
             ("AboutAction", "ExampleName", "InlineLabel", "ReplayAction"))
EXPECTED = {
    "en": ("About badge", "Example name", "How it looks next to a name", "Replay badge animation"),
    "ru": ("О бейдже", "Пример имени", "Как выглядит рядом с именем", "Повторить анимацию бейджа"),
    "uk": ("Про бейдж", "Приклад імені", "Як виглядає поруч з іменем", "Повторити анімацію бейджа"),
}
UINT = Struct("<I")
PAIR = Struct("<II")
MAP = "assets/string_resource_ids.bin"
MAX_APK = 512 * 1024 * 1024
MAX_MEMBER = 8 * 1024 * 1024
MAX_ROWS = 100_000
MAX_STRING = 256 * 1024


def java_hash(name):
    result = 0
    for unit, in Struct(">H").iter_unpack(name.encode("utf-16-be")):
        result = (31 * result + unit) & 0xffffffff
    return result


def ordered_rows(data, row_min):
    if len(data) < 4:
        raise ValueError("missing entry count")
    count, = UINT.unpack_from(data)
    if count > MAX_ROWS or 4 + count * row_min > len(data):
        raise ValueError("impossible entry count")
    return count


def read_ids(data):
    count = ordered_rows(data, PAIR.size)
    if len(data) != 4 + count * PAIR.size:
        raise ValueError("unexpected trailing ID data")
    result = {}
    previous = -1
    for res_id, name_hash in PAIR.iter_unpack(memoryview(data)[4:]):
        if res_id <= previous:
            raise ValueError("resource IDs not strictly sorted")
        previous = res_id
        result.setdefault(name_hash, []).append(res_id)
    return result


def read_dictionary(data):
    count = ordered_rows(data, 8)
    cursor, previous = 4, -1
    result = {}
    for _ in range(count):
        if cursor + 5 > len(data):
            raise ValueError("truncated dictionary entry")
        name_hash, = UINT.unpack_from(data, cursor)
        if name_hash <= previous:
            raise ValueError("dictionary hashes not strictly unsigned-sorted")
        previous = name_hash
        start = cursor + 5
        size = data[cursor + 4]
        if size == 254:
            if cursor + 8 > len(data):
                raise ValueError("truncated extended length")
            size = int.from_bytes(data[start:start + 3], "little")
            if size < 254:
                raise ValueError("noncanonical extended length")
            start += 3
        elif size == 255:
            raise ValueError("invalid length marker")
        end = start + size
        cursor = (end + 3) & ~3
        if size > MAX_STRING or cursor > len(data):
            raise ValueError("oversized or truncated string")
        if any(data[end:cursor]):
            raise ValueError("nonzero string padding")
        result[name_hash] = data[start:end].decode("utf-8")
    if cursor != len(data):
        raise ValueError("unexpected trailing dictionary data")
    return result


def read_member(archive, path):
    matches = [info for info in archive.infolist() if info.filename == path]
    if len(matches) != 1:
        raise ValueError(f"expected one ZIP member, got {len(matches)}")
    info = matches[0]
    if info.file_size > MAX_MEMBER or info.compress_size > MAX_MEMBER:
        raise ValueError("ZIP member exceeds size limit")
    with archive.open(info) as member:
        data = member.read(MAX_MEMBER + 1)
    if len(data) != info.file_size:
        raise ValueError("ZIP member length mismatch")
    return data


def audit(archive):
    failures = []
    records = []

    def load(path, parser):
        try:
            return parser(read_member(archive, path))
        except (ValueError, BadZipFile, RuntimeError, NotImplementedError, DeflateError) as error:
            failures.append(f"{path}: {error}")
            return {}

    ids = load(MAP, read_ids)
    for key in KEYS:
        matches = ids.get(java_hash(key), ())
        if len(matches) != 1:
            failures.append(f"{MAP}: {key}: expected one ID, got {len(matches)}")
    for language, labels in EXPECTED.items():
        path = f"assets/localization_{language}.bin"
        dictionary = load(path, read_dictionary)
        for key, expected in zip(KEYS, labels):
            fingerprint = java_hash(key)
            value = dictionary.get(fingerprint)
            if value != expected:
                observed = ("missing" if value is None else "empty" if not value
                            else f"incorrect text ({len(value)} characters)")
                failures.append(f"{path}: {key} (0x{fingerprint:08x}): {observed}; expected {expected!r}")
            elif len(ids.get(fingerprint, ())) == 1:
                records.append(f"{language}: {key} @ 0x{ids[fingerprint][0]:08x} = {expected}")
    return failures, records


def self_test():
    def fixture(case):
        hashes = sorted(java_hash(key) for key in KEYS)
        mapping = UINT.pack(len(hashes)) + b"".join(
            PAIR.pack(0x7f0f0010 + index, h) for index, h in enumerate(hashes))
        if case == "bad hash":
            offset = 4 + 4
            mapping = mapping[:offset] + UINT.pack(0) + mapping[offset + 4:]
        result = BytesIO()
        with ZipFile(result, "w", compression=ZIP_DEFLATED) as archive:
            archive.writestr(MAP, mapping)
            for language, labels in EXPECTED.items():
                pairs = sorted((java_hash(key), label) for key, label in zip(KEYS, labels))
                pairs.append((0xffffffff, "Є" * 127))  # unsigned ordering, long TL string
                if case == "empty" and language == "uk":
                    pairs[0] = (pairs[0][0], "")
                data = bytearray(UINT.pack(len(pairs)))
                for h, label in pairs:
                    value = label.encode()
                    data += UINT.pack(h)
                    if len(value) < 254:
                        data += bytes((len(value),))
                    else:
                        data += b"\xfe" + len(value).to_bytes(3, "little")
                    data += value
                    data += bytes(-len(data) % 4)
                if case == "malformed" and language == "ru":
                    data.pop()
                archive.writestr(f"assets/localization_{language}.bin", data)
        return result

    for case, expectation in (("valid", None), ("empty", ": empty;"),
                              ("bad hash", "expected one ID, got 0"),
                              ("malformed", "oversized or truncated string")):
        with ZipFile(fixture(case)) as archive:
            failures, records = audit(archive)
        passed = not failures and len(records) == 12 if expectation is None else any(
            expectation in failure for failure in failures)
        if not passed:
            raise ValueError(f"fixture {case!r} did not behave as expected: {failures}")
        print(f"PASS fixture: {case}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--apk", type=Path, help="path to a downloaded local APK")
    source.add_argument("--self-test", action="store_true", help="run in-memory ZIP fixtures")
    args = parser.parse_args()
    try:
        if args.self_test:
            self_test()
            return 0
        if not args.apk.is_file() or args.apk.stat().st_size > MAX_APK:
            raise ValueError("APK must be a local regular file no larger than 512 MiB")
        with ZipFile(args.apk) as archive:
            failures, records = audit(archive)
        if failures:
            for failure in failures:
                print(f"FAIL: {failure}", file=sys.stderr)
            print(f"{len(records)}/12 packaged badge labels matched", file=sys.stderr)
            return 1
        print("\n".join(records))
        print("PASS: 12 packaged labels and four runtime ID lookups (not an Android UI test)")
        return 0
    except (OSError, ValueError, BadZipFile) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
