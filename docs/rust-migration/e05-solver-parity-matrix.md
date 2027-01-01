# E05 — ProfileGiftOrbit solver parity matrix

**Status: PLAN ONLY / NOT VERIFIED.** This matrix targets `org.telegram.ui.Stars.ProfileGiftOrbit` and the isolated `yumi-core/src/geometry.rs` candidate. It defines the exact inputs and frame outputs needed for a future differential oracle; no oracle, solver candidate, app wiring, or test run is claimed here.

## Scope boundary

`geometry.rs` currently implements only `ring_index(gift)` and stateless `ring_point(ring, angle, scale, center_x, center_y)`. Its two local checks are not Java differential checks. The Java reference also owns formation, interaction, dynamics, collisions, presence, and visual state. `Components/yumior/YumiorOrbitPhysics` is a different surface with distinct constants and behavior; its results cannot stand in for ProfileGiftOrbit evidence.

## Required input record

Each replay case must serialize a deterministic initial state and ordered event stream. Use stable IDs and explicit values, never object identity or map iteration order.

| Input group | Required fields |
|---|---|
| Environment | `centerX`, `centerY`, `scale`, `avatarRadius`, `minX/minY/maxX/maxY`, `reduceMotion`, `cruise`, `direction`, `now`, and pulse sample (`on`, beat, bass, energy, plus deterministic ripple samples). |
| Satellites | Ordered `(id, index, ringIndex, angle, speed)` plus all dynamic fields for state-seeded replays: offsets/velocities, grow, presence, held/leaving/launched, pull, squash, jelly, glow/liquid, and pop start. |
| Events | Frame timestamp/raw dt; `setIds(ids, appear)`; cruise changes; hit/grab/spin; drag translation; release translation and velocity; cancellation; reduce-motion/pulse changes. Keep event order exact. |
| Numeric policy | Java double inputs and output encoding, explicit NaN representation for unset `pop`, and comparison tolerance. Preserve Java branch/order semantics; do not normalize angles or reorder IDs unless the reference does so. |

## Differential cases and outputs

| Case family | Inputs to vary | Compare after each operation/frame |
|---|---|---|
| Ring constants / assignment | Gift indices 0–8; exact three ring tuples. | `ringIndex`, selected ring tuple. The current candidate covers this narrow slice only. |
| Point projection | Every ring; angles `0`, `±π/2`, `π`, `2π`, negative and oblique angles; scales `0`, `<1`, `1`, `>1`; translated centers. | `(x,y,z)` from Java ring point vs Rust point, with explicit tolerance. Include unnormalized angles because this method accepts raw angles. |
| Extent and layout | Ring geometry, center, scale. | `ringsExtent` half-width/height as f32 outputs, including 36 sample points and per-ring drop margins. |
| Formation | 0/1/2/3/4/8+ satellites; gaps, equal angles, wrap-boundary angles; both directions; held and leaving members. | Ordered member IDs, phase/lag for each ID, crowd target/value, and any state after `step`. Include stable tie ordering. |
| Time integration | `rawDt`: negative, zero, small, exactly `1/30`, and larger; repeated partitionings of the same elapsed time. | Every satellite dynamic state and public output per frame. Verify dt clamp, exponentials, and operation order. Do not assume partition invariance where Euler integration makes it false. |
| Cruise / spin | Cruise zero/positive/negative, direction flips, touch spin, release fling at below/at/above speed clamp. | Per-satellite speed/angle, direction, `isMoving`, and ring poses. |
| Grab / drag / release | Hit inside/outside reach, avatar occlusion, depth ties, hold and short tap thresholds, drag at/beyond bounds, release tangent/perpendicular/high velocity. | Hit/holding IDs, event code, translation-derived target, offset/velocity, `launched`, `pop`, final pose/radius. |
| Cancel / reduced motion | Cancel held and spinning gestures; toggle reduced motion during rest, hold, launch, and active springs. | Touch state, angles/speeds, all spring values, selected held state, event outputs, and frame outputs. Reduced-motion damping is a distinct input behavior. |
| Presence / identity updates | Add/remove/reorder IDs; duplicate IDs; empty list; `appear` true/false; removal while held/launching. | Satellite count and stable IDs, index/ring reassignment, leaving/presence trajectory and removal threshold, preservation of retained satellite state. |
| Collision / strike | One launched satellite; pair overlap at similar and distant z; exact/coincident centers; avatar overlap; held/leaving participants. | `ox/oy/oz`, offset velocities, speed, squash/dent, launched flag, pose, radius. Cover depth attenuation, force, velocity cap, and collision iteration order. |
| Music / visual response | Null/off pulse; on with beat/bass/energy; deterministic ripple at representative radius; held vs unheld. | groove, throb, jelly and velocity, glow, liquid, restRadius/radius, and pulse-phase outputs. |
| Pop / draw ordering | `now` before, at, and after pop start; at the 1.5s expiry; held/non-held and z ties. | pop sentinel/expiry, bounce multiplier, radius, `order()`, and final ordered draw IDs if the caller sorts them. |

For solver cases, compare at least these per-satellite outputs keyed by ID: `index`, `ringIndex`, `angle`, `speed`, `ox/oy/oz`, `ovx/ovy/ovz`, `grow/growVelocity`, `presence/presenceVelocity`, `held/leaving/launched`, `x/y/z`, `restRadius/radius`, `vx/vy`, `pullX/pullY/pullVX/pullVY`, `squashX/squashY`, `jelly/jellyVelocity`, `glow`, `liquid`, and `pop`. Compare aggregate outputs: touch/holding/spinning, direction, groove, throb, crowd, satellite order, and `isMoving()`.

## Oracle shape and remaining work

1. Add a test-only Java adapter at the owning package that accepts the input record, applies events in order, and emits the state above after each checkpoint. It must include private state needed for a meaningful frame comparison; public draw coordinates alone do not prove phase or settling parity.
2. Implement a Rust model of the agreed target surface, not just projection math. Seed it from the same record and emit the same ordered snapshots.
3. Freeze representative golden traces from Java first. Then compare Rust against those bytes and add focused boundary cases for all rows above. Keep Android gesture/rendering ownership outside this pure solver oracle.
4. Before treating this as E06 adapter evidence, resolve the plan's separate Yumior-vs-ProfileGiftOrbit target mismatch. Matching ProfileGiftOrbit does not establish Yumior Depth Orbit parity.

Until those steps exist, only the constants/index/stateless-point subset can be reviewed by source; full pose, phase, settling, interaction, collision, and visual parity remain unverified.
