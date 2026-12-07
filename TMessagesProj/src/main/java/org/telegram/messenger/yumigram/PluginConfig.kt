package org.telegram.messenger.yumigram

import android.content.Context
import android.content.SharedPreferences
import org.telegram.messenger.ApplicationLoader

/** Preferences owned by the yumigram plugin runtime. */
object PluginConfig {
    private const val PREFS = "yumigram_config"
    private const val KEY_ENGINE = "yumi_plugins_enabled"
    private const val KEY_SAFE_MODE = "yumi_plugins_safe_mode"
    private const val KEY_DEV_MODE = "yumi_plugins_dev_mode"
    private const val KEY_SDK_AUTO_UPDATE = "yumi_plugins_sdk_auto_update"
    private const val KEY_SDK_BETA = "yumi_plugins_sdk_beta"
    private const val KEY_SDK_CHECK_TIME = "yumi_plugins_sdk_check_time"
    private const val KEY_ART_OPTIONS = "yumi_plugins_disable_art_options"
    private const val KEY_PINNED = "yumi_pinned_plugins"

    private fun prefs(): SharedPreferences = ApplicationLoader.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun configurationPreferences(): SharedPreferences = prefs()

    var enabled: Boolean
        get() = prefs().getBoolean(KEY_ENGINE, false)
        set(value) = prefs().edit().putBoolean(KEY_ENGINE, value).apply()

    var safeMode: Boolean
        get() = prefs().getBoolean(KEY_SAFE_MODE, false)
        set(value) = prefs().edit().putBoolean(KEY_SAFE_MODE, value).apply()

    var devMode: Boolean
        get() = prefs().getBoolean(KEY_DEV_MODE, false)
        set(value) = prefs().edit().putBoolean(KEY_DEV_MODE, value).apply()

    var sdkAutoUpdate: Boolean
        get() = prefs().getBoolean(KEY_SDK_AUTO_UPDATE, false)
        set(value) = prefs().edit().putBoolean(KEY_SDK_AUTO_UPDATE, value).apply()

    var sdkBetaVersions: Boolean
        get() = prefs().getBoolean(KEY_SDK_BETA, false)
        set(value) = prefs().edit().putBoolean(KEY_SDK_BETA, value).apply()

    var sdkUpdateScheduleTimestamp: Long
        get() = prefs().getLong(KEY_SDK_CHECK_TIME, 0L)
        set(value) = prefs().edit().putLong(KEY_SDK_CHECK_TIME, value).apply()

    var disableArtOptions: Boolean
        get() = prefs().getBoolean(KEY_ART_OPTIONS, false)
        set(value) = prefs().edit().putBoolean(KEY_ART_OPTIONS, value).apply()

    var pinnedPlugins: Set<String>
        get() = prefs().getStringSet(KEY_PINNED, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs().edit().putStringSet(KEY_PINNED, value.toSet()).apply()

    fun pluginPreferences(): SharedPreferences = ApplicationLoader.applicationContext
        .getSharedPreferences("plugin_settings", Context.MODE_PRIVATE)
}
