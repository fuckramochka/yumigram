"""Check the runtime in the actual isolated picker APK before handing it to ADB."""
import sys
from zipfile import ZipFile

EXPECTED = "lib/arm64-v8a/libc++_shared.so"


def verify_runtime(apk):
    with ZipFile(apk) as archive:
        runtimes = [
            entry for entry in archive.infolist()
            if entry.filename.startswith("lib/")
            and entry.filename.endswith("/libc++_shared.so")
        ]
        if [entry.filename for entry in runtimes] != [EXPECTED]:
            raise ValueError("Expected exactly one packaged arm64 C++ runtime")
        with archive.open(runtimes[0]) as runtime:
            header = runtime.read(20)
        # ELF magic, ELF64, little endian, ELF header version, ET_DYN and EM_AARCH64.
        if (len(header) != 20 or header[:7] != b"\x7fELF\x02\x01\x01"
                or header[16:20] != b"\x03\x00\xb7\x00"):
            raise ValueError("Packaged picker C++ runtime is not an AArch64 shared object")


if __name__ == "__main__":
    verify_runtime(sys.argv[1])
