# R12: Profile V2 orbit frame allocations and extent cache

Exact baseline f04ace45b68add2621f5ff475fdb7a090ba56f4c, actual
TelegramProfileGiftsView calls ProfileGiftOrbit.ringsExtent on each draw after
updating centerX, centerY, scale. Existing 108-point search recomputes trigonometry
even when those exact geometry inputs are stable. Cache per-instance using raw
double bits of all three mutable inputs; no rounded key or changed formula.
The three fixed Ring tilt/roll sin/cos coefficients and duplicate sin(angle)*r
calculation are precomputed/reused. Dynamic angles and trig remain Java.

Physics formation and strike previously cleared/rebuilt HashMap entries/Double
and dent arrays on every frame. Replace scratch maps with private primitive fields
on their existing Satellite owners. Reset formation lag for every satellite in
each formation call; reset dents only when strike enters dt>0. Keep traversal,
stable angle sort, accumulation order, physics parameters, gesture ownership,
motion, audio-pulse interaction, and drawing/hit semantics unchanged. No JNI or
Rust warranted for this path: avoiding redundant work and object allocation beats
crossing JNI for tiny mutable per-frame orbit state.

The production owner is unchanged. Raw-bit differential against exact extracted
legacy class covers 36 seeded 600-frame simulations (1–18 gifts), resize/move,
arrival/removal/reactivation, grab/spin/drag/release/cancel, reduced motion, stalled
frames, synthetic pulse interpolation, fields, hit IDs, bounds and repeated cache
hits. Baseline ripple formula extracted from actual ProfileMusicPulseSource.
74+ edge extents including +/-0, infinities and NaN. 7,487,290 exact assertions
passed in three fresh host JVMs. No rendered Android or physical gesture proof.

Host representative 12 gifts, 2000 warmups, 801 samples per pair:
stable extent old median 9.257–9.258us; cache .090–.100us.
Combined frame step+extent old median 12.994–13.004us, new 2.184–2.906us.
p95 old 13.295–15.679us; new 3.036–19.416us (one JVM warmup/outlier run).
Median Java thread allocation falls from 704B/frame to 0–32B/frame on this
fixture (about 40KiB/s fewer at 60fps in equivalent active animation).
Actual Android ART math/JIT, GPU, cold-start, frame timing and device battery
not measured; no claims of full-profile FPS or app-wide performance gains.
