# Source from the smoke harness. The caller cleans up only the PID we start.
private_adb_start() {
    local adb_binary=$1 port=$2 log=$3 attempt rc version class
    # ADB rejects host-qualified TCP listen specs. Without -a, a bare port
    # uses the default loopback binding. Verify it belongs to our process.
    ( ulimit -c 0; exec "$adb_binary" -L "tcp:$port" nodaemon server ) >"$log" 2>&1 &
    adb_pid=$!
    for attempt in {1..50}; do
        if ! kill -0 "$adb_pid" 2>/dev/null; then
            rc=0
            wait "$adb_pid" 2>/dev/null || rc=$?
            adb_pid=
            version=$(timeout 2 "$adb_binary" version 2>/dev/null | awk '/^Version [0-9]+\.[0-9]+\.[0-9]+(-[0-9]+)?$/ {print $2; exit}') || version=
            class=unclassified
            if grep -Fq 'listening on specified hostname currently unsupported' "$log"; then
                class=unsupported-hostname
            elif grep -Fiq 'address already in use' "$log"; then
                class=address-in-use
            fi
            printf 'Private ADB startup failed (version=%s, exit=%s, class=%s).\n' "${version:-unknown}" "$rc" "$class" >&2
            return 1
        fi
        if ( : </dev/tcp/127.0.0.1/"$port" ) 2>/dev/null; then
            if [[ $(uname -s) == Linux ]]; then
                python3 - "$adb_pid" "$port" <<'PY2' || return 1
import os
import sys
from pathlib import Path

pid, port = map(int, sys.argv[1:])
try:
    sockets = set()
    for fd in Path(f"/proc/{pid}/fd").iterdir():
        try:
            sockets.add(os.readlink(fd))
        except FileNotFoundError:
            continue
    listeners = []
    for table in ("tcp", "tcp6"):
        path = Path("/proc/net") / table
        if table == "tcp6" and not path.exists():
            continue
        for line in path.read_text().splitlines()[1:]:
            fields = line.split()
            address, separator, hex_port = fields[1].partition(":")
            if fields[3] == "0A" and int(hex_port, 16) == port:
                listeners.append((table, address, f"socket:[{fields[9]}]" in sockets))
    if listeners != [("tcp", "0100007F", True)]:
        raise ValueError
except (OSError, ValueError, IndexError):
    sys.exit("Private ADB listener is not verified as owned IPv4 loopback.")
PY2
            else
                if ! command -v lsof >/dev/null || ! lsof -nP -a -p "$adb_pid" -iTCP:"$port" -sTCP:LISTEN -Fn |
                    awk -v addr="n127.0.0.1:$port" '/^n/ {if ($0 == addr) ++loop; else ++other} END {exit !(loop == 1 && !other)}'; then
                    echo "Private ADB listener is not verified as owned IPv4 loopback." >&2
                    return 1
                fi
            fi
            return 0
        fi
        sleep 0.2
    done
    echo "Private ADB startup timed out." >&2
    return 1
}
