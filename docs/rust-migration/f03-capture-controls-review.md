# F03 — review capture controls against C01/C08

**Disposition:** the readiness plan is suitable as a checklist, but capture controls are not yet frozen. No profiling was run.

## Reconcile before collection

- **Dataset size conflict:** F03 lists 100/1k/5k dialogs; `PERFORMANCE.md` includes 100/1k/10k. Choose and freeze the same C03/F02 generator version, fixture hash, and counts in the run manifest. Keep each count as its own scenario.
- **Repeat count:** F03 calls for 10 cold and 20 warm/scroll samples. C01 separately names 10 cold, 20 UI iterations, and 30–50 noisy-scenario runs. C01 also leaves the number of valid paired AB/BA runs unresolved. F03 must record planned, valid, and invalidated counts per scenario and must not treat scroll iterations as independent cold/warm opens.
- **Warmup and cache state:** define an explicit warmup count and whether warmup samples are retained or discarded. For every cold sample, document process restart and cache reset; for warm samples, document the exact priming sequence. Keep those states distinct and repeat them identically for A and B.
- **Ordering:** alternate or counterbalance AB and BA at the pair level, with the order seed/sequence saved. Avoid doing every baseline sample before every candidate sample, which confounds battery, ambient/device temperature, and background drift.
- **Thermal controls:** record battery/charging state and thermal status plus temperature before and after every block, not just the run’s broad temperature range. Define in advance pause/cooldown conditions, invalidation criteria, maximum state drift, and whether an invalidated raw sample remains in the archive. C01 says the rejection rule is unresolved; F03 currently mentions exclusions without defining it.
- **Device controls:** select the exact model, OS/build/API, ABI, refresh target and power mode before a series; record observed refresh and frame deadline from the trace. Keep device-specific results separate. Record background process/network conditions and disable debugger/overlay work consistently.
- **Trace/metrics:** C08 calls for FrameTimeline, main/RenderThread, scheduler/frequency, memory/GC and raw frame samples with artifact hashes. F03 should preserve that trace configuration and identity in each receipt. Add custom sections only after a separately reviewed instrumentation patch; first compare uninstrumented frame/CPU behavior so tracing overhead can be assessed.
- **Decision rule:** do not decide after seeing candidate data. Freeze the metric, p95/jank criterion, variance/noise method, outlier rule, and minimum valid paired runs first. C01 marks these items unresolved and labels budgets provisional.

## Required pre-run manifest additions

For each scenario include: device/build identifiers; APK hashes; fixture generator/version/hash/count; cold or warm state and warmup policy; cache/process reset; AB/BA pair/order seed; planned/valid/invalid counts; per-block thermal and battery observations; trace configuration/hash; raw sample paths; and predeclared exclusion and pass rules. Mark undecided fields `UNRESOLVED` rather than filling them after collection.

## Current gate

C08 reports no connected device, APK pair, trace, frame sample, or thermal receipt. C02's benchmark module and target-variant DSL are also unverified. Therefore these controls are a pre-run checklist only: there is no F03 baseline or candidate comparison, and no Rust slice is justified by profiling evidence.
