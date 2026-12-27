package ua.kinoteka.app.util

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImdbKeyNormalizerTest {

    @Test
    fun normalizeValidIdIsCanonicalLowercase() {
        assertEquals("tt0111161", ImdbKeyNormalizer.normalize("TT0111161"))
        assertEquals("tt0111161", ImdbKeyNormalizer.normalize("  tt0111161  "))
        assertEquals("tt4172663", ImdbKeyNormalizer.normalize("tt4172663"))
    }

    @Test
    fun normalizeInvalidOrEmptyReturnsNull() {
        assertNull(ImdbKeyNormalizer.normalize(null))
        assertNull(ImdbKeyNormalizer.normalize(""))
        assertNull(ImdbKeyNormalizer.normalize("   "))
        assertNull(ImdbKeyNormalizer.normalize("tt01111")) // 5 digits
        assertNull(ImdbKeyNormalizer.normalize("tt011116111111")) // 12 digits
        assertNull(ImdbKeyNormalizer.normalize("t0111161"))
        assertNull(ImdbKeyNormalizer.normalize("abc"))
    }

    @Test
    fun fromUrlExtractsCanonicalId() {
        assertEquals("tt0111161", ImdbKeyNormalizer.fromUrl("https://www.imdb.com/title/tt0111161/"))
        assertEquals("tt0111161", ImdbKeyNormalizer.fromUrl("IMDB.COM/TITLE/TT0111161"))
        assertEquals("tt0111161", ImdbKeyNormalizer.fromUrl("https://www.imdb.com/title/tt0111161?ref_=xt_tt_1"))
        assertNull(ImdbKeyNormalizer.fromUrl("https://themoviedb.org/movie/456"))
        assertNull(ImdbKeyNormalizer.fromUrl(""))
        assertNull(ImdbKeyNormalizer.fromUrl("not a url"))
    }

    @Test
    fun stableKeyPrefersCanonicalTtKey() {
        assertEquals(
            "tt0111161",
            ImdbKeyNormalizer.stableKey(imdbId = "TT0111161", tmdbId = 456, mediaType = "movie", title = "Anything", year = 1999)
        )
    }

    @Test
    fun stableKeyFallsBackToTmdbComposite() {
        assertEquals("movie_456", ImdbKeyNormalizer.stableKey(null, 456, "movie", "Titanic", 1997))
        assertEquals("tv_111", ImdbKeyNormalizer.stableKey(null, 111, "tv", "Show", 2020))
    }

    @Test
    fun stableKeyFallsBackToTitleAndYear() {
        assertEquals("movie_titanic_1997", ImdbKeyNormalizer.stableKey(null, 0, "movie", "Titanic", 1997))
        assertEquals("movie__0", ImdbKeyNormalizer.stableKey(null, 0, "movie", "", null))
    }

    @Test
    fun stableKeyNormalizesTitleCase() {
        assertEquals("movie_the matrix_1999", ImdbKeyNormalizer.stableKey(null, 0, "movie", "  The Matrix  ", 1999))
    }
}
