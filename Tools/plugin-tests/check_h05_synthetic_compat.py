#!/usr/bin/env python3
"""Static regression checks for a synthetic plugin and Kotlin/Python overload mapping.

This intentionally does not claim DEX descriptor or runtime ABI compatibility.
"""
from __future__ import annotations

import ast
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FIXTURE = ROOT / "Tools/plugin-tests/fixtures/h05_synthetic.plugin"
KOTLIN = ROOT / "TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginsController.kt"
PY_ENGINE = ROOT / "plugins-pysdk/src/elyxcore/_plugin_engine.py"
BASE_PLUGIN = ROOT / "plugins-pysdk/src/base_plugin.py"


def fail(message: str) -> None:
    raise SystemExit(f"H05 FAIL: {message}")


def methods_in_class(tree: ast.Module, name: str) -> set[str]:
    for node in tree.body:
        if isinstance(node, ast.ClassDef) and node.name == name:
            return {item.name for item in node.body if isinstance(item, (ast.FunctionDef, ast.AsyncFunctionDef))}
    return set()


def leaf_type(value: str) -> str:
    value = value.strip().rstrip("?")
    value = re.sub(r"<.*>", "", value).strip().rsplit(".", 1)[-1]
    return {"int": "Int", "boolean": "Boolean", "Object": "Any"}.get(value, value)


def kotlin_overloads(source: str, method: str) -> list[tuple[str, ...]]:
    start = source.index("interface PluginsEngine {")
    end = source.index("private object SingletonHolder", start)
    body = source[start:end]
    signatures = []
    pattern = re.compile(rf"\bfun\s+{re.escape(method)}\s*\(([^)]*)\)", re.S)
    for match in pattern.finditer(body):
        params = []
        for declaration in match.group(1).split(","):
            if declaration.strip():
                if ":" not in declaration:
                    fail(f"cannot parse {method} parameter: {declaration}")
                params.append(leaf_type(declaration.split(":", 1)[1]))
        signatures.append(tuple(params))
    return signatures


def python_overloads(tree: ast.Module, method: str) -> list[tuple[str, ...]]:
    signatures = []
    for node in ast.walk(tree):
        if not isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
            continue
        for decorator in node.decorator_list:
            if not isinstance(decorator, ast.Call) or not isinstance(decorator.func, ast.Name) or decorator.func.id != "joverride":
                continue
            if not decorator.args or not isinstance(decorator.args[0], ast.Constant) or decorator.args[0].value != method:
                continue
            if len(decorator.args) < 2 or not isinstance(decorator.args[1], (ast.List, ast.Tuple)):
                fail(f"{method} has a mapping without an explicit argument type list")
            types = tuple(leaf_type(ast.unparse(arg)) for arg in decorator.args[1].elts)
            signatures.append(types)
    return signatures


def main() -> int:
    fixture_source = FIXTURE.read_text(encoding="utf-8")
    fixture = ast.parse(fixture_source, filename=str(FIXTURE))
    metadata: dict[str, object] = {}
    for node in fixture.body:
        if not (isinstance(node, ast.Assign) and len(node.targets) == 1
                and isinstance(node.targets[0], ast.Name) and node.targets[0].id.startswith("__")):
            continue
        key = node.targets[0].id
        if key in metadata:
            fail(f"fixture metadata assigns {key} more than once")
        try:
            metadata[key] = ast.literal_eval(node.value)
        except (ValueError, TypeError) as error:
            fail(f"fixture metadata {key} is not a literal value: {error}")
    required_meta = {"__id__", "__name__", "__version__", "__app_version__", "__sdk_version__"}
    if not required_meta <= metadata.keys():
        fail(f"fixture metadata missing {sorted(required_meta - metadata.keys())}")
    fixture_id = metadata["__id__"]
    if not isinstance(fixture_id, str) or not re.fullmatch(r"[a-z][a-z0-9_]*", fixture_id):
        fail("fixture id is not stable lowercase identifier")
    fixture_methods = methods_in_class(fixture, "H05ContractProbe")
    base = ast.parse(BASE_PLUGIN.read_text(encoding="utf-8"))
    base_methods = methods_in_class(base, "BasePlugin")
    expected_hooks = {"on_plugin_load", "on_plugin_unload", "pre_request_hook", "post_request_hook"}
    if not expected_hooks <= fixture_methods:
        fail(f"fixture does not exercise all required lifecycle/request hooks: {sorted(expected_hooks - fixture_methods)}")
    if not expected_hooks <= base_methods:
        fail(f"BasePlugin hook contract missing {sorted(expected_hooks - base_methods)}")

    engine_tree = ast.parse(PY_ENGINE.read_text(encoding="utf-8"))
    kotlin = KOTLIN.read_text(encoding="utf-8")
    for overloaded in ("openPluginSettings", "openPluginSetting"):
        declared = sorted(kotlin_overloads(kotlin, overloaded))
        mapped = sorted(python_overloads(engine_tree, overloaded))
        if len(declared) != 2 or len(mapped) != 2:
            fail(f"expected exactly two Kotlin and Python mappings for {overloaded}; got Kotlin={declared}, Python={mapped}")
        if declared != mapped:
            fail(f"{overloaded} overload signatures differ: Kotlin={declared}, Python={mapped}")
    print("H05 synthetic plugin fixture and source-level overload mappings passed; DEX/runtime ABI remains unverified.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
