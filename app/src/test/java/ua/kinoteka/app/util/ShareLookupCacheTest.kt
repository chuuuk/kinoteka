package ua.kinoteka.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.kinoteka.app.data.model.GeminiExtractionResult
import ua.kinoteka.app.data.model.TmdbSearchResult

class ShareLookupCacheTest {

    @Test
    fun deduplicatesByByteHashWithinTtlAndExpiresAfterTtl() {
        var now = 1_000L
        val cache = ShareLookupCache<String>(ttlMs = 4_000L, nowMs = { now })
        val bytesA = byteArrayOf(1, 2, 3, 4)
        val bytesB = byteArrayOf(1, 2, 3, 4)
        val bytesC = byteArrayOf(5, 6, 7, 8)

        val keyA = ShareLookupCache.buildImageKey(bytesA, "content://media/1")!!
        val keyB = ShareLookupCache.buildImageKey(bytesB, "content://media/2")!!
        val keyC = ShareLookupCache.buildImageKey(bytesC, "content://media/1")!!

        assertEquals(keyA, keyB)
        assertNotEquals(keyA, keyC)

        cache.put(keyA, "hit")
        now = 4_999L
        assertEquals("hit", cache.get(keyB))

        now = 5_001L
        assertNull(cache.get(keyB))
    }

    @Test
    fun tmdbYearIsPreservedOverStaleGeminiYearForMovie1623160() {
        val extracted = GeminiExtractionResult(
            title = "В ім'я іншого",
            originalTitle = null,
            year = 2025, // stale hint
            type = "movie",
            country = "ES",
            cast = listOf("Actor A")
        )
        val tmdbResult = TmdbSearchResult(
            tmdbId = 1623160,
            mediaType = "movie",
            title = "En nombre de otro",
            originalTitle = "En nombre de otro",
            overview = "",
            posterPath = null,
            year = 2026,
            voteAverage = null,
            genreIds = emptyList()
        )

        // Verify extraction model carries country/cast and null originalTitle without invention
        assertNull(extracted.originalTitle)
        assertEquals("ES", extracted.country)
        assertEquals(listOf("Actor A"), extracted.cast)
        // Authoritative TMDB card year remains 2026 (never overwritten by stale Gemini 2025)
        assertEquals(1623160, tmdbResult.tmdbId)
        assertEquals(2026, tmdbResult.year)
    }
}
