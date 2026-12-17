#!/usr/bin/env bash
# Pass an actual SDK adb path to exercise the same verifier against it too.
set -euo pipefail
[[ $(uname -s) == Linux ]] || exit 77
cd "$(dirname "${BASH_SOURCE[0]}")"
source ./private_adb.sh
for harness in run_picker_app_tests.sh run_standalone_ci.sh; do
    grep -Fq 'private_adb_start "$adb" "$chosen_adb_port" "$tmp/adb.log"' "$harness"
    ! grep -Fq 'tcp:127.0.0.1:' "$harness" || exit 1
done
tmp=$(mktemp -d)
adb_pid=
stop() {
    [[ -z $adb_pid ]] || { kill "$adb_pid" 2>/dev/null || :; wait "$adb_pid" 2>/dev/null || :; }
    adb_pid=
}
trap 'stop; rm -rf -- "$tmp"' EXIT
export ANDROID_USER_HOME="$tmp/home"
mkdir -m 700 "$ANDROID_USER_HOME"
unset ADB_SERVER_SOCKET ANDROID_SERIAL ANDROID_ADB_SERVER_ADDRESS ANDROID_PREFS_ROOT ADB_VENDOR_KEYS ADB_LOCAL_TRANSPORT_MAX_PORT
export ANDROID_ADB_SERVER_PORT
port() { python3 -c 'import socket;s=socket.socket();s.bind(("127.0.0.1",0));print(s.getsockname()[1])'; }
cat > "$tmp/fake" <<'PY'
#!/usr/bin/env python3
import os
import socket
import sys
if sys.argv[1:] == ["version"]:
    print("Version 37.0.4-17106620")
    sys.exit()
port = int(os.environ["ANDROID_ADB_SERVER_PORT"])
assert sys.argv[1:] == ["-L", f"tcp:{port}", "nodaemon", "server"]
mode = os.environ["QA_ADB_FIXTURE"]
if mode == "abort":
    sys.exit("TRAP_PRIVATE_MESSAGE listening on specified hostname currently unsupported")
with socket.socket() as server:
    server.bind(("127.0.0.1" if mode == "ready" else "0.0.0.0", port))
    server.listen()
    while True:
        server.accept()[0].close()
PY
chmod +x "$tmp/fake"
export QA_ADB_FIXTURE
for QA_ADB_FIXTURE in ready wildcard abort; do
    ANDROID_ADB_SERVER_PORT=$(port)
    case "$QA_ADB_FIXTURE" in
        ready) private_adb_start "$tmp/fake" "$ANDROID_ADB_SERVER_PORT" "$tmp/raw";;
        wildcard)
            ! private_adb_start "$tmp/fake" "$ANDROID_ADB_SERVER_PORT" "$tmp/raw" 2>"$tmp/summary" || exit 1
            grep -Fq 'not verified as owned IPv4 loopback' "$tmp/summary";;
        abort)
            ! private_adb_start "$tmp/fake" "$ANDROID_ADB_SERVER_PORT" "$tmp/raw" 2>"$tmp/summary" || exit 1
            grep -Fq 'version=37.0.4-17106620, exit=1, class=unsupported-hostname' "$tmp/summary"
            ! grep -q 'TRAP_PRIVATE_MESSAGE' "$tmp/summary" || exit 1;;
    esac
    stop
done
if [[ $# == 1 ]]; then
    ANDROID_ADB_SERVER_PORT=$(port)
    private_adb_start "$1" "$ANDROID_ADB_SERVER_PORT" "$tmp/raw"
fi
echo 'Private ADB checks passed.'
