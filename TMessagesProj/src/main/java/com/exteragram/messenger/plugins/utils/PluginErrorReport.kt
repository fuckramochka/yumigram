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
import org.telegram.messenger.FileLog
import org.telegram.messenger.yumigram.PluginConfig
import java.io.BufferedReader
import java.io.FileInputStream
import java.io.InputStreamReader

/** Builds a copy-ready diagnostics report for plugin installation errors. */
object PluginErrorReport {
    private const val LOG_TAIL_LINES = 80

    private val traces = LinkedHashMap<String, LinkedHashSet<String>>()

    internal fun trace(pluginId: String, stage: String) {
        if (!TestPythonSdk.enabled) return
        val entry = stage.take(400)
        synchronized(traces) {
            if (pluginId !in traces && traces.size >= 100) traces.remove(traces.keys.first())
            val stages = traces.getOrPut(pluginId) { LinkedHashSet() }
            if (stages.size >= 24 && entry !in stages) stages.remove(stages.first())
            stages.add(entry)
        }
    }

    @JvmStatic
    fun build(pluginId: String?, error: String?): String = buildString {
        appendLine("=== Yumigram plugin diagnostics ===")
        appendLine("time: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())}")
        appendLine("app: ${BuildVars.BUILD_VERSION_STRING} (code ${BuildVars.BUILD_VERSION})")
        appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.SDK_INT}, ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("plugin: ${pluginId ?: "unknown"}")
        appendLine("engine enabled: ${PluginConfig.enabled}, safe mode: ${PluginConfig.safeMode}, local AI: ${org.telegram.messenger.yumigram.YumiConfig.isLocalAi()}")
        appendLine("engine initialized: ${PluginsController.getInstance().isInitialized()}")
        appendLine("python engine available: ${runCatching {
            PluginsController.getEngines()[PluginsConstants.PYTHON]?.isEngineAvailable() == true
        }.getOrDefault(false)}")
        appendLine("SDK version: ${PythonPluginsEngine.SDK_VERSION ?: "null"}")
        appendLine("SDK state: ${PythonPluginsEngine.getSdkStateName()}")
        appendLine("python started: ${PythonPluginsEngine.isPythonStarted()}")
        appendLine("SDK error: ${PythonPluginsEngine.getLastSdkError() ?: "none"}")
        if (PluginConfig.safeMode) {
            appendLine("NOTE: safe mode is ON — disable it in Yumigram settings → Ghost mode → Plugins")
        }
        appendLine()
        appendLine("--- error ---")
        appendLine(error?.take(8000) ?: "no error message")
        appendLine()
        if (TestPythonSdk.enabled) {
            appendLine("Test SDK: ${TestPythonSdk.activeId ?: "none"}")
            appendLine("--- compatibility trace ---")
            synchronized(traces) {
                for ((id, stages) in traces) {
                    if (pluginId != null && id != pluginId) continue
                    appendLine(id)
                    stages.forEach { appendLine("  $it") }
                }
            }
        }
        appendLine("--- log tail ---")
        appendLine(readLogTail())
    }

    private fun readLogTail(): String {
        val file: java.io.File = try {
            FileLog.getCurrentLogFile()
        } catch (e: Throwable) {
            null
        } ?: run {
            val dir = try {
                org.telegram.messenger.AndroidUtilities.getLogsDir()
            } catch (e: Throwable) {
                null
            }
            dir?.listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.maxByOrNull { it.lastModified() }
        } ?: return "log file unavailable"
        if (!file.isFile) return "log file unavailable"
        return try {
            val lines = ArrayList<String>()
            FileInputStream(file).use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        lines.add(line.orEmpty())
                        if (lines.size > LOG_TAIL_LINES) lines.removeAt(0)
                    }
                }
            }
            lines.joinToString("\n").ifEmpty { "log is empty" }
        } catch (e: Throwable) {
            "failed to read log: ${e.javaClass.simpleName}: ${e.message}"
        }
    }
}
