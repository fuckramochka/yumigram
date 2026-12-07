@file:JvmName("ExteraConfig")

package com.exteragram.messenger

import android.content.SharedPreferences
import androidx.core.content.edit
import org.telegram.messenger.yumigram.PluginConfig

/** Small compatibility layer for plugin screens that used exteraGram's global preferences. */
private val pluginPrefs: SharedPreferences
    get() = PluginConfig.configurationPreferences()

val preferences: SharedPreferences
    get() = pluginPrefs

val editor: SharedPreferences.Editor
    get() = pluginPrefs.edit()

var pluginsEngine: Boolean
    get() = PluginConfig.enabled
    set(value) { PluginConfig.enabled = value }

var pluginsSafeMode: Boolean
    get() = PluginConfig.safeMode
    set(value) { PluginConfig.safeMode = value }

var pluginsDevMode: Boolean
    get() = PluginConfig.devMode
    set(value) { PluginConfig.devMode = value }

var pluginsPySdkAutoUpdate: Boolean
    get() = PluginConfig.sdkAutoUpdate
    set(value) { PluginConfig.sdkAutoUpdate = value }

var pluginsPySdkBetaVersions: Boolean
    get() = PluginConfig.sdkBetaVersions
    set(value) { PluginConfig.sdkBetaVersions = value }

var pluginsDisableArtOpts: Boolean
    get() = PluginConfig.disableArtOptions
    set(value) { PluginConfig.disableArtOptions = value }

var pluginsStaticAnalysis: Boolean
    get() = pluginPrefs.getBoolean("pluginsStaticAnalysis", true)
    set(value) { pluginPrefs.edit { putBoolean("pluginsStaticAnalysis", value) } }

var pluginsUnknownSources: Boolean
    get() = pluginPrefs.getBoolean("pluginsUnknownSources", false)
    set(value) { pluginPrefs.edit { putBoolean("pluginsUnknownSources", value) } }

var pluginsCompactView: Boolean
    get() = pluginPrefs.getBoolean("pluginsCompactView", false)
    set(value) { pluginPrefs.edit { putBoolean("pluginsCompactView", value) } }

var pinnedPlugins: Set<String>
    get() = PluginConfig.pinnedPlugins
    set(value) { PluginConfig.pinnedPlugins = value }

var sectionsSeparatedHeaders: Boolean
    get() = pluginPrefs.getBoolean("yumi_plugins_separated_headers", true)
    set(value) { pluginPrefs.edit { putBoolean("yumi_plugins_separated_headers", value) } }

fun getSectionRadiusDp(): Int = org.telegram.messenger.yumigram.style.UiStyleManager.shapes().sectionRadius

fun getAvatarCorners(size: Float): Int = org.telegram.messenger.yumigram.style.UiStyleManager.avatarRadius((size / 2f).toInt()).coerceAtLeast(0)
