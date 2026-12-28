package ua.kinoteka.app.data.model

/**
 * Closed, machine-readable set of skip/failure reason codes for the bulk-import pipeline.
 *
 * Every non-imported row is logged and aggregated with exactly one of these codes
 * (or `null` for plain "already exists" skips). Adding a code requires adding it here.
 */
enum class BulkImportReasonCode(val code: String, val stage: String, val descriptionUk: String) {
    // Parse
    INVALID_SCHEMA("invalid_schema", "parse", "Некорректна схема рядка"),
    DUPLICATE_IN_FILE("duplicate_in_file", "plan", "Дублікат рядка у файлі"),

    // Show lookup
    SHOW_NOT_FOUND("show_not_found", "show_lookup", "Серіал або фільм не знайдено в TMDB"),
    AMBIGUOUS_CANDIDATES("ambiguous_candidates", "show_lookup", "Кілька конкуруючих кандидатів"),

    // Episode / season 0 matching
    SEASON_MISSING_IN_TMDB("season_missing_in_tmdb", "episode_lookup", "Сезон 0 відсутній в TMDB"),
    EPISODE_MISSING_IN_SEASON("episode_missing_in_season", "episode_lookup", "Епізод відсутній у сезоні"),
    SEASON_0_AMBIGUOUS_MATCH("season_0_ambiguous_match", "episode_lookup", "Кілька збігів у сезоні 0"),
    EPISODE_METADATA_CONFLICT("episode_metadata_conflict", "episode_lookup", "Конфлікт метаданих епізоду"),

    // Parent card
    PARENT_CARD_CREATE_FAILED("parent_card_create_failed", "parent_card", "Не вдалося створити картку серіалу"),

    // Storage / network
    KEY_COLLISION_IN_BATCH("key_collision_in_batch", "write", "Ключ уже записано в цій партії"),
    ROOM_WRITE_FAILED("room_write_failed", "room_write", "Помилка запису в Room"),
    FIRESTORE_WRITE_FAILED("firestore_write_failed", "firestore_write", "Помилка запису в Firestore"),
    RATE_LIMITED_OR_TIMEOUT("rate_limited_or_timeout", "network", "Обмеження запитів або таймаут");

    companion object {
        fun fromCode(code: String?): BulkImportReasonCode? =
            entries.firstOrNull { it.code == code }
    }
}

/**
 * The seven bulk-import statuses. Every row of a batch receives exactly one of them
 * (excluded-by-filter rows are a separate bucket and are not a status).
 */
enum class BulkImportStatus(val code: String, val labelUk: String) {
    IMPORTED("imported", "Імпортовано"),
    ALREADY_EXISTS("already_exists", "Вже існує / пропущено"),
    DUPLICATE_IN_FILE("duplicate_in_file", "Дублікат у файлі"),
    NEEDS_REVIEW("needs_review", "Потрібна перевірка"),
    NOT_FOUND("not_found", "Не знайдено"),
    INVALID("invalid", "Некоректний запис"),
    FAILED("failed", "Помилка");
}

/**
 * One diagnostic row emitted for the bulk-import pipeline.
 *
 * Contains everything needed to act on the row without reading raw log lines:
 * index, status, reason code, query, year/country, resolved/candidate tmdb ids,
 * SxxEyy, episode title/air date, pipeline stage and a concise detail.
 */
data class BulkImportRowDiagnostic(
    val rowIndex: Int,
    val status: BulkImportStatus,
    val reasonCode: BulkImportReasonCode?,
    val query: String,
    val year: Int?,
    val country: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val episodeTitle: String?,
    val airDate: String?,
    val stage: String,
    val detail: String,
    val resolvedTmdbId: Int? = null,
    val candidateTmdbIds: List<Int> = emptyList(),
    val seriesTmdbId: Int? = null,
    val canonicalKey: String? = null,
    val item: BulkImportItem? = null,
    val rawQuery: String? = null,
    val nonFatal: Boolean = false
) {
    val episodeCode: String?
        get() = if (seasonNumber != null && episodeNumber != null) {
            "S%02dE%02d".format(seasonNumber.coerceAtLeast(0), episodeNumber.coerceAtLeast(0))
        } else null

    val label: String
        get() = item?.let { if (it.year != null) "${it.query} (${it.year})" else it.query }
            ?: rawQuery?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Рядок ${rowIndex + 1}"

    fun toLogMessage(): String = buildString {
        append("row=").append(rowIndex)
        append(" rowNumber=").append(rowIndex + 1)
        append(" status=").append(status.code)
        append(" reason=").append(reasonCode?.code ?: "none")
        append(" stage=").append(stage)
        append(" query=").append(quote(query))
        append(" year=").append(year ?: "null")
        append(" country=").append(country ?: "null")
        append(" tmdb=").append(resolvedTmdbId ?: "null")
        append(" candidates=").append(candidateTmdbIds.joinToString(",").ifEmpty { "[]" })
        append(" series_tmdb=").append(seriesTmdbId ?: "null")
        append(" SxxEyy=").append(episodeCode ?: "null")
        append(" episode_key=").append(canonicalKey ?: "null")
        append(" episode_title=").append(quote(episodeTitle ?: ""))
        append(" air_date=").append(airDate ?: "null")
        append(" detail=").append(quote(detail))
        if (nonFatal) append(" nonFatal=true")
    }

    private fun quote(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\""
}

data class BulkImportParseResult(
    val items: List<BulkImportItem>,
    val invalidRows: List<BulkImportRowDiagnostic>,
    val totalRows: Int
) {
    val isValid: Boolean get() = invalidRows.isEmpty()
}