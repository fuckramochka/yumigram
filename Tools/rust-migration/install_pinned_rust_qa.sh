#!/usr/bin/env bash
# Install the exact verified official Rust components needed by ARM64 QA.
# GitHub runner need not ship rustup. Refresh these immutable checksums together
# with rust-bundle/rust-toolchain.toml when intentionally changing the pin.
set -Eeuo pipefail
[[ $# == 2 || $# == 3 ]] || { echo "usage: $0 PREFIX WORK_DIR [VERIFIED_ARCHIVE_DIR]" >&2; exit 1; }
[[ "$(uname -s)" == Linux && "$(uname -m)" == x86_64 ]] || {
    echo "The APK Docker QA toolchain is pinned for x86_64 Linux" >&2; exit 1;
}
root=$(cd "$(dirname "$0")/../.." && pwd)
pin=$(sed -n 's/^channel = "\([^"]*\)"$/\1/p' "$root/TMessagesProj/jni/rust-bundle/rust-toolchain.toml")
[[ "$pin" == 1.99.1 ]] || { echo "Unqualified Rust toolchain pin: $pin" >&2; exit 1; }
prefix=$(realpath -m "$1")
work=$(realpath -m "$2")
mkdir -p "$prefix" "$work"
[[ -z "$(ls -A "$prefix")" ]] || { echo "Rust prefix must be fresh" >&2; exit 1; }
base=https://static.rust-lang.org/dist/2026-10-15
# These SHA-256 values come from the official pinned channel manifest and were
# verified against the downloaded tarballs in the previous host ARM64 build.
while read -r digest name; do
    [[ -n "$digest" ]] || continue
    if [[ $# == 3 ]]; then
        archive="$3/$name.tar.xz"
    else
        archive="$work/$name.tar.xz"
        curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' \
            --retry 3 --retry-all-errors --connect-timeout 30 --max-time 450 \
            "$base/$name.tar.xz" -o "$archive"
    fi
    printf '%s  %s\n' "$digest" "$archive" | sha256sum --check --status || {
        echo "Pinned Rust component checksum mismatch: $name" >&2; exit 1;
    }
    unpack="$work/$name"
    [[ ! -e "$unpack" ]] || { echo "Rust extraction path must be fresh: $name" >&2; exit 1; }
    # Python's stdlib provides XZ decompression even on builder images without
    # the xz executable; the exact trusted tarball hash was checked above.
    python3 -m tarfile -e "$archive" "$work"
    [[ -f "$unpack/install.sh" ]] || { echo "Invalid Rust dist package: $name" >&2; exit 1; }
    bash "$unpack/install.sh" --prefix="$prefix" --disable-ldconfig
    rm -rf -- "$unpack"
    if [[ $# == 2 ]]; then rm -f -- "$archive"; fi
    echo "Qualified and installed $name $digest"
done <<'COMPONENTS'
2ff05ff9c08a90861e7f6e4065b40a8b87463b4576186fd613871c3e37f2091f rustc-1.99.1-x86_64-unknown-linux-gnu
109b074225bf5b9ea3820890876bfdf4ed161adbfaf94b2b4b5984c85ee5d958 rust-std-1.99.1-x86_64-unknown-linux-gnu
53f3521949404d595efb06a55c12c5658d4ed1c75566f33d3d514eaebe70bd8a cargo-1.99.1-x86_64-unknown-linux-gnu
7463b06bb5f734c02d3bac967538b4de4da910fb90668398bc21b10b5620e35d rust-std-1.99.1-aarch64-linux-android
COMPONENTS
[[ "$("$prefix/bin/rustc" --version | cut -d' ' -f2)" == "$pin" ]]
[[ "$("$prefix/bin/cargo" --version | cut -d' ' -f2)" == "$pin" ]]
[[ "$(realpath "$("$prefix/bin/rustc" --print sysroot)")" == "$(realpath "$prefix")" ]]
libdir=$("$prefix/bin/rustc" --print target-libdir --target aarch64-linux-android)
compgen -G "$libdir/libstd-*.rlib" >/dev/null
printf 'Pinned offline-capable Rust toolchain ready: %s / aarch64-linux-android\n' "$pin"
