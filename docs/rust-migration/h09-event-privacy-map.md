# H09 diagnostic event and privacy map

Status: source mapping against the I02 receipt schema. This is not runtime proof and does not authorize collection of live-account data. No log contents, account data, plugin directory contents, or raw diagnostic artifacts were inspected.

## I02 field rule

The allowed receipt schema is defined in `i02-receipt-privacy-fields.md`. For diagnostic evidence, retain only the artifact identity (APK SHA-256, package/version/build variant/signer fingerprint/ABI), environment fields (device/API/build fingerprint/network class/app state/UTC bounds/clock sync), synthetic fixture aliases and outcomes, and diagnostic category/redaction result/artifact digest/reviewer disposition. Use synthetic marker aliases only. Never copy real account IDs, stable hashes of account IDs, credentials, tokens, message/content payloads, raw databases, unsanitized logs, or raw request/response bodies into this receipt.

The table distinguishes fields that may be written into a sanitized I02 receipt from fields that belong to a separate local flow and cannot be assumed safe. “Not established” means source inspection alone does not demonstrate the emitted or saved bytes.

## Event and export crosswalk

| Source path / event | I02-safe receipt fields | Exclude from the receipt and sanitized diagnostics | Source evidence and status |
| --- | --- | --- | --- |
| `YumiDiagnostics` event store, including `PLUGIN_ERROR`, updater enums, and settings-index errors | Event category (enum only), synthetic case/fixture alias, UTC event/run bounds, enabled/disabled app state, expected/observed outcome, redaction check, exact APK identity, sanitized artifact digest and reviewer disposition | Arbitrary event details, plugin name/path/payload, exception message, URL, account identifiers, message text, raw FileLog lines | Store API accepts enum events; default disabled, bounded TTL/cap, and fatal stack coordinates are described in the H09 evidence audit. Runtime persistence/export bytes remain unverified. |
| Settings plugin-index `PLUGIN_ERROR` (`YumiSettingsActivity.recordPluginIndexFailure`) | `PLUGIN_ERROR` category; synthetic settings fixture label; pass/fail outcome; artifact/environment identity | The adjacent `FileLog.e(message)` output; setting values or backup contents; plugin metadata/path and any dynamic failure detail | Source has fixed-message callsites and diagnostics enum record, plus a separate settings backup route. Neither route has a synthetic sentinel runtime receipt. Settings backup content is governed by H03/H08 and is not a diagnostics receipt. |
| Plugin engine, UI, adapter, and `PluginTestSession` errors | For event-only diagnostics: enum category and synthetic fixture/outcome only. For test-session evidence: synthetic fixture ID, app/API/SDK identity and redaction/digest disposition if sanitized | Plugin IDs/versions unless deliberately sanitized for a separate test-session receipt; hook/request data, exception text, paths, event detail, raw JSONL or report bytes | `PLUGIN_ERROR` callsites exist in `PythonPluginsEngine`, `PluginTestSession`, `UniversalFragment`, and `UniversalAdapter`. `PluginTestSession` has a distinct opt-in recording and export format; do not label it the event report or treat it as I02-safe without redaction evidence. |
| Updater enum events (`CHECK_FAILED`, `DOWNLOAD_FAILED`, `DOWNLOAD_RANGE_FALLBACK`, `APK_VERIFIED`, etc.) | Enum category, synthetic updater fixture/case ID, synthetic expected/observed outcome, artifact/environment identity and sanitized digest | Release URL, query/token, response body, exception text, file path, raw callback text or FileLog/logcat lines | Enum recording is bounded and carries no URL/message by its event API. Separate FileLog exception paths and localized error callbacks can contain dynamic strings; source does not prove they are scrubbed. |
| Diagnostics screen text export | Artifact/environment identity, category and allowed timestamp, synthetic fixture/outcome, redaction check, digest and reviewer disposition; include only fields explicitly allowed by I02 | Raw exported preview/bytes until checked; arbitrary event details; exception messages; private paths; unsanitized OS or fatal details; account IDs or plugin payload | Activity preview/save path is distinct from `FileLog`; source describes event/build/API/ABI/style, fatal class/method/line, and optional scalar OS history fields. Actual SAF output bytes and provider failures have no runtime receipt. |
| Legacy `FileLog` and `ProfileActivity.sendLogs` (`logs.zip`) | Only a post-redaction check result, synthetic fixture ID, archive digest, artifact/environment identity, and reviewer disposition; sanitized excerpt only if necessary | Raw log lines, throwable messages/stacks, logcat, plugin/network/MTProto traces, malformed database files, raw `logs.zip`, email attachment before redaction | `FileLog` can serialize exception text/frames; `sendLogs` archives log and malformed-database locations for a chooser handoff. This is a separate legacy support route and is not made safe by diagnostics opt-in. No archive inventory or scrub receipt exists. |
| Settings backup export | If needed for evidence, record only synthetic fixture label, export action outcome, redaction result, and digest of a sanitized artifact | Settings JSON and values, credentials/tokens or other secrets, raw backup bytes | `YumiSettingsRegistry.exportBackup()` is a distinct JSON document flow. Its contract is outside H09 and must not be merged into an event/diagnostics export. |

## Receipt template

Use this compact record for each synthetic export check:

```text
artifact: APK SHA-256=<digest>; package/version/variant=<values>; signer fingerprint=<fingerprint>; ABI=<value>
environment: device/API/build fingerprint=<values>; network class=<wifi|mobile|offline>; app state=<value>; UTC start/end=<values>; clock sync=<status>
fixture: opaque case=<case>; synthetic owner=<alias if needed>; run=<n>; marker alias=<synthetic-only>
path/category: <diagnostics event | plugin session | updater | FileLog support archive | settings backup>
expected/observed: <sanitized outcome>
redaction: <pass|fail|not run>; sanitized artifact digest=<digest or none>; reviewer/disposition=<opaque reviewer and result>
```

Do not place fixture-to-account mappings, real account data, or raw artifacts beside this record.

## H09 evidence still required

- Capture exact saved diagnostic-export bytes from a disposable Android fixture and show that only I02 fields plus explicitly bounded diagnostic fields appear.
- Exercise synthetic `PLUGIN_ERROR` and updater failures with unique markers in exception messages, URLs, payloads, paths, and callback text; inspect event export, FileLog, logcat, and callback/UI as separate sinks.
- Inventory synthetic `logs.zip` contents and verify scrub/redaction before retaining any archive digest or excerpt. The email chooser is not evidence that the archive is sanitized.
- Exercise settings backup separately with synthetic secret-like values under its H03/H08 contract; do not attach raw settings JSON to this map.
- Bind every receipt to an exact APK SHA-256 and record redaction results. Until then, the classifications above are source-level boundaries, not runtime privacy guarantees.
