#!/usr/bin/env python3
"""Check selected B01 toolchain declarations in tracked source/config files.

This is a static source check. It does not install or execute any toolchain,
resolve dependencies, or prove that an Android build succeeds.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]


def read(relative: str) -> str:
    path = ROOT / relative
    try:
        return path.read_text(encoding="utf-8")
    except (OSError, UnicodeError) as error:
        print(f"UNREADABLE source {relative}: {error}", file=sys.stderr)
        raise SystemExit(2) from error


def require(label: str, actual: str | None, expected: str) -> bool:
    ok = actual == expected
    print(f"{'OK' if ok else 'MISMATCH'} {label}: {actual!r} (expected {expected!r})")
    return ok


def capture(pattern: str, source: str, group: int = 1) -> str | None:
    match = re.search(pattern, source, re.MULTILINE)
    return match.group(group) if match else None


def main() -> int:
    checks: list[bool] = []
    wrapper = read("gradle/wrapper/gradle-wrapper.properties")
    checks.append(require(
        "Gradle wrapper",
        capture(r"^distributionUrl=.*?/gradle-([0-9.]+)-bin\.zip$", wrapper),
        "9.9.2",
    ))

    root_gradle = read("build.gradle")
    checks.append(require(
        "Android Gradle Plugin",
        capture(r"classpath ['\"]com\.android\.tools\.build:gradle:([^'\"]+)", root_gradle),
        "9.5.2",
    ))
    checks.append(require(
        "Kotlin Gradle Plugin",
        capture(r"kotlin-gradle-plugin:([^'\"]+)", root_gradle),
        "2.2.21",
    ))

    app = read("TMessagesProj/build.gradle")
    for label, pattern, expected in (
        ("compileSdk", r"^\s*compileSdk\s+(\d+)", "36"),
        ("buildToolsVersion", r"^\s*buildToolsVersion\s+['\"]([^'\"]+)", "36.0.0"),
        ("NDK", r"^\s*ndkVersion\s+['\"]([^'\"]+)", "27.2.12479018"),
    ):
        checks.append(require(label, capture(pattern, app), expected))

    docker = read("Dockerfile")
    checks.append(require(
        "Docker JDK base tag",
        capture(r"^FROM gradle:[0-9.]+-jdk([0-9]+)-", docker),
        "17",
    ))
    checks.append(require(
        "Docker CMake package",
        capture(r'"cmake;([0-9.]+)"', docker),
        "3.22.1",
    ))

    rust_pins = {
        "TMessagesProj/jni/rust-bundle/rust-toolchain.toml": "1.99.1",
        "TMessagesProj/jni/gram-wallet/rust-toolchain.toml": "1.96.1",
        "TMessagesProj/jni/twidget/rust/rust-toolchain.toml": "1.99.1",
        "TMessagesProj/jni/twidget/client/rust-toolchain.toml": "1.99.1",
    }
    for path, expected in rust_pins.items():
        checks.append(require(
            f"Rust channel ({path})",
            capture(r'^channel\s*=\s*["\']([^"\']+)', read(path)),
            expected,
        ))

    failed = sum(not check for check in checks)
    print(f"Source declarations: {len(checks) - failed}/{len(checks)} matched")
    print("Scope: declarations only; installed tools, dependency resolution, and build remain unverified.")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
