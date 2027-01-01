# H03 — backup validation evidence audit

Status: **PARTIAL / NOT INTEGRATED**. The Java parser is still the only identified schema authority; no Rust validator or backup-flow change is proposed by this audit.

## What current artifacts establish

- `backup-validation-candidate.md` identifies `YumiSettingsRegistry.parseBackupData` / `BackupData` as the source oracle and describes schemas 1–11, bounded fields, and a read-only candidate boundary.
- `Tools/check_removed_privacy_settings.py` can extract and execute a subset of the production parser and its helpers against synthetic JSON when `HOST_JUNIT_CLASSPATH` supplies `org.json`. The candidate note says no result is claimed because that dependency is unavailable. Even with it, this is parser-subset evidence, not a full export/import flow or atomic restore proof.
- `Tools/check_yumior_backup_lifecycle.py` is a lifecycle check with a stub parser, so it does not establish backup schema acceptance.
- H02's `plugins-pysdk/tools/check_engine_contract.py` checks Python/Kotlin plugin method-name coverage. H04's `check_h04_source_compat.py` checks source declarations, selected overload type mappings, hook argument order, and fixture shape. H05's `check_h05_synthetic_compat.py` checks synthetic fixture metadata/lifecycle hook presence and overload counts. These plugin preflights do not exercise backup parsing, Java storage, DEX, or runtime behavior; their checks must not be counted as H03 evidence.

## Evidence still required for H03

1. Supply the host `org.json` dependency and capture the exact-source checker command, version, and exit result; label its scope as parser-subset only.
2. Build a synthetic differential corpus from the Java oracle for each accepted schema version (1–11), current full export shape, absent optional sections, retired/unknown keys, wrong types, malformed nested values, ownership/order mismatches, and every size/count/range boundary.
3. Compare any proposed Rust preflight against those Java outcomes. Keep it read-only and verify that rejected payloads cannot reach apply.
4. Separately exercise Java export, preview, confirmation, and apply with synthetic state, checking values and account/owner isolation before and after restart. H03 validation alone cannot prove multi-store crash consistency; that remains an H08/J07 device gate.
5. Record exact candidate APK identity and device receipts before claiming integrated compatibility. No such artifact or device result appears in the reviewed H03 evidence.

## Disposition

H03 remains an oracle/boundary audit. Do not introduce a second schema parser until the differential corpus exists. Keep backup apply in the current Java owner; do not infer parity from H02/H04/H05 plugin source checks or their synthetic fixtures. No tests were run for this audit.
