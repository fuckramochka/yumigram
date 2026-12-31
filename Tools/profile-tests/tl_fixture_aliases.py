"""Translate generated Telegram Java TYPE spellings to old synthetic fixture stubs.

This helper is only for source-extracted host fixtures. It does not alter any
production Java, method bodies, runtime wire classes, comparisons or fields.
The equivalence map is Telegram's own checked-in Tools/old_method_names.txt.
Ambiguous or enum mappings are deliberately left alone.
"""
from pathlib import Path
from collections import defaultdict
import re

_names = defaultdict(set)
for _line in (Path(__file__).resolve().parents[1] / 'old_method_names.txt').read_text().splitlines():
    if not _line.strip() or _line.startswith('#'):
        continue
    _old, _new = _line.split()
    if '.' not in _new:
        _names[_new].add(_old)
_names = {key: next(iter(values)) for key, values in _names.items() if len(values) == 1}

def normalize_tl_fixture_names(source: str) -> str:
    return re.sub(r'\b(?:TLGen|TLMethod)_\w+\b', lambda match: _names.get(match[0], match[0]), source)
