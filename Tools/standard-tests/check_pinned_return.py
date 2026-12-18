"""Check the production in-memory anchor predicate and navigation routing without an app."""
import re
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java").read_text()
anchor = re.search(r"    private record PinnedReadingAnchor.*?\n    }", source, re.S)[0]
for guard in (
    "if (returnFromPinnedStrip(inCaseLoading)) return;",
    "sideControlsButtonsLayout.setPageDownReturnsToReadingPosition(returnsToReadingPosition);",
    "sideControlsButtonsLayout.setPageDownReturnsToReadingPosition(false);",
    "if (!navigatingPinnedStrip) clearPinnedReadingAnchor();",
    "if (pinnedReadingAnchor == null && chatListView",
    "anchor.messageDialog() == dialog_id ? 0 : 1",
    "chatScrollHelperCallback.bottom = restoreReadingOffset, !restoreReadingOffset",
):
    assert guard in source, guard
layout = (root / "TMessagesProj/src/main/java/org/telegram/ui/Components/chat/layouts/ChatActivitySideControlsButtonsLayout.java").read_text()
for guard in (
    "buttonId == BUTTON_PAGE_DOWN && pageDownReturnsToReadingPosition",
    "LocaleController.getString(R.string.YumiReturnToReadingPosition)",
    "button.setContentDescription(getButtonDescription(buttonId));",
):
    assert guard in layout, guard
with tempfile.TemporaryDirectory() as dest:
    fixture = Path(dest, "PinnedFixture.java")
    fixture.write_text("class PinnedFixture {\n" + anchor + """
      public static void main(String [] args) {
        var a = new PinnedReadingAnchor(1, 1111L, 2222L, 3333L, 4444L, 555, -26);
        if (!a.belongsTo(1,1111L,2222L,3333L) ||
            a.belongsTo(2,1111L,2222L,3333L) || a.belongsTo(1,9999L,2222L,3333L) ||
            a.belongsTo(1,1111L,9999L,3333L) || a.belongsTo(1,1111L,2222L,9999L) ||
            a.messageDialog()!=4444L || a.id()!=555 || a.offset()!=-26) throw new AssertionError();
      }
    }
    """)
    subprocess.run(["java", str(fixture)], check=True)
print("Pinned return: 8 identity/offset assertions and 10 routing/label checks passed")
