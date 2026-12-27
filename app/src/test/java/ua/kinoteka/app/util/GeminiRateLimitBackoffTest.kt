package ua.kinoteka.app.util

import org.junit.Test
import kotlin.test.assertEquals

class GeminiRateLimitBackoffTest {

    @Test
    fun `delay grows exponentially with bounded jitter`() {
        assertEquals(1_000L, GeminiRateLimitBackoff.delayMillis(1) { 0L })
        assertEquals(2_000L, GeminiRateLimitBackoff.delayMillis(2) { 0L })
        assertEquals(4_000L, GeminiRateLimitBackoff.delayMillis(3) { 0L })
        assertEquals(1_250L, GeminiRateLimitBackoff.delayMillis(1) { 250L })
        assertEquals(2_250L, GeminiRateLimitBackoff.delayMillis(2) { 250L })
    }

    @Test
    fun `attempt is clamped so a stuck loop cannot overflow`() {
        assertEquals(1_000L, GeminiRateLimitBackoff.delayMillis(0) { 0L })
        assertEquals(128_000L, GeminiRateLimitBackoff.delayMillis(9) { 0L })
        assertEquals(128_000L, GeminiRateLimitBackoff.delayMillis(100) { 0L })
    }
}