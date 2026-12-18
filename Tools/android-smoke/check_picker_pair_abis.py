"""Inspect each actual APK before installation; optional guest ABI compatibility."""
import argparse
import re
from pathlib import PurePosixPath
from zipfile import ZipFile

ABI_ELF = {"armeabi-v7a": (1, 40), "arm64-v8a": (2, 183), "x86": (1, 3), "x86_64": (2, 62)}


def inventory(apk, role):
    libraries = {}
    seen = set()
    with ZipFile(apk) as archive:
        for entry in archive.infolist():
            name = entry.filename
            if not name.startswith("lib/") or entry.is_dir():
                continue
            if not name.endswith(".so"):
                entry_name = ascii(name[:160]).replace(":", "\\x3a").replace("%", "\\x25") + (" (truncated)" if len(name) > 160 else "")
                mode = (entry.external_attr >> 16) & 0xffff
                raise ValueError(
                    f"unexpected non-library entry in APK native directory: "
                    f"role={role}; entry={entry_name}; zip_origin={entry.create_system}; "
                    f"unix_mode={mode:#07o}; size={entry.file_size}"
                )
            parts = PurePosixPath(name).parts
            if (len(parts) != 3 or not re.fullmatch(r"lib/[a-z0-9_-]+/[A-Za-z0-9_.+-]+\.so", name)
                    or parts[1] not in ABI_ELF or name in seen):
                raise ValueError(f"invalid or duplicate native APK path: {name}")
            seen.add(name)
            abi = parts[1]
            with archive.open(entry) as library:
                header = library.read(20)
            if (len(header) != 20 or header[:4] != b"\x7fELF" or header[5:7] != b"\x01\x01"
                    or header[16:18] != b"\x03\x00"
                    or (header[4], int.from_bytes(header[18:20], "little")) != ABI_ELF[abi]):
                raise ValueError(f"ELF architecture disagrees with native APK path: {name}")
            libraries.setdefault(abi, []).append(parts[2])
    return libraries


def verify(target, runner, guest=None):
    target_libs = inventory(target, "target")
    runner_libs = inventory(runner, "runner")
    for role, payload in (("target", target_libs), ("runner", runner_libs)):
        print(f"{role} native libraries: " + (
            "; ".join(f"{abi}: {', '.join(sorted(libs))}" for abi, libs in sorted(payload.items()))
            if payload else "none (ABI-neutral APK)"), flush=True)
    if set(target_libs) != {"arm64-v8a"}:
        raise ValueError("picker target must contain only arm64-v8a native libraries")
    if guest is not None and (not guest.intersection(target_libs)
                              or runner_libs and not guest.intersection(runner_libs)):
        raise ValueError("target or runner native APK has no matching guest ABI")
    if runner_libs and not set(target_libs).intersection(runner_libs):
        raise ValueError("runner and target have no common native ABI for instrumentation")
    return target_libs, runner_libs


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target")
    parser.add_argument("runner")
    parser.add_argument("--guest-abis")
    args = parser.parse_args()
    try:
        verify(args.target, args.runner, None if args.guest_abis is None else set(args.guest_abis.split(",")))
    except (ValueError, OSError) as error:
        parser.exit(1, f"Picker APK ABI preflight failed: {error}\n")
