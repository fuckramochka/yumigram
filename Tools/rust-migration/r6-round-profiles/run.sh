#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
dir=TMessagesProj/src/main/java/org/telegram/utils/roundvideo
git -C "$root" show "$base:$dir/RoundVideoShapes.java" > "$work/baseline.java"
python3 "$here/generate.py" "$work/baseline.java" "$work/src"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" "$work/src/"*.java "$root/$dir/RoundVideoShapes.java" "$here/ProfileInitProof.java"
java -cp "$work/classes" org.telegram.utils.roundvideo.ProfileInitProof
for shape in 0 1 2 3 4; do
    for backend in old lazy lazy old old lazy; do
        java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.utils.roundvideo.ProfileInitProof "$backend" "$shape"
    done
done
for i in 1 2 3;do java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.utils.roundvideo.ProfileInitProof warm;done
