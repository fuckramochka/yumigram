# E03 — deterministic replay record schema

**Disposition: schema proposal only.** The current `ProfileGiftOrbit` source offers callable hooks, but there is no built same-package driver, golden record, Rust differential, or device receipt. This file describes the record shape to use when that harness is implemented.

## Record envelope

One file contains one replay case. Preserve the supplied command order; never sort commands or satellite IDs during serialization.

```json
{
  "schema": "e03-profile-gift-orbit-replay-v1",
  "case": "stable-short-id",
  "source": {
    "class": "org.telegram.ui.Stars.ProfileGiftOrbit",
    "git_head": "<exact source commit>",
    "fixture_adapter": "<test adapter revision>"
  },
  "units": { "distance": "dp", "time": "seconds", "angle": "radians", "velocity": "dp/second" },
  "numeric": { "encoding": "java-roundtrip-decimal", "non_finite": "tagged-string", "comparison_profile": "e03-default-v1" },
  "initial": { "environment": {}, "seed_state": null },
  "commands": [],
  "checkpoints": []
}
```

`git_head` must identify the exact Java source used to produce a golden. Keep fixture-adapter revision separate from the app revision. The schema tag and comparison profile are versioned; changing snapshot fields, tolerance, normalization, or pulse handling requires a new version.

## Initial environment and optional state seed

`initial.environment` records every public input and every test adapter override used before the first command:

| Field | Required representation |
|---|---|
| `centerX`, `centerY`, `scale`, `avatarRadius` | Java doubles, encoded as round-trip decimal strings or JSON numbers guaranteed to preserve the same binary value. |
| `minX`, `minY`, `maxX`, `maxY` | Same double representation; include defaults explicitly. |
| `cruise`, `direction` | Record through an adapter-visible capture even though the fields are private. |
| `satellites` | For ordinary cases, initialize using `setIds` and commands. For state-boundary cases, an adapter may seed fields directly; include a full per-ID satellite seed and mark `seed_kind: "test-only-state"`. |
| `touch`, `holdingId`, `holdSince`, `translationX/Y`, `lastTranslationX` | Record only when a test-only state seed uses an active gesture. Normal cases should reach those values through the public interaction hooks. |
| `crowd`, `groove`, `throb` | Record only for direct state-seeded cases; otherwise let commands produce them. |

Each satellite seed is keyed by stable `id` and includes `index`, `ringIndex`, `angle`, `speed`, offsets and offset velocities, grow and velocity, pop sentinel/time, pull and velocity, screen velocity/last position/`hasLast`, squash, x/y/z/radius/restRadius, held, jelly and velocity, glow, liquid, launched, presence and velocity, and leaving. Seeded private state is for boundary probes only; default parity traces should create state through the normal hooks.

## Commands

Encode every call as `{ "seq": integer, "op": string, "args": object }`. `seq` starts at zero, increments by one, and is unique within the case.

| `op` | Required args |
|---|---|
| `set_ids` | `ids` in caller order; `appear`. |
| `set_cruise` | `cruise`. |
| `hit` | `x`, `y`; checkpoint includes the returned satellite ID or null. |
| `grab` | `satellite_id`, `now`. |
| `start_spin` | none. |
| `drag` | cumulative `tx`, `ty`. |
| `release` | `tx`, `ty`, `vx`, `vy`, `now`, `reduce_motion`; checkpoint includes the integer event result. |
| `cancel_touch` | none. |
| `set_environment` | Explicit field/value pairs changed before a frame, including center/scale/bounds/avatar radius. |
| `step` | `raw_dt`, `now`, `reduce_motion`, and `pulse` record described below. |
| `snapshot` | none; emits state without mutating it. |

Commands must capture queries and their return values too: `hasTouch`, `isSpinning`, `holdingId`, `find(id)`, and `isMoving`. Replaying only final state would miss a different event result, lookup, or early satellite removal.

## Pulse record

For `step`, encode one of:

```json
{ "mode": "none" }
{ "mode": "zero" }
{ "mode": "controlled", "on": 0.0, "beat": 0.0, "bass": 0.0, "energy": 0.0,
  "ripple": { "mode": "not-called" } }
{ "mode": "controlled", "on": 1.0, "beat": 0.4, "bass": 0.2, "energy": 0.7,
  "ripple": { "mode": "sample-table", "samples": [{ "delay": 0.0, "value": 0.0 }] } }
```

When the controlled case reaches `ProfileMusicPulseSource.ripple(delay)`, the adapter must record the exact delay/value pair or use a test seam that makes ripple deterministic. The current public pulse fields allow setting `on` and music values, but no deterministic beat-history injection hook was found. Do not report music-ripple parity from a pulse fixture that leaves history uncontrolled. Pulse-free cases can pass `null`.

## Checkpoint snapshot

After each mutating command and every `step`, emit one checkpoint containing `seq`, operation result, aggregate state, and satellites in engine-list order. Preserve IDs and order explicitly.

Aggregate fields: satellite ID order; touch mode; holding ID; hold start; direction; cruise; crowd; groove; throb; translation/last translation; `hasTouch`, `isSpinning`, and `isMoving`.

Per-satellite fields: `id`, `index`, `ringIndex`, `angle`, `speed`, `ox/oy/oz`, `ovx/ovy/ovz`, `grow/growVelocity`, `pop`, `pullX/pullY`, `pullVX/pullVY`, `vx/vy`, `lastX/lastY/hasLast`, `squashX/squashY`, `x/y/z`, `radius`, `restRadius`, `held`, `jelly/jellyVelocity`, `glow`, `liquid`, `launched`, `presence/presenceVelocity`, and `leaving`.

Also emit the public/query result associated with the command (hit/find ID, release event code, booleans). If the visual caller computes draw order, record that as a separate wrapper checkpoint keyed by ID; do not substitute renderer sorting for engine list order.

## Numeric and ordering rules

- Serialize finite doubles with a representation that round-trips to the same Java double; encode `NaN`, positive infinity, and negative infinity as tagged strings because JSON numeric values cannot represent them reliably. Preserve negative zero if it occurs.
- Compare exact integers, booleans, IDs, ring indices, event results, removal decisions, and array order exactly. Compare floating-point fields with a field-specific tolerance profile justified by Java/Rust operation order. Do not globally round snapshots.
- Keep Java's evaluation order and explicit-Euler update sequence. Do not replace the captured output with a mathematically equivalent closed-form spring result.
- A zero/negative `raw_dt` produces a checkpoint but does not advance the `step` springs. NaN is not sanitized by the current `Math.min/Math.max` expression, so encode and test it as an explicit edge case, not as an assumed clamp.
- Include `now` in every relevant command: pop and tap timing depend on it. Never read wall clock from the driver.

## Harness boundary and evidence still missing

Implement the Java adapter in `org.telegram.ui.Stars`, where package-private constructors/helpers and fields are reachable, or add a narrowly scoped test-only snapshot seam. It should call the current engine hooks and serialize the schema without Android `MotionEvent`, rendering, visibility, or account-owner behavior. Keep those wrapper assertions as separate device/instrumentation receipts.

This schema does not claim that any case is captured or that a golden exists. E03 still needs source-pinned Java records, a Rust candidate/driver using identical inputs, per-field comparisons, and separate Android receipts for pointer dispatch, cancellation, lifecycle, accessibility, and rendered behavior.
