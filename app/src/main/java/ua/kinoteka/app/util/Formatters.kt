package ua.kinoteka.app.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val ukLocale = Locale("uk", "UA")

    const val MISSING_OVERVIEW_UK_PLACEHOLDER = "Опис українською тимчасово відсутній"

    fun formatDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "—"
        return Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(dateFormatter)
    }

    fun formatRuntime(minutes: Int?): String? {
        if (minutes == null || minutes <= 0) return null
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 && mins > 0 -> "$hours год $mins хв"
            hours > 0 -> "$hours год"
            else -> "$mins хв"
        }
    }

    fun formatSeasons(seasons: Int?): String? {
        if (seasons == null || seasons <= 0) return null
        val mod100 = seasons % 100
        val mod10 = seasons % 10
        val word = when {
            mod100 in 11..14 -> "сезонів"
            mod10 == 1 -> "сезон"
            mod10 in 2..4 -> "сезони"
            else -> "сезонів"
        }
        return "$seasons $word"
    }

    fun formatImdbRating(rating: Double?): String? {
        if (rating == null || rating <= 0.0) return null
        return String.format(Locale.US, "%.1f", rating)
    }

    /**
     * Checks whether an overview contains Ukrainian/Cyrillic text (preventing display of raw English).
     */
    fun hasUkrainianOverview(overview: String?): Boolean {
        if (overview.isNullOrBlank()) return false
        return overview.any { ch -> ch in '\u0400'..'\u04FF' }
    }

    fun displayOverviewOrPlaceholder(overview: String?): String {
        return if (hasUkrainianOverview(overview)) {
            overview!!.trim()
        } else {
            MISSING_OVERVIEW_UK_PLACEHOLDER
        }
    }

    private val customCountryOverrides = mapOf(
        "US" to "США",
        "USA" to "США",
        "UNITED STATES" to "США",
        "UNITED STATES OF AMERICA" to "США",
        "GB" to "Велика Британія",
        "UK" to "Велика Британія",
        "UNITED KINGDOM" to "Велика Британія",
        "SU" to "СРСР",
        "USSR" to "СРСР",
        "SOVIET UNION" to "СРСР",
        "YU" to "Югославія",
        "YUGOSLAVIA" to "Югославія",
        "CS" to "Чехословаччина",
        "XC" to "Чехословаччина",
        "XG" to "НДР",
        "UA" to "Україна",
        "KR" to "Південна Корея",
        "SOUTH KOREA" to "Південна Корея",
        "KP" to "Північна Корея",
        "CZ" to "Чехія",
        "CZECH REPUBLIC" to "Чехія",
        "CZECHIA" to "Чехія",
        "NL" to "Нідерланди",
        "NETHERLANDS" to "Нідерланди",
        "ZA" to "ПАР",
        "AE" to "ОАЕ",
        "HK" to "Гонконг",
        "TW" to "Тайвань",
        "TR" to "Туреччина",
        "TURKEY" to "Туреччина"
    )

    private val englishNameToIso: Map<String, String> by lazy {
        Locale.getISOCountries().associate { iso ->
            Locale("", iso).getDisplayCountry(Locale.ENGLISH).uppercase(Locale.US) to iso
        }
    }

    fun localizeCountry(codeOrName: String): String {
        val trimmed = codeOrName.trim()
        if (trimmed.isEmpty()) return ""
        val upper = trimmed.uppercase(Locale.US)

        customCountryOverrides[upper]?.let { return it }

        // Direct 2-letter ISO code localization via Android Locale("uk")
        if (trimmed.length == 2 && trimmed.all { it.isLetter() }) {
            val localized = Locale("", upper).getDisplayCountry(ukLocale)
            if (localized.isNotBlank() && !localized.equals(upper, ignoreCase = true)) {
                return localized.replaceFirstChar { it.titlecase(ukLocale) }
            }
        }

        // English full country name -> ISO -> Ukrainian
        englishNameToIso[upper]?.let { iso ->
            customCountryOverrides[iso]?.let { return it }
            val localized = Locale("", iso).getDisplayCountry(ukLocale)
            if (localized.isNotBlank()) {
                return localized.replaceFirstChar { it.titlecase(ukLocale) }
            }
        }

        return trimmed
    }
}
