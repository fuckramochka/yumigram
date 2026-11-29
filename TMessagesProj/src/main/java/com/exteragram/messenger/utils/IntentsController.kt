/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.utils

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.exteragram.messenger.plugins.PluginsController
import com.exteragram.messenger.plugins.catalog.PluginRepositoryLinks
import com.exteragram.messenger.preferences.utils.SettingsRegistry
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.R
import org.telegram.ui.LaunchActivity
import java.io.File
import java.io.IOException
import java.util.Locale

/** Intent entry point for plugin deep links and external `.plugin` files. */
object IntentsController {
    const val SAFE_MODE_INTENT = "com.exteragram.plugins.safemode"
    private const val MAX_IMPORT_BYTES = 64L * 1024L * 1024L
    private val supportedFileExtensions = setOf("plugin")

    fun handleIntent(intent: Intent): Boolean {
        if (intent.action == SAFE_MODE_INTENT) {
            org.telegram.messenger.yumigram.PluginConfig.safeMode = true
            val controller = PluginsController.getInstance()
            if (org.telegram.messenger.yumigram.PluginConfig.enabled && controller.isInitialized()) {
                controller.restart(true)
            }
            return true
        }
        if (intent.action != Intent.ACTION_VIEW) return false
        val uri = intent.data ?: return false
        val fragment = LaunchActivity.getSafeLastFragment()

        if (handlePluginDeepLink(uri, fragment)) return true

        val extension = getExtension(uri) ?: return false
        if (extension !in supportedFileExtensions) return false
        if (fragment == null) return false

        val imported = try {
            copyPluginToCache(uri)
        } catch (e: Exception) {
            FileLog.e("Failed to import plugin file from intent", e)
            null
        }
        if (imported == null) {
            org.telegram.ui.Components.BulletinFactory.of(fragment)
                .createErrorBulletin(org.telegram.messenger.LocaleController.getString(R.string.ErrorOccurred))
                .show()
        } else {
            PluginsController.getInstance().showInstallDialog(fragment, imported.absolutePath, false)
        }
        return true
    }

    private fun handlePluginDeepLink(uri: Uri, fragment: org.telegram.ui.ActionBar.BaseFragment?): Boolean {
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme == "tg" && uri.host == "safemode") {
            org.telegram.messenger.yumigram.PluginConfig.safeMode = true
            val controller = PluginsController.getInstance()
            if (org.telegram.messenger.yumigram.PluginConfig.enabled && controller.isInitialized()) {
                controller.restart(true)
            }
            return true
        }

        val isTelegramLink = scheme in setOf("https", "http") && uri.host in
            setOf("t.me", "telegram.me", "telegram.dog", "telegram.org")
        if (scheme == "tg" && uri.host == SettingsRegistry.deeplinkPrefix ||
            isTelegramLink && uri.pathSegments.firstOrNull() == SettingsRegistry.deeplinkPrefix
        ) {
            if (fragment != null) {
                val pluginId = uri.getQueryParameter(SettingsRegistry.deeplinkPluginIdQueryKey)
                val alias = uri.getQueryParameter(SettingsRegistry.deeplinkSettingQueryKey)
                if (!pluginId.isNullOrBlank() && !alias.isNullOrBlank()) {
                    PluginsController.getInstance().openPluginSetting(pluginId, alias, fragment)
                } else {
                    SettingsRegistry.onSettingNotFound(fragment)
                }
            }
            return true
        }

        if (!isTelegramLink || fragment == null || uri.pathSegments.firstOrNull() != "exteraPluginRepo") {
            return false
        }
        val username = uri.getQueryParameter("c")
        val gitUrl = uri.getQueryParameter("git")
        when {
            !username.isNullOrBlank() -> PluginsController.getInstance().openRepositoryLink(fragment, username)
            !gitUrl.isNullOrBlank() -> PluginsController.getInstance().openGitRepositoryLink(fragment, gitUrl)
            else -> return false
        }
        return true
    }

    private fun getExtension(uri: Uri): String? {
        val context = ApplicationLoader.applicationContext
        val displayName = if (ContentResolver.SCHEME_CONTENT == uri.scheme) {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull()
        } else null
        val name = displayName ?: uri.lastPathSegment ?: return null
        return name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    }

    private fun copyPluginToCache(uri: Uri): File? {
        val context = ApplicationLoader.applicationContext
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val targetDir = File(ApplicationLoader.getFilesDirFixed(), "plugins/imports")
        if (!targetDir.exists() && !targetDir.mkdirs()) throw IOException("Cannot create plugin import directory")
        val target = File.createTempFile("plugin-", ".plugin", targetDir)
        try {
            input.use { source ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var size = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        size += count
                        if (size > MAX_IMPORT_BYTES) throw IOException("Plugin file exceeds the 64 MiB import limit")
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            return target
        } catch (e: Exception) {
            target.delete()
            throw e
        }
    }
}
