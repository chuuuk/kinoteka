package ua.kinoteka.app.util

import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.BulkImportParseResult
import ua.kinoteka.app.data.model.BulkImportReasonCode
import ua.kinoteka.app.data.model.BulkImportRowDiagnostic
import ua.kinoteka.app.data.model.BulkImportStatus

object BulkImportParser {

    private val AIR_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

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

    /**
     * Parses the import payload while preserving per-row schema diagnostics.
     *
     * Invalid rows are not dropped silently: they come back in [BulkImportParseResult.invalidRows]
     * with [BulkImportReasonCode.INVALID_SCHEMA] so the pipeline can report them and keep
     * the status-sum invariant. Parsing uses a small pure-Kotlin JSON reader so the parser
     * also runs on the JVM unit-test runtime (where the Android org.json stub is not implemented).
     */
    fun parseDetailed(rawInput: String): BulkImportParseResult {
        val safeInput = PromptInjectionGuard.sanitizeBulkJsonImport(rawInput)
        val cleaned = stripMarkdownFences(safeInput)
        if (!cleaned.startsWith("[")) {
            return BulkImportParseResult(
                items = emptyList(),
                invalidRows = listOf(
                    invalidRow(
                        rowIndex = 0,
                        snippet = truncate(cleaned),
                        query = "",
                        year = null,
                        country = null,
                        season = null,
                        episode = null,
                        detail = "Очікується JSON-масив формату [{\"query\": \"Inception\", ...}]"
                    )
                ),
                totalRows = 1
            )
        }

        val root = try {
            MiniJsonReader.parse(cleaned)
        } catch (e: Exception) {
            return BulkImportParseResult(
                items = emptyList(),
                invalidRows = listOf(
                    invalidRow(
                        rowIndex = 0,
                        snippet = truncate(cleaned),
                        query = "",
                        year = null,
                        country = null,
                        season = null,
                        episode = null,
                        detail = "Не вдалося розібрати JSON: ${e.message ?: e::class.simpleName}"
                    )
                ),
                totalRows = 1
            )
        }

        val array = root as? MiniJson.Arr
        if (array == null) {
            return BulkImportParseResult(
                items = emptyList(),
                invalidRows = listOf(
                    invalidRow(
                        rowIndex = 0,
                        snippet = truncate(cleaned),
                        query = "",
                        year = null,
                        country = null,
                        season = null,
                        episode = null,
                        detail = "Очікується JSON-масив формату [{\"query\": \"Inception\", ...}]"
                    )
                ),
                totalRows = 1
            )
        }

        if (array.values.isEmpty()) {
            return BulkImportParseResult(
                items = emptyList(),
                invalidRows = listOf(
                    invalidRow(
                        rowIndex = 0,
                        snippet = "",
                        query = "",
                        year = null,
                        country = null,
                        season = null,
                        episode = null,
                        detail = "Список для імпорту порожній"
                    )
                ),
                totalRows = 0
            )
        }

        val items = mutableListOf<BulkImportItem>()
        val invalidRows = mutableListOf<BulkImportRowDiagnostic>()
        for (i in array.values.indices) {
            val element = array.values[i]
            val obj = element as? MiniJson.Obj
            if (obj == null) {
                invalidRows.add(
                    invalidRow(
                        rowIndex = i,
                        snippet = truncate(element.toCompactString()),
                        query = "",
                        year = null,
                        country = null,
                        season = null,
                        episode = null,
                        detail = "Елемент індексу $i не є об'єктом JSON"
                    )
                )
                continue
            }

            val fields = parseRowFields(obj)
            if (fields.errors.isNotEmpty()) {
                invalidRows.add(
                    invalidRow(
                        rowIndex = i,
                        snippet = truncate(obj.toCompactString()),
                        query = fields.query.orEmpty(),
                        year = fields.year,
                        country = fields.country,
                        season = fields.season,
                        episode = fields.episode,
                        detail = fields.errors.joinToString("; ")
                    )
                )
            } else {
                items.add(
                    BulkImportItem(
                        query = fields.query!!,
                        year = fields.year,
                        country = fields.country,
                        type = fields.type,
                        status = fields.status,
                        lists = fields.lists,
                        show = fields.show,
                        season = fields.season,
                        episode = fields.episode,
                        title = fields.title,
                        originalTitle = fields.originalTitle,
                        imdbId = fields.imdbId,
                        includeExcluded = fields.includeExcluded,
                        seriesYear = fields.seriesYear,
                        episodeTitle = fields.episodeTitle,
                        airDate = fields.airDate,
                        rowIndex = i
                    )
                )
            }
        }

        return BulkImportParseResult(
            items = items,
            invalidRows = invalidRows,
            totalRows = array.values.size
        )
    }

    /** Compatibility entry point: returns valid rows, throws when the payload has none. */
    fun parse(rawInput: String): Result<List<BulkImportItem>> = runCatching {
        val result = parseDetailed(rawInput)
        require(result.totalRows > 0) { "Список для імпорту порожній" }
        require(result.items.isNotEmpty()) {
            "Не знайдено жодного коректного запису з полем \"query\""
        }
        result.items
    }

    private data class RowFields(
        val query: String?,
        val year: Int?,
        val country: String?,
        val season: Int?,
        val episode: Int?,
        val type: String,
        val status: String,
        val lists: List<String>,
        val show: String?,
        val title: String?,
        val originalTitle: String?,
        val imdbId: String?,
        val includeExcluded: Boolean,
        val seriesYear: Int?,
        val episodeTitle: String?,
        val airDate: String?,
        val errors: List<String>
    )

    private fun parseRowFields(obj: MiniJson.Obj): RowFields {
        val errors = mutableListOf<String>()

        fun nonNegativeInt(name: String, allowZero: Boolean): Int? {
            if (!obj.has(name) || obj.isNull(name)) return null
            val parsed = obj.intOrNull(name)
                ?: return null.also { errors.add("$name має бути цілим числом") }
            if (parsed < 0 || (!allowZero && parsed == 0)) {
                errors.add("$name має бути ${if (allowZero) ">= 0" else "> 0"}")
                return null
            }
            return parsed
        }

        val year = if (obj.has("year") && !obj.isNull("year")) {
            val parsed = obj.intOrNull("year")
            if (parsed == null || parsed !in 1880..2100) {
                errors.add("year має бути цілим числом у діапазоні 1880..2100")
                null
            } else parsed
        } else null

        val rawType = obj.stringOrNull("type")?.trim()?.lowercase() ?: "movie"
        val type = when (rawType) {
            "movie", "tv" -> rawType
            else -> {
                errors.add("type має бути \"movie\" або \"tv\"")
                "movie"
            }
        }

        val rawStatus = obj.stringOrNull("status")?.trim()?.lowercase() ?: "watchlist"
        val status = when (rawStatus) {
            "watchlist", "watched", "rewatch" -> rawStatus
            else -> {
                errors.add("status має бути one of watchlist/watched/rewatch")
                "watchlist"
            }
        }

        val lists = mutableListOf<String>()
        val listsValue = obj.values["lists"]
        when {
            listsValue == null || listsValue is MiniJson.Null -> {}
            listsValue is MiniJson.Arr -> {
                for (element in listsValue.values) {
                    val name = (element as? MiniJson.Str)?.value?.trim().orEmpty()
                    if (name.isNotEmpty() && !lists.contains(name)) lists.add(name)
                }
            }
            else -> errors.add("lists має бути масивом рядків")
        }

        val show = obj.stringOrNull("show")?.trim()?.ifEmpty { null }
        val title = obj.stringOrNull("title")?.trim()?.ifEmpty { null }
        val query = obj.stringOrNull("query")?.trim()?.ifEmpty { null }
            ?: listOfNotNull(title, show).firstOrNull()?.trim()?.ifEmpty { null }
            ?: ""
        if (query.isEmpty()) errors.add("потрібне поле query (або title/show)")

        val originalTitle = obj.stringOrNull("original_title")
            ?.ifBlank { obj.stringOrNull("originalTitle") }
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

        val episodeTitle = obj.stringOrNull("episode_title")
            ?.ifBlank { obj.stringOrNull("episodeTitle") }
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

        val airDateRaw = if (obj.has("air_date") && !obj.isNull("air_date")) {
            obj.stringOrNull("air_date")?.trim().orEmpty()
        } else if (obj.has("airDate") && !obj.isNull("airDate")) {
            obj.stringOrNull("airDate")?.trim().orEmpty()
        } else ""
        val airDate = airDateRaw.takeIf { it.isEmpty() || AIR_DATE_REGEX.matches(it) }
            ?: run {
                errors.add("air_date має формат YYYY-MM-DD")
                null
            }

        val imdbId = ImdbKeyNormalizer.normalize(
            obj.stringOrNull("imdbId")?.ifBlank { obj.stringOrNull("imdb_id") }.orEmpty().trim()
        )

        val includeExcluded = obj.boolOrNull("includeExcluded")
            ?: obj.boolOrNull("include_exclusions")
            ?: false

        val seriesYear = if (obj.has("series_year") && !obj.isNull("series_year")) {
            obj.intOrNull("series_year")?.takeIf { it in 1880..2100 }
        } else null

        return RowFields(
            query = query,
            year = year,
            country = obj.stringOrNull("country")?.trim()?.ifEmpty { null },
            season = nonNegativeInt("season", allowZero = true)
                ?: nonNegativeInt("seasonNumber", allowZero = true)
                ?: nonNegativeInt("season_number", allowZero = true),
            episode = nonNegativeInt("episode", allowZero = false)
                ?: nonNegativeInt("episodeNumber", allowZero = false)
                ?: nonNegativeInt("episode_number", allowZero = false),
            type = type,
            status = status,
            lists = lists,
            show = show,
            title = title,
            originalTitle = originalTitle,
            imdbId = imdbId,
            includeExcluded = includeExcluded,
            seriesYear = seriesYear,
            episodeTitle = episodeTitle,
            airDate = airDate,
            errors = errors
        )
    }

    private fun invalidRow(
        rowIndex: Int,
        snippet: String,
        query: String,
        year: Int?,
        country: String?,
        season: Int?,
        episode: Int?,
        detail: String
    ): BulkImportRowDiagnostic = BulkImportRowDiagnostic(
        rowIndex = rowIndex,
        status = BulkImportStatus.INVALID,
        reasonCode = BulkImportReasonCode.INVALID_SCHEMA,
        query = query,
        year = year,
        country = country,
        seasonNumber = season,
        episodeNumber = episode,
        episodeTitle = null,
        airDate = null,
        stage = BulkImportReasonCode.INVALID_SCHEMA.stage,
        detail = detail,
        rawQuery = snippet.take(300)
    )

    private fun truncate(value: String): String =
        value.replace("\n", " ").replace("\r", " ").take(300)

    // ---------- minimal JSON reader (pure JVM/Android friendly) ----------

    private sealed class MiniJson {
        data class Obj(val values: Map<String, MiniJson>) : MiniJson()
        data class Arr(val values: List<MiniJson>) : MiniJson()
        data class Str(val value: String) : MiniJson()
        data class Num(val value: Double) : MiniJson()
        data class Bool(val value: Boolean) : MiniJson()
        data object Null : MiniJson()

        fun toCompactString(): String = toString()

        override fun toString(): String = when (this) {
            is Obj -> values.entries.joinToString(",", "{", "}") { "\"${it.key}\":${it.value}" }
            is Arr -> values.joinToString(",", "[", "]")
            is Str -> "\"$value\""
            is Num -> value.toString()
            is Bool -> value.toString()
            Null -> "null"
        }
    }

    private fun MiniJson.Obj.has(name: String): Boolean = name in values
    private fun MiniJson.Obj.isNull(name: String): Boolean = values[name] is MiniJson.Null
    private fun MiniJson.Obj.stringOrNull(name: String): String? =
        (values[name] as? MiniJson.Str)?.value
    private fun MiniJson.Obj.boolOrNull(name: String): Boolean? =
        (values[name] as? MiniJson.Bool)?.value
    private fun MiniJson.Obj.intOrNull(name: String): Int? = when (val value = values[name]) {
        is MiniJson.Num -> value.value.toInt()
        is MiniJson.Str -> value.value.trim().toIntOrNull()
        else -> null
    }

    private class MiniJsonParser(private val text: String) {
        private var pos = 0

        fun parse(): MiniJson {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos != text.length) error("Зайві символи на позиції $pos")
            return value
        }

        private fun parseValue(): MiniJson {
            skipWhitespace()
            if (pos >= text.length) error("Нездачена JSON-структура")
            return when (val c = text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> MiniJson.Str(parseString())
                't' -> parseLiteral("true", MiniJson.Bool(true))
                'f' -> parseLiteral("false", MiniJson.Bool(false))
                'n' -> parseLiteral("null", MiniJson.Null)
                else -> parseNumber()
            }
        }

        private fun parseLiteral(literal: String, value: MiniJson): MiniJson {
            if (!text.startsWith(literal, pos)) error("Очікувалось \"$literal\"")
            pos += literal.length
            return value
        }

        private fun parseObject(): MiniJson.Obj {
            pos++ // {
            val values = linkedMapOf<String, MiniJson>()
            skipWhitespace()
            if (peek() == '}') { pos++; return MiniJson.Obj(values) }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (peek() != ':') error("Очікувалось ':' на позиції $pos")
                pos++
                val value = parseValue()
                values[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> { pos++; return MiniJson.Obj(values) }
                    else -> error("Очікувалось ',' или '}' на позиції $pos")
                }
            }
        }

        private fun parseArray(): MiniJson.Arr {
            pos++ // [
            val values = mutableListOf<MiniJson>()
            skipWhitespace()
            if (peek() == ']') { pos++; return MiniJson.Arr(values) }
            while (true) {
                values.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> { pos++; return MiniJson.Arr(values) }
                    else -> error("Очікувалось ',' или ']' на позиції $pos")
                }
            }
        }

        private fun parseString(): String {
            if (peek() != '"') error("Очікувалось рядок на позиції $pos")
            pos++
            val builder = StringBuilder()
            while (pos < text.length) {
                when (val c = text[pos++]) {
                    '"' -> return builder.toString()
                    '\\' -> {
                        if (pos >= text.length) error("Нездачено escape-послідовність")
                        when (val esc = text[pos++]) {
                            '"' -> builder.append('"')
                            '\\' -> builder.append('\\')
                            '/' -> builder.append('/')
                            'b' -> builder.append('\b')
                            'f' -> builder.append('\u000C')
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) error("Неправильний unicode escape")
                                val code = text.substring(pos, pos + 4).toIntOrNull(16)
                                    ?: error("Неправильний unicode escape")
                                builder.append(code.toChar())
                                pos += 4
                            }
                            else -> error("Неправильний escape '\\$esc'")
                        }
                    }
                    else -> builder.append(c)
                }
            }
            error("Нездачена рядкова властивість")
        }

        private fun parseNumber(): MiniJson.Num {
            val start = pos
            if (peek() == '-') pos++
            while (pos < text.length && text[pos].isDigit()) pos++
            if (pos < text.length && text[pos] == '.') {
                pos++
                while (pos < text.length && text[pos].isDigit()) pos++
            }
            if (pos < text.length && (text[pos] == 'e' || text[pos] == 'E')) {
                pos++
                if (pos < text.length && (text[pos] == '+' || text[pos] == '-')) pos++
                while (pos < text.length && text[pos].isDigit()) pos++
            }
            val raw = text.substring(start, pos)
            val value = raw.toDoubleOrNull() ?: error("Неправильне число \"$raw\"")
            return MiniJson.Num(value)
        }

        private fun peek(): Char = if (pos < text.length) text[pos] else '\u0000'

        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }
    }

    private object MiniJsonReader {
        fun parse(text: String): MiniJson = MiniJsonParser(text).parse()
    }
}