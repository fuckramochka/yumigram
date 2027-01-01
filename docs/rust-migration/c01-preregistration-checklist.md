# C01 — performance pre-registration checklist

**Статус: чекліст підготовки; вимірів і затверджених порогів тут немає.** Заповнити й заморозити до перегляду результатів candidate.

## 1. Series identity

- [ ] `series_id`, scenario, route, run owner and date.
- [ ] Baseline and candidate source commit/tree, dirty-file hashes, toolchain/build profile, benchmark target/variant, package/version, ABI and each APK SHA-256.
- [ ] Physical device or emulator class, model/RAM, Android/API/build, screen mode and trace-observed refresh rate. Keep device classes and emulator smoke separate.
- [ ] Network fixture/profile, synthetic account alias, local media fixture and cache-state/reset procedure.

## 2. Frozen input corpus

- [ ] Choose one C03 `profile_id`, domain, seed, global count and JSON Pointer. Current generator emits equal `dialogs`/`music`/`texts` counts in one bundle; a different domain count needs a separate bundle.
- [ ] Record exact generator path/hash, interpreter version, ordered arguments, serialization, repository-relative bundle path, full bundle SHA-256 and selected-record count.
- [ ] Keep Java oracle output as a separate immutable artifact: implementation revision, command, output path and output SHA-256. Use `not_run`/null until captured; never substitute input digest for oracle digest.
- [ ] Repeat generation to a temporary file and record byte-equality evidence before declaring a profile frozen.

## 3. Paired run controls

- [ ] Same physical device, OS build, release-like profile, fixture, route, cache state, network state and power conditions for both variants. No debugger; no debug/release mixing.
- [ ] Predeclare warmup, cache priming/reset, AB/BA order and pair IDs. Preserve all raw samples, including invalidated samples and reasons.
- [ ] Apply current protocol floors: at least 10 cold starts per variant and 20 UI iterations; noisy scenarios use 30–50. Record planned, valid and invalidated counts.
- [ ] Capture actual refresh, frame deadlines/jank, thermal/battery/CPU drift and required scenario metrics. Keep kernel, bridge-inclusive and whole-app evidence in separate classes.
- [ ] Do not use private data or real RPCs to manufacture load.

## 4. Metrics and scoring rule — freeze before capture

- [ ] For each metric, specify definition, unit, aggregation (including p95 method), sample pairing and valid-sample rule.
- [ ] For latency, retain absolute candidate-minus-baseline milliseconds and specify the denominator before comparing with percentage budgets. Candidate formula in C06 review uses baseline p95: `100 * (baseline_p95 - candidate_p95) / baseline_p95` for improvement; it is not yet approved.
- [ ] Freeze confidence/noise method, jank effect rule, drift cutoffs, cooldown and invalidation conditions. Do not infer these after seeing results.
- [ ] Record the existing ≥15% p95 end-to-end target and provisional +3% p95 startup/frame/interaction, +5% peak PSS, +3% APK and +5% battery budgets as **provisional**, pending agreement and baseline confirmation. They are not results or automatically binding thresholds.

## 5. Receipt and go/no-go

- [ ] Receipt binds series/pair/run IDs to APK hashes, source/build identity, device, fixture profile and all input/oracle digests; includes raw trace/sample paths and hashes, commands, status, thermal/cache/network state and reviewer.
- [ ] Mark each run `PASS`, `FAIL`, `BLOCKED`, `INVALIDATED` or `NOT RUN`; never report a host result as device evidence.
- [ ] Score only after parity receipt and the predeclared statistical rule are available. Missing APK, fixture/oracle digest, device receipt or unresolved scoring rule means `NOT SCORED`.

**Open before a real series:** exact devices/builds, cache reset procedure, numeric drift/cooldown rules, paired p95/CI method, jank rule and denominator for each non-latency metric. No values are selected by this checklist.
