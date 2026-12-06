package ua.kinoteka.app.util

import android.content.Context
import android.content.SharedPreferences
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * Enforces strict Ukrainian / Latin display titles across search results, collections, details,
 * and imports, rejecting foreign scripts (CJK, Kana, Hangul, Arabic, etc.) and Russian-only
 * Cyrillic characters (`ы`, `э`, `ъ`, `ё`), plus cascading fallback query normalization and
 * persistent caching for Gemini-translated titles.
 */
object TitleLocalizationHelper {

    private const val PREFS_NAME = "kinoteka_title_translations_v1"
    private const val RUSSIAN_ONLY_CHARS = "ЫыЭэЪъЁё"
    private const val UKRAINIAN_EXTRA_CHARS = "ІіЇїЄєҐґ"
    private val COMBINING_DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val MULTI_SPACE = Regex("\\s+")

    private val STRIPPABLE_PREFIXES = listOf(
        "The Killing of ",
        "The Story of ",
        "The Murder of ",
        "The Mystery of ",
        "The Legend of ",
        "The Secret of ",
        "The Case of ",
        "The Ballad of ",
        "The Rise of ",
        "The Fall of ",
        "The Adventures of ",
        "Killing of ",
        "Story of ",
        "Вбивство ",
        "Історія ",
        "Таємниця ",
        "Легенда про ",
        "Справа ",
        "Нові злощасні пригоди ",
        "Пригоди "
    )

    private val SUBTITLE_SEPARATORS = listOf(":", " — ", " – ", " - ", " | ")

    private val memoryCache = ConcurrentHashMap<String, String>()
    @Volatile
    private var sharedPrefs: SharedPreferences? = null

    fun ensureInitialized(context: Context) {
        if (sharedPrefs != null) return
        synchronized(this) {
            if (sharedPrefs != null) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            sharedPrefs = prefs
            prefs.all.forEach { (k, v) ->
                val value = v as? String
                if (!k.isNullOrBlank() && !value.isNullOrBlank()) {
                    memoryCache[k] = value
                }
            }
        }
    }

    private fun cacheKey(rawTitle: String): String =
        rawTitle.trim().replace(MULTI_SPACE, " ").lowercase()

    fun getCachedTranslation(rawTitle: String): String? {
        val key = cacheKey(rawTitle)
        if (key.isBlank()) return null
        return memoryCache[key]
    }

    fun cacheTranslations(translations: Map<String, String>) {
        if (translations.isEmpty()) return
        val editor = sharedPrefs?.edit()
        translations.forEach { (source, translated) ->
            val cleanSource = cacheKey(source)
            val cleanTranslated = translated.trim()
            if (cleanSource.isNotBlank() && cleanTranslated.isNotBlank() && isValidDisplayTitle(cleanTranslated)) {
                memoryCache[cleanSource] = cleanTranslated
                editor?.putString(cleanSource, cleanTranslated)
            }
        }
        editor?.apply()
    }

    /**
     * Returns true ONLY if [title] contains no Russian-only letters (`ы`, `э`, `ъ`, `ё`)
     * and every alphabetic character belongs to Ukrainian Cyrillic or Latin script.
     * CJK, Japanese Kana, Hangul, Arabic, Thai, Hebrew, Greek, etc. are strictly rejected.
     */
    fun isValidDisplayTitle(title: String?): Boolean {
        val trimmed = title?.trim() ?: return false
        if (trimmed.isBlank()) return false

        var hasAllowedLetterOrDigit = false
        for (ch in trimmed) {
            if (ch in RUSSIAN_ONLY_CHARS) return false
            if (ch.isDigit()) {
                hasAllowedLetterOrDigit = true
                continue
            }
            if (ch.isLetter()) {
                val isUkCyrillic = (ch in 'А'..'Я' || ch in 'а'..'я' || ch in UKRAINIAN_EXTRA_CHARS) &&
                    ch !in RUSSIAN_ONLY_CHARS
                val isLatin = (ch in 'A'..'Z' || ch in 'a'..'z' ||
                    ch in '\u00C0'..'\u00D6' || ch in '\u00D8'..'\u00F6' || ch in '\u00F8'..'\u024F')
                if (!isUkCyrillic && !isLatin) {
                    return false
                }
                hasAllowedLetterOrDigit = true
            }
        }
        return hasAllowedLetterOrDigit
    }

    /**
     * Returns true if [title] is a valid display title AND contains at least one Ukrainian Cyrillic letter.
     */
    fun containsUkrainianCyrillic(title: String?): Boolean {
        val trimmed = title?.trim() ?: return false
        if (!isValidDisplayTitle(trimmed)) return false
        return trimmed.any { ch ->
            (ch in 'А'..'Я' || ch in 'а'..'я' || ch in UKRAINIAN_EXTRA_CHARS) &&
                ch !in RUSSIAN_ONLY_CHARS
        }
    }

    /**
     * Picks the best valid display title among Ukrainian and English/fallback candidates,
     * never returning a CJK/foreign or Russian-character title if a valid candidate exists.
     */
    fun pickValidDisplayTitle(
        ukTitle: String?,
        enTitle: String?,
        originalTitle: String? = null
    ): String {
        val uk = ukTitle?.trim().orEmpty()
        if (isValidDisplayTitle(uk)) return uk

        val en = enTitle?.trim().orEmpty()
        if (isValidDisplayTitle(en)) return en

        val orig = originalTitle?.trim().orEmpty()
        if (isValidDisplayTitle(orig)) return orig

        // Check memory translation cache before falling back to raw non-valid string
        listOf(uk, en, orig).firstNotNullOfOrNull { candidate ->
            candidate.takeIf { it.isNotBlank() }?.let { getCachedTranslation(it) }
        }?.let { return it }

        return uk.ifBlank { en.ifBlank { orig.ifBlank { "Без назви" } } }
    }

    /**
     * Removes diacritical marks from Latin text (e.g. `Chloé -> Chloe`, `Amélie -> Amelie`, `Noël -> Noel`).
     */
    fun stripDiacritics(raw: String): String {
        if (raw.isBlank()) return ""
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFD)
        return COMBINING_DIACRITICS.replace(normalized, "")
            .replace('’', '\'')
            .replace('`', '\'')
            .replace(MULTI_SPACE, " ")
            .trim()
    }

    /**
     * Builds ordered cascading fallback TMDB search queries when initial bilingual search returns 0 matches:
     * 1. `altTitle` (shorter/colloquial Gemini title)
     * 2. Stripped common documentary/franchise prefixes (`"The Killing of "`, `"The Story of "`, `"Вбивство "`, etc.)
     * 3. Stripped subtitles after `:`, `—`, `–`, ` - `, `|`
     * 4. Diacritics stripped (`é -> e`, `ë -> e`)
     */
    fun buildFallbackQueries(
        title: String,
        originalTitle: String?,
        altTitle: String?
    ): List<String> {
        val initialLower = linkedSetOf<String>()
        listOfNotNull(title, originalTitle)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { initialLower.add(it.lowercase()) }

        val candidates = linkedSetOf<String>()

        fun addCandidate(raw: String?) {
            val clean = raw?.trim()?.replace(MULTI_SPACE, " ")?.trim('"', '«', '»', '\'') ?: return
            if (clean.length < 2) return
            val lower = clean.lowercase()
            if (lower !in initialLower) {
                candidates.add(clean)
            }
        }

        // 1. Explicit Gemini altTitle first
        addCandidate(altTitle)

        val seeds = listOfNotNull(altTitle, originalTitle, title)
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // 2. Strip common documentary/franchise prefixes
        seeds.forEach { seed ->
            STRIPPABLE_PREFIXES.forEach { prefix ->
                if (seed.startsWith(prefix, ignoreCase = true) && seed.length > prefix.length + 2) {
                    val stripped = seed.substring(prefix.length).trim()
                    addCandidate(stripped)
                    addCandidate(stripDiacritics(stripped))
                }
            }
        }

        // 3. Strip subtitles after `:`, ` — `, ` – `, ` - `, ` | `
        seeds.forEach { seed ->
            SUBTITLE_SEPARATORS.forEach { sep ->
                val idx = seed.indexOf(sep)
                if (idx >= 2) {
                    val head = seed.substring(0, idx).trim()
                    addCandidate(head)
                    addCandidate(stripDiacritics(head))
                }
            }
        }

        // 4. Diacritics stripped on full seeds (e.g. "Chloé" -> "Chloe")
        seeds.forEach { seed ->
            val noDiacritics = stripDiacritics(seed)
            if (!noDiacritics.equals(seed, ignoreCase = true)) {
                addCandidate(noDiacritics)
            }
        }

        return candidates.toList()
    }
}
