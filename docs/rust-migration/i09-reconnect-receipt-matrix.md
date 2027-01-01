# I09 reconnect and account-lifecycle receipt matrix

**Status: NOT RUN / NOT SATISFIED.** This is a source-to-receipt map, not a
result. It does not authorize a network change. The I09 push/reconnect plan
already defines R01–R16; the rows below add ownership and privacy-safe
assertions, plus lifecycle cases that must be separately identified if run.

## Scenario matrix

| Case | I09 row(s) / transition | Source owner to observe | Privacy-safe assertion | Evidence status |
|---|---|---|---|---|
| Foreground push baseline | R01 Wi-Fi, R02 mobile | `GcmPushListenerService` and `PushListenerController` for push entry; `NotificationsController` for displayed notification; `MessagesController` for chat catch-up | For one fresh synthetic marker alias, record send, notification, and in-app visibility timestamps separately. Store only opaque fixture/marker aliases and notification outcome; no token, account ID, body, or raw log. | NOT RUN |
| Locked background idle | R03–R10; Wi-Fi/mobile at 10/20/30/60 min | Same push/notification owners; `AccountInstance` supplies account-scoped controller access; `ConnectionsManager` and existing Rust MTProto engine own reconnect/transport path | Per independent run, record whether notification arrived before foregrounding, whether the marker appeared after opening, ordering/duplicate outcome, and explicit miss. A chat catch-up does not count as a notification. | NOT RUN |
| Wi-Fi ↔ mobile handoff | R11/R12 | `EngineHost.setNetwork` receives process-wide network changes; `ConnectionsManager` retains per-account request policy; Rust MTProto engine retains transport/session ownership; push service remains notification ingress | Record before/after network class and transition/reconnect timestamps, then notification and foreground catch-up separately. Do not claim that a network notification proves successful push or message sync. | NOT RUN |
| Offline then restore | R13–R16 | `EngineHost`/Rust engine for connectivity state and reconnect; `ConnectionsManager` for account-scoped requests; `MessagesController` for in-app catch-up | One marker sent while offline; record restore, notification and catch-up stages. Offline push is not required for pass: preserve whether the marker appears after reconnect/open and whether duplicates or ordering changes occur. | NOT RUN |
| Rotation during background/reconnect case | Supplemental `L-ROTATE` (distinct from R01–R16) | The registered current Activity/fragment owns view recreation; `AccountInstance` and its scoped controllers remain the account access path; `MessagesController` owns updates consumed by the screen | With a synthetic owner and one marker, record screen recreation plus whether notification/catch-up is lost, duplicated, or applied to the still-current owner. Record only `rotation` and opaque run/owner aliases, not screen contents or user IDs. Bind to same APK/device receipt. | NOT RUN |
| Account switch while work is pending | Supplemental `L-SWITCH` | `AccountInstance` selects slot-scoped controllers; `UserConfig` exposes current user; `ConnectionsManager` owns per-account request policy; `MessagesController`/storage owners apply effects | Record opaque before/after slot and synthetic-owner aliases, pending marker alias, and callback disposition (`accepted`, `rejected-stale`, `cancelled`). Assert the old owner's event does not mutate/show data under the new owner. Do not publish raw IDs. | NOT RUN |
| Logout, relogin, and slot reuse | Supplemental `L-REUSE` | `UserConfig` logout/current-user state, `AccountInstance` slot access, `ConnectionsManager` request/connection cleanup, `MessagesStorage` effect queue | Bind old/new synthetic owners to opaque aliases and record cleanup plus any late callback's disposition. Assert no old-owner marker is shown or stored for the new owner. Slot equality alone is not proof of owner equality; record owner-alias transition and any available generation/token decision. | NOT RUN |

The additional lifecycle rows are explicitly supplemental. They do not alter
the defined R01–R16 workload, its repeat counts, or the G09 dependency. Any
rotation or account-reuse run must use the same authorized synthetic fixture,
normal platform protections, and a registered exact candidate APK.

## Receipt fields

Each executed row needs:

- `case_id`, `run_id`, repeat suffix, source commit/tree, exact APK SHA-256,
  package/version/variant/signer/ABI, device fingerprint/API/ABI.
- Opaque test-environment, recipient/sender, owner, and marker aliases; no
  mapping from aliases to real accounts in this repository.
- Start/end UTC, clock-sync result, initial/transition network class, app
  foreground/background state, notification permission/channel state, and
  screen/rotation transition label where applicable.
- Send, network-change, reconnect, notification, open, and chat-catch-up
  timestamps as distinct events; observed/missed/duplicate/out-of-order
  disposition; callback disposition for lifecycle cases.
- Sanitized evidence digest/reference, redaction check, operator/reviewer,
  deviations, and terminal status (`PASS`, `FAIL`, `INCOMPLETE`, `NOT RUN`).

Never include credentials, FCM/Huawei tokens, phone numbers, Telegram user IDs,
handles, message bodies, raw database contents, stable hashes of real account
IDs, or unredacted private logs. Preserve misses and failures with the same
privacy boundary as successful runs. A digest must identify sanitized evidence
only and remain bound to the exact APK SHA.

## Current owner and gate boundary

The Rust MTProto engine remains the transport/session owner. `EngineHost`
handles shared network-change notification, while `ConnectionsManager` keeps
account-specific request policy and routes work by account slot. Android push
services and notification/UI owners remain in the delivery and display path.
The inspected ownership APIs do not by themselves prove a shared
logout/relogin generation fence, so account-reuse safety needs an explicit
candidate-bound observation at the effect/UI application boundary.

I09 remains **NOT RUN / NOT PASSED**: no candidate APK bytes/digest, physical
device receipt, provisioned synthetic accounts, reconnect trace, or sanitized
logs are available. The matrix cannot establish behavior until receipts for
the applicable cases are reviewed against the same candidate digest.

Sources: `i09-push-reconnect-device-qa.md`,
`i09-network-qa-execution-readiness.md`, `i08-no-slice-crosswalk.md`,
`i02-receipt-privacy-fields.md`, `TMessagesProj/src/main/java/org/telegram/messenger/PushListenerController.java`,
`GcmPushListenerService.java`, `AccountInstance.java`, and the network/owner
APIs mapped by I08.
