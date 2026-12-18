#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
src=TMessagesProj/src/main/java/org/telegram/ui
mkdir -p "$tmp"
{
  echo 'package org.telegram.ui.Components; public class SharedMediaLayout {'
  grep -E 'public static final int TAB_(PHOTOVIDEO|POLL) =' "$src/Components/SharedMediaLayout.java"
  echo '}'
} > "$tmp/SharedMediaLayout.java"
cat > "$tmp/ProfileTabMemoryTest.java" <<'JAVA'
package org.telegram.ui;
class ProfileTabMemoryTest {
  static void expect(int expected, int slot, long viewer, long dialog) {
    int actual = ProfileTabMemory.read(slot, viewer, dialog);
    if (actual != expected) throw new AssertionError(actual + " instead of " + expected);
  }
  public static void main(String[] ignored) {
    expect(-1, 1, 101, 20);
    ProfileTabMemory.write(1, 101, 20, 4);
    expect(4, 1, 101, 20);
    expect(-1, 2, 101, 20);
    expect(-1, 1, 102, 20);
    expect(-1, 1, 101, -20);
    ProfileTabMemory.write(1, 101, 20, 65537);
    expect(4, 1, 101, 20);
    ProfileTabMemory.write(1, 0, 20, 1);
    expect(4, 1, 101, 20);
    ProfileTabMemory.write(1, 101, 0, 1);
    expect(4, 1, 101, 20);
    ProfileTabMemory.write(2, 102, -20, 0);
    expect(4, 1, 101, 20);
    expect(0, 2, 102, -20);
    ProfileTabMemory.write(1, 101, -20, 8);
    expect(8, 1, 101, -20);
    expect(4, 1, 101, 20);
    ProfileTabMemory.write(1, 102, 20, 3);
    expect(3, 1, 102, 20);
    expect(4, 1, 101, 20);
    final int capacity = ProfileTabMemory.CAPACITY;
    for (int i = 0; i < capacity; i++) {
      ProfileTabMemory.write(7, 200, 1000 + i, 4);
    }
    expect(-1, 1, 101, 20);
    expect(4, 7, 200, 1000);
    ProfileTabMemory.write(7, 200, 2000, 2);
    expect(4, 7, 200, 1000);
    expect(-1, 7, 200, 1001);
    expect(2, 7, 200, 2000);
    System.out.println("profile tab LRU: 19 assertions passed");
  }
}
JAVA
javac -d "$tmp" "$tmp"/*.java "$src/ProfileTabMemory.java"
java -cp "$tmp" org.telegram.ui.ProfileTabMemoryTest
