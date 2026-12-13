package com.exteragram.messenger.plugins

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.os.Build
import android.os.SystemClock
import android.system.Os
import com.chaquo.python.PyException
import org.json.JSONArray
import org.json.JSONObject
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.BuildVars
import org.telegram.messenger.FileLog
import java.io.File
import java.io.OutputStream
import java.time.Instant

/** Records structured plugin diagnostics when the user starts a session. */
object PluginTestSession {
    private const val FILE_LIMIT = 512 * 1024
    private const val REPEAT_INTERVAL_MS = 2_000L
    private val pythonErrorType = Regex("^[A-Za-z_][A-Za-z0-9_.]{0,120}(?:Error|Exception|Warning)(?=:)")
    private val identifier = Regex("[^A-Za-z0-9_.\u0024-]")
    private val lock = Any()
    private val directory get() = File(ApplicationLoader.applicationContext.filesDir, "plugin-test-session")
    private val metadata get() = File(directory, "session")
    private val current get() = File(directory, "events.jsonl")
    private val previous get() = File(directory, "previous.jsonl")
    @Volatile private var state: Session? = null
    @Volatile private var loaded = false
    private val recentEvents = LinkedHashMap<String, Long>()

    private data class Session(val started: Long, val stopped: Long = 0L)

    val recording: Boolean get() = session()?.stopped == 0L
    val hasReport: Boolean get() = session() != null

    fun toggle() = synchronized(lock) {
        val now = System.currentTimeMillis()
        val old = session()
        val next = if (old?.stopped == 0L) {
            old.copy(stopped = now)
        } else {
            directory.mkdirs()
            check(!current.exists() || current.delete())
            check(!previous.exists() || previous.delete())
            recentEvents.clear()
            Session(now)
        }
        val pending = File(directory, "session.tmp")
        pending.writeText("${next.started} ${next.stopped}")
        Os.rename(pending.path, metadata.path)
        state = next
        if (next.stopped == 0L) append(null, "session_started", null, null)
    }

    @JvmStatic
    fun isRecording(): Boolean = recording

    @JvmStatic
    fun pythonLog(plugin: String, level: Int, exceptionType: String?) {
        record(plugin, if (level >= 6) "python_error" else "python_warning", exceptionType)
    }

    internal fun record(plugin: String?, event: String, detail: String? = null, error: Throwable? = null) {
        if (error != null) org.telegram.messenger.yumigram.YumiDiagnostics.record(
            org.telegram.messenger.yumigram.YumiDiagnostics.Event.PLUGIN_ERROR
        )
        if (!recording) return
        synchronized(lock) {
            if (state?.stopped != 0L) return
            runCatching { append(plugin, event, detail, error) }
                .onFailure { FileLog.e("Could not record plugin test event", it) }
        }
    }

    internal fun export(output: OutputStream) {
        val (session, lines) = synchronized(lock) {
            checkNotNull(session()) to listOf(previous, current).filter(File::isFile).flatMap(File::readLines)
        }
        val counts = LinkedHashMap<String, Int>()
        val events = lines.mapNotNull { line ->
            runCatching { JSONObject(line) }.getOrNull()?.let { line to it }
        }
        for ((_, event) in events) {
            val kind = event.optString("event")
            if (kind.endsWith("_error") || kind.endsWith("_warning") || kind == "plugin_unresponsive") {
                val label = listOf(
                    event.optString("plugin"), kind, event.optString("detail"),
                    event.optString("exception"), event.optString("frame")
                ).filter(String::isNotEmpty).joinToString(" / ")
                counts[label] = counts.getOrDefault(label, 0) + 1
            }
        }

        output.bufferedWriter().use { writer ->
            writer.appendLine("Yumigram plugin compatibility report")
            writer.appendLine("Session started: ${Instant.ofEpochMilli(session.started)}")
            writer.appendLine("Session ended: ${if (session.stopped == 0L) "still recording" else Instant.ofEpochMilli(session.stopped)}")
            writer.appendLine("App: ${BuildVars.BUILD_VERSION_STRING} (${BuildVars.BUILD_VERSION})")
            writer.appendLine("Android API: ${Build.VERSION.SDK_INT}")
            writer.appendLine("SDK: ${sdkLabel()}")
            writer.appendLine()
            writer.appendLine("Failures and warnings in the retained events")
            for ((label, count) in counts.entries.sortedByDescending { it.value }) {
                writer.appendLine("$count × $label")
            }
            writer.appendLine()
            writer.appendLine("Android process exits")
            for (exit in processExits(session)) writer.appendLine(exit)
            writer.appendLine()
            writer.appendLine("Recent events (JSON Lines)")
            for ((line, _) in events) writer.appendLine(line)
        }
    }

    private fun session(): Session? {
        if (!loaded) synchronized(lock) {
            if (!loaded) {
                val parts = runCatching { metadata.readText().split(' ') }.getOrDefault(emptyList())
                val start = parts.getOrNull(0)?.toLongOrNull()
                val end = parts.getOrNull(1)?.toLongOrNull()
                if (start != null && end != null) state = Session(start, end)
                loaded = true
            }
        }
        return state
    }

    private fun safe(value: String?) = value?.take(160)?.replace(identifier, "_")

    private fun sdkLabel() = listOfNotNull(
        safe(PythonPluginsEngine.SDK_VERSION), TestPythonSdk.activeId,
    ).joinToString(" / ").ifEmpty { "unknown" }

    private fun append(plugin: String?, event: String, detail: String?, error: Throwable?) {
        val exception = generateSequence(error) { it.cause }.take(5).lastOrNull()
        val frames = exception?.stackTrace.orEmpty().take(10).map {
            "${safe(it.className)}.${safe(it.methodName)}:${it.lineNumber}"
        }
        val pythonType = (exception as? PyException)?.message?.let { pythonErrorType.find(it)?.value }
        val type = safe(pythonType ?: exception?.javaClass?.name)
        val method = safe(detail)
        val pluginId = safe(plugin)
        val identity = listOf(pluginId, event, method, type, frames.firstOrNull()).joinToString("|")
        val now = SystemClock.elapsedRealtime()
        val last = recentEvents[identity]
        if (last != null && now - last < REPEAT_INTERVAL_MS) return
        if (recentEvents.size >= 1024 && last == null) recentEvents.remove(recentEvents.keys.first())
        recentEvents[identity] = now

        if (current.length() >= FILE_LIMIT) Os.rename(current.path, previous.path)
        val version = plugin?.let { PluginsController.getInstance().plugins[it]?.getVersion() }
        val json = JSONObject()
            .put("time", Instant.now().toString())
            .put("sdk", sdkLabel())
            .put("plugin", pluginId)
            .put("plugin_version", safe(version))
            .put("event", event)
            .put("detail", method)
            .put("exception", type)
            .put("frame", frames.firstOrNull())
            .put("frames", JSONArray(frames))
        current.appendText("$json\n")
    }

    private fun processExits(session: Session): List<String> {
        if (Build.VERSION.SDK_INT < 30) return listOf("Unavailable on this Android version")
        val context = ApplicationLoader.applicationContext
        return runCatching {
            context.getSystemService(ActivityManager::class.java)
                ?.getHistoricalProcessExitReasons(null, 0, 32).orEmpty()
                .filter { it.processName == context.packageName && it.timestamp >= session.started &&
                    (session.stopped == 0L || it.timestamp <= session.stopped) }
                .mapNotNull {
                    val reason = when (it.reason) {
                        ApplicationExitInfo.REASON_CRASH -> "Java crash"
                        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native crash"
                        ApplicationExitInfo.REASON_ANR -> "App not responding"
                        else -> return@mapNotNull null
                    }
                    "${Instant.ofEpochMilli(it.timestamp)} $reason"
                }
        }.getOrElse { listOf("Android exit history unavailable") }
    }
}
