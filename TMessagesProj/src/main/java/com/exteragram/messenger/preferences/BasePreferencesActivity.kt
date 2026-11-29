package com.exteragram.messenger.preferences

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import org.telegram.messenger.AndroidUtilities
import org.telegram.ui.Components.UniversalFragment
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl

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
            BlurredBackgroundDrawableViewFactory(BlurredBackgroundProviderImpl.topPanel(resourceProvider)),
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

    override fun onLongClick(
        item: org.telegram.ui.Components.UItem,
        view: View,
        position: Int,
        x: Float,
        y: Float,
    ): Boolean = false
}
