# I02 static receipt lint rules

Proposal for a future checker over receipt schemas and sanitized receipt files. Rules validate field names and placeholder patterns only; they must never open secret stores or inspect live account data.

## Required checks

1. Require artifact binding fields: `apk_sha256`, `package_id`, `version`, `variant`, `signer_fingerprint`, and `abi`.
2. Require run context: `case_id`, `run_id`, UTC start/end, device model/API/build fingerprint, network class, app state, and observed outcome.
3. For account lifecycle cases, require opaque aliases (`fixture_alias`, `owner_before`, `owner_after`), transition and callback disposition. Reject raw account slot values unless represented as an explicitly synthetic alias.
4. Require a redaction result and, when a sanitized log artifact is attached, its digest. Receipts must distinguish `not_run`, `blocked`, `failed`, and `passed` rather than treating missing evidence as pass.
5. Ensure every receipt in one release bundle uses the same `apk_sha256`; flag mismatches and missing digests.

## Forbidden schema keys and content patterns

- Keys matching case-insensitively: `password`, `auth_key`, `session_key`, `token`, `phone`, `user_id`, `account_id`, `username`, `handle`, `message_body`, `chat_id`, `private_key`, `wallet_secret`, `database_dump`, `raw_log`, `logs_zip`.
- Values resembling phone numbers, long bearer/hex/base64 secrets, Telegram user IDs, push tokens, private key blocks, or message payload fields.
- Stable account-ID hashes or reversible encodings. Opaque aliases must be generated for the QA fixture and have no mapping in repository artifacts.
- Unredacted log attachments, database exports, request/response payloads, or identity-bearing filenames.

## False-positive handling

Allow field names only through a small reviewed exception list for synthetic fixtures, such as `synthetic_user_id`, where values are generated test-only IDs and never linked to real identities. Exceptions must include a reason, owner, and expiry. Do not allow generic `token` exceptions; use labels such as `token_present: true` when presence alone is the evidence.

## Safe checker boundary

The future checker should parse declared receipt JSON/YAML/Markdown tables in a designated evidence directory, normalize keys, scan scalar values and attachment names, and report file/field names without echoing matched values. It should not read environment variables, home directories, key stores, APK internals, raw logs, or account data. It must not upload or alter artifacts. A passing lint result means only that the receipt shape passed static privacy lint; it does not prove the source log was fully redacted or that I02/J09 passed.
