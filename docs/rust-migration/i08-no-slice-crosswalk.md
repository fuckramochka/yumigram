# I08 — no-slice evidence crosswalk

**Disposition: no new Rust network slice is justified at this checkpoint.** This is a source/document audit only. No network tests, MTProto engine tests, device flows, or profiling were run.

## Current ownership

| Responsibility | Current owner / source proof | I08 consequence |
|---|---|---|
| MTProto transport and sessions | Rust engine `jni/mtproto-engine`, called through `EngineHost`; `tgnet/ENGINE.md` says tgnet has no sockets/handshakes/container stack. Engine owns message IDs, containers, acks, salts, pings, reconnection, temporary keys/PFS and initConnection. | Transport rewrite or second session owner duplicates the existing owner and is outside an I08 optimization slice. |
| Per-account request and response policy | `ConnectionsManager` in `ConnectionsManagerEngine.cpp` owns queue/admission, DC and permanent-key state, and caller-visible `processRequestResult` policy. Each account has its own manager/session state; `EngineHost::owners` maps each session handle to `instanceNum`. | Any pure computation would need an oracle that preserves account/DC/session mapping and would return a decision only. It cannot take over request execution or effects. |
| Process-wide network change | `EngineHost::setNetwork` deduplicates identical known `(available,type)` state, updates the shared state, tells the engine availability, and resets connections on available-after-offline or available type change (`EngineHost.cpp:100-114`). `ConnectionsManagerEngine.cpp:733` funnels changes to the host. | A three-way pure classifier (`ignore`, `update-only`, `update-and-reset`) is the only concrete small seam found. It has no measured cost, documented defect, or differential fixture; extracting it into Rust adds bridge/runtime surface without shown value. Keep it in C++. |
| User/account context | `ConnectionsManager` routes each callback to `getInstance(instanceNum)` on that account’s network thread (`EngineHost.cpp:120-157`). `security.md` warns a slot alone does not prove stable user ownership after logout/relogin; new async work needs owner ID plus generation and revalidation at effect commit. | Any future projection must take explicit immutable account/owner/generation context and return values only; callbacks, request result, storage, and network effects remain with the existing owner. The current I08 candidate has no such adapter or owner ticket. |
| Platform and user policy | Android Java and existing C++/tgnet path handle network notifications, push/Doze/background behavior, DNS-over-HTTPS backup addresses, proxy policy, request cancellation and result handling; `tgnet/ENGINE.md` documents the boundaries and prior emulator scenarios. | Source-defined behavior is not proof of today’s device interoperability. Preserve it and test it before any candidate rollout. |

## I09 crosswalk

`i09-push-reconnect-device-qa.md` is a test plan, not a result: it explicitly says I08/I09/G09 dependencies are incomplete, accounts are `NOT PROVISIONED`, and every listed row is `NOT RUN`. It proposes foreground Wi-Fi/mobile baselines, locked/background 10/20/30/60-minute observations, both Wi-Fi/mobile handoffs, offline/restore, process/background conditions and foreground catch-up. It separately excludes G09 record/call coverage and prohibits assuming notifications imply MTProto delivery.

Therefore I09 supplies future acceptance scenarios for the existing path; it does not establish an I08 symptom, authorize a transport change, or satisfy a no-regression gate. Before I09 execution, its own preconditions require an exact APK identity, disposable authorized sender/recipient fixtures, notification permission/channel state, device/build facts, timestamped non-sensitive markers and sanitized logs. No live accounts/device tests were performed for this crosswalk.

## Threshold for reopening a Rust slice

Reopen I08 only when **both** conditions are met:

1. A concrete correctness defect or release-like profiling result identifies a bounded pure computation in the actual call path, with an end-to-end target metric and predeclared acceptance threshold. A trivial predicate with no cost or bug evidence does not meet this bar.
2. A differential oracle and owner-approved batch boundary demonstrate the exact legacy contract, with bridge-inclusive and whole-scenario measurement showing useful improvement beyond noise and no material regression.

At that point, keep Rust limited to a pure transform/projection/retry calculation/event normalization in the existing `tgrust` runtime. The existing Rust engine remains the sole transport/session owner; C++/Java keep account/session lifecycle, callback thread, cancellation, retry/error effects, proxy and platform behavior. Require explicit owner ID/generation checks, synthetic/local fixtures, supported ABI review, rollback path and Wave 8 security review. No second transport, crypto, wire/auth, key manager or server-timing policy is permitted by the current plan.

## Decision record

- **Rust candidate:** none approved or selected.
- **Smallest identified seam:** `EngineHost::setNetwork` change classifier; retained in C++ pending a concrete bug/profile signal.
- **Current owner:** Rust MTProto engine for sessions/transport; account-specific `ConnectionsManager` for request policy and event application; process-wide `EngineHost` for engine lifecycle and shared network notification.
- **I09 evidence:** scenarios documented, all unrun; not evidence that network paths passed or failed.
- **Gate:** no I08 Rust implementation or rollout until the threshold above and Wave 8 gates are met.

## Sources

`TMessagesProj/jni/tgnet/EngineHost.h`; `EngineHost.cpp`; `ConnectionsManagerEngine.cpp`; `tgnet/ENGINE.md`; `docs/rust-migration/network-ownership-candidate.md`; `docs/rust-migration/security.md`; `docs/rust-migration/inventory-existing-rust.md`; `docs/rust-migration/i09-push-reconnect-device-qa.md`; `YUMIGRAM_RUST_MASTERPLAN.md` §15.
