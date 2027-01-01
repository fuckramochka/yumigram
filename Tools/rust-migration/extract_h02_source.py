#!/usr/bin/env python3
"""Emit a source-only inventory of PluginsEngine Kotlin declarations.

This is deliberately not a DEX/JVM descriptor verifier. It extracts the
interface's exact Kotlin parameter and return type spellings, retaining
overloads as separate records. Generic erasure, compiler bridges, visibility
flags, and shipped-artifact contents require a compiler/DEX-based receipt.
"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginsController.kt"


def code_mask(text: str) -> list[bool]:
    """Mark Kotlin code positions, ignoring comments and quoted literals."""
    visible = [True] * len(text)
    i = 0
    block_depth = 0
    quote: str | None = None
    triple = False
    escaped = False
    while i < len(text):
        if block_depth:
            visible[i] = False
            if text.startswith("/*", i):
                visible[i + 1] = False
                block_depth += 1
                i += 2
            elif text.startswith("*/", i):
                visible[i + 1] = False
                block_depth -= 1
                i += 2
            else:
                i += 1
            continue
        if quote:
            visible[i] = False
            if triple and text.startswith('"""', i):
                visible[i + 1:i + 3] = [False, False]
                quote = None
                triple = False
                i += 3
            elif not triple and escaped:
                escaped = False
                i += 1
            elif not triple and text[i] == "\\":
                escaped = True
                i += 1
            elif not triple and text[i] == quote:
                quote = None
                i += 1
            else:
                i += 1
            continue
        if text.startswith("//", i):
            while i < len(text) and text[i] != "\n":
                visible[i] = False
                i += 1
            continue
        if text.startswith("/*", i):
            visible[i:i + 2] = [False, False]
            block_depth = 1
            i += 2
            continue
        if text.startswith('"""', i):
            visible[i:i + 3] = [False, False, False]
            quote = '"'
            triple = True
            i += 3
            continue
        if text[i] in ('"', "'"):
            visible[i] = False
            quote = text[i]
            i += 1
            continue
        i += 1
    return visible


def split_top_level(text: str, separator: str = ",") -> list[str]:
    """Split outside Kotlin generic, call, block, and array delimiters."""
    pieces: list[str] = []
    visible = code_mask(text)
    depths = {"<": 0, "(": 0, "{": 0, "[": 0}
    closing = {")": "(", ">": "<", "}": "{", "]": "["}
    start = 0
    for i, char in enumerate(text):
        if not visible[i]:
            continue
        if char == "<":
            depths["<"] += 1
        elif char in "({[":
            depths[char] += 1
        elif char in closing:
            depths[closing[char]] -= 1
        elif char == separator and not any(depths.values()):
            pieces.append(text[start:i].strip())
            start = i + 1
    tail = text[start:].strip()
    if tail:
        pieces.append(tail)
    return pieces


def matching_paren(text: str, opening: int) -> int:
    depth = 0
    visible = code_mask(text)
    for i in range(opening, len(text)):
        if not visible[i]:
            continue
        if text[i] == "(":
            depth += 1
        elif text[i] == ")":
            depth -= 1
            if depth == 0:
                return i
    raise ValueError("unclosed method parameter list")


def top_level_colon(text: str) -> int:
    """Find the parameter's name/type colon, skipping nested syntax/comments."""
    visible = code_mask(text)
    depths = {"<": 0, "(": 0, "{": 0, "[": 0}
    closing = {")": "(", ">": "<", "}": "{", "]": "["}
    for i, char in enumerate(text):
        if not visible[i]:
            continue
        if char == ":" and not any(depths.values()):
            return i
        if char in depths:
            depths[char] += 1
        elif char in closing:
            depths[closing[char]] -= 1
    return -1


def extract(source: str) -> list[dict[str, object]]:
    begin = source.index("interface PluginsEngine {")
    end = source.index("private object SingletonHolder", begin)
    body = source[begin:end]
    declarations: list[dict[str, object]] = []
    head = re.compile(r"\bfun\s+(\w+)\s*\(")
    visible = code_mask(body)
    searchable = "".join(char if visible[i] else "\n" if char == "\n" else " " for i, char in enumerate(body))
    for match in head.finditer(searchable):
        opening = match.end() - 1
        closing = matching_paren(body, opening)
        name = match.group(1)
        raw_params = body[opening + 1:closing]
        suffix = body[closing + 1:]
        return_match = re.match(r"\s*:\s*([^=\n]+?)(?:\s*=|\s*\n|$)", suffix)
        return_type = return_match.group(1).strip() if return_match else "Unit"
        parameters: list[dict[str, str]] = []
        for declaration in split_top_level(raw_params):
            if not declaration:
                continue
            colon = top_level_colon(declaration)
            if colon < 1:
                raise ValueError(f"unparseable parameter in {name}: {declaration}")
            parameters.append({"name": declaration[:colon].strip(), "type": declaration[colon + 1:].strip()})
        declarations.append({"name": name, "parameters": parameters, "return_type": return_type})
    return declarations


def main() -> None:
    records = extract(SOURCE.read_text(encoding="utf-8"))
    print(json.dumps({
        "source": SOURCE.relative_to(ROOT).as_posix(),
        "scope": "Kotlin source declarations only; not DEX verified",
        "method_count": len(records),
        "methods": records,
    }, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
