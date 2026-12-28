package ua.kinoteka.app.util

import java.io.IOException
import java.net.SocketTimeoutException
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.BulkImportReasonCode
import ua.kinoteka.app.data.model.BulkImportRowDiagnostic
import ua.kinoteka.app.data.model.BulkImportStatus
import ua.kinoteka.app.data.model.BulkImportSummary

private fun Throwable.rootCause(): Throwable? {
    var current: Throwable? = this
    while (current?.cause !== null && current.cause !== current) {
        current = current.cause
    }
    return current
}

/** True for HTTP 429/5xx-style throttling, timeouts and IO failures. */
fun isRateLimitedOrTimeout(throwable: Throwable?): Boolean {
    var current: Throwable? = throwable
    var hops = 0
    while (current != null && hops++ < 8) {
        when (current) {
            is IOException -> return true
            is SocketTimeoutException -> return true
            else -> {
                val message = current.message ?: ""
                if (message.contains("429", ignoreCase = true) ||
                    message.contains("timeout", ignoreCase = true) ||
                    message.contains("timed out", ignoreCase = true)
                ) return true
            }
        }
        current = current.cause
    }
    return false
}

fun BulkImportItemResolution.toDiagnostic(item: BulkImportItem): BulkImportRowDiagnostic =
    BulkImportRowDiagnostic(
        rowIndex = item.rowIndex,
        status = status,
        reasonCode = reasonCode,
        query = item.query,
        year = item.year,
        country = item.country,
        seasonNumber = item.season,
        episodeNumber = item.episode ?: target?.episodeNumber,
        episodeTitle = item.episodeTitle ?: target?.episode?.name,
        airDate = item.airDate ?: target?.episode?.airDate,
        stage = stage,
        detail = detail,
        resolvedTmdbId = target?.tmdbId,
        candidateTmdbIds = candidates.map { it.tmdbId },
        seriesTmdbId = seriesTmdbId,
        canonicalKey = target?.canonicalKey,
        item = item
    )

fun BulkImportRowDiagnostic.logDiagnostic() {
    val level = when {
        nonFatal -> LogLevel.WARN
        status == BulkImportStatus.FAILED || status == BulkImportStatus.INVALID -> LogLevel.ERROR
        status == BulkImportStatus.NEEDS_REVIEW -> LogLevel.WARN
        else -> LogLevel.INFO
    }
    AppLogger.log(LogSource.TMDB, toLogMessage(), level)
}

/**
 * Builds the import summary from row outcomes plus non-fatal warnings.
 *
 * Invariant: sum(statusCounts) == outcomes.size, and sum(statusCounts) + excludedCount == total.
 * reasonCounts includes non-fatal warnings (e.g. a parent card that failed while the
 * episode row itself was still written).
 */
fun buildBulkImportSummary(
    total: Int,
    excludedItems: List<String>,
    outcomes: List<BulkImportRowDiagnostic>,
    warnings: List<BulkImportRowDiagnostic> = emptyList()
): BulkImportSummary {
    val statusCounts = BulkImportStatus.entries.associateWith { status ->
        outcomes.count { it.status == status }
    }
    val rawReasonCounts = (outcomes + warnings)
        .mapNotNull { it.reasonCode?.code }
        .groupingBy { it }
        .eachCount()
    val orderedReasonCounts = linkedMapOf<String, Int>()
    BulkImportReasonCode.entries.forEach { code ->
        orderedReasonCounts[code.code] = rawReasonCounts[code.code] ?: 0
    }
    rawReasonCounts.filterNot { it.key in orderedReasonCounts }.forEach { (key, value) ->
        orderedReasonCounts[key] = value
    }

    val counted = outcomes
    return BulkImportSummary(
        total = total,
        importedCount = statusCounts[BulkImportStatus.IMPORTED] ?: 0,
        skippedCount = statusCounts[BulkImportStatus.ALREADY_EXISTS] ?: 0,
        notFoundItems = counted.filter { it.status == BulkImportStatus.NOT_FOUND }.map { it.label },
        excludedItems = excludedItems,
        duplicateItems = counted.filter { it.status == BulkImportStatus.DUPLICATE_IN_FILE }.map { it.label },
        ambiguousItems = counted.filter { it.status == BulkImportStatus.NEEDS_REVIEW }.map { it.label },
        invalidItems = counted.filter { it.status == BulkImportStatus.INVALID }.map { it.label },
        failedItems = counted.filter { it.status == BulkImportStatus.FAILED }.map { it.label },
        reasonCounts = orderedReasonCounts,
        statusCounts = statusCounts,
        diagnostics = counted + warnings
    )
}

data class BulkImportWriteRequest(
    val rowIndex: Int,
    val item: BulkImportItem,
    val target: ResolvedBulkImportTarget,
    val isEpisode: Boolean,
    val ensureParentCard: suspend () -> Unit,
    val writeRow: suspend () -> Unit,
    val prepare: (suspend () -> Unit)? = null
)

data class BulkImportWriteResult(
    val row: BulkImportRowDiagnostic,
    val parentFailure: BulkImportRowDiagnostic? = null
)

/**
 * Executes one bulk-import row write with structured failure diagnostics.
 *
 * A failed parent card does NOT drop the episode row: the parent failure is returned
 * separately as a warning, and the row write is still attempted.
 */
object BulkImportWriteExecutor {

    suspend fun write(request: BulkImportWriteRequest): BulkImportWriteResult {
        var parentFailure: BulkImportRowDiagnostic? = null
        if (request.isEpisode) {
            try {
                request.ensureParentCard()
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                parentFailure = BulkImportRowDiagnostic(
                    rowIndex = request.rowIndex,
                    status = BulkImportStatus.FAILED,
                    reasonCode = BulkImportReasonCode.PARENT_CARD_CREATE_FAILED,
                    query = request.item.query,
                    year = request.item.year,
                    country = request.item.country,
                    seasonNumber = request.item.season,
                    episodeNumber = request.item.episode,
                    episodeTitle = request.item.episodeTitle,
                    airDate = request.item.airDate,
                    stage = BulkImportReasonCode.PARENT_CARD_CREATE_FAILED.stage,
                    detail = "Не вдалося створити картку серіалу ${request.target.tmdbId}: ${e.message ?: e::class.simpleName}",
                    resolvedTmdbId = request.target.tmdbId,
                    seriesTmdbId = request.target.tmdbId,
                    canonicalKey = request.target.canonicalKey,
                    nonFatal = true
                )
            }
        }

        try {
            request.prepare?.invoke()
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return BulkImportWriteResult(
                row = BulkImportRowDiagnostic(
                    rowIndex = request.rowIndex,
                    status = BulkImportStatus.FAILED,
                    reasonCode = if (isRateLimitedOrTimeout(e)) {
                        BulkImportReasonCode.RATE_LIMITED_OR_TIMEOUT
                    } else {
                        BulkImportReasonCode.ROOM_WRITE_FAILED
                    },
                    query = request.item.query,
                    year = request.item.year,
                    country = request.item.country,
                    seasonNumber = request.item.season,
                    episodeNumber = request.item.episode,
                    episodeTitle = request.item.episodeTitle ?: request.target.episode?.name,
                    airDate = request.item.airDate ?: request.target.episode?.airDate,
                    stage = "prepare",
                    detail = "Не вдалося підготувати запис: ${e.message ?: e::class.simpleName}",
                    resolvedTmdbId = request.target.tmdbId,
                    seriesTmdbId = if (request.isEpisode) request.target.tmdbId else null,
                    canonicalKey = request.target.canonicalKey
                ),
                parentFailure = parentFailure
            )
        }

        return try {
            request.writeRow()
            BulkImportWriteResult(
                row = BulkImportRowDiagnostic(
                    rowIndex = request.rowIndex,
                    status = BulkImportStatus.IMPORTED,
                    reasonCode = null,
                    query = request.item.query,
                    year = request.item.year,
                    country = request.item.country,
                    seasonNumber = request.item.season,
                    episodeNumber = request.item.episode,
                    episodeTitle = request.item.episodeTitle ?: request.target.episode?.name,
                    airDate = request.item.airDate ?: request.target.episode?.airDate,
                    stage = "room_write",
                    detail = if (request.isEpisode) "Епізод збережено" else "Картка збережена",
                    resolvedTmdbId = request.target.tmdbId,
                    seriesTmdbId = if (request.isEpisode) request.target.tmdbId else null,
                    canonicalKey = request.target.canonicalKey
                ),
                parentFailure = parentFailure
            )
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            BulkImportWriteResult(
                row = BulkImportRowDiagnostic(
                    rowIndex = request.rowIndex,
                    status = BulkImportStatus.FAILED,
                    reasonCode = if (isRateLimitedOrTimeout(e)) {
                        BulkImportReasonCode.RATE_LIMITED_OR_TIMEOUT
                    } else {
                        BulkImportReasonCode.ROOM_WRITE_FAILED
                    },
                    query = request.item.query,
                    year = request.item.year,
                    country = request.item.country,
                    seasonNumber = request.item.season,
                    episodeNumber = request.item.episode,
                    episodeTitle = request.item.episodeTitle ?: request.target.episode?.name,
                    airDate = request.item.airDate ?: request.target.episode?.airDate,
                    stage = "room_write",
                    detail = buildString {
                        append("Помилка запису: ${e.message ?: e::class.simpleName}")
                        if (parentFailure != null) append("; parent_card: ${parentFailure.detail}")
                    },
                    resolvedTmdbId = request.target.tmdbId,
                    seriesTmdbId = if (request.isEpisode) request.target.tmdbId else null,
                    canonicalKey = request.target.canonicalKey
                ),
                parentFailure = null
            )
        }
    }
}