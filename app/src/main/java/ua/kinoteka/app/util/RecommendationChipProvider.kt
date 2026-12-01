package ua.kinoteka.app.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/**
 * Zero-token local dynamic chip generator & temporal context formatter for Gemini AI Recommendations.
 * Combines 4 layers (Time of Day, Day of Week, Season/Holiday, Library Discovery Wildcard)
 * so every visit and every shuffle tap surfaces fresh, context-relevant Ukrainian suggestions.
 */
object RecommendationChipProvider {

    private val morningLunchPool = listOf(
        "Легкий фільм під обід",
        "Комедія до 100 хв",
        "Щось динамічне та легке",
        "Коротка історія на перерву"
    )

    private val eveningPool = listOf(
        "Топ з IMDb 8.0+ на вечір",
        "Захопливий трилер на вечір",
        "Сильне кіно з Бажаного",
        "Затишний вечірній перегляд"
    )

    private val lateNightPool = listOf(
        "Атмосферний детектив на ніч",
        "Містика чи горор на ніч",
        "Неспішне атмосферне кіно"
    )

    private val weekdayPool = listOf(
        "Фільм на один вечір",
        "Серіал із короткими серіями",
        "Щось не затягнуте"
    )

    private val weekendPool = listOf(
        "Серіал для вихідних",
        "Масштабне кіно на вихідні",
        "Найкраще з моєї бібліотеки"
    )

    private val christmasPool = listOf(
        "Різдвяний вайб",
        "Новорічні серії моїх шоу",
        "Зимова казка чи комедія",
        "Святкове кіно"
    )

    private val valentinesPool = listOf(
        "Романтичне на вечір",
        "Для перегляду вдвох",
        "Легка романтична комедія"
    )

    private val halloweenPool = listOf(
        "На Геловін",
        "Геловінські серії шоу",
        "Містика та горори",
        "Моторошна атмосфера"
    )

    private val springPool = listOf(
        "Весняний настрій",
        "Натхненне кіно",
        "Легка пригода"
    )

    private val summerPool = listOf(
        "Літні пригоди та подорожі",
        "Легка літня комедія",
        "Яскравий блокбастер"
    )

    private val autumnPool = listOf(
        "Затишний осінній вечір",
        "Атмосферний детектив",
        "Кіно під плед і каву"
    )

    private val winterNonHolidayPool = listOf(
        "Зимовий затишний вечір",
        "Атмосферна драма чи детектив",
        "Кіно під плед і чай"
    )

    private val wildcardPool = listOf(
        "Із мого Бажаного",
        "Забуті перлини зі списку",
        "Високий рейтинг IMDb 7.5+",
        "Несподівана рекомендація"
    )

    /**
     * Generates 4–5 unique dynamic chips across all 4 contextual layers.
     * Passing [previousChips] avoids returning the exact same combination when tapping shuffle.
     */
    fun generateChips(
        now: LocalDateTime = LocalDateTime.now(),
        previousChips: List<String> = emptyList(),
        random: Random = Random.Default
    ): List<String> {
        val timePool = timeOfDayPool(now.hour)
        val dayPool = if (isWeekend(now.dayOfWeek)) weekendPool else weekdayPool
        val seasonPool = seasonAndHolidayPool(now.toLocalDate())

        fun pickDifferent(pool: List<String>, alreadyPicked: Set<String>): String? {
            val fresh = pool.filter { !alreadyPicked.contains(it) && !previousChips.contains(it) }
            if (fresh.isNotEmpty()) return fresh.random(random)
            val fallback = pool.filter { !alreadyPicked.contains(it) }
            return fallback.randomOrNull(random)
        }

        val chosen = linkedSetOf<String>()

        // Layer 1: Time of Day (1 chip)
        pickDifferent(timePool, chosen)?.let { chosen.add(it) }

        // Layer 2: Day of Week (1 chip)
        pickDifferent(dayPool, chosen)?.let { chosen.add(it) }

        // Layer 3: Season & Holiday Pool (1–2 chips, favoring 2 during holiday windows or 50% of shuffles)
        val isHolidayWindow = seasonPool === christmasPool ||
            seasonPool === valentinesPool ||
            seasonPool === halloweenPool
        val seasonCount = if (isHolidayWindow || random.nextBoolean()) 2 else 1
        repeat(seasonCount) {
            pickDifferent(seasonPool, chosen)?.let { chosen.add(it) }
        }

        // Layer 4: Library Discovery Wildcard (1 chip)
        pickDifferent(wildcardPool, chosen)?.let { chosen.add(it) }

        return chosen.toList()
    }

    /**
     * Builds the compact Ukrainian temporal context line injected into Gemini's system instruction:
     * `Поточний момент: {YYYY-MM-DD}, {день тижня}, {час доби}, {сезон/свято}`
     */
    fun buildTemporalContext(now: LocalDateTime = LocalDateTime.now()): String {
        val date = now.toLocalDate()
        val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val dayName = when (now.dayOfWeek) {
            DayOfWeek.MONDAY -> "понеділок"
            DayOfWeek.TUESDAY -> "вівторок"
            DayOfWeek.WEDNESDAY -> "середа"
            DayOfWeek.THURSDAY -> "четвер"
            DayOfWeek.FRIDAY -> "п'ятниця"
            DayOfWeek.SATURDAY -> "субота"
            DayOfWeek.SUNDAY -> "неділя"
        }
        val timeLabel = when (now.hour) {
            in 7..11 -> "ранок"
            in 12..16 -> "обід / день"
            in 17..22 -> "вечір"
            else -> "пізній вечір / ніч"
        }
        val seasonLabel = seasonAndHolidayLabel(date)
        return "Поточний момент: $dateStr, $dayName, $timeLabel, $seasonLabel"
    }

    private fun timeOfDayPool(hour: Int): List<String> = when (hour) {
        in 7..16 -> morningLunchPool
        in 17..22 -> eveningPool
        else -> lateNightPool
    }

    private fun isWeekend(dayOfWeek: DayOfWeek): Boolean =
        dayOfWeek == DayOfWeek.FRIDAY ||
            dayOfWeek == DayOfWeek.SATURDAY ||
            dayOfWeek == DayOfWeek.SUNDAY

    private fun seasonAndHolidayPool(date: LocalDate): List<String> {
        val m = date.monthValue
        val d = date.dayOfMonth
        return when {
            m == 12 || (m == 1 && d <= 15) -> christmasPool
            m == 2 && d in 10..16 -> valentinesPool
            (m == 10 && d >= 15) || (m == 11 && d <= 2) -> halloweenPool
            m in 3..5 -> springPool
            m in 6..8 -> summerPool
            (m == 9) || (m == 10 && d <= 14) || (m == 11 && d >= 3) -> autumnPool
            else -> winterNonHolidayPool
        }
    }

    private fun seasonAndHolidayLabel(date: LocalDate): String {
        val m = date.monthValue
        val d = date.dayOfMonth
        return when {
            m == 12 || (m == 1 && d <= 15) -> "зима / різдвяно-новорічний період"
            m == 2 && d in 10..16 -> "зима / період Дня святого Валентина"
            (m == 10 && d >= 15) || (m == 11 && d <= 2) -> "осінь / період Геловіну"
            m in 3..5 -> "весна"
            m in 6..8 -> "літо"
            m in 9..11 -> "осінь"
            else -> "зима"
        }
    }
}
