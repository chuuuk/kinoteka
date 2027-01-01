package ua.kinoteka.app.data.model

import org.json.JSONArray
import org.json.JSONObject

enum class TitleInfoContentType(
    val headerTitle: String,
    val castSectionTitle: String
) {
    ANIME("Про аніме", "Ролі озвучували"),
    ANIMATED_SERIES("Про мультсеріал", "Ролі озвучували"),
    ANIMATED_MOVIE("Про мультфільм", "Ролі озвучували"),
    SERIES("Про серіал", "У головних ролях"),
    MOVIE("Про фільм", "У головних ролях")
}

object TitleInfoConstants {
    const val GENRE_ANIMATION_ID = 16
    const val TTL_ONGOING_MS = 24L * 60 * 60 * 1000L // 24 hours
    const val TTL_ENDED_OR_MOVIE_MS = 14L * 24 * 60 * 60 * 1000L // 14 days
    const val MAX_TMDB_CACHE_TTL_MS = 180L * 24 * 60 * 60 * 1000L // strictly <= 6 months
    const val PROFILE_IMAGE_BASE = "https://image.tmdb.org/t/p/w185"
}

/**
 * Resolves the header & cast section title for the collapsible info block.
 * Anime rule is ALWAYS checked first: Animation genre (16) AND original_language == "ja".
 */
fun resolveTitleInfoContentType(
    mediaType: String,
    genreIds: List<Int>,
    originalLanguage: String?
): TitleInfoContentType {
    val isTv = mediaType.equals("tv", ignoreCase = true)
    val isAnimation = genreIds.contains(TitleInfoConstants.GENRE_ANIMATION_ID)
    val isJapanese = originalLanguage?.trim()?.equals("ja", ignoreCase = true) == true
    return when {
        isAnimation && isJapanese -> TitleInfoContentType.ANIME
        isTv && isAnimation -> TitleInfoContentType.ANIMATED_SERIES
        !isTv && isAnimation -> TitleInfoContentType.ANIMATED_MOVIE
        isTv -> TitleInfoContentType.SERIES
        else -> TitleInfoContentType.MOVIE
    }
}

data class TitleInfoPerson(
    val id: Int,
    val name: String,
    val role: String = "",
    val profilePath: String? = null,
    val order: Int = 0,
    val episodeCount: Int = 0
) {
    val profileUrl: String?
        get() = profilePath?.trim()?.takeIf { it.isNotEmpty() }?.let {
            if (it.startsWith("http")) it else "${TitleInfoConstants.PROFILE_IMAGE_BASE}$it"
        }

    val initials: String
        get() {
            val parts = name.trim()
                .split(Regex("[\\s\\-']+"))
                .filter { it.isNotBlank() && it.first().isLetterOrDigit() }
            return when {
                parts.isEmpty() -> "?"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }
}

data class TitleInfoCompany(
    val id: Int,
    val name: String,
    val logoPath: String? = null,
    val isNetwork: Boolean = false
)

data class TitleInfoAgeRating(
    val rating: String,
    val region: String
) {
    val displayText: String
        get() {
            if (region.equals("UA", ignoreCase = true)) return rating
            val mapped = if (region.equals("US", ignoreCase = true)) {
                TitleInfoDetails.mapUsAgeRatingToUkBadge(rating)
            } else null
            return if (mapped != null) "$mapped ($region $rating)" else "$rating ($region)"
        }
}

enum class TitleBrowseMode {
    PERSON,
    NETWORK,
    STUDIO
}

data class TitleBrowseRequest(
    val mode: TitleBrowseMode,
    val id: Int,
    val name: String
)

sealed interface TitleInfoRowValue {
    data class Plain(val text: String) : TitleInfoRowValue
    data class People(val items: List<TitleInfoPerson>) : TitleInfoRowValue
    data class Companies(val items: List<TitleInfoCompany>) : TitleInfoRowValue
}

data class TitleInfoRow(
    val label: String,
    val value: TitleInfoRowValue
)

data class TitleInfoDetails(
    val tmdbId: Int,
    val mediaType: String,
    val originalLanguage: String = "",
    val genreIds: List<Int> = emptyList(),
    val status: String? = null,
    val firstAirDate: String? = null,
    val releaseDate: String? = null,
    val runtimeMinutes: Int? = null,
    val episodeRunTimeMinutes: Int? = null,
    val airedSeasonsCount: Int? = null,
    val directors: List<TitleInfoPerson> = emptyList(),
    val creators: List<TitleInfoPerson> = emptyList(),
    val cast: List<TitleInfoPerson> = emptyList(),
    val networks: List<TitleInfoCompany> = emptyList(),
    val studios: List<TitleInfoCompany> = emptyList(),
    val ageRating: TitleInfoAgeRating? = null,
    val imdbId: String? = null,
    val imdbRating: Double? = null,
    val awards: String? = null,
    val watchProvidersFlatrate: List<String> = emptyList(),
    val fetchedAtMs: Long = System.currentTimeMillis(),
    val ttlMs: Long = TitleInfoConstants.TTL_ENDED_OR_MOVIE_MS,
    val isEnded: Boolean = true
) {
    val contentType: TitleInfoContentType
        get() = resolveTitleInfoContentType(mediaType, genreIds, originalLanguage)

    val isExpired: Boolean
        get() {
            val effectiveTtl = ttlMs.coerceIn(0L, TitleInfoConstants.MAX_TMDB_CACHE_TTL_MS)
            return System.currentTimeMillis() - fetchedAtMs > effectiveTtl
        }

    fun localizedLanguageName(): String? = localizeLanguageCode(originalLanguage)

    fun localizedStatus(): String? = localizeTvStatus(status)

    /**
     * Builds the ordered key-value rows for the collapsible info card.
     * Completely hides any row if both primary and fallback values are missing.
     */
    fun toInfoRows(): List<TitleInfoRow> {
        val isTv = mediaType.equals("tv", ignoreCase = true)
        val rows = mutableListOf<TitleInfoRow>()

        // 1. Author
        if (isTv) {
            when {
                creators.isNotEmpty() -> rows += TitleInfoRow("Творець", TitleInfoRowValue.People(creators.take(3)))
                directors.isNotEmpty() -> rows += TitleInfoRow("Режисер", TitleInfoRowValue.People(directors.take(3)))
            }
        } else {
            if (directors.isNotEmpty()) {
                rows += TitleInfoRow("Режисер", TitleInfoRowValue.People(directors.take(3)))
            }
        }

        // 2. Duration
        if (isTv) {
            val epMins = episodeRunTimeMinutes?.takeIf { it > 0 }
            if (epMins != null) {
                rows += TitleInfoRow("Тривалість серії", TitleInfoRowValue.Plain("$epMins хв"))
            }
        } else {
            val movieMins = runtimeMinutes?.takeIf { it > 0 }
            if (movieMins != null) {
                val formatted = if (movieMins >= 60) {
                    val h = movieMins / 60
                    val m = movieMins % 60
                    if (m > 0) "$h год $m хв" else "$h год"
                } else {
                    "$movieMins хв"
                }
                rows += TitleInfoRow("Тривалість", TitleInfoRowValue.Plain(formatted))
            }
        }

        // 3. Age rating
        ageRating?.takeIf { it.rating.isNotBlank() }?.let { ar ->
            rows += TitleInfoRow("Віковий рейтинг", TitleInfoRowValue.Plain(ar.displayText))
        }

        // 4. Release / Status
        if (isTv) {
            val statusText = localizedStatus()
            val airDateText = firstAirDate?.takeIf { it.isNotBlank() }?.let(::formatDisplayDateUk)
            when {
                !statusText.isNullOrBlank() -> rows += TitleInfoRow("Статус", TitleInfoRowValue.Plain(statusText))
                !airDateText.isNullOrBlank() -> rows += TitleInfoRow("Дата прем’єри", TitleInfoRowValue.Plain(airDateText))
            }
        } else {
            val relText = releaseDate?.takeIf { it.isNotBlank() }?.let(::formatDisplayDateUk)
            if (!relText.isNullOrBlank()) {
                rows += TitleInfoRow("Дата прем’єри", TitleInfoRowValue.Plain(relText))
            }
        }

        // 5. Producer (Platform / Studio)
        if (isTv) {
            when {
                networks.isNotEmpty() -> rows += TitleInfoRow("Платформа", TitleInfoRowValue.Companies(networks.take(3)))
                studios.isNotEmpty() -> rows += TitleInfoRow("Студія", TitleInfoRowValue.Companies(studios.take(3)))
            }
        } else {
            if (studios.isNotEmpty()) {
                rows += TitleInfoRow("Студія", TitleInfoRowValue.Companies(studios.take(3)))
            }
        }

        // 6. Original language
        localizedLanguageName()?.let { lang ->
            rows += TitleInfoRow("Мова оригіналу", TitleInfoRowValue.Plain(lang))
        }

        // 7. Optional OMDb awards enrichment
        awards?.trim()?.takeIf { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) }?.let { aw ->
            rows += TitleInfoRow("Нагороди", TitleInfoRowValue.Plain(localizeAwardsUk(aw)))
        }

        return rows
    }

    fun toJsonString(): String {
        val root = JSONObject()
        root.put("tmdbId", tmdbId)
        root.put("mediaType", mediaType)
        root.put("originalLanguage", originalLanguage)
        root.put("genreIds", JSONArray(genreIds))
        status?.let { root.put("status", it) }
        firstAirDate?.let { root.put("firstAirDate", it) }
        releaseDate?.let { root.put("releaseDate", it) }
        runtimeMinutes?.let { root.put("runtimeMinutes", it) }
        episodeRunTimeMinutes?.let { root.put("episodeRunTimeMinutes", it) }
        airedSeasonsCount?.let { root.put("airedSeasonsCount", it) }
        root.put("directors", peopleToJson(directors))
        root.put("creators", peopleToJson(creators))
        root.put("cast", peopleToJson(cast))
        root.put("networks", companiesToJson(networks))
        root.put("studios", companiesToJson(studios))
        ageRating?.let {
            root.put("ageRating", JSONObject().apply {
                put("rating", it.rating)
                put("region", it.region)
            })
        }
        imdbId?.let { root.put("imdbId", it) }
        imdbRating?.let { root.put("imdbRating", it) }
        awards?.let { root.put("awards", it) }
        root.put("watchProvidersFlatrate", JSONArray(watchProvidersFlatrate))
        root.put("fetchedAtMs", fetchedAtMs)
        root.put("ttlMs", ttlMs)
        root.put("isEnded", isEnded)
        return root.toString()
    }

    companion object {
        fun fromJsonString(json: String): TitleInfoDetails? = runCatching {
            val obj = JSONObject(json)
            val genreIds = mutableListOf<Int>()
            obj.optJSONArray("genreIds")?.let { arr ->
                for (i in 0 until arr.length()) genreIds += arr.optInt(i)
            }
            val watchProviders = mutableListOf<String>()
            obj.optJSONArray("watchProvidersFlatrate")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { watchProviders += it }
                }
            }
            val ar = obj.optJSONObject("ageRating")?.let { arObj ->
                val r = arObj.optString("rating").trim()
                val reg = arObj.optString("region").trim()
                if (r.isNotEmpty() && reg.isNotEmpty()) TitleInfoAgeRating(r, reg) else null
            }
            TitleInfoDetails(
                tmdbId = obj.getInt("tmdbId"),
                mediaType = obj.optString("mediaType", "movie"),
                originalLanguage = obj.optString("originalLanguage", ""),
                genreIds = genreIds,
                status = obj.optString("status").takeIf { it.isNotBlank() },
                firstAirDate = obj.optString("firstAirDate").takeIf { it.isNotBlank() },
                releaseDate = obj.optString("releaseDate").takeIf { it.isNotBlank() },
                runtimeMinutes = if (obj.has("runtimeMinutes")) obj.optInt("runtimeMinutes") else null,
                episodeRunTimeMinutes = if (obj.has("episodeRunTimeMinutes")) obj.optInt("episodeRunTimeMinutes") else null,
                airedSeasonsCount = if (obj.has("airedSeasonsCount")) obj.optInt("airedSeasonsCount") else null,
                directors = parsePeopleJson(obj.optJSONArray("directors")),
                creators = parsePeopleJson(obj.optJSONArray("creators")),
                cast = parsePeopleJson(obj.optJSONArray("cast")),
                networks = parseCompaniesJson(obj.optJSONArray("networks")),
                studios = parseCompaniesJson(obj.optJSONArray("studios")),
                ageRating = ar,
                imdbId = obj.optString("imdbId").takeIf { it.isNotBlank() },
                imdbRating = if (obj.has("imdbRating")) obj.optDouble("imdbRating") else null,
                awards = obj.optString("awards").takeIf { it.isNotBlank() },
                watchProvidersFlatrate = watchProviders,
                fetchedAtMs = obj.optLong("fetchedAtMs", 0L),
                ttlMs = obj.optLong("ttlMs", TitleInfoConstants.TTL_ENDED_OR_MOVIE_MS),
                isEnded = obj.optBoolean("isEnded", true)
            )
        }.getOrNull()

        private fun peopleToJson(list: List<TitleInfoPerson>): JSONArray = JSONArray().apply {
            list.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("role", p.role)
                    p.profilePath?.let { put("profilePath", it) }
                    put("order", p.order)
                    put("episodeCount", p.episodeCount)
                })
            }
        }

        private fun parsePeopleJson(arr: JSONArray?): List<TitleInfoPerson> {
            if (arr == null) return emptyList()
            val out = mutableListOf<TitleInfoPerson>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optInt("id", 0)
                val name = o.optString("name").trim()
                if (id > 0 && name.isNotEmpty()) {
                    out += TitleInfoPerson(
                        id = id,
                        name = name,
                        role = o.optString("role", ""),
                        profilePath = o.optString("profilePath").takeIf { it.isNotBlank() },
                        order = o.optInt("order", i),
                        episodeCount = o.optInt("episodeCount", 0)
                    )
                }
            }
            return out
        }

        private fun companiesToJson(list: List<TitleInfoCompany>): JSONArray = JSONArray().apply {
            list.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    c.logoPath?.let { put("logoPath", it) }
                    put("isNetwork", c.isNetwork)
                })
            }
        }

        private fun parseCompaniesJson(arr: JSONArray?): List<TitleInfoCompany> {
            if (arr == null) return emptyList()
            val out = mutableListOf<TitleInfoCompany>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optInt("id", 0)
                val name = o.optString("name").trim()
                if (id > 0 && name.isNotEmpty()) {
                    out += TitleInfoCompany(
                        id = id,
                        name = name,
                        logoPath = o.optString("logoPath").takeIf { it.isNotBlank() },
                        isNetwork = o.optBoolean("isNetwork", false)
                    )
                }
            }
            return out
        }

        /**
         * Pure selection helper: prefers UA rating, otherwise falls back to US (with country label).
         */
        fun selectPreferredAgeRating(entries: List<Pair<String, String>>): TitleInfoAgeRating? {
            var usRating: String? = null
            for ((rawRegion, rawRating) in entries) {
                val iso = rawRegion.trim().uppercase()
                val rating = rawRating.trim()
                if (rating.isBlank()) continue
                if (iso == "UA") return TitleInfoAgeRating(rating, "UA")
                if (iso == "US" && usRating == null) usRating = rating
            }
            return usRating?.let { TitleInfoAgeRating(it, "US") }
        }

        /**
         * Resolves age rating preferring UA, then falling back to US (with country label).
         */
        fun resolveMovieAgeRating(releaseDatesResults: JSONArray?): TitleInfoAgeRating? {
            if (releaseDatesResults == null) return null
            val candidates = mutableListOf<Pair<String, String>>()
            for (i in 0 until releaseDatesResults.length()) {
                val entry = releaseDatesResults.optJSONObject(i) ?: continue
                val iso = entry.optString("iso_3166_1").trim().uppercase()
                if (iso != "UA" && iso != "US") continue
                val dates = entry.optJSONArray("release_dates") ?: continue
                for (j in 0 until dates.length()) {
                    val cert = dates.optJSONObject(j)?.optString("certification")?.trim().orEmpty()
                    if (cert.isNotBlank()) {
                        candidates += iso to cert
                        break
                    }
                }
            }
            return selectPreferredAgeRating(candidates)
        }

        /**
         * Resolves TV content rating preferring UA, then falling back to US (with country label).
         */
        fun resolveTvAgeRating(contentRatingsResults: JSONArray?): TitleInfoAgeRating? {
            if (contentRatingsResults == null) return null
            val candidates = mutableListOf<Pair<String, String>>()
            for (i in 0 until contentRatingsResults.length()) {
                val entry = contentRatingsResults.optJSONObject(i) ?: continue
                val iso = entry.optString("iso_3166_1").trim().uppercase()
                val rating = entry.optString("rating").trim()
                if (rating.isNotBlank()) {
                    candidates += iso to rating
                }
            }
            return selectPreferredAgeRating(candidates)
        }

        fun mapUsAgeRatingToUkBadge(raw: String): String? {
            return when (raw.trim().uppercase()) {
                "G", "TV-G", "TV-Y" -> "0+"
                "PG" -> "6+"
                "TV-PG", "TV-Y7", "TV-Y7-FV" -> "12+"
                "PG-13" -> "13+"
                "TV-14", "R" -> "16+"
                "NC-17", "TV-MA" -> "18+"
                else -> null
            }
        }

        private fun pluralUk(n: Int, one: String, few: String, many: String): String {
            val mod100 = n % 100
            val mod10 = n % 10
            return when {
                mod100 in 11..14 -> many
                mod10 == 1 -> one
                mod10 in 2..4 -> few
                else -> many
            }
        }

        /**
         * Localizes OMDb "Awards" strings (wins, nominations, Oscar) into Ukrainian
         * with proper pluralization, safely falling back to the original string if unmatched.
         */
        fun localizeAwardsUk(raw: String): String {
            val clean = raw.trim()
            if (clean.isEmpty() || clean.equals("N/A", ignoreCase = true)) return clean

            val parts = mutableListOf<String>()
            var matched = false

            Regex("""Won\s+(\d+)\s+Oscars?""", RegexOption.IGNORE_CASE).find(clean)?.let { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@let
                parts += "$n ${pluralUk(n, "Оскар", "Оскари", "Оскарів")}"
                matched = true
            }
            Regex("""Nominated\s+for\s+(\d+)\s+Oscars?""", RegexOption.IGNORE_CASE).find(clean)?.let { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@let
                parts += "$n ${pluralUk(n, "номінація", "номінації", "номінацій")} на Оскар"
                matched = true
            }
            Regex("""(\d+)\s+wins?""", RegexOption.IGNORE_CASE).find(clean)?.let { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@let
                parts += "$n ${pluralUk(n, "перемога", "перемоги", "перемог")}"
                matched = true
            }
            Regex("""(\d+)\s+nominations?""", RegexOption.IGNORE_CASE).find(clean)?.let { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@let
                parts += "$n ${pluralUk(n, "номінація", "номінації", "номінацій")}"
                matched = true
            }

            return if (matched && parts.isNotEmpty()) parts.joinToString(" · ") else clean
        }

        fun localizeTvStatus(raw: String?): String? {
            val clean = raw?.trim().orEmpty()
            if (clean.isEmpty()) return null
            return when (clean.lowercase()) {
                "returning series" -> "Виходить"
                "ended" -> "Завершено"
                "canceled", "cancelled" -> "Скасовано"
                "in production" -> "У виробництві"
                "planned" -> "Заплановано"
                "pilot" -> "Пілот"
                else -> clean
            }
        }

        fun localizeLanguageCode(rawCode: String?): String? {
            val code = rawCode?.trim()?.lowercase().orEmpty()
            if (code.isEmpty()) return null
            return when (code) {
                "uk" -> "Українська"
                "en" -> "Англійська"
                "ja" -> "Японська"
                "ko" -> "Корейська"
                "fr" -> "Французька"
                "de" -> "Німецька"
                "es" -> "Іспанська"
                "it" -> "Італійська"
                "pl" -> "Польська"
                "pt" -> "Португальська"
                "zh", "cn" -> "Китайська"
                "sv" -> "Шведська"
                "da" -> "Данська"
                "no", "nb", "nn" -> "Норвезька"
                "fi" -> "Фінська"
                "nl" -> "Нідерландська"
                "cs" -> "Чеська"
                "tr" -> "Турецька"
                "hi" -> "Гінді"
                "th" -> "Тайська"
                "el" -> "Грецька"
                "ro" -> "Румунська"
                "hu" -> "Угорська"
                "he" -> "Іврит"
                "ar" -> "Арабська"
                else -> runCatching {
                    java.util.Locale.forLanguageTag(code)
                        .getDisplayLanguage(java.util.Locale.forLanguageTag("uk"))
                        .replaceFirstChar { it.uppercase() }
                }.getOrNull()?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
            }
        }

        fun formatDisplayDateUk(isoDate: String): String? {
            val parts = isoDate.trim().take(10).split("-")
            if (parts.size != 3) return isoDate.trim().takeIf { it.isNotBlank() }
            val year = parts[0]
            val month = when (parts[1]) {
                "01" -> "січня"
                "02" -> "лютого"
                "03" -> "березня"
                "04" -> "квітня"
                "05" -> "травня"
                "06" -> "червня"
                "07" -> "липня"
                "08" -> "серпня"
                "09" -> "вересня"
                "10" -> "жовтня"
                "11" -> "листопада"
                "12" -> "грудня"
                else -> return isoDate.trim().take(10)
            }
            val day = parts[2].trimStart('0').ifEmpty { parts[2] }
            return "$day $month $year"
        }
    }
}
