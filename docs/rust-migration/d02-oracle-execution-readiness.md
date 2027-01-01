# D02 — music library oracle execution readiness

Status: **fixtures and runner are present; execution is unverified**. The Java
oracle has not passed in this environment.

## Prerequisite

Run the host runner with a JDK 17 installation available as `java` on `PATH`.
The script invokes `jdk.compiler` through `java -m` and uses Java 17 language
features (`record`, switch expressions), so a JRE without the compiler module
is insufficient. No Android SDK or connected device is needed for this host
runner. It does not build or typecheck the Android application.

## Invocation and scope

From the repository root:

```sh
bash Tools/player-tests/run-library.sh
```

The runner compiles `MusicLibraryFilter.java` and
`MusicLibraryFilterTest.java` with source/target 17, runs the filter oracle,
then parses `MusicLibraryDialog.java` with `PlayerJavacParse.java`. A successful
run should print the oracle assertion count and host-only projection timings;
those timings exclude Android `DiffUtil` and rendering. Record the exact output
and exit status when run. Source presence or compilation alone is not a pass.

The current modified test includes fixtures for category routing and order,
Unicode search, null metadata, empty groups, duplicate IDs, stable tied sort
keys, playlist category reset, request generations, row content equality, and
metadata-read counts. These are intended coverage, not verified results until
the runner completes successfully.

## Current environment receipt

The runner was attempted with the command above. It exited **127** at its first
`java` invocation with `java: command not found`. Therefore the oracle and the
dialog parser did not run. This is an environment blocker, not a passing test
result or an observed test failure. Install/provisioning is outside this
receipt; rerun only in an environment with the required JDK 17 executable.
