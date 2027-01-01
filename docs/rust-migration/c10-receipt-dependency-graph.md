# C10 receipt dependency graph

**C10 status: NOT SCORED.** Receipt labels below are stable IDs for future evidence bundles, not evidence that any run happened. Every listed receipt is currently missing.

| Receipt ID | Owner/gate | Required contents and predecessor | C10 rows unlocked |
|---|---|---|---|
| `C10-ID-BASE` | C04 + artifact baseline | Frozen baseline commit/tree, exact APK SHA-256, device/API/ABI/flavor/build profile, fixture digest/seed, cache/network/power/thermal conditions, effective refresh rate. Needed before candidate identity can be paired. | All device rows |
| `C10-PAR-DOMAIN` | Domain differential oracle | Slice-specific Java expected/observed result, fixture digest, parity outcome and oracle revision; bind to the same candidate source/APK identity as measurements. | Any row for that slice |
| `C10-C04-MUSIC` | C04 | Physical-device baseline trace, command/tool version, scenario markers, raw trace/sample paths and hashes, valid/invalid reasons, route and fixture identity. | C06 music baseline row |
| `C10-C05-MIXED` | C05 | B01–B05/B07–B14 scenario trace receipts plus B12 timed soak, PSS/RSS time series/peak, GC, jank, restart/rotation and crash/ANR result, exact APK identity. | Whole-app baseline and mixed-flow rows |
| `C10-C06-JAVA-AB` | C06 + D02/D04/D05 | D02 parity receipt; D04 candidate identity and owner/generation contract; D05 stale-result lifecycle receipt; paired baseline/candidate AB/BA raw timing and frame samples with sample counts, invalidations and paired delta. | Music worker/offload rows |
| `C10-C07-BRIDGE` | C07 + selected bridge gate | Parity receipt, batch size/input identity, kernel and conversion/JNI/validation/allocation costs, paired raw samples and end-to-end route result; exact APK/device/toolchain. | Bridge-inclusive rows |
| `C10-C08-PROFILE` | C08 | Replay fixture/revision, exact profile baseline/candidate APKs, FrameTimeline/CPU/GPU/memory raw trace hashes, AB/BA sample counts and thermal/refresh receipts. | Profile/Orbit rows |
| `C10-C09-MEDIA` | C09 | Playback/record/call/idle scenario receipts, exact APK/device identities, raw stall/frame, PSS/RSS/heap/GC/battery samples and soak duration/conditions. | Media, background and idle rows |
| `C10-J09-ACCEPT` | J09 independent gate | Cross-gate acceptance receipt referencing identical candidate APK SHA, C07/C08/C09 and I09/E10/H10/J08 results, reviewer and date; no release approval inferred from this receipt alone. | Final closeout only |
| `C10-SCORE` | C10 integrator | Scoreboard row set referencing receipt IDs above, raw artifact hashes, parity status, agreed C01 threshold version, percentage+absolute deltas, paired uncertainty/noise method, valid/invalid counts and reviewer. | Final score only when every applicable dependency passes |

## Dependency order

```text
C10-ID-BASE + C10-PAR-DOMAIN
   ├─ C10-C04-MUSIC → C10-C06-JAVA-AB (also needs D02/D04/D05)
   ├─ C10-C05-MIXED
   ├─ C10-C07-BRIDGE
   ├─ C10-C08-PROFILE
   └─ C10-C09-MEDIA
          ↓
      C10-J09-ACCEPT
          ↓
       C10-SCORE
```

`C10-ID-BASE` and `C10-PAR-DOMAIN` are required for each applicable slice; one generic identity/parity receipt cannot stand in for different candidate APKs or contracts. C05/C06/C07/C08/C09 receipts must keep kernel, bridge-inclusive and whole-app classes separate as defined by the scoreboard. The graph describes receipt assembly only; formula/denominator choices remain those flagged in `c06-score-formula-review.md` and `c10-score-readiness.md` and must be frozen before scoring.

No receipts were produced or inferred in this graph.
