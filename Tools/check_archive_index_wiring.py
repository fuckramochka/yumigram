#!/usr/bin/env python3
"""Check candidate archive screen wiring without running the UI or using records."""
import argparse
from pathlib import Path
import re


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("activity", type=Path)
    args = parser.parse_args()
    src = args.activity.read_text(encoding="utf-8")
    red = []

    def check(name, condition):
        print(("PASS " if condition else "FAIL ") + name)
        if not condition:
            red.append(name)

    render = src.partition("protected void fillItems(")[2].partition("protected void onClick(")[0]
    root = render.partition("if (!archiveScope.showingEntries())")[2].partition("String[] types")[0]
    check("Root index groups unique full-width chat IDs and displays All + empty state",
          all(piece in root for piece in (
              "ID_ALL_RECORDS", "YumiArchiveAllRecords", "YumiDeletedArchiveEmpty",
              "LinkedHashSet<Long>", "dialogs.add(message.dialogId)", "for (long dialogId : dialogs)",
          )))
    check("Owner guard precedes displaying the root index",
          "isArchiveOwnerCurrent(currentAccount, archiveOwner)" in
          render.partition("if (!archiveScope.showingEntries())")[0])
    check("Narrowed results preserve filters and show no results",
          "if (!archiveScope.includes(message.dialogId)) continue;" in render and
          "UItem.asButton(ID_FILTER" in render and "UItem.asButton(ID_PERIOD" in render and
          "grouped.isEmpty()" in render and "R.string.NoResult" in render)
    click = src.partition("protected void onClick(")[2].partition("protected boolean onLongClick(")[0]
    index, _, entries = click.partition("if (!archiveScope.showingEntries()) return;")
    check("New list taps use owner snapshots; All records opens global scope",
          "record ArchiveDestination(int account, long owner, Long dialogId)" in src and
          "instanceof ArchiveDestination" in index and
          "isArchiveOwnerCurrent(" in index and
          "archiveOwner" in index and "dialogId()" in index and
          "new ArchiveDestination(currentAccount, archiveOwner, null)" in root and
          "new ArchiveDestination(currentAccount, archiveOwner, dialogId)" in root)
    check("Result dispatch is still owner and chat scoped",
          "isArchiveOwnerCurrent(currentAccount, archiveOwner)" in entries and
          "if (!archiveScope.includes(message.dialogId)) return;" in entries)
    check("Existing search field resumes global search through All records",
          "archiveSearch.setShown(true, false)" in src and
          "onSearchCollapse() { query = \"\";" in src and
          "query = edit.getText().toString().trim()" in src)
    back = src.partition("public boolean onBackPressed(boolean invoked)")[2].partition("private void openEntries(")[0]
    check("Toolbar calls shared Back; Back resets transient search and filters",
          "if (id == -1 && onBackPressed(true)) finishFragment();" in src and
          all(piece in back for piece in ("if (invoked)", "archiveScope.returnToChats()",
                                          "query = \"\";", "filter = period = 0;",
                                          "customStartSeconds = customEndSeconds = 0;")))
    clear = entries.partition("if (item.id == ID_CLEAR)")[2]
    before_dialog, _, in_dialog = clear.partition("new org.telegram.ui.ActionBar.AlertDialog.Builder")
    scope = "archiveScope.canClear(query, filter, period)"
    check("Clear is restricted at render, click and confirmation, with Cancel inert",
          scope in render and scope in before_dialog and
          "isArchiveOwnerCurrent(currentAccount, archiveOwner)" in before_dialog and
          re.search(r"setNegativeButton\([^;]*?R\.string\.Cancel\), null\)", in_dialog) and
          "if (!isArchiveOwnerCurrent(account, owner))" in in_dialog and
          "if (!" + scope + ") return;" in in_dialog)
    return bool(red)


if __name__ == "__main__":
    raise SystemExit(main())
