package ua.kinoteka.app.data.remote

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.LogSource
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class StreamingSearchResult(
    val serviceName: String,
    val domain: String,
    val url: String,
    val matchedTitle: String?,
    val isDirectLink: Boolean,
    val httpCode: Int?,
    val latencyMs: Long,
    val statusDetail: String
)

/**
 * Concurrently searches 4 Ukrainian streaming sites (UASerials, Eneyida, UAKino, Kinoukr)
 * using OkHttp + Jsoup (desktop User-Agent, 6s timeout) and gracefully falls back to
 * direct site search URLs whenever a domain blocks scraping (HTTP 403/Cloudflare) or fails SSL/timeout.
 */
class WhereToWatchService(baseClient: OkHttpClient) {

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private val DLE_ITEM_PATH_REGEX = Regex("/\\d+-[^/?#\"']+\\.html?$", RegexOption.IGNORE_CASE)
        private val UAKINO_ITEM_PATH_REGEX = Regex(
            "/(?:filmy|seriesss|cartoon|animeukr|[^/]+/\\d+-)[^?#\"']*\\.html?$",
            RegexOption.IGNORE_CASE
        )
        private val KINOUKR_ITEM_PATH_REGEX = Regex(
            "/(?:\\d+-[^/?#\"']+|(?:film|movie|serial|cartoon)/[^?#\"']+)\\.html?$",
            RegexOption.IGNORE_CASE
        )
    }

    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private data class CandidateMatch(
        val url: String,
        val title: String,
        val score: Int
    )

    suspend fun searchAll(
        titleUk: String,
        originalTitle: String?,
        year: Int?
    ): List<StreamingSearchResult> = withContext(Dispatchers.IO) {
        val primaryQuery = titleUk.trim().ifBlank { originalTitle?.trim().orEmpty() }
        if (primaryQuery.isBlank()) return@withContext emptyList()

        AppLogger.info(
            LogSource.APP,
            "Пошук «Де подивитись»: \"$primaryQuery\" / \"${originalTitle.orEmpty()}\" (${year ?: "—"})"
        )

        coroutineScope {
            listOf(
                async {
                    searchDleSite(
                        serviceName = "UASerials",
                        baseUrl = "https://uaserials.my",
                        query = primaryQuery,
                        originalTitle = originalTitle,
                        year = year,
                        pathRegex = DLE_ITEM_PATH_REGEX
                    )
                },
                async {
                    searchDleSite(
                        serviceName = "Eneyida",
                        baseUrl = "https://eneyida.tv",
                        query = primaryQuery,
                        originalTitle = originalTitle,
                        year = year,
                        pathRegex = DLE_ITEM_PATH_REGEX
                    )
                },
                async {
                    searchDleSite(
                        serviceName = "UAKino",
                        baseUrl = "https://uakino.best",
                        query = primaryQuery,
                        originalTitle = originalTitle,
                        year = year,
                        pathRegex = UAKINO_ITEM_PATH_REGEX
                    )
                },
                async {
                    searchKinoukr(
                        query = primaryQuery,
                        originalTitle = originalTitle,
                        year = year
                    )
                }
            ).awaitAll()
        }
    }

    private fun buildDleSearchUrl(baseUrl: String, query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return "$baseUrl/index.php?do=search&subaction=search&story=$encoded"
    }

    private fun extractDomain(baseUrl: String): String =
        baseUrl.removePrefix("https://").removePrefix("http://").substringBefore("/")

    private fun searchKinoukr(
        query: String,
        originalTitle: String?,
        year: Int?
    ): StreamingSearchResult {
        val primary = searchDleSite(
            serviceName = "Kinoukr",
            baseUrl = "https://kinoukr.tv",
            query = query,
            originalTitle = originalTitle,
            year = year,
            pathRegex = KINOUKR_ITEM_PATH_REGEX
        )
        if (primary.isDirectLink) return primary

        // Try secondary mirror if primary did not yield a direct link
        val mirror = searchDleSite(
            serviceName = "Kinoukr",
            baseUrl = "https://kinoukr.com",
            query = query,
            originalTitle = originalTitle,
            year = year,
            pathRegex = KINOUKR_ITEM_PATH_REGEX
        )
        if (mirror.isDirectLink) return mirror

        // Always fall back cleanly to https://kinoukr.tv search URL as specified
        return primary.copy(
            domain = "kinoukr.tv",
            url = buildDleSearchUrl("https://kinoukr.tv", query)
        )
    }

    private fun searchDleSite(
        serviceName: String,
        baseUrl: String,
        query: String,
        originalTitle: String?,
        year: Int?,
        pathRegex: Regex
    ): StreamingSearchResult {
        val domain = extractDomain(baseUrl)
        val fallbackUrl = buildDleSearchUrl(baseUrl, query)
        val startMs = SystemClock.elapsedRealtime()

        return try {
            val request = Request.Builder()
                .url(fallbackUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "uk-UA,uk;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("Referer", "$baseUrl/")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val latencyMs = SystemClock.elapsedRealtime() - startMs
                val code = response.code
                val html = response.body?.string().orEmpty()

                if (code == 403 || code == 503) {
                    val isCf = html.contains("cloudflare", ignoreCase = true) ||
                        html.contains("Just a moment", ignoreCase = true) ||
                        response.header("Server")?.contains("cloudflare", ignoreCase = true) == true
                    val reason = if (isCf) "$code Cloudflare • ${latencyMs} мс" else "HTTP $code • ${latencyMs} мс"
                    return StreamingSearchResult(
                        serviceName = serviceName,
                        domain = domain,
                        url = fallbackUrl,
                        matchedTitle = null,
                        isDirectLink = false,
                        httpCode = code,
                        latencyMs = latencyMs,
                        statusDetail = reason
                    )
                }

                if (!response.isSuccessful) {
                    return StreamingSearchResult(
                        serviceName = serviceName,
                        domain = domain,
                        url = fallbackUrl,
                        matchedTitle = null,
                        isDirectLink = false,
                        httpCode = code,
                        latencyMs = latencyMs,
                        statusDetail = "HTTP $code • ${latencyMs} мс"
                    )
                }

                // Check for Cloudflare interstitial page returned with 200
                if (html.contains("Just a moment...", ignoreCase = true) &&
                    html.contains("cf-browser-verification", ignoreCase = true)
                ) {
                    return StreamingSearchResult(
                        serviceName = serviceName,
                        domain = domain,
                        url = fallbackUrl,
                        matchedTitle = null,
                        isDirectLink = false,
                        httpCode = code,
                        latencyMs = latencyMs,
                        statusDetail = "Cloudflare перевірка • ${latencyMs} мс"
                    )
                }

                val bestMatch = parseBestCandidate(
                    html = html,
                    baseUrl = baseUrl,
                    domain = domain,
                    queryUk = query,
                    originalTitle = originalTitle,
                    year = year,
                    pathRegex = pathRegex
                )

                if (bestMatch != null) {
                    StreamingSearchResult(
                        serviceName = serviceName,
                        domain = domain,
                        url = bestMatch.url,
                        matchedTitle = bestMatch.title.takeIf { it.isNotBlank() },
                        isDirectLink = true,
                        httpCode = code,
                        latencyMs = latencyMs,
                        statusDetail = "$code OK • ${latencyMs} мс"
                    )
                } else {
                    StreamingSearchResult(
                        serviceName = serviceName,
                        domain = domain,
                        url = fallbackUrl,
                        matchedTitle = null,
                        isDirectLink = false,
                        httpCode = code,
                        latencyMs = latencyMs,
                        statusDetail = "$code OK (не знайдено збігу) • ${latencyMs} мс"
                    )
                }
            }
        } catch (e: SSLException) {
            val latencyMs = SystemClock.elapsedRealtime() - startMs
            StreamingSearchResult(
                serviceName = serviceName,
                domain = domain,
                url = fallbackUrl,
                matchedTitle = null,
                isDirectLink = false,
                httpCode = null,
                latencyMs = latencyMs,
                statusDetail = "SSL-помилка • ${latencyMs} мс"
            )
        } catch (e: SocketTimeoutException) {
            val latencyMs = SystemClock.elapsedRealtime() - startMs
            StreamingSearchResult(
                serviceName = serviceName,
                domain = domain,
                url = fallbackUrl,
                matchedTitle = null,
                isDirectLink = false,
                httpCode = null,
                latencyMs = latencyMs,
                statusDetail = "Таймаут (6 с) • ${latencyMs} мс"
            )
        } catch (e: Exception) {
            val latencyMs = SystemClock.elapsedRealtime() - startMs
            val shortMsg = e::class.java.simpleName.ifBlank { "Мережева помилка" }
            StreamingSearchResult(
                serviceName = serviceName,
                domain = domain,
                url = fallbackUrl,
                matchedTitle = null,
                isDirectLink = false,
                httpCode = null,
                latencyMs = latencyMs,
                statusDetail = "$shortMsg • ${latencyMs} мс"
            )
        }
    }

    private fun parseBestCandidate(
        html: String,
        baseUrl: String,
        domain: String,
        queryUk: String,
        originalTitle: String?,
        year: Int?,
        pathRegex: Regex
    ): CandidateMatch? {
        val doc = Jsoup.parse(html, baseUrl)
        val normUk = normalizeTitleForMatch(queryUk)
        val normOrig = normalizeTitleForMatch(originalTitle.orEmpty())
        if (normUk.isBlank() && normOrig.isBlank()) return null

        val seenUrls = mutableSetOf<String>()
        val candidates = mutableListOf<CandidateMatch>()

        // Restrict to main search results container when present so sidebars/carousels cannot hijack matches
        val searchScope = doc.selectFirst("#dle-content, main, .search-results, .content") ?: doc
        val anchors = searchScope.select(
            "article a[href], div.short a[href], div.short-item a[href], div.movie-item a[href], div.search-item a[href], a[href]"
        )

        for (el in anchors) {
            // Skip sidebar / navigation / trending carousel items
            val inIgnoredChrome = el.parents().any { p ->
                val tag = p.tagName().lowercase()
                val cls = p.className().lowercase()
                val id = p.id().lowercase()
                tag == "aside" || tag == "nav" || tag == "header" || tag == "footer" ||
                    cls.contains("sidebar") || cls.contains("popular") ||
                    cls.contains("carousel") || cls.contains("slider") ||
                    id.contains("sidebar") || id.contains("owl")
            }
            if (inIgnoredChrome) continue

            val absUrl = el.absUrl("href").trim()
            if (absUrl.isBlank()) continue
            if (!absUrl.contains(domain, ignoreCase = true)) continue
            if (absUrl.contains("do=search", ignoreCase = true) ||
                absUrl.contains("/user/", ignoreCase = true) ||
                absUrl.contains("/xfsearch/", ignoreCase = true) ||
                absUrl.contains("#comment", ignoreCase = true)
            ) continue

            val cleanUrl = absUrl.substringBefore("#")
            val path = cleanUrl.removePrefix("https://").removePrefix("http://").substringAfter("/", "")
            if (!pathRegex.containsMatchIn("/$path")) continue
            if (!seenUrls.add(cleanUrl)) continue

            val cardContainer = el.parents().firstOrNull { p ->
                p.tagName() == "article" ||
                    p.hasClass("short") ||
                    p.hasClass("short-item") ||
                    p.hasClass("movie-item") ||
                    p.hasClass("search-item") ||
                    p.hasClass("short_content")
            }

            // Extract strict candidate title strings (never match against arbitrary page prose)
            val headingTitle = cardContainer
                ?.selectFirst("h1, h2, h3, .short-title, .movie-title, .th-title, .title")
                ?.text()?.trim().orEmpty()
            val subtitleTitle = cardContainer
                ?.selectFirst(".short-subtitle, .th-title-eng, .orig-title, .en-title, .movie-orig")
                ?.text()?.trim().orEmpty()
            val linkText = el.text().trim()
                .ifBlank { el.attr("title").trim() }
                .ifBlank { el.selectFirst("img")?.attr("alt")?.trim().orEmpty() }

            val primaryDisplayTitle = headingTitle.ifBlank { linkText }
            if (primaryDisplayTitle.isBlank()) continue

            // Split composite titles like "Субстанція / The Substance (2024)" into clean segments
            val candidateSegments = buildList {
                listOf(primaryDisplayTitle, linkText, subtitleTitle)
                    .filter { it.isNotBlank() }
                    .forEach { raw ->
                        add(normalizeTitleForMatch(raw))
                        raw.split("/", "|", " — ", " – ")
                            .map { normalizeTitleForMatch(it) }
                            .filter { it.isNotBlank() }
                            .forEach { add(it) }
                    }
            }.distinct().filter { it.isNotBlank() }
            if (candidateSegments.isEmpty()) continue

            // 1. STRICT TITLE GATE: require strong match against Ukrainian OR original title (>= 0.75 similarity or exact/contained)
            val bestUkSim = if (normUk.isNotBlank()) {
                candidateSegments.maxOf { computeTitleMatchScore(it, normUk) }
            } else 0.0
            val bestOrigSim = if (normOrig.isNotBlank()) {
                candidateSegments.maxOf { computeTitleMatchScore(it, normOrig) }
            } else 0.0
            val bestTitleSim = maxOf(bestUkSim, bestOrigSim)
            if (bestTitleSim < 0.75) continue

            // 2. STRICT YEAR GATE: if film.year is known and candidate displays a year, must match within ±1 year
            val containerText = cardContainer?.text()?.trim().orEmpty()
            val detectedYears = extractYears("$primaryDisplayTitle $subtitleTitle $cleanUrl $containerText")
            if (year != null && detectedYears.isNotEmpty()) {
                val matchesYearWindow = detectedYears.any { kotlin.math.abs(it - year) <= 1 }
                if (!matchesYearWindow) continue
            }

            var score = (bestTitleSim * 100.0).toInt()
            if (bestUkSim >= 0.99 || bestOrigSim >= 0.99) score += 40
            if (year != null && detectedYears.contains(year)) {
                score += 35
            } else if (year != null && detectedYears.any { kotlin.math.abs(it - year) == 1 }) {
                score += 15
            }

            candidates.add(CandidateMatch(url = cleanUrl, title = primaryDisplayTitle, score = score))
        }

        return candidates.maxByOrNull { it.score }
    }

    private fun extractYears(text: String): Set<Int> {
        return Regex("(?:^|\\D)((?:19|20)\\d{2})(?:\\D|$)")
            .findAll(text)
            .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
            .filter { it in 1900..2035 }
            .toSet()
    }

    private fun normalizeTitleForMatch(text: String): String {
        return text.lowercase()
            .replace(Regex("[(\\[](?:19|20)\\d{2}[)\\]]"), " ")
            .replace(Regex("\\b(?:дивитись|дивитися|онлайн|українською|безкоштовно|hd|1080p|720p|4k)\\b"), " ")
            .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun computeTitleMatchScore(candidate: String, target: String): Double {
        if (candidate.isBlank() || target.isBlank()) return 0.0
        if (candidate == target) return 1.0

        // Whole-word containment check (prevents e.g. "Разом" or short substrings from matching unrelated titles)
        val targetWordRegex = Regex("(^|\\s)${Regex.escape(target)}(\\s|$)")
        val candidateWordRegex = Regex("(^|\\s)${Regex.escape(candidate)}(\\s|$)")
        if (target.length >= 4 && targetWordRegex.containsMatchIn(candidate)) {
            val lenRatio = target.length.toDouble() / candidate.length.toDouble()
            if (lenRatio >= 0.55) return 0.92
        }
        if (candidate.length >= 4 && candidateWordRegex.containsMatchIn(target)) {
            val lenRatio = candidate.length.toDouble() / target.length.toDouble()
            if (lenRatio >= 0.65) return 0.85
        }

        val levSim = levenshteinSimilarity(candidate, target)
        val tokenSim = tokenOverlapSimilarity(candidate, target)
        return maxOf(levSim, tokenSim)
    }

    private fun tokenOverlapSimilarity(a: String, b: String): Double {
        val stopWords = setOf("the", "a", "an", "of", "and", "in", "on", "at", "to", "і", "та", "в", "у", "на", "з")
        val tokensA = a.split(" ").filter { it.isNotBlank() && it !in stopWords }.toSet()
            .ifEmpty { a.split(" ").filter { it.isNotBlank() }.toSet() }
        val tokensB = b.split(" ").filter { it.isNotBlank() && it !in stopWords }.toSet()
            .ifEmpty { b.split(" ").filter { it.isNotBlank() }.toSet() }
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        val overlap = tokensA.intersect(tokensB).size
        if (overlap == 0) return 0.0
        // Dice coefficient: 2 * |A ∩ B| / (|A| + |B|)
        return (2.0 * overlap.toDouble()) / (tokensA.size + tokensB.size).toDouble()
    }

    private fun levenshteinSimilarity(a: String, b: String): Double {
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 1.0
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        val dist = prev[b.length]
        return 1.0 - (dist.toDouble() / maxLen.toDouble())
    }
}
