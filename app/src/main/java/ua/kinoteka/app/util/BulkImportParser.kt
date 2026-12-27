package ua.kinoteka.app.util

import org.json.JSONArray
import ua.kinoteka.app.data.model.BulkImportItem

object BulkImportParser {

    fun stripMarkdownFences(raw: String): String {
        var text = raw.trim()
        // Remove leading ```json, ```JSON, ``` etc.
        val fenceRegex = Regex("^```[a-zA-Z0-9_-]*\\s*\\n?")
        if (text.startsWith("```")) {
            text = text.replaceFirst(fenceRegex, "")
            if (text.endsWith("```")) {
                text = text.dropLast(3)
            }
            text = text.trim()
        }
        // Fallback: if surrounded by prose, extract first [...] JSON array
        if (!text.startsWith("[")) {
            val start = text.indexOf('[')
            val end = text.lastIndexOf(']')
            if (start >= 0 && end > start) {
                text = text.substring(start, end + 1)
            }
        }
        return text.trim()
    }

    fun parse(rawInput: String): Result<List<BulkImportItem>> = runCatching {
        val safeInput = PromptInjectionGuard.sanitizeBulkJsonImport(rawInput)
        val cleaned = stripMarkdownFences(safeInput)
        require(cleaned.startsWith("[")) {
            "Очікується JSON-масив формату [{\"query\": \"Inception\", ...}]"
        }

        val array = JSONArray(cleaned)
        require(array.length() > 0) { "Список для імпорту порожній" }

        val items = mutableListOf<BulkImportItem>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val show = obj.optString("show", "").trim().ifEmpty { null }
            val title = obj.optString("title", "").trim().ifEmpty { null }
            val season: Int? = if (obj.has("season") && !obj.isNull("season")) {
                val raw = obj.opt("season")
                when (raw) {
                    is Number -> raw.toInt().takeIf { it > 0 }
                    is String -> raw.trim().toIntOrNull()?.takeIf { it > 0 }
                    else -> null
                }
            } else null
            val episode: Int? = if (obj.has("episode") && !obj.isNull("episode")) {
                val raw = obj.opt("episode")
                when (raw) {
                    is Number -> raw.toInt().takeIf { it > 0 }
                    is String -> raw.trim().toIntOrNull()?.takeIf { it > 0 }
                    else -> null
                }
            } else null

            val query = obj.optString("query", "").trim().ifEmpty {
                listOfNotNull(title, show).firstOrNull().orEmpty()
            }
            if (query.isEmpty()) continue

            val year: Int? = if (obj.has("year") && !obj.isNull("year")) {
                val rawYear = obj.opt("year")
                when (rawYear) {
                    is Number -> rawYear.toInt().takeIf { it in 1880..2100 }
                    is String -> rawYear.trim().toIntOrNull()?.takeIf { it in 1880..2100 }
                    else -> null
                }
            } else {
                null
            }

            val country = obj.optString("country", "").trim().ifEmpty { null }

            val rawType = obj.optString("type", "movie").trim().lowercase()
            val type = if (rawType == "tv") "tv" else "movie"

            val rawStatus = obj.optString("status", "watchlist").trim().lowercase()
            val status = when (rawStatus) {
                "watched" -> "watched"
                "rewatch" -> "rewatch"
                else -> "watchlist"
            }

            val lists = mutableListOf<String>()
            val listsArray = obj.optJSONArray("lists")
            if (listsArray != null) {
                for (j in 0 until listsArray.length()) {
                    val name = listsArray.optString(j, "").trim()
                    if (name.isNotEmpty() && !lists.contains(name)) {
                        lists.add(name)
                    }
                }
            }

            val originalTitle = obj.optString("original_title", "")
                .ifBlank { obj.optString("originalTitle", "") }
                .trim()
                .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

            val imdbId = ImdbKeyNormalizer.normalize(obj.optString("imdbId", "").ifBlank { obj.optString("imdb_id", "") }.trim())
            val includeExcluded = obj.optBoolean("includeExcluded", false) ||
                obj.optBoolean("include_exclusions", false)

            items.add(
                BulkImportItem(
                    query = query,
                    year = year,
                    country = country,
                    type = type,
                    status = status,
                    lists = lists,
                    show = show,
                    season = season,
                    episode = episode,
                    title = title,
                    originalTitle = originalTitle,
                    imdbId = imdbId,
                    includeExcluded = includeExcluded,
                    seriesYear = obj.optInt("series_year", 0).takeIf { it in 1880..2100 }
                )
            )
        }

        require(items.isNotEmpty()) { "Не знайдено жодного коректного запису з полем \"query\"" }
        items
    }
}
