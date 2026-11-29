package com.exteragram.messenger.preferences.utils

import android.widget.Toast
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.BaseFragment

/** Yumigram fallback for exteraGram's cross-preferences search and alias registry. */
object SettingsRegistry {
    const val deeplinkPrefix = "yumigramplugins"
    const val deeplinkPluginIdQueryKey = "plugin_id"
    const val deeplinkSettingQueryKey = "setting"
    const val SHRUG_MAN = "🤷‍♂️"

    @JvmStatic
    fun getInstance(): SettingsRegistry = this

    @JvmStatic
    fun markAsNewFeature(alias: String): Boolean = false

    fun onSettingNotFound(fragment: BaseFragment?) {
        val activity = fragment?.parentActivity ?: return
        Toast.makeText(activity, LocaleController.getString(R.string.PluginSettingNotFound), Toast.LENGTH_SHORT).show()
    }
}
