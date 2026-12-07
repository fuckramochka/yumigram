#!/usr/bin/env python3
"""Check that the Python engine implements every Kotlin PluginsEngine method."""

import ast
import re
import sys
from pathlib import Path


def kotlin_methods(path: Path) -> set[str]:
    source = path.read_text(encoding="utf-8")
    start = source.index("interface PluginsEngine {")
    end = source.index("private object SingletonHolder", start)
    body = source[start:end]
    return set(re.findall(r"\bfun\s+([A-Za-z_][A-Za-z_0-9]*)\s*\(", body))


def python_overrides(path: Path) -> set[str]:
    tree = ast.parse(path.read_text(encoding="utf-8"), filename=str(path))
    names: set[str] = set()
    for node in ast.walk(tree):
        if not isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
            continue
        for decorator in node.decorator_list:
            if not isinstance(decorator, ast.Call):
                continue
            func = decorator.func
            if not isinstance(func, ast.Name) or func.id != "joverride":
                continue
            target = node.name
            if decorator.args and isinstance(decorator.args[0], ast.Constant):
                if isinstance(decorator.args[0].value, str):
                    target = decorator.args[0].value
            names.add(target)
    return names


def main() -> int:
    if len(sys.argv) != 3:
        print("usage: check_engine_contract.py <PluginsController.kt> <_plugin_engine.py>", file=sys.stderr)
        return 2
    kotlin = Path(sys.argv[1])
    python = Path(sys.argv[2])
    missing = sorted(kotlin_methods(kotlin) - python_overrides(python))
    if missing:
        print("Python plugin engine is missing Kotlin interface methods:", file=sys.stderr)
        print("  " + "\n  ".join(missing), file=sys.stderr)
        return 1
    print("Python plugin engine implements all Kotlin PluginsEngine methods.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
