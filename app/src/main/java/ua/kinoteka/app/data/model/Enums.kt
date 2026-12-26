package ua.kinoteka.app.data.model

enum class ThemeMode(val key: String, val labelUk: String) {
    SYSTEM("system", "Як у системи"),
    LIGHT("light", "Світла"),
    DARK("dark", "Темна"),
    AMOLED("amoled", "AMOLED");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.find { it.key == key } ?: SYSTEM
    }
}

enum class ColorPalette(val key: String, val labelUk: String) {
    SKY_BLUE("sky_blue", "Блакитна"),
    SYSTEM("system", "Як у системи"),
    BLUE("blue", "Синя"),
    LAVENDER("lavender", "Лавандова"),
    EMERALD("emerald", "Смарагдова"),
    BURGUNDY("burgundy", "Бургунді"),
    CUSTOM("custom", "Власний колір");

    companion object {
        fun fromKey(key: String?): ColorPalette = entries.find { it.key == key } ?: SYSTEM
    }
}

enum class ViewMode(val key: String, val labelUk: String) {
    LIST("list", "Список"),
    SHELF("shelf", "Полиця");

    companion object {
        fun fromKey(key: String?): ViewMode = entries.find { it.key == key } ?: LIST
    }
}

enum class ListDensity(
    val key: String,
    val labelUk: String,
    val posterWidthDp: Int,
    val cardPaddingDp: Int,
    val listSpacingDp: Int,
    val descriptionMaxLines: Int,
    val maxGenreTags: Int
) {
    NORMAL(
        key = "normal",
        labelUk = "Звичайний",
        posterWidthDp = 86,
        cardPaddingDp = 10,
        listSpacingDp = 10,
        descriptionMaxLines = 3,
        maxGenreTags = 3
    ),
    COMPACT(
        key = "compact",
        labelUk = "Компактний",
        posterWidthDp = 66,
        cardPaddingDp = 8,
        listSpacingDp = 8,
        descriptionMaxLines = 2,
        maxGenreTags = 2
    ),
    MINI(
        key = "mini",
        labelUk = "Міні",
        posterWidthDp = 50,
        cardPaddingDp = 6,
        listSpacingDp = 6,
        descriptionMaxLines = 1,
        maxGenreTags = 1
    );

    companion object {
        fun fromKey(key: String?): ListDensity = entries.find { it.key == key } ?: NORMAL
    }
}

enum class SortField(val labelUk: String) {
    DATE_ADDED("За датою"),
    IMDB("IMDb"),
    YEAR("Роком"),
    TITLE("Назвою")
}

enum class SortDirection {
    DESC,
    ASC;

    fun toggle(): SortDirection = if (this == DESC) ASC else DESC
}

enum class MediaCategory(val key: String, val labelUk: String) {
    MOVIE("movie", "Фільми"),
    TV("tv", "Серіали"),
    CARTOON("cartoon", "Мультфільми"),
    CARTOON_SERIES("cartoon_series", "Мультсеріали");

    companion object {
        const val ANIMATION_GENRE_ID = 16

        fun resolve(mediaType: String, genreIds: List<Int>): MediaCategory {
            val isAnimation = genreIds.contains(ANIMATION_GENRE_ID)
            val isTv = mediaType.equals("tv", ignoreCase = true)
            return when {
                isAnimation && isTv -> CARTOON_SERIES
                isAnimation -> CARTOON
                isTv -> TV
                else -> MOVIE
            }
        }

        fun fromKey(key: String?): MediaCategory = entries.find { it.key == key } ?: MOVIE

        fun fromLabelUk(label: String?): MediaCategory? {
            val normalized = label?.trim()?.lowercase() ?: return null
            return entries.find {
                it.labelUk.lowercase() == normalized || it.labelUkSingular.lowercase() == normalized
            }
        }

        fun deduplicateGenres(mediaCategory: MediaCategory, genres: List<String>): List<String> {
            val excluded = buildSet {
                add(mediaCategory.labelUkSingular.lowercase())
                add(mediaCategory.labelUk.lowercase())
                if (mediaCategory == CARTOON || mediaCategory == CARTOON_SERIES) {
                    add("мультфільм")
                    add("мультфільми")
                    add("мультсеріал")
                    add("мультсеріали")
                    add("анімація")
                }
            }
            return genres
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.lowercase() !in excluded }
                .distinctBy { it.lowercase() }
        }
    }

    val labelUkSingular: String
        get() = when (this) {
            MOVIE -> "Фільм"
            TV -> "Серіал"
            CARTOON -> "Мультфільм"
            CARTOON_SERIES -> "Мультсеріал"
        }
}

object BuiltInTabs {
    const val WATCHLIST_ID = "__watchlist__"
    const val WATCHED_ID = "__watched__"
    const val REWATCH_ID = "__rewatch__"

    val defaultOrder = listOf(WATCHLIST_ID, WATCHED_ID, REWATCH_ID)

    fun isBuiltIn(tabId: String): Boolean = tabId == WATCHLIST_ID || tabId == WATCHED_ID || tabId == REWATCH_ID

    fun labelFor(tabId: String): String = when (tabId) {
        WATCHLIST_ID -> "Подивитись"
        WATCHED_ID -> "Переглянуті"
        REWATCH_ID -> "Переглянути ще раз"
        else -> tabId
    }
}
