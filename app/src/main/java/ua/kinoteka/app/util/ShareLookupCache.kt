package ua.kinoteka.app.util

import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Short-lived deduplication cache for ACTION_SEND / content:// URI and image byte-hash lookups
 * so rapid duplicate share intents or retries do not re-hit Gemini or re-read transient URIs.
 */
class ShareLookupCache<T>(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private data class Entry<V>(val value: V, val expiresAtMs: Long)

    private val entries = ConcurrentHashMap<String, Entry<T>>()

    fun get(key: String): T? {
        val entry = entries[key] ?: return null
        if (nowMs() >= entry.expiresAtMs) {
            entries.remove(key, entry)
            return null
        }
        return entry.value
    }

    fun put(key: String, value: T) {
        val now = nowMs()
        pruneExpired(now)
        entries[key] = Entry(value = value, expiresAtMs = now + ttlMs)
    }

    fun pruneExpired(now: Long = nowMs()) {
        entries.entries.removeIf { (_, entry) -> now >= entry.expiresAtMs }
    }

    companion object {
        const val DEFAULT_TTL_MS = 4_500L

        fun buildImageKey(rawBytes: ByteArray?, uriString: String?): String? {
            if (rawBytes != null && rawBytes.isNotEmpty()) {
                val digest = MessageDigest.getInstance("SHA-256").digest(rawBytes)
                val hex = buildString(digest.size * 2) {
                    digest.forEach { b ->
                        val v = b.toInt() and 0xFF
                        append(HEX_CHARS[v ushr 4])
                        append(HEX_CHARS[v and 0x0F])
                    }
                }
                return "bytes:$hex"
            }
            val cleanUri = uriString?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return "uri:$cleanUri"
        }

        private const val HEX_CHARS = "0123456789abcdef"
    }
}
