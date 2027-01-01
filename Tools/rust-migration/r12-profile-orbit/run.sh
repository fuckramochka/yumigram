#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
path=TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftOrbit.java
git -C "$root" show "f04ace45b68add2621f5ff475fdb7a090ba56f4c:$path" | sed 's/ProfileGiftOrbit/ProfileGiftOrbitLegacy/g' > "$work/ProfileGiftOrbitLegacy.java"
git -C "$root" show f04ace45b68add2621f5ff475fdb7a090ba56f4c:TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileMusicPulseSource.java > "$work/Pulse.java"
python3 - "$work" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1]);s=(p/'Pulse.java').read_text()
start=s.index('    public double ripple(double delay) {')
(p/'ProfileMusicPulseSource.java').write_text('package org.telegram.ui.Stars;\nfinal class ProfileMusicPulseSource {\n'
+'public double on; final Pulse music = new Pulse();\nstatic final class Pulse { double beat,bass,energy; int recentCount; double[] recentSince=new double[5],recentAccent=new double[5]; }\n'
+s[start:])
PY
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" "$work/ProfileMusicPulseSource.java" "$work/ProfileGiftOrbitLegacy.java" "$root/$path" "$here/OrbitProof.java"
java -cp "$work/classes" org.telegram.ui.Stars.OrbitProof
