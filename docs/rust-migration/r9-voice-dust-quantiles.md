# R9: record-cancel dust luminance quantiles (Java-first)

The original ChatActivityEnterView.createRecordCancelDust snapshots the
record button bitmap, counts pixels on the existing density-dependent grid
whose alpha exceeds 24, allocates a luminance int per qualifying sample,
sorts the array, and selects eight zero-based ranks. It then uses the same
edges to choose palette bins for each sampled dust particle. Luminance is
exactly (3*red + 6*green + blue) / 10, so it can only be 0..255.

The new pure VoiceDustQuantiles helper uses a 256-bin histogram and cumulative
count, eliminating the extra scan, large sample array and sort. It preserves
alpha threshold, sampled pixel coordinates and stride, exact integer
luminance, rank formula min(count-1,(i+1)*count/8), ties and empty behavior.
The caller still has the same palette, sample count, bin edges and all
particle sampling/positions/throw trajectories/random hashes. The runner
asserts that the source code after the old quantile block through the end of
the original dust method is byte-for-byte unchanged.

## Evidence

`Tools/rust-migration/r9-dust-histogram/run.sh` extracts exact baseline
count/sort/luminance code from f04ace45 and compiles the actual current Java
helper. Isolated Rust JNI histogram is a test-only comparison candidate.
52,744 exact edge/count comparisons passed on 3,000 randomized sizes/strides
and ARGB distributions, realistic masks, alpha=24/25 boundary and 512 small
quantile/tie cases.

Three fresh JVMs: 200 warmups, 301 paired samples, same mixed synthetic
record-button masks and density-like sample strides, randomized order.
Timing includes complete count/quantiles, Java wrapper allocation (the proof
wrapper allocates an extra 24-byte Result for current Java), and actual native
copy/free where applicable; excludes original shared Bitmap/canvas/spawn.

| Mask / stride | Old Java median | Java histogram median | Rust+JNI median |
|---|---:|---:|---:|
| 144×144 / 1 | 0.401–0.483 ms | 0.0459–0.0463 ms | 0.0298–0.0310 ms |
| 288×288 / 2 | 0.387–0.467 ms | 0.0469–0.0498 ms | 0.0433–0.0467 ms |
| 432×432 / 2 | 0.918–1.075 ms | 0.110–0.118 ms | 0.107–0.112 ms |
| 576×576 / 3 | 0.807–0.988 ms | 0.092–0.145 ms | 0.124–0.181 ms |

At 432px Java allocation measured 105,624 → 1,136 bytes, and approximately
8–10× kernel improvement. Native was only slightly faster on small masks
and inconsistent/slower with larger input (the full input needs a native
copy despite sparse sampling). It is not a good production tradeoff here.
Java histogram is the default; no Rust app wiring or ABI change. These are
host bitmap-data calculations, not physical device animation or rendering
measurements.
