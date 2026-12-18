#!/usr/bin/env python3
"""Replay real composer dismissal boundaries under deterministic, offline queues."""
import argparse
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory

repo = Path(__file__).resolve().parents[2]
parser = argparse.ArgumentParser()
parser.add_argument("--activity", type=Path,
                    default=repo / "TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java")
activity = parser.parse_args().activity.read_text()
enter = (repo / "TMessagesProj/src/main/java/org/telegram/ui/Components/ChatActivityEnterView.java").read_text()


def between(source, start, stop, after=0):
    index = source.index(start, after)
    return source[index:source.index(stop, index + len(start))]


close_listener = activity.index("replyCloseImageView.setOnClickListener(v -> {")
inline = between(activity, "            } else if (fieldPanelShown == 4) {", "\n            } else {", close_listener)
inline = inline.split("\n", 1)[1]
options = between(activity, "            protected void removeLink() {", "\n\n            @Override",
                  activity.index("private void openForwardingPreview(int startTab)"))
debounce = between(activity, "            if (waitingForCharaterEnterRunnable != null)", "\n            if (emojiAnimationsOverlay != null)",
                   activity.index("public void onTextChanged(final CharSequence text"))
helper = re.search(r"^    private void invalidateDismissedLinkPreview\(\) \{[\s\S]*?^    \}", activity, re.M)
field = re.search(r"^    private volatile int linkPreviewDismissalVersion;$", activity, re.M)
search = between(activity, "    public void searchLinks(", "\n    private HashMap<String, TLRPC.WebPage> lastLinkPreviewResults;")
capture = re.search(r"^        final int dismissalVersion = linkPreviewDismissalVersion;\n", search, re.M)
search_prefix = (capture[0] if capture else "") + between(
    search, "        final MessagesController messagesController", "        Utilities.searchQueue.postRunnable")
start_guard = search.split("        Utilities.searchQueue.postRunnable(() -> {\n", 1)[1].split("            boolean requestAnyway", 1)[0]
end_guard = search.split("            final String firstUrl", 1)[1].split("\n", 1)[1].split(
    "            if (currentEncryptedChat != null && messagesController.secretWebpagePreview == 2)", 1)[0]
callback = between(search, "            final int myId = ++waitingForWebpageId;", "\n        });\n    }")
# Exercise the generation gates before the real branch effects, without an alert, preferences or a chat.
queued = search.split("AndroidUtilities.runOnUIThread(() -> {\n")
assert "foundWebPage = null;" in queued[1] and "foundWebPage = null;" in queued[2]
assert "AlertDialog.Builder builder" in queued[3]
auxiliary_cases = []
for kind, branch in enumerate(queued[1:4]):
    gate = re.match(r"\s*if \(dismissalVersion != linkPreviewDismissalVersion\) return;", branch)
    gate_code = gate[0] if gate else ""
    auxiliary_cases.append(f"case {kind} -> AndroidUtilities.runOnUIThread(() -> {{"
                           f"{gate_code}\nauxiliaryEffects++;\n}});")
assert "chatActivityEnterView.setWebPage(webPage, true);" in activity
assert "messageWebPageSearch = searchWebPages;" in enter
subs = {
    "@@FIELD@@": field[0] if field else "",
    "@@HELPER@@": helper[0] if helper else "",
    "@@INLINE@@": inline,
    "@@OPTIONS@@": options,
    "@@DEBOUNCE@@": debounce,
    "@@PREFIX@@": search_prefix,
    "@@START_GUARD@@": start_guard,
    "@@END_GUARD@@": end_guard,
    "@@CALLBACK@@": callback,
    "@@AUX_CAPTURE@@": capture[0] if capture else "",
    "@@AUX_CASES@@": "\n".join(auxiliary_cases),
}
probe = Path(__file__).with_name("LinkPreviewDismissalTest.java.in").read_text()
for marker, content in subs.items():
    assert probe.count(marker) == 1, marker
    probe = probe.replace(marker, content)
with TemporaryDirectory(prefix="yumi-preview-policy-") as work:
    source = Path(work) / "LinkPreviewDismissalTest.java"
    source.write_text(probe)
    subprocess.run([os.environ.get("JAVAC", "javac"), "-d", work, str(source)], check=True)
    subprocess.run([os.environ.get("JAVA", "java"), "-cp", work, "LinkPreviewDismissalTest"], check=True)
