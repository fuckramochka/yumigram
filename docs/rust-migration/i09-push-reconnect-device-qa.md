# I09 — push and reconnect device QA

**Verdict: NOT RUN / NOT PASSED.** This is a controlled-device test plan and
empty receipt scaffold. It is not evidence of push delivery, reconnect
correctness, or a fixed defect. No device or live account was used to prepare
this plan. Backlog I09 depends on I08 and G09; neither dependency has a
candidate-bound executed receipt in this checkout.

## Scope and safety boundary

Exercise ordinary Android push and the existing connection engine on a
dedicated physical test device, using an isolated synthetic test account and a
second controlled sender account. Do not use an everyday user account, private
conversation, production data dump, or real message content. Use unique
non-sensitive markers such as `I09-R03-M01`; store marker IDs and timestamps
only. Do not disable platform protections, force-stop the app, clear app data,
change server behavior, suppress acknowledgements, or use a push/reconnect
bypass. Keep the device's default battery, notification and background settings
for the primary runs; any later comparison must be a separately labeled
diagnostic run with owner consent.

Run only against a named test environment and accounts authorized for QA. Keep
account identifiers in restricted evidence storage; this report should contain
opaque fixture IDs. Stop if the synthetic account, test environment, or
candidate artifact cannot be verified. Never paste credentials, FCM tokens,
private message bodies, or unredacted account identifiers into logs or this
report.

## Preconditions and fixture

Before execution, provision and record the following without recording secret
values:

| Item | Required record | Current receipt |
|---|---|---|
| Candidate | Immutable APK provenance, SHA-256, package/version/variant, signer certificate digest, ABI | `NOT AVAILABLE` |
| Source | Commit/tree, recursive submodule SHAs, toolchain and build run | `NOT RECORDED` |
| Device | Model, Android build fingerprint/API, ABI, build number, screen/battery state | `NOT AVAILABLE` — no device used |
| Test accounts | Opaque recipient/sender fixture IDs, test environment, authorization owner | `NOT PROVISIONED` |
| App state | Existing settings captured; notifications permitted; battery/background settings captured; no force-stop/data clear | `NOT RUN` |
| Clock | Device and sender clock synchronization and timezone | `NOT RECORDED` |
| Evidence | Sanitized log destination, operator, run start/end timestamps | `NOT SET` |

Use a fresh marker for every run. The sender must send exactly one marker at
the specified point and record its send timestamp. For offline cases, the
sender sends while the recipient is disconnected. Do not send repeatedly to
make a case pass. Check both the notification shade and the synthetic chat
after the observation window, then record foreground catch-up separately.

## Execution procedure

1. Verify the APK identity on device and record its SHA-256 before starting.
   Install through the supported test path without uninstalling or clearing
   data. Capture account fixture IDs and settings state.
2. Establish a foreground baseline on Wi-Fi and mobile data independently.
   Send one marker per network; record notification time and chat visibility.
3. For each idle interval below, start a new run from a confirmed connected
   state. Leave the app in the background, turn the screen off, and preserve
   normal device settings. At interval expiry, send one marker and allow up to
   two minutes for notification while keeping the app backgrounded. Then open
   the app and record whether/when the marker appears in chat.
4. Run each 10, 20, 30 and 60 minute interval separately on Wi-Fi and on
   mobile data. Repeat each case three times with fresh markers. Do not let a
   prior push receipt count as part of a later idle interval.
5. Run network transition cases with a fresh marker and a fresh idle period:
   Wi-Fi to mobile data while app-backgrounded; mobile data to Wi-Fi while
   app-backgrounded; disconnect all networking then restore Wi-Fi without
   opening the app; and disconnect/restore with the app foregrounded. Record
   network transition timestamps and whether notification or foreground
   catch-up was first.
6. For offline delivery, leave the app backgrounded and device disconnected
   for each 10/20/30/60 minute interval. Send one marker while offline, restore
   the original network without opening the app, wait up to two minutes, then
   open and record catch-up. These cases test eventual sync after reconnect;
   they do not assert that an offline push must be delivered.
7. Capture sanitized app/system diagnostics for failures, including the
   relevant interval, network, app foreground/background state and timestamps.
   Remove tokens, account IDs, message bodies and unrelated private data.
8. If media/call behavior is in scope for the same candidate, run the
   separately specified G09 scenarios and attach that receipt. I09 does not
   claim G09 coverage from a push or reconnect run.

## Required matrix

Each row is one independent run. `R01` etc. are planned IDs, not completed
receipts. Repeat each idle case three times; assign suffixes `-A`, `-B`, `-C`.

| Planned run | Idle interval | Initial / transition network | App when marker is sent | Expected observation | Result |
|---|---:|---|---|---|---|
| R01 | foreground baseline | Wi-Fi | Foreground | Notification/chat baseline timestamped | `NOT RUN` |
| R02 | foreground baseline | Mobile data | Foreground | Notification/chat baseline timestamped | `NOT RUN` |
| R03 | 10 min | Wi-Fi, no switch | Background, screen off | Notification within 2 min or explicit miss; chat checked after opening | `NOT RUN` |
| R04 | 20 min | Wi-Fi, no switch | Background, screen off | Same observation | `NOT RUN` |
| R05 | 30 min | Wi-Fi, no switch | Background, screen off | Same observation | `NOT RUN` |
| R06 | 60 min | Wi-Fi, no switch | Background, screen off | Same observation | `NOT RUN` |
| R07 | 10 min | Mobile data, no switch | Background, screen off | Same observation | `NOT RUN` |
| R08 | 20 min | Mobile data, no switch | Background, screen off | Same observation | `NOT RUN` |
| R09 | 30 min | Mobile data, no switch | Background, screen off | Same observation | `NOT RUN` |
| R10 | 60 min | Mobile data, no switch | Background, screen off | Same observation | `NOT RUN` |
| R11 | 10 min | Wi-Fi → mobile data | Background during handoff | Record handoff, notification and chat catch-up | `NOT RUN` |
| R12 | 10 min | Mobile data → Wi-Fi | Background during handoff | Record handoff, notification and chat catch-up | `NOT RUN` |
| R13 | 10 min | Wi-Fi → disconnected → Wi-Fi | Background throughout | Offline marker may arrive only after reconnection/catch-up; record stages | `NOT RUN` |
| R14 | 10 min | Mobile data → disconnected → mobile data | Background throughout | Same offline/catch-up observation | `NOT RUN` |
| R15 | 10 min | Wi-Fi → disconnected → Wi-Fi | Foreground on restore | Record reconnect and sync without background-push assumption | `NOT RUN` |
| R16 | 10 min | Mobile data → disconnected → Wi-Fi | Background on restore | Record cross-network reconnect and catch-up | `NOT RUN` |

The full 10/20/30/60 minute intervals apply to both steady-network rows and
offline cases. For transition variants R11–R16, use 10 minutes as the initial
idle interval and add 20/30/60 minute variants if any result differs or if a
repeatable failure appears. Record this adaptive coverage explicitly; do not
silently substitute the shorter transition interval for the locked idle
matrix.

## Per-run receipt

Copy one row per execution and retain sanitized logs in controlled evidence
storage. No values below are currently available.

| Run ID | APK SHA-256 | Device/build fingerprint/API/ABI | Fixture IDs | Start/end UTC | Interval/network/state | Send/notification/open/chat timestamps | Outcome/failure class | Sanitized evidence reference | Status |
|---|---|---|---|---|---|---|---|---|---|
| `—` | `—` | `—` | `—` | `—` | `—` | `—` | `—` | `—` | `NOT RUN` |

Record these outcome fields for every case, including misses:

- Notification observed: yes/no; timestamp; notification channel/permission
  state; whether notification appeared before foregrounding.
- Marker visible in chat: yes/no; timestamp; whether it appeared only after
  foregrounding; whether ordering or duplication was observed.
- Reconnect observed: timestamp or `NOT OBSERVED`; network before/after;
  sanitized app state/log reference.
- Deviations, retries, interruptions, thermal/battery changes and excluded
  runs, with the reason. A failed or incomplete run remains in the receipt.

## Interpretation and stop conditions

Notification arriving only after opening the app points to background delivery
or execution restrictions. A marker visible in-app but no notification points
to notification permission, channel or filter behavior. Failure to catch up
after opening while connected points toward update synchronization/reconnect
or another app-side handling issue. These observations classify the symptom;
they do not by themselves identify root cause.

Stop and mark the affected case `INCOMPLETE` if the app was force-stopped, data
was cleared, the network or device clock cannot be established, the APK hash
does not match the registered candidate, a non-synthetic account was used, or
logs expose private data. Do not claim a pass if evidence is missing or if
delivery was inferred from chat state without timestamps. A change in battery
optimization or background settings is a separate diagnostic configuration,
not a replacement for default-setting coverage.

## Current receipt and gate state

- Planned matrix: documented above; execution: **NOT RUN**.
- Candidate APK and SHA-256: **NOT AVAILABLE**.
- Physical device and build fingerprint: **NOT AVAILABLE**.
- Synthetic accounts/fixture: **NOT PROVISIONED**.
- Sanitized run logs: **NONE**.
- I08 network ownership candidate audit: no report/receipt identified in this
  checkout; the existing protocol and connection engine remain the baseline
  under test. No transport or cryptography rewrite is proposed by this plan.
- G09 record/call compatibility: backlog item is `NOT_STARTED`; no device
  receipt identified. It remains a separate required dependency and is not
  implied by this matrix.
- I09 decision: **NOT SATISFIED**. Keep the release acceptance entry
  `NOT VERIFIED` until the complete candidate-bound device receipt is reviewed.

## Sources reviewed

- `YUMIGRAM_RUST_BACKLOG.tsv`, I08, I09 and G09 rows.
- `Tools/QA-BACKGROUND-DELIVERY.md`, existing idle/reconnect acceptance
  guidance and its limitations.
- `docs/rust-migration/release-acceptance.md`, I09 required evidence.
- `docs/rust-migration/integrated-candidate-gate.md`, candidate artifact and
  device receipt requirements.
