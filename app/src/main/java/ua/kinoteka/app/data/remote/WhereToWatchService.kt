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
        val normUk = normalizeForCompare(queryUk)
        val normOrig = normalizeForCompare(originalTitle.orEmpty())
        val ukTokens = normUk.split(" ").filter { it.length >= 2 }
        val origTokens = normOrig.split(" ").filter { it.length >= 2 }
        val yearStr = year?.toString()

        val seenUrls = mutableSetOf<String>()
        val candidates = mutableListOf<CandidateMatch>()

        // Prioritize search result containers first, then all anchors as fallback
        val anchors = doc.select(
            "article a[href], div.short a[href], div.short-item a[href], div.movie-item a[href], div.search-item a[href], #dle-content a[href], a[href]"
        )

        for (el in anchors) {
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

            // Extract meaningful text from link + immediate card container (for year & original title)
            val linkText = el.text().trim()
                .ifBlank { el.attr("title").trim() }
                .ifBlank { el.selectFirst("img")?.attr("alt")?.trim().orEmpty() }
            val containerText = el.parents()
                .firstOrNull { p ->
                    p.tagName() == "article" ||
                        p.hasClass("short") ||
                        p.hasClass("short-item") ||
                        p.hasClass("movie-item") ||
                        p.hasClass("short_content")
                }?.text()?.trim().orEmpty()
            val combinedText = if (containerText.isNotBlank()) containerText else linkText

            val normLink = normalizeForCompare(linkText)
            val normCombined = normalizeForCompare(combinedText)
            val normSlug = path.substringAfterLast("/").substringBeforeLast(".").lowercase()

            var score = 0

            // Title matching
            if (normUk.isNotBlank()) {
                when {
                    normLink == normUk -> score += 100
                    normLink.startsWith("$normUk ") || normLink.contains(" $normUk") -> score += 60
                    normCombined.contains(normUk) -> score += 45
                    ukTokens.isNotEmpty() && ukTokens.all { normCombined.contains(it) } -> score += 35
                }
            }
            if (normOrig.isNotBlank()) {
                when {
                    normLink == normOrig -> score += 90
                    normCombined.contains(normOrig) -> score += 50
                    origTokens.isNotEmpty() && origTokens.all { normCombined.contains(it) || normSlug.contains(it) } -> score += 30
                }
            }

            // Year matching (crucial to distinguish e.g. Dune 2021 vs Dune 1984 vs Jodorowsky's Dune 2013)
            if (yearStr != null) {
                if (combinedText.contains(yearStr) || cleanUrl.contains(yearStr)) {
                    score += 45
                } else {
                    val otherYear = Regex("\\b(19\\d{2}|20\\d{2})\\b").find(combinedText)?.value
                    if (otherYear != null && otherYear != yearStr) {
                        score -= 25
                    }
                }
            }

            // Slight penalty for long titles with extra spin-off/documentary words when query is short
            if (normUk.isNotBlank() && normLink.isNotBlank() && normLink.length > normUk.length + 10) {
                score -= 10
            }

            if (score > 0) {
                val displayTitle = linkText.ifBlank {
                    el.parents().firstOrNull()?.selectFirst("h2, h3, .short-title, .movie-title, .title")?.text()?.trim().orEmpty()
                }
                candidates.add(CandidateMatch(url = cleanUrl, title = displayTitle, score = score))
            }
        }

        return candidates.maxByOrNull { it.score }
    }

    private fun normalizeForCompare(text: String): String {
        return text.lowercase()
            .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
