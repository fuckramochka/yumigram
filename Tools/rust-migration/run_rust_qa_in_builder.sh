#!/usr/bin/env bash
# Provision host compiler only in the ephemeral QA container when necessary,
# then drop to the real runner uid/gid before touching the checked-out repo.
set -Eeuo pipefail
[[ $# == 1 ]] || { echo "usage: $0 WORK_DIR" >&2; exit 1; }
: "${QA_UID:?Pass runner UID}"
: "${QA_GID:?Pass runner GID}"
[[ "$QA_UID" =~ ^[0-9]+$ && "$QA_GID" =~ ^[0-9]+$ && "$QA_UID" != 0 ]] || {
    echo "Require a non-root checkout owner." >&2; exit 1;
}
root=$(cd "$(dirname "$0")/../.." && pwd)
probe=$(mktemp /tmp/yumigram-host-link.XXXXXX)
trap 'rm -f -- "$probe"' EXIT
host_compiler_ok() {
    command -v cc >/dev/null 2>&1 &&
        printf 'int main(void) { return 0; }\n' | cc -x c -o "$probe" - >/dev/null 2>&1 &&
        "$probe"
}
if [[ "$EUID" == 0 ]]; then
    if ! host_compiler_ok || ! command -v setpriv >/dev/null 2>&1; then
        # The normal Android/Gradle builder does not need a host C linker;
        # Rust procedural macros do. Add it only in this disposable container.
        export DEBIAN_FRONTEND=noninteractive HOME=/root
        apt-get update
        apt-get install -y --no-install-recommends build-essential pkg-config util-linux
    fi
    host_compiler_ok || { echo 'QA container host C compile/link verification failed' >&2; exit 1; }
    rm -f -- "$probe"
    trap - EXIT
    exec setpriv --reuid="$QA_UID" --regid="$QA_GID" --clear-groups \
        bash "$root/Tools/rust-migration/rebuild_rust_qa_bundle.sh" "$1"
fi
[[ "$EUID" == "$QA_UID" && "$(id -g)" == "$QA_GID" ]]
host_compiler_ok || { echo 'QA container lacks a host compiler' >&2; exit 1; }
exec bash "$root/Tools/rust-migration/rebuild_rust_qa_bundle.sh" "$1"
