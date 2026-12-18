"""Read both signed picker variants' actual AndroidManifest.xml before ADB."""
import argparse
import re
import subprocess

ANDROID = "http://schemas.android.com/apk/res/android:"
RUNNER = "androidx.test.runner.AndroidJUnitRunner"
PACKAGE = r"[A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z_][A-Za-z0-9_]*)+"
NODE = re.compile(r"^( +)E: ([A-Za-z][A-Za-z0-9_.-]*)(?:\b.*)?$")
ATTR = re.compile(r"^( +)A: ([^=( ]+)(?:\(0x[0-9a-fA-F]+\))?=(.+)$")


def manifest(tree):
    root = None
    stack = []
    for line in tree.splitlines():
        m = NODE.fullmatch(line)
        if m:
            indent, name = len(m[1]), m[2]
            while stack and stack[-1][0] >= indent:
                stack.pop()
            entry = {"name": name, "attrs": {}, "children": []}
            if stack:
                stack[-1][1]["children"].append(entry)
            elif root is None:
                root = entry
            else:
                raise ValueError("multiple manifest roots")
            stack.append((indent, entry))
        else:
            m = ATTR.fullmatch(line)
            if m:
                if not stack or len(m[1]) <= stack[-1][0] or m[2] in stack[-1][1]["attrs"]:
                    raise ValueError("ambiguous manifest attribute")
                stack[-1][1]["attrs"][m[2]] = m[3]
    if root is None or root["name"] != "manifest":
        raise ValueError("cannot read manifest element")
    return root


def string_attr(entry, key):
    match = re.fullmatch(r'"(' + PACKAGE + r')"(?: \(Raw: "\1"\))?', entry["attrs"].get(key, ""))
    return match[1] if match else None


def boolean_attr(entry, key):
    value = entry["attrs"].get(ANDROID + key)
    if value is None:
        return "default"
    if value in ("true", "(type 0x12)0xffffffff", "(type 0x12)0x1"):
        return "true"
    if value in ("false", "(type 0x12)0x0"):
        return "false"
    raise ValueError(f"unreadable manifest {key}")


def verify(target_tree, runner_tree, target_package):
    if not re.fullmatch(PACKAGE, target_package) or not target_package.endswith(".web.pickerqa"):
        raise ValueError("unexpected isolated target package")
    target, runner = manifest(target_tree), manifest(runner_tree)
    result = []
    for role, root, pkg in (("target", target, target_package), ("runner", runner, target_package + ".test")):
        if string_attr(root, "package") != pkg:
            raise ValueError(f"{role} APK package does not match pair metadata")
        app = [child for child in root["children"] if child["name"] == "application"]
        instrumentation = [child for child in root["children"] if child["name"] == "instrumentation"]
        if len(app) != 1:
            raise ValueError(f"{role} APK application element is ambiguous")
        if role == "target" and instrumentation:
            raise ValueError("target APK unexpectedly has instrumentation")
        if role == "runner" and (len(instrumentation) != 1
                or string_attr(instrumentation[0], ANDROID + "name") != RUNNER
                or string_attr(instrumentation[0], ANDROID + "targetPackage") != target_package):
            raise ValueError("runner APK instrumentation component or target is wrong")
        flags = {name: boolean_attr(app[0], name)
                 for name in ("use32bitAbi", "multiArch", "extractNativeLibs")}
        if flags["use32bitAbi"] == "true":
            raise ValueError(f"{role} APK forces a 32-bit process for the arm64 pair")
        result.append((role, pkg, flags))
    return result


def read_tree(aapt2, apk):
    completed = subprocess.run([aapt2, "dump", "xmltree", "--file", "AndroidManifest.xml", apk],
                               capture_output=True, check=True, text=True, timeout=30)
    return completed.stdout


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("aapt2")
    parser.add_argument("target")
    parser.add_argument("runner")
    parser.add_argument("target_package")
    args = parser.parse_args()
    try:
        for role, package, flags in verify(read_tree(args.aapt2, args.target), read_tree(args.aapt2, args.runner),
                                           args.target_package):
            print(f"Picker {role} APK: {package}; " + ", ".join(f"{k}={v}" for k, v in flags.items()), flush=True)
    except (ValueError, OSError, subprocess.SubprocessError) as error:
        parser.exit(1, f"Picker APK manifest check failed: {error}\n")


if __name__ == "__main__":
    main()
