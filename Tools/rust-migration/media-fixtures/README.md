# G02 synthetic media fixtures

Run `python3 Tools/rust-migration/media-fixtures/generate.py` to regenerate the
small corpus and `manifest.json`. It uses only Python's standard library and
deterministic integer PCM/image formulas. No downloaded, recorded, or user media
is included.

The corpus has three short 8 kHz PCM WAV files (mono voice-like tone, stereo
channel-order case, and round-video paired audio) plus four ordered 16×12 PPM
frames. The manifest records format, duration, SHA-256, intended scenario, and
candidate checks. PPM files are individual synthetic frames, not a video
container; integration tests must supply a test-owned frame source or encoder
when exercising Android MediaCodec/container lifecycle.

These fixtures support deterministic decode/range/channel/order checks. They do
not establish real-device playback, codec compatibility, network behavior,
latency, or lifecycle correctness. Keep expected output assertions in the
consumer tests and cite the corresponding G01 source paths; do not infer
acceptance from fixture generation alone.
