#!/usr/bin/env python3
"""Explicit scoped destination affordances; source contract, not Android layout test."""
from pathlib import Path
import sys
root=Path(sys.argv[1] if len(sys.argv)>1 else '.').resolve()
base=root/'TMessagesProj/src/main/java/org/telegram/ui'
adapter=(base/'Components/UniversalAdapter.java').read_text()
cell=(base/'Cells/TextCell.java').read_text()
assert 'private int[] yumiTideNavigationIds;' in adapter
assert 'yumiTideNavigationIds = null;' in adapter
assert 'if (yumiTideControls == null || holderCreated || (listView != null && listView.isComputingLayout())) return;' in adapter
assert 'ids == null ? null : ids.clone()' in adapter
assert 'java.util.Arrays.sort(yumiTideNavigationIds)' in adapter
assert adapter.index('cell.setTideNavigation(tide && yumiTideNavigationIds != null') < adapter.index('cell.setTextAndSticker(item.text')
assert 'item.enabled && !item.locked && !item.red' in adapter
assert 'java.util.Arrays.binarySearch(yumiTideNavigationIds, item.id) >= 0' in adapter
assert 'navigation && resourcesProvider instanceof org.telegram.ui.Components.yumior.YumiorControls' in cell
assert 'leftPadding + (tideNavigation ? 18 : 0)' in cell
assert 'final int end = dp(tideEndPaddingDp());' in cell
assert 'getMeasuredWidth() - (LocaleController.isRTL ? dividerLeft : dividerEnd)' in cell
assert 'isTideCompactRow() && heightDp == 50 ? 48 : Math.max(50, heightDp)' in cell
assert 'tideTextSize(isTideCompactRow() ? 15 : 16)' in cell
assert 'tideTextSize(isTideCompactRow() ? 13 : 14)' in cell
assert 'if (isTideCompactRow()) return colourful ? 62 : 60;' in cell
assert 'width - dp(tideEndPaddingDp()) - w' in cell
assert 'final float dx = rtl ? -dp(3) : dp(3);' in cell
assert 'drawLoading || drawLoadingProgress > 0f' in cell
assert 'getWidth() < dp(112)' in cell
assert 'drawTideNavigation(canvas);' in cell
# Existing full canonical accessibility value and non-interactive wrapping preserved.
assert 'this.valueText != null ? this.valueText : valueTextView.getText()' in cell
assert 'tideWrappedValueView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)' in cell
assert 'YumiorRowLayout.plan(content' in cell
gray=(base/'Cells/GraySectionCell.java').read_text()
surface=(base/'Components/yumior/YumiorGroupSurface.java').read_text()
assert 'setYumiTideGroupedRowsEnabled(boolean enabled)' in adapter
assert 'tide && yumiTideGroupedRowsEnabled && viewType == VIEW_TYPE_TEXT' in adapter
assert 'prevItem == null || prevItem.viewType != VIEW_TYPE_TEXT' in adapter
assert 'nextItem == null || nextItem.viewType != VIEW_TYPE_TEXT' in adapter
assert 'cell.setTideGroupedRow(grouped);' in adapter
assert 'if (yumiTideGroupedRowsEnabled) notifyTideGroupEdgeChanges();' in adapter
assert 'int oldPosition = oldItems.indexOf(item);' in adapter
assert 'tideGroupEdges(oldItems, oldPosition) != tideGroupEdges(items, position)' in adapter
assert 'notifyItemChanged(position);' in adapter

assert 'tide && viewType == VIEW_TYPE_CHECK && item.text != null && !TextUtils.isEmpty(item.textValue)' in adapter
assert 'checkCell.setTextAndValueAndCheck(item.text.toString(), item.textValue.toString(),' in adapter
assert 'checkCell.setTextAndCheck(item.text, item.checked, divider);' in adapter

assert 'sectionCell.setTideResetAction(item.text, item.subtext, item.clickCallback);' in adapter
assert 'sectionCell.clearTideResetAction();' in adapter
assert 'tideResetAction.setOnClickListener(listener);' in gray
assert 'TextUtils.concat(action, ": ", title)' in gray
assert 'LayoutHelper.createFrame(48, LayoutHelper.MATCH_PARENT' in gray
assert 'titleWidth = Math.max(1, width - dp(sectionPaddingDp * 2 + 48))' in gray
assert 'height = Math.max(height, textView.getMeasuredHeight() + dp(12))' in gray
assert 'old instanceof YumiorGroupSurface' in surface
assert 'canvas.drawRect(b, paint)' in surface
assert 'Theme.key_windowBackgroundGray, provider' in surface
assert 'if (last && b.height() > 0)' in surface
assert 'canvas.drawRect(b.left + inset, b.bottom - 1, b.right - inset, b.bottom, paint)' in surface
assert 'addRoundRect' not in surface
controls=(base/'Components/yumior/YumiorControls.java').read_text()
assert 'ThemeBind.backgroundColor(view, Theme.key_windowBackgroundGray, this);' in controls
print('PASS native destination, connected sheet and section boundaries, recycle reset, accessible 48dp section action, RTL/full value scope')
