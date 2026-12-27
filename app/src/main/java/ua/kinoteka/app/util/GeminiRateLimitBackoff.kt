package ua.kinoteka.app.util

import kotlinx.coroutines.delay
import kotlin.random.Random

object GeminiRateLimitBackoff {
    const val MAX_CONSECUTIVE_RATE_LIMITS = 3
    private const val BASE_DELAY_MS = 1_000L
    private const val MAX_JITTER_MS = 250L

    fun delayMillis(
        attempt: Int,
        random: () -> Long = { Random.nextLong(MAX_JITTER_MS + 1) }
    ): Long {
        val safeAttempt = attempt.coerceIn(1, 8)
        val base = BASE_DELAY_MS shl (safeAttempt - 1)
        return base + random().coerceIn(0L, MAX_JITTER_MS)
    }

    suspend fun pause(
        attempt: Int,
        random: () -> Long = { Random.nextLong(MAX_JITTER_MS + 1) }
    ) {
        delay(delayMillis(attempt, random))
    }
}