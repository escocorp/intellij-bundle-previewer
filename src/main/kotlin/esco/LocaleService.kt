package esco

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class LocaleService private constructor() {

    private val log = Logger.getInstance(LocaleService::class.java)
    private val cache = mutableMapOf<String, String>()
    private val client = HttpClient.newBuilder()
        .connectTimeout(java.time.Duration.ofSeconds(5))
        .build()

    @Volatile
    private var loaded = false

    fun ensureLoaded() {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    load()
                    loaded = true
                }
            }
        }
    }

    fun getMessage(key: String): String? {
        ensureLoaded()
        return cache[key]
    }

    fun reload() {
        synchronized(this) {
            cache.clear()
            load()
        }
    }

    private fun load() {
        val raw = fetch(URL)
        if (raw == null) {
            log.warn("Failed to fetch en locale from GitHub")
            return
        }
        val count = parse(raw)
        log.info("Loaded $count messages from en locale")
    }

    private fun fetch(url: String): String? {
        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(java.time.Duration.ofSeconds(10))
                .GET()
                .build()
            client.send(request, HttpResponse.BodyHandlers.ofString()).body()
        } catch (e: Exception) {
            log.warn("HTTP request failed: ${e.message}")
            null
        }
    }

    private fun parse(raw: String): Int {
        var count = 0
        for (entry in raw.split(";")) {
            val chunk = entry.trim()
            if (chunk.isEmpty() || chunk.startsWith("#")) continue
            val idx = chunk.indexOf('=')
            if (idx < 0) continue
            val key = chunk.substring(0, idx).trim()
            val value = chunk.substring(idx + 1).trim()
            if (key.isNotEmpty()) {
                cache[key] = value
                count++
            }
        }
        return count
    }

    companion object {
        private const val URL =
            "https://raw.githubusercontent.com/escocorp/bundles/refs/heads/main/en"

        fun getInstance(): LocaleService {
            return ApplicationManager.getApplication().getService(LocaleService::class.java)
        }
    }
}
