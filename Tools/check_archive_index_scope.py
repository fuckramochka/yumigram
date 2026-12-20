#!/usr/bin/env python3
"""Compile only the candidate's pure ArchiveScope class against synthetic UI state."""
import argparse
from pathlib import Path
import re
import subprocess
import tempfile

HARNESS = r"""
    private static void require(boolean result, String name) {
        if (!result) throw new AssertionError(name);
        System.out.println("PASS " + name);
    }
    public static void main(String[] args) {
        ArchiveScope scope = new ArchiveScope();
        long first = 7;
        long alsoLowSeven = (1L << 32) | 7L;
        require(first != alsoLowSeven && (int) first == (int) alsoLowSeven, "fixture collision");
        require(!scope.showingEntries() && !scope.canClear("", 0, 0),
                "root index does not offer clear");
        scope.openEntries(first);
        require(scope.showingEntries() && scope.includes(first) && !scope.includes(alsoLowSeven),
                "first chat does not include the same-low-bits chat");
        require(!scope.canClear("", 0, 0), "one chat cannot clear global archive");
        scope.returnToChats();
        require(!scope.showingEntries() && !scope.canClear("", 0, 0),
                "Back returns to index without exposing clear");
        scope.openEntries(alsoLowSeven);
        require(scope.includes(alsoLowSeven) && !scope.includes(first),
                "second chat remains separately selectable");
        scope.returnToChats();
        scope.openEntries(null);
        require(scope.showingEntries() && scope.includes(first) && scope.includes(alsoLowSeven),
                "All records includes both existing chats");
        require(scope.canClear("", 0, 0), "only unfiltered All records can clear");
        require(!scope.canClear("fixture", 0, 0), "query suppresses clear");
        require(!scope.canClear("", 1, 0), "type filter suppresses clear");
        require(!scope.canClear("", 0, 1), "date filter suppresses clear");
        scope.returnToChats();
        require(!scope.canClear("", 0, 0), "old global clear scope is stale after Back");
        scope.openEntries(-99L);
        require(!scope.includes(first) && !scope.includes(alsoLowSeven),
                "absent selected chat cannot fall back to global");
    }
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("activity", type=Path)
    src = parser.parse_args().activity.read_text(encoding="utf-8")
    start = re.search(r"(?m)^    (?:private )?static final class ArchiveScope\s*\{", src)
    if not start:
        raise SystemExit("FAIL no pure ArchiveScope in supplied source")
    end = re.search(r"(?m)^    }\s*$", src[start.end():])
    if not end:
        raise SystemExit("FAIL could not isolate ArchiveScope")
    inner_class = src[start.start():start.end() + end.end()]
    with tempfile.TemporaryDirectory(prefix="archive-index-synthetic-") as name:
        scratch = Path(name)
        source = scratch / "ArchiveScopeCheck.java"
        source.write_text("public class ArchiveScopeCheck {\n" + inner_class + HARNESS + "\n}\n")
        subprocess.run(["java", str(source)], check=True)


if __name__ == "__main__":
    main()
