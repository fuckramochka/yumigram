package com.exteragram.messenger.badges

import android.util.Base64
import android.util.AtomicFile
import com.exteragram.messenger.plugins.updates.SignedArtifact
import org.json.JSONObject
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import org.telegram.messenger.DispatchQueue
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

object UserBadges {
    private const val URL_ROOT = "https://raw.githubusercontent.com/fuckramochka/yumigram/badge-registry/badges.json"
    private const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE6Qvb7/qsNjhK1K8Z3WRi04iE1s1d/yrlT6+CWKsB+fsj7KMoo33FtkoiZaobrqTtkIdi93rbBK+nEMSaPl6wdA=="
    private const val REFRESH_MS = 5 * 60_000L
    private const val OFFLINE_MS = 24 * 60 * 60_000L
    private const val MAX_BYTES = 256 * 1024

    private data class Registry(val revision: Long, val assignments: Map<Long, Int>)
    private var registry: Registry? = null
    private var validatedAt = 0L
    private var cacheLoaded = false
    private var downloading = false
    private var foreground = false
    private var lastAttempt = 0L
    private val networkQueue by lazy { DispatchQueue("yumigramBadgeRegistry") }
    private val cache by lazy {
        AtomicFile(File(ApplicationLoader.applicationContext.filesDir, "yumigram-badges.json"))
    }

    private var generation = 0

    @JvmStatic fun generation(): Int = generation

    @Volatile private var assignments: Map<Long, Int> = emptyMap()

    @JvmStatic
    fun badgeFor(userId: Long): Int = assignments[userId] ?: 0

    @JvmStatic
    fun foreground(active: Boolean) {
        foreground = active
        AndroidUtilities.cancelRunOnUIThread(refresh)
        if (active) refresh.run()
    }

    private val refresh = Runnable { refreshRegistry() }

    private fun refreshRegistry() {
        if (!foreground) return
        AndroidUtilities.runOnUIThread(refresh, REFRESH_MS)
        val now = android.os.SystemClock.elapsedRealtime()
        if (downloading || lastAttempt != 0L && now - lastAttempt < REFRESH_MS) return
        downloading = true
        lastAttempt = now
        networkQueue.postRunnable {
            loadCache()
            publish()
            try {
                val envelope = download()
                val updated = parse(envelope)
                val previous = registry
                if (previous == null || updated.revision > previous.revision || updated == previous) {
                    validatedAt = System.currentTimeMillis()
                    registry = updated
                    writeCache(envelope)
                }
            } catch (e: Exception) {
                FileLog.d("Yumigram badges registry refresh failed: ${e.javaClass.simpleName}")
            } finally {
                publish()
                AndroidUtilities.runOnUIThread { downloading = false }
            }
        }
    }

    private fun publish() {
        val age = System.currentTimeMillis() - validatedAt
        val current = if (age in 0..OFFLINE_MS) registry?.assignments.orEmpty() else emptyMap()
        AndroidUtilities.runOnUIThread {
            if (assignments != current) {
                assignments = current
                generation++
                for (account in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                    if (UserConfig.getInstance(account).isClientActivated()) {
                        NotificationCenter.getInstance(account).postNotificationName(
                            NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_NAME,
                        )
                    }
                }
            }
        }
    }

    private fun loadCache() {
        if (cacheLoaded) return
        cacheLoaded = true
        runCatching {
            val saved = cache.openRead().use { JSONObject(readBounded(it, MAX_BYTES + 200)) }
            registry = parse(saved.getJSONObject("envelope").toString())
            validatedAt = saved.getLong("validatedAt")
        }
    }

    private fun writeCache(envelope: String) {
        val saved = JSONObject().put("envelope", JSONObject(envelope)).put("validatedAt", validatedAt)
        val stream = cache.startWrite()
        try {
            stream.write(saved.toString().toByteArray(Charsets.UTF_8))
            cache.finishWrite(stream)
        } catch (e: Exception) {
            cache.failWrite(stream)
            throw e
        }
    }

    private fun download(): String {
        val bucket = System.currentTimeMillis() / REFRESH_MS
        val connection = URL("$URL_ROOT?v=$bucket").openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            check(connection.responseCode == 200)
            return connection.inputStream.use { readBounded(it, MAX_BYTES) }
        } finally {
            connection.disconnect()
        }
    }

    private fun readBounded(input: InputStream, limit: Int): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            check(output.size() + count <= limit)
            output.write(buffer, 0, count)
        }
        return output.toString("UTF-8")
    }

    private fun parse(envelope: String): Registry {
        val outer = JSONObject(envelope)
        val encoded = outer.getString("payload")
        check(SignedArtifact.verify(PUBLIC_KEY, "yumigram-badges-v1|$encoded", outer.getString("signature")))
        val data = JSONObject(String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8))
        check(data.getInt("version") == 1)
        val revision = data.getLong("revision")
        check(revision >= 0)
        val entries = data.getJSONObject("assignments")
        val badges = HashMap<Long, Int>()
        for (id in entries.keys()) {
            val uid = id.toLong()
            val badge = entries.getInt(id)
            check(uid > 0 && id == uid.toString() && badge in 1..3)
            badges[uid] = badge
        }
        return Registry(revision, badges)
    }
}
