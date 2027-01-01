# R6: ordinary Java circular-video cold profile initialization

The old RoundVideoShapes class eagerly initialized all four 512-radius tables
even when the first operation requested the regular circle. Noncircle
profiles include expensive procedural heart geometry (20,000 polyline samples
and many trigonometric evaluations) and a rounded hexagon, neither of which
the ordinary circle requires. This class initialisation can occur on the
actual renderer's first use. A default-only circle should not pay for all
other shapes before it can draw.

Use one private JVM lazy class holder per profile. Each requested array is
initialized once and published by class-initialization semantics (no manually
managed unsynchronized cache); callers still get the same shared array
identity per shape. The profile/radius/mixedRadius/contour APIs are retained
and the exact original shape generation and summation order retained.
The polyline-to-polar conversion also reuses the identical atan2 result of
the adjacent endpoint instead of computing it twice for each segment; first
endpoint is reused for the closing segment. Actual profile values are
bit-identical to the old source. No media stream, decoder, audio, feature
flags, renderer, shape parameters, samples, or UI behavior changes.
There is no Rust bridge because eliminating unused work is a more direct
cold-path improvement than porting the unused work to another language.

`Tools/rust-migration/r6-round-profiles/run.sh` compiles exact pre-change
source from immutable f04ace45 and actual current RoundVideoShapes with a
synthetic Android Path stub (the tested APIs are pure). 1,253,376 raw-bit
profile, direct radius/trig, mixedRadius and contour coordinates passed.
Eight simultaneous JVM workers racing the first access across all four
holders returned one stable shared identity per shape and exact original
values. Invalid shapes still fail with ArrayIndexOutOfBoundsException.

Final fresh OpenJDK 21 JVM cold-class benchmark, each shape separately in
three old/new paired runs (actual first contour call; management bean,
input arrays and timer preparation outside measurement):

| Shape / first mix | Original time range | Lazy current range | Original thread allocation | Lazy current |
|---|---:|---:|---:|---:|
| Circle | 22.739–24.630 ms | 1.782–2.209 ms | 427,056 B | 26,512 B |
| Heart | 22.418–26.865 ms | 17.342–29.125 ms | 427,056 B | 355,880 B |
| Hexagon | 20.008–27.195 ms | 5.289–6.746 ms | 427,056 B | 82,784 B |
| Squircle | 19.896–21.145 ms | 1.544–2.215 ms | 427,056 B | 26,352 B |
| All four weighted | 21.148–23.757 ms | 19.070–24.099 ms | 426,896 B | 438,464 B |

Ordinary circle cold path is roughly an order of magnitude faster on this
host and allocates about 400 KiB less on the first calling thread; the first
heart still requires most of the work (and may be noisy or slower depending
on run). If all four are used immediately, holder/class initialization adds
about 11.5 KiB allocation; no total speedup guarantee. On the warmed
mixed-shape contour benchmark the added holder dispatch cost was approximately
0.13–0.17 microseconds per call at the median (old 1.203–2.375 µs, current
1.332–2.545 µs), within a tiny fraction of a render frame. A proof-only
unrolled contour/profile hoist was slower in host tests and was rejected.
Results are actual Java host cold/profile execution and allocations, not
phone frame/cold-start measurements. Physical Android load timing and
rendering remain unverified; no claim that other circular-video freezes or
decoder bugs are fixed by this change.
