#!/usr/bin/env python3
"""Generate a small deterministic, synthetic Rust-migration benchmark corpus."""
from __future__ import annotations
import argparse
import json
import random
from pathlib import Path

SEED = 0x59_55_4D_49


def build(seed: int, count: int) -> dict:
    rng = random.Random(seed)
    dialogs = []
    music = []
    texts = []
    names = ["Ada Example", "Тестовий користувач", "مرحبا", "Renée Demo", "🙂 Sample"]
    for i in range(count):
        dialogs.append({
            "id": (1 << 40) + i + 1,
            "kind": ("user", "group", "channel")[i % 3],
            "folder_id": 1 if i % 17 == 0 else 0,
            "pinned": i % 19 == 0,
            "unread_count": rng.randrange(0, 20),
            "date": 1_700_000_000 + rng.randrange(0, 86_400),
            "title": names[i % len(names)],
            "draft": "draft 🙂" if i % 23 == 0 else None,
        })
        music.append({
            "id": (1 << 41) + i + 1,
            "title": ("Track", "Árbol", "Київ", "夜の曲")[i % 4] + f" {i:04d}",
            "artist": names[(i * 3) % len(names)],
            "duration_ms": 30_000 + rng.randrange(0, 300_000),
            "favorite": i % 11 == 0,
            "category": ("download", "recent", "library")[i % 3],
        })
        text = ("plain sample", "emoji 👩🏽‍💻", "עברית و العربية", "link https://example.invalid/a", "line one\nline two")[i % 5]
        # A MessageEntityMention must point at the actual @username text. Keep
        # the entity in UTF-16 units, as Android/JVM callers do.
        has_mention = i % 7 == 0
        mention_start_utf16 = 0
        if has_mention:
            # Alternate a start-of-string mention with one following a
            # non-BMP emoji sequence, so the latter needs a UTF-16 offset.
            prefix = "emoji 👩🏽‍💻 " if i % 14 == 7 else ""
            mention_start_utf16 = len(prefix.encode("utf-16-le")) // 2
            text = prefix + "@demo " + text
        texts.append({
            "id": (1 << 42) + i + 1,
            "text": text,
            "locale": ("en", "uk", "ar", "he")[i % 4],
            "entities": [{"kind": "mention", "start_utf16": mention_start_utf16, "length_utf16": 5}] if has_mention else [],
        })
    return {"schema": 1, "seed": seed, "count": count,
            "notice": "synthetic-only; IDs and content are invented",
            "dialogs": dialogs, "music": music, "texts": texts}


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--seed", type=lambda x: int(x, 0), default=SEED)
    ap.add_argument("--count", type=int, default=128)
    ap.add_argument("--output", type=Path, default=Path(__file__).with_name("c03-small.json"))
    args = ap.parse_args()
    if not 1 <= args.count <= 100_000:
        ap.error("--count must be in 1..100000")
    args.output.write_text(json.dumps(build(args.seed, args.count), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

if __name__ == "__main__":
    main()
