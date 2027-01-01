#!/usr/bin/env python3
"""Report C08 capture-tool availability without starting a capture.

The only subprocess is ``adb devices -l``. This inventories connected device
state; it does not invoke Perfetto, Simpleperf, atrace, or any trace session.
Output is stable JSON so a future receipt can retain the environment snapshot.
"""

from __future__ import annotations

import json
import shutil
import subprocess
from typing import Any


TOOLS = ("adb", "perf", "perfetto", "simpleperf", "atrace")


def inventory() -> dict[str, Any]:
    paths = {name: shutil.which(name) for name in TOOLS}
    devices: list[dict[str, str]] = []
    adb_path = paths["adb"]
    adb_query = "unavailable"
    if adb_path:
        try:
            result = subprocess.run(
                [adb_path, "devices", "-l"],
                check=False,
                capture_output=True,
                text=True,
                timeout=10,
            )
            adb_query = "ok" if result.returncode == 0 else f"exit_{result.returncode}"
            if result.returncode == 0:
                for line in result.stdout.splitlines()[1:]:
                    fields = line.split()
                    if len(fields) >= 2 and fields[1] == "device":
                        devices.append({"serial": fields[0], "state": fields[1]})
        except (OSError, subprocess.TimeoutExpired):
            adb_query = "query_failed"
    return {
        "schema": "c08-environment-inventory-v1",
        "capture_started": False,
        "tools": {
            name: {"available": path is not None, "path": path}
            for name, path in sorted(paths.items())
        },
        "adb_devices_query": adb_query,
        "attached_authorized_devices": sorted(devices, key=lambda item: item["serial"]),
        "device_perfetto_probe": "not_attempted",
    }


if __name__ == "__main__":
    print(json.dumps(inventory(), sort_keys=True, separators=(",", ":")))
