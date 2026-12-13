/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.plugins.utils

import android.os.Build
import com.exteragram.messenger.plugins.PluginsConstants
import com.exteragram.messenger.plugins.PluginsController
import com.exteragram.messenger.plugins.PythonPluginsEngine
import com.exteragram.messenger.plugins.TestPythonSdk
import org.telegram.messenger.BuildVars
import org.telegram.messenger.R
import org.telegram.messenger.yumigram.PluginConfig
import org.telegram.messenger.yumigram.util.YumiLocale

/** Builds a copy-ready diagnostics report for plugin installation errors. */
object PluginErrorReport {
    private val traces = LinkedHashMap<String, LinkedHashSet<String>>()

    internal fun trace(pluginId: String, stage: String) {
        if (!TestPythonSdk.enabled) return
        val safeId = safePluginId(pluginId) ?: return
        val entry = safeStage(stage)
        synchronized(traces) {
            if (safeId !in traces && traces.size >= 100) traces.remove(traces.keys.first())
            val stages = traces.getOrPut(safeId) { LinkedHashSet() }
            if (stages.size >= 24 && entry !in stages) stages.remove(stages.first())
            stages.add(entry)
        }
    }

    @JvmStatic
    fun build(pluginId: String?, error: String?): String = buildString {
        val safeId = pluginId?.let { safePluginId(it) }
        appendLine("=== Yumigram plugin diagnostics ===")
        appendLine("time: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())}")
        appendLine("app: ${BuildVars.BUILD_VERSION_STRING} (code ${BuildVars.BUILD_VERSION})")
        appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.SDK_INT}, ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("plugin: ${safeId ?: "unknown"}")
        appendLine("engine enabled: ${PluginConfig.enabled}, safe mode: ${PluginConfig.safeMode}, local AI: ${org.telegram.messenger.yumigram.YumiConfig.isLocalAi()}")
        appendLine("engine initialized: ${PluginsController.getInstance().isInitialized()}")
        appendLine("python engine available: ${runCatching {
            PluginsController.getEngines()[PluginsConstants.PYTHON]?.isEngineAvailable() == true
        }.getOrDefault(false)}")
        appendLine("SDK version: ${PythonPluginsEngine.SDK_VERSION ?: "null"}")
        appendLine("SDK state: ${PythonPluginsEngine.getSdkStateName()}")
        appendLine("python started: ${PythonPluginsEngine.isPythonStarted()}")
        appendLine("SDK error: ${safeErrorCategory(PythonPluginsEngine.getLastSdkError())}")
        if (PluginConfig.safeMode) {
            appendLine(YumiLocale.getString(R.string.YumiPluginSafeModeReportHint))
        }
        appendLine()
        appendLine("--- error ---")
        appendLine(safeErrorCategory(error))
        appendLine()
        if (TestPythonSdk.enabled) {
            appendLine("Test SDK mode: enabled")
            appendLine("--- compatibility trace ---")
            synchronized(traces) {
                for ((id, stages) in traces) {
                    if (pluginId != null && id != safeId) continue
                    appendLine(id)
                    stages.forEach { appendLine("  $it") }
                }
            }
        }
        appendLine("Raw application logs and message contents are omitted for privacy.")
    }

    /** Never copy arbitrary exception text or log lines into a report: they may contain chat data or secrets. */
    private fun safeErrorCategory(error: String?): String {
        val value = error.orEmpty().lowercase()
        return when {
            value.contains("signature") || value.contains("signed") -> "Signature validation failed"
            value.contains("abi") || value.contains("architecture") -> "Unsupported or mismatched CPU architecture"
            value.contains("http") && Regex("\\b[45]\\d\\d\\b").containsMatchIn(value) -> "HTTP request failed"
            value.contains("timeout") || value.contains("timed out") -> "Network request timed out"
            value.contains("connect") || value.contains("network") || value.contains("socket") -> "Network connection failed"
            value.contains("zip") || value.contains("archive") || value.contains("malformed") -> "Plugin package could not be read"
            value.contains("permission") || value.contains("denied") -> "Permission check failed"
            error.isNullOrBlank() -> "No error details available"
            else -> "Technical error details omitted to protect private data"
        }
    }

    private fun safeStage(stage: String): String = when {
        stage.startsWith("Validating plugin") -> "Validating plugin"
        stage.startsWith("Loading plugin") -> "Loading plugin"
        stage.startsWith("Startup failed") -> "Startup failed"
        stage.startsWith("Registered event hook") -> "Registered event hook"
        stage.startsWith("Dispatched event hook") -> "Dispatched event hook"
        else -> "Plugin diagnostic event"
    }

    /** Plugin ids are normally file stems. Reject arbitrary labels that could contain private text. */
    private fun safePluginId(value: String): String? = value
        .takeIf { it.length in 1..80 && it.matches(Regex("[A-Za-z0-9._-]+")) }

}
