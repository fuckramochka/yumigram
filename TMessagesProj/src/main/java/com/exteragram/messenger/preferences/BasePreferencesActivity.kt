package com.exteragram.messenger.preferences

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Cells.CheckBoxCell
import org.telegram.ui.Cells.TextCheckCell
import org.telegram.ui.Components.ItemOptions
import org.telegram.ui.Components.ShareAlert
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalFragment
import java.util.function.Consumer
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory

/** Plugin settings base adapted to yumigram's built-in UniversalFragment. */
abstract class BasePreferencesActivity : UniversalFragment() {
    protected open val pinnedHeaderHeight = 48f
    protected open val pinnedHeaderMargin = 0f
    protected open val pinnedHeaderGap = 0f
    private var pinnedHeader: View? = null
    private var pinnedHeaderVisible = true

    protected open fun needHideTitle(): Boolean = false

    protected open fun createPinnedHeader(
        context: Context,
        glassFactory: BlurredBackgroundDrawableViewFactory,
    ): View? = null

    override fun createView(context: Context): View {
        val root = super.createView(context)
        val header = createPinnedHeader(
            context,
            BlurredBackgroundDrawableViewFactory(null),
        )
        if (header != null) {
            pinnedHeader = header
            header.visibility = if (pinnedHeaderVisible) View.VISIBLE else View.GONE
            val top = AndroidUtilities.dp(pinnedHeaderMargin + pinnedHeaderGap)
            contentView.addView(
                header,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    AndroidUtilities.dp(pinnedHeaderHeight),
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                ).apply { topMargin = top },
            )
            listView.setPadding(
                listView.paddingLeft,
                AndroidUtilities.dp(pinnedHeaderHeight + pinnedHeaderMargin + pinnedHeaderGap),
                listView.paddingRight,
                listView.paddingBottom,
            )
        }
        return root
    }

    fun setPinnedHeaderVisible(visible: Boolean, animated: Boolean) {
        pinnedHeaderVisible = visible
        pinnedHeader?.let { header ->
            header.animate().cancel()
            if (animated) {
                if (visible) {
                    header.alpha = 0f
                    header.visibility = View.VISIBLE
                    header.animate().alpha(1f).setDuration(180).start()
                } else {
                    header.animate().alpha(0f).setDuration(180).withEndAction {
                        if (!pinnedHeaderVisible) header.visibility = View.GONE
                    }.start()
                }
            } else {
                header.alpha = if (visible) 1f else 0f
                header.visibility = if (visible) View.VISIBLE else View.GONE
            }
        }
    }

    fun scrollToItem(itemId: Int) {
        if (listView.adapter == null) return
        val position = listView.findPositionByItemId(itemId)
        if (position in 0 until (listView.adapter?.itemCount ?: 0)) {
            listView.layoutManager?.scrollToPositionWithOffset(position, AndroidUtilities.dp(80f))
            listView.highlightRow { listView.findPositionByItemId(itemId) }
        }
    }

    protected fun showRestartBulletin() {
        BulletinFactory.of(this).createSimpleBulletin(
            R.raw.info,
            LocaleController.getString(R.string.RestartRequired)
        ).show()
    }

    internal fun toggleBooleanSettingAndRefresh(item: UItem, stateSetter: Consumer<Boolean>) {
        val newValue = !item.checked
        stateSetter.accept(newValue)
        item.setChecked(newValue)
        when (val view = listView.findViewByItemId(item.id)) {
            is CheckBoxCell -> view.setChecked(newValue, true)
            is TextCheckCell -> view.isChecked = newValue
        }
        listView.adapter?.update(true)
    }

    protected fun showCopyLinkOptions(view: View, settingLink: String) {
        ItemOptions.makeOptions(this, view).apply {
            add(R.drawable.msg_copy, LocaleController.getString(R.string.CopyLink)) {
                if (AndroidUtilities.addToClipboard(settingLink)) {
                    BulletinFactory.of(this@BasePreferencesActivity)
                        .createCopyBulletin(LocaleController.getString(R.string.LinkCopied)).show()
                }
            }
            add(R.drawable.msg_share, LocaleController.getString(R.string.ShareLink)) {
                showShareLinkAlert(settingLink)
            }
            show()
        }
    }

    protected fun showShareLinkAlert(
        link: String,
        savedMessagesRes: Int = R.string.PluginRepositoryLinkToSavedMessages,
        userRes: Int = R.string.PluginRepositoryLinkToUser,
        chatsRes: Int = R.string.PluginRepositoryLinkToChats,
    ) {
        val activity = parentActivity ?: return
        val alert = ShareAlert(activity, null, link, false, link, false, resourceProvider)
        showDialog(alert)
    }

    internal fun uButton(
        id: Int,
        text: CharSequence,
        icon: Int = 0,
        value: CharSequence? = null,
        subtext: CharSequence? = null,
        showDivider: Boolean? = null,
        searchable: Boolean = true,
        linkAlias: String? = null,
        red: Boolean = false,
        accent: Boolean = false,
        prioritizeTitleOverValue: Boolean? = null,
    ): UItem = when {
        !subtext.isNullOrEmpty() -> UItem.asButtonWithSubtext(id, icon, text, subtext, 64, 60)
        !value.isNullOrEmpty() && icon != 0 -> UItem.asButton(id, icon, text, value)
        !value.isNullOrEmpty() -> UItem.asButton(id, text, value)
        icon != 0 -> UItem.asButton(id, icon, text)
        else -> UItem.asButton(id, text)
    }.apply {
        if (red) red()
        if (accent) accent()
        showDivider?.let { drawLine = it }
    }

    override fun onLongClick(
        item: org.telegram.ui.Components.UItem,
        view: View,
        position: Int,
        x: Float,
        y: Float,
    ): Boolean = false
}
