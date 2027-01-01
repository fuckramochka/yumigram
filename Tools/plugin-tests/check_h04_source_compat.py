#!/usr/bin/env python3
"""Source-level checks for the H04 plugin facade adapter contract.

This checker validates Kotlin source declarations, Chaquopy override mappings,
and a synthetic plugin fixture. It does not compile Kotlin, inspect DEX, or
exercise Java/Python runtime dispatch.
"""
from __future__ import annotations

import ast
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FIXTURE = ROOT / "Tools/plugin-tests/fixtures/h04_facade_probe.plugin"
KOTLIN = ROOT / "TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginsController.kt"
PY_ENGINE = ROOT / "plugins-pysdk/src/elyxcore/_plugin_engine.py"


def fail(message: str) -> None:
    raise SystemExit(f"H04 FAIL: {message}")


def split_types(text: str) -> list[str]:
    """Split Kotlin parameter declarations on commas outside generic types."""
    parts: list[str] = []
    depth = 0
    start = 0
    for index, char in enumerate(text):
        if char == "<":
            depth += 1
        elif char == ">":
            depth -= 1
        elif char == "," and depth == 0:
            parts.append(text[start:index].strip())
            start = index + 1
    if text[start:].strip():
        parts.append(text[start:].strip())
    return parts


def kotlin_interface(source: str) -> dict[str, list[tuple[str, ...]]]:
    start = source.index("interface PluginsEngine {")
    end = source.index("private object SingletonHolder", start)
    body = source[start:end]
    result: dict[str, list[tuple[str, ...]]] = {}
    pattern = re.compile(r"\bfun\s+(\w+)\s*\((.*?)\)\s*(?::\s*([^=\n]+))?(?:\s*=|\s*\n|$)", re.S)
    for match in pattern.finditer(body):
        name, parameters = match.group(1), match.group(2)
        types = []
        for parameter in split_types(parameters):
            if ":" not in parameter:
                fail(f"cannot parse parameter in Kotlin method {name}: {parameter}")
            typ = parameter.split(":", 1)[1].strip()
            typ = re.sub(r"\s*=.*$", "", typ).strip()
            types.append(typ)
        result.setdefault(name, []).append(tuple(types))
    return result


def leaf_type(value: str) -> str:
    value = value.strip().rstrip("?")
    value = re.sub(r"<.*>", "", value).strip()
    value = value.replace("kotlin.", "")
    value = value.rsplit(".", 1)[-1]
    return {
        "int": "Int", "boolean": "Boolean", "long": "Long",
        "float": "Float", "double": "Double", "Object": "Any",
    }.get(value, value)


def decorator_mappings(tree: ast.Module) -> dict[str, list[tuple[str, ...]]]:
    result: dict[str, list[tuple[str, ...]]] = {}
    for node in ast.walk(tree):
        if not isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
            continue
        for decorator in node.decorator_list:
            if not isinstance(decorator, ast.Call) or not isinstance(decorator.func, ast.Name) or decorator.func.id != "joverride":
                continue
            target = node.name
            type_arg = None
            if decorator.args:
                if isinstance(decorator.args[0], ast.Constant) and isinstance(decorator.args[0].value, str):
                    target = decorator.args[0].value
                    if len(decorator.args) > 1:
                        type_arg = decorator.args[1]
                else:
                    type_arg = decorator.args[0]
            if type_arg is None:
                for keyword in decorator.keywords:
                    if keyword.arg == "arg_types":
                        type_arg = keyword.value
                        break
            if type_arg is None:
                types: tuple[str, ...] = ()
            elif isinstance(type_arg, (ast.List, ast.Tuple)):
                types = tuple(
                    leaf_type(item.value if isinstance(item, ast.Constant) and isinstance(item.value, str) else ast.unparse(item))
                    for item in type_arg.elts
                )
            else:
                fail(f"unsupported joverride arg_types on {node.name}")
            result.setdefault(target, []).append(types)
    return result


def methods_in_class(tree: ast.Module, name: str) -> dict[str, ast.FunctionDef | ast.AsyncFunctionDef]:
    for node in tree.body:
        if isinstance(node, ast.ClassDef) and node.name == name:
            return {item.name: item for item in node.body if isinstance(item, (ast.FunctionDef, ast.AsyncFunctionDef))}
    return {}


def main() -> int:
    fixture_source = FIXTURE.read_text(encoding="utf-8")
    fixture = ast.parse(fixture_source, filename=str(FIXTURE))
    metadata = {
        item.targets[0].id: ast.literal_eval(item.value)
        for item in fixture.body
        if isinstance(item, ast.Assign) and len(item.targets) == 1
        and isinstance(item.targets[0], ast.Name) and item.targets[0].id.startswith("__")
    }
    required_meta = {"__id__", "__name__", "__version__", "__app_version__", "__sdk_version__"}
    if not required_meta <= metadata.keys():
        fail(f"fixture metadata missing {sorted(required_meta - metadata.keys())}")
    if metadata["__id__"] != "h04_facade_probe":
        fail("fixture must retain its synthetic, stable ID")
    fixture_methods = methods_in_class(fixture, "H04FacadeProbe")
    required_hooks = {
        "on_plugin_load", "on_plugin_unload", "pre_request_hook", "post_request_hook",
        "on_update_hook", "on_send_message_hook",
    }
    if not required_hooks <= fixture_methods.keys():
        fail(f"fixture hooks missing {sorted(required_hooks - fixture_methods.keys())}")

    kotlin = kotlin_interface(KOTLIN.read_text(encoding="utf-8"))
    python_tree = ast.parse(PY_ENGINE.read_text(encoding="utf-8"), filename=str(PY_ENGINE))
    python = decorator_mappings(python_tree)
    missing = sorted(kotlin.keys() - python.keys())
    if missing:
        fail(f"Python engine has no @joverride for {missing}")

    # Compare every declared parameter list, not only the known overloads and
    # hook methods below. Without this, a same-name @joverride with the wrong
    # argument types can make the source checker pass while dispatching to a
    # different Java signature.
    for name, signatures in kotlin.items():
        expected = sorted(tuple(leaf_type(t) for t in signature) for signature in signatures)
        actual = sorted(tuple(leaf_type(t) for t in signature) for signature in python[name])
        if expected != actual:
            fail(f"{name} parameter signatures differ: Kotlin={expected}, Python={actual}")

    # These overloads are the source-level adapter cases most likely to silently
    # dispatch to a wrong Java signature when keyed only by method name.
    for name in ("openPluginSettings", "openPluginSetting"):
        expected = [tuple(leaf_type(t) for t in signature) for signature in kotlin.get(name, [])]
        actual = python.get(name, [])
        if len(expected) != 2 or len(actual) != 2:
            fail(f"{name} must have exactly two Kotlin and Python mappings")
        if sorted(expected) != sorted(actual):
            fail(f"{name} overload types differ: Kotlin={expected}, Python={actual}")
        if len(set(actual)) != len(actual):
            fail(f"{name} Python mappings do not select distinct source signatures")

    # Check the hook argument order at both the host facade and Python engine.
    expected_hooks = {
        "executePreRequestHook": ("String", "Int", "TLObject", "String"),
        "executePostRequestHook": ("String", "Int", "TLObject", "TL_error", "String"),
        "executeUpdateHook": ("String", "Int", "TLGen_Update", "String"),
        "executeSendMessageHook": ("Int", "SendMessageParams", "String"),
    }
    for name, expected in expected_hooks.items():
        declared = [tuple(leaf_type(t) for t in signature) for signature in kotlin.get(name, [])]
        mapped = python.get(name, [])
        if declared != [expected] or mapped != [expected]:
            fail(f"{name} ordered source parameter types differ: Kotlin={declared}, Python={mapped}")

    print("H04 source-level fixture and facade mappings passed; adapter dispatch and JVM/DEX descriptors remain unverified.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
