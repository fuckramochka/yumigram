package com.exteragram.messenger.plugins

import android.content.pm.ApplicationInfo
import android.system.Os
import com.exteragram.messenger.plugins.utils.SdkSignature
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** Private SDK slots for the dedicated Android test build. */
internal object TestPythonSdk {
    private const val MAX_BYTES = 128L * 1024 * 1024
    private val root get() = File(ApplicationLoader.applicationContext.filesDir, "test-python-sdk")
    private val pending get() = File(root, "pending.zip")
    private val good get() = File(root, "good")
    private val trying get() = File(root, "trying")
    private val lock = Any()

    @Volatile
    var activeId: String? = null
        private set

    @Volatile
    var recovered: Boolean = false
        private set

    val enabled: Boolean
        get() = ApplicationLoader.applicationContext.let { context ->
            context.packageName.endsWith(".plugintest") &&
                context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        }

    val hasPending: Boolean get() = enabled && pending.isFile

    fun stage(input: InputStream) = stage(input, null)

    fun stageSigned(archive: File, version: String?, abi: String?, signature: String?) {
        archive.inputStream().use { input ->
            stage(input) { SdkSignature.verify(it, version, abi, signature) }
        }
    }

    private fun stage(input: InputStream, verify: ((File) -> Boolean)?) = synchronized(lock) {
        check(enabled)
        val temp = newTemp()
        try {
            temp.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_BYTES) throw IOException("SDK archive exceeds 128 MiB")
                    output.write(buffer, 0, count)
                }
                if (total == 0L) throw IOException("Empty SDK archive")
            }
            if (verify != null && !verify(temp)) throw IOException("Invalid test SDK signature")
            Os.rename(temp.path, pending.path)
        } finally {
            temp.delete()
        }
    }

    fun select(reset: Boolean, unpack: (File, File) -> Unit): File? = synchronized(lock) {
        if (!enabled) return null
        activeId = null
        recovered = false
        if (reset) {
            if (root.exists() && !root.deleteRecursively()) {
                FileLog.e("Could not clear the test SDK. Starting with the SDK bundled in the APK.")
            }
            return null
        }

        val failed = readSlot(trying)
        if (failed != null) {
            recovered = true
            if (readSlot(good) == failed) good.delete()
            File(root, failed).deleteRecursively()
            trying.delete()
            FileLog.e("Test Python SDK startup did not finish. Restoring the previous SDK.")
        }
        val previous = readSlot(good)
        var chosen = previous
        if (pending.isFile) {
            val slot = if (previous == "sdk-a") "sdk-b" else "sdk-a"
            val candidate = File(root, slot)
            try {
                if (pending.length() !in 1..MAX_BYTES) throw IOException("Invalid SDK archive size")
                if (!candidate.deleteRecursively()) throw IOException("Could not clear SDK slot")
                unpack(pending, candidate)
                File(candidate, ".archive-id").writeText(archiveId(pending))
                chosen = slot
            } catch (error: Exception) {
                recovered = true
                candidate.deleteRecursively()
                FileLog.e("Rejected test Python SDK archive", error)
            } finally {
                pending.delete()
            }
        }
        val directory = chosen?.let { File(root, it) } ?: return null
        if (!directory.isDirectory) return null
        writeSlot(trying, directory.name)
        directory
    }

    fun confirm(directory: File) = synchronized(lock) {
        val id = File(directory, ".archive-id").readText()
        // Keep the previous good slot authoritative until the in-progress marker
        // is gone. If the process dies after this point, startup falls back to
        // the old SDK rather than mistaking a half-committed candidate for good.
        if (!trying.delete()) throw IOException("Could not confirm the test SDK")
        writeSlot(good, directory.name)
        activeId = id
        FileLog.d("Test Python SDK active: $id")
    }

    private fun newTemp(): File {
        root.mkdirs()
        return File.createTempFile("sdk-", ".tmp", root)
    }

    private fun writeSlot(file: File, slot: String) {
        val temp = newTemp()
        try {
            temp.writeText(slot)
            Os.rename(temp.path, file.path)
        } finally {
            temp.delete()
        }
    }

    private fun readSlot(file: File): String? =
        if (file.isFile) file.readText().takeIf { it == "sdk-a" || it == "sdk-b" } else null

    private fun archiveId(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().take(6).joinToString("") { "%02x".format(it) }
    }
}
