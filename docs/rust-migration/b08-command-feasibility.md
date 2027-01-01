# B08 — command feasibility in this checkout

**Disposition: SOURCE-ONLY / NO ELF OR APK INSPECTION.** This note checks command prerequisites from `abi-16kb-audit.md` against the current host PATH and artifact tree. It does not build or inspect an APK.

## Availability observed

| Command | Host observation | Consequence |
|---|---|---|
| `readelf` | `/usr/bin/readelf` | Generic ELF metadata can be inspected if an ELF file is provided. No ELF was inspected here. |
| `addr2line` | `/usr/bin/addr2line` | Generic symbolization tool is present, but no matching symbols or validated offsets are available. |
| `llvm-readelf` | Missing | The exact NDK recipe in the B08 report cannot run as written. |
| `llvm-addr2line` | Missing | The NDK symbolization recipe cannot run as written. |
| `zipalign` | Missing | `zipalign -c -P 16 -v 4 …` cannot run on this host. |
| `unzip`, `zipinfo` | Missing | The suggested shell commands for APK listing/extraction cannot run as written. |
| `apksigner` | Missing | No local Android Build Tools installation was found through PATH. |
| `adb` | `/usr/bin/adb`; `adb devices -l` is empty | The device page-size/install/native-load smoke has no attached target. |
| `java`, `gradle` | Missing | No local Gradle build or variant-task enumeration is available through these commands. |

The workspace also has no `TMessagesProj/build/outputs/native-debug-symbols` directory and no APK files under the inspected build outputs. These absences prevent artifact work regardless of the available generic ELF tools.

## Command-by-command review

The commands in `abi-16kb-audit.md` are appropriate as future receipt templates, with these prerequisites and limits:

1. `./gradlew :TMessagesProj:tasks --all` and `./gradlew :TMessagesProj:assemble<Variant>` need a JDK and the wrapper's Gradle distribution, Android SDK/build-tools, NDK/CMake, and initialized source inputs. Java is currently missing. The variant placeholder must be replaced using source-supported/published variant evidence.
2. `zipalign -c -P 16 -v 4 path/to/app.apk` needs Android Build Tools `zipalign` and the exact APK. Neither is present. A successful check would cover ZIP entry alignment; it would not prove every ELF `PT_LOAD` segment is compatible.
3. Listing `lib/<abi>/*.so` via `unzip -Z1` needs `unzip` and an APK. Both are absent. The candidate path is a recipe, not observed APK contents.
4. `llvm-readelf -h -n -d -lW extracted/lib.so` needs the pinned NDK host binary and each extracted packaged library. `llvm-readelf` and the APK/ELFs are absent. Generic `/usr/bin/readelf` exists, but substituting it would change the tool identity and still cannot create missing artifact evidence.
5. `adb shell getconf PAGESIZE` needs an attached Android device or configured emulator. `adb` is present but lists no devices, so the 16 KB runtime check cannot run.

## Receipt still required

For a later exact variant, retain APK SHA-256 and provenance; enumerate every packaged ABI/library; run Build Tools `zipalign` in 16 KB mode; inspect every ELF header, GNU build ID, dependencies, and load-segment alignment with the pinned NDK tool; and attach output/tool versions to that same APK identity. Then record `getconf PAGESIZE`, install/launch/native-load results from an actual 16 KB environment. Current source linker flags and generic host tools do not substitute for these receipts. No APK/ELF was opened and no build command was run for this audit.
