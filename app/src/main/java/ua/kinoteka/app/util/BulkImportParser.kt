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
            val query = obj.optString("query", "").trim()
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

            items.add(
                BulkImportItem(
                    query = query,
                    year = year,
                    type = type,
                    status = status,
                    lists = lists
                )
            )
        }

        require(items.isNotEmpty()) { "Не знайдено жодного коректного запису з полем \"query\"" }
        items
    }
}
