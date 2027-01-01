# I02 receipt privacy fields

Crosswalk for J09/I09 candidate-bound receipts. Keep receipts useful for audit while excluding account secrets and personal content. This defines fields only; it is not permission to collect live-account data.

## Allowed receipt fields

- Artifact: APK SHA-256, package ID, version, build variant, signer certificate fingerprint, supported ABI.
- Environment: device model, Android API, build fingerprint, ABI, network class (Wi-Fi/mobile/offline), app state, UTC start/end timestamps, clock-sync status.
- Synthetic fixture: opaque fixture label, synthetic owner alias (for example `recipient-A`), case ID, run/repeat number, synthetic marker alias, marker send/receive timestamps, expected/observed outcome.
- Lifecycle: opaque account slot alias, synthetic owner alias before/after, transition label (switch/logout/relogin), callback disposition (accepted/rejected/cancelled), storage/effect outcome. Do not publish raw Telegram user IDs.
- Diagnostics: event category, redaction check result, log artifact digest, reviewer and disposition. Retain sanitized excerpts only when necessary.

## Never place in a shared receipt

- Passwords, auth/session keys or tokens, phone numbers, Telegram user IDs, recipient/sender handles, FCM/Huawei push tokens, private keys, signing credentials, or raw request/response payloads.
- Message text, contact names, private chat IDs, wallet secrets, raw database contents, unredacted Android logs, or unsanitized `logs.zip`/crash bundles.
- Stable hashes of real account identifiers. Hashing a low-entropy identifier does not make it safe to publish.

## Handling rules

Use authorized synthetic accounts only. Keep the mapping from opaque aliases to test accounts in the approved restricted QA system, never in this repository. Redact before copying logs; record the redaction check and sanitized artifact digest. Preserve failures and misses using only the allowed fields. Bind all receipts to one exact APK digest, and keep candidate identity separate from synthetic account aliases.

I09 already requires opaque fixture IDs and forbids credentials, account identifiers, message bodies, and raw private logs. This adds explicit lifecycle receipt aliases because I02's slot-reuse and stale-callback gates need distinguishable synthetic owners. J09 requires same-digest evidence; this schema preserves that binding without exposing account identity. No sensitive source material or account data was inspected.
