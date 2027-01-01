#!/usr/bin/env python3
"""Generate tiny deterministic, synthetic media fixtures using Python stdlib."""
from __future__ import annotations

import hashlib
import json
import math
import struct
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parent
RATE = 8000
FRAMES = 800
PPM_WIDTH = 16
PPM_HEIGHT = 12


def pcm_sample(n: int, hz: int, amplitude: int = 6000) -> int:
    # WAV samples are signed 16-bit PCM; keep configurable amplitudes in range
    # instead of letting struct.pack fail or producing an invalid sample.
    sample = round(amplitude * math.sin(2 * math.pi * hz * n / RATE))
    return max(-32768, min(32767, sample))


def write_wav(path: Path, hz: int, channels: int) -> None:
    with wave.open(str(path), "wb") as out:
        out.setnchannels(channels)
        out.setsampwidth(2)
        out.setframerate(RATE)
        samples = bytearray()
        for n in range(FRAMES):
            # Channel phase/sign differs so downmix and channel ordering are visible.
            for ch in range(channels):
                value = pcm_sample(n, hz + ch * 173)
                if ch % 2:
                    value = -value
                samples.extend(struct.pack("<h", value))
        out.writeframes(samples)


def write_ppm(path: Path, frame: int) -> None:
    # P6 is a simple uncompressed image sequence frame, not a playable video.
    w, h = PPM_WIDTH, PPM_HEIGHT
    pixels = bytearray()
    for y in range(h):
        for x in range(w):
            pixels.extend(((x * 13 + frame * 29) % 256,
                           (y * 19 + frame * 7) % 256,
                           ((x + y) * 11 + frame * 31) % 256))
    path.write_bytes(f"P6\n{w} {h}\n255\n".encode("ascii") + pixels)


def digest(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main() -> None:
    generated = []
    cases = [
        ("voice_mono_440hz.wav", 440, 1, "mono baseline"),
        ("voice_stereo_697hz.wav", 697, 2, "stereo channel/downmix case"),
        ("round_audio_220hz.wav", 220, 1, "round-video paired audio"),
    ]
    for name, hz, channels, purpose in cases:
        path = ROOT / name
        write_wav(path, hz, channels)
        generated.append({"file": name, "kind": "pcm_s16le_wav", "purpose": purpose,
                          "sample_rate_hz": RATE, "channels": channels,
                          "duration_ms": FRAMES * 1000 // RATE, "sha256": digest(path)})
    frame_names = []
    for i in range(4):
        name = f"round_frame_{i:02d}.ppm"
        path = ROOT / name
        write_ppm(path, i)
        frame_names.append(name)
        generated.append({"file": name, "kind": "synthetic_ppm_frame", "purpose": "ordered round-video frame" if i else "ordered round-video first frame", "pixel_format": "P6_RGB8", "width": PPM_WIDTH, "height": PPM_HEIGHT, "sha256": digest(path)})
    manifest = {
        "schema": 1,
        "origin": "synthetic; generated locally; no external media",
        "audio": generated[:3],
        "round_video_frames": frame_names,
        "files": generated,
        "scenarios": [
            {"id": "voice-mono-seek", "fixtures": ["voice_mono_440hz.wav"], "checks": ["duration", "seek boundaries", "repeatable decode"]},
            {"id": "voice-mono-partial-eof", "fixtures": ["voice_mono_440hz.wav"], "checks": ["partial read", "end-of-stream"], "operations": [{"start_frame": 799, "requested_frames": 4, "expected_frames": 1, "eof": True}]},
            {"id": "voice-stereo-downmix", "fixtures": ["voice_stereo_697hz.wav"], "checks": ["channel count", "channel order", "downmix"]},
            {"id": "round-audio-frame-order", "fixtures": ["round_audio_220hz.wav", *frame_names], "checks": ["ordered frames", "audio pairing", "end-of-stream"]},
        ],
    }
    (ROOT / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
