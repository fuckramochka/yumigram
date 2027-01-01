"""Extract actual old/current controller missing-reference map assembly."""
from pathlib import Path
import sys
old=Path(sys.argv[1]).read_text()
current=Path(sys.argv[2]).read_text()
out=Path(sys.argv[3])
def extract(text):
    start=text.index('        final HashMap<Long, ArrayList<Integer>> missingByDialog')
    end=text.index('        if (!isCurrent(this)) return;',start)
    return text[start:end].replace("messageCache.containsKey(ref)","cached.contains(ref)")
assert 'if (!allowed(m) || !key(m).equals(expectedRef)) continue;' in current
assert 'getMessagesByDialogAndIds(missingByDialog' in current
assert 'if (!isCurrent(this)) return;' in current
out.write_text("package org.telegram.ui.music;import java.util.*;final class MusicReferenceOwnerProof {\n"
    + "static Object old(List<String> orderedRefs,Set<String> cached){\n"+extract(old)
    + "return List.of(missingByDialog,dialogMidToRef);}\n"
    + "static Object current(List<String> orderedRefs,Set<String> cached){\n"+extract(current)
    + "return List.of(missingByDialog,dialogMidToRef);}\n}")
